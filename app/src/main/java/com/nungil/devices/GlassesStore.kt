package com.nungil.devices

import android.content.Context

/** The glasses the user set up, in SharedPreferences "devices". */
class GlassesStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("devices", Context.MODE_PRIVATE)

    /** The full address of their camera, or null before any were set up. */
    var address: String?
        get() = prefs.getString(KEY_ADDRESS, null)
        set(value) = prefs.edit().putString(KEY_ADDRESS, value).apply()

    /** The camera screens look through the glasses. */
    var on: Boolean
        get() = prefs.getBoolean(KEY_ON, false) && address != null
        set(value) = prefs.edit().putBoolean(KEY_ON, value).apply()

    /** Degrees that set the picture upright: small cameras are often built in on their side. */
    var turn: Int
        get() = prefs.getInt(KEY_TURN, 0)
        set(value) = prefs.edit().putInt(KEY_TURN, ((value % 360) + 360) % 360).apply()

    /** Listen through the headphones when they have a microphone. */
    var headsetMic: Boolean
        get() = prefs.getBoolean(KEY_HEADSET_MIC, true)
        set(value) = prefs.edit().putBoolean(KEY_HEADSET_MIC, value).apply()

    private companion object {
        const val KEY_ADDRESS = "glasses_address"
        const val KEY_ON = "glasses_on"
        const val KEY_TURN = "glasses_turn"
        const val KEY_HEADSET_MIC = "headset_mic"
    }
}
