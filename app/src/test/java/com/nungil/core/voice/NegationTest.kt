package com.nungil.core.voice

import com.nungil.contract.VoiceCommand
import com.nungil.core.devices.DeviceAsk
import com.nungil.core.ui.RecognizerPolicy
import com.nungil.core.walk.WalkCommands
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NegationTest {
    private fun nothing(said: String) {
        assertTrue("$said -> ${VoiceCommandParser.parse(said)}", VoiceCommandParser.parse(said) is VoiceCommand.Unknown)
        assertNull(said, WalkCommands.parse(said))
        assertNull(said, DeviceAsk.of(said))
    }

    @Test fun whatIsNotToBeDoneIsNotDone() {
        for (said in listOf(
            "mikrofonni o‘chirma", "navigatsiyani to‘xtatma", "navigatsiyani to‘xtatmang", "yo‘lni to‘xtatma", "borishni bekor qilma", "buni o‘chirma",
            "o‘chirma", "kalitni o‘chirma", "navigatsiyani boshlama", "shu joyni saqlama", "bosh sahifaga qaytma", "to‘xtama",
            "navigatsiyani to‘xtatish kerak emas",
        )) nothing(UzCommands.english(said))
        // As the recognizer wrote them down from the spoken voice (the emulator, 2026-12-20).
        for (said in listOf(
            "navigatsiyani to'xtatma", "buni uchirma", "mikrofonni uchirma", "bosh saxifaga qaytma", "borishini bekor qilma", "shu joyni saqlama", "to'xtama",
        )) nothing(UzCommands.english(said))
        for (said in listOf("don't delete it", "do not stop navigation", "don't stop", "please don't go home", "never delete this", "don't stop listening", "don't connect the glasses")) nothing(said)
        for (said in listOf("지우지 마", "멈추지 마세요", "안경 연결하지 마", "여기를 집으로 저장하지 마")) nothing(said)
    }

    @Test fun whatWasSaidAsADontStaysOne() {
        assertEquals(VoiceCommand.StopListening, VoiceCommandParser.parse("don't listen"))
        assertEquals(VoiceCommand.StopListening, VoiceCommandParser.parse("듣지 말아 줘"))
    }

    /** No phrase of the app's own may be lost to it. */
    @Test fun everyPhraseIsStillACommand() {
        val lost = UzPhrases.ALL.keys.filter { UzCommands.command(it) == null }
        assertEquals(emptyList<String>(), lost)
    }

    @Test fun aLetterOffIsStillUnderstood() {
        assertEquals("stop navigation", UzCommands.english("navigatsiyani to‘xtating"))
        assertEquals("stop navigation", UzCommands.english("navigatsiyani to‘xtat"))
    }

    @Test fun theDictionaryDoesNotHearTheCommandInsideADont() {
        for ((free, heard) in listOf("o'chirma" to "o'chir", "buni o'chirma" to "buni o'chir", "navigatsiyani to'xtatma" to "navigatsiyani to'xtat")) {
            assertEquals(listOf(free), UzGrammar.guesses(listOf(free, heard), heard))
        }
        assertEquals("don't delete it", RecognizerPolicy.choose(listOf("don't delete it", "delete it")) { it == "delete it" })
    }
}
