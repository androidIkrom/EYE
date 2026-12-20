package com.nungil.devices

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.util.Base64
import com.nungil.core.devices.CameraAddress
import com.nungil.core.devices.MjpegStream
import java.io.Closeable
import java.io.IOException
import java.net.HttpURLConnection
import java.net.Inet4Address
import java.net.InetAddress
import java.net.URL

/**
 * Pictures from a camera that is not the phone's. A new kind of glasses is one more of these (and a line in [open]);
 * nothing else in the app knows how the pictures come.
 */
interface PictureSource : Closeable {
    /** The next picture, waited for a few seconds at most; null when the camera ended the stream. */
    @Throws(IOException::class)
    fun next(): Bitmap?

    companion object {
        const val CONNECT_MS = 2_500
        const val READ_MS = 4_000

        /** Opens the camera at [url]. Not on the main thread. */
        @Throws(IOException::class)
        fun open(context: Context, url: String): PictureSource {
            val found = InetAddress.getAllByName(CameraAddress.host(url))
            val address = found.firstOrNull { it is Inet4Address } ?: found.first()
            // A name may lead anywhere: only a device on the local network is a pair of glasses.
            if (!CameraAddress.isLocal(address)) throw IOException("Not on the local network")
            val network = networkTo(context, address)
            val number = address.hostAddress ?: throw IOException("No address")
            val direct = CameraAddress.withHost(url, if (address is Inet4Address) number else "[$number]")
            return if (direct.startsWith("rtsp:")) RtspSource(context, direct, network) else MjpegSource(direct, CameraAddress.credentials(url), network)
        }

        /**
         * The network [address] is on. The Wi-Fi of a pair of glasses has no internet, and then Android sends
         * everything over mobile data unless the network is named. Mobile networks use the same local numbers inside, so
         * they never count. Null: the phone's own way there (its hotspot).
         */
        @Suppress("DEPRECATION")
        private fun networkTo(context: Context, address: InetAddress): Network? {
            val manager = context.getSystemService(ConnectivityManager::class.java)
            return manager.allNetworks.firstOrNull { network ->
                val has = manager.getNetworkCapabilities(network) ?: return@firstOrNull false
                val local = has.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) || has.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)
                local && manager.getLinkProperties(network)?.routes.orEmpty().any { !it.isDefaultRoute && it.matches(address) }
            }
        }
    }
}

/** MJPEG over HTTP: ESP32-CAM, phone camera apps, mjpg-streamer. */
class MjpegSource(url: String, credentials: String?, network: Network?) : PictureSource {
    private val connection = ((network?.openConnection(URL(url)) ?: URL(url).openConnection()) as HttpURLConnection).apply {
        connectTimeout = PictureSource.CONNECT_MS
        readTimeout = PictureSource.READ_MS
        // A redirect could lead off the local network.
        instanceFollowRedirects = false
        useCaches = false
        credentials?.let { setRequestProperty("Authorization", "Basic " + Base64.encodeToString(it.toByteArray(), Base64.NO_WRAP)) }
    }
    private val stream: MjpegStream

    init {
        stream = try {
            if (connection.responseCode != HttpURLConnection.HTTP_OK) throw IOException("HTTP ${connection.responseCode}")
            if (connection.contentType?.trim()?.startsWith("multipart/", ignoreCase = true) != true) throw IOException("Not a video stream")
            MjpegStream(connection.inputStream)
        } catch (e: IOException) {
            connection.disconnect()
            throw e
        }
    }

    override fun next(): Bitmap? {
        var skipped = 0
        while (true) {
            val jpeg = stream.next() ?: return null
            // Old pictures are passed over, or the picture would fall further and further behind.
            if (stream.behind && skipped < MAX_SKIPPED) {
                skipped++
                continue
            }
            BitmapFactory.decodeByteArray(jpeg, 0, jpeg.size)?.let { return it }
        }
    }

    /** Disconnecting first frees a thread that waits in [next]. */
    override fun close() {
        connection.disconnect()
        runCatching { stream.close() }
    }

    private companion object {
        const val MAX_SKIPPED = 5
    }
}
