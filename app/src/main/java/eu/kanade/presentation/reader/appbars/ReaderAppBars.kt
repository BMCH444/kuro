package eu.kanade.presentation.reader.appbars

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.surfaceColorAtElevation
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import eu.kanade.presentation.reader.components.AutoScrollControls
import eu.kanade.presentation.reader.components.ChapterNavigator
import eu.kanade.presentation.reader.components.ChapterNavigatorType
import eu.kanade.presentation.reader.components.KuroPageSlider
import eu.kanade.presentation.theme.LocalKuroCinematicUi
import eu.kanade.presentation.theme.LocalKuroMotionEnabled
import eu.kanade.tachiyomi.ui.reader.setting.ReaderOrientation
import eu.kanade.tachiyomi.ui.reader.setting.ReadingMode
import mihon.presentation.core.util.isTabletUi
import tachiyomi.presentation.core.components.material.padding

private val readerBarsSlideAnimationSpec = tween<IntOffset>(200)
private val readerBarsFadeAnimationSpec = tween<Float>(150)

@Composable
fun ReaderAppBars(
    visible: Boolean,

    mangaTitle: String?,
    chapterTitle: String?,
    navigateUp: () -> Unit,
    onClickTopAppBar: () -> Unit,
    bookmarked: Boolean,
    onToggleBookmarked: () -> Unit,
    onOpenInWebView: (() -> Unit)?,
    onOpenInBrowser: (() -> Unit)?,
    onShare: (() -> Unit)?,

    chapterNavigatorType: ChapterNavigatorType,
    verticalNavigatorHeight: Float,
    onNextChapter: () -> Unit,
    enabledNext: Boolean,
    nextChapterNumber: Double?,
    onPreviousChapter: () -> Unit,
    enabledPrevious: Boolean,
    currentPage: Int,
    totalPages: Int,
    onPageIndexChange: (Int) -> Unit,
    onPageIndexChangeFinished: () -> Unit,

    showAutoScrollControls: Boolean,
    onAutoScrollFaster: () -> Unit,
    onStartAutoScroll: () -> Unit,
    onAutoScrollSlower: () -> Unit,

    readingMode: ReadingMode,
    onClickReadingMode: () -> Unit,
    orientation: ReaderOrientation,
    onClickOrientation: () -> Unit,
    cropEnabled: Boolean,
    onClickCropBorder: () -> Unit,
    onClickSettings: () -> Unit,
    onClickBrightness: () -> Unit,
    showPageBookmarks: Boolean = false,
    currentPageBookmarked: Boolean = false,
    pageBookmarksCount: Int = 0,
    onClickPageBookmarks: () -> Unit = {},
    showTranslation: Boolean = false,
    isTranslationActive: Boolean = false,
    isTranslating: Boolean = false,
    onClickTranslation: () -> Unit = {},
    showPresets: Boolean = false,
    hasActiveVisualPreset: Boolean = false,
    onClickPresets: () -> Unit = {},
) {
    val cinematic = LocalKuroCinematicUi.current
    val motion = LocalKuroMotionEnabled.current
    val slideSpec = if (cinematic && motion) tween<IntOffset>(220) else readerBarsSlideAnimationSpec
    val fadeSpec = if (cinematic && motion) tween<Float>(220) else readerBarsFadeAnimationSpec

    val backgroundColor = MaterialTheme.colorScheme
        .surfaceColorAtElevation(3.dp)
        .copy(alpha = if (isSystemInDarkTheme()) 0.9f else 0.95f)
    val navigatorInsets = WindowInsets.navigationBars.union(WindowInsets.displayCutout)
    val topInsets = WindowInsets.statusBars
        .union(WindowInsets.displayCutout)
        .only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)
    val bottomDockInsets = WindowInsets.navigationBars
        .union(WindowInsets.displayCutout)
        .only(WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal)

    Column(modifier = Modifier.fillMaxHeight()) {
        AnimatedVisibility(
            visible = visible,
            enter = slideInVertically(slideSpec) { -it } + fadeIn(fadeSpec),
            exit = slideOutVertically(slideSpec) { -it } + fadeOut(fadeSpec),
        ) {
            if (cinematic) {
                ReaderTopBar(
                    modifier = Modifier
                        .windowInsetsPadding(topInsets)
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    mangaTitle = mangaTitle,
                    chapterTitle = chapterTitle,
                    navigateUp = navigateUp,
                    bookmarked = bookmarked,
                    onToggleBookmarked = onToggleBookmarked,
                    onOpenInWebView = onOpenInWebView,
                    onOpenInBrowser = onOpenInBrowser,
                    onShare = onShare,
                    onClickTitle = onClickTopAppBar,
                )
            } else {
                ReaderTopBar(
                    modifier = Modifier
                        .background(backgroundColor)
                        .clickable(onClick = onClickTopAppBar),
                    mangaTitle = mangaTitle,
                    chapterTitle = chapterTitle,
                    navigateUp = navigateUp,
                    bookmarked = bookmarked,
                    onToggleBookmarked = onToggleBookmarked,
                    onOpenInWebView = onOpenInWebView,
                    onOpenInBrowser = onOpenInBrowser,
                    onShare = onShare,
                )
            }
        }

        if (!chapterNavigatorType.isHorizontal()) {
            val sliderOnLeft = chapterNavigatorType == ChapterNavigatorType.VERTICAL_LEFT
            CompositionLocalProvider(
                LocalLayoutDirection provides if (sliderOnLeft) LayoutDirection.Ltr else LayoutDirection.Rtl,
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .windowInsetsPadding(navigatorInsets.only(WindowInsetsSides.Horizontal)),
                ) {
                    AnimatedVisibility(
                        visible = visible,
                        enter = slideInHorizontally(slideSpec) { if (sliderOnLeft) -it else it } +
                            fadeIn(fadeSpec),
                        exit = slideOutHorizontally(slideSpec) { if (sliderOnLeft) -it else it } +
                            fadeOut(fadeSpec),
                    ) {
                        Row {
                            Spacer(modifier = Modifier.width(MaterialTheme.padding.small))
                            Box(
                                modifier = Modifier.fillMaxHeight(),
                                contentAlignment = Alignment.BottomCenter,
                            ) {
                                ChapterNavigator(
                                    modifier = Modifier.fillMaxHeight(verticalNavigatorHeight),
                                    type = chapterNavigatorType,
                                    onNextChapter = onNextChapter,
                                    enabledNext = enabledNext,
                                    onPreviousChapter = onPreviousChapter,
                                    enabledPrevious = enabledPrevious,
                                    currentPage = currentPage,
                                    totalPages = totalPages,
                                    onPageIndexChange = onPageIndexChange,
                                    onPageIndexChangeFinished = onPageIndexChangeFinished,
                                )
                            }
                        }
                    }
                    // Across from the navigator rather than in the bottom bar, which would lift its bottom off the bar
                    AnimatedVisibility(
                        visible = visible && showAutoScrollControls,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                        enter = slideInVertically(slideSpec) { it } +
                            fadeIn(fadeSpec),
                        exit = slideOutVertically(slideSpec) { it } +
                            fadeOut(fadeSpec),
                    ) {
                        Box(contentAlignment = Alignment.BottomEnd) {
                            AutoScrollControls(
                                onFaster = onAutoScrollFaster,
                                onStart = onStartAutoScroll,
                                onSlower = onAutoScrollSlower,
                                modifier = Modifier.padding(bottom = if (isTabletUi()) 24.dp else 8.dp),
                            )
                        }
                    }
                }
            }
        } else {
            Spacer(Modifier.weight(1f))
        }

        AnimatedVisibility(
            visible = visible,
            enter = slideInVertically(slideSpec) { it } + fadeIn(fadeSpec),
            exit = slideOutVertically(slideSpec) { it } + fadeOut(fadeSpec),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(MaterialTheme.padding.small)) {
                if (showAutoScrollControls && chapterNavigatorType.isHorizontal()) {
                    AutoScrollControls(
                        onFaster = onAutoScrollFaster,
                        onStart = onStartAutoScroll,
                        onSlower = onAutoScrollSlower,
                        modifier = Modifier
                            .align(AbsoluteAlignment.Right)
                            .windowInsetsPadding(navigatorInsets.only(WindowInsetsSides.Right)),
                    )
                }
                if (chapterNavigatorType.isHorizontal() && !cinematic) {
                    ChapterNavigator(
                        modifier = Modifier.windowInsetsPadding(navigatorInsets.only(WindowInsetsSides.Horizontal)),
                        type = chapterNavigatorType,
                        onNextChapter = onNextChapter,
                        enabledNext = enabledNext,
                        onPreviousChapter = onPreviousChapter,
                        enabledPrevious = enabledPrevious,
                        currentPage = currentPage,
                        totalPages = totalPages,
                        onPageIndexChange = onPageIndexChange,
                        onPageIndexChangeFinished = onPageIndexChangeFinished,
                    )
                }
                if (cinematic) {
                    KuroReaderSheet(
                        modifier = Modifier
                            .windowInsetsPadding(bottomDockInsets)
                            .padding(horizontal = 8.dp, vertical = 8.dp),
                        pageSlider = if (chapterNavigatorType.isHorizontal()) {
                            {
                                KuroPageSlider(
                                    isRtl = chapterNavigatorType == ChapterNavigatorType.HORIZONTAL_RTL,
                                    currentPage = currentPage,
                                    totalPages = totalPages,
                                    onPageIndexChange = onPageIndexChange,
                                    onPageIndexChangeFinished = onPageIndexChangeFinished,
                                )
                            }
                        } else {
                            null
                        },
                        onNextChapter = onNextChapter,
                        enabledNext = enabledNext,
                        nextChapterNumber = nextChapterNumber,
                        onPreviousChapter = onPreviousChapter,
                        enabledPrevious = enabledPrevious,
                        readingMode = readingMode,
                        onClickReadingMode = onClickReadingMode,
                        orientation = orientation,
                        onClickOrientation = onClickOrientation,
                        cropEnabled = cropEnabled,
                        onClickCropBorder = onClickCropBorder,
                        onClickBrightness = onClickBrightness,
                        onClickSettings = onClickSettings,
                        showPageBookmarks = showPageBookmarks,
                        currentPageBookmarked = currentPageBookmarked,
                        pageBookmarksCount = pageBookmarksCount,
                        onClickPageBookmarks = onClickPageBookmarks,
                        showTranslation = showTranslation,
                        isTranslationActive = isTranslationActive,
                        isTranslating = isTranslating,
                        onClickTranslation = onClickTranslation,
                        showPresets = showPresets,
                        hasActiveVisualPreset = hasActiveVisualPreset,
                        onClickPresets = onClickPresets,
                    )
                } else {
                    ReaderBottomBar(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(backgroundColor)
                            .padding(horizontal = MaterialTheme.padding.small)
                            .windowInsetsPadding(WindowInsets.navigationBars),
                        readingMode = readingMode,
                        onClickReadingMode = onClickReadingMode,
                        orientation = orientation,
                        onClickOrientation = onClickOrientation,
                        cropEnabled = cropEnabled,
                        onClickCropBorder = onClickCropBorder,
                        onClickSettings = onClickSettings,
                        showPageBookmarks = showPageBookmarks,
                        currentPageBookmarked = currentPageBookmarked,
                        pageBookmarksCount = pageBookmarksCount,
                        onClickPageBookmarks = onClickPageBookmarks,
                        showTranslation = showTranslation,
                        isTranslationActive = isTranslationActive,
                        isTranslating = isTranslating,
                        onClickTranslation = onClickTranslation,
                        showPresets = showPresets,
                        hasActiveVisualPreset = hasActiveVisualPreset,
                        onClickPresets = onClickPresets,
                    )
                }
            }
        }
    }
}
