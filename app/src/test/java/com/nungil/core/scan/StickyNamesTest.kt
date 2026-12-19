package com.nungil.core.scan

import com.nungil.contract.Box
import com.nungil.contract.Detection
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class StickyNamesTest {
    private val face = Box(0.4f, 0.2f, 0.6f, 0.8f)
    private val moved = Box(0.42f, 0.2f, 0.62f, 0.8f)
    private val elsewhere = Box(0f, 0f, 0.1f, 0.1f)

    private fun person(box: Box) = Detection("person", 0.9f, box)

    @Test fun tunedNumbers() {
        assertEquals(2, StickyNames.CONFIRM_HITS)
        assertEquals(15, StickyNames.FORGET_AFTER_FRAMES)
        assertEquals(0.3f, StickyNames.MIN_IOU)
    }

    @Test fun oneHitIsNotEnough() {
        val s = StickyNames()
        s.recognized(face, "Ali", isPerson = true)
        assertNull(s.apply(listOf(person(face))).single())
    }

    @Test fun twoHitsMakeTheNameStickToTheMovingBox() {
        val s = StickyNames()
        s.recognized(face, "Ali", isPerson = true)
        s.recognized(face, "Ali", isPerson = true)
        assertEquals(StickyNames.Sticky("Ali", true), s.apply(listOf(person(moved))).single())
        assertEquals(StickyNames.Sticky("Ali", true), s.apply(listOf(person(moved))).single())
    }

    @Test fun otherBoxesStayUnnamed() {
        val s = StickyNames()
        repeat(2) { s.recognized(face, "Ali", isPerson = true) }
        assertEquals(listOf(StickyNames.Sticky("Ali", true), null), s.apply(listOf(person(face), person(elsewhere))))
    }

    @Test fun aDifferentNameRestartsTheCount() {
        val s = StickyNames()
        repeat(2) { s.recognized(face, "Ali", isPerson = true) }
        s.recognized(face, "Mina", isPerson = true)
        assertNull(s.apply(listOf(person(face))).single())
    }

    @Test fun trackIsForgottenAfter15FramesUnseen() {
        val s = StickyNames()
        repeat(2) { s.recognized(face, "Ali", isPerson = true) }
        repeat(16) { s.apply(emptyList()) }
        assertNull(s.apply(listOf(person(face))).single())
    }

    /** Panning from a saved person to a laptop: the person's name went to the laptop, then a bottle (2026-10-19). */
    @Test fun aPersonsNameNeverGoesToAThing() {
        val s = StickyNames()
        repeat(2) { s.recognized(face, "My", isPerson = true) }
        assertEquals(StickyNames.Sticky("My", true), s.apply(listOf(person(face))).single())
        assertNull(s.apply(listOf(Detection("laptop", 0.9f, moved))).single())
    }

    @Test fun aThingsNameNeverGoesToAPerson() {
        val s = StickyNames()
        repeat(2) { s.recognized(face, "My bag", isPerson = false) }
        assertNull(s.apply(listOf(person(face))).single())
    }

    @Test fun aThingsNameStaysWithItsKind() {
        val s = StickyNames()
        repeat(2) { s.recognized(face, "My bottle", isPerson = false) }
        assertEquals(StickyNames.Sticky("My bottle", false), s.apply(listOf(Detection("bottle", 0.9f, face))).single())
        assertNull(s.apply(listOf(Detection("laptop", 0.9f, moved))).single())
        assertEquals(StickyNames.Sticky("My bottle", false), s.apply(listOf(Detection("bottle", 0.9f, moved))).single())
    }
}
