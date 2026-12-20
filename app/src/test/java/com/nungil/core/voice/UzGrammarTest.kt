package com.nungil.core.voice

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class UzGrammarTest {
    private fun chosen(free: List<String>, heard: String): String =
        UzGrammar.guesses(free, heard).map { UzCommands.english(it) to it }.firstOrNull { (english, said) -> english != said }?.first ?: "-"

    /** Every phrase it listens for has to do something, or it is a trap. */
    @Test fun everyPhraseIsACommand() {
        val dead = UzGrammar.said().filter { it != UzGrammar.WAKE && UzCommands.command(it.removePrefix("ay ")) == null }
        assertEquals(emptyList<String>(), dead)
    }

    @Test fun theDictionaryIsAJsonListOfPlainWords() {
        val json = UzGrammar.json()
        assertTrue(json.startsWith("[\"") && json.endsWith("\"[unk]\"]"))
        assertTrue(UzGrammar.phrases().all { phrase -> phrase.all { it in 'a'..'z' || it == ' ' || it == '\'' } })
        // A word the model does not have is listened for as two that it has.
        assertTrue("saqlangan lar" in UzGrammar.phrases() && "saqlanganlar" !in UzGrammar.phrases())
    }

    /** As the two recognizers wrote them (2026-12-19). */
    @Test fun aMisheardCommandIsFound() {
        assertEquals("what is this", chosen(listOf("va bu nima", "bu nimani"), "bu nima"))
        assertEquals("delete ovozing without the dictionary", "delete ovozing", UzCommands.english("ovozingni o'chir"))
        assertEquals("stop listening", chosen(listOf("ovozingni o'chir"), "ovozni o'chir"))
        assertEquals("saved", chosen(listOf("sallangan lar"), "saqlangan lar"))
        assertEquals("bus 23", chosen(listOf("yigirma uchinchi aftobus"), "yigirma uchinchi avtobus"))
    }

    @Test fun talkIsNotACommand() {
        for ((free, heard) in listOf(
            "kim himmatiga va talab" to "kim o'qima divan top", "jarohatlanganlar shifoxonaga olib borilgan" to "necha rahmat kerak shifoxona ga olib bor",
            "oklend" to "o'qi", "shuhrat qoldirolmaymiz" to "nima yozilgan", "statistika" to "[unk]", "shirin" to "ha [unk]", "kamola" to "",
        )) {
            assertEquals(listOf(free), UzGrammar.guesses(listOf(free), heard))
        }
    }

    @Test fun eyeAloneIsNoLowerGuess() {
        assertEquals(listOf("aytish", "ayting"), UzGrammar.guesses(listOf("aytish", "ayt", "ayting"), "[unk]"))
        assertEquals("eye", chosen(listOf("ayt", "ay"), "[unk]"))
        assertEquals("eye", chosen(listOf("a"), "ay"))
        assertEquals("a word like it", "-", chosen(listOf("hay"), "ay"))
    }

    /** A screen that waits for a name takes the first guess. */
    @Test fun aNameStaysFirst() {
        assertEquals("sanam", UzGrammar.guesses(listOf("sanam", "sana"), "sana").first())
        assertEquals("yostiqchamni top", UzGrammar.guesses(listOf("yostiqchamni top"), "yostig'im ni top").first())
    }
}
