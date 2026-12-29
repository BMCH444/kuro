package eu.kanade.presentation.reader.novel

import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListItemInfo
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.BasicText
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.dp
import eu.kanade.tachiyomi.novel.NovelPosition
import eu.kanade.tachiyomi.novel.reader.NovelBlock
import eu.kanade.tachiyomi.ui.reader.novel.NovelReaderViewModel.ChapterContent
import eu.kanade.tachiyomi.ui.reader.novel.NovelReaderViewModel.LoadedChapter
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.first
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.components.MoonLoadingIndicator
import tachiyomi.presentation.core.i18n.stringResource
import kotlin.time.Duration.Companion.milliseconds

private sealed interface FlowItem {
    val key: String

    data object Previous : FlowItem {
        override val key = "previous"
    }

    data class Header(val loaded: LoadedChapter) : FlowItem {
        override val key = "${loaded.chapter.id}-header"
    }

    data class Block(val content: ChapterContent.Loaded, val chapterId: Long, val index: Int) : FlowItem {
        override val key = "$chapterId-$index"
    }

    data class Waiting(val loaded: LoadedChapter) : FlowItem {
        override val key = "${loaded.chapter.id}-waiting"
    }

    data class End(val chapterId: Long, val isLast: Boolean) : FlowItem {
        override val key = "$chapterId-end"
    }
}

