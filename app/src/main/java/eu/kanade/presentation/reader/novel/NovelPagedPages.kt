package eu.kanade.presentation.reader.novel

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.MutatePriority
import androidx.compose.foundation.gestures.stopScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.inset
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import eu.kanade.presentation.reader.LastChapterPage
import eu.kanade.tachiyomi.novel.NovelPosition
import eu.kanade.tachiyomi.novel.reader.NovelBlock
import eu.kanade.tachiyomi.ui.reader.novel.NovelReaderViewModel.ChapterContent
import eu.kanade.tachiyomi.ui.reader.novel.NovelReaderViewModel.LoadedChapter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import tachiyomi.presentation.core.components.MoonLoadingIndicator
import kotlin.math.roundToInt
import kotlin.math.sign
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

/** A piece of a page: the part of [layout] between [from] and [to], or something that isn't text. */
@Immutable
private class PageSlice(
    val blockIndex: Int,
    val y: Float,
    val height: Float,
    val layout: TextLayoutResult? = null,
    val from: Float = 0f,
) {
    val startFraction: Float = if (layout == null) 0f else from / layout.size.height.coerceAtLeast(1)
}

@Immutable
private sealed interface NovelPage {
    val loaded: LoadedChapter
    val key: String

    class Text(
        override val loaded: LoadedChapter,
        index: Int,
        val slices: List<PageSlice>,
        val isLast: Boolean,
    ) : NovelPage {
        override val key = "${loaded.chapter.id}-$index"
    }

    // Has the key of the chapter's first page, which takes its place
    class Waiting(override val loaded: LoadedChapter) : NovelPage {
        override val key = "${loaded.chapter.id}-0"
    }

    class End(override val loaded: LoadedChapter) : NovelPage {
        override val key = "${loaded.chapter.id}-end"
    }
}

/** What the split of a chapter into pages depends on. */
private data class PageSetup(val size: IntSize, val style: NovelStyle)

private class ChapterPages(val setup: PageSetup, val content: ChapterContent.Loaded, val pages: List<List<PageSlice>>)

