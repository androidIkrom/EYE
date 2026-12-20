package com.nungil.core.devices

import java.net.InetAddress

/**
 * The address of a camera on the glasses, as a person types it: "192.168.4.1" is enough. Only a device on the same
 * local network counts: the picture from someone's head must not go through the internet unprotected, and the app
 * must not open cameras that are far away.
 */
object CameraAddress {
    private val SHAPE = Regex("""^(?:(http|rtsp)://)?(?:([^@/?#]+)@)?([a-z0-9.-]+)(?::(\d{1,5}))?([/?].*)?$""", RegexOption.IGNORE_CASE)
    private val IPV4 = Regex("""\d{1,3}(?:\.\d{1,3}){3}""")

    /** Where small cameras put their stream: ESP32-CAM's own example first, then phone camera apps and mjpg-streamer. */
    private val USUAL = listOf(":81/stream", "/stream", ":8080/video", ":8080/?action=stream")
    private val USUAL_PATHS = listOf("/stream", "/video", "/?action=stream", "/")

    /** The full addresses to try for what was [typed], the likeliest first; none when it is no local address. */
    fun candidates(typed: String): List<String> {
        val m = SHAPE.matchEntire(typed.trim()) ?: return emptyList()
        val (scheme, user, host, port, path) = m.destructured
        if (!isLocalName(host) || port.isNotEmpty() && port.toInt() !in 1..65535) return emptyList()
        val at = (if (user.isEmpty()) "" else "$user@") + host.lowercase()
        val withPort = if (port.isEmpty()) at else "$at:$port"
        return when {
            scheme.equals("rtsp", ignoreCase = true) -> listOf("rtsp://$withPort$path")
            path.isNotEmpty() -> listOf("http://$withPort$path")
            port.isNotEmpty() -> USUAL_PATHS.map { "http://$withPort$it" }
            else -> USUAL.map { "http://$at$it" } + "rtsp://$at:8554/" + "rtsp://$at:554/"
        }
    }

    /** A name that can only be on the local network, or a number that is. A plain name is asked again ([isLocal]). */
    fun isLocalName(host: String): Boolean = when {
        IPV4.matches(host) -> host.split('.').map { it.toInt() }.let { b -> b.all { it in 0..255 } && isLocal(b) }
        host.lowercase().endsWith(".local") -> host.length > ".local".length
        else -> host.isNotEmpty() && '.' !in host && host.any { it.isLetter() }
    }

    /** The address a name led to, before anything is asked of it. */
    fun isLocal(address: InetAddress): Boolean =
        address.isSiteLocalAddress || address.isLinkLocalAddress || address.isLoopbackAddress

    private fun isLocal(b: List<Int>): Boolean =
        b[0] == 10 || b[0] == 127 || b[0] == 192 && b[1] == 168 || b[0] == 172 && b[1] in 16..31 || b[0] == 169 && b[1] == 254

    /** The host of a full address. */
    fun host(url: String): String = SHAPE.matchEntire(url)?.groupValues?.get(3).orEmpty()

    /** [url] with the number its name led to, so the name is not looked up a second time. */
    fun withHost(url: String, number: String): String {
        val range = SHAPE.matchEntire(url)?.groups?.get(3)?.range ?: return url
        return url.replaceRange(range, number)
    }

    /** "user:password" of a full address, or null. */
    fun credentials(url: String): String? = SHAPE.matchEntire(url)?.groupValues?.get(2)?.ifEmpty { null }

    /** The address without its password, for the screen and the log. */
    fun shown(url: String): String = credentials(url)?.let { url.replaceFirst("$it@", "") } ?: url
}
