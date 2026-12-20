package com.nungil.core.devices

import java.io.BufferedInputStream
import java.io.Closeable
import java.io.IOException
import java.io.InputStream

/**
 * Pictures out of an MJPEG stream (multipart/x-mixed-replace), the way small cameras send video: one JPEG after another
 * with a few header lines between them. The boundary is not used: cameras write it in their own ways, while every JPEG
 * begins and ends with the same two bytes.
 */
class MjpegStream(input: InputStream, private val maxBytes: Int = 8_000_000) : Closeable {
    private val input = BufferedInputStream(input, 64 * 1024)
    private val line = StringBuilder()
    private var buffer = ByteArray(64 * 1024)
    private var size = 0

    /** At least one more picture has come already: this one is old. */
    val behind: Boolean get() = size > 0 && runCatching { input.available() }.getOrDefault(0) > size

    /** The next JPEG, or null at the end of the stream. */
    fun next(): ByteArray? {
        var length = -1
        var before = -1
        line.setLength(0)
        while (true) {
            val b = input.read()
            if (b < 0) return null
            if (before == 0xFF && b == 0xD8) return picture(length)
            when {
                b == '\n'.code -> {
                    lengthOf(line)?.let { length = it }
                    line.setLength(0)
                }
                line.length < MAX_LINE -> line.append(b.toChar())
            }
            before = b
        }
    }

    private fun lengthOf(line: CharSequence): Int? {
        val text = line.trim()
        if (!text.startsWith("content-length:", ignoreCase = true)) return null
        return text.substring("content-length:".length).trim().toIntOrNull()?.takeIf { it > 2 }
    }

    private fun picture(length: Int): ByteArray? {
        size = 0
        put(0xFF)
        put(0xD8)
        if (length > maxBytes) throw IOException("A picture of $length bytes")
        if (length > 0) {
            room(length)
            while (size < length) {
                val n = input.read(buffer, size, length - size)
                if (n < 0) return null
                size += n
            }
        } else {
            var before = -1
            while (true) {
                val b = input.read()
                if (b < 0) return null
                put(b)
                if (before == 0xFF && b == 0xD9) break
                if (size > maxBytes) throw IOException("A picture without an end")
                before = b
            }
        }
        return buffer.copyOf(size)
    }

    private fun put(b: Int) {
        room(size + 1)
        buffer[size++] = b.toByte()
    }

    private fun room(wanted: Int) {
        if (wanted > buffer.size) buffer = buffer.copyOf(maxOf(wanted, buffer.size * 2))
    }

    override fun close() = input.close()

    private companion object {
        const val MAX_LINE = 200
    }
}
