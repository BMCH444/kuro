package eu.kanade.presentation.reader.novel

import android.text.format.DateFormat
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.magnifier
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import eu.kanade.presentation.kuro.glassSource
import eu.kanade.presentation.kuro.rememberGlassBackdrop
import eu.kanade.presentation.reader.KuroReaderChaptersSheet
import eu.kanade.presentation.reader.KuroReaderMoreSheet
import eu.kanade.presentation.reader.ReaderTool
import eu.kanade.presentation.reader.appbars.ReaderTopBar
import eu.kanade.tachiyomi.novel.NovelPosition
import eu.kanade.tachiyomi.novel.reader.NovelBlock
import eu.kanade.tachiyomi.novel.reader.findInNovel
import eu.kanade.tachiyomi.ui.reader.novel.NovelReaderViewModel.ChapterContent
import eu.kanade.tachiyomi.ui.reader.novel.NovelReaderViewModel.Quote
import eu.kanade.tachiyomi.ui.reader.novel.NovelReaderViewModel.State
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import mihon.icons.materialsymbols.MaterialSymbols
import mihon.icons.materialsymbols.automirroredrounded.ChromeReaderMode
import mihon.icons.materialsymbols.rounded.Edit
import mihon.icons.materialsymbols.roundedfilled.PlayArrow
import tachiyomi.domain.manga.model.asMangaCover
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.components.Moon
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.screens.LoadingScreen
import tachiyomi.presentation.core.util.collectAsState
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.ceil
import kotlin.time.Duration.Companion.seconds

/** What covers the lower half of the page, to change what is above it. */
private enum class Panel { LOOK, READING, WORDS }

private enum class Sheet { CHAPTERS, MORE }

@Composable
fun NovelReaderScreen(
    state: State,
    actions: NovelReaderActions,
    turns: MutableSharedFlow<Int>,
    onMenuVisibilityChanged: (Boolean) -> Unit,
    onBackgroundChanged: (Color) -> Unit,
) {
    val preferences = actions.preferences
    val cover = state.manga?.asMangaCover()
    val colors = rememberNovelColors(preferences.lookOf(state.isRtl()), cover)
    LaunchedEffect(colors.background) { onBackgroundChanged(colors.background) }
    MaterialExpressiveTheme(colorScheme = remember(colors) { colors.toColorScheme() }) {
        Surface(color = colors.background, contentColor = colors.text, modifier = Modifier.fillMaxSize()) {
            if (state.loaded.isEmpty()) {
                LoadingScreen()
            } else {
                NovelReader(state, actions, colors, turns, onMenuVisibilityChanged)
            }
        }
    }
}

