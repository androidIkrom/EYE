package com.nungil.video

import android.graphics.BitmapFactory
import androidx.test.platform.app.InstrumentationRegistry
import com.nungil.core.people.VectorBytes
import com.nungil.data.AppDatabase
import com.nungil.data.FaceEmbeddingEntity
import com.nungil.data.PersonEntity
import com.nungil.people.FaceEmbedder
import com.nungil.people.FaceFinder
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertNotNull
import org.junit.Test

/**
 * Saves one person ("Ali") from a single portrait photo, for the promo video recorded on the emulator,
 * where the enrolment head sweep cannot be performed on a flat poster. Not part of the test suite.
 */
class VideoEnrolTest {
    @Test
    fun enrolAli() = runBlocking {
        val inst = InstrumentationRegistry.getInstrumentation()
        val context = inst.targetContext
        val bitmap = inst.context.assets.open("video/ali.jpg").use { BitmapFactory.decodeStream(it) }
        val finder = FaceFinder()
        val embedder = FaceEmbedder(context)
        val face = finder.find(bitmap).maxByOrNull { it.boundingBox.width() }
        assertNotNull("no face in the photo", face)
        val vector = embedder.embed(bitmap, face!!)
        assertNotNull("no embedding", vector)
        val id = AppDatabase.get(context).people().insertPersonWithFaces(
            PersonEntity(name = "Ali", photoPath = null, createdAt = System.currentTimeMillis()),
            listOf(FaceEmbeddingEntity(vector = VectorBytes.toBytes(vector!!))),
        )
        println("enrolled Ali as person $id")
        finder.close()
        embedder.close()
    }
}
