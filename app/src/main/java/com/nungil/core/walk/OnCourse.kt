package com.nungil.core.walk

import kotlin.math.abs

/**
 * When the phone comes to point along the way, for one short pulse: the walker turns until it is felt. Felt again only
 * after having pointed [OFF_DEG] away, so a hand that sways while walking does not make it tick all the time.
 */
class OnCourse {
    private var off = true

    /** [relativeDeg]: the way to go against where the phone points, -180..180. True when the pulse is to be given. */
    fun update(relativeDeg: Float): Boolean {
        if (abs(relativeDeg) >= OFF_DEG) off = true
        if (!off || abs(relativeDeg) > ON_DEG) return false
        off = false
        return true
    }

    fun reset() {
        off = true
    }

    companion object {
        const val ON_DEG = 15f
        const val OFF_DEG = 40f
    }
}
