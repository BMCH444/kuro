package eu.kanade.presentation.reader.novel

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import dev.icerock.moko.resources.StringResource
import eu.kanade.tachiyomi.novel.NovelPosition
import eu.kanade.tachiyomi.ui.reader.novel.NovelReaderViewModel.State
import mihon.icons.materialsymbols.MaterialSymbols
import mihon.icons.materialsymbols.automirroredrounded.ArrowBack
import mihon.icons.materialsymbols.automirroredrounded.ArrowForward
import mihon.icons.materialsymbols.automirroredrounded.FormatListBulleted
import mihon.icons.materialsymbols.rounded.Bookmark
import mihon.icons.materialsymbols.rounded.ContentCopy
import mihon.icons.materialsymbols.rounded.Edit
import mihon.icons.materialsymbols.rounded.Image
import mihon.icons.materialsymbols.rounded.Palette
import mihon.icons.materialsymbols.rounded.Public
import mihon.icons.materialsymbols.rounded.Search
import mihon.icons.materialsymbols.roundedfilled.Bookmark
import mihon.icons.materialsymbols.roundedfilled.Pause
import mihon.icons.materialsymbols.roundedfilled.PlayArrow
import tachiyomi.domain.chapter.model.Chapter
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.components.Moon
import tachiyomi.presentation.core.components.material.Slider
import tachiyomi.presentation.core.i18n.stringResource

@Composable
internal fun NovelTopBar(state: State, actions: NovelReaderActions, modifier: Modifier = Modifier) {
    val chapter = state.currentChapter
    Surface(color = MaterialTheme.colorScheme.surfaceContainer, modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.statusBarsPadding().padding(horizontal = 4.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = actions.onClose) {
                Icon(
                    imageVector = MaterialSymbols.AutoMirroredRounded.ArrowBack,
                    contentDescription = stringResource(MR.strings.action_bar_up_description),
                )
            }
            Column(modifier = Modifier.weight(1f).clickable(onClick = actions.onOpenEntry)) {
                Text(
                    text = state.manga?.title.orEmpty(),
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = chapter?.name.orEmpty(),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            IconButton(onClick = { chapter?.let { actions.onOpenWeb(it.id) } }) {
                Icon(
                    imageVector = MaterialSymbols.Rounded.Public,
                    contentDescription = stringResource(MR.strings.action_open_in_web_view),
                )
            }
            val isBookmarked = chapter?.bookmark == true
            IconButton(onClick = actions.onToggleBookmark) {
                Icon(
                    imageVector = if (isBookmarked) {
                        MaterialSymbols.RoundedFilled.Bookmark
                    } else {
                        MaterialSymbols.Rounded.Bookmark
                    },
                    contentDescription = stringResource(
                        if (isBookmarked) MR.strings.action_remove_bookmark else MR.strings.action_bookmark,
                    ),
                    tint = if (isBookmarked) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurface
                    },
                )
            }
        }
    }
}

@Composable
internal fun NovelBottomBar(
    state: State,
    isRtl: Boolean,
    isAutoScrolling: Boolean,
    actions: NovelReaderActions,
    onShowChapters: () -> Unit,
    onShowSettings: () -> Unit,
    onToggleAutoScroll: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(color = MaterialTheme.colorScheme.surfaceContainer, modifier = modifier.fillMaxWidth()) {
        Column(modifier = Modifier.navigationBarsPadding().padding(horizontal = 12.dp, vertical = 8.dp)) {
            // The chapter runs the way its text does, whatever the language of the app
            val textDirection = if (isRtl) LayoutDirection.Rtl else LayoutDirection.Ltr
            CompositionLocalProvider(LocalLayoutDirection provides textDirection) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    ChapterButton(state.adjacentChapter(-1), isNext = false, actions)
                    ChapterSlider(state, actions.onSeek, Modifier.weight(1f))
                    ChapterButton(state.adjacentChapter(1), isNext = true, actions)
                }
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                BarAction(
                    icon = MaterialSymbols.AutoMirroredRounded.FormatListBulleted,
                    label = MR.strings.chapters,
                    onClick = onShowChapters,
                )
                BarAction(
                    icon = if (isAutoScrolling) {
                        MaterialSymbols.RoundedFilled.Pause
                    } else {
                        MaterialSymbols.RoundedFilled.PlayArrow
                    },
                    label = MR.strings.kuro_novel_auto_scroll,
                    onClick = onToggleAutoScroll,
                )
                BarAction(
                    icon = MaterialSymbols.Rounded.Palette,
                    label = MR.strings.kuro_novel_look,
                    onClick = onShowSettings,
                )
            }
        }
    }
}

