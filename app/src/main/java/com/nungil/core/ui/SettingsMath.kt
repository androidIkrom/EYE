package com.nungil.core.ui

import com.nungil.contract.Lang
import com.nungil.contract.ScanSettings
import com.nungil.contract.SettingChange
import kotlin.math.roundToInt

/**
 * The confidence slider works in whole percent, 30..70 in steps of 5. Material's Slider crashes on a
 * value that is not on a step, so every saved score is snapped before it is shown.
 */
object SettingsMath {
    const val SLIDER_FROM = ScanSettings.MIN_SCORE_LOW * 100f
    const val SLIDER_TO = ScanSettings.MIN_SCORE_HIGH * 100f
    const val SLIDER_STEP = 5f

    fun scoreToSlider(score: Float): Float {
        val percent = (score * 100f).coerceIn(SLIDER_FROM, SLIDER_TO)
        return (percent / SLIDER_STEP).roundToInt() * SLIDER_STEP
    }

    fun sliderToScore(value: Float): Float = value / 100f

    /** The score after "more sure", "less sure" or "sureness 50" from [current], inside the slider's 30-70 %. */
    fun sureness(current: Float, change: SettingChange.Sureness): Float {
        val percent = change.to ?: ((current * 100f).roundToInt() + change.by)
        return percent.coerceIn(SLIDER_FROM.roundToInt(), SLIDER_TO.roundToInt()) / 100f
    }
}

/** One line under each history entry: the mode, and the coverage of a full scan. */
object HistoryText {
    fun line(mode: String, coveragePercent: Int, lang: Lang): String {
        val ko = lang == Lang.KO
        return when (mode) {
            "FULL" -> (lang.pick("Look around", "주변 둘러보기", "Atrofga qarash")) + " · $coveragePercent%"
            "LIVE" -> lang.pick("Live scan", "실시간 안내", "Jonli skaner")
            else -> mode
        }
    }

    fun pickFirst(lang: Lang): String =
        lang.pick("Tap a scan first.", "먼저 기록을 하나 눌러 주세요.", "Avval biror yozuvni bosing.")

    fun deleted(lang: Lang): String = lang.pick("Scan deleted.", "기록을 지웠어요.", "Yozuv o‘chirildi.")

    fun empty(lang: Lang): String = lang.pick("No scans yet.", "아직 기록이 없어요.", "Hali yozuvlar yo‘q.")
}
