package eu.kanade.presentation.kuro

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Matrix
import android.net.Uri
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.toSize
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil3.imageLoader
import coil3.request.CachePolicy
import coil3.request.ImageRequest
import coil3.request.allowHardware
import coil3.toBitmap
import eu.kanade.tachiyomi.util.system.toast
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.i18n.stringResource
import kotlin.math.roundToInt

/** Shows [picture] under a frame of [aspectRatio] to move and zoom it into, and hands over what the frame holds. */
@Composable
fun KuroPictureCropDialog(
    picture: Uri,
    aspectRatio: Float,
    onCropped: (Bitmap) -> Unit,
    onDismissRequest: () -> Unit,
) {
    val context = LocalContext.current
    val currentOnDismiss by rememberUpdatedState(onDismissRequest)
    val bitmap by produceState<Bitmap?>(null, picture) {
        value = context.loadPicture(picture)
        if (value == null) {
            context.toast(MR.strings.kuro_picture_unreadable)
            currentOnDismiss()
        }
    }
    val crop = remember(bitmap, aspectRatio) { bitmap?.let { PictureCrop(it, aspectRatio) } }

    Dialog(
        onDismissRequest = onDismissRequest,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false,
        ),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black)
                .systemBarsPadding(),
        ) {
            Text(
                text = stringResource(MR.strings.kuro_picture_crop_hint),
                style = MaterialTheme.typography.bodyMedium,
                color = Color.White.copy(alpha = 0.7f),
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
            )
            Box(modifier = Modifier.weight(1f)) {
                if (crop != null) CropArea(crop)
            }
            Row(
                modifier = Modifier.padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TextButton(onClick = onDismissRequest) {
                    Text(text = stringResource(MR.strings.action_cancel), color = Color.White)
                }
                Spacer(modifier = Modifier.weight(1f))
                Button(
                    enabled = crop != null,
                    onClick = { if (crop != null) onCropped(crop.cropped()) },
                ) {
                    Text(text = stringResource(MR.strings.action_save))
                }
            }
        }
    }
}

@Composable
private fun CropArea(crop: PictureCrop) {
    val image = remember(crop) { crop.bitmap.asImageBitmap() }
    Canvas(
        modifier = Modifier
            .fillMaxSize()
            .pointerInput(crop) {
                detectTransformGestures { _, pan, zoom, _ ->
                    val pictureScale = crop.frameIn(size.toSize()).width / crop.area.width
                    crop.move(-pan / pictureScale, zoom)
                }
            },
    ) {
        val frame = crop.frameIn(size)
        val pictureScale = frame.width / crop.area.width
        withTransform({
            translate(
                left = frame.left - crop.area.left * pictureScale,
                top = frame.top - crop.area.top * pictureScale,
            )
            scale(pictureScale, pictureScale, pivot = Offset.Zero)
        }) {
            drawImage(image)
        }
        clipRect(frame.left, frame.top, frame.right, frame.bottom, clipOp = ClipOp.Difference) {
            drawRect(Color.Black.copy(alpha = 0.65f))
        }
        drawRect(
            color = Color.White,
            topLeft = frame.topLeft,
            size = frame.size,
            style = Stroke(width = 2.dp.toPx()),
        )
    }
}

/** The part of a picture inside a frame of [aspectRatio], in the picture's own pixels. */
private class PictureCrop(
    val bitmap: Bitmap,
    private val aspectRatio: Float,
) {
    private val largest = if (bitmap.width > bitmap.height * aspectRatio) {
        Size(bitmap.height * aspectRatio, bitmap.height.toFloat())
    } else {
        Size(bitmap.width.toFloat(), bitmap.width / aspectRatio)
    }

    private var zoom by mutableFloatStateOf(1f)

    var area by mutableStateOf(Rect(Offset(bitmap.width / 2f, bitmap.height / 2f), zoom))
        private set

    init {
        move(Offset.Zero, zoomChange = 1f)
    }

    fun move(offset: Offset, zoomChange: Float) {
        val center = area.center + offset
        zoom = (zoom * zoomChange).coerceIn(1f, MAX_ZOOM)
        val size = largest / zoom
        val left = (center.x - size.width / 2).coerceIn(0f, bitmap.width - size.width)
        val top = (center.y - size.height / 2).coerceIn(0f, bitmap.height - size.height)
        area = Rect(Offset(left, top), size)
    }

    fun frameIn(canvas: Size): Rect {
        val fits = canvas * FRAME_SHARE
        val width = minOf(fits.width, fits.height * aspectRatio)
        val size = Size(width, width / aspectRatio)
        return Rect(Offset((canvas.width - size.width) / 2, (canvas.height - size.height) / 2), size)
    }

    fun cropped(): Bitmap {
        val left = area.left.roundToInt()
        val top = area.top.roundToInt()
        val width = area.width.roundToInt().coerceIn(1, bitmap.width - left)
        val height = area.height.roundToInt().coerceIn(1, bitmap.height - top)
        val shrink = (MAX_WIDTH / width).coerceAtMost(1f)
        val matrix = Matrix().apply { setScale(shrink, shrink) }
        return Bitmap.createBitmap(bitmap, left, top, width, height, matrix, true)
    }
}

private suspend fun Context.loadPicture(picture: Uri): Bitmap? {
    val request = ImageRequest.Builder(this)
        .data(picture)
        .size(PICTURE_SIZE)
        .memoryCachePolicy(CachePolicy.DISABLED)
        .allowHardware(false)
        .build()
    return imageLoader.execute(request).image?.toBitmap()
}

private const val PICTURE_SIZE = 2048
private const val MAX_WIDTH = 1200f
private const val MAX_ZOOM = 5f
private const val FRAME_SHARE = 0.86f
