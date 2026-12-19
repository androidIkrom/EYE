package com.nungil.reader

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.util.Log
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.nungil.contract.Lang
import com.nungil.core.walk.LatLon
import com.nungil.shell.BusStore
import com.nungil.walk.NearbyStore
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/** The bus number through the real ML Kit, on drawn bus fronts (no photo of a real bus yet), and the two data files. */
@RunWith(AndroidJUnit4::class)
class BusNumberOcrTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext

    private fun front(text: String, size: Float, ink: Int, board: Int, dots: Boolean): Bitmap {
        val w = ReaderEngine.FRAME_WIDTH
        val h = ReaderEngine.FRAME_HEIGHT
        val b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(b)
        c.drawColor(Color.rgb(120, 130, 140))
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        p.color = Color.rgb(30, 90, 60)
        c.drawRect(150f, 400f, w - 150f, h - 200f, p)
        p.color = board
        c.drawRect(250f, 480f, w - 250f, 560f + size, p)
        p.color = ink
        p.textSize = size
        p.typeface = Typeface.DEFAULT_BOLD
        c.drawText(text, 300f, 510f + size, p)
        if (dots) {
            // The dark grid between the lamps of an LED board.
            p.color = board
            p.strokeWidth = 2f
            val step = size / 14
            var x = 250f
            while (x < w - 250f) { c.drawLine(x, 480f, x, 560f + size, p); x += step }
            var y = 480f
            while (y < 560f + size) { c.drawLine(250f, y, w - 250f, y, p); y += step }
        }
        // A number plate below.
        p.color = Color.WHITE
        c.drawRect(500f, h - 330f, 940f, h - 230f, p)
        p.color = Color.BLACK
        p.textSize = 70f
        c.drawText("01 123 ABC", 520f, h - 255f, p)
        return b
    }

    @Test fun drawnBusFronts() {
        val routes = BusStore.load(context)
        val misses = mutableListOf<String>()
        var wrong = 0
        ReaderEngine().use { engine ->
            for (number in listOf("12", "8", "67", "115", "13T")) for (size in listOf(60f, 120f, 240f)) for (led in listOf(false, true)) {
                val b = if (led) front(number, size, Color.rgb(255, 170, 0), Color.BLACK, true) else front(number, size, Color.BLACK, Color.WHITE, false)
                val spotter = BusSpotter(routes)
                val lines = engine.read(b, 0, 0, Lang.EN, linesOnly = true).lines
                spotter.see(lines, 0)
                val got = spotter.see(lines, 600)?.number
                Log.i("BusOcr", "$number size $size led $led -> $got from ${lines.map { it.text }}")
                if (got == null) misses += "$number/$size/$led" else if (got != number) wrong++
            }
        }
        Log.i("BusOcr", "misses ${misses.size} of 30: $misses, wrong $wrong")
        assertEquals("a wrong bus is worse than none", 0, wrong)
        assertTrue("$misses", misses.size <= 10)
    }

    @Test fun theDataFilesOnThePhone() {
        val t0 = System.nanoTime()
        val nearby = NearbyStore.load(context)
        val t1 = System.nanoTime()
        val found = nearby.find(listOf("nearest bus stop"), LatLon(41.3111, 69.2797), Lang.EN)
        val t2 = System.nanoTime()
        val named = nearby.find(listOf("Chorsu"), LatLon(41.3111, 69.2797), Lang.EN)
        val t3 = System.nanoTime()
        val buses = BusStore.load(context)
        val t4 = System.nanoTime()
        Log.i("BusOcr", "places ${(t1 - t0) / 1_000_000} ms, nearest ${(t2 - t1) / 1_000_000} ms, name ${(t3 - t2) / 1_000_000} ms, routes ${(t4 - t3) / 1_000_000} ms; $found; $named")
        assertTrue(found.isNotEmpty() && named.isNotEmpty())
        assertTrue(buses.size >= 150)
    }
}
