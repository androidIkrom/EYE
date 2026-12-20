package com.nungil.core.walk

import com.nungil.contract.Lang
import com.nungil.core.ui.Announcer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class WalkWatchTest {
    @Test fun aPhoneHeldLowIsToldNowAndThen() {
        val tilt = PhoneTilt()
        val said = (0L..45_000L step 100L).mapNotNull { tilt.update(it, 1f, Lang.UZ)?.key }.distinct()
        assertEquals(listOf("phone:low:0", "phone:low:1", "phone:low:2"), said)
        assertNull(tilt.update(45_100, 5f, Lang.UZ))
        assertNull("a glance down is nothing", tilt.update(45_200, 1f, Lang.UZ))
    }

    private fun events(watch: CameraWatch, times: LongProgression, expected: Boolean = true, report: (Long) -> Long) =
        times.mapNotNull { t -> watch.update(t, expected, report(t))?.let { t to it } }

    @Test fun aCameraThatStopsIsToldAndSoIsItsReturn() {
        val watch = CameraWatch()
        assertEquals(emptyList<Any>(), events(watch, 100_000L..110_000L step 500L) { it })
        // The last picture at 110 s; pictures again from 150 s.
        val seen = events(watch, 110_500L..155_000L step 500L) { if (it < 150_000L) 110_000L else it }
        assertEquals(
            listOf(114_000L to CameraWatch.Event.LOST, 144_000L to CameraWatch.Event.LOST, 150_000L to CameraWatch.Event.BACK),
            seen,
        )
    }

    @Test fun aLostCameraIsStartedAgainUntilItIsBack() {
        val watch = CameraWatch()
        val restarts = (100_000L..150_000L step 1_000L).filter { t ->
            watch.update(t, true, if (t < 140_000L) 100_000L else t)
            watch.shouldRestart(t)
        }
        assertEquals(listOf(104_000L, 119_000L, 134_000L), restarts)
        assertEquals(false, watch.lost)
    }

    @Test fun theCameraMayTakeItsTimeToStart() {
        val watch = CameraWatch()
        assertEquals(listOf(112_000L to CameraWatch.Event.LOST), events(watch, 100_000L..115_000L step 500L) { 0L })
        assertEquals(emptyList<Any>(), events(CameraWatch(), 100_000L..200_000L step 500L, expected = false) { 0L })
    }

    @Test fun thePersonAheadIsToldThoughOneIsBeside() {
        val big = HazardSeen(Zone.LEFT, null, 0.5f)
        val ahead = HazardSeen(Zone.AHEAD, null, 0.1f)
        assertEquals(listOf(ahead, big), HazardPick.of(listOf(big, ahead)))
        val near = HazardSeen(Zone.AHEAD, 1.5f, 0.05f)
        assertEquals(listOf(near), HazardPick.of(listOf(HazardSeen(Zone.AHEAD, 4f, 0.3f), near)))

        // "Person on your left", and 5 s later the same person in front.
        val announcer = Announcer(Announcer.WALK)
        fun person(zone: Zone) =
            Alert(AlertKind.HAZARD, "hazard:person:$zone", "Person $zone.", topic = HazardPick.topic("person", zone), ahead = zone == Zone.AHEAD).toNotice()
        assertEquals("hazard:person:LEFT", announcer.choose(0, listOf(person(Zone.LEFT)))?.key)
        assertEquals("hazard:person:AHEAD", announcer.choose(5_000, listOf(person(Zone.AHEAD)))?.key)
    }

    /** Stairs found 6 steps away and walked to: said far off, and again at them. */
    @Test fun stairsAreToldAgainAtTheStairs() {
        val announcer = Announcer(Announcer.WALK)
        val said = (6 downTo 0).flatMap { steps -> (0 until 6).map { steps to (6 - steps) * 600L + it * 100L } }.mapNotNull { (steps, at) ->
            val alert = Alert(
                AlertKind.FLOOR, FloorWarning.key(FloorChange.STAIRS_DOWN, steps), "Stairs going down, $steps.", topic = "floor", level = steps, ahead = true,
            )
            announcer.choose(at, listOf(alert.toNotice()))?.let { steps }
        }
        assertEquals(listOf(6, 2), said)
    }

    @Test fun onlyAWayDownIsFelt() {
        assertEquals(1f, FloorWarning.buzzM(FloorReading(FloorChange.DROP, 1f)))
        assertEquals(1.4f, FloorWarning.buzzM(FloorReading(FloorChange.STAIRS_DOWN, 1.4f)))
        assertNull(FloorWarning.buzzM(FloorReading(FloorChange.STAIRS_DOWN, 2f)))
        assertNull(FloorWarning.buzzM(FloorReading(FloorChange.STEP_UP, 1f)))
        assertNull(FloorWarning.buzzM(null))
    }

    @Test fun aLostGpsIsToldOnceAndIsBackOnlyWhenSteady() {
        val watch = FixWatch()
        fun run(times: LongProgression, fix: (Long) -> Long?) = times.mapNotNull { t -> watch.update(t, fix(t))?.let { t to it } }
        // Standing still: a fix every second.
        assertEquals(emptyList<Any>(), run(0L..60_000L step 200L) { it / 1000 * 1000 })
        assertEquals(listOf(75_200L to FixWatch.Event.LOST), run(60_200L..100_000L step 200L) { 60_000L })
        // One fix now and then is not "back".
        assertEquals(emptyList<Any>(), run(100_200L..130_000L step 200L) { it / 15_000 * 15_000 })
        assertEquals(listOf(135_200L to FixWatch.Event.BACK), run(130_200L..140_000L step 200L) { it / 1000 * 1000 })
        assertEquals(false, watch.lost)
    }
}
