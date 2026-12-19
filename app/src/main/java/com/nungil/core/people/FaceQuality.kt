package com.nungil.core.people

import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Faces too small or turned too far give embeddings that match the wrong person; skip them. A face is recognised
 * from [MIN_SIZE_PX] (FaceDistanceTest: a saved person still scored 0.62-0.76 at 40-56 px, and twelve strangers
 * scored no higher there than near, at most 0.43; 64 px, the limit until 2026-10-18, is about 1.2 m away on the
 * phone) and saved as a sample only from [SAMPLE_MIN_SIZE_PX].
 */
object FaceQuality {
    const val MIN_SIZE_PX = 40
    const val SAMPLE_MIN_SIZE_PX = 64
    const val MAX_YAW_DEG = 35f
    const val MAX_PITCH_DEG = 25f

    /** [sizePx] is the smaller side of the face box in frame pixels; angles are ML Kit's Euler Y and X. */
    fun usable(sizePx: Int, yawDeg: Float, pitchDeg: Float, minSizePx: Int = MIN_SIZE_PX): Boolean =
        whyNot(sizePx, yawDeg, pitchDeg, minSizePx) == null

    /** Why the face is skipped, for the log ("small 52 px", "turned 40", "tilted 31"), or null when it is usable. */
    fun whyNot(sizePx: Int, yawDeg: Float, pitchDeg: Float, minSizePx: Int = MIN_SIZE_PX): String? = when {
        sizePx < minSizePx -> "small $sizePx px"
        abs(yawDeg) > MAX_YAW_DEG -> "turned ${abs(yawDeg).roundToInt()}"
        abs(pitchDeg) > MAX_PITCH_DEG -> "tilted ${abs(pitchDeg).roundToInt()}"
        else -> null
    }
}
