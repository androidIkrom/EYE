package com.nungil.core.walk

import com.nungil.contract.Lang

/**
 * Says that the phone is held too low: looking down at the feet it sees no wall until the last step
 * ([GridGeometry.reachM]). After [AFTER_MS], and again every [REMIND_MS] while it stays so.
 */
class PhoneTilt {
    private var since: Long? = null

    fun update(now: Long, reachM: Float?, lang: Lang): Alert? {
        if (reachM == null || reachM >= MIN_REACH_M) {
            since = null
            return null
        }
        val low = now - (since ?: now.also { since = it })
        if (low < AFTER_MS) return null
        return Alert(AlertKind.DEPTH, "phone:low:${(low - AFTER_MS) / REMIND_MS}", WalkPhrases.raisePhone(lang))
    }

    companion object {
        const val MIN_REACH_M = 2f
        const val AFTER_MS = 2_000L
        const val REMIND_MS = 20_000L
    }
}

/**
 * Whether walk mode still sees anything at all. When no picture has been worked out for [STALE_MS] (another app took
 * the camera, ARCore stopped, the work failed) there is nobody else to say it, and silence sounds like a clear way.
 */
class CameraWatch {
    enum class Event { LOST, BACK }

    private var expectedSince: Long? = null
    private var lostSaidAt: Long? = null
    private var restartedAt = 0L

    /** Told to be lost and not back yet. */
    val lost: Boolean get() = lostSaidAt != null

    /** Whether to start the camera anew now: once taken away it does not come back by itself (tried on the emulator). */
    fun shouldRestart(now: Long): Boolean {
        if (!lost || now - restartedAt < RESTART_MS) return false
        restartedAt = now
        return true
    }

    /** [expected]: the camera should be working now. [lastReportAt]: when the last picture was worked out. */
    fun update(now: Long, expected: Boolean, lastReportAt: Long): Event? {
        if (!expected) {
            expectedSince = null
            lostSaidAt = null
            return null
        }
        val since = expectedSince ?: now.also { expectedSince = it }
        val said = lostSaidAt
        if (said != null && now - lastReportAt < BACK_MS) {
            lostSaidAt = null
            return Event.BACK
        }
        // ARCore and the models take their time to start.
        if (now - lastReportAt < STALE_MS || lastReportAt < since && now - since < START_MS) return null
        if (said != null && now - said < REMIND_MS) return null
        lostSaidAt = now
        return Event.LOST
    }

    companion object {
        const val STALE_MS = 4_000L
        const val START_MS = 12_000L
        const val BACK_MS = 1_500L
        const val REMIND_MS = 30_000L

        /** Longer than the first picture takes after a start (6.5 s on the emulator), or no start would ever finish. */
        const val RESTART_MS = 15_000L
    }
}

/** One detected thing of a kind: where, how far (null: not measured) and how big in the picture. */
class HazardSeen(val zone: Zone, val metres: Float?, val area: Float)

/**
 * What to say of several things of one kind: the nearest one ahead and the nearest one beside, each a topic of its
 * own. As one topic, "person on your left" kept the same person silent for 12 s when they stepped in front, and the
 * biggest box alone hid a small car ahead behind a big parked one.
 */
object HazardPick {
    fun of(seen: List<HazardSeen>): List<HazardSeen> {
        val (ahead, beside) = seen.partition { it.zone == Zone.AHEAD }
        return listOfNotNull(nearest(ahead), nearest(beside))
    }

    private fun nearest(seen: List<HazardSeen>): HazardSeen? =
        seen.filter { it.metres != null }.minByOrNull { it.metres!! } ?: seen.maxByOrNull { it.area }

    fun topic(label: String, zone: Zone): String = if (zone == Zone.AHEAD) "hazard:$label:ahead" else "hazard:$label"
}

/**
 * A step or stairs is said when it is found and once more within [NEAR_STEPS] steps: said once only, the walker heard
 * of the stairs metres before and nothing at them. Two sentences, not one per step: each would cut off the last.
 */
object FloorWarning {
    const val NEAR_STEPS = 2

    /** Going down within this distance is felt too. */
    const val BUZZ_M = 1.5f

    fun key(change: FloorChange, level: Int): String = "floor:$change" + if (level <= NEAR_STEPS) ":near" else ""

    /** The distance that is felt, or null. */
    fun buzzM(reading: FloorReading?): Float? =
        reading?.takeIf { (it.change == FloorChange.DROP || it.change == FloorChange.STAIRS_DOWN) && it.distanceM <= BUZZ_M }?.distanceM
}
