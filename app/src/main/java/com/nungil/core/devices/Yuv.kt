package com.nungil.core.devices

/** One plane of a decoded video picture: its bytes, how far apart its rows and its pixels lie. */
class Plane(val bytes: ByteArray, val rowStride: Int, val pixelStride: Int)

/** A decoded video picture (YUV 4:2:0, BT.601, the range cameras send) as ARGB pixels. */
object Yuv {
    fun toArgb(y: Plane, u: Plane, v: Plane, left: Int, top: Int, width: Int, height: Int, out: IntArray) {
        var i = 0
        for (row in 0 until height) {
            val yRow = (row + top) * y.rowStride
            val uRow = (row + top) / 2 * u.rowStride
            val vRow = (row + top) / 2 * v.rowStride
            for (col in 0 until width) {
                val x = col + left
                val c = 1192 * maxOf(0, (y.bytes[yRow + x * y.pixelStride].toInt() and 0xFF) - 16)
                val d = (u.bytes[uRow + x / 2 * u.pixelStride].toInt() and 0xFF) - 128
                val e = (v.bytes[vRow + x / 2 * v.pixelStride].toInt() and 0xFF) - 128
                val r = (c + 1634 * e) shr 10
                val g = (c - 833 * e - 400 * d) shr 10
                val b = (c + 2066 * d) shr 10
                out[i++] = -0x1000000 or (byte(r) shl 16) or (byte(g) shl 8) or byte(b)
            }
        }
    }

    private fun byte(v: Int) = if (v < 0) 0 else if (v > 255) 255 else v
}
