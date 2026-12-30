package eu.kanade.presentation.manga.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.painter.ColorPainter
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import coil3.compose.AsyncImage
import eu.kanade.presentation.kuro.kuroCoverTransitionSource
import eu.kanade.presentation.util.rememberResourceBitmapPainter
import eu.kanade.tachiyomi.R
import tachiyomi.domain.manga.model.MangaCover as MangaCoverData

enum class MangaCover(val ratio: Float) {
    Square(1f / 1f),
    Book(2f / 3f),
    ;

    @Composable
    operator fun invoke(
        data: Any?,
        modifier: Modifier = Modifier,
        contentDescription: String = "",
        shape: Shape = MaterialTheme.shapes.extraSmall,
        onClick: (() -> Unit)? = null,
    ) {
        val title = (data as? MangaCoverData)?.title
        val shown = remember(data) { mutableStateOf<Painter?>(null) }
        AsyncImage(
            model = data,
            onSuccess = { shown.value = it.painter },
            placeholder = ColorPainter(CoverPlaceholderColor),
            error = if (title != null) {
                rememberTitleCover(title)
            } else {
                rememberResourceBitmapPainter(id = R.drawable.cover_error)
            },
            contentDescription = contentDescription,
            modifier = modifier
                .aspectRatio(ratio)
                .then(
                    if (data is MangaCoverData) {
                        Modifier.kuroCoverTransitionSource(data.mangaId) { shown.value }
                    } else {
                        Modifier
                    },
                )
                .clip(shape)
                .then(
                    if (onClick != null) {
                        Modifier.clickable(
                            role = Role.Button,
                            onClick = onClick,
                        )
                    } else {
                        Modifier
                    },
                ),
            contentScale = ContentScale.Crop,
        )
    }
}

private val CoverPlaceholderColor = Color(0x1F888888)
