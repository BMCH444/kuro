package eu.kanade.tachiyomi.data.kuro

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.core.graphics.scale
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File
import java.io.InputStream
import java.nio.file.AtomicMoveNotSupportedException
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import kotlin.math.max
import kotlin.math.roundToInt

object KuroMomentImageSaver {

    private const val MOMENTS_DIR_NAME = "kuro_moments"
    private const val MAX_DIMENSION_PX = 1600
    private const val JPEG_QUALITY = 88

    fun momentsDir(context: Context): File {
        return File(context.filesDir, MOMENTS_DIR_NAME).apply { mkdirs() }
    }

    fun resolveImageFile(context: Context, imageFileName: String): File {
        val safeName = imageFileName.substringAfterLast('/').substringAfterLast('\\')
        return File(momentsDir(context), safeName)
    }

    suspend fun savePageStream(
        context: Context,
        momentId: String,
        streamProvider: () -> InputStream,
    ): String? = withContext(Dispatchers.IO) {
        val bytes = runCatching {
            streamProvider().use { it.readBytes() }
        }.getOrNull() ?: return@withContext null
        if (bytes.isEmpty()) return@withContext null

        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        val rawW = bounds.outWidth
        val rawH = bounds.outHeight
        if (rawW <= 0 || rawH <= 0) return@withContext null

        var sampleSize = 1
        while (max(rawW / sampleSize, rawH / sampleSize) > MAX_DIMENSION_PX * 2) {
            sampleSize *= 2
        }

        val decodeOpts = BitmapFactory.Options().apply {
            inSampleSize = sampleSize
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        val decoded = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, decodeOpts)
            ?: return@withContext null

        var scaled: Bitmap? = null
        return@withContext try {
            val longest = max(decoded.width, decoded.height)
            val target = if (longest > MAX_DIMENSION_PX) {
                val ratio = MAX_DIMENSION_PX.toFloat() / longest.toFloat()
                val dstW = (decoded.width * ratio).roundToInt().coerceAtLeast(1)
                val dstH = (decoded.height * ratio).roundToInt().coerceAtLeast(1)
                decoded.scale(dstW, dstH, true).also { scaled = it }
            } else {
                decoded
            }

            ensureActive()
            val fileName = "moment_${momentId.replace(Regex("[^A-Za-z0-9_-]"), "_")}.jpg"
            val dir = momentsDir(context)
            val dest = File(dir, fileName)
            val tmp = File(dir, "$fileName.tmp")
            tmp.outputStream().use { out ->
                if (!target.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, out)) {
                    tmp.delete()
                    return@withContext null
                }
            }
            try {
                Files.move(
                    tmp.toPath(),
                    dest.toPath(),
                    StandardCopyOption.REPLACE_EXISTING,
                    StandardCopyOption.ATOMIC_MOVE,
                )
            } catch (_: AtomicMoveNotSupportedException) {
                Files.move(
                    tmp.toPath(),
                    dest.toPath(),
                    StandardCopyOption.REPLACE_EXISTING,
                )
            }
            fileName
        } catch (e: CancellationException) {
            throw e
        } catch (_: Throwable) {
            null
        } finally {
            scaled?.takeIf { it !== decoded }?.recycle()
            decoded.recycle()
        }
    }

    fun deleteImage(context: Context, imageFileName: String) {
        if (imageFileName.isBlank()) return
        runCatching {
            val file = resolveImageFile(context, imageFileName)
            if (file.exists()) file.delete()
        }
    }
}
