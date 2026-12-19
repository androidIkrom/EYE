package com.nungil.core.voice

import org.junit.Assert.assertEquals
import org.junit.Test

class VoskResultTest {
    @Test fun guessesBestFirstWithoutRepeatsAndNoise() {
        val json = """{"alternatives": [{"confidence": 210.1, "text": "jonli skaner"}, {"confidence": 209.0, "text": " jonli  skaner "},
            {"confidence": 1.0, "text": "[unk]"}, {"confidence": 0.5, "text": "jonli [unk] kamera"}]}"""
        assertEquals(listOf("jonli skaner", "jonli kamera"), VoskResult.guesses(json))
    }

    @Test fun plainResultAndSilence() {
        assertEquals(listOf("ha"), VoskResult.guesses("""{"text": "ha"}"""))
        assertEquals(emptyList<String>(), VoskResult.guesses("""{"text": ""}"""))
        assertEquals(emptyList<String>(), VoskResult.guesses("""{"alternatives": [{"confidence": 0.0, "text": ""}]}"""))
        assertEquals(emptyList<String>(), VoskResult.guesses("no json"))
    }

    @Test fun partial() {
        assertEquals("eng yaqin", VoskResult.partial("""{"partial": "eng yaqin"}"""))
        assertEquals("", VoskResult.partial("""{"partial": ""}"""))
        assertEquals("", VoskResult.partial("{"))
    }
}
