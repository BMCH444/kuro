package eu.kanade.presentation.reader

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import eu.kanade.presentation.theme.TachiyomiPreviewTheme
import eu.kanade.tachiyomi.ui.reader.model.ChapterTransition
import mihon.app.di.appGraph
import mihon.icons.materialsymbols.MaterialSymbols
import mihon.icons.materialsymbols.rounded.Download
import tachiyomi.domain.chapter.model.Chapter
import tachiyomi.domain.chapter.service.calculateChapterGap
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.components.Moon
import tachiyomi.presentation.core.i18n.pluralStringResource
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.util.collectAsState

/** What stands between two chapters. After the last one it tells when to expect more. */
@Composable
fun ChapterTransition(
    transition: ChapterTransition,
    goingToChapterDownloaded: Boolean,
    buttonModifier: Modifier = Modifier,
) {
    val currentChapter = transition.from.chapter
    val adjacentChapter = transition.to?.chapter
    when (transition) {
        is ChapterTransition.Prev -> {
            if (adjacentChapter == null) {
                TransitionNote(text = stringResource(MR.strings.kuro_chapter_first))
            } else {
                ChapterBand(
                    chapter = adjacentChapter,
                    isDownloaded = goingToChapterDownloaded,
                    missingChapters = calculateChapterGap(currentChapter, adjacentChapter),
                )
            }
        }
        is ChapterTransition.Next -> {
            if (adjacentChapter == null) {
                LastChapterPage(chapter = currentChapter, buttonModifier = buttonModifier)
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(18.dp)) {
                    FinishedChapterBand(chapter = currentChapter)
                    ChapterBand(
                        chapter = adjacentChapter,
                        isDownloaded = goingToChapterDownloaded,
                        missingChapters = calculateChapterGap(adjacentChapter, currentChapter),
                    )
                }
            }
        }
    }
}

/** The slim band that closes [chapter] in both readers, with how far the day's goal is. */
@Composable
fun FinishedChapterBand(chapter: Chapter, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val target by remember { context.appGraph.kuroStatsPreferences.dailyChapterGoal }.collectAsState()
    val chaptersRead by remember { context.appGraph.kuroReadingSessionStore.chaptersFinishedToday() }
        .collectAsStateWithLifecycle(0)
    val goal = target.coerceAtLeast(1)
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        contentColor = MaterialTheme.colorScheme.onSurface,
        modifier = modifier.widthIn(max = 460.dp).fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Moon(phase = { 1f }, modifier = Modifier.size(30.dp))
            Column {
                Text(
                    text = if (chapter.isRecognizedNumber) {
                        stringResource(MR.strings.kuro_chapter_finished, chapterLabel(chapter))
                    } else {
                        chapterLabel(chapter)
                    },
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = if (chaptersRead >= goal) {
                        stringResource(MR.strings.kuro_home_goal_done)
                    } else {
                        stringResource(MR.strings.kuro_chapter_goal, chaptersRead, goal)
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

/** The name of the [chapter] that starts here. */
@Composable
private fun ChapterBand(chapter: Chapter, isDownloaded: Boolean, missingChapters: Int) {
    Column(
        modifier = Modifier.widthIn(max = 460.dp).fillMaxWidth().padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        if (missingChapters > 0) {
            Text(
                text = pluralStringResource(MR.plurals.missing_chapters_warning, missingChapters, missingChapters),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = chapterLabel(chapter),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false),
            )
            if (isDownloaded) {
                Icon(
                    imageVector = MaterialSymbols.Rounded.Download,
                    contentDescription = stringResource(MR.strings.label_downloaded),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
        chapter.scanlator?.takeIf { it.isNotEmpty() }?.let {
            Text(
                text = it,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun TransitionNote(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth(),
    )
}

@PreviewLightDark
@Composable
private fun ChapterBandPreview() {
    val chapter = Chapter.create().copy(id = 0L, name = "Vol.5, Ch.44 - A chapter", number = "44")
    TachiyomiPreviewTheme {
        Surface(modifier = Modifier.padding(24.dp)) {
            ChapterBand(chapter = chapter, isDownloaded = true, missingChapters = 2)
        }
    }
}
