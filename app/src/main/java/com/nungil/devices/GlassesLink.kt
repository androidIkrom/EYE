package com.nungil.devices

import android.content.Context
import android.graphics.Bitmap
import android.os.Handler
import android.os.Looper
import android.util.Log
import com.nungil.core.devices.CameraAddress
import com.nungil.core.devices.Source
import com.nungil.scan.CameraSession
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.concurrent.CopyOnWriteArraySet

/**
 * The one connection to the camera on the glasses, shared by every screen. It is made while a screen looks ([open]) and
 * kept a moment longer, so going from one screen to another does not connect again. When it breaks it is made again,
 * until the last screen is gone. [open], [close] and [restart] on the main thread.
 */
object GlassesLink {
    enum class State { OFF, CONNECTING, LIVE, LOST }

    /** Called on the link's own thread for every picture, set upright. */
    fun interface Viewer {
        fun onPicture(bitmap: Bitmap)
    }

    class Picture(val url: String, val width: Int, val height: Int)

    private const val TAG = "Nungil"
    private const val LINGER_MS = 3_000L
    private const val FIRST_WAIT_MS = 1_000L
    private const val LONGEST_WAIT_MS = 8_000L

    private val main = Handler(Looper.getMainLooper())
    private val viewers = CopyOnWriteArraySet<Viewer>()
    private var worker: Worker? = null
    private val stateFlow = MutableStateFlow(State.OFF)
    val state: StateFlow<State> get() = stateFlow.asStateFlow()

    private val sourceFlow = MutableSharedFlow<Source>(extraBufferCapacity = 4)

    /** A camera screen went over to the glasses or back to the phone; the same one is told once. */
    val source: SharedFlow<Source> get() = sourceFlow.asSharedFlow()
    private var told: Source? = null

    /** The last picture's address and size. */
    @Volatile
    var last: Picture? = null
        private set

    /** What a new screen begins with: the phone when the glasses did not answer the last one. */
    val first: Source get() = told ?: Source.GLASSES

    fun tell(now: Source) {
        if (now == told) return
        told = now
        sourceFlow.tryEmit(now)
    }

    /** The user chose the camera and has been told so. */
    fun chosen(now: Source) {
        told = now
    }

    private val linger = Runnable { if (viewers.isEmpty()) stop() }

    fun open(context: Context, viewer: Viewer) {
        viewers += viewer
        main.removeCallbacks(linger)
        if (worker == null) start(context)
    }

    fun close(viewer: Viewer) {
        if (!viewers.remove(viewer) || viewers.isNotEmpty()) return
        main.removeCallbacks(linger)
        main.postDelayed(linger, LINGER_MS)
    }

    /** As [close], at once: many small cameras serve one viewer only, and another connection is about to be made. */
    fun drop(viewer: Viewer) {
        viewers.remove(viewer)
        if (viewers.isEmpty()) stop()
    }

    /** The address or the turn changed. */
    fun restart(context: Context) {
        stop()
        if (viewers.isNotEmpty()) start(context)
    }

    private fun start(context: Context) {
        val store = GlassesStore(context)
        val address = store.address ?: return
        stateFlow.value = State.CONNECTING
        worker = Worker(context.applicationContext, address, store.turn).also { it.start() }
    }

    private fun stop() {
        worker?.shut()
        worker = null
        stateFlow.value = State.OFF
    }

    /** The first of [urls] a picture comes from, or null. Not on the main thread; takes seconds. */
    fun probe(context: Context, urls: List<String>): Picture? {
        for (url in urls) {
            try {
                PictureSource.open(context, url).use { source ->
                    val picture = source.next()
                    if (picture != null) {
                        Log.i(TAG, "Glasses: ${CameraAddress.shown(url)} gives ${picture.width}x${picture.height}")
                        return Picture(url, picture.width, picture.height)
                    }
                }
            } catch (e: Exception) {
                Log.i(TAG, "Glasses: nothing at ${CameraAddress.shown(url)}: ${e.javaClass.simpleName}")
            }
        }
        return null
    }

    private class Worker(private val context: Context, private val address: String, private val turn: Int) : Thread("glasses") {
        @Volatile
        private var closed = false

        @Volatile
        private var open: PictureSource? = null

        override fun run() {
            var wait = FIRST_WAIT_MS
            while (!closed) {
                try {
                    PictureSource.open(context, address).use { source ->
                        open = source
                        while (!closed) {
                            val picture = source.next() ?: break
                            if (closed) break
                            wait = FIRST_WAIT_MS
                            last = Picture(address, picture.width, picture.height)
                            say(GlassesLink.State.LIVE)
                            val upright = CameraSession.upright(picture, turn)
                            for (viewer in viewers) viewer.onPicture(upright)
                        }
                    }
                } catch (e: Exception) {
                    if (!closed) Log.i(TAG, "Glasses: no picture: ${e.javaClass.simpleName}")
                }
                open = null
                if (closed) break
                say(GlassesLink.State.LOST)
                try {
                    sleep(wait)
                } catch (e: InterruptedException) {
                    break
                }
                wait = minOf(wait * 2, LONGEST_WAIT_MS)
            }
        }

        /** A worker that was stopped has nothing to say any more. */
        private fun say(now: GlassesLink.State) {
            if (stateFlow.value == now) return
            main.post { if (worker === this && !closed) stateFlow.value = now }
        }

        fun shut() {
            closed = true
            interrupt()
            // Closing may wait for the network: not on the main thread.
            val source = open ?: return
            Thread({ runCatching { source.close() } }, "glasses-close").start()
        }
    }
}
