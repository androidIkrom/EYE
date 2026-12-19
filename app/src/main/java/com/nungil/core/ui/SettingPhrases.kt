package com.nungil.core.ui

import com.nungil.contract.Compute
import com.nungil.contract.Lang
import com.nungil.contract.ModelChoice
import com.nungil.contract.SettingChange

/** What the app says back after a setting changed by voice. */
object SettingPhrases {
    /** [nextTime]: a camera screen is open; the model and the processor are taken when a scan starts. */
    fun done(change: SettingChange, lang: Lang, nextTime: Boolean = false): String {
        val ko = lang == Lang.KO
        val text = when (change) {
            is SettingChange.Model -> if (lang == Lang.UZ) "Model: ${modelUz(change.choice)}." else if (ko) "모델: ${modelKo(change.choice)}." else "Model: ${if (change.choice == ModelChoice.YOLO) "YOLO26" else change.choice.name.lowercase()}."
            is SettingChange.Compute -> lang.pick(
                "Processor: ${computeName(change.compute)}.",
                "프로세서: ${computeName(change.compute)}.",
                "Protsessor: ${computeName(change.compute)}.",
            )
            is SettingChange.Speech -> onOff(change.on, lang, "Speaking results", "결과 말하기", "Natijalarni aytish")
            is SettingChange.Colors -> onOff(change.on, lang, "Colours", "색 말하기", "Ranglarni aytish")
            is SettingChange.HighContrast -> onOff(change.on, lang, "High contrast", "고대비", "Yuqori kontrast")
            is SettingChange.VoiceGuide -> onOff(change.on, lang, "Reading what you touch", "터치하면 읽어주기", "Bosilgan joyni o‘qish")
            // Said with the values it went from and to: sureness().
            is SettingChange.Sureness -> lang.pick("Sureness changed.", "확신을 바꿨어요.", "Ishonch darajasi o‘zgardi.")
        }
        if (!nextTime) return text
        return text + lang.pick(" From the next scan.", " 다음 스캔부터 적용돼요.", " Keyingi skanerdan boshlab.")
    }

    /** After "more sure", "less sure" or "sureness 50": the new percent, and what it means. */
    fun sureness(fromPercent: Int, toPercent: Int, lang: Lang): String {
        val ko = lang == Lang.KO
        val top = SettingsMath.SLIDER_TO.toInt()
        val bottom = SettingsMath.SLIDER_FROM.toInt()
        return when {
            toPercent > fromPercent -> lang.pick(
                "Sureness $toPercent percent: fewer things, more sure.",
                "확신 $toPercent%: 더 적게, 더 확실하게 말해요.",
                "Ishonch $toPercent foiz: kamroq, lekin aniqroq aytaman.",
            )
            toPercent < fromPercent -> lang.pick(
                "Sureness $toPercent percent: more things, some may be wrong.",
                "확신 $toPercent%: 더 많이 말해요. 틀릴 수도 있어요.",
                "Ishonch $toPercent foiz: ko‘proq aytaman, ba’zilari xato bo‘lishi mumkin.",
            )
            toPercent >= top -> lang.pick("Already the most sure: $toPercent percent.", "이미 가장 확실해요: $toPercent%.", "Ishonch allaqachon eng yuqori: $toPercent foiz.")
            toPercent <= bottom -> lang.pick(
                "Already the least sure: $toPercent percent.",
                "이미 가장 덜 확실해요: $toPercent%.",
                "Ishonch allaqachon eng past: $toPercent foiz.",
            )
            else -> lang.pick("Sureness is $toPercent percent.", "확신은 $toPercent%예요.", "Ishonch $toPercent foiz.")
        }
    }

    private fun onOff(on: Boolean, lang: Lang, en: String, ko: String, uz: String) =
        if (on) lang.pick("$en on.", "$ko 켰어요.", "$uz yoqildi.") else lang.pick("$en off.", "$ko 껐어요.", "$uz o‘chirildi.")

    private fun modelUz(m: ModelChoice) = when (m) {
        ModelChoice.LIGHT -> "yengil"
        ModelChoice.FAST -> "tez"
        ModelChoice.ACCURATE -> "aniq"
        ModelChoice.YOLO -> "YOLO26"
    }

    private fun modelKo(m: ModelChoice) = when (m) {
        ModelChoice.LIGHT -> "가벼움"
        ModelChoice.FAST -> "빠름"
        ModelChoice.ACCURATE -> "정확"
        ModelChoice.YOLO -> "욜로"
    }

    private fun computeName(c: Compute) = c.name
}
