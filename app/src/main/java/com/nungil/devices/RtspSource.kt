package com.nungil.devices

import android.content.Context
import android.graphics.Bitmap
import android.graphics.ImageFormat
import android.media.Image
import android.media.ImageReader
import android.net.Network
import android.os.Handler
import android.os.HandlerThread
import android.os.SystemClock
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.rtsp.RtspMediaSource
import com.nungil.core.devices.Plane
import com.nungil.core.devices.Yuv
import java.io.IOException
import java.util.concurrent.ArrayBlockingQueue
import java.util.concurrent.TimeUnit

/** RTSP video (H.264 or H.265): most Wi-Fi cameras. The player decodes it and every picture is taken from it. */
@OptIn(UnstableApi::class)
class RtspSource(context: Context, url: String, network: Network?) : PictureSource {
    private val thread = HandlerThread("glasses-rtsp").apply { start() }
    private val handler = Handler(thread.looper)

    /** A picture, or what ended the stream. The newest only. */
    private val coming = ArrayBlockingQueue<Any>(1)
    private var player: ExoPlayer? = null
    private var reader: ImageReader? = null
    private var lastAt = 0L
    private var planes = emptyArray<ByteArray>()
    private var pixels = IntArray(0)

    init {
        handler.post {
            // The decoder gives its pictures their own size; this one is only a start.
            val r = ImageReader.newInstance(1280, 720, ImageFormat.YUV_420_888, 3)
            r.setOnImageAvailableListener({ picture(it) }, handler)
            reader = r
            val buffers = DefaultLoadControl.Builder().setBufferDurationsMs(1_000, 2_000, 100, 100).build()
            player = ExoPlayer.Builder(context.applicationContext).setLooper(thread.looper).setLoadControl(buffers).build().apply {
                trackSelectionParameters = trackSelectionParameters.buildUpon().setTrackTypeDisabled(C.TRACK_TYPE_AUDIO, true).build()
                addListener(object : Player.Listener {
                    override fun onPlayerError(error: PlaybackException) = give(error)
                    override fun onPlaybackStateChanged(state: Int) {
                        if (state == Player.STATE_ENDED) give(IOException("The stream ended"))
                    }
                })
                setVideoSurface(r.surface)
                val source = RtspMediaSource.Factory().setForceUseRtpTcp(true).setTimeoutMs(PictureSource.READ_MS.toLong())
                network?.let { source.setSocketFactory(it.socketFactory) }
                setMediaSource(source.createMediaSource(MediaItem.fromUri(url)))
                playWhenReady = true
                prepare()
            }
        }
    }

    private fun give(what: Any) {
        coming.clear()
        coming.offer(what)
    }

    private fun picture(reader: ImageReader) {
        val image = runCatching { reader.acquireLatestImage() }.getOrNull() ?: return
        try {
            val now = SystemClock.elapsedRealtime()
            if (now - lastAt < GAP_MS) return
            lastAt = now
            give(bitmap(image))
        } catch (e: RuntimeException) {
            give(IOException("A picture could not be read", e))
        } finally {
            image.close()
        }
    }

    private fun bitmap(image: Image): Bitmap {
        val crop = image.cropRect
        if (planes.size != image.planes.size) planes = Array(image.planes.size) { ByteArray(0) }
        val p = image.planes.mapIndexed { i, plane ->
            val n = plane.buffer.remaining()
            if (planes[i].size < n) planes[i] = ByteArray(n)
            plane.buffer.get(planes[i], 0, n)
            Plane(planes[i], plane.rowStride, plane.pixelStride)
        }
        if (pixels.size != crop.width() * crop.height()) pixels = IntArray(crop.width() * crop.height())
        Yuv.toArgb(p[0], p[1], p[2], crop.left, crop.top, crop.width(), crop.height(), pixels)
        return Bitmap.createBitmap(pixels, crop.width(), crop.height(), Bitmap.Config.ARGB_8888)
    }

    override fun next(): Bitmap? = try {
        when (val what = coming.poll(PictureSource.READ_MS + 1_000L, TimeUnit.MILLISECONDS)) {
            is Bitmap -> what
            is Throwable -> throw IOException(what.message, what)
            else -> throw IOException("No picture came")
        }
    } catch (e: InterruptedException) {
        throw IOException("Closed", e)
    }

    override fun close() {
        give(IOException("Closed"))
        handler.post {
            player?.release()
            player = null
            reader?.close()
            reader = null
            thread.quitSafely()
        }
    }

    private companion object {
        /** About 15 pictures a second are enough, and the rest of the processor is the detector's. */
        const val GAP_MS = 60L
    }
}
