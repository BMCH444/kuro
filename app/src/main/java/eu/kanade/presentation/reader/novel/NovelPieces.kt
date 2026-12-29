package eu.kanade.presentation.reader.novel

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import coil3.compose.SubcomposeAsyncImage
import eu.kanade.presentation.util.formattedMessage
import eu.kanade.tachiyomi.novel.NovelSourceMissingException
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.components.Moon
import tachiyomi.presentation.core.components.MoonLoadingIndicator
import tachiyomi.presentation.core.i18n.stringResource

internal val HeaderTopGap = 48.dp
internal val HeaderMoonSize = 36.dp
internal val HeaderTitleGap = 20.dp
internal val HeaderBottomGap = 40.dp
internal val SceneBreakHeight = 40.dp

/** Opens a chapter. The moon has waxed as far as the novel has been told. */
@Composable
internal fun NovelChapterHeader(storyShare: Float, modifier: Modifier = Modifier, title: @Composable () -> Unit) {
    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Spacer(Modifier.height(HeaderTopGap))
        Moon(phase = { storyShare }, modifier = Modifier.size(HeaderMoonSize))
        Spacer(Modifier.height(HeaderTitleGap))
        title()
        Spacer(Modifier.height(HeaderBottomGap))
    }
}

@Composable
internal fun NovelSceneBreak(modifier: Modifier = Modifier) {
    val color = MaterialTheme.colorScheme.primary
    Canvas(modifier = modifier.fillMaxWidth().height(SceneBreakHeight)) {
        val gap = 14.dp.toPx()
        (-1..1).forEach { position ->
            drawCircle(color, radius = 2.dp.toPx(), center = center.copy(x = center.x + position * gap))
        }
    }
}

@Composable
internal fun NovelImage(model: Any?, contentScale: ContentScale, modifier: Modifier = Modifier) {
    SubcomposeAsyncImage(
        model = model,
        contentDescription = null,
        contentScale = contentScale,
        loading = {
            Column(
                modifier = Modifier.fillMaxWidth().padding(vertical = 64.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                MoonLoadingIndicator()
            }
        },
        error = {
            Text(
                text = stringResource(MR.strings.kuro_novel_image_error),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(vertical = 24.dp),
            )
        },
        modifier = modifier.fillMaxWidth().clip(RoundedCornerShape(6.dp)),
    )
}

@Composable
internal fun NovelChapterFailed(
    error: Throwable?,
    onRetry: () -> Unit,
    onOpenWeb: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    Column(
        modifier = modifier.fillMaxWidth().padding(vertical = 48.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = stringResource(MR.strings.kuro_novel_chapter_failed),
            style = MaterialTheme.typography.titleMedium,
            textAlign = TextAlign.Center,
        )
        Text(
            text = when (error) {
                null -> stringResource(MR.strings.kuro_novel_chapter_empty)
                is NovelSourceMissingException -> stringResource(MR.strings.kuro_novel_source_missing)
                else -> with(context) { error.formattedMessage }
            },
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(8.dp))
        Row {
            Button(onClick = onRetry) { Text(stringResource(MR.strings.action_retry)) }
            if (onOpenWeb != null) {
                Spacer(Modifier.width(12.dp))
                OutlinedButton(onClick = onOpenWeb) { Text(stringResource(MR.strings.action_open_in_web_view)) }
            }
        }
    }
}

/** There is nothing after the last chapter yet. */
@Composable
internal fun NovelEnd(modifier: Modifier = Modifier) {
    Column(
        modifier = modifier.fillMaxWidth().padding(vertical = 72.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Moon(phase = { 1f }, modifier = Modifier.size(56.dp))
        Spacer(Modifier.height(4.dp))
        Text(
            text = stringResource(MR.strings.kuro_novel_last_chapter),
            style = MaterialTheme.typography.titleMedium,
            textAlign = TextAlign.Center,
        )
        Text(
            text = stringResource(MR.strings.kuro_novel_last_chapter_hint),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}
