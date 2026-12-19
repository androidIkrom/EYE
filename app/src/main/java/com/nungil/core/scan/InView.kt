package com.nungil.core.scan

import com.nungil.contract.Detection

/**
 * Which of Live's boxes count. A box touching one side edge is a thing half out of view, seen whole in another
 * frame (BoxGeometry.touchesOneSideEdge), except a person named by their face: the face is in view, and a selfie
 * close up always touches an edge, so a named person was never said (2026-10-19).
 */
object InView {
    /** The indices of [detections] that count; [names] are their sticky names, index for index. */
    fun keep(detections: List<Detection>, names: List<StickyNames.Sticky?>): List<Int> =
        detections.indices.filter { i ->
            !BoxGeometry.touchesOneSideEdge(detections[i].box) || names[i]?.isPerson == true
        }
}
