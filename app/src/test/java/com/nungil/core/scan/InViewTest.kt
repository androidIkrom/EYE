package com.nungil.core.scan

import com.nungil.contract.Box
import com.nungil.contract.Detection
import org.junit.Assert.assertEquals
import org.junit.Test

class InViewTest {
    private val middle = Box(0.3f, 0.2f, 0.7f, 0.8f)
    private val atRightEdge = Box(0.4f, 0.1f, 1f, 1f)

    @Test fun boxesHalfOutOfViewAreLeftOut() {
        val d = listOf(Detection("cup", 0.9f, middle), Detection("cup", 0.9f, atRightEdge))
        assertEquals(listOf(0), InView.keep(d, listOf(null, null)))
    }

    /** A selfie close up: the person's box touched the right edge, the face was named, and nothing was said (2026-10-19). */
    @Test fun aPersonNamedByTheirFaceIsKeptAtTheEdge() {
        val d = listOf(Detection("person", 0.9f, atRightEdge))
        assertEquals(listOf(0), InView.keep(d, listOf(StickyNames.Sticky("My", true))))
    }

    @Test fun anUnnamedPersonAtTheEdgeIsLeftOut() {
        val d = listOf(Detection("person", 0.9f, atRightEdge))
        assertEquals(emptyList<Int>(), InView.keep(d, listOf(null)))
    }

    @Test fun aNamedThingAtTheEdgeIsLeftOut() {
        val d = listOf(Detection("bottle", 0.9f, atRightEdge))
        assertEquals(emptyList<Int>(), InView.keep(d, listOf(StickyNames.Sticky("My bottle", false))))
    }
}
