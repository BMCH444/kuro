package eu.kanade.presentation.reader.appbars

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import eu.kanade.presentation.reader.components.ChapterNavigator
import eu.kanade.presentation.reader.components.ChapterNavigatorType
import eu.kanade.presentation.reader.components.KuroPageSlider
import eu.kanade.tachiyomi.ui.reader.setting.ReaderOrientation
import eu.kanade.tachiyomi.ui.reader.setting.ReadingMode
import tachiyomi.presentation.core.components.material.padding
import tachiyomi.presentation.core.util.LocalKuroMotionEnabled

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

    autoScrollInterval: Int,
    onAutoScrollIntervalChange: (Int) -> Unit,
    onStartAutoScroll: () -> Unit,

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
    isTranslationBubbleShown: Boolean = false,
    onToggleTranslationBubble: () -> Unit = {},
) {
    val hasMotion = LocalKuroMotionEnabled.current
    val slideSpec: FiniteAnimationSpec<IntOffset> = if (hasMotion) tween(220) else snap()
    val fadeSpec: FiniteAnimationSpec<Float> = if (hasMotion) tween(220) else snap()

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
                    isTranslationBubbleShown = isTranslationBubbleShown,
                    onToggleTranslationBubble = onToggleTranslationBubble,
                    autoScrollInterval = autoScrollInterval,
                    onAutoScrollIntervalChange = onAutoScrollIntervalChange,
                    onStartAutoScroll = onStartAutoScroll,
                )
            }
        }
    }
}
