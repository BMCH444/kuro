package eu.kanade.tachiyomi.data.coil

import android.graphics.Bitmap
import android.graphics.Color
import coil3.size.Size
import coil3.transform.Transformation

/** Cuts the empty margin off an icon, so icons drawn with different margins end up the same size. */
object TrimTransparentEdgesTransformation : Transformation() {

    override val cacheKey = "trim_transparent_edges"

    override suspend fun transform(input: Bitmap, size: Size): Bitmap {
        val pixels = IntArray(input.width * input.height)
        input.getPixels(pixels, 0, input.width, 0, 0, input.width, input.height)

        var left = input.width
        var right = -1
        var top = input.height
        var bottom = -1
        pixels.forEachIndexed { index, pixel ->
            if (Color.alpha(pixel) < MIN_ALPHA) return@forEachIndexed
            val x = index % input.width
            val y = index / input.width
            left = minOf(left, x)
            right = maxOf(right, x)
            top = minOf(top, y)
            bottom = maxOf(bottom, y)
        }

        if (right < 0) return input
        return Bitmap.createBitmap(input, left, top, right - left + 1, bottom - top + 1)
    }
}

// High enough to leave out the drop shadow around an icon
private const val MIN_ALPHA = 200
