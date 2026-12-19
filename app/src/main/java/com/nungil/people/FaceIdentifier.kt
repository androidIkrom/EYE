package com.nungil.people

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Rect
import android.os.SystemClock
import android.util.Log
import com.google.mlkit.vision.face.Face
import com.nungil.core.people.FaceGeometry
import com.nungil.core.people.FaceHit
import com.nungil.core.people.FaceQuality
import java.io.Closeable
import java.util.Locale
import kotlin.math.min
import com.nungil.scan.SharedModels

/**
 * Finds faces, skips the unusable ones (under 40 px, turned more than 35° or tilted more than 25°), embeds the
 * rest and matches them against saved people. When ML Kit's fast mode finds no face, its accurate mode looks again:
 * a selfie against a bright window was named 8 s late, the fast mode finding no face in the dark (2026-10-19).
 * Logs once a second what became of each face (skipped and why, or the closest saved people and their scores).
 * Worker thread only; loads the model and the people on creation.
 */
class FaceIdentifier(context: Context) : Closeable {
    private val embedderLease = SharedModels.faceEmbedder(context)
    private val embedder get() = embedderLease.model
    private val finder = FaceFinder()
    private val recognizer = FaceRecognizer(context).also { it.reload() }

    /** For the log, once a second: how many frames were checked since the last line. */
    private var checks = 0
    private var lastLogMs = 0L

    fun identify(bitmap: Bitmap): List<FaceHit> {
        if (recognizer.isEmpty) return emptyList()
        val started = SystemClock.elapsedRealtime()
        // What became of each face, for the log: why it was skipped, or who it is closest to.
        val notes = mutableListOf<String>()
        val hits = found(bitmap).mapNotNull { (face, box, careful) ->
            val size = min(box.width(), box.height())
            val mode = if (careful) " (accurate)" else ""
            FaceQuality.whyNot(size, face.headEulerAngleY, face.headEulerAngleX)?.let {
                notes += it
                return@mapNotNull null
            }
            val vector = embedder.embed(bitmap, face, box) ?: run {
                notes += "$size px$mode not embedded"
                return@mapNotNull null
            }
            val match = recognizer.identify(vector)
            val name = match?.let { recognizer.nameOf(it.id) }
            if (match == null || name == null) {
                notes += "$size px$mode nobody (" + recognizer.closest(vector).joinToString {
                    String.format(Locale.US, "%s %.2f", recognizer.nameOf(it.id), it.score)
                } + ")"
                return@mapNotNull null
            }
            notes += String.format(Locale.US, "%d px%s %s %.2f", size, mode, name, match.score)
            FaceHit(box.exactCenterX() / bitmap.width, box.exactCenterY() / bitmap.height, match.id, name, match.score)
        }
        checks++
        val now = SystemClock.elapsedRealtime()
        if (now - lastLogMs >= LOG_EVERY_MS) {
            lastLogMs = now
            Log.i(
                TAG,
                "Faces: $checks checks; this ${bitmap.width}x${bitmap.height} in ${now - started} ms: " +
                    notes.ifEmpty { listOf("none") }.joinToString("; "),
            )
            checks = 0
        }
        return hits
    }

    /** A face in a frame, at its middle (0..1), and the saved person it is; null when it is nobody saved or too turned to tell. */
    data class FaceSeen(val centerX: Float, val centerY: Float, val name: String?)

    /** Every face in [bitmap], recognised or not: "who is this" tells "I don't know this person" from "nobody". */
    fun faces(bitmap: Bitmap): List<FaceSeen> = found(bitmap).map { (face, box) ->
        val usable = FaceQuality.usable(min(box.width(), box.height()), face.headEulerAngleY, face.headEulerAngleX)
        val name = if (!usable || recognizer.isEmpty) {
            null
        } else {
            embedder.embed(bitmap, face, box)?.let { recognizer.identify(it) }?.let { recognizer.nameOf(it.id) }
        }
        FaceSeen(box.exactCenterX() / bitmap.width, box.exactCenterY() / bitmap.height, name)
    }

    /** A face, where it is as the fast mode puts it, and whether the accurate mode found it. */
    private data class Found(val face: Face, val box: Rect, val careful: Boolean)

    /** The fast mode's faces, else the accurate mode's with their boxes put as the fast mode's. */
    private fun found(bitmap: Bitmap): List<Found> {
        val fast = finder.find(bitmap)
        if (fast.isNotEmpty()) return fast.map { Found(it, it.boundingBox, false) }
        return finder.findCarefully(bitmap).map { face ->
            val b = face.boundingBox
            val r = FaceGeometry.asFastBox(b.left, b.top, b.right, b.bottom, bitmap.width, bitmap.height)
            Found(face, Rect(r[0], r[1], r[2], r[3]), true)
        }
    }

    override fun close() {
        finder.close()
        embedderLease.close()
    }

    private companion object {
        const val TAG = "Nungil"
        const val LOG_EVERY_MS = 1_000L
    }
}
