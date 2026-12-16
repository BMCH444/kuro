package eu.kanade.domain.kuro

import android.content.Context
import android.graphics.Bitmap
import coil3.asDrawable
import coil3.imageLoader
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import coil3.size.Size
import eu.kanade.tachiyomi.util.system.getBitmapOrNull
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import tachiyomi.domain.manga.model.Manga
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Extracts a vivid seed accent color from cover pixels or a Manga thumbnail for Dynamic Cover-Art Theming.
 */
object KuroCoverColorExtractor {

    private const val MAX_CACHE_ENTRIES = 96
    private const val MIN_VIVID_PIXELS = 12
    private const val HUE_BINS = 24

    private val cacheLock = Any()
    private val cache = object : LinkedHashMap<String, Int?>(MAX_CACHE_ENTRIES, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Int?>): Boolean {
            return size > MAX_CACHE_ENTRIES
        }
    }

    suspend fun extractCoverAccentColor(
        context: Context,
        manga: Manga,
    ): Int? {
        val cacheKey = "${manga.id}_${manga.coverLastModified}_${manga.thumbnailUrl.orEmpty()}"
        synchronized(cacheLock) {
            if (cache.containsKey(cacheKey)) {
                return cache[cacheKey]
            }
        }

        val result = withContext(Dispatchers.IO) {
            try {
                val request = ImageRequest.Builder(context)
                    .data(manga)
                    .size(Size(64, 96))
                    .build()
                val imageResult = context.imageLoader.execute(request)
                if (imageResult !is SuccessResult) {
                    return@withContext null to false
                }
                val drawable = imageResult.image.asDrawable(context.resources)
                val rawBitmap = drawable.getBitmapOrNull() ?: return@withContext null to false
                val softBitmap = if (rawBitmap.config == Bitmap.Config.HARDWARE) {
                    rawBitmap.copy(Bitmap.Config.ARGB_8888, false)
                } else {
                    rawBitmap
                } ?: return@withContext null to false

                val pixels = IntArray(softBitmap.width * softBitmap.height)
                softBitmap.getPixels(pixels, 0, softBitmap.width, 0, 0, softBitmap.width, softBitmap.height)
                if (softBitmap !== rawBitmap && !softBitmap.isRecycled) {
                    softBitmap.recycle()
                }
                extractVibrantAccentColor(pixels) to true
            } catch (e: CancellationException) {
                throw e
            } catch (_: Throwable) {
                null to false
            }
        }

        val (extracted, shouldCache) = result
        if (shouldCache) {
            synchronized(cacheLock) {
                cache[cacheKey] = extracted
            }
        }
        return extracted
    }

    fun extractVibrantAccentColor(pixels: IntArray): Int? {
        if (pixels.isEmpty()) return null
        val stride = (pixels.size / 4096).coerceAtLeast(1)

        val binWeight = FloatArray(HUE_BINS)
        val binSin = FloatArray(HUE_BINS)
        val binCos = FloatArray(HUE_BINS)
        val binSat = FloatArray(HUE_BINS)
        val binLight = FloatArray(HUE_BINS)
        val binCount = IntArray(HUE_BINS)
        var vividCount = 0

        val hsl = FloatArray(3)
        var idx = 0
        while (idx < pixels.size) {
            val argb = pixels[idx]
            idx += stride

            val alpha = (argb ushr 24) and 0xFF
            if (alpha < 128) continue

            rgbToHsl(
                r = (argb ushr 16) and 0xFF,
                g = (argb ushr 8) and 0xFF,
                b = argb and 0xFF,
                out = hsl,
            )
            val hue = hsl[0]
            val sat = hsl[1]
            val light = hsl[2]
            if (sat < 0.18f || light < 0.14f || light > 0.88f) continue

            vividCount++
            val bin = ((hue / 360f) * HUE_BINS).toInt().coerceIn(0, HUE_BINS - 1)
            val weight = (0.4f + sat * 1.4f) * (1f - abs(light - 0.52f)).coerceAtLeast(0.1f)
            val rad = Math.toRadians(hue.toDouble())

            binWeight[bin] += weight
            binCos[bin] += (kotlin.math.cos(rad) * weight).toFloat()
            binSin[bin] += (kotlin.math.sin(rad) * weight).toFloat()
            binSat[bin] += sat * weight
            binLight[bin] += light * weight
            binCount[bin]++
        }

        if (vividCount < MIN_VIVID_PIXELS) return null

        var bestBin = -1
        var bestWeight = 0f
        for (b in 0 until HUE_BINS) {
            if (binCount[b] > 0 && binWeight[b] > bestWeight) {
                bestWeight = binWeight[b]
                bestBin = b
            }
        }
        if (bestBin < 0 || bestWeight <= 0f) return null

        val avgHueRad = kotlin.math.atan2(binSin[bestBin].toDouble(), binCos[bestBin].toDouble())
        var avgHue = Math.toDegrees(avgHueRad).toFloat()
        if (avgHue < 0f) avgHue += 360f
        val avgSat = (binSat[bestBin] / bestWeight).coerceIn(0.48f, 0.88f)
        val avgLight = (binLight[bestBin] / bestWeight).coerceIn(0.46f, 0.64f)

        return hslToArgb(avgHue, avgSat, avgLight)
    }

    private fun rgbToHsl(r: Int, g: Int, b: Int, out: FloatArray) {
        val rf = r / 255f
        val gf = g / 255f
        val bf = b / 255f
        val max = maxOf(rf, gf, bf)
        val min = minOf(rf, gf, bf)
        val delta = max - min
        val l = (max + min) / 2f

        val h: Float
        val s: Float
        if (delta == 0f) {
            h = 0f
            s = 0f
        } else {
            s = delta / (1f - abs(2f * l - 1f))
            h = when (max) {
                rf -> 60f * (((gf - bf) / delta) % 6f)
                gf -> 60f * (((bf - rf) / delta) + 2f)
                else -> 60f * (((rf - gf) / delta) + 4f)
            }.let { if (it < 0f) it + 360f else it }
        }
        out[0] = h
        out[1] = s.coerceIn(0f, 1f)
        out[2] = l.coerceIn(0f, 1f)
    }

    private fun hslToArgb(hue: Float, sat: Float, light: Float): Int {
        val c = (1f - abs(2f * light - 1f)) * sat
        val x = c * (1f - abs((hue / 60f) % 2f - 1f))
        val m = light - c / 2f
        val (rf, gf, bf) = when {
            hue < 60f -> Triple(c, x, 0f)
            hue < 120f -> Triple(x, c, 0f)
            hue < 180f -> Triple(0f, c, x)
            hue < 240f -> Triple(0f, x, c)
            hue < 300f -> Triple(x, 0f, c)
            else -> Triple(c, 0f, x)
        }
        val r = ((rf + m) * 255f).roundToInt().coerceIn(0, 255)
        val g = ((gf + m) * 255f).roundToInt().coerceIn(0, 255)
        val b = ((bf + m) * 255f).roundToInt().coerceIn(0, 255)
        return (0xFF shl 24) or (r shl 16) or (g shl 8) or b
    }
}