@Composable
private fun ChapterButton(chapter: Chapter?, isNext: Boolean, actions: NovelReaderActions) {
    IconButton(
        onClick = { actions.onOpenAdjacentChapter(if (isNext) 1 else -1) },
        enabled = chapter != null,
    ) {
        Icon(
            imageVector = if (isNext) {
                MaterialSymbols.AutoMirroredRounded.ArrowForward
            } else {
                MaterialSymbols.AutoMirroredRounded.ArrowBack
            },
            contentDescription = stringResource(
                if (isNext) MR.strings.action_next_chapter else MR.strings.action_previous_chapter,
            ),
        )
    }
}

@Composable
private fun ChapterSlider(state: State, onSeek: (Int) -> Unit, modifier: Modifier) {
    var draggedTo by remember { mutableStateOf<Int?>(null) }
    val percent = draggedTo ?: state.position.percent
    Slider(
        value = percent,
        onValueChange = { draggedTo = it },
        modifier = modifier.padding(horizontal = 4.dp),
        valueRange = 0..100,
        steps = 0,
        onValueChangeFinished = {
            draggedTo?.let(onSeek)
            draggedTo = null
        },
        thumb = { Moon(phase = { percent / 100f }, modifier = Modifier.size(24.dp)) },
    )
}

@Composable
private fun BarAction(icon: ImageVector, label: StringResource, onClick: () -> Unit) {
    Column(
        modifier = Modifier
            .widthIn(min = 88.dp)
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp, horizontal = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Icon(imageVector = icon, contentDescription = null)
        Text(text = stringResource(label), style = MaterialTheme.typography.labelMedium, maxLines = 1)
    }
}

/** What can be done with the sentences selected. */
@Composable
internal fun NovelSelectionBar(
    onQuote: () -> Unit,
    onCopy: () -> Unit,
    onSearch: () -> Unit,
    onReplace: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerHighest,
        shape = CircleShape,
        shadowElevation = 6.dp,
        modifier = modifier,
    ) {
        Row(modifier = Modifier.padding(6.dp), verticalAlignment = Alignment.CenterVertically) {
            Surface(onClick = onQuote, color = MaterialTheme.colorScheme.primary, shape = CircleShape) {
                Row(
                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(MaterialSymbols.Rounded.Image, contentDescription = null, modifier = Modifier.size(20.dp))
                    Text(
                        text = stringResource(MR.strings.kuro_novel_quote_card),
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
            }
            IconButton(onClick = onCopy) {
                Icon(
                    imageVector = MaterialSymbols.Rounded.ContentCopy,
                    contentDescription = stringResource(MR.strings.action_copy_to_clipboard),
                )
            }
            IconButton(onClick = onSearch) {
                Icon(
                    imageVector = MaterialSymbols.Rounded.Search,
                    contentDescription = stringResource(MR.strings.action_search),
                )
            }
            IconButton(onClick = onReplace) {
                Icon(
                    imageVector = MaterialSymbols.Rounded.Edit,
                    contentDescription = stringResource(MR.strings.kuro_novel_replace_word),
                )
            }
        }
    }
}

@Composable
internal fun NovelPanel(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        shadowElevation = 12.dp,
        modifier = modifier.widthIn(max = 640.dp).fillMaxWidth(),
    ) {
        Box(modifier = Modifier.navigationBarsPadding().padding(top = 12.dp)) { content() }
    }
}

@Composable
internal fun NovelChaptersPanel(state: State, onOpenChapter: (Long) -> Unit) {
    val currentIndex = state.indexOf(state.currentChapterId).coerceAtLeast(0)
    val listState = rememberLazyListState(initialFirstVisibleItemIndex = (currentIndex - 2).coerceAtLeast(0))
    NovelPanel {
        LazyColumn(state = listState, modifier = Modifier.heightIn(max = 460.dp)) {
            items(state.chapters, key = { it.id }) { chapter ->
                val isCurrent = chapter.id == state.currentChapterId
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onOpenChapter(chapter.id) }
                        .padding(horizontal = 24.dp, vertical = 14.dp),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    val readShare = when {
                        isCurrent -> state.position.percent / 100f
                        chapter.read -> 1f
                        else -> NovelPosition.percentOf(chapter.lastPageRead) / 100f
                    }
                    Moon(phase = { readShare }, modifier = Modifier.size(16.dp))
                    Text(
                        text = chapter.name,
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = if (isCurrent) FontWeight.Bold else null,
                        color = when {
                            isCurrent -> MaterialTheme.colorScheme.primary
                            chapter.read -> MaterialTheme.colorScheme.onSurfaceVariant
                            else -> MaterialTheme.colorScheme.onSurface
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    if (chapter.bookmark) {
                        Icon(
                            imageVector = MaterialSymbols.RoundedFilled.Bookmark,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }
        }
    }
}
