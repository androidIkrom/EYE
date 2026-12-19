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
}
