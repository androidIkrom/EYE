package com.nungil.speech

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.media.audiofx.AcousticEchoCanceler
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.speech.RecognitionListener
import android.speech.SpeechRecognizer
import android.util.Log
import com.nungil.core.ui.RecognizerPolicy
import com.nungil.core.voice.UzGrammar
import com.nungil.core.voice.VoskResult
import com.nungil.devices.AudioRoute
import org.vosk.LibVosk
import org.vosk.LogLevel
import org.vosk.Model
import org.vosk.Recognizer
import java.io.Closeable
import java.io.File
import java.io.IOException
import java.util.concurrent.Executors
import java.util.zip.ZipInputStream

/** What VoiceInput needs of a recognizer: Android's own, or [UzbekRecognizer]. Main thread only. */
interface PhraseRecognizer {
    /** Whether the recognizer plays its own start and stop tones, which the app mutes. */
    val beeps: Boolean
    fun startListening(intent: Intent)
    fun cancel()
    fun destroy()
}

class SystemRecognizer(private val recognizer: SpeechRecognizer) : PhraseRecognizer {
    override val beeps = true
    override fun startListening(intent: Intent) = recognizer.startListening(intent)
    override fun cancel() = recognizer.cancel()
    override fun destroy() = recognizer.destroy()
}

/** 16 kHz mono sound; [read] gives the number of samples, or less than one at the end or on an error. */
interface PcmSource : Closeable {
    fun read(buffer: ShortArray): Int
}

/**
 * Uzbek speech recognition on the phone, offline (Vosk): Android's recognizer has no offline Uzbek. It tells the
 * listener the same things Android's does, so [VoiceInput] works the same with both: words while they are said, then
 * the guesses for the phrase, or a timeout after a long silence. One session at a time, on its own thread.
 *
 * Two recognizers hear the same sound: one writes down anything (names, places), the other only looks for the app's
 * commands (UzGrammar), which it finds far more often. It costs about an eighth of the first.
 */
