package eu.kanade.tachiyomi.ui.reader

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import java.io.InputStream
import kotlin.math.abs

object KuroBlankPageDetector {

    /**
     * Checks whether an array of 0..255 pixel luminances represents a nearly solid blank page.
     */
    fun isUniformPixels(
        lumas: IntArray,
        maxDeviation: Int = 12,
        minUniformRatio: Float = 0.992f,
    ): Boolean {
        if (lumas.isEmpty()) return false
        val ref = lumas[0]
        var uniformCount = 0
        for (luma in lumas) {
            if (abs(luma - ref) <= maxDeviation) {
                uniformCount++
            }
        }
        return uniformCount.toFloat() / lumas.size.toFloat() >= minUniformRatio
    }

    /**
     * Downsamples [inputStream] into a tiny RGB_565 bitmap and checks if its sampled grid is solid blank.
     */
    fun isBlankImage(inputStream: InputStream): Boolean {
        var bitmap: Bitmap? = null
        return try {
            val options = BitmapFactory.Options().apply {
                inSampleSize = 16
                inPreferredConfig = Bitmap.Config.RGB_565
            }
            bitmap = BitmapFactory.decodeStream(inputStream, null, options) ?: return false
            val w = bitmap.width
            val h = bitmap.height
            if (w <= 0 || h <= 0) return false

            val cols = w.coerceAtMost(24)
            val rows = h.coerceAtMost(24)
            val lumas = IntArray(cols * rows)
            var idx = 0
            for (r in 0 until rows) {
                val y = (r * h) / rows
                for (c in 0 until cols) {
                    val x = (c * w) / cols
                    val px = bitmap.getPixel(x, y)
                    val luma = (Color.red(px) * 299 + Color.green(px) * 587 + Color.blue(px) * 114) / 1000
                    lumas[idx++] = luma
                }
            }
            isUniformPixels(lumas)
        } catch (_: Throwable) {
            false
        } finally {
            bitmap?.recycle()
        }
    }
}