/** Chapters one under the other, without a stop between them. */
@Composable
fun NovelScrollPages(scope: NovelPagesScope, modifier: Modifier = Modifier) {
    val listState = rememberLazyListState()
    val state = scope.state
    val items = remember(state.loaded, state.chapters.size) {
        buildList {
            val firstIndex = state.loaded.firstOrNull()?.let { state.indexOf(it.chapter.id) } ?: 0
            if (firstIndex > 0) add(FlowItem.Previous)
            state.loaded.forEach { loaded ->
                val chapterId = loaded.chapter.id
                add(FlowItem.Header(loaded))
                when (val content = loaded.content) {
                    is ChapterContent.Loaded -> {
                        content.blocks.indices.mapTo(this) { FlowItem.Block(content, chapterId, it) }
                        add(FlowItem.End(chapterId, isLast = state.nextOf(chapterId) == null))
                    }
                    else -> add(FlowItem.Waiting(loaded))
                }
            }
        }
    }

    val currentScope by rememberUpdatedState(scope)
    val currentItems by rememberUpdatedState(items)
    val topPadding = with(LocalDensity.current) { scope.contentPadding.calculateTopPadding().toPx() }
    var settledSession by remember { mutableIntStateOf(-1) }

    LaunchedEffect(state.session) {
        val chapterId = state.currentChapterId
        val target = state.position
        snapshotFlow { currentScope.contentOf(chapterId) }.first { it != null }
        val index = currentItems.indexOfFirst { item ->
            if (target == NovelPosition.unpack(0)) {
                item is FlowItem.Header && item.loaded.chapter.id == chapterId
            } else {
                item is FlowItem.Block && item.chapterId == chapterId && item.index == target.blockIndex
            }
        }
        if (index >= 0) {
            listState.scrollToItem(index)
            val height = listState.layoutInfo.visibleItemsInfo.find { it.index == index }?.size ?: 0
            listState.scrollBy(height * target.fraction)
        }
        settledSession = state.session
    }

    LaunchedEffect(listState) {
        snapshotFlow { listState.layoutInfo.visibleItemsInfo to settledSession }
            .conflate()
            .collect { (visible, session) ->
                if (session == currentScope.state.session) {
                    currentScope.report(visible, currentItems)
                }
                delay(REPORT_INTERVAL)
            }
    }

    LaunchedEffect(listState, scope.turns) {
        scope.turns.collect { direction ->
            val viewport = listState.layoutInfo.viewportSize.height - topPadding
            listState.animateScrollBy(direction * viewport * TURN_SHARE)
        }
    }

    AutoScroll(listState, scope.isAutoScrolling, scope.autoScrollSpeed)

    val style = rememberNovelStyle(scope.preferences, scope.colors, state.isRtl())
    LazyColumn(
        state = listState,
        contentPadding = scope.contentPadding,
        userScrollEnabled = !scope.selection.isDragging,
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier.fillMaxSize(),
    ) {
        items(items, key = { it.key }, contentType = { it::class }) { item ->
            val itemModifier = Modifier
                .widthIn(max = MaxLineWidth)
                .fillMaxWidth()
                .padding(horizontal = style.margin)
            when (item) {
                FlowItem.Previous -> Box(itemModifier, contentAlignment = Alignment.Center) {
                    TextButton(onClick = scope.onOpenPrevious) {
                        Text(stringResource(MR.strings.action_previous_chapter))
                    }
                }
                is FlowItem.Header -> NovelChapterHeader(scope.storyShare(item.loaded), itemModifier) {
                    BasicText(
                        text = item.loaded.chapter.name,
                        style = style.chapterTitle,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                is FlowItem.Block -> NovelBlockItem(item, style, scope.selection, itemModifier)
                is FlowItem.Waiting -> when (val content = item.loaded.content) {
                    is ChapterContent.Failed -> NovelChapterFailed(
                        error = content.error,
                        onRetry = { scope.onRetry(item.loaded.chapter.id) },
                        onOpenWeb = { scope.onOpenWeb(item.loaded.chapter.id) },
                        modifier = itemModifier,
                    )
                    else -> Box(
                        modifier = itemModifier.padding(vertical = 96.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        MoonLoadingIndicator()
                    }
                }
                is FlowItem.End -> if (item.isLast) NovelEnd(itemModifier) else NovelSceneBreak(itemModifier)
            }
        }
    }
}

private fun NovelPagesScope.report(visible: List<LazyListItemInfo>, items: List<FlowItem>) {
    val finishedChapters = visible.mapNotNull { (items.getOrNull(it.index) as? FlowItem.End)?.chapterId }
    finishedChapters.forEach { chapterId ->
        onChapterFinished(chapterId)
        if (chapterId == state.loaded.last().chapter.id) onNeedNext()
    }

    val top = visible.firstOrNull { it.offset + it.size > 0 } ?: return
    when (val item = items.getOrNull(top.index)) {
        is FlowItem.Block -> {
            val fraction = -top.offset.toFloat() / top.size.coerceAtLeast(1)
            reportPosition(
                chapterId = item.chapterId,
                blockIndex = item.index,
                fraction = fraction.coerceIn(0f, 1f),
                isEndVisible = item.chapterId in finishedChapters,
            )
        }
        is FlowItem.Header -> reportPosition(item.loaded.chapter.id, 0, 0f, isEndVisible = false)
        is FlowItem.End, is FlowItem.Waiting, FlowItem.Previous, null -> Unit
    }
}

@Composable
private fun NovelBlockItem(
    item: FlowItem.Block,
    style: NovelStyle,
    selection: NovelSelectionState,
    modifier: Modifier,
) {
    val blockModifier = modifier.padding(bottom = style.paragraphSpacing)
    when (val block = item.content.blocks[item.index]) {
        is NovelBlock.Text -> {
            var layout by remember { mutableStateOf<TextLayoutResult?>(null) }
            val selectedRange = selection.selection?.rangeIn(item.chapterId, item.index, block.text.length)
            BasicText(
                text = block.text,
                style = style.of(block.style),
                onTextLayout = { layout = it },
                modifier = blockModifier
                    .highlight(selectedRange, style.colors.accent) { layout }
                    .selectableText(selection, item.key, item.chapterId, item.index) { layout },
            )
        }
        is NovelBlock.Image -> NovelImage(item.content.images[block.number], ContentScale.FillWidth, blockModifier)
        NovelBlock.SceneBreak -> NovelSceneBreak(blockModifier)
    }
}

@Composable
private fun AutoScroll(listState: LazyListState, isOn: Boolean, speed: Int) {
    val density = LocalDensity.current
    LaunchedEffect(listState, isOn, speed) {
        if (!isOn) return@LaunchedEffect
        val pixelsPerSecond = with(density) { (speed * AUTO_SCROLL_STEP).dp.toPx() }
        while (true) {
            try {
                listState.scroll {
                    var lastFrame = withFrameNanos { it }
                    var remainder = 0f
                    while (true) {
                        val frame = withFrameNanos { it }
                        remainder += pixelsPerSecond * (frame - lastFrame) / NANOS_PER_SECOND
                        lastFrame = frame
                        // Whole pixels, as the list drops what is less than one
                        val pixels = remainder.toInt()
                        remainder -= pixels
                        scrollBy(pixels.toFloat())
                    }
                }
            } catch (_: CancellationException) {
                // A finger on the page stops the scroll for as long as it moves the page
                currentCoroutineContext().ensureActive()
                snapshotFlow { listState.isScrollInProgress }.first { !it }
            }
        }
    }
}

internal val MaxLineWidth = 720.dp

private const val TURN_SHARE = 0.85f
private const val AUTO_SCROLL_STEP = 7
private const val NANOS_PER_SECOND = 1_000_000_000f
private val REPORT_INTERVAL = 150.milliseconds
