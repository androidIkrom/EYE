package com.nungil.core.scan

import com.nungil.contract.Box
import com.nungil.contract.Detection

/**
 * Once a tracked box has been recognised as a saved name it keeps that name across frames instead of
 * flickering back to "person". A person's name stays on person boxes and a thing's on boxes of the kind it was first
 * seen on: panning from a saved person to a laptop gave the laptop, then a bottle, the person's name (2026-10-19).
 * Not thread-safe: call it from one thread (the analysis thread).
 */
class StickyNames(
    val confirmHits: Int = CONFIRM_HITS,
    val forgetAfterFrames: Int = FORGET_AFTER_FRAMES,
    val minIou: Float = MIN_IOU,
) {
    data class Sticky(val name: String, val isPerson: Boolean)

    /** [label]: the detector's label of the boxes the name is on, from the first one; null before it. */
    private class Track(
        var box: Box,
        var name: String,
        var isPerson: Boolean,
        var hits: Int,
        var lastSeen: Long,
        var label: String? = null,
    )

    private val tracks = mutableListOf<Track>()
    private var frame = 0L

    /** A recogniser said [box] is [name]. Two agreeing hits on overlapping boxes make the name stick. */
    fun recognized(box: Box, name: String, isPerson: Boolean) {
        val track = bestTrack(box)
        when {
            track == null -> tracks += Track(box, name, isPerson, 1, frame)
            track.name == name -> {
                track.hits++
                track.box = box
                track.lastSeen = frame
            }
            else -> {
                track.name = name
                track.isPerson = isPerson
                track.label = null
                track.hits = 1
                track.box = box
                track.lastSeen = frame
            }
        }
    }

    /** Call once per frame with that frame's detections; returns the sticky name for each, or null. */
    fun apply(detections: List<Detection>): List<Sticky?> {
        frame++
        tracks.removeAll { frame - it.lastSeen > forgetAfterFrames }
        return detections.map { d ->
            val track = bestTrack(d.box) { (d.label == PERSON) == it.isPerson && (it.label ?: d.label) == d.label }
            if (track == null) {
                null
            } else {
                track.box = d.box
                track.label = d.label
                track.lastSeen = frame
                if (track.hits >= confirmHits) Sticky(track.name, track.isPerson) else null
            }
        }
    }

    private fun bestTrack(box: Box, fits: (Track) -> Boolean = { true }): Track? =
        tracks.filter(fits).map { it to BoxGeometry.iou(it.box, box) }
            .filter { it.second >= minIou }
            .maxByOrNull { it.second }
            ?.first

    companion object {
        const val CONFIRM_HITS = 2
        const val FORGET_AFTER_FRAMES = 15
        const val MIN_IOU = 0.3f
        private const val PERSON = "person"
    }
}
