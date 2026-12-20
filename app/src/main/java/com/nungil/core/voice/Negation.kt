package com.nungil.core.voice

/**
 * "Don't delete it", "to‘xtatma", "지우지 마": what is not to be done. The parsers look for words, and found the command
 * in it: "don't stop the navigation" stopped it, and "buni o‘chirma" was the second "delete" that deletes (the review,
 * 2026-12-20). Better not understood than done.
 */
object Negation {
    private val ABOUT_SOMEBODY = setOf("i", "we", "they")
    private val KO = Regex("지(마|마요|마세요|마라|말아|말고|말아요|말아줘|말아줘요|말아주세요|말아라)$")

    /** English and Korean. "I don't know" is no order. */
    fun of(text: String): Boolean {
        val w = text.lowercase().replace("'", "").replace("’", "").split(Regex("[^\\p{L}\\p{N}]+")).filter { it.isNotEmpty() }
        val at = w.indices.firstOrNull { w[it] == "dont" || w[it] == "never" || w[it] == "do" && w.getOrNull(it + 1) == "not" }
        // "Never mind" and "don't" alone are answers, not orders.
        if (at != null) {
            val rest = w.drop(at + if (w[at] == "do") 2 else 1).filter { it != "please" }
            return rest.isNotEmpty() && rest != listOf("mind") && w.getOrNull(at - 1) !in ABOUT_SOMEBODY
        }
        return KO.containsMatchIn(w.joinToString(""))
    }

    private val UZ = Regex("(ma|mang|manglar|magin|masin|masinlar|maylik|may|maydi|mayman|masdan|maslik|masligi)$")
    private val UZ_NEED = setOf("emas", "kerakmas", "shartmas")

    /** Uzbek, its words without apostrophes: the verb is last and says it itself ("ochirma", "toxtatmang"), or "kerak emas" does. */
    fun ofUzbek(words: List<String>): Boolean {
        val last = words.lastOrNull { it !in AFTER } ?: return false
        return words.any { it in UZ_NEED } || last.length >= UZ_MIN && UZ.containsMatchIn(last)
    }

    private val AFTER = setOf("iltimos", "endi", "hozir", "yana")
    private const val UZ_MIN = 4
}
