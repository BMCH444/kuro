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
import androidx.compose.foundation.background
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import eu.kanade.presentation.kuro.GlassBackdrop
import eu.kanade.presentation.reader.KuroPagePreview
import eu.kanade.presentation.reader.components.ChapterNavigator
import eu.kanade.presentation.reader.components.ChapterNavigatorType
import eu.kanade.tachiyomi.ui.reader.model.ReaderPage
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
    onPreviousChapter: () -> Unit,
    enabledPrevious: Boolean,
    currentPage: Int,
    pages: List<ReaderPage>,
    onPageIndexChange: (Int) -> Unit,
    onPageIndexChangeFinished: () -> Unit,

    backdrop: GlassBackdrop,
    dockActions: List<DockAction>,
) {
    val totalPages = pages.size
    var draggedPage by remember { mutableStateOf<Int?>(null) }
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
            // Keeps the clock and the battery readable on a white page
            val scrim = Brush.verticalGradient(
                listOf(MaterialTheme.colorScheme.surface.copy(alpha = 0.85f), Color.Transparent),
            )
            Box(modifier = Modifier.background(scrim)) {
                ReaderTopBar(
                    backdrop = backdrop,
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
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                draggedPage?.let { pageNumber ->
                    KuroPagePreview(
                        page = pages.getOrNull(pageNumber - 1),
                        pageNumber = pageNumber,
                        totalPages = totalPages,
                        modifier = Modifier.padding(bottom = 8.dp),
                    )
                }
                KuroReaderDock(
                    actions = dockActions,
                    backdrop = backdrop,
                    modifier = Modifier
                        .windowInsetsPadding(bottomDockInsets)
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    slider = if (chapterNavigatorType.isHorizontal()) {
                        {
                            KuroChapterSlider(
                                value = currentPage,
                                valueRange = 1..totalPages.coerceAtLeast(1),
                                isRtl = chapterNavigatorType == ChapterNavigatorType.HORIZONTAL_RTL,
                                onDrag = { draggedPage = it },
                                onSeek = {
                                    onPageIndexChange(it - 1)
                                    onPageIndexChangeFinished()
                                },
                                onPreviousChapter = onPreviousChapter.takeIf { enabledPrevious },
                                onNextChapter = onNextChapter.takeIf { enabledNext },
                            )
                        }
                    } else {
                        null
                    },
                )
            }
        }
    }
}
