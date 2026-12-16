package eu.kanade.tachiyomi.data.translation

import android.graphics.Bitmap
import android.graphics.Rect
import android.os.Handler
import android.os.Looper
import android.view.PixelCopy
import android.view.Window
import androidx.core.graphics.createBitmap
import androidx.core.graphics.scale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import kotlin.coroutines.resume
import kotlin.math.max
import kotlin.math.roundToInt

object KuroScreenRegionCapturer {

    suspend fun captureRegion(
        window: Window,
        rectInWindow: Rect,
        maxDim: Int,
        jpegQuality: Int,
    ): ByteArray? {
        val decor = window.decorView
        val decorW = decor.width
        val decorH = decor.height
        if (decorW <= 0 || decorH <= 0) return null

        val clamped = Rect(
            rectInWindow.left.coerceIn(0, decorW - 1),
            rectInWindow.top.coerceIn(0, decorH - 1),
            rectInWindow.right.coerceIn(1, decorW),
            rectInWindow.bottom.coerceIn(1, decorH),
        )
        if (clamped.width() < MIN_CAPTURE_PX || clamped.height() < MIN_CAPTURE_PX) {
            return null
        }

        val bitmap = createBitmap(clamped.width(), clamped.height(), Bitmap.Config.ARGB_8888)
        var pixelCopyFinished = false
        val success = suspendCancellableCoroutine { continuation ->
            continuation.invokeOnCancellation {
                if (pixelCopyFinished && !bitmap.isRecycled) {
                    bitmap.recycle()
                }
            }
            try {
                PixelCopy.request(
                    window,
                    clamped,
                    bitmap,
                    { result ->
                        pixelCopyFinished = true
                        if (continuation.isActive) {
                            continuation.resume(result == PixelCopy.SUCCESS)
                        } else if (!bitmap.isRecycled) {
                            bitmap.recycle()
                        }
                    },
                    Handler(Looper.getMainLooper()),
                )
            } catch (_: Throwable) {
                pixelCopyFinished = true
                if (continuation.isActive) {
                    continuation.resume(false)
                } else if (!bitmap.isRecycled) {
                    bitmap.recycle()
                }
            }
        }

        if (!success) {
            if (!bitmap.isRecycled) bitmap.recycle()
            return null
        }

        return try {
            withContext(Dispatchers.Default) {
                encodeScaledJpeg(bitmap, maxDim = maxDim, jpegQuality = jpegQuality)
            }
        } catch (t: Throwable) {
            if (!bitmap.isRecycled) bitmap.recycle()
            throw t
        }
    }

    private fun encodeScaledJpeg(
        rawBitmap: Bitmap,
        maxDim: Int,
        jpegQuality: Int,
    ): ByteArray {
        var scaled: Bitmap? = null
        return try {
            val w = rawBitmap.width
            val h = rawBitmap.height
            val longest = max(w, h)
            val target = if (longest > maxDim && w > 0 && h > 0) {
                val ratio = maxDim.toFloat() / longest.toFloat()
                val dstW = (w * ratio).roundToInt().coerceAtLeast(1)
                val dstH = (h * ratio).roundToInt().coerceAtLeast(1)
                rawBitmap.scale(dstW, dstH, true).also { scaled = it }
            } else {
                rawBitmap
            }
            val out = ByteArrayOutputStream()
            target.compress(Bitmap.CompressFormat.JPEG, jpegQuality.coerceIn(50, 95), out)
            out.toByteArray()
        } finally {
            scaled?.takeIf { it !== rawBitmap }?.recycle()
            rawBitmap.recycle()
        }
    }

    private const val MIN_CAPTURE_PX = 24
}
