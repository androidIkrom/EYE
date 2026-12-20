package com.nungil.devices

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.AudioAttributes
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.util.Log
import androidx.annotation.RequiresApi
import androidx.core.content.ContextCompat
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Bluetooth headphones, or the speakers and the microphone of glasses, which are the same thing to the phone. Android
 * sends the app's sound there by itself. Their microphone has to be asked for: it opens the channel phone calls use,
 * and while that is open everything the app says must go through it too, or it is not heard ([speech], [stream]).
 *
 * The channel is held only while the app is in front and listens. No Bluetooth permission is needed for any of it:
 * pairing is done on the phone's own screen. Main thread, except [speech], [stream] and [input].
 */
object AudioRoute {
    data class Headset(val name: String, val hasMic: Boolean)

    private const val TAG = "Nungil"
    private const val OPENS_MS = 6_000L

    // Numbers of device types newer than Android 7 are only compared with, never asked for.
    private val SOUND = setOf(
        AudioDeviceInfo.TYPE_BLUETOOTH_A2DP, AudioDeviceInfo.TYPE_BLUETOOTH_SCO, AudioDeviceInfo.TYPE_BLE_HEADSET,
        AudioDeviceInfo.TYPE_BLE_SPEAKER, AudioDeviceInfo.TYPE_HEARING_AID,
    )
    private val TWO_WAY = setOf(AudioDeviceInfo.TYPE_BLE_HEADSET, AudioDeviceInfo.TYPE_BLUETOOTH_SCO)

    private val main = Handler(Looper.getMainLooper())
    private var audio: AudioManager? = null
    private var store: GlassesStore? = null
    private var inFront = false
    private var asked = false

    /** The channel did not open: not tried again until the headphones are connected anew or the user asks. */
    private var failed = false

    private val headsetFlow = MutableStateFlow<Headset?>(null)

    /** The headphones that are connected, or null. */
    val headset: StateFlow<Headset?> get() = headsetFlow.asStateFlow()

    private val micFlow = MutableStateFlow(false)

    /** The app listens and speaks through the headphones' call channel now. */
    val micOn: StateFlow<Boolean> get() = micFlow.asStateFlow()

    private val failures = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    val micFailed: SharedFlow<Unit> get() = failures.asSharedFlow()

    private val tooLate = Runnable {
        if (asked && !micFlow.value) {
            Log.i(TAG, "The headphones' microphone did not open")
            failed = true
            release()
            failures.tryEmit(Unit)
        }
    }

    fun init(context: Context) {
        if (audio != null) return
        val app = context.applicationContext
        val manager = app.getSystemService(AudioManager::class.java)
        audio = manager
        store = GlassesStore(app)
        if (Build.VERSION.SDK_INT >= 31) listen31(app, manager) else listenOld(app)
        manager.registerAudioDeviceCallback(
            object : AudioDeviceCallback() {
                override fun onAudioDevicesAdded(added: Array<out AudioDeviceInfo>) = look()
                override fun onAudioDevicesRemoved(removed: Array<out AudioDeviceInfo>) = look()
            },
            main,
        )
        look()
    }

    private fun look() {
        val manager = audio ?: return
        val out = manager.getDevices(AudioManager.GET_DEVICES_OUTPUTS).filter { it.type in SOUND }
        val mic = manager.getDevices(AudioManager.GET_DEVICES_INPUTS).any { it.type in TWO_WAY }
        // Without a name of its own a device carries the phone's.
        val now = out.firstOrNull()?.let { Headset(it.productName?.toString().orEmpty().takeIf { n -> n != Build.MODEL }.orEmpty(), mic) }
        if (now == headsetFlow.value) return
        Log.i(TAG, "Headphones: ${if (now == null) "none" else if (now.hasMic) "with a microphone" else "sound only"}")
        if (now == null || headsetFlow.value == null) failed = false
        headsetFlow.value = now
        apply()
    }

    /** The app is in front and may listen. */
    fun inFront(on: Boolean) {
        inFront = on
        apply()
    }

    val wantsMic: Boolean get() = store?.headsetMic == true

    fun useMic(on: Boolean) {
        store?.headsetMic = on
        failed = false
        apply()
    }

    private fun apply() {
        val want = inFront && wantsMic && !failed && headsetFlow.value?.hasMic == true
        if (want && !asked) ask() else if (!want && asked) release()
    }

    @Suppress("DEPRECATION")
    private fun ask() {
        val manager = audio ?: return
        asked = true
        main.postDelayed(tooLate, OPENS_MS)
        if (Build.VERSION.SDK_INT >= 31) {
            val all = manager.availableCommunicationDevices
            val device = TWO_WAY.firstNotNullOfOrNull { type -> all.firstOrNull { it.type == type } }
            val taken = device != null && runCatching { manager.setCommunicationDevice(device) }.getOrDefault(false)
            if (!taken) {
                main.removeCallbacks(tooLate)
                main.post(tooLate)
            } else if (manager.communicationDevice?.type in TWO_WAY) {
                opened(true)
            }
        } else {
            runCatching {
                manager.startBluetoothSco()
                manager.isBluetoothScoOn = true
            }
        }
    }

    @Suppress("DEPRECATION")
    private fun release() {
        val manager = audio ?: return
        asked = false
        main.removeCallbacks(tooLate)
        runCatching {
            if (Build.VERSION.SDK_INT >= 31) {
                manager.clearCommunicationDevice()
            } else {
                manager.isBluetoothScoOn = false
                manager.stopBluetoothSco()
            }
        }
        opened(false)
    }

    private fun opened(on: Boolean) {
        if (micFlow.value == on) return
        if (on) main.removeCallbacks(tooLate)
        Log.i(TAG, if (on) "Listening through the headphones" else "Listening through the phone")
        micFlow.value = on
    }

    @RequiresApi(31)
    private fun listen31(context: Context, manager: AudioManager) {
        manager.addOnCommunicationDeviceChangedListener(ContextCompat.getMainExecutor(context)) { device ->
            if (asked) opened(device?.type in TWO_WAY)
        }
    }

    @Suppress("DEPRECATION")
    private fun listenOld(context: Context) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(c: Context, intent: Intent) {
                val state = intent.getIntExtra(AudioManager.EXTRA_SCO_AUDIO_STATE, -1)
                if (asked) opened(state == AudioManager.SCO_AUDIO_STATE_CONNECTED)
            }
        }
        ContextCompat.registerReceiver(
            context, receiver, IntentFilter(AudioManager.ACTION_SCO_AUDIO_STATE_UPDATED), ContextCompat.RECEIVER_EXPORTED,
        )
    }

    /** The microphone to record from, or null for the phone's own. */
    fun input(): AudioDeviceInfo? =
        if (micFlow.value) audio?.getDevices(AudioManager.GET_DEVICES_INPUTS)?.firstOrNull { it.type in TWO_WAY } else null

    /** How the voice is to be played now. */
    fun speech(): AudioAttributes = AudioAttributes.Builder()
        .setUsage(if (micFlow.value) AudioAttributes.USAGE_VOICE_COMMUNICATION else AudioAttributes.USAGE_MEDIA)
        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
        .build()

    /** The stream beeps belong to now. */
    val stream: Int get() = if (micFlow.value) AudioManager.STREAM_VOICE_CALL else AudioManager.STREAM_MUSIC
}
