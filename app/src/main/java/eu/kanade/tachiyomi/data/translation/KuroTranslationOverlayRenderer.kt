package eu.kanade.tachiyomi.data.translation

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.core.content.res.ResourcesCompat
import androidx.core.graphics.withTranslation
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import eu.kanade.domain.kuro.KuroBubbleBgColor
import eu.kanade.domain.kuro.KuroBubbleFont
import eu.kanade.domain.kuro.KuroBubbleTextColor
import eu.kanade.domain.kuro.KuroPageTranslation
import eu.kanade.domain.kuro.KuroTranslatedBubble
import eu.kanade.domain.kuro.KuroTranslationDisplayMode
import eu.kanade.domain.kuro.KuroTranslationRenderStyle
import eu.kanade.tachiyomi.R
import java.io.ByteArrayOutputStream
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

@SingleIn(AppScope::class)
class KuroTranslationOverlayRenderer(
    private val context: Context,
    private val inpainter: KuroPageInpainter,
) {

    @Inject
    constructor(context: Context) : this(context, KuroBubbleMaskInpainter())

    private var tajawalBold: Typeface? = null
    private var ibmPlexBold: Typeface? = null

    fun renderToJpegBytes(
        rawBytes: ByteArray,
        translation: KuroPageTranslation,
        style: KuroTranslationRenderStyle,
        displayMode: KuroTranslationDisplayMode,
    ): ByteArray? {
        if (translation.bubbles.isEmpty() || displayMode == KuroTranslationDisplayMode.ORIGINAL) {
            return null
        }

        val canvasBitmap = decodeBoundedMutableBitmap(rawBytes) ?: return null

        return try {
            val canvas = Canvas(canvasBitmap)
            val resolvedBgColors = inpainter.cleanBubbles(
                sourceBitmap = canvasBitmap,
                canvas = canvas,
                bubbles = translation.bubbles,
                style = style,
                displayMode = displayMode,
            )

            val textPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                isSubpixelText = true
            }
            val strokePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                this.style = Paint.Style.STROKE
                strokeJoin = Paint.Join.ROUND
            }

            val pageW = canvasBitmap.width.toFloat()
            val pageH = canvasBitmap.height.toFloat()

            for (bubble in translation.bubbles) {
                drawBubbleText(
                    canvas = canvas,
                    pageWidth = pageW,
                    pageHeight = pageH,
                    bubble = bubble,
                    resolvedBgColor = resolvedBgColors[bubble.id],
                    style = style,
                    displayMode = displayMode,
                    textPaint = textPaint,
                    strokePaint = strokePaint,
                )
            }

            val output = ByteArrayOutputStream()
            canvasBitmap.compress(Bitmap.CompressFormat.JPEG, 92, output)
            output.toByteArray()
        } finally {
            canvasBitmap.recycle()
        }
    }

    private fun drawBubbleText(
        canvas: Canvas,
        pageWidth: Float,
        pageHeight: Float,
        bubble: KuroTranslatedBubble,
        resolvedBgColor: Int?,
        style: KuroTranslationRenderStyle,
        displayMode: KuroTranslationDisplayMode,
        textPaint: TextPaint,
        strokePaint: TextPaint,
    ) {
        val rawLeft = (bubble.left * pageWidth).coerceIn(0f, pageWidth - 4f)
        val rawTop = (bubble.top * pageHeight).coerceIn(0f, pageHeight - 4f)
        val rawRight = (bubble.right * pageWidth).coerceIn(rawLeft + 4f, pageWidth)
        val rawBottom = (bubble.bottom * pageHeight).coerceIn(rawTop + 4f, pageHeight)

        val padX = (rawRight - rawLeft) * 0.08f
        val padY = (rawBottom - rawTop) * 0.08f
        val boxWidth = (rawRight - rawLeft - padX * 2f).roundToInt().coerceAtLeast(16)
        val boxHeight = (rawBottom - rawTop - padY * 2f).coerceAtLeast(16f)
        val boxLeft = rawLeft + padX
        val boxTop = rawTop + padY

        val typeface = resolveTypeface(style.font, bubble.isRtl)
        val effectiveTextColor = resolveTextColor(style, resolvedBgColor)
        val formattedText = formatForDirection(bubble.translatedText, bubble.isRtl)

        textPaint.typeface = typeface
        textPaint.color = effectiveTextColor

        val minSizePx = max(9f, pageWidth * 0.014f)
        val baseMaxPx = max(minSizePx + 2f, min(boxHeight * 0.45f, pageWidth * 0.048f))
        val scaledMaxPx = (baseMaxPx * (style.fontScalePercent / 100f)).coerceAtLeast(minSizePx)

        val (layout, fittedTextSize) = findFittingLayout(
            text = formattedText,
            paint = textPaint,
            maxWidth = boxWidth,
            maxHeight = boxHeight.roundToInt().coerceAtLeast(16),
            minSizePx = minSizePx,
            maxSizePx = scaledMaxPx,
        )

        val drawX = boxLeft
        val drawY = boxTop + ((boxHeight - layout.height).coerceAtLeast(0f) / 2f)

        val useOutline = displayMode == KuroTranslationDisplayMode.OVERLAY && style.bgOpacityPercent < 78
        if (useOutline) {
            strokePaint.typeface = typeface
            strokePaint.textSize = fittedTextSize
            strokePaint.strokeWidth = max(2f, fittedTextSize * 0.14f)
            strokePaint.color = if (isColorDark(effectiveTextColor)) Color.WHITE else Color.BLACK
            val outlineLayout = buildStaticLayout(formattedText, strokePaint, boxWidth)
            canvas.withTranslation(drawX, drawY) {
                outlineLayout.draw(this)
                layout.draw(this)
            }
        } else {
            canvas.withTranslation(drawX, drawY) {
                layout.draw(this)
            }
        }
    }

    private fun resolveTextColor(style: KuroTranslationRenderStyle, resolvedBgColor: Int?): Int {
        val chosen = style.textColor.argb
        if (style.bgColor != KuroBubbleBgColor.AUTO_MATCH || resolvedBgColor == null) {
            return chosen
        }
        val bgIsDark = isColorDark(resolvedBgColor)
        val textIsDark = isColorDark(chosen)
        return when {
            bgIsDark && textIsDark && style.textColor == KuroBubbleTextColor.BLACK -> Color.WHITE
            bgIsDark && textIsDark && style.textColor == KuroBubbleTextColor.DARK_PURPLE -> Color.WHITE
            !bgIsDark && !textIsDark -> Color.rgb(17, 17, 17)
            else -> chosen
        }
    }

    private fun isColorDark(color: Int): Boolean {
        val luma = Color.red(color) * 299 + Color.green(color) * 587 + Color.blue(color) * 114
        return luma < 128_000
    }

    private fun formatForDirection(text: String, isRtl: Boolean): String {
        if (!isRtl) return text
        val lines = text.split('\n')
        return lines.joinToString("\n") { line ->
            if (line.isBlank()) line else "\u2067$line\u2069"
        }
    }

    private fun findFittingLayout(
        text: String,
        paint: TextPaint,
        maxWidth: Int,
        maxHeight: Int,
        minSizePx: Float,
        maxSizePx: Float,
    ): Pair<StaticLayout, Float> {
        var low = minSizePx
        var high = max(minSizePx, maxSizePx)
        paint.textSize = high
        val initial = buildStaticLayout(text, paint, maxWidth)
        if (initial.height <= maxHeight && initial.lineCount > 0) {
            return initial to high
        }

        var bestLayout: StaticLayout? = null
        var bestSize = low
        repeat(9) {
            val mid = (low + high) / 2f
            paint.textSize = mid
            val candidate = buildStaticLayout(text, paint, maxWidth)
            if (candidate.height <= maxHeight) {
                bestLayout = candidate
                bestSize = mid
                low = mid
            } else {
                high = mid
            }
        }
        val chosen = bestLayout
        if (chosen != null) {
            paint.textSize = bestSize
            return chosen to bestSize
        }
        paint.textSize = low
        return buildStaticLayout(text, paint, maxWidth) to low
    }

    private fun buildStaticLayout(text: CharSequence, paint: TextPaint, width: Int): StaticLayout {
        return StaticLayout.Builder
            .obtain(text, 0, text.length, paint, width.coerceAtLeast(1))
            .setAlignment(Layout.Alignment.ALIGN_CENTER)
            .setIncludePad(false)
            .setLineSpacing(0f, 1.05f)
            .build()
    }

    private fun resolveTypeface(font: KuroBubbleFont, isRtl: Boolean): Typeface {
        return when (font) {
            KuroBubbleFont.AUTO -> if (isRtl) loadTajawal() else Typeface.DEFAULT_BOLD
            KuroBubbleFont.TAJAWAL -> loadTajawal()
            KuroBubbleFont.IBM_PLEX_ARABIC -> loadIbmPlex()
            KuroBubbleFont.SYSTEM -> Typeface.DEFAULT_BOLD
        }
    }

    private fun loadTajawal(): Typeface {
        tajawalBold?.let { return it }
        val loaded = runCatching {
            ResourcesCompat.getFont(context, R.font.tajawal_bold)
        }.getOrNull() ?: Typeface.DEFAULT_BOLD
        tajawalBold = loaded
        return loaded
    }

    private fun loadIbmPlex(): Typeface {
        ibmPlexBold?.let { return it }
        val loaded = runCatching {
            ResourcesCompat.getFont(context, R.font.ibm_plex_sans_arabic_bold)
        }.getOrNull() ?: Typeface.DEFAULT_BOLD
        ibmPlexBold = loaded
        return loaded
    }

    private fun decodeBoundedMutableBitmap(rawBytes: ByteArray): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size, bounds)
        val w = bounds.outWidth
        val h = bounds.outHeight

        val decoded = if (w <= 0 || h <= 0) {
            KuroTranslationImagePreparer.decodeViaMihonDecoder(rawBytes)
        } else {
            var sample = 1
            while ((w.toLong() / sample) * (h.toLong() / sample) > MAX_RENDER_PIXELS) {
                sample *= 2
            }
            val opts = BitmapFactory.Options().apply {
                inSampleSize = sample
                inPreferredConfig = Bitmap.Config.ARGB_8888
                inMutable = true
            }
            BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size, opts)
                ?: KuroTranslationImagePreparer.decodeViaMihonDecoder(rawBytes)
        } ?: return null

        if (decoded.isMutable && decoded.config == Bitmap.Config.ARGB_8888) {
            return decoded
        }
        val mutableCopy = decoded.copy(Bitmap.Config.ARGB_8888, true)
        decoded.recycle()
        return mutableCopy
    }

    companion object {
        private const val MAX_RENDER_PIXELS = 10_000_000L
    }
}
