package com.nungil.items

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.util.Log
import com.nungil.contract.Box
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Temporary, for the charger that gets no frame in Live (live-quality plan, Task 2 follow-up): saves what the
 * segmenter cut out of each searched square, for `adb pull /sdcard/Android/data/com.nungil/files/cuts`.
 * The frame with the square (yellow) and the cut (green), and the item-alone image that was matched. Remove after.
 */
internal object CutDiagnostics {
    private const val MAX = 40
    private var saved = 0

    fun save(context: Context, frame: Bitmap, square: Box, cut: Box?, alone: Bitmap?, best: String?) {
        if (saved >= MAX) return
        val dir = context.getExternalFilesDir("cuts") ?: return
        val n = saved++
        val name = SimpleDateFormat("HHmmss-SSS", Locale.US).format(Date()) + "-$n"
        val what = best?.replace(Regex("[^A-Za-z0-9.]+"), "_") ?: "nothing"
        try {
            val marked = frame.copy(Bitmap.Config.ARGB_8888, true)
            val canvas = Canvas(marked)
            canvas.drawRect(rect(square, marked), paint(Color.YELLOW))
            cut?.let { canvas.drawRect(rect(it, marked), paint(Color.GREEN)) }
            write(File(dir, "$name-frame-$what.jpg"), marked)
            alone?.let { write(File(dir, "$name-alone.jpg"), it) }
            Log.i("Nungil", "Cut saved: $name $what, square $square, cut $cut")
        } catch (e: Exception) {
            Log.i("Nungil", "Cut not saved: ${e.message}")
        }
    }

    private fun rect(b: Box, image: Bitmap) =
        android.graphics.RectF(b.left * image.width, b.top * image.height, b.right * image.width, b.bottom * image.height)

    private fun paint(color: Int) = Paint().apply { this.color = color; style = Paint.Style.STROKE; strokeWidth = 3f }

    private fun write(file: File, image: Bitmap) = file.outputStream().use { image.compress(Bitmap.CompressFormat.JPEG, 85, it) }
}
