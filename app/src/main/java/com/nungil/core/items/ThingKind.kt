package com.nungil.core.items

import com.nungil.contract.Detection

/**
 * What kind of thing a saved item is, as the detector names it, from the detections on its saved photo (the
 * square it was held in, the thing in the middle): the surest one at [MIN_SCORE] or more over the photo's middle.
 * None for a thing the detector has no name for (a charger), and never a person or what things stand on: a charger
 * on the table must not be found as "the table". Find runs the detector for an item with a kind (2026-10-18).
 */
object ThingKind {
    const val MIN_SCORE = 0.5f

    /** Over the middle, but not the thing itself. */
    private val NOT_A_KIND = setOf("person", "dining table", "bed", "couch", "bench", "chair")

    /** [detections] boxes as shares of the photo. */
    fun of(detections: List<Detection>): String? = detections
        .filter { d ->
            d.score >= MIN_SCORE && d.label !in NOT_A_KIND &&
                d.box.left <= 0.5f && d.box.right >= 0.5f && d.box.top <= 0.5f && d.box.bottom >= 0.5f
        }
        .maxByOrNull { it.score }
        ?.label
}
