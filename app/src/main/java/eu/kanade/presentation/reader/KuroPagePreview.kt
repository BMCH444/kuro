package eu.kanade.presentation.reader

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import eu.kanade.tachiyomi.source.model.Page
import eu.kanade.tachiyomi.ui.reader.model.ReaderPage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.i18n.stringResource
import java.io.InputStream

/** What is on [page], shown while the slider is on it. A page that isn't loaded yet has only its number. */
@Composable
fun KuroPagePreview(page: ReaderPage?, pageNumber: Int, totalPages: Int, modifier: Modifier = Modifier) {
    val picture by produceState<Bitmap?>(null, page) {
        value = null
        val stream = page?.stream.takeIf { page?.status == Page.State.Ready } ?: return@produceState
        value = withContext(Dispatchers.IO) { decodeThumbnail(stream) }
    }
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        picture?.let {
            Surface(
                shape = RoundedCornerShape(18.dp),
                shadowElevation = 12.dp,
                modifier = Modifier.width(132.dp).height(188.dp),
            ) {
                Image(
                    bitmap = it.asImageBitmap(),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    alignment = Alignment.TopCenter,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
        Surface(shape = CircleShape, color = MaterialTheme.colorScheme.surfaceContainerHighest) {
            Text(
                text = stringResource(MR.strings.kuro_reader_page_of, pageNumber, totalPages),
                style = MaterialTheme.typography.labelLarge,
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
            )
        }
    }
}

private fun decodeThumbnail(openStream: () -> InputStream): Bitmap? {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    openStream().use { BitmapFactory.decodeStream(it, null, bounds) }
    if (bounds.outWidth <= 0) return null
    val options = BitmapFactory.Options().apply {
        inSampleSize = (bounds.outWidth / THUMBNAIL_WIDTH).coerceAtLeast(1)
        inPreferredConfig = Bitmap.Config.RGB_565
    }
    return openStream().use { BitmapFactory.decodeStream(it, null, options) }
}

private const val THUMBNAIL_WIDTH = 240
