package com.nungil.items

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.util.Log
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.rules.ActivityScenarioRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.nungil.contract.ItemKind
import com.nungil.data.AppDatabase
import com.nungil.data.ItemEntity
import com.nungil.debug.ReplayHostActivity
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import kotlin.math.max

/**
 * The kind Find gives a saved item (ItemKinds), on real photos (Wikimedia Commons, androidTest/assets/kinds): each
 * is saved as an item with the whole photo in a square as its photo, as learning an item saves the square it was
 * held in. The name says the kind wanted: "bottle-1.jpg" a bottle, "cell_phone-1.jpg" a cell phone,
 * "none-charger-1.jpg" no kind.
 */
@RunWith(AndroidJUnit4::class)
class ItemKindsTest {
    @get:Rule val host = ActivityScenarioRule(ReplayHostActivity::class.java)
    private val context: Context = ApplicationProvider.getApplicationContext()

    @Test fun kindsOfSavedPhotos() {
        val assets = InstrumentationRegistry.getInstrumentation().context.assets
        val items = AppDatabase.get(context).items()
        val wrong = mutableListOf<String>()
        val wronglyKinded = mutableListOf<String>()
        var nones = 0
        for (name in assets.list("kinds").orEmpty().sorted()) {
            val photo = assets.open("kinds/$name").use { BitmapFactory.decodeStream(it) }
            // The whole photo in a grey square: the thing whole, as in the square it is learned in.
            val side = max(photo.width, photo.height)
            val square = Bitmap.createBitmap(side, side, Bitmap.Config.ARGB_8888)
            Canvas(square).apply {
                drawColor(Color.GRAY)
                drawBitmap(photo, (side - photo.width) / 2f, (side - photo.height) / 2f, null)
            }
            val file = File(context.cacheDir, "kind-test.jpg")
            file.outputStream().use { square.compress(Bitmap.CompressFormat.JPEG, 90, it) }
            val id = runBlocking {
                items.insertItem(ItemEntity(name = "Kind test $name", kind = ItemKind.OBJECT.name, label = "object", photoPath = file.path, createdAt = 0))
            }
            val kind = try {
                ItemKinds.of(context, id)
            } finally {
                runBlocking { items.deleteItem(id) }
                file.delete()
            }
            val want = name.substringBefore('-').replace('_', ' ').takeIf { it != "none" }
            Log.i("NungilPerf", "Item kind: $name is $kind, wanted $want")
            if (want == null) nones++
            when {
                kind == want -> Unit
                want == null -> wronglyKinded += "$name: $kind"
                else -> wrong += "$name: $kind, wanted $want"
            }
        }
        // Neither breaks Find. A missed kind only loses the detector's fast find (the item is still found by its
        // look, as before): on 2026-10-18 the white Wikipedia mug (cup-2) got none. A kind for a thing that has none
        // only costs Find its speed (the detector runs): a wallet cut to the middle of its photo came out a laptop.
        Log.i("NungilPerf", "Item kind: missed $wrong; kinds for things without one: $wronglyKinded")
        assertTrue("wrong kinds: $wrong", wrong.size * 5 <= assets.list("kinds").orEmpty().size - nones)
        assertTrue("kinds for things without one: $wronglyKinded", wronglyKinded.size * 2 < nones)
    }
}