class UzbekRecognizer(
    context: Context,
    private val listener: RecognitionListener,
    private val openSource: () -> PcmSource = { Microphone() },
) : PhraseRecognizer {
    private val app = context.applicationContext
    private val main = Handler(Looper.getMainLooper())
    private val worker = Executors.newSingleThreadExecutor { Thread(it, "uzbek recognizer") }

    /** The session that may still report; an older one ends at its next buffer. */
    @Volatile
    private var session = 0

    /** Listens for commands only; made once, on the worker. */
    private var commands: Recognizer? = null

    override val beeps = false

    override fun startListening(intent: Intent) {
        val id = ++session
        worker.execute { run(id) }
    }

    override fun cancel() {
        session++
    }

    override fun destroy() {
        session++
        worker.execute {
            commands?.close()
            commands = null
        }
        worker.shutdown()
    }

    // The policy's code is SpeechRecognizer's own number, copied there for the phones older than the constant.
    @SuppressLint("WrongConstant")
    private fun run(id: Int) {
        if (id != session) return
        val model = try {
            UzbekModel.get(app)
        } catch (e: Throwable) {
            // No room to unpack it, or no library for this processor: the app listens in English instead.
            Log.e(TAG, "Uzbek recognition does not start", e)
            tell(id) { onError(RecognizerPolicy.ERROR_LANGUAGE_UNAVAILABLE) }
            return
        }
        try {
            Recognizer(model, SAMPLE_RATE.toFloat()).use { recognizer ->
                recognizer.setMaxAlternatives(RecognizerPolicy.MAX_GUESSES)
                val dictionary = commands ?: Recognizer(model, SAMPLE_RATE.toFloat(), UzGrammar.json()).also { commands = it }
                dictionary.reset()
                openSource().use { listen(id, recognizer, dictionary, it) }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Uzbek recognition stopped", e)
            tell(id) { onError(SpeechRecognizer.ERROR_AUDIO) }
        }
    }

    private fun listen(id: Int, recognizer: Recognizer, dictionary: Recognizer, source: PcmSource) {
        val buffer = ShortArray(SAMPLE_RATE / BUFFERS_PER_SECOND)
        var words = ""
        var began = false
        // The commands' recognizer may end a phrase before the other does: its pieces are put together.
        val found = ArrayList<String>()
        var quietSince = SystemClock.elapsedRealtime()
        tell(id) { onReadyForSpeech(null) }
        while (id == session) {
            val n = source.read(buffer)
            if (n <= 0) {
                val guesses = VoskResult.guesses(recognizer.finalResult)
                if (guesses.isEmpty()) tell(id) { onError(SpeechRecognizer.ERROR_AUDIO) } else finish(id, guesses, found, dictionary)
                return
            }
            if (dictionary.acceptWaveForm(buffer, n)) found += VoskResult.heard(dictionary.result)
            if (recognizer.acceptWaveForm(buffer, n)) {
                val guesses = VoskResult.guesses(recognizer.result)
                if (guesses.isNotEmpty()) {
                    finish(id, guesses, found, dictionary)
                    return
                }
                words = ""
                found.clear()
            } else {
                val partial = VoskResult.partial(recognizer.partialResult)
                if (partial.isNotEmpty() && partial != words) {
                    if (!began) tell(id) { onBeginningOfSpeech() }
                    began = true
                    tell(id) { onPartialResults(results(listOf(partial))) }
                }
                words = partial
            }
            val now = SystemClock.elapsedRealtime()
            if (words.isNotEmpty()) quietSince = now
            if (now - quietSince > SILENCE_MS) {
                tell(id) { onError(SpeechRecognizer.ERROR_SPEECH_TIMEOUT) }
                return
            }
        }
    }

    private fun finish(id: Int, free: List<String>, found: List<String>, dictionary: Recognizer) {
        val heard = (found + VoskResult.heard(dictionary.finalResult)).filter { it.isNotEmpty() }.joinToString(" ")
        val guesses = UzGrammar.guesses(free, heard)
        if (guesses != free) Log.i(TAG, "Commands found: \"$heard\" beside \"${free.first()}\"")
        tell(id) {
            onEndOfSpeech()
            onResults(results(guesses))
        }
    }

    private fun results(guesses: List<String>) =
        Bundle().apply { putStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION, ArrayList(guesses)) }

    private fun tell(id: Int, what: RecognitionListener.() -> Unit) {
        main.post { if (id == session) listener.what() }
    }

    /** The phone's microphone or the headphones', with the app's own voice taken out where the phone can do that. */
    private class Microphone : PcmSource {
        // VoiceInput asks for the permission before it listens.
        @SuppressLint("MissingPermission")
        private val record = AudioRecord(
            MediaRecorder.AudioSource.VOICE_RECOGNITION,
            SAMPLE_RATE,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT,
            maxOf(AudioRecord.getMinBufferSize(SAMPLE_RATE, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT), SAMPLE_RATE),
        )
        private var echo: AcousticEchoCanceler? = null

        init {
            if (record.state != AudioRecord.STATE_INITIALIZED) {
                record.release()
                throw IOException("The microphone does not open")
            }
            if (AcousticEchoCanceler.isAvailable()) {
                echo = runCatching { AcousticEchoCanceler.create(record.audioSessionId)?.apply { enabled = true } }.getOrNull()
            }
            // The headphones' own, when they are in use.
            AudioRoute.input()?.let { record.preferredDevice = it }
            record.startRecording()
        }

        override fun read(buffer: ShortArray): Int = record.read(buffer, 0, buffer.size)

        override fun close() {
            runCatching { record.stop() }
            runCatching { echo?.release() }
            record.release()
        }
    }

    companion object {
        private const val TAG = "Nungil"
        const val SAMPLE_RATE = 16_000
        private const val BUFFERS_PER_SECOND = 10

        /** A session with no words ends after this; VoiceInput starts the next one. */
        private const val SILENCE_MS = 15_000L
    }
}

/** The Uzbek model: in the app as one zip, unpacked once, loaded once. Not on the main thread. */
object UzbekModel {
    private const val ASSET = "vosk-uz.zip"

    /** Change it with the model: the folder of the old one is deleted. */
    private const val FOLDER = "vosk-uz-0.22"
    private var model: Model? = null

    @Synchronized
    fun get(context: Context): Model = model ?: run {
        LibVosk.setLogLevel(LogLevel.WARNINGS)
        val started = SystemClock.elapsedRealtime()
        val folder = unpacked(context)
        Model(folder.path).also {
            model = it
            Log.i("Nungil", "Uzbek recognition loaded in ${SystemClock.elapsedRealtime() - started} ms")
        }
    }

    private fun unpacked(context: Context): File {
        val root = context.noBackupFilesDir
        val folder = File(root, FOLDER)
        if (folder.isDirectory) return folder
        root.listFiles { file -> file.name.startsWith("vosk-uz") }?.forEach { it.deleteRecursively() }
        // Unpacked beside its place and renamed when whole: a half-unpacked model is never loaded.
        val half = File(root, "$FOLDER.part")
        ZipInputStream(context.assets.open(ASSET).buffered()).use { zip ->
            while (true) {
                val entry = zip.nextEntry ?: break
                // "vosk-model-small-uz-0.22/am/final.mdl": the zip's own folder is left out.
                val name = entry.name.substringAfter('/')
                if (entry.isDirectory || name.isEmpty()) continue
                val file = File(half, name)
                if (!file.canonicalPath.startsWith(half.canonicalPath + File.separator)) throw IOException("Bad path in the model: $name")
                file.parentFile?.mkdirs()
                file.outputStream().use { zip.copyTo(it) }
            }
        }
        if (!half.renameTo(folder)) throw IOException("The Uzbek model cannot be put in place")
        return folder
    }
}
