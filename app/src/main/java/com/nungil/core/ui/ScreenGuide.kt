package com.nungil.core.ui

import com.nungil.contract.Lang

enum class ControlKind { BUTTON, SWITCH, SLIDER, TEXT_FIELD, TEXT }

/** One control on screen; [checked] is null for controls without an on/off state. */
data class GuideItem(
    val label: String,
    val kind: ControlKind,
    val checked: Boolean?,
    val enabled: Boolean,
    val centerX: Float,
    val centerY: Float,
)

/** Words for the voice guide: "tap a control to hear it, tap empty space to hear the whole screen". */
object ScreenGuide {
    const val MAX_ITEMS = 12

    private val positionsEn = arrayOf("top left", "top", "top right", "left", "middle", "right", "bottom left", "bottom", "bottom right")
    private val positionsKo = arrayOf("왼쪽 위", "위", "오른쪽 위", "왼쪽", "가운데", "오른쪽", "왼쪽 아래", "아래", "오른쪽 아래")

    private val positionsUz = arrayOf("tepada chapda", "tepada", "tepada o‘ngda", "chapda", "o‘rtada", "o‘ngda", "pastda chapda", "pastda", "pastda o‘ngda")

    fun position(x: Float, y: Float, width: Float, height: Float, lang: Lang): String {
        fun third(v: Float, size: Float) = when {
            v < size / 3f -> 0
            v < size * 2f / 3f -> 1
            else -> 2
        }
        val i = third(y, height) * 3 + third(x, width)
        return when (lang) {
            Lang.EN -> positionsEn
            Lang.KO -> positionsKo
            Lang.UZ -> positionsUz
        }[i]
    }

    fun describeControl(label: String, kind: ControlKind, checked: Boolean?, enabled: Boolean, lang: Lang): String {
        val ko = lang == Lang.KO
        // "Saturday., button" makes the voice stop dead between the two marks.
        val parts = mutableListOf(label.trimEnd('.', ' '))
        when (kind) {
            ControlKind.BUTTON -> parts += lang.pick("button", "버튼", "tugma")
            ControlKind.SWITCH -> parts += lang.pick("switch", "스위치", "almashtirgich")
            ControlKind.SLIDER -> parts += lang.pick("slider", "슬라이더", "surgich")
            ControlKind.TEXT_FIELD -> parts += lang.pick("text box", "입력창", "matn maydoni")
            ControlKind.TEXT -> Unit
        }
        if (checked != null) {
            parts += if (kind == ControlKind.SWITCH) {
                if (checked) (lang.pick("on", "켜짐", "yoqilgan")) else (lang.pick("off", "꺼짐", "o‘chirilgan"))
            } else {
                if (checked) (lang.pick("selected", "선택됨", "tanlangan")) else (lang.pick("not selected", "선택 안 됨", "tanlanmagan"))
            }
        }
        if (!enabled) parts += lang.pick("unavailable", "사용할 수 없음", "hozir ishlamaydi")
        return parts.joinToString(", ")
    }

    fun summary(items: List<GuideItem>, width: Float, height: Float, lang: Lang): String {
        val ko = lang == Lang.KO
        if (items.isEmpty()) return lang.pick("Nothing to press on this screen.", "이 화면에는 누를 것이 없어요.", "Bu ekranda bosiladigan narsa yo‘q.")
        val head = when {
            lang == Lang.UZ -> "Bu ekranda ${items.size} ta element bor."
            ko -> "이 화면에는 항목이 ${items.size}개 있어요."
            items.size == 1 -> "This screen has 1 control."
            else -> "This screen has ${items.size} controls."
        }
        val shown = items.take(MAX_ITEMS).map {
            describeControl(it.label, it.kind, it.checked, it.enabled, lang) + ", " +
                position(it.centerX, it.centerY, width, height, lang) + "."
        }
        val rest = items.size - MAX_ITEMS
        val tail = if (rest > 0) listOf(lang.pick("And $rest more.", "외 ${rest}개.", "Va yana $rest ta.")) else emptyList()
        return (listOf(head) + shown + tail).joinToString(" ")
    }
}