@Composable
private fun NovelReader(
    state: State,
    actions: NovelReaderActions,
    colors: NovelColors,
    turns: MutableSharedFlow<Int>,
    onMenuVisibilityChanged: (Boolean) -> Unit,
) {
    val preferences = actions.preferences
    val paged by preferences.paged.collectAsState()
    val tapEdges by preferences.tapEdges.collectAsState()
    val showStatus by preferences.showStatus.collectAsState()
    val autoScrollSpeed by preferences.autoScrollSpeed.collectAsState()

    val selection = remember { NovelSelectionState() }
    var isMenuVisible by remember { mutableStateOf(false) }
    var panel by remember { mutableStateOf<Panel?>(null) }
    var sheet by remember { mutableStateOf<Sheet?>(null) }
    var searchedFor by remember { mutableStateOf<String?>(null) }
    var isAutoScrolling by remember { mutableStateOf(false) }
    var quote by remember { mutableStateOf<Quote?>(null) }
    var replacedText by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(isMenuVisible, panel) { onMenuVisibilityChanged(isMenuVisible || panel != null) }
    LaunchedEffect(state.session) { selection.clear() }

    BackHandler(enabled = isMenuVisible || panel != null || selection.selection != null || searchedFor != null) {
        selection.clear()
        panel = null
        searchedFor = null
        isMenuVisible = false
    }

    val haptic = LocalHapticFeedback.current
    val currentContent = state.loaded.find { it.chapter.id == state.currentChapterId }?.content
        as? ChapterContent.Loaded
    val isRtl = state.isRtl()
    val backdrop = rememberGlassBackdrop()
    val pace by preferences.pace.collectAsState()

    fun minutesLeftAt(percent: Int): Int? = currentContent?.let {
        ceil(it.length * (100 - percent) / 100f / pace).toInt()
    }

    val query = searchedFor.orEmpty()
    val foundPlaces = remember(currentContent, query) {
        currentContent?.placesOf(query, state.currentChapterId).orEmpty()
    }
    // The first place from where the reader is, as those before are more likely known
    var foundIndex by remember(foundPlaces) {
        val nextIndex = foundPlaces.indexOfFirst { it.start.blockIndex >= state.position.blockIndex }
        mutableIntStateOf(nextIndex.coerceAtLeast(0))
    }

    fun showFound(index: Int) {
        foundIndex = index.mod(foundPlaces.size)
        val place = foundPlaces[foundIndex].start
        val text = currentContent?.blocks?.getOrNull(place.blockIndex) as? NovelBlock.Text ?: return
        actions.onJump(currentContent.positionAt(place.blockIndex, place.offset / text.text.length.toFloat()))
    }

    fun onTap(share: Float) {
        val isOnEdge = share < EDGE_SHARE || share > 1f - EDGE_SHARE
        when {
            selection.selection != null -> selection.clear()
            panel != null -> panel = null
            isMenuVisible -> isMenuVisible = false
            isOnEdge && (paged || tapEdges) -> {
                val isForward = if (isRtl) share < EDGE_SHARE else share > 1f - EDGE_SHARE
                val _ = turns.tryEmit(if (isForward) 1 else -1)
            }
            else -> isMenuVisible = true
        }
    }

    val currentOnTap by rememberUpdatedState(::onTap)
    val cutout = WindowInsets.displayCutout.asPaddingValues()
    val statusHeight = if (showStatus) StatusHeight else 0.dp
    val contentPadding = PaddingValues(
        top = cutout.calculateTopPadding() + PageGap + if (searchedFor != null) SearchBarSpace else 0.dp,
        bottom = statusHeight + PageGap,
    )
    val pages = NovelPagesScope(
        state = state,
        preferences = preferences,
        colors = colors,
        selection = selection,
        search = NovelSearch(foundPlaces, foundIndex).takeIf { query.isNotBlank() },
        contentPadding = contentPadding,
        turns = turns,
        isAutoScrolling =
        isAutoScrolling && panel == null && sheet == null && !isMenuVisible && selection.selection == null,
        autoScrollSpeed = autoScrollSpeed,
        onPositionChanged = actions.onPositionChanged,
        onChapterFinished = actions.onChapterFinished,
        onNeedNext = actions.onNeedNext,
        onOpenPrevious = { actions.onOpenAdjacentChapter(-1) },
        onRetry = actions.onRetry,
        onOpenWeb = actions.onOpenWeb,
    )

    Box(modifier = Modifier.fillMaxSize()) {
        val pagesModifier = Modifier
            .pointerInput(Unit) { detectTapGestures { currentOnTap(it.x / size.width) } }
            .selectsText(selection) { haptic.performHapticFeedback(HapticFeedbackType.LongPress) }
        val hasGlass = isMenuVisible || searchedFor != null
        Box(modifier = if (hasGlass) Modifier.glassSource(backdrop) else Modifier) {
            if (paged) NovelPagedPages(pages, pagesModifier) else NovelScrollPages(pages, pagesModifier)

            if (showStatus) {
                StatusLine(
                    position = state.position,
                    minutesLeft = minutesLeftAt(state.position.percent),
                    isAutoScrolling = isAutoScrolling,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .background(colors.background),
                )
            }
        }
        NovelSelectionHandles(selection, Modifier.matchParentSize().selectionMagnifier(selection))

        AnimatedVisibility(
            visible = isMenuVisible && panel == null,
            enter = slideInVertically { -it } + fadeIn(),
            exit = slideOutVertically { -it } + fadeOut(),
            modifier = Modifier.align(Alignment.TopCenter),
        ) {
            ReaderTopBar(
                mangaTitle = state.manga?.title,
                chapterTitle = state.currentChapter?.name,
                navigateUp = actions.onClose,
                bookmarked = state.currentChapter?.bookmark == true,
                onToggleBookmarked = actions.onToggleBookmark,
                onOpenInWebView = { actions.onOpenWeb(state.currentChapterId) },
                onOpenInBrowser = null,
                onShare = null,
                backdrop = backdrop,
                onClickTitle = actions.onOpenEntry,
                modifier = Modifier.topBarPlace(),
            )
        }
        searchedFor?.let { typed ->
            NovelSearchBar(
                query = typed,
                onQueryChange = { searchedFor = it },
                search = pages.search,
                onMove = { showFound(foundIndex + it) },
                onClose = { searchedFor = null },
                backdrop = backdrop,
                modifier = Modifier.align(Alignment.TopCenter).topBarPlace(),
            )
            LaunchedEffect(foundPlaces) { if (foundPlaces.isNotEmpty()) showFound(foundIndex) }
        }
        AnimatedVisibility(
            visible = isMenuVisible && panel == null,
            enter = slideInVertically { it } + fadeIn(),
            exit = slideOutVertically { it } + fadeOut(),
            modifier = Modifier.align(Alignment.BottomCenter),
        ) {
            NovelBottomBar(
                state = state,
                isRtl = isRtl,
                minutesLeftAt = ::minutesLeftAt,
                backdrop = backdrop,
                actions = actions,
                onShowChapters = { sheet = Sheet.CHAPTERS },
                onShowLook = { panel = Panel.LOOK },
                onSearch = {
                    isMenuVisible = false
                    searchedFor = ""
                },
                onShowMore = { sheet = Sheet.MORE },
            )
        }

        // Keeps its content while it slides away
        var shownPanel by remember { mutableStateOf(Panel.LOOK) }
        panel?.let { shownPanel = it }
        AnimatedVisibility(
            visible = panel != null,
            enter = slideInVertically { it },
            exit = slideOutVertically { it },
            modifier = Modifier.align(Alignment.BottomCenter),
        ) {
            when (shownPanel) {
                Panel.LOOK -> NovelLookPanel(preferences, isRtl)
                Panel.READING -> NovelReadingPanel(preferences)
                Panel.WORDS -> NovelWordsPanel(
                    preferences = preferences,
                    onAdd = { replacedText = "" },
                    onRemove = actions.onRemoveReplacement,
                )
            }
        }

        val selected = selection.selection
        AnimatedVisibility(
            visible = selected != null && !selection.isDragging,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.matchParentSize(),
        ) {
            fun selectedText(): String? = selected?.let { pages.contentOf(it.chapterId)?.blocks?.let(it::textFrom) }

            NovelSelectionBar(
                onQuote = {
                    val text = selectedText()
                    val chapter = state.loaded.find { it.chapter.id == selected?.chapterId }?.chapter
                    val content = selected?.let { pages.contentOf(it.chapterId) }
                    if (text != null && chapter != null && content != null) {
                        quote = Quote(
                            text = text,
                            before = selected.textBefore(content.blocks),
                            after = selected.textAfter(content.blocks),
                            chapter = chapter,
                            position = content.positionAt(selected.start.blockIndex, 0f),
                        )
                    }
                },
                onCopy = {
                    selectedText()?.let(actions.onCopy)
                    selection.clear()
                },
                onSearch = {
                    selectedText()?.let(actions.onSearchWeb)
                    selection.clear()
                },
                onReplace = { replacedText = selectedText() },
                modifier = Modifier.besideSelection(selection, contentPadding),
            )
        }
    }

    when (sheet) {
        Sheet.CHAPTERS -> KuroReaderChaptersSheet(
            chapters = state.chapters,
            currentChapterId = state.currentChapterId,
            currentPercent = state.position.percent,
            isDownloaded = actions.isDownloaded,
            onOpenChapter = {
                sheet = null
                isMenuVisible = false
                actions.onOpenChapter(it)
            },
            onDismissRequest = { sheet = null },
        )
        Sheet.MORE -> NovelMoreSheet(
            isAutoScrolling = isAutoScrolling,
            onToggleAutoScroll = {
                sheet = null
                isAutoScrolling = !isAutoScrolling
                isMenuVisible = false
            },
            isPaged = paged,
            onTogglePaged = { preferences.paged.set(!paged) },
            onShowWords = {
                sheet = null
                panel = Panel.WORDS
            },
            onShowSettings = {
                sheet = null
                panel = Panel.READING
            },
            onDismissRequest = { sheet = null },
        )
        null -> Unit
    }
    quote?.let {
        NovelQuoteSheet(
            quote = it,
            manga = state.manga ?: return@let,
            actions = actions,
            onDismiss = {
                quote = null
                selection.clear()
            },
        )
    }
    replacedText?.let { text ->
        NovelReplaceDialog(
            selectedText = text,
            onConfirm = { original, replacement ->
                actions.onAddReplacement(original, replacement)
                replacedText = null
                selection.clear()
            },
            onDismiss = { replacedText = null },
        )
    }
}

