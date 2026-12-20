package com.nungil.devices

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import android.util.Log
import com.nungil.core.devices.CameraAddress
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.net.Inet4Address
import java.util.concurrent.ConcurrentLinkedQueue
import kotlin.coroutines.resume

/**
 * Looks for a camera on the local network in the two places a pair of glasses can be: the device whose Wi-Fi the phone
 * is on, and what announces itself as a camera. Nothing else on the network is tried: on a shared Wi-Fi that would be
 * other people's devices. The user always confirms what was found.
 */
object GlassesFinder {
    /** [name] as it announces itself; null for the device whose Wi-Fi the phone is on, which has only a number. */
    class Found(val name: String?, val picture: GlassesLink.Picture)

    private const val TAG = "Nungil"
    private const val LISTEN_MS = 5_000L
    private const val RESOLVE_MS = 3_000L
    private val CAMERA_NAMES = listOf("cam", "glass", "eye", "esp", "ko'z", "koz")

    suspend fun find(context: Context): List<Found> = coroutineScope {
        val app = context.applicationContext
        val own = async(Dispatchers.IO) {
            gateways(app).mapNotNull { host ->
                GlassesLink.probe(app, CameraAddress.candidates(host).filter { it.startsWith("http:") })?.let { Found(null, it) }
            }
        }
        val announced = async {
            announced(app).mapNotNull { (name, urls) -> withContext(Dispatchers.IO) { GlassesLink.probe(app, urls) }?.let { Found(name, it) } }
        }
        (announced.await() + own.await()).distinctBy { CameraAddress.host(it.picture.url) }
    }

    @Suppress("DEPRECATION")
    private fun gateways(context: Context): List<String> {
        val manager = context.getSystemService(ConnectivityManager::class.java)
        return manager.allNetworks
            .filter { manager.getNetworkCapabilities(it)?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true }
            .flatMap { manager.getLinkProperties(it)?.routes.orEmpty() }
            .mapNotNull { route -> (route.gateway as? Inet4Address)?.takeIf { !it.isAnyLocalAddress }?.hostAddress }
            .distinct()
    }

    private suspend fun announced(context: Context): List<Pair<String, List<String>>> {
        val nsd = context.getSystemService(NsdManager::class.java) ?: return emptyList()
        val seen = ConcurrentLinkedQueue<NsdServiceInfo>()
        val listeners = listOf("_rtsp._tcp", "_http._tcp").map { type ->
            Listener(seen).also { l -> runCatching { nsd.discoverServices(type, NsdManager.PROTOCOL_DNS_SD, l) }.onFailure { l.failed = true } }
        }
        try {
            delay(LISTEN_MS)
        } finally {
            listeners.filterNot { it.failed }.forEach { runCatching { nsd.stopServiceDiscovery(it) } }
        }
        // One at a time: the older Android versions resolve no two together.
        return seen.filter { "rtsp" in it.serviceType || CAMERA_NAMES.any { c -> c in it.serviceName.lowercase() } }.mapNotNull { service ->
            val info = withTimeoutOrNull(RESOLVE_MS) { resolve(nsd, service) } ?: return@mapNotNull null
            @Suppress("DEPRECATION")
            val host = (info.host as? Inet4Address)?.hostAddress ?: return@mapNotNull null
            val path = info.attributes["path"]?.let { String(it) }.orEmpty().let { if (it.isEmpty() || it.startsWith("/")) it else "/$it" }
            val scheme = if ("rtsp" in service.serviceType) "rtsp://" else ""
            service.serviceName to CameraAddress.candidates("$scheme$host:${info.port}$path")
        }
    }

    @Suppress("DEPRECATION")
    private suspend fun resolve(nsd: NsdManager, service: NsdServiceInfo): NsdServiceInfo? = suspendCancellableCoroutine { wait ->
        nsd.resolveService(service, object : NsdManager.ResolveListener {
            override fun onResolveFailed(info: NsdServiceInfo, error: Int) {
                if (wait.isActive) wait.resume(null)
            }

            override fun onServiceResolved(info: NsdServiceInfo) {
                if (wait.isActive) wait.resume(info)
            }
        })
    }

    private class Listener(private val seen: ConcurrentLinkedQueue<NsdServiceInfo>) : NsdManager.DiscoveryListener {
        @Volatile
        var failed = false

        override fun onServiceFound(service: NsdServiceInfo) {
            seen += service
        }

        override fun onStartDiscoveryFailed(type: String, error: Int) {
            failed = true
            Log.i(TAG, "Looking for $type failed: $error")
        }

        override fun onStopDiscoveryFailed(type: String, error: Int) = Unit
        override fun onDiscoveryStarted(type: String) = Unit
        override fun onDiscoveryStopped(type: String) = Unit
        override fun onServiceLost(service: NsdServiceInfo) = Unit
    }
}