/** Chapters as pages to turn, in the direction their language is read. */
@Composable
fun NovelPagedPages(scope: NovelPagesScope, modifier: Modifier = Modifier) {
    val state = scope.state
    val isRtl = state.isRtl()
    val style = rememberNovelStyle(scope.preferences, scope.colors, isRtl)
    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val density = LocalDensity.current
        val edgePixels = with(density) { SelectionEdge.toPx() }
        val layoutDirection = LocalLayoutDirection.current
        val textMeasurer = rememberTextMeasurer(cacheSize = 0)
        val setup = with(density) {
            val top = scope.contentPadding.calculateTopPadding()
            val bottom = scope.contentPadding.calculateBottomPadding()
            val width = maxWidth.coerceAtMost(MaxLineWidth) - style.margin * 2
            PageSetup(IntSize(width.roundToPx(), (maxHeight - top - bottom).roundToPx()), style)
        }

        val split = remember { mutableStateMapOf<Long, ChapterPages>() }
        LaunchedEffect(state.loaded, setup) {
            split.keys.retainAll(state.loaded.mapTo(HashSet()) { it.chapter.id })
            state.loaded.forEach { loaded ->
                val content = loaded.content as? ChapterContent.Loaded ?: return@forEach
                val current = split[loaded.chapter.id]
                if (current?.setup == setup && current.content === content) return@forEach
                val pages = withContext(Dispatchers.Default) {
                    splitIntoPages(style.titleOf(loaded.chapter), content.blocks, setup, textMeasurer, density)
                }
                split[loaded.chapter.id] = ChapterPages(setup, content, pages)
            }
        }

        val currentScope by rememberUpdatedState(scope)
        // Derived, so that it never lags behind the split: a page is looked up in it as soon as a chapter is split
        val pages by remember {
            derivedStateOf {
                currentScope.state.loaded.flatMap { loaded ->
                    val chapterPages = split[loaded.chapter.id]
                        ?.takeIf { loaded.content is ChapterContent.Loaded }
                        ?.pages
                        ?: return@flatMap listOf(NovelPage.Waiting(loaded))
                    val texts = chapterPages.mapIndexed { index, slices ->
                        NovelPage.Text(loaded, index, slices, isLast = index == chapterPages.lastIndex)
                    }
                    val hasNext = currentScope.state.nextOf(loaded.chapter.id) != null
                    if (hasNext) texts else texts + NovelPage.End(loaded)
                }
            }
        }
        val pagerState = rememberPagerState { pages.size }

        // Pages are only reported once the reader is back at its place in the current split
        val place = state.session to setup
        val currentPlace by rememberUpdatedState(place)
        var settledPlace by remember { mutableStateOf<Pair<Int, PageSetup>?>(null) }
        LaunchedEffect(place) {
            val chapterId = state.currentChapterId
            val target = currentScope.state.position
            snapshotFlow { split[chapterId] }.first { it?.setup == setup }
            // A finger on the page would cancel the way to the place, and the place would not be kept from then on
            pagerState.stopScroll(MutatePriority.PreventUserInput)
            pagerState.scrollToPage(pages.indexOfPosition(chapterId, target))
            settledPlace = place
        }

        LaunchedEffect(pagerState) {
            snapshotFlow { Triple(pagerState.settledPage, settledPlace, pages) }
                .collect { (index, settled, shownPages) ->
                    if (settled == currentPlace) shownPages.getOrNull(index)?.let(currentScope::report)
                }
        }

        LaunchedEffect(pagerState, scope.turns) {
            scope.turns.collect { direction ->
                val target = pagerState.targetPage + direction
                if (target in pages.indices) {
                    // In a job of its own, as a finger on the page cancels the turn and must not end the collection
                    launch { pagerState.animateScrollToPage(target) }.join()
                } else if (target < 0) {
                    currentScope.onOpenPrevious()
                }
            }
        }

        LaunchedEffect(pagerState, scope.selection.isDragging) {
            while (scope.selection.isDragging) {
                delay(TURN_HOLD)
                val pull = scope.selection.pull(edgePixels)
                val target = pagerState.currentPage + pull.sign.toInt()
                if (pull != 0f && target in pages.indices) {
                    pagerState.animateScrollToPage(target)
                    scope.selection.followFinger()
                }
            }
        }

        LaunchedEffect(pagerState, scope.isAutoScrolling, scope.autoScrollSpeed) {
            while (scope.isAutoScrolling) {
                delay((SLOWEST_PAGE_SECONDS / scope.autoScrollSpeed).seconds)
                val target = pagerState.currentPage + 1
                if (target < pages.size) launch { pagerState.animateScrollToPage(target) }.join()
            }
        }

        HorizontalPager(
            state = pagerState,
            key = { pages.getOrNull(it)?.key ?: it },
            reverseLayout = isRtl != (layoutDirection == LayoutDirection.Rtl),
            userScrollEnabled = !scope.selection.isDragging,
            modifier = Modifier.fillMaxSize(),
        ) { index ->
            Box(
                modifier = Modifier.fillMaxSize().padding(scope.contentPadding),
                contentAlignment = Alignment.TopCenter,
            ) {
                val pageModifier = Modifier
                    .widthIn(max = MaxLineWidth)
                    .fillMaxSize()
                    .padding(horizontal = style.margin)
                when (val page = pages.getOrNull(index)) {
                    is NovelPage.Text -> TextPage(page, scope, style, pageModifier)
                    is NovelPage.Waiting -> WaitingPage(page.loaded, scope, pageModifier)
                    is NovelPage.End -> Box(pageModifier, contentAlignment = Alignment.Center) {
                        LastChapterPage(page.loaded.chapter)
                    }
                    null -> Unit
                }
            }
        }
    }
}

private fun NovelPagesScope.report(page: NovelPage) {
    val chapterId = page.loaded.chapter.id
    if (page !is NovelPage.Text) return
    val first = page.slices.firstOrNull() ?: return
    reportPosition(chapterId, first.blockIndex.coerceAtLeast(0), first.startFraction, isEndVisible = page.isLast)
    if (page.isLast) {
        onChapterFinished(chapterId)
        onNeedNext()
    }
}

private fun List<NovelPage>.indexOfPosition(chapterId: Long, position: NovelPosition): Int {
    val firstOfChapter = indexOfFirst { it.loaded.chapter.id == chapterId }.coerceAtLeast(0)
    val page = indexOfLast { page ->
        val start = (page as? NovelPage.Text)?.takeIf { it.loaded.chapter.id == chapterId }?.slices?.firstOrNull()
            ?: return@indexOfLast false
        start.blockIndex < position.blockIndex ||
            (start.blockIndex == position.blockIndex && start.startFraction <= position.fraction + ROUNDING)
    }
    return page.coerceAtLeast(firstOfChapter)
}

@Composable
private fun WaitingPage(loaded: LoadedChapter, scope: NovelPagesScope, modifier: Modifier) {
    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        when (val content = loaded.content) {
            is ChapterContent.Failed -> NovelChapterFailed(
                error = content.error,
                onRetry = { scope.onRetry(loaded.chapter.id) },
                onOpenWeb = { scope.onOpenWeb(loaded.chapter.id) },
            )
            else -> MoonLoadingIndicator()
        }
    }
}