@Composable
private fun NovelMoreSheet(
    isAutoScrolling: Boolean,
    onToggleAutoScroll: () -> Unit,
    isPaged: Boolean,
    onTogglePaged: () -> Unit,
    onShowWords: () -> Unit,
    onShowSettings: () -> Unit,
    onDismissRequest: () -> Unit,
) {
    KuroReaderMoreSheet(
        tools = listOf(
            ReaderTool(
                label = stringResource(MR.strings.kuro_novel_auto_scroll),
                icon = rememberVectorPainter(MaterialSymbols.RoundedFilled.PlayArrow),
                isActive = isAutoScrolling,
                onClick = onToggleAutoScroll,
            ),
            ReaderTool(
                label = stringResource(MR.strings.kuro_novel_turn_pages),
                icon = rememberVectorPainter(MaterialSymbols.AutoMirroredRounded.ChromeReaderMode),
                isActive = isPaged,
                onClick = onTogglePaged,
            ),
            ReaderTool(
                label = stringResource(MR.strings.kuro_novel_words),
                icon = rememberVectorPainter(MaterialSymbols.Rounded.Edit),
                onClick = onShowWords,
            ),
        ),
        settingsLabel = stringResource(MR.strings.kuro_novel_reader_settings),
        onClickSettings = onShowSettings,
        onDismissRequest = onDismissRequest,
    )
}

