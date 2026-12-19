package com.nungil.core.items

import com.nungil.contract.Box
import com.nungil.contract.Detection
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ThingKindTest {
    private fun d(label: String, score: Float, l: Float, t: Float, r: Float, b: Float) = Detection(label, score, Box(l, t, r, b))

    @Test fun theSurestThingOverTheMiddle() {
        val kind = ThingKind.of(
            listOf(
                d("cup", 0.9f, 0f, 0f, 0.3f, 0.3f),
                d("bottle", 0.6f, 0.3f, 0.1f, 0.7f, 0.9f),
                d("vase", 0.55f, 0.35f, 0.2f, 0.65f, 0.8f),
            ),
        )
        assertEquals("bottle", kind)
    }

    @Test fun nothingSureOverTheMiddleIsNoKind() {
        assertNull(ThingKind.of(emptyList()))
        assertNull(ThingKind.of(listOf(d("bottle", 0.45f, 0.3f, 0.1f, 0.7f, 0.9f))))
        assertNull(ThingKind.of(listOf(d("bottle", 0.9f, 0f, 0f, 0.4f, 0.4f))))
    }

    @Test fun peopleAndWhatThingsStandOnAreNoKind() {
        // A charger photographed on the table: the table is over the middle, the charger is no kind of thing.
        for (label in listOf("person", "dining table", "bed", "couch", "bench", "chair")) {
            assertNull(label, ThingKind.of(listOf(d(label, 0.9f, 0f, 0f, 1f, 1f))))
        }
        assertEquals("mouse", ThingKind.of(listOf(d("dining table", 0.9f, 0f, 0f, 1f, 1f), d("mouse", 0.7f, 0.4f, 0.4f, 0.6f, 0.6f))))
    }
}
