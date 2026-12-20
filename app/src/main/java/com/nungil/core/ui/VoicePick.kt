package com.nungil.core.ui

import com.nungil.contract.Lang

enum class LangSupport { AVAILABLE, MISSING_DATA, NOT_SUPPORTED }

/** The voice actually used, and a sentence to say when it is not the one the user chose. */
data class VoiceChoice(val speak: Lang, val notice: String?)

/** Picks the TTS voice. A missing Korean or Uzbek voice falls back to English and says so, never to silence. */
object VoicePick {
    // TextToSpeech.isLanguageAvailable() results, copied so this stays pure Kotlin.
    private const val LANG_AVAILABLE = 0
    private const val LANG_MISSING_DATA = -1

    const val KOREAN_VOICE_MISSING =
        "The Korean voice is not installed, so I will speak English. " +
            "To hear Korean, install the Korean voice in the phone's text-to-speech settings."

    /** Google's engine has no Uzbek; the free RHVoice app has, and works offline. */
    const val UZBEK_VOICE_MISSING =
        "The Uzbek voice is not installed, so I will speak English. " +
            "To hear Uzbek, install the free RHVoice app and its Uzbek voice. The button is in Settings."

    /** The speech engine that has a voice for [lang], or null for the phone's own. */
    fun engine(lang: Lang): String? = if (lang == Lang.UZ) RHVOICE else null

    const val RHVOICE = "com.github.olga_yakovleva.rhvoice.android"

    /** The Uzbek voice the user liked best. RHVoice has others, and any of them will do when this one is missing. */
    private const val UZBEK_VOICE = "dilnavoz"

    /** Dilnavoz sounds hurried and thin at her own pace: a little slower and lower is nearer to a person. */
    const val UZBEK_RATE = 0.93f
    const val UZBEK_PITCH = 0.94f

    /** Which of the engine's Uzbek voices to speak with, or null to leave the choice to the engine. */
    fun uzbekVoice(names: List<String>): String? = names.firstOrNull { it.contains(UZBEK_VOICE, ignoreCase = true) }

    fun support(result: Int): LangSupport = when {
        result >= LANG_AVAILABLE -> LangSupport.AVAILABLE
        result == LANG_MISSING_DATA -> LangSupport.MISSING_DATA
        else -> LangSupport.NOT_SUPPORTED
    }

    fun choose(wanted: Lang, support: LangSupport): VoiceChoice =
        if (support == LangSupport.AVAILABLE || wanted == Lang.EN) {
            VoiceChoice(wanted, null)
        } else {
            VoiceChoice(Lang.EN, if (wanted == Lang.UZ) UZBEK_VOICE_MISSING else KOREAN_VOICE_MISSING)
        }
}
