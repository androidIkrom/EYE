package com.nungil.devices

import android.content.Intent
import android.media.AudioManager
import android.net.wifi.WifiManager
import android.provider.Settings
import android.util.Log
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.nungil.contract.Buzz
import com.nungil.contract.Dest
import com.nungil.contract.Facing
import com.nungil.core.devices.DeviceAsk
import com.nungil.core.devices.DevicePhrases
import com.nungil.core.devices.Source
import com.nungil.data.SettingsStore
import com.nungil.shell.MainActivity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Says what happens to the glasses and the headphones on whatever screen is open, and answers what is asked about
 * them ([DeviceAsk]). One per activity; the connections themselves outlive it (GlassesLink, AudioRoute).
 */
class DeviceCenter(private val main: MainActivity) {
    private val store = GlassesStore(main)
    private val lang get() = main.lang

    /** The devices screen was opened to look for glasses at once. */
    private var pendingFind = false

    fun takePendingFind(): Boolean = pendingFind.also { pendingFind = false }

    fun start() {
        AudioRoute.init(main)
        if (!known) {
            known = true
            toldHeadset = AudioRoute.headset.value
        }
        main.lifecycleScope.launch {
            main.repeatOnLifecycle(Lifecycle.State.RESUMED) {
                launch {
                    AudioRoute.headset.collectLatest { now ->
                        // Sound and microphone of one pair come one after the other.
                        delay(SETTLE_MS)
                        tellHeadset(now)
                    }
                }
                launch {
                    AudioRoute.micOn.collectLatest { on ->
                        // The volume keys change what is heard.
                        main.volumeControlStream = if (on) AudioManager.STREAM_VOICE_CALL else AudioManager.USE_DEFAULT_STREAM_TYPE
                    }
                }
                launch { AudioRoute.micFailed.collect { main.speaker.say(DevicePhrases.headsetMicFailed(lang)) } }
                launch {
                    GlassesLink.source.collect { source ->
                        main.haptics.buzz(if (source == Source.GLASSES) Buzz.DONE else Buzz.LOST)
                        main.speaker.say(if (source == Source.GLASSES) DevicePhrases.glassesInUse(lang) else DevicePhrases.glassesLost(lang))
                    }
                }
            }
        }
    }

    private fun tellHeadset(now: AudioRoute.Headset?) {
        val before = toldHeadset
        if (now == before) return
        toldHeadset = now
        main.haptics.buzz(if (now != null) Buzz.DONE else Buzz.LOST)
        main.speaker.say(headsetSentence(now))
    }

    private fun headsetSentence(now: AudioRoute.Headset?): String =
        if (now == null) DevicePhrases.headsetOff(lang) else DevicePhrases.headsetOn(now.name, now.hasMic && AudioRoute.wantsMic, lang)

    fun answer(ask: DeviceAsk) {
        when (ask) {
            DeviceAsk.PAGE -> main.open(Dest.Devices)
            DeviceAsk.GLASSES_ON -> turnOn()
            DeviceAsk.GLASSES_OFF -> turnOff()
            DeviceAsk.GLASSES_STATE -> if (store.address == null) say(DevicePhrases.notSetUp(lang)) else turnOn()
            DeviceAsk.HEADSET_CONNECT -> {
                val now = AudioRoute.headset.value
                if (now != null) say(headsetSentence(now)) else openBluetooth()
            }
            DeviceAsk.HEADSET_STATE -> say(AudioRoute.headset.value?.let { headsetSentence(it) } ?: DevicePhrases.noHeadset(lang))
            DeviceAsk.HEADSET_MIC -> {
                AudioRoute.useMic(true)
                val now = AudioRoute.headset.value
                say(if (now == null) DevicePhrases.noHeadset(lang) else if (now.hasMic) DevicePhrases.headsetMic(lang) else headsetSentence(now))
            }
            DeviceAsk.PHONE_MIC -> {
                AudioRoute.useMic(false)
                say(DevicePhrases.phoneMic(lang))
            }
        }
    }

    private fun say(text: String) = main.speaker.sayNow(text)

    /** The glasses set up before, or the search for new ones. */
    private fun turnOn() {
        val address = store.address
        if (address == null) {
            pendingFind = true
            main.open(Dest.Devices)
            return
        }
        say(DevicePhrases.connecting(lang))
        main.lifecycleScope.launch {
            val picture = look(listOf(address))
            if (picture == null) say(DevicePhrases.noAnswer(lang)) else connected(picture)
        }
    }

    /** The first picture from one of [urls]; the one that is coming already is not asked for twice. */
    suspend fun look(urls: List<String>): GlassesLink.Picture? {
        if (GlassesLink.state.value == GlassesLink.State.LIVE) GlassesLink.last?.let { if (it.url in urls) return it }
        return withContext(Dispatchers.IO) { GlassesLink.probe(main, urls) }
    }

    fun connected(picture: GlassesLink.Picture) {
        val changed = store.address != picture.url
        store.address = picture.url
        store.on = true
        // The front camera is the phone's: whoever connects glasses wants to look through them.
        val settings = SettingsStore(main)
        settings.load().let { if (it.facing == Facing.FRONT) settings.save(it.copy(facing = Facing.BACK)) }
        GlassesLink.chosen(Source.GLASSES)
        if (changed) GlassesLink.restart(main)
        main.haptics.buzz(Buzz.DONE)
        say(DevicePhrases.connected(lang))
    }

    fun turnOff() {
        store.on = false
        GlassesLink.chosen(Source.PHONE)
        say(DevicePhrases.glassesOff(lang))
    }

    /** Pairing is the phone's own work; what to do there is said before it opens. */
    fun openBluetooth() {
        main.speaker.sayFinal(DevicePhrases.openBluetooth(lang)) { openSettings(Settings.ACTION_BLUETOOTH_SETTINGS) }
    }

    fun openWifi() = openSettings(WifiManager.ACTION_PICK_WIFI_NETWORK)

    private fun openSettings(action: String) {
        val opened = listOf(action, Settings.ACTION_SETTINGS).any { runCatching { main.startActivity(Intent(it)) }.isSuccess }
        if (!opened) Log.i("Nungil", "No settings screen for $action")
    }

    private companion object {
        const val SETTLE_MS = 1_500L

        /** The activity is made anew for a new language or theme: what was said before is not said again. */
        var known = false
        var toldHeadset: AudioRoute.Headset? = null
    }
}