private fun ChapterContent.Loaded.placesOf(query: String, chapterId: Long): List<NovelSelection> {
    return blocks.flatMapIndexed { blockIndex, block ->
        val text = (block as? NovelBlock.Text)?.text?.text ?: return@flatMapIndexed emptyList()
        findInNovel(text, query).map { range ->
            NovelSelection(
                chapterId = chapterId,
                start = TextPoint(blockIndex, range.first),
                end = TextPoint(blockIndex, range.last + 1),
            )
        }
    }
}

/** Shows what is under the finger that pulls an end of the selection, which it hides. */
@Composable
private fun Modifier.selectionMagnifier(selection: NovelSelectionState): Modifier = magnifier(
    sourceCenter = { selection.finger?.takeIf { selection.isDragging } ?: Offset.Unspecified },
    zoom = 1.4f,
    size = DpSize(150.dp, 52.dp),
    cornerRadius = 26.dp,
)

@Composable
private fun Modifier.topBarPlace(): Modifier = this
    .windowInsetsPadding(
        WindowInsets.statusBars
            .union(WindowInsets.displayCutout)
            .only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal),
    )
    .padding(horizontal = 12.dp, vertical = 8.dp)

/** The hour, how much of the chapter is read and how long the rest takes. The moon is full at its end. */
@Composable
private fun StatusLine(
    position: NovelPosition,
    minutesLeft: Int?,
    isAutoScrolling: Boolean,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    // Not the format of the phone itself, which writes Arabic hours in other digits than the rest of the app
    val clockFormat = remember {
        val hour = if (DateFormat.is24HourFormat(context)) "H" else "h"
        val locale = Locale.getDefault()
        DateTimeFormatter.ofPattern(DateFormat.getBestDateTimePattern(locale, "${hour}mm"), locale)
    }
    var now by remember { mutableStateOf(LocalTime.now()) }
    LaunchedEffect(Unit) {
        while (true) {
            now = LocalTime.now()
            delay(CLOCK_INTERVAL)
        }
    }
    val share by animateFloatAsState(targetValue = position.percent / 100f, label = "chapter_moon")
    val style = MaterialTheme.typography.labelMedium
    val color = MaterialTheme.colorScheme.onSurfaceVariant
    Row(
        modifier = modifier.fillMaxWidth().height(StatusHeight).padding(horizontal = 20.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = clockFormat.format(now),
            style = style,
            color = color,
            modifier = Modifier.weight(1f),
        )
        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Moon(phase = { share }, modifier = Modifier.size(12.dp))
            Text(text = stringResource(MR.strings.kuro_novel_percent, position.percent), style = style, color = color)
        }
        Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterEnd) {
            when {
                isAutoScrolling -> Text(stringResource(MR.strings.kuro_novel_auto_scroll), style = style, color = color)
                minutesLeft != null -> Text(
                    text = minutesText(minutesLeft),
                    style = style,
                    color = color,
                )
            }
        }
    }
}

private const val EDGE_SHARE = 0.28f
private val StatusHeight = 32.dp
private val SearchBarSpace = 64.dp
private val PageGap = 16.dp
private val CLOCK_INTERVAL = 10.seconds
