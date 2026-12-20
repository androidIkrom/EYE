package com.nungil.core.lang

import kotlin.math.roundToInt

/** Uzbek endings on a name that is only known when it is said, and numbers the way they are written. */
object Uz {
    /** Direction: "Chorsu" gives "Chorsuga", "park" gives "parkka", "qishloq" gives "qishloqqa". */
    fun ga(word: String): String = word + when (word.trimEnd().lastOrNull()?.lowercaseChar()) {
        'k' -> "ka"
        'q' -> "qa"
        else -> "ga"
    }

    /** Object: "sumka" gives "sumkani". */
    fun ni(word: String): String = word + "ni"

    /** 1.2 as "1 kilometr 200 metr": the voice reads "1,2" as "one two". */
    fun kilometres(km: Double): String {
        val hundreds = (km * 10).roundToInt()
        return listOfNotNull("${hundreds / 10} kilometr".takeIf { hundreds >= 10 }, "${hundreds % 10 * 100} metr".takeIf { hundreds % 10 > 0 })
            .joinToString(" ")
    }

    /** 150 as "1 metr 50 santimetr". */
    fun centimetres(cm: Int): String =
        listOfNotNull("${cm / 100} metr".takeIf { cm >= 100 }, "${cm % 100} santimetr".takeIf { cm % 100 > 0 || cm < 100 }).joinToString(" ")

    /** "-3" as "minus 3": a voice may read the sign as a pause. */
    fun signed(value: Int): String = if (value < 0) "minus ${-value}" else "$value"

    fun cap(text: String): String = text.replaceFirstChar { it.uppercase() }

    /**
     * [text] for the Uzbek voice, with what she reads wrong written as it sounds (heard from Dilnavoz, 2026-12-19): "Eye"
     * is "ay"; capitals without a vowel ("TTZ", "QR") she says as one word nobody knows, so they are spelled out; "°" she
     * leaves out.
     */
    fun spoken(text: String): String = text.replace(EYE, "ay")
        .replace(BLUETOOTH, "blutuz")
        .replace(WIFI, "vayfay")
        .replace(DEGREES, " daraja")
        .replace(NUMBER, "raqam ")
        .replace(MIRZO, "Mirzo Ulug")
        .replace(INITIAL) { letters(it.groupValues[1].uppercase()) + " " }
        .replace(CAPITALS) { m -> FOREIGN[m.value] ?: if (spelled(m.value)) letters(m.value) else m.value }

    private val EYE = Regex("""\beye\b""", RegexOption.IGNORE_CASE)

    /** Read letter by letter otherwise: "u beton ot". */
    private val BLUETOOTH = Regex("""\bbluetooth""", RegexOption.IGNORE_CASE)
    private val WIFI = Regex("""\bwi-?fi\b""", RegexOption.IGNORE_CASE)
    private val DEGREES = Regex("""\s*°C?""")

    /** "Dori-Darmon №20": she leaves the sign out. */
    private val NUMBER = Regex("""№\s*""")

    private val MIRZO = Regex("""\bM\.\s*Ulug""")

    /** "M. Yusuf ko‘chasi": "M." is read as "men", "I". */
    private val INITIAL = Regex("""(?<![\p{L}\p{N}])(Sh|Ch|[A-Z])\.\s*(?=[A-Z]\p{Ll})""")
    private val CAPITALS = Regex("""(?<![\p{L}\p{N}])[A-Z]{2,5}(?!\p{L})""")

    /** Known by their foreign names, or as a word. */
    private val FOREIGN = mapOf(
        "GPS" to "ji pi es", "GPU" to "ji pi yu", "CPU" to "si pi yu", "QR" to "kyu ar", "AR" to "ey ar", "AI" to "ey ay", "IT" to "ay ti",
        "USB" to "yu es bi", "TV" to "ti vi", "OXY" to "oksi",
    )

    /** "TTZ" and "NBU" are said letter by letter, "TATU" and "MUM" as words; "XX" is a Roman number. */
    private fun spelled(word: String): Boolean =
        word.any { it !in "XVI" } && (word.none { it in VOWELS } || word.length == 3 && word[0] !in VOWELS && word[1] !in VOWELS)

    private fun letters(word: String): String = word.replace("SH", "Ş").replace("CH", "Ç").map { LETTERS[it] ?: "$it" }.joinToString(" ")

    private const val VOWELS = "AEIOU"

    /** The names of the letters; "Ş" and "Ç" stand for the pairs "SH" and "CH". */
    private val LETTERS = mapOf(
        'A' to "a", 'B' to "be", 'C' to "se", 'D' to "de", 'E' to "e", 'F' to "ef", 'G' to "ge", 'H' to "ha", 'I' to "i", 'J' to "je", 'K' to "ka",
        'L' to "el", 'M' to "em", 'N' to "en", 'O' to "o", 'P' to "pe", 'Q' to "qa", 'R' to "er", 'S' to "es", 'T' to "te", 'U' to "u", 'V' to "ve",
        'W' to "ve", 'X' to "xa", 'Y' to "ye", 'Z' to "ze", 'Ş' to "she", 'Ç' to "che",
    )
}
