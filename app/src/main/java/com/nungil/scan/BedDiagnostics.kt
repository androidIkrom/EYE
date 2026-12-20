package com.nungil.scan

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.util.Log
import com.nungil.contract.Detection
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Temporary, for Live saying "a gray bed" at a desk (live-quality plan, Task 5): when the detector sees a bed, the
 * frame is saved with every box drawn (the bed red, the rest yellow, each with its label and score), for
 * `adb pull /sdcard/Android/data/com.nungil/files/beds`. Remove after.
 */
internal object BedDiagnostics {
    private const val MAX = 30
    private var saved = 0

    fun save(context: Context, frame: Bitmap, seen: List<Detection>) {
        val beds = seen.filter { it.label == "bed" }
        if (beds.isEmpty() || saved >= MAX) return
        val dir = context.getExternalFilesDir("beds") ?: return
        val n = saved++
        val bed = beds.maxBy { it.score }
        val name = SimpleDateFormat("HHmmss-SSS", Locale.US).format(Date()) + "-$n-bed-" + String.format(Locale.US, "%.2f", bed.score)
        try {
            val marked = frame.copy(Bitmap.Config.ARGB_8888, true)
            val canvas = Canvas(marked)
            for (d in seen) {
                val color = if (d.label == "bed") Color.RED else Color.YELLOW
                val r = RectF(d.box.left * marked.width, d.box.top * marked.height, d.box.right * marked.width, d.box.bottom * marked.height)
                canvas.drawRect(r, Paint().apply { this.color = color; style = Paint.Style.STROKE; strokeWidth = 3f })
                canvas.drawText(
                    String.format(Locale.US, "%s %.2f", d.label, d.score), r.left + 4, r.top + 18,
                    Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color; textSize = 16f },
                )
            }
            File(dir, "$name.jpg").outputStream().use { marked.compress(Bitmap.CompressFormat.JPEG, 85, it) }
            Log.i("Nungil", "Bed frame saved: $name, box ${bed.box}")
        } catch (e: Exception) {
            Log.i("Nungil", "Bed frame not saved: ${e.message}")
        }
    }
}
