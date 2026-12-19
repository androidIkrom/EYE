package com.nungil.contract

/** Language for UI strings, speech output and speech input. */
enum class Lang(val tag: String, val speechTag: String) {
    EN("en", "en-US"),
    KO("ko", "ko-KR"),
    UZ("uz", "uz-UZ");

    /** The text of this language. */
    fun pick(en: String, ko: String, uz: String): String = when (this) {
        EN -> en
        KO -> ko
        UZ -> uz
    }

    companion object {
        /** "ko", "ko-KR", "ko_KR" map to KO, "uz", "uz-UZ", "uz-Latn-UZ" to UZ; everything else (and null) maps to EN. */
        fun fromTag(tag: String?): Lang = when {
            tag == null -> EN
            tag.lowercase().startsWith("ko") -> KO
            tag.lowercase().startsWith("uz") -> UZ
            else -> EN
        }
    }
}
