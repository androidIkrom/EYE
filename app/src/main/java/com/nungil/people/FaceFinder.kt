package com.nungil.people

import android.graphics.Bitmap
import android.util.Log
import com.google.android.gms.tasks.Tasks
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.face.Face
import com.google.mlkit.vision.face.FaceDetection
import com.google.mlkit.vision.face.FaceDetector
import com.google.mlkit.vision.face.FaceDetectorOptions
import java.io.Closeable
import java.util.concurrent.TimeUnit

/**
 * ML Kit face detection (bundled model, works offline): the fast mode, and the accurate one on request. Worker thread
 * only: it blocks.
 */
class FaceFinder : Closeable {
    private val detector = FaceDetection.getClient(
        FaceDetectorOptions.Builder()
            .setPerformanceMode(FaceDetectorOptions.PERFORMANCE_MODE_FAST)
            .setLandmarkMode(FaceDetectorOptions.LANDMARK_MODE_ALL)
            .setMinFaceSize(MIN_FACE_SIZE)
            .build(),
    )

    private val accurate by lazy {
        FaceDetection.getClient(
            FaceDetectorOptions.Builder()
                .setPerformanceMode(FaceDetectorOptions.PERFORMANCE_MODE_ACCURATE)
                .setLandmarkMode(FaceDetectorOptions.LANDMARK_MODE_ALL)
                .setMinFaceSize(MIN_FACE_SIZE)
                .build(),
        )
    }
    private var accurateMade = false

    /** Faces in an upright bitmap; empty on any error or after 2 s. */
    fun find(bitmap: Bitmap): List<Face> = find(detector, bitmap)

    /**
     * The accurate mode: it found the face in 28 backlit selfies of 28 where the fast one found none, at 128 ms a
     * frame against 99 (the phone, 2026-10-19). Its boxes are not the fast mode's (FaceGeometry.asFastBox).
     */
    fun findCarefully(bitmap: Bitmap): List<Face> {
        accurateMade = true
        return find(accurate, bitmap)
    }

    private fun find(client: FaceDetector, bitmap: Bitmap): List<Face> = try {
        Tasks.await(client.process(InputImage.fromBitmap(bitmap, 0)), 2, TimeUnit.SECONDS)
    } catch (e: Exception) {
        Log.i(TAG, "Face detection failed: ${e.message}")
        emptyList()
    }

    override fun close() {
        detector.close()
        if (accurateMade) accurate.close()
    }

    private companion object {
        const val TAG = "Nungil"
        const val MIN_FACE_SIZE = 0.1f
    }
}
