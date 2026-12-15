package eu.kanade.tachiyomi.data.translation

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.BitmapRegionDecoder
import android.graphics.Rect
import android.os.Build
import androidx.core.graphics.createBitmap
import androidx.core.graphics.scale
import ca.mpreg.imagedecoder.ImageDecoder
import eu.kanade.domain.kuro.KuroTileSlice
import eu.kanade.domain.kuro.KuroTranslationTiling
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import kotlin.math.max

data class PreparedTranslationTile(
    val jpegBytes: ByteArray,
    val width: Int,
    val height: Int,
    val slice: KuroTileSlice,
)

object KuroTranslationImagePreparer {

    fun prepareTiles(
        rawBytes: ByteArray,
        costSavingMode: Boolean,
    ): List<PreparedTranslationTile> {
        if (rawBytes.isEmpty()) return emptyList()

        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size, bounds)
        val origWidth = bounds.outWidth
        val origHeight = bounds.outHeight

        if (origWidth <= 0 || origHeight <= 0) {
            val fallbackBitmap = decodeViaMihonDecoder(rawBytes) ?: return emptyList()
            return try {
                prepareTilesFromBitmap(fallbackBitmap, costSavingMode)
            } finally {
                fallbackBitmap.recycle()
            }
        }

        val maxTiles = if (costSavingMode) 5 else 8
        val slices = KuroTranslationTiling.computeTileSlices(
            width = origWidth,
            height = origHeight,
            maxTiles = maxTiles,
        )
        if (slices.isEmpty()) return emptyList()

        val maxTileDim = if (costSavingMode) 1024 else 1536
        val jpegQuality = if (costSavingMode) 72 else 85

        if (slices.size == 1) {
            val tile = encodeWholeImage(
                rawBytes = rawBytes,
                origWidth = origWidth,
                origHeight = origHeight,
                maxDim = maxTileDim,
                jpegQuality = jpegQuality,
                slice = slices.first(),
            ) ?: return emptyList()
            return listOf(tile)
        }

        val regionDecoder = openRegionDecoder(rawBytes)
        if (regionDecoder != null) {
            try {
                val results = ArrayList<PreparedTranslationTile>(slices.size)
                for (slice in slices) {
                    val regionHeight = (slice.bottomPx - slice.topPx).coerceAtLeast(1)
                    val sampleSize = computeSampleSize(origWidth, regionHeight, maxTileDim)
                    val decodeOpts = BitmapFactory.Options().apply {
                        inSampleSize = sampleSize
                        inPreferredConfig = Bitmap.Config.RGB_565
                    }
                    val rect = Rect(0, slice.topPx, origWidth, slice.bottomPx)
                    val regionBitmap = regionDecoder.decodeRegion(rect, decodeOpts) ?: continue
                    val tile = scaleAndEncode(regionBitmap, maxTileDim, jpegQuality, slice)
                    if (tile != null) {
                        results += tile
                    }
                }
                if (results.isNotEmpty()) {
                    return results
                }
            } finally {
                regionDecoder.recycle()
            }
        }

        val fullSample = computeSampleSize(origWidth, origHeight, maxTileDim * 2)
        val fullOpts = BitmapFactory.Options().apply {
            inSampleSize = fullSample
            inPreferredConfig = Bitmap.Config.RGB_565
        }
        val decodedFull = BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size, fullOpts)
            ?: decodeViaMihonDecoder(rawBytes)
            ?: return emptyList()
        return try {
            prepareTilesFromBitmap(decodedFull, costSavingMode)
        } finally {
            decodedFull.recycle()
        }
    }

    private fun prepareTilesFromBitmap(
        bitmap: Bitmap,
        costSavingMode: Boolean,
    ): List<PreparedTranslationTile> {
        val w = bitmap.width
        val h = bitmap.height
        if (w <= 0 || h <= 0) return emptyList()
        val maxDim = if (costSavingMode) 1024 else 1536
        val quality = if (costSavingMode) 72 else 85
        val maxTiles = if (costSavingMode) 5 else 8
        val slices = KuroTranslationTiling.computeTileSlices(
            width = w,
            height = h,
            maxTiles = maxTiles,
        )
        if (slices.isEmpty()) return emptyList()

        return slices.mapNotNull { slice ->
            val cropHeight = (slice.bottomPx - slice.topPx).coerceAtLeast(1)
            val cropped = Bitmap.createBitmap(bitmap, 0, slice.topPx, w, cropHeight)
            scaleAndEncode(cropped, maxDim, quality, slice)
        }
    }

    private fun encodeWholeImage(
        rawBytes: ByteArray,
        origWidth: Int,
        origHeight: Int,
        maxDim: Int,
        jpegQuality: Int,
        slice: KuroTileSlice,
    ): PreparedTranslationTile? {
        val opts = BitmapFactory.Options().apply {
            inSampleSize = computeSampleSize(origWidth, origHeight, maxDim)
            inPreferredConfig = Bitmap.Config.RGB_565
        }
        val decoded = BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size, opts)
            ?: decodeViaMihonDecoder(rawBytes)
            ?: return null
        return scaleAndEncode(decoded, maxDim, jpegQuality, slice)
    }

    private fun scaleAndEncode(
        decoded: Bitmap,
        maxDim: Int,
        jpegQuality: Int,
        slice: KuroTileSlice,
    ): PreparedTranslationTile? {
        var scaled: Bitmap? = null
        return try {
            val w = decoded.width
            val h = decoded.height
            val longest = max(w, h)
            val target = if (longest > maxDim && w > 0 && h > 0) {
                val ratio = maxDim.toFloat() / longest.toFloat()
                val dstW = (w * ratio).toInt().coerceAtLeast(1)
                val dstH = (h * ratio).toInt().coerceAtLeast(1)
                decoded.scale(dstW, dstH, true).also { scaled = it }
            } else {
                decoded
            }
            val out = ByteArrayOutputStream()
            target.compress(Bitmap.CompressFormat.JPEG, jpegQuality, out)
            PreparedTranslationTile(
                jpegBytes = out.toByteArray(),
                width = target.width,
                height = target.height,
                slice = slice,
            )
        } finally {
            scaled?.takeIf { it !== decoded }?.recycle()
            decoded.recycle()
        }
    }

    private fun openRegionDecoder(rawBytes: ByteArray): BitmapRegionDecoder? {
        return runCatching {
            val stream = ByteArrayInputStream(rawBytes)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                BitmapRegionDecoder.newInstance(stream)
            } else {
                @Suppress("DEPRECATION")
                BitmapRegionDecoder.newInstance(stream, false)
            }
        }.getOrNull()
    }

    internal fun decodeViaMihonDecoder(rawBytes: ByteArray): Bitmap? {
        return runCatching {
            ImageDecoder.open(ByteArrayInputStream(rawBytes)).use { dec ->
                val frame = dec.decodeNext()
                val config = if (dec.isHdr) Bitmap.Config.RGBA_F16 else Bitmap.Config.ARGB_8888
                frame.use { res ->
                    createBitmap(res.width, res.height, config).also { bmp ->
                        res.image.rewind()
                        bmp.copyPixelsFromBuffer(res.image)
                    }
                }
            }
        }.getOrNull()
    }

    internal fun computeSampleSize(width: Int, height: Int, maxDim: Int): Int {
        var sample = 1
        while ((width / sample) > maxDim * 2 || (height / sample) > maxDim * 2) {
            sample *= 2
        }
        return sample.coerceAtLeast(1)
    }
}
