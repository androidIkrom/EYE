package com.nungil.speech

import android.content.Intent
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.util.Log
import androidx.test.platform.app.InstrumentationRegistry
import com.nungil.contract.Lang
import com.nungil.core.ui.VoicePick
import com.nungil.core.voice.UzCommands
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Test
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.Locale
import java.util.concurrent.CountDownLatch
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.TimeUnit

/**
 * Commands said by the Uzbek voice (RHVoice) and heard by the app's Uzbek recognizer: the whole way but the
 * loudspeaker and the microphone. Skipped on a phone without RHVoice and an Uzbek voice. A computer voice is clearer
 * than people in a street, so this shows that the parts fit, not how well people are understood.
 * `-e voice sevinch` picks the voice, `-e say 13-T_13T` other sentences for [numbersAreReadOut]; the log tag is UzSpeech.
 */
class UzbekSpeechTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val context = instrumentation.targetContext
    private lateinit var tts: TextToSpeech

    @Before fun voice() {
        val ready = CountDownLatch(1)
        tts = TextToSpeech(context, { ready.countDown() }, VoicePick.RHVOICE)
        ready.await(15, TimeUnit.SECONDS)
        val uzbek = Locale.forLanguageTag(Lang.UZ.speechTag)
        assumeTrue("No Uzbek voice", tts.isLanguageAvailable(uzbek) >= TextToSpeech.LANG_AVAILABLE)
        tts.language = uzbek
        InstrumentationRegistry.getArguments().getString("voice")?.let { want ->
            tts.voice = tts.voices.first { it.name.contains(want, ignoreCase = true) }
        }
    }

    @After fun quiet() = tts.shutdown()

    @Test fun commandsAreUnderstood() {
        val results = hear(COMMANDS.map { it.first })
        var right = 0
        COMMANDS.zip(results).forEach { (command, guesses) ->
            val understood = guesses.map { UzCommands.english(it) }
            if (understood.firstOrNull().equals(command.second, ignoreCase = true)) right++
            else Log.i(TAG, "\"${command.first}\" heard as $guesses, understood as $understood")
        }
        Log.i(TAG, "First guess right: $right of ${COMMANDS.size}")
        assertTrue("$right of ${COMMANDS.size}", right >= COMMANDS.size * 9 / 10)
    }

    /** How the voice says numbers, dates and the curly apostrophe: the recognizer writes them in words. */
    @Test fun numbersAreReadOut() {
        val say = InstrumentationRegistry.getArguments().getString("say")?.split('_') ?: SENTENCES
        val results = hear(say)
        say.zip(results).forEach { (said, heard) -> Log.i(TAG, "\"$said\" sounds like ${heard.firstOrNull()}") }
        assertEquals(say.size, results.count { it.isNotEmpty() })
    }

    private fun hear(phrases: List<String>): List<List<String>> {
        val folder = File(context.cacheDir, "uzspeech").apply { deleteRecursively(); mkdirs() }
        val done = CountDownLatch(phrases.size)
        tts.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(id: String?) = Unit
            override fun onDone(id: String?) = done.countDown()

            @Deprecated("Deprecated in Java")
            override fun onError(id: String?) = done.countDown()
        })
        phrases.forEachIndexed { i, text -> tts.synthesizeToFile(text, Bundle(), File(folder, "$i.wav"), "$i") }
        assertTrue(done.await(90, TimeUnit.SECONDS))
        val answers = LinkedBlockingQueue<List<String>>()
        var sound = ShortArray(0)
        var recognizer: UzbekRecognizer? = null
        instrumentation.runOnMainSync { recognizer = UzbekRecognizer(context, Answers(answers)) { Sound(sound) } }
        return phrases.indices.map { i ->
            sound = samples(File(folder, "$i.wav"))
            instrumentation.runOnMainSync { recognizer!!.startListening(Intent()) }
            answers.poll(60, TimeUnit.SECONDS) ?: error("No answer to \"${phrases[i]}\"")
        }.also {
            instrumentation.runOnMainSync { recognizer!!.destroy() }
            folder.deleteRecursively()
        }
    }

    /** The WAV at 16 kHz with a second of near-silence after it, which ends the phrase. */
    private fun samples(wav: File): ShortArray {
        val bytes = ByteBuffer.wrap(wav.readBytes()).order(ByteOrder.LITTLE_ENDIAN)
        val rate = bytes.getInt(24)
        val from = 44
        val n = (bytes.capacity() - from) / 2
        val out = ((n.toLong() * UzbekRecognizer.SAMPLE_RATE) / rate).toInt()
        return ShortArray(out + UzbekRecognizer.SAMPLE_RATE * 3 / 2) { i ->
            val at = i.toDouble() * rate / UzbekRecognizer.SAMPLE_RATE
            val k = at.toInt()
            if (k + 1 < n) (bytes.getShort(from + k * 2) * (1 - (at - k)) + bytes.getShort(from + k * 2 + 2) * (at - k)).toInt().toShort()
            else ((i % 7) * 4 - 12).toShort()
        }
    }

    private class Sound(private val all: ShortArray) : PcmSource {
        private var at = 0
        override fun read(buffer: ShortArray): Int {
            val n = minOf(buffer.size, all.size - at)
            all.copyInto(buffer, 0, at, at + n)
            at += n
            return n
        }

        override fun close() = Unit
    }

    private class Answers(private val to: LinkedBlockingQueue<List<String>>) : RecognitionListener {
        override fun onResults(results: Bundle) {
            to.put(results.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION).orEmpty())
        }

        override fun onError(error: Int) = to.put(emptyList())
        override fun onReadyForSpeech(params: Bundle?) = Unit
        override fun onBeginningOfSpeech() = Unit
        override fun onRmsChanged(rmsdB: Float) = Unit
        override fun onBufferReceived(buffer: ByteArray?) = Unit
        override fun onEndOfSpeech() = Unit
        override fun onPartialResults(partialResults: Bundle?) = Unit
        override fun onEvent(eventType: Int, params: Bundle?) = Unit
    }

    private companion object {
        const val TAG = "UzSpeech"

        val COMMANDS = listOf(
            "ay" to "eye", "ay, to‘xta" to "eye stop", "ay, atrofga qara" to "eye look around",
            "to‘xta" to "stop", "ha" to "yes", "yo‘q" to "no", "keyingisi" to "next", "ikkinchisi" to "the second one",
            "jonli skaner" to "live scan", "yurish rejimi" to "walk mode", "saqlanganlar" to "saved", "sozlamalar" to "settings",
            "bosh sahifa" to "home screen", "tarix" to "history", "orqaga" to "back", "yordam" to "help", "takrorla" to "repeat",
            "matnni o‘qi" to "read text", "bu nima" to "what is this", "bu kim" to "who is this",
            "soat necha" to "what time is it", "bugun qaysi kun" to "what is the date", "ob-havo qanday" to "weather",
            "bu qaysi avtobus" to "which bus is this", "o‘n ikkinchi avtobus qachongacha yuradi" to "last bus 12",
            "yetmish ikkinchi avtobus qayerga boradi" to "where does bus 72 go",
            "o‘ninchi avtobus necha daqiqada keladi" to "how often is bus 10",
            "eng yaqin bekat" to "eng yaqin avtobus bekati", "eng yaqin dorixona" to "eng yaqin dorixona",
            "eng yaqin metro bekatiga olib bor" to "eng yaqin metro bekati", "meni uyga olib bor" to "go to uy",
            "Chorsuga olib bor" to "go to Chorsu", "buni uy deb saqla" to "save this place as uy",
            "qancha qoldi" to "how far", "men qayerdaman" to "where am i", "sumkamni top" to "find sumkam",
            "kalitim qayerda" to "find kalitim", "telefonimni top" to "find telefonim", "odam qo‘shish" to "add person",
            "mikrofonni o‘chir" to "stop listening",
            "atrofimda nimalar bor" to "look around", "oldimda kim turibdi" to "who is this", "qo‘limdagi narsa nima" to "what is this",
            "bu yerda nima yozilgan" to "read text", "soat nechchi bo‘ldi" to "what time is it", "bekat qayerda" to "eng yaqin avtobus bekati",
            "kamerani almashtir" to "switch camera", "old kamerani yoqing" to "front camera", "yo‘lni to‘xtat" to "stop navigation",
            "qaysi tomonga yuray" to "which way", "ay, bosh sahifaga qayt" to "eye home screen", "hamyonimni toping" to "find hamyonim", "o‘zbekcha" to "uzbek", "inglizcha" to "english",
        )

        val SENTENCES = listOf(
            "Toshkentdagi 12-avtobus, Qo‘yliq - Chorsu.", "Jadvalga ko‘ra bugun soat 5:35dan 21:55gacha, har 11-13 daqiqada yuradi.",
            "Hozir soat 14 dan 5 daqiqa o‘tdi.", "19-dekabr, shanba.", "25 metrdan keyin o‘ngga buriling.", "Chorsu, 1 kilometr 200 metr, soat 3 yo‘nalishida.",
            "Pastga tushadigan zina, 3 qadamdan keyin.", "Oldinda panjara.", "Atrofingizda: oldinda 3 ta ko‘k stul; o‘ngda noutbuk.",
            "Yog‘ingarchilik ehtimoli 10 foiz.", "1: Chorsu metro bekati, 400 metr.", "13 T avtobus.",
        )
    }
}
