package eu.kanade.presentation.reader.novel

import android.graphics.Bitmap
import androidx.core.graphics.scale
import kotlin.math.roundToInt

/**
 * A small copy of [picture], blurred by [strength] from 0 to 1. Done by hand, as the blur of the system needs
 * Android 12 and would be missing from the picture a card is saved as.
 */
internal fun softBlur(picture: Bitmap, strength: Float): Bitmap {
    val radius = (strength * MAX_RADIUS).roundToInt()
    if (radius == 0) return picture

    val width = picture.width.coerceAtMost(BLURRED_WIDTH)
    val height = (picture.height * width / picture.width.toFloat()).roundToInt().coerceAtLeast(1)
    var pixels = IntArray(width * height)
    picture.scale(width, height).copy(Bitmap.Config.ARGB_8888, false)
        .getPixels(pixels, 0, width, 0, 0, width, height)
    // Three averages one after the other look like a true blur
    repeat(PASSES) {
        // Each pass also swaps rows and columns, so that two of them go over both
        pixels = averageRows(pixels, width, height, radius)
        pixels = averageRows(pixels, height, width, radius)
    }
    return Bitmap.createBitmap(pixels, width, height, Bitmap.Config.ARGB_8888)
}

/** Averages each pixel with those up to [radius] beside it, and returns the result with rows as columns. */
internal fun averageRows(pixels: IntArray, width: Int, height: Int, radius: Int): IntArray {
    val result = IntArray(pixels.size)
    val count = radius * 2 + 1
    for (y in 0 until height) {
        var red = 0
        var green = 0
        var blue = 0
        fun add(x: Int, sign: Int) {
            val pixel = pixels[y * width + x.coerceIn(0, width - 1)]
            red += sign * (pixel shr 16 and 0xFF)
            green += sign * (pixel shr 8 and 0xFF)
            blue += sign * (pixel and 0xFF)
        }
        for (x in -radius..radius) add(x, 1)
        for (x in 0 until width) {
            result[x * height + y] =
                (0xFF shl 24) or (red / count shl 16) or (green / count shl 8) or (blue / count)
            add(x + radius + 1, 1)
            add(x - radius, -1)
        }
    }
    return result
}

private const val MAX_RADIUS = 28
private const val BLURRED_WIDTH = 320
private const val PASSES = 3
