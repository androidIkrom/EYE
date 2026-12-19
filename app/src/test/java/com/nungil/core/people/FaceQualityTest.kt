package com.nungil.core.people

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FaceQualityTest {
    @Test fun goodFace() = assertTrue(FaceQuality.usable(40, 0f, 0f))

    @Test fun tooSmall() = assertFalse(FaceQuality.usable(39, 0f, 0f))

    @Test fun samplesMustBeBigger() {
        assertFalse(FaceQuality.usable(63, 0f, 0f, FaceQuality.SAMPLE_MIN_SIZE_PX))
        assertTrue(FaceQuality.usable(64, 0f, 0f, FaceQuality.SAMPLE_MIN_SIZE_PX))
    }

    @Test fun yawLimit() {
        assertTrue(FaceQuality.usable(100, 35f, 0f))
        assertFalse(FaceQuality.usable(100, -35.1f, 0f))
    }

    @Test fun pitchLimit() {
        assertTrue(FaceQuality.usable(100, 0f, -25f))
        assertFalse(FaceQuality.usable(100, 0f, 25.1f))
    }

    @Test fun whyNotSaysWhatIsWrong() {
        assertNull(FaceQuality.whyNot(40, 35f, -25f))
        assertEquals("small 32 px", FaceQuality.whyNot(32, 0f, 0f))
        assertEquals("turned 40", FaceQuality.whyNot(100, -40.2f, 0f))
        assertEquals("tilted 31", FaceQuality.whyNot(100, 0f, 30.6f))
        // Too small comes first: a far face is also often turned.
        assertEquals("small 30 px", FaceQuality.whyNot(30, 50f, 30f))
    }
}
