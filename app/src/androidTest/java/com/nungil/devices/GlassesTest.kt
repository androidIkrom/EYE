package com.nungil.devices

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.os.SystemClock
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.nungil.contract.Dest
import com.nungil.shell.MainActivity
import com.nungil.speech.TtsSpeaker
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.io.ByteArrayOutputStream
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket
import java.util.concurrent.CopyOnWriteArrayList
import kotlin.concurrent.thread

/** The camera on the glasses, from a server inside the test: for an emulator (it changes the app's settings). */
@RunWith(AndroidJUnit4::class)
class GlassesTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val store = GlassesStore(context)
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private var camera: Camera? = null
    private var before: Triple<String?, Boolean, Int>? = null

    /** A small camera with one sign in front of it. */
    private class Camera(text: String, port: Int = 0, private val head: String = "HTTP/1.1 200 OK\r\nContent-Type: multipart/x-mixed-replace; boundary=f\r\n\r\n") {
        private val server = ServerSocket(port, 5, InetAddress.getByName("127.0.0.1"))
        private val open = CopyOnWriteArrayList<Socket>()
        val port: Int = server.localPort
        val url get() = "http://127.0.0.1:$port/stream"

        private val jpeg = ByteArrayOutputStream().also { out ->
            val bitmap = Bitmap.createBitmap(640, 480, Bitmap.Config.ARGB_8888)
            Canvas(bitmap).apply {
                drawColor(Color.WHITE)
                drawText(text, 60f, 260f, Paint().apply { textSize = 90f; isFakeBoldText = true })
            }
            bitmap.compress(Bitmap.CompressFormat.JPEG, 90, out)
        }.toByteArray()

        init {
            thread {
                while (!server.isClosed) {
                    val socket = runCatching { server.accept() }.getOrNull() ?: break
                    open += socket
                    thread {
                        runCatching {
                            val out = socket.getOutputStream()
                            out.write(head.toByteArray())
                            while (true) {
                                out.write("--f\r\nContent-Type: image/jpeg\r\nContent-Length: ${jpeg.size}\r\n\r\n".toByteArray() + jpeg)
                                out.flush()
                                Thread.sleep(100)
                            }
                        }
                    }
                }
            }
        }

        fun off() {
            server.close()
            open.forEach { runCatching { it.close() } }
        }
    }

    @Before fun setUp() {
        assumeTrue("An emulator only", android.os.Build.HARDWARE in setOf("ranchu", "goldfish"))
        before = Triple(store.address, store.on, store.turn)
    }

    @After fun tearDown() {
        camera?.off()
        before?.let { (address, on, turn) ->
            store.address = address
            store.on = on
            store.turn = turn
            // The process ends with the test: what was put back has to be on the disk by then.
            Thread.sleep(500)
        }
    }

    private fun onMain(block: () -> Unit) = instrumentation.runOnMainSync(block)

    private fun await(what: String, ms: Long, check: () -> Boolean) {
        val end = SystemClock.elapsedRealtime() + ms
        while (!check()) {
            assertTrue(what, SystemClock.elapsedRealtime() < end)
            Thread.sleep(50)
        }
    }

    @Test fun aCameraIsProbed() {
        val on = Camera("A").also { camera = it }
        val picture = GlassesLink.probe(context, listOf("http://127.0.0.1:1/stream", on.url))
        assertNotNull(picture)
        assertEquals(on.url, picture!!.url)
        assertEquals(640 to 480, picture.width to picture.height)
    }

    @Test fun aPageAndARedirectAreNoCamera() {
        val page = Camera("A", head = "HTTP/1.1 200 OK\r\nContent-Type: text/html\r\n\r\n")
        assertNull(GlassesLink.probe(context, listOf(page.url)))
        page.off()
        val away = Camera("A", head = "HTTP/1.1 302 Found\r\nLocation: http://example.com/\r\nContent-Length: 0\r\n\r\n")
        assertNull(GlassesLink.probe(context, listOf(away.url)))
        away.off()
    }

    @Test fun theLinkBreaksAndComesBackTurned() {
        val first = Camera("A").also { camera = it }
        store.address = first.url
        store.turn = 90
        var size = 0 to 0
        val viewer = GlassesLink.Viewer { size = it.width to it.height }
        onMain { GlassesLink.open(context, viewer) }
        try {
            await("live", 5_000) { GlassesLink.state.value == GlassesLink.State.LIVE }
            await("a picture", 2_000) { size.first > 0 }
            assertEquals("set upright", 480 to 640, size)
            first.off()
            await("lost", 6_000) { GlassesLink.state.value == GlassesLink.State.LOST }
            camera = Camera("A", port = first.port)
            await("live again", 10_000) { GlassesLink.state.value == GlassesLink.State.LIVE }
        } finally {
            onMain { GlassesLink.drop(viewer) }
        }
        assertEquals(GlassesLink.State.OFF, GlassesLink.state.value)
    }

    /** The whole way: the reader reads a sign the glasses see, and goes on with the phone's camera when they are gone. */
    @Test fun theReaderReadsThroughTheGlasses() {
        val sign = Camera("CHIQISH").also { camera = it }
        store.address = sign.url
        store.on = true
        store.turn = 0
        GlassesLink.chosen(com.nungil.core.devices.Source.GLASSES)
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            val said = CopyOnWriteArrayList<String>()
            fun heard(words: String): Boolean {
                scenario.onActivity { (it.speaker as TtsSpeaker).lastSpoken?.let { s -> if (said.lastOrNull() != s) said += s } }
                return said.any { words in it }
            }
            scenario.onActivity { it.open(Dest.Reader) }
            await("read the sign: $said", 40_000) { heard("CHIQISH") }
            sign.off()
            await("the phone takes over: $said", 25_000) { heard("Telefon kamerasidan") || heard("phone's camera") }
        }
    }
}
