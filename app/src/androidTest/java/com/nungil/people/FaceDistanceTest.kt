package com.nungil.people

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Rect
import android.util.Log
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.rules.ActivityScenarioRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.nungil.core.people.FaceMatcher
import com.nungil.core.people.FaceQuality
import com.nungil.core.people.VectorBytes
import com.nungil.data.AppDatabase
import com.nungil.data.FaceEmbeddingEntity
import com.nungil.data.PersonEntity
import com.nungil.debug.ReplayHostActivity
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import kotlin.math.min

/**
 * A saved person seen nearer and farther: one person is saved from three photos (a-enroll-*), then other photos of
 * them (a-test-*) and of twelve strangers (b, c, s-*; official portraits from Wikimedia Commons) are shrunk so the face is 200 down to 40 px in a 480 x 640 camera frame, as Live sees it. Logs what
 * FaceIdentifier made of each ("Faces: ...") and a line per photo and size ("Face distance: ..."). Strangers must
 * never get the saved name nor score higher far (under 64 px) than near; the saved person must be named near and at
 * FaceQuality.MIN_SIZE_PX. On 2026-10-18 the saved person scored 0.62-0.83 at every size, the strangers -0.16..0.45
 * (Eric Holder 0.45 near, 0.43 far: the closest stranger is close at any size).
 */
@RunWith(AndroidJUnit4::class)
class FaceDistanceTest {
    @get:Rule val host = ActivityScenarioRule(ReplayHostActivity::class.java)
    private val context: Context = ApplicationProvider.getApplicationContext()
    private val assets = InstrumentationRegistry.getInstrumentation().context.assets

    private fun photo(name: String) = assets.open("faces/$name").use { BitmapFactory.decodeStream(it) }

    @Test fun nearAndFar() {
        val names = assets.list("faces").orEmpty().sorted()
        val finder = FaceFinder()
        val db = AppDatabase.get(context)
        val embedder = FaceEmbedder(context)
        val vectors = embedder.let { embedder ->
            names.filter { it.startsWith("a-enroll") }.mapNotNull { name ->
                val bitmap = photo(name)
                val face = finder.find(bitmap).maxByOrNull { it.boundingBox.width() } ?: return@mapNotNull null
                embedder.embed(bitmap, face)
            }
        }
        assertTrue("enrolled ${vectors.size}", vectors.size >= 2)
        val id = runBlocking {
            // A run killed halfway leaves its person behind; two of the same face name nobody (FaceMatcher.MARGIN).
            db.people().allPeople().filter { it.name == SAVED }.forEach { db.people().deletePerson(it.id) }
            db.people().insertPersonWithFaces(
                PersonEntity(name = SAVED, photoPath = null, createdAt = System.currentTimeMillis()),
                vectors.map { FaceEmbeddingEntity(vector = VectorBytes.toBytes(it)) },
            )
        }
        val named = mutableMapOf<String, MutableList<Int>>()
        // The best each stranger's middle face scored against the saved samples, near (from 64 px) and far.
        val strangerNear = mutableMapOf<String, Float>()
        val strangerFar = mutableMapOf<String, Float>()
        try {
            FaceIdentifier(context).use { faces ->
                for (name in names.filter { !it.startsWith("a-enroll") }) {
                    val bitmap = photo(name)
                    val face = finder.find(bitmap).maxByOrNull { it.boundingBox.width() } ?: continue
                    for (size in SIZES) {
                        val frame = frameWith(bitmap, face.boundingBox, size)
                        // FaceIdentifier logs once a second; waiting gives each frame its own line.
                        Thread.sleep(1_050)
                        val hits = faces.identify(frame)
                        val saved = hits.firstOrNull { it.personId == id }
                        if (saved != null) named.getOrPut(name) { mutableListOf() } += size
                        // The face in the middle scored whatever its size: what a lower FaceQuality.MIN_SIZE_PX would give.
                        val middle = finder.find(frame).minByOrNull {
                            val dx = it.boundingBox.exactCenterX() - WIDTH / 2f
                            val dy = it.boundingBox.exactCenterY() - HEIGHT / 2f
                            dx * dx + dy * dy
                        }
                        val raw = middle?.let { embedder.embed(frame, it) }?.let { FaceMatcher.personScore(it, vectors) }
                        if (!name.startsWith("a-") && raw != null) {
                            val best = if (size >= FaceQuality.SAMPLE_MIN_SIZE_PX) strangerNear else strangerFar
                            best[name] = maxOf(best[name] ?: -1f, raw)
                        }
                        Log.i(
                            "NungilPerf",
                            "Face distance: $name face $size px: " + (saved?.let { "%s %.2f".format(it.name, it.score) } ?: "not named") +
                                "; middle face " + (middle?.let { "${min(it.boundingBox.width(), it.boundingBox.height())} px scores %.2f".format(raw ?: -1f) } ?: "not found"),
                        )
                    }
                }
            }
        } finally {
            runBlocking { db.people().deletePerson(id) }
            finder.close()
            embedder.close()
        }
        Log.i("NungilPerf", "Face distance: named at $named; strangers near $strangerNear, far $strangerFar")
        assertTrue("a stranger was named: $named", named.keys.none { !it.startsWith("a-") })
        // A stranger far away is no closer to the saved person than near: smaller faces add no wrong names.
        val closer = strangerFar.filter { (name, far) -> far > (strangerNear[name] ?: -1f) + 0.05f }
        assertTrue("strangers came closer far away: $closer", closer.isEmpty())
        // Named however near, and still at the smallest size FaceQuality takes.
        assertTrue("the saved person was never named big: $named", named.values.any { SIZES.first() in it })
        assertTrue("the saved person was never named small: $named", named.values.any { FaceQuality.MIN_SIZE_PX in it })
    }

    /** [photo] shrunk so [face]'s smaller side is [size] px, face in the middle of a 480 x 640 frame, grey around. */
    private fun frameWith(photo: Bitmap, face: Rect, size: Int): Bitmap {
        // Halved step by step first: one big bilinear shrink blurs and jags more than a camera lens does.
        var small = photo
        var scale = size.toFloat() / min(face.width(), face.height())
        while (scale < 0.5f) {
            small = Bitmap.createScaledBitmap(small, small.width / 2, small.height / 2, true)
            scale *= 2
        }
        val shrunk = photo.width.toFloat() / small.width
        val frame = Bitmap.createBitmap(WIDTH, HEIGHT, Bitmap.Config.ARGB_8888)
        Canvas(frame).apply {
            drawColor(Color.GRAY)
            translate(WIDTH / 2f - face.exactCenterX() / shrunk * scale, HEIGHT / 2f - face.exactCenterY() / shrunk * scale)
            scale(scale, scale)
            drawBitmap(small, 0f, 0f, android.graphics.Paint(android.graphics.Paint.FILTER_BITMAP_FLAG))
        }
        return frame
    }

    private companion object {
        const val SAVED = "Test Face A"
        const val WIDTH = 480
        const val HEIGHT = 640
        val SIZES = listOf(200, 140, 100, 80, 64, 56, 48, 40)
    }
}
