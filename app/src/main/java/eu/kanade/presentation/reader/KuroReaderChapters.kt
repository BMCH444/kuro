package eu.kanade.presentation.reader

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.icerock.moko.resources.StringResource
import eu.kanade.presentation.components.AdaptiveSheet
import eu.kanade.presentation.manga.components.findKuroChapters
import eu.kanade.presentation.util.formatChapterNumber
import mihon.icons.materialsymbols.MaterialSymbols
import mihon.icons.materialsymbols.rounded.Download
import mihon.icons.materialsymbols.rounded.Search
import mihon.icons.materialsymbols.roundedfilled.Bookmark
import tachiyomi.domain.chapter.model.Chapter
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.components.Moon
import tachiyomi.presentation.core.i18n.stringResource

/** "Chapter 151", or the chapter's own name when it has no number. */
@Composable
fun chapterLabel(chapter: Chapter): String {
    return if (chapter.isRecognizedNumber) {
        stringResource(MR.strings.display_mode_chapter, formatChapterNumber(chapter.chapterNumber))
    } else {
        chapter.name
    }
}

/**
 * The [chapters] of what is open in either reader, at the one being read, of which [currentPercent] is read. Typing
 * a number finds its chapter.
 */
@Composable
fun KuroReaderChaptersSheet(
    chapters: List<Chapter>,
    currentChapterId: Long?,
    currentPercent: Int,
    isDownloaded: (Chapter) -> Boolean,
    onOpenChapter: (Long) -> Unit,
    onDismissRequest: () -> Unit,
) {
    var typed by rememberSaveable { mutableStateOf("") }
    val shown = remember(chapters, typed) {
        if (typed.isBlank()) chapters else findKuroChapters(chapters, typed)
    }
    val currentIndex = remember(chapters) { chapters.indexOfFirst { it.id == currentChapterId } }
    val listState = rememberLazyListState(initialFirstVisibleItemIndex = (currentIndex - 2).coerceAtLeast(0))

    AdaptiveSheet(onDismissRequest = onDismissRequest) {
        Column(modifier = Modifier.padding(top = 20.dp)) {
            OutlinedTextField(
                value = typed,
                onValueChange = { typed = it },
                singleLine = true,
                shape = CircleShape,
                placeholder = { Text(text = stringResource(MR.strings.kuro_chapter_find_hint)) },
                leadingIcon = { Icon(imageVector = MaterialSymbols.Rounded.Search, contentDescription = null) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Go),
                keyboardActions = KeyboardActions(onGo = { shown.firstOrNull()?.let { onOpenChapter(it.id) } }),
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
            )
            if (shown.isEmpty()) {
                Text(
                    text = stringResource(MR.strings.kuro_chapter_not_found),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(24.dp),
                )
            }
            LazyColumn(
                state = listState,
                modifier = Modifier.heightIn(max = 460.dp).padding(horizontal = 8.dp, vertical = 8.dp),
            ) {
                items(shown, key = { it.id }) { chapter ->
                    ChapterRow(
                        chapter = chapter,
                        currentPercent = currentPercent.takeIf { chapter.id == currentChapterId },
                        isDownloaded = remember(chapter.id) { isDownloaded(chapter) },
                        onClick = { onOpenChapter(chapter.id) },
                    )
                }
            }
        }
    }
}

@Composable
private fun ChapterRow(chapter: Chapter, currentPercent: Int?, isDownloaded: Boolean, onClick: () -> Unit) {
    val isCurrent = currentPercent != null
    val isStarted = chapter.lastPageRead > 0
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(if (isCurrent) MaterialTheme.colorScheme.secondaryContainer else Color.Transparent)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val readShare = when {
            currentPercent != null -> currentPercent / 100f
            chapter.read -> 1f
            isStarted -> STARTED_PHASE
            else -> 0f
        }
        Moon(phase = { readShare }, modifier = Modifier.size(20.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = chapterLabel(chapter),
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = when {
                    currentPercent != null -> stringResource(MR.strings.kuro_chapter_here, currentPercent)
                    chapter.read -> stringResource(MR.strings.kuro_chapter_read)
                    isStarted -> stringResource(MR.strings.kuro_chapter_started)
                    else -> stringResource(MR.strings.kuro_chapter_unread)
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (chapter.bookmark) ChapterMark(MaterialSymbols.RoundedFilled.Bookmark, MR.strings.action_filter_bookmarked)
        if (isDownloaded) ChapterMark(MaterialSymbols.Rounded.Download, MR.strings.label_downloaded)
    }
}

@Composable
private fun ChapterMark(icon: ImageVector, description: StringResource) {
    Icon(
        imageVector = icon,
        contentDescription = stringResource(description),
        tint = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.size(20.dp),
    )
}

private const val STARTED_PHASE = 0.25f
