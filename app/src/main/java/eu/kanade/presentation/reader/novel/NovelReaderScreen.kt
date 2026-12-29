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
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.dp
import eu.kanade.tachiyomi.novel.NovelPosition
import eu.kanade.tachiyomi.ui.reader.novel.NovelReaderViewModel.ChapterContent
import eu.kanade.tachiyomi.ui.reader.novel.NovelReaderViewModel.Quote
import eu.kanade.tachiyomi.ui.reader.novel.NovelReaderViewModel.State
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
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

private enum class Panel { SETTINGS, CHAPTERS }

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
    val colors = rememberNovelColors(preferences, cover)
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
    var isAutoScrolling by remember { mutableStateOf(false) }
    var quote by remember { mutableStateOf<Quote?>(null) }
    var replacedText by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(isMenuVisible, panel) { onMenuVisibilityChanged(isMenuVisible || panel != null) }
    LaunchedEffect(state.session) { selection.clear() }

    BackHandler(enabled = isMenuVisible || panel != null || selection.selection != null) {
        selection.clear()
        panel = null
        isMenuVisible = false
    }

    val haptic = LocalHapticFeedback.current
    val currentContent = state.loaded.find { it.chapter.id == state.currentChapterId }?.content
    val isRtl = state.isRtl()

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
        top = cutout.calculateTopPadding() + PageGap,
        bottom = statusHeight + PageGap,
    )
    val pages = NovelPagesScope(
        state = state,
        preferences = preferences,
        colors = colors,
        selection = selection,
        contentPadding = contentPadding,
        turns = turns,
        isAutoScrolling = isAutoScrolling && panel == null && !isMenuVisible && selection.selection == null,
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
            .selectsSentences(selection) { haptic.performHapticFeedback(HapticFeedbackType.LongPress) }
        if (paged) NovelPagedPages(pages, pagesModifier) else NovelScrollPages(pages, pagesModifier)

        if (showStatus) {
            StatusLine(
                position = state.position,
                content = currentContent as? ChapterContent.Loaded,
                isAutoScrolling = isAutoScrolling,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .background(colors.background),
            )
        }

        AnimatedVisibility(
            visible = isMenuVisible && panel == null,
            enter = slideInVertically { -it } + fadeIn(),
            exit = slideOutVertically { -it } + fadeOut(),
            modifier = Modifier.align(Alignment.TopCenter),
        ) {
            NovelTopBar(state = state, actions = actions)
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
                isAutoScrolling = isAutoScrolling,
                actions = actions,
                onShowChapters = { panel = Panel.CHAPTERS },
                onShowSettings = { panel = Panel.SETTINGS },
                onToggleAutoScroll = {
                    isAutoScrolling = !isAutoScrolling
                    isMenuVisible = false
                },
            )
        }

        // Keeps its content while it slides away
        var shownPanel by remember { mutableStateOf(Panel.SETTINGS) }
        panel?.let { shownPanel = it }
        AnimatedVisibility(
            visible = panel != null,
            enter = slideInVertically { it },
            exit = slideOutVertically { it },
            modifier = Modifier.align(Alignment.BottomCenter),
        ) {
            when (shownPanel) {
                Panel.SETTINGS -> NovelSettingsPanel(
                    preferences = preferences,
                    onAddReplacement = { replacedText = "" },
                    onRemoveReplacement = actions.onRemoveReplacement,
                )
                Panel.CHAPTERS -> NovelChaptersPanel(
                    state = state,
                    onOpenChapter = {
                        panel = null
                        isMenuVisible = false
                        actions.onOpenChapter(it)
                    },
                )
            }
        }

        val selected = selection.selection
        AnimatedVisibility(
            visible = selected != null && !selection.isDragging,
            enter = slideInVertically { it } + fadeIn(),
            exit = slideOutVertically { it } + fadeOut(),
            modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = statusHeight + 20.dp),
        ) {
            fun selectedText(): String? = selected?.let { pages.contentOf(it.chapterId)?.blocks?.let(it::textFrom) }

            NovelSelectionBar(
                onQuote = {
                    val text = selectedText()
                    val chapter = state.loaded.find { it.chapter.id == selected?.chapterId }?.chapter
                    val content = selected?.let { pages.contentOf(it.chapterId) }
                    if (text != null && chapter != null && content != null) {
                        quote = Quote(text, chapter, content.positionAt(selected.start.blockIndex, 0f))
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
            )
        }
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

/** The hour, how much of the chapter is read and how long the rest takes. The moon is full at its end. */
@Composable
private fun StatusLine(
    position: NovelPosition,
    content: ChapterContent.Loaded?,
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
        val minutesLeft = content?.let {
            ceil(it.length * (100 - position.percent) / 100f / LETTERS_PER_MINUTE).toInt()
        }
        Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterEnd) {
            when {
                isAutoScrolling -> Text(stringResource(MR.strings.kuro_novel_auto_scroll), style = style, color = color)
                minutesLeft != null -> Text(
                    text = stringResource(MR.strings.kuro_novel_minutes_left, minutesLeft),
                    style = style,
                    color = color,
                )
            }
        }
    }
}

private const val EDGE_SHARE = 0.28f
private const val LETTERS_PER_MINUTE = 1000f
private val StatusHeight = 32.dp
private val PageGap = 16.dp
private val CLOCK_INTERVAL = 10.seconds
