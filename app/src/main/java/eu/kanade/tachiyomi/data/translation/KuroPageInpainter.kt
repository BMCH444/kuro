package eu.kanade.tachiyomi.data.translation

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import eu.kanade.domain.kuro.KuroBubbleBgColor
import eu.kanade.domain.kuro.KuroTranslatedBubble
import eu.kanade.domain.kuro.KuroTranslationDisplayMode
import eu.kanade.domain.kuro.KuroTranslationRenderStyle
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Pluggable stage that cleans or masks original speech bubble regions prior to rendering translations.
 *
 * Future AI/neural inpainting backends (e.g. ONNX LaMa or a remote inpainting endpoint) can implement
 * this interface cleanly without changing the translation cache, API layer, or overlay text renderer.
 */
interface KuroPageInpainter {
    val id: String

    /**
     * Prepares [canvas] using [sourceBitmap] and returns the resolved background ARGB fill color
     * for each bubble ID so text contrast adapts accurately.
     */
    fun cleanBubbles(
        sourceBitmap: Bitmap,
        canvas: Canvas,
        bubbles: List<KuroTranslatedBubble>,
        style: KuroTranslationRenderStyle,
        displayMode: KuroTranslationDisplayMode,
    ): Map<Int, Int>
}

/**
 * Default fast inpainter that samples edge pixels of each detected bubble when `AUTO_MATCH` is enabled
 * and paints a soft rounded mask preserving comic speech-bubble tone (white, dark, or cream).
 */
class KuroBubbleMaskInpainter : KuroPageInpainter {
    override val id: String = "bubble_mask_v1"

    override fun cleanBubbles(
        sourceBitmap: Bitmap,
        canvas: Canvas,
        bubbles: List<KuroTranslatedBubble>,
        style: KuroTranslationRenderStyle,
        displayMode: KuroTranslationDisplayMode,
    ): Map<Int, Int> {
        val width = sourceBitmap.width.toFloat()
        val height = sourceBitmap.height.toFloat()
        if (width <= 0f || height <= 0f) return emptyMap()

        if (displayMode == KuroTranslationDisplayMode.TRANSLATION_ONLY) {
            val veilPaint = Paint().apply {
                color = Color.argb(120, 12, 10, 18)
                this.style = Paint.Style.FILL
            }
            canvas.drawRect(0f, 0f, width, height, veilPaint)
        }

        val effectiveAlphaPercent = if (displayMode == KuroTranslationDisplayMode.TRANSLATION_ONLY) {
            100
        } else {
            style.bgOpacityPercent.coerceIn(50, 100)
        }
        val alphaInt = ((effectiveAlphaPercent / 100f) * 255f).roundToInt().coerceIn(0, 255)

        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.style = Paint.Style.FILL
        }
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.style = Paint.Style.STROKE
            strokeWidth = max(1.5f, min(width, height) * 0.002f)
        }

        val resolvedColors = HashMap<Int, Int>(bubbles.size)
        val rect = RectF()
        for (bubble in bubbles) {
            val left = (bubble.left * width).coerceIn(0f, width - 2f)
            val top = (bubble.top * height).coerceIn(0f, height - 2f)
            val right = (bubble.right * width).coerceIn(left + 2f, width)
            val bottom = (bubble.bottom * height).coerceIn(top + 2f, height)

            val padX = ((right - left) * 0.05f).coerceAtMost(14f)
            val padY = ((bottom - top) * 0.05f).coerceAtMost(14f)
            rect.set(
                (left - padX).coerceAtLeast(0f),
                (top - padY).coerceAtLeast(0f),
                (right + padX).coerceAtMost(width),
                (bottom + padY).coerceAtMost(height),
            )

            val baseColor = when (style.bgColor) {
                KuroBubbleBgColor.AUTO_MATCH -> sampleBubblePerimeterColor(sourceBitmap, rect)
                else -> style.bgColor.argb
            }
            resolvedColors[bubble.id] = baseColor

            val radius = min(rect.width(), rect.height()) * 0.2f
            paint.color = Color.argb(
                alphaInt,
                Color.red(baseColor),
                Color.green(baseColor),
                Color.blue(baseColor),
            )
            canvas.drawRoundRect(rect, radius, radius, paint)

            if (displayMode == KuroTranslationDisplayMode.TRANSLATION_ONLY) {
                val luma = Color.red(baseColor) * 299 + Color.green(baseColor) * 587 + Color.blue(baseColor) * 114
                borderPaint.color = if (luma > 140_000) {
                    Color.argb(90, 0, 0, 0)
                } else {
                    Color.argb(90, 255, 255, 255)
                }
                canvas.drawRoundRect(rect, radius, radius, borderPaint)
            }
        }
        return resolvedColors
    }

    private fun sampleBubblePerimeterColor(bitmap: Bitmap, rect: RectF): Int {
        val minX = rect.left.roundToInt().coerceIn(0, bitmap.width - 1)
        val maxX = rect.right.roundToInt().coerceIn(minX, bitmap.width - 1)
        val minY = rect.top.roundToInt().coerceIn(0, bitmap.height - 1)
        val maxY = rect.bottom.roundToInt().coerceIn(minY, bitmap.height - 1)
        val insetX = ((maxX - minX) * 0.12f).roundToInt().coerceAtLeast(1)
        val insetY = ((maxY - minY) * 0.12f).roundToInt().coerceAtLeast(1)

        val x1 = (minX + insetX).coerceIn(0, bitmap.width - 1)
        val x2 = (maxX - insetX).coerceIn(0, bitmap.width - 1)
        val midX = ((minX + maxX) / 2).coerceIn(0, bitmap.width - 1)
        val y1 = (minY + insetY).coerceIn(0, bitmap.height - 1)
        val y2 = (maxY - insetY).coerceIn(0, bitmap.height - 1)
        val midY = ((minY + maxY) / 2).coerceIn(0, bitmap.height - 1)

        val samples = intArrayOf(
            bitmap.getPixel(x1, y1),
            bitmap.getPixel(midX, y1),
            bitmap.getPixel(x2, y1),
            bitmap.getPixel(x1, midY),
            bitmap.getPixel(x2, midY),
            bitmap.getPixel(x1, y2),
            bitmap.getPixel(midX, y2),
            bitmap.getPixel(x2, y2),
        )
        val sortedByLuma = samples.sortedBy { px ->
            Color.red(px) * 299 + Color.green(px) * 587 + Color.blue(px) * 114
        }
        val medianPx = sortedByLuma[sortedByLuma.size / 2]
        val luma = Color.red(medianPx) * 299 + Color.green(medianPx) * 587 + Color.blue(medianPx) * 114
        return when {
            luma > 220_000 -> Color.WHITE
            luma < 45_000 -> Color.rgb(20, 20, 26)
            else -> medianPx
        }
    }
}

/**
 * Transparent passthrough inpainter useful for future comparison or external pre-cleaned images.
 */
class KuroNoOpInpainter : KuroPageInpainter {
    override val id: String = "noop_v1"

    override fun cleanBubbles(
        sourceBitmap: Bitmap,
        canvas: Canvas,
        bubbles: List<KuroTranslatedBubble>,
        style: KuroTranslationRenderStyle,
        displayMode: KuroTranslationDisplayMode,
    ): Map<Int, Int> = emptyMap()
}
