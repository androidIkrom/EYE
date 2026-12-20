package com.nungil.core.devices

import com.nungil.core.voice.Negation

/**
 * Commands and questions about the glasses and the headphones, on any screen. Only whole sentences count: "find my
 * glasses" looks for a pair of glasses on the table.
 */
enum class DeviceAsk {
    /** Open the devices screen. */
    PAGE,
    GLASSES_ON, GLASSES_OFF, GLASSES_STATE,

    /** Connect headphones: the phone's own Bluetooth screen. */
    HEADSET_CONNECT, HEADSET_STATE,
    HEADSET_MIC, PHONE_MIC;

    companion object {
        private val FILLERS = setOf("the", "my", "please", "a", "an", "now", "hey", "ok", "okay", "to", "can", "you")
        private val GLASSES = setOf("glasses", "glass", "smartglasses")
        private val HEADSET = setOf("headphones", "headphone", "headset", "earphones", "earphone", "earbuds", "earbud", "bluetooth")

        fun of(text: String): DeviceAsk? {
            if (Negation.of(text)) return null
            if (text.any { it in '가'..'힣' }) return ofKorean(text)
            val w = text.lowercase().split(Regex("[^\\p{L}\\p{N}]+")).filter { it.isNotEmpty() && it !in FILLERS }
                .map { if (it in GLASSES) "glasses" else if (it in HEADSET) "headset" else it }
            return when (w.joinToString(" ")) {
                "devices", "open devices", "device settings", "show devices", "connected devices" -> PAGE
                "connect glasses", "use glasses", "glasses on", "turn on glasses", "glasses camera", "use glasses camera",
                "switch glasses camera", "connect smart glasses",
                -> GLASSES_ON
                "disconnect glasses", "glasses off", "turn off glasses", "phone camera", "use phone camera", "switch phone camera",
                "stop using glasses",
                -> GLASSES_OFF
                "are glasses connected", "is glasses connected", "glasses connected", "glasses status", "are glasses working",
                "glasses working", "test glasses", "check glasses",
                -> GLASSES_STATE
                "connect headset", "headset", "open headset", "headset settings", "open headset settings", "pair headset",
                "turn on headset",
                -> HEADSET_CONNECT
                "are headset connected", "is headset connected", "headset connected", "headset status", "test headset", "check headset",
                -> HEADSET_STATE
                "use headset microphone", "headset microphone", "use headset mic", "headset mic" -> HEADSET_MIC
                "use phone microphone", "phone microphone", "use phone mic", "phone mic" -> PHONE_MIC
                else -> null
            }
        }

        /** Without spaces: the recognizer spaces Korean its own way. Looking for a pair of glasses is none of these. */
        private fun ofKorean(text: String): DeviceAsk? {
            val t = text.filter { it.isLetterOrDigit() }
            if (t.length > KO_MAX || listOf("찾아", "어디", "저장").any { it in t }) return null
            val glasses = "안경" in t
            val headset = listOf("이어폰", "헤드폰", "헤드셋", "블루투스").any { it in t }
            val mic = "마이크" in t
            return when {
                t in setOf("기기", "기기연결", "기기설정", "연결된기기") -> PAGE
                mic && headset -> HEADSET_MIC
                mic && "휴대폰" in t -> PHONE_MIC
                t.startsWith("휴대폰카메라") -> GLASSES_OFF
                glasses && listOf("연결됐", "연결되", "상태", "확인").any { it in t } -> GLASSES_STATE
                glasses && listOf("꺼", "끊어", "해제").any { it in t } -> GLASSES_OFF
                glasses && listOf("연결", "켜", "카메라").any { it in t } -> GLASSES_ON
                headset && listOf("연결됐", "연결되", "상태", "확인").any { it in t } -> HEADSET_STATE
                headset && listOf("연결", "켜", "설정").any { it in t } -> HEADSET_CONNECT
                else -> null
            }
        }

        private const val KO_MAX = 16
    }
}