@Composable
private fun TextPage(page: NovelPage.Text, scope: NovelPagesScope, style: NovelStyle, modifier: Modifier) {
    val density = LocalDensity.current
    val chapterId = page.loaded.chapter.id
    val content = page.loaded.content as? ChapterContent.Loaded ?: return
    Box(modifier = modifier) {
        page.slices.forEachIndexed { sliceIndex, slice ->
            val sliceModifier = Modifier
                .offset { IntOffset(0, slice.y.roundToInt()) }
                .fillMaxWidth()
                .height(with(density) { slice.height.toDp() })
            val layout = slice.layout
            val block = content.blocks.getOrNull(slice.blockIndex)
            when {
                layout != null && slice.blockIndex == TITLE_INDEX -> {
                    Canvas(sliceModifier.padding(top = HeaderTopGap)) { drawText(layout) }
                }
                layout != null -> {
                    val marks = scope.marksOf(chapterId, slice.blockIndex, layout.layoutInput.text.length)
                    Canvas(
                        modifier = sliceModifier.selectableText(
                            state = scope.selection,
                            key = "${page.key}-$sliceIndex",
                            chapterId = chapterId,
                            blockIndex = slice.blockIndex,
                            hiddenAbove = slice.from,
                        ) { layout },
                    ) {
                        clipRect {
                            translate(top = -slice.from) {
                                if (marks === NovelMarks.None) {
                                    drawText(layout)
                                } else {
                                    inset(left = 0f, top = 0f, right = 0f, bottom = size.height - layout.size.height) {
                                        drawMarked(marks, layout) { drawText(layout) }
                                    }
                                }
                            }
                        }
                    }
                }
                block is NovelBlock.Image -> Box(sliceModifier, contentAlignment = Alignment.Center) {
                    NovelImage(content.images[block.number], ContentScale.Fit)
                }
                else -> NovelSceneBreak(sliceModifier)
            }
        }
    }
}

private fun splitIntoPages(
    title: AnnotatedString,
    blocks: List<NovelBlock>,
    setup: PageSetup,
    textMeasurer: TextMeasurer,
    density: Density,
): List<List<PageSlice>> {
    val (size, style) = setup
    val pageHeight = size.height.toFloat()
    val spacing = with(density) { style.paragraphSpacing.toPx() }
    val constraints = Constraints.fixedWidth(size.width.coerceAtLeast(1))
    val pages = mutableListOf<List<PageSlice>>()
    var slices = mutableListOf<PageSlice>()
    var y = 0f

    fun turnPage() {
        if (slices.isNotEmpty()) pages += slices
        slices = mutableListOf()
        y = 0f
    }

    val titleLayout = textMeasurer.measure(title, style.chapterTitle, constraints = constraints)
    val headerGaps = with(density) { (HeaderTopGap + HeaderBottomGap).toPx() }
    slices += PageSlice(TITLE_INDEX, y = 0f, height = headerGaps + titleLayout.size.height, layout = titleLayout)
    y = headerGaps + titleLayout.size.height

    blocks.forEachIndexed { blockIndex, block ->
        when (block) {
            is NovelBlock.Text -> {
                val layout = textMeasurer.measure(block.text, style.of(block.style), constraints = constraints)
                var line = 0
                while (line < layout.lineCount) {
                    val from = layout.getLineTop(line)
                    var end = line
                    while (end < layout.lineCount && layout.getLineBottom(end) - from <= pageHeight - y) end++
                    // A line taller than the page still has to go somewhere
                    if (end == line && slices.isEmpty()) end++
                    if (end == line) {
                        turnPage()
                        continue
                    }
                    val height = layout.getLineBottom(end - 1) - from
                    slices += PageSlice(blockIndex, y, height, layout, from)
                    y += height
                    line = end
                    if (line < layout.lineCount) turnPage()
                }
                y += spacing
            }
            is NovelBlock.Image -> {
                turnPage()
                slices += PageSlice(blockIndex, y = 0f, height = pageHeight)
                turnPage()
            }
            NovelBlock.SceneBreak -> {
                val height = with(density) { SceneBreakHeight.toPx() }
                if (y + height > pageHeight) turnPage()
                slices += PageSlice(blockIndex, y, height)
                y += height + spacing
            }
        }
    }
    turnPage()
    return pages
}

private const val TITLE_INDEX = -1

/** The position is stored with less precision than the split has. */
private const val ROUNDING = 0.002f

private const val SLOWEST_PAGE_SECONDS = 120

/** How long a finger that selects stays at the edge before the page turns. */
private val TURN_HOLD = 700.milliseconds
