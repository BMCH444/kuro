package eu.kanade.presentation.manga

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FabPosition
import androidx.compose.material3.Icon
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.animateFloatingActionButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.fastAll
import androidx.compose.ui.util.fastAny
import androidx.compose.ui.util.fastMap
import eu.kanade.presentation.components.relativeDateText
import eu.kanade.presentation.kuro.KuroMangaRecommendationSection
import eu.kanade.presentation.kuro.KuroMangaStatsCard
import eu.kanade.presentation.kuro.KuroRatingCard
import eu.kanade.presentation.kuro.kuroHeroHeight
import eu.kanade.presentation.manga.components.ChapterDownloadAction
import eu.kanade.presentation.manga.components.ChapterHeader
import eu.kanade.presentation.manga.components.ExpandableMangaDescription
import eu.kanade.presentation.manga.components.KuroChapterFinder
import eu.kanade.presentation.manga.components.KuroChapterRangeRow
import eu.kanade.presentation.manga.components.KuroChaptersFailed
import eu.kanade.presentation.manga.components.KuroMangaHero
import eu.kanade.presentation.manga.components.KuroWorkTab
import eu.kanade.presentation.manga.components.KuroWorkTabRow
import eu.kanade.presentation.manga.components.MangaActionRow
import eu.kanade.presentation.manga.components.MangaBottomActionMenu
import eu.kanade.presentation.manga.components.MangaChapterListItem
import eu.kanade.presentation.manga.components.MangaInfoBox
import eu.kanade.presentation.manga.components.MangaReadLabel
import eu.kanade.presentation.manga.components.MangaToolbar
import eu.kanade.presentation.manga.components.MissingChapterCountListItem
import eu.kanade.presentation.manga.components.kuroChapterRanges
import eu.kanade.presentation.manga.components.kuroSimilarWorks
import eu.kanade.presentation.manga.components.query
import eu.kanade.presentation.util.formatChapterNumber
import eu.kanade.presentation.util.readProgressText
import eu.kanade.tachiyomi.data.coil.ChapterThumbnailImage
import eu.kanade.tachiyomi.data.download.model.Download
import eu.kanade.tachiyomi.ui.manga.ChapterList
import eu.kanade.tachiyomi.ui.manga.MangaViewModel
import eu.kanade.tachiyomi.util.system.copyToClipboard
import kotlinx.coroutines.launch
import mihon.icons.materialsymbols.MaterialSymbols
import mihon.icons.materialsymbols.rounded.EditNote
import tachiyomi.domain.chapter.model.Chapter
import tachiyomi.domain.library.service.LibraryPreferences
import tachiyomi.domain.manga.model.Manga
import tachiyomi.domain.source.model.StubSource
import tachiyomi.domain.source.model.isNovelSource
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.components.TwoPanelBox
import tachiyomi.presentation.core.components.VerticalFastScroller
import tachiyomi.presentation.core.components.material.PullRefresh
import tachiyomi.presentation.core.components.material.Scaffold
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.source.local.isLocal
import kotlin.time.Instant

@Composable
fun MangaScreen(
    state: MangaViewModel.State.Success,
    snackbarHostState: SnackbarHostState,
    nextUpdate: Instant?,
    isTabletUi: Boolean,
    chapterSwipeStartAction: LibraryPreferences.ChapterSwipeAction,
    chapterSwipeEndAction: LibraryPreferences.ChapterSwipeAction,
    navigateUp: () -> Unit,
    onChapterClicked: (Chapter) -> Unit,
    onDownloadChapter: ((List<ChapterList.Item>, ChapterDownloadAction) -> Unit)?,
    downloadProgressProvider: (chapterId: Long) -> Int,
    onAddToLibraryClicked: () -> Unit,
    onWebViewClicked: (() -> Unit)?,
    onWebViewLongClicked: (() -> Unit)?,
    onTrackingClicked: () -> Unit,

    // For tags menu
    onTagSearch: (String) -> Unit,
    onTagGlobalGenreSearch: ((String) -> Unit)? = null,

    onFilterButtonClicked: () -> Unit,
    onRefresh: () -> Unit,
    onContinueReading: () -> Unit,
    onSearch: (query: String, global: Boolean) -> Unit,

    // For cover dialog
    onCoverClicked: () -> Unit,
    onChangeCoverClicked: () -> Unit,

    // For top action menu
    onShareClicked: (() -> Unit)?,
    onDownloadActionClicked: ((DownloadAction) -> Unit)?,
    onEditCategoryClicked: (() -> Unit)?,
    onEditFetchIntervalClicked: (() -> Unit)?,
    onMigrateClicked: (() -> Unit)?,
    onFindOtherVersionClicked: () -> Unit,
    onEditNotesClicked: () -> Unit,
    onSmartDownloadClicked: (() -> Unit)? = null,
    isInUpNext: Boolean = false,
    onToggleUpNext: (() -> Unit)? = null,
    isInSecretShelf: Boolean = false,
    onToggleSecretShelf: (() -> Unit)? = null,
    onSelectKuroRating: (Int) -> Unit = {},
    onToggleKuroLike: () -> Unit = {},
    onToggleKuroDislike: () -> Unit = {},
    onClickSimilarManga: (Long) -> Unit = {},

    // For bottom action menu
    onMultiBookmarkClicked: (List<Chapter>, bookmarked: Boolean) -> Unit,
    onMultiMarkAsReadClicked: (List<Chapter>, markAsRead: Boolean) -> Unit,
    onMarkPreviousAsReadClicked: (Chapter) -> Unit,
    onMultiDeleteClicked: (List<Chapter>) -> Unit,

    // For chapter swipe
    onChapterSwipe: (ChapterList.Item, LibraryPreferences.ChapterSwipeAction) -> Unit,

    // Chapter selection
    onChapterSelected: (ChapterList.Item, Boolean, Boolean) -> Unit,
    onAllChapterSelected: (Boolean) -> Unit,
    onInvertSelection: () -> Unit,
) {
    val context = LocalContext.current
    val onCopyTagToClipboard: (tag: String) -> Unit = {
        if (it.isNotEmpty()) {
            context.copyToClipboard(it, it)
        }
    }

    if (!isTabletUi) {
        MangaScreenSmallImpl(
            state = state,
            snackbarHostState = snackbarHostState,
            nextUpdate = nextUpdate,
            chapterSwipeStartAction = chapterSwipeStartAction,
            chapterSwipeEndAction = chapterSwipeEndAction,
            navigateUp = navigateUp,
            onChapterClicked = onChapterClicked,
            onDownloadChapter = onDownloadChapter,
            downloadProgressProvider = downloadProgressProvider,
            onAddToLibraryClicked = onAddToLibraryClicked,
            onWebViewClicked = onWebViewClicked,
            onWebViewLongClicked = onWebViewLongClicked,
            onTrackingClicked = onTrackingClicked,
            onTagSearch = onTagSearch,
            onTagGlobalGenreSearch = onTagGlobalGenreSearch,
            onCopyTagToClipboard = onCopyTagToClipboard,
            onFilterClicked = onFilterButtonClicked,
            onRefresh = onRefresh,
            onContinueReading = onContinueReading,
            onSearch = onSearch,
            onCoverClicked = onCoverClicked,
            onChangeCoverClicked = onChangeCoverClicked,
            onShareClicked = onShareClicked,
            onDownloadActionClicked = onDownloadActionClicked,
            onEditCategoryClicked = onEditCategoryClicked,
            onEditIntervalClicked = onEditFetchIntervalClicked,
            onMigrateClicked = onMigrateClicked,
            onFindOtherVersionClicked = onFindOtherVersionClicked,
            onEditNotesClicked = onEditNotesClicked,
            onSmartDownloadClicked = onSmartDownloadClicked,
            isInUpNext = isInUpNext,
            onToggleUpNext = onToggleUpNext,
            isInSecretShelf = isInSecretShelf,
            onToggleSecretShelf = onToggleSecretShelf,
            onSelectKuroRating = onSelectKuroRating,
            onToggleKuroLike = onToggleKuroLike,
            onToggleKuroDislike = onToggleKuroDislike,
            onClickSimilarManga = onClickSimilarManga,
            onMultiBookmarkClicked = onMultiBookmarkClicked,
            onMultiMarkAsReadClicked = onMultiMarkAsReadClicked,
            onMarkPreviousAsReadClicked = onMarkPreviousAsReadClicked,
            onMultiDeleteClicked = onMultiDeleteClicked,
            onChapterSwipe = onChapterSwipe,
            onChapterSelected = onChapterSelected,
            onAllChapterSelected = onAllChapterSelected,
            onInvertSelection = onInvertSelection,
        )
    } else {
        MangaScreenLargeImpl(
            state = state,
            snackbarHostState = snackbarHostState,
            chapterSwipeStartAction = chapterSwipeStartAction,
            chapterSwipeEndAction = chapterSwipeEndAction,
            nextUpdate = nextUpdate,
            navigateUp = navigateUp,
            onChapterClicked = onChapterClicked,
            onDownloadChapter = onDownloadChapter,
            downloadProgressProvider = downloadProgressProvider,
            onAddToLibraryClicked = onAddToLibraryClicked,
            onWebViewClicked = onWebViewClicked,
            onWebViewLongClicked = onWebViewLongClicked,
            onTrackingClicked = onTrackingClicked,
            onTagSearch = onTagSearch,
            onTagGlobalGenreSearch = onTagGlobalGenreSearch,
            onCopyTagToClipboard = onCopyTagToClipboard,
            onFilterButtonClicked = onFilterButtonClicked,
            onRefresh = onRefresh,
            onContinueReading = onContinueReading,
            onSearch = onSearch,
            onCoverClicked = onCoverClicked,
            onChangeCoverClicked = onChangeCoverClicked,
            onShareClicked = onShareClicked,
            onDownloadActionClicked = onDownloadActionClicked,
            onEditCategoryClicked = onEditCategoryClicked,
            onEditIntervalClicked = onEditFetchIntervalClicked,
            onMigrateClicked = onMigrateClicked,
            onFindOtherVersionClicked = onFindOtherVersionClicked,
            onEditNotesClicked = onEditNotesClicked,
            onSmartDownloadClicked = onSmartDownloadClicked,
            isInUpNext = isInUpNext,
            onToggleUpNext = onToggleUpNext,
            isInSecretShelf = isInSecretShelf,
            onToggleSecretShelf = onToggleSecretShelf,
            onSelectKuroRating = onSelectKuroRating,
            onToggleKuroLike = onToggleKuroLike,
            onToggleKuroDislike = onToggleKuroDislike,
            onClickSimilarManga = onClickSimilarManga,
            onMultiBookmarkClicked = onMultiBookmarkClicked,
            onMultiMarkAsReadClicked = onMultiMarkAsReadClicked,
            onMarkPreviousAsReadClicked = onMarkPreviousAsReadClicked,
            onMultiDeleteClicked = onMultiDeleteClicked,
            onChapterSwipe = onChapterSwipe,
            onChapterSelected = onChapterSelected,
            onAllChapterSelected = onAllChapterSelected,
            onInvertSelection = onInvertSelection,
        )
    }
}

@Composable
private fun MangaScreenSmallImpl(
    state: MangaViewModel.State.Success,
    snackbarHostState: SnackbarHostState,
    nextUpdate: Instant?,
    chapterSwipeStartAction: LibraryPreferences.ChapterSwipeAction,
    chapterSwipeEndAction: LibraryPreferences.ChapterSwipeAction,
    navigateUp: () -> Unit,
    onChapterClicked: (Chapter) -> Unit,
    onDownloadChapter: ((List<ChapterList.Item>, ChapterDownloadAction) -> Unit)?,
    downloadProgressProvider: (chapterId: Long) -> Int,
    onAddToLibraryClicked: () -> Unit,
    onWebViewClicked: (() -> Unit)?,
    onWebViewLongClicked: (() -> Unit)?,
    onTrackingClicked: () -> Unit,

    // For tags menu
    onTagSearch: (String) -> Unit,
    onTagGlobalGenreSearch: ((String) -> Unit)? = null,
    onCopyTagToClipboard: (tag: String) -> Unit,

    onFilterClicked: () -> Unit,
    onRefresh: () -> Unit,
    onContinueReading: () -> Unit,
    onSearch: (query: String, global: Boolean) -> Unit,

    // For cover dialog
    onCoverClicked: () -> Unit,
    onChangeCoverClicked: () -> Unit,

    // For top action menu
    onShareClicked: (() -> Unit)?,
    onDownloadActionClicked: ((DownloadAction) -> Unit)?,
    onEditCategoryClicked: (() -> Unit)?,
    onEditIntervalClicked: (() -> Unit)?,
    onMigrateClicked: (() -> Unit)?,
    onFindOtherVersionClicked: () -> Unit,
    onEditNotesClicked: () -> Unit,
    onSmartDownloadClicked: (() -> Unit)? = null,
    isInUpNext: Boolean = false,
    onToggleUpNext: (() -> Unit)? = null,
    isInSecretShelf: Boolean = false,
    onToggleSecretShelf: (() -> Unit)? = null,
    onSelectKuroRating: (Int) -> Unit = {},
    onToggleKuroLike: () -> Unit = {},
    onToggleKuroDislike: () -> Unit = {},
    onClickSimilarManga: (Long) -> Unit = {},

    // For bottom action menu
    onMultiBookmarkClicked: (List<Chapter>, bookmarked: Boolean) -> Unit,
    onMultiMarkAsReadClicked: (List<Chapter>, markAsRead: Boolean) -> Unit,
    onMarkPreviousAsReadClicked: (Chapter) -> Unit,
    onMultiDeleteClicked: (List<Chapter>) -> Unit,

    // For chapter swipe
    onChapterSwipe: (ChapterList.Item, LibraryPreferences.ChapterSwipeAction) -> Unit,

    // Chapter selection
    onChapterSelected: (ChapterList.Item, Boolean, Boolean) -> Unit,
    onAllChapterSelected: (Boolean) -> Unit,
    onInvertSelection: () -> Unit,
) {
    val chapterListState = rememberLazyListState()
    val isFirstItemVisible by remember {
        derivedStateOf { chapterListState.firstVisibleItemIndex == 0 }
    }

    var showChapterFinder by rememberSaveable { mutableStateOf(false) }
    if (showChapterFinder) {
        KuroChapterFinder(
            chapters = remember(state.chapters) { state.chapters.map { it.chapter } },
            onClickChapter = {
                showChapterFinder = false
                onChapterClicked(it)
            },
            onDismissRequest = { showChapterFinder = false },
        )
    }
    val (chapters, listItem, isAnySelected) = remember(state) {
        Triple(
            first = state.processedChapters,
            second = state.chapterListItems,
            third = state.isAnySelected,
        )
    }

    BackHandler(enabled = isAnySelected) {
        onAllChapterSelected(false)
    }

    Scaffold(
        topBar = {
            // The hero stays under a clear bar until its title comes close to it
            val clearScrollDistance = with(LocalDensity.current) { (kuroHeroHeight() * 0.4f).roundToPx() }
            val isFirstItemScrolled by remember(clearScrollDistance) {
                derivedStateOf { chapterListState.firstVisibleItemScrollOffset > clearScrollDistance }
            }
            val titleAlpha by animateFloatAsState(
                if (!isFirstItemVisible) 1f else 0f,
                label = "Top Bar Title",
            )
            val backgroundAlpha by animateFloatAsState(
                if (!isFirstItemVisible || isFirstItemScrolled) 1f else 0f,
                label = "Top Bar Background",
            )
            MangaToolbar(
                title = state.manga.title,
                hasFilters = state.filterActive,
                navigateUp = navigateUp,
                onClickChangeCover = onChangeCoverClicked,
                onClickShare = onShareClicked,
                onClickEditCategory = onEditCategoryClicked,
                onClickRefresh = onRefresh,
                onClickMigrate = onMigrateClicked,
                isNovel = isNovelSource(state.manga.source),
                onClickFindOtherVersion = onFindOtherVersionClicked,
                onClickEditNotes = onEditNotesClicked,
                onClickSmartDownload = onSmartDownloadClicked,
                isInUpNext = isInUpNext,
                onToggleUpNext = onToggleUpNext,
                isInSecretShelf = isInSecretShelf,
                onToggleSecretShelf = onToggleSecretShelf,
                onClickTracking = onTrackingClicked,
                onClickWebView = onWebViewClicked,
                onClickInterval = onEditIntervalClicked,
                actionModeCounter = state.selectedChapters.size,
                onCancelActionMode = { onAllChapterSelected(false) },
                onSelectAll = { onAllChapterSelected(true) },
                onInvertSelection = { onInvertSelection() },
                titleAlphaProvider = { titleAlpha },
                backgroundAlphaProvider = { backgroundAlpha },
            )
        },
        bottomBar = {
            SharedMangaBottomActionMenu(
                selected = state.selectedChapters,
                onMultiBookmarkClicked = onMultiBookmarkClicked,
                onMultiMarkAsReadClicked = onMultiMarkAsReadClicked,
                onMarkPreviousAsReadClicked = onMarkPreviousAsReadClicked,
                onDownloadChapter = onDownloadChapter,
                onMultiDeleteClicked = onMultiDeleteClicked,
                fillFraction = 1f,
            )
        },
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        floatingActionButton = {
            MangaReadButton(
                visible = state.hasUnreadChapters && !isAnySelected && !isFirstItemVisible,
                hasReadChapters = state.hasReadChapters,
                nextChapterNumber = state.nextUnreadChapter?.chapterNumber,
                onClick = onContinueReading,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
            )
        },
        floatingActionButtonPosition = FabPosition.Center,
    ) { contentPadding ->
        val topPadding = contentPadding.calculateTopPadding()

        PullRefresh(
            refreshing = state.isRefreshingData,
            onRefresh = onRefresh,
            enabled = !isAnySelected,
            indicatorPadding = PaddingValues(top = topPadding),
        ) {
            val layoutDirection = LocalLayoutDirection.current
            val coroutineScope = rememberCoroutineScope()
            var tab by rememberSaveable { mutableStateOf(KuroWorkTab.CHAPTERS) }
            val density = LocalDensity.current
            val chapterRanges = remember(listItem) { kuroChapterRanges(listItem) }
            val totalChaptersCount = state.chapters.size
            val readChaptersCount = remember(state.chapters) {
                state.chapters.count { it.chapter.read }
            }
            VerticalFastScroller(
                listState = chapterListState,
                topContentPadding = topPadding,
                endContentPadding = contentPadding.calculateEndPadding(layoutDirection),
            ) {
                LazyColumn(
                    modifier = Modifier.fillMaxHeight(),
                    state = chapterListState,
                    contentPadding = PaddingValues(
                        start = contentPadding.calculateStartPadding(layoutDirection),
                        end = contentPadding.calculateEndPadding(layoutDirection),
                        bottom = contentPadding.calculateBottomPadding(),
                    ),
                ) {
                    item(
                        key = MangaScreenItem.INFO_BOX,
                        contentType = MangaScreenItem.INFO_BOX,
                    ) {
                        KuroMangaHero(
                            appBarPadding = topPadding,
                            manga = state.manga,
                            sourceName = state.sourceName,
                            sourceQuery = remember { state.source.query() },
                            isStubSource = remember { state.source is StubSource },
                            readCount = readChaptersCount,
                            totalCount = totalChaptersCount,
                            hasUnreadChapters = state.hasUnreadChapters,
                            nextChapterNumber = state.nextUnreadChapter?.chapterNumber,
                            onContinueReading = onContinueReading,
                            onAddToLibraryClicked = onAddToLibraryClicked,
                            onEditCategory = onEditCategoryClicked,
                            onDownloadActionClicked = onDownloadActionClicked,
                            onCoverClick = onCoverClicked,
                            doSearch = onSearch,
                            scrollOffsetProvider = {
                                chapterListState.firstVisibleItemScrollOffset.toFloat()
                            },
                        )
                    }

                    item(
                        key = MangaScreenItem.DESCRIPTION_WITH_TAG,
                        contentType = MangaScreenItem.DESCRIPTION_WITH_TAG,
                    ) {
                        ExpandableMangaDescription(
                            defaultExpandState = false,
                            description = state.manga.description,
                            tagsProvider = { state.manga.genre },
                            notes = state.manga.notes,
                            onTagSearch = onTagSearch,
                            onTagGlobalGenreSearch = onTagGlobalGenreSearch,
                            onCopyTagToClipboard = onCopyTagToClipboard,
                            onEditNotes = onEditNotesClicked,
                        )
                    }

                    item(
                        key = MangaScreenItem.KURO_TABS,
                        contentType = MangaScreenItem.KURO_TABS,
                    ) {
                        KuroWorkTabRow(selected = tab, onSelect = { tab = it })
                    }

                    when (tab) {
                        KuroWorkTab.CHAPTERS -> {
                            item(
                                key = MangaScreenItem.CHAPTER_HEADER,
                                contentType = MangaScreenItem.CHAPTER_HEADER,
                            ) {
                                ChapterHeader(
                                    enabled = !isAnySelected,
                                    chapterCount = chapters.size,
                                    missingChapterCount = state.missingChapterCount,
                                    isLoading = state.isLoadingChapters,
                                    onClick = onFilterClicked,
                                    onFindClick = { showChapterFinder = true },
                                    hasFilters = state.filterActive,
                                )
                            }

                            kuroChaptersFailed(state, onRefresh, onWebViewClicked)

                            if (chapterRanges.isNotEmpty()) {
                                item(
                                    key = MangaScreenItem.KURO_CHAPTER_RANGES,
                                    contentType = MangaScreenItem.KURO_CHAPTER_RANGES,
                                ) {
                                    KuroChapterRangeRow(
                                        ranges = chapterRanges,
                                        onClick = { range ->
                                            val itemsBeforeChapters =
                                                chapterListState.layoutInfo.totalItemsCount - listItem.size
                                            val appBarHeight = with(density) { topPadding.roundToPx() }
                                            coroutineScope.launch {
                                                chapterListState.scrollToItem(
                                                    index = itemsBeforeChapters + range.index,
                                                    scrollOffset = -appBarHeight,
                                                )
                                            }
                                        },
                                    )
                                }
                            }

                            sharedChapterItems(
                                manga = state.manga,
                                chapters = listItem,
                                isAnyChapterSelected = state.selectedChapters.isNotEmpty(),
                                chapterSwipeStartAction = chapterSwipeStartAction,
                                chapterSwipeEndAction = chapterSwipeEndAction,
                                onChapterClicked = onChapterClicked,
                                onDownloadChapter = onDownloadChapter,
                                downloadProgressProvider = downloadProgressProvider,
                                onChapterSelected = onChapterSelected,
                                onChapterSwipe = onChapterSwipe,
                                thumbnailRatio = state.chapterThumbnailRatio,
                            )
                        }
                        KuroWorkTab.SIMILAR -> kuroSimilarWorks(
                            works = state.kuroRecommendations?.similarManga.orEmpty(),
                            isNovel = isNovelSource(state.manga.source),
                            onClickWork = onClickSimilarManga,
                            onFindOtherVersion = onFindOtherVersionClicked,
                        )
                        KuroWorkTab.READING -> kuroReadingItems(
                            state = state,
                            onSelectRating = onSelectKuroRating,
                            onToggleLike = onToggleKuroLike,
                            onToggleDislike = onToggleKuroDislike,
                            onEditNotes = onEditNotesClicked,
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun MangaScreenLargeImpl(
    state: MangaViewModel.State.Success,
    snackbarHostState: SnackbarHostState,
    nextUpdate: Instant?,
    chapterSwipeStartAction: LibraryPreferences.ChapterSwipeAction,
    chapterSwipeEndAction: LibraryPreferences.ChapterSwipeAction,
    navigateUp: () -> Unit,
    onChapterClicked: (Chapter) -> Unit,
    onDownloadChapter: ((List<ChapterList.Item>, ChapterDownloadAction) -> Unit)?,
    downloadProgressProvider: (chapterId: Long) -> Int,
    onAddToLibraryClicked: () -> Unit,
    onWebViewClicked: (() -> Unit)?,
    onWebViewLongClicked: (() -> Unit)?,
    onTrackingClicked: () -> Unit,

    // For tags menu
    onTagSearch: (String) -> Unit,
    onTagGlobalGenreSearch: ((String) -> Unit)? = null,
    onCopyTagToClipboard: (tag: String) -> Unit,

    onFilterButtonClicked: () -> Unit,
    onRefresh: () -> Unit,
    onContinueReading: () -> Unit,
    onSearch: (query: String, global: Boolean) -> Unit,

    // For cover dialog
    onCoverClicked: () -> Unit,
    onChangeCoverClicked: () -> Unit,

    // For top action menu
    onShareClicked: (() -> Unit)?,
    onDownloadActionClicked: ((DownloadAction) -> Unit)?,
    onEditCategoryClicked: (() -> Unit)?,
    onEditIntervalClicked: (() -> Unit)?,
    onMigrateClicked: (() -> Unit)?,
    onFindOtherVersionClicked: () -> Unit,
    onEditNotesClicked: () -> Unit,
    onSmartDownloadClicked: (() -> Unit)? = null,
    isInUpNext: Boolean = false,
    onToggleUpNext: (() -> Unit)? = null,
    isInSecretShelf: Boolean = false,
    onToggleSecretShelf: (() -> Unit)? = null,
    onSelectKuroRating: (Int) -> Unit = {},
    onToggleKuroLike: () -> Unit = {},
    onToggleKuroDislike: () -> Unit = {},
    onClickSimilarManga: (Long) -> Unit = {},

    // For bottom action menu
    onMultiBookmarkClicked: (List<Chapter>, bookmarked: Boolean) -> Unit,
    onMultiMarkAsReadClicked: (List<Chapter>, markAsRead: Boolean) -> Unit,
    onMarkPreviousAsReadClicked: (Chapter) -> Unit,
    onMultiDeleteClicked: (List<Chapter>) -> Unit,

    // For swipe actions
    onChapterSwipe: (ChapterList.Item, LibraryPreferences.ChapterSwipeAction) -> Unit,

    // Chapter selection
    onChapterSelected: (ChapterList.Item, Boolean, Boolean) -> Unit,
    onAllChapterSelected: (Boolean) -> Unit,
    onInvertSelection: () -> Unit,
) {
    val layoutDirection = LocalLayoutDirection.current
    val density = LocalDensity.current

    var showChapterFinder by rememberSaveable { mutableStateOf(false) }
    if (showChapterFinder) {
        KuroChapterFinder(
            chapters = remember(state.chapters) { state.chapters.map { it.chapter } },
            onClickChapter = {
                showChapterFinder = false
                onChapterClicked(it)
            },
            onDismissRequest = { showChapterFinder = false },
        )
    }
    val (chapters, listItem, isAnySelected) = remember(state) {
        Triple(
            first = state.processedChapters,
            second = state.chapterListItems,
            third = state.isAnySelected,
        )
    }

    val insetPadding = WindowInsets.systemBars.only(WindowInsetsSides.Horizontal).asPaddingValues()
    var topBarHeight by remember { mutableIntStateOf(0) }

    val chapterListState = rememberLazyListState()

    BackHandler(enabled = isAnySelected) {
        onAllChapterSelected(false)
    }

    Scaffold(
        topBar = {
            MangaToolbar(
                modifier = Modifier.onSizeChanged { topBarHeight = it.height },
                title = state.manga.title,
                hasFilters = state.filterActive,
                navigateUp = navigateUp,
                onClickChangeCover = onChangeCoverClicked,
                onClickFilter = onFilterButtonClicked,
                onClickShare = onShareClicked,
                onClickDownload = onDownloadActionClicked,
                onClickEditCategory = onEditCategoryClicked,
                onClickRefresh = onRefresh,
                onClickMigrate = onMigrateClicked,
                isNovel = isNovelSource(state.manga.source),
                onClickFindOtherVersion = onFindOtherVersionClicked,
                onClickEditNotes = onEditNotesClicked,
                onClickSmartDownload = onSmartDownloadClicked,
                isInUpNext = isInUpNext,
                onToggleUpNext = onToggleUpNext,
                isInSecretShelf = isInSecretShelf,
                onToggleSecretShelf = onToggleSecretShelf,
                onCancelActionMode = { onAllChapterSelected(false) },
                actionModeCounter = state.selectedChapters.size,
                onSelectAll = { onAllChapterSelected(true) },
                onInvertSelection = { onInvertSelection() },
                titleAlphaProvider = { 1f },
                backgroundAlphaProvider = { 1f },
            )
        },
        bottomBar = {
            // Aligned by its own modifier: a wrapper would always be laid out, and the scaffold then drops the
            // navigation bar inset under the FAB
            SharedMangaBottomActionMenu(
                selected = state.selectedChapters,
                onMultiBookmarkClicked = onMultiBookmarkClicked,
                onMultiMarkAsReadClicked = onMultiMarkAsReadClicked,
                onMarkPreviousAsReadClicked = onMarkPreviousAsReadClicked,
                onDownloadChapter = onDownloadChapter,
                onMultiDeleteClicked = onMultiDeleteClicked,
                fillFraction = 0.5f,
                modifier = Modifier
                    .fillMaxWidth()
                    .wrapContentWidth(Alignment.End),
            )
        },
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        floatingActionButton = {
            MangaReadButton(
                visible = state.hasUnreadChapters && !isAnySelected,
                hasReadChapters = state.hasReadChapters,
                nextChapterNumber = state.nextUnreadChapter?.chapterNumber,
                onClick = onContinueReading,
            )
        },
    ) { contentPadding ->
        PullRefresh(
            refreshing = state.isRefreshingData,
            onRefresh = onRefresh,
            enabled = !isAnySelected,
            indicatorPadding = PaddingValues(
                start = insetPadding.calculateStartPadding(layoutDirection),
                top = with(density) { topBarHeight.toDp() },
                end = insetPadding.calculateEndPadding(layoutDirection),
            ),
        ) {
            TwoPanelBox(
                modifier = Modifier.padding(
                    start = contentPadding.calculateStartPadding(layoutDirection),
                    end = contentPadding.calculateEndPadding(layoutDirection),
                ),
                startContent = {
                    Column(
                        modifier = Modifier
                            .verticalScroll(rememberScrollState())
                            .padding(bottom = contentPadding.calculateBottomPadding()),
                    ) {
                        MangaInfoBox(
                            isTabletUi = true,
                            appBarPadding = contentPadding.calculateTopPadding(),
                            manga = state.manga,
                            source = remember { state.source },
                            sourceName = state.sourceName,
                            isStubSource = remember { state.source is StubSource },
                            onCoverClick = onCoverClicked,
                            doSearch = onSearch,
                        )
                        MangaActionRow(
                            favorite = state.manga.favorite,
                            trackingCount = state.trackingCount,
                            nextUpdate = nextUpdate,
                            isUserIntervalMode = state.manga.fetchInterval < 0,
                            onAddToLibraryClicked = onAddToLibraryClicked,
                            onWebViewClicked = onWebViewClicked,
                            onWebViewLongClicked = onWebViewLongClicked,
                            onTrackingClicked = onTrackingClicked,
                            onEditIntervalClicked = onEditIntervalClicked,
                            onEditCategory = onEditCategoryClicked,
                        )
                        ExpandableMangaDescription(
                            defaultExpandState = true,
                            description = state.manga.description,
                            tagsProvider = { state.manga.genre },
                            notes = state.manga.notes,
                            onTagSearch = onTagSearch,
                            onTagGlobalGenreSearch = onTagGlobalGenreSearch,
                            onCopyTagToClipboard = onCopyTagToClipboard,
                            onEditNotes = onEditNotesClicked,
                        )
                        state.kuroMangaStats?.let { stats ->
                            KuroMangaStatsCard(stats = stats)
                        }
                        state.kuroRecommendations?.let { rec ->
                            KuroMangaRecommendationSection(
                                userRating = rec.userRating,
                                isLiked = rec.isLiked,
                                isDisliked = rec.isDisliked,
                                similarManga = rec.similarManga,
                                onSelectRating = onSelectKuroRating,
                                onToggleLike = onToggleKuroLike,
                                onToggleDislike = onToggleKuroDislike,
                                onClickSimilarManga = onClickSimilarManga,
                            )
                        }
                    }
                },
                endContent = {
                    VerticalFastScroller(
                        listState = chapterListState,
                        topContentPadding = contentPadding.calculateTopPadding(),
                    ) {
                        LazyColumn(
                            modifier = Modifier.fillMaxHeight(),
                            state = chapterListState,
                            contentPadding = PaddingValues(
                                top = contentPadding.calculateTopPadding(),
                                bottom = contentPadding.calculateBottomPadding(),
                            ),
                        ) {
                            item(
                                key = MangaScreenItem.CHAPTER_HEADER,
                                contentType = MangaScreenItem.CHAPTER_HEADER,
                            ) {
                                ChapterHeader(
                                    enabled = !isAnySelected,
                                    chapterCount = chapters.size,
                                    missingChapterCount = state.missingChapterCount,
                                    isLoading = state.isLoadingChapters,
                                    onClick = onFilterButtonClicked,
                                    onFindClick = { showChapterFinder = true },
                                    hasFilters = state.filterActive,
                                )
                            }

                            kuroChaptersFailed(state, onRefresh, onWebViewClicked)

                            sharedChapterItems(
                                manga = state.manga,
                                chapters = listItem,
                                isAnyChapterSelected = state.selectedChapters.isNotEmpty(),
                                chapterSwipeStartAction = chapterSwipeStartAction,
                                chapterSwipeEndAction = chapterSwipeEndAction,
                                onChapterClicked = onChapterClicked,
                                onDownloadChapter = onDownloadChapter,
                                downloadProgressProvider = downloadProgressProvider,
                                onChapterSelected = onChapterSelected,
                                onChapterSwipe = onChapterSwipe,
                                thumbnailRatio = state.chapterThumbnailRatio,
                            )
                        }
                    }
                },
            )
        }
    }
}

@Composable
private fun SharedMangaBottomActionMenu(
    selected: List<ChapterList.Item>,
    onMultiBookmarkClicked: (List<Chapter>, bookmarked: Boolean) -> Unit,
    onMultiMarkAsReadClicked: (List<Chapter>, markAsRead: Boolean) -> Unit,
    onMarkPreviousAsReadClicked: (Chapter) -> Unit,
    onDownloadChapter: ((List<ChapterList.Item>, ChapterDownloadAction) -> Unit)?,
    onMultiDeleteClicked: (List<Chapter>) -> Unit,
    fillFraction: Float,
    modifier: Modifier = Modifier,
) {
    MangaBottomActionMenu(
        visible = selected.isNotEmpty(),
        modifier = modifier.fillMaxWidth(fillFraction),
        onBookmarkClicked = {
            onMultiBookmarkClicked.invoke(selected.fastMap { it.chapter }, true)
        }.takeIf { selected.fastAny { !it.chapter.bookmark } },
        onRemoveBookmarkClicked = {
            onMultiBookmarkClicked.invoke(selected.fastMap { it.chapter }, false)
        }.takeIf { selected.fastAll { it.chapter.bookmark } },
        onMarkAsReadClicked = {
            onMultiMarkAsReadClicked(selected.fastMap { it.chapter }, true)
        }.takeIf { selected.fastAny { !it.chapter.read } },
        onMarkAsUnreadClicked = {
            onMultiMarkAsReadClicked(selected.fastMap { it.chapter }, false)
        }.takeIf { selected.fastAny { it.chapter.read || it.chapter.lastPageRead > 0 } },
        onMarkPreviousAsReadClicked = {
            onMarkPreviousAsReadClicked(selected[0].chapter)
        }.takeIf { selected.size == 1 },
        onDownloadClicked = {
            onDownloadChapter!!(selected.toList(), ChapterDownloadAction.START)
        }.takeIf {
            onDownloadChapter != null && selected.fastAny { it.downloadState != Download.State.DOWNLOADED }
        },
        onDeleteClicked = {
            onMultiDeleteClicked(selected.fastMap { it.chapter })
        }.takeIf {
            selected.fastAny { it.downloadState == Download.State.DOWNLOADED }
        },
    )
}

@Composable
private fun MangaReadButton(
    visible: Boolean,
    hasReadChapters: Boolean,
    nextChapterNumber: Double?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Button(
        onClick = onClick,
        elevation = ButtonDefaults.elevatedButtonElevation(),
        modifier = modifier
            .animateFloatingActionButton(
                visible = visible,
                alignment = Alignment.BottomCenter,
            )
            .heightIn(min = 52.dp),
    ) {
        MangaReadLabel(hasReadChapters = hasReadChapters, nextChapterNumber = nextChapterNumber)
    }
}

private fun LazyListScope.kuroReadingItems(
    state: MangaViewModel.State.Success,
    onSelectRating: (Int) -> Unit,
    onToggleLike: () -> Unit,
    onToggleDislike: () -> Unit,
    onEditNotes: () -> Unit,
) {
    item(
        key = MangaScreenItem.KURO_READING,
        contentType = MangaScreenItem.KURO_READING,
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            state.kuroMangaStats?.let { stats ->
                KuroMangaStatsCard(stats = stats)
            }
            state.kuroRecommendations?.let { recommendations ->
                KuroRatingCard(
                    userRating = recommendations.userRating,
                    isLiked = recommendations.isLiked,
                    isDisliked = recommendations.isDisliked,
                    onSelectRating = onSelectRating,
                    onToggleLike = onToggleLike,
                    onToggleDislike = onToggleDislike,
                    modifier = Modifier.padding(horizontal = 16.dp),
                )
            }
            TextButton(
                onClick = onEditNotes,
                modifier = Modifier.padding(horizontal = 8.dp),
            ) {
                Icon(imageVector = MaterialSymbols.Rounded.EditNote, contentDescription = null)
                Text(
                    text = stringResource(MR.strings.action_notes),
                    modifier = Modifier.padding(start = 8.dp),
                )
            }
        }
    }
}

private fun LazyListScope.kuroChaptersFailed(
    state: MangaViewModel.State.Success,
    onRetry: () -> Unit,
    onOpenWebView: (() -> Unit)?,
) {
    val error = state.refreshError ?: return
    if (state.chapters.isNotEmpty()) return
    item(
        key = MangaScreenItem.KURO_CHAPTERS_FAILED,
        contentType = MangaScreenItem.KURO_CHAPTERS_FAILED,
    ) {
        KuroChaptersFailed(error, onRetry, onOpenWebView)
    }
}

private fun LazyListScope.sharedChapterItems(
    manga: Manga,
    chapters: List<ChapterList>,
    isAnyChapterSelected: Boolean,
    chapterSwipeStartAction: LibraryPreferences.ChapterSwipeAction,
    chapterSwipeEndAction: LibraryPreferences.ChapterSwipeAction,
    onChapterClicked: (Chapter) -> Unit,
    onDownloadChapter: ((List<ChapterList.Item>, ChapterDownloadAction) -> Unit)?,
    downloadProgressProvider: (chapterId: Long) -> Int,
    onChapterSelected: (ChapterList.Item, Boolean, Boolean) -> Unit,
    onChapterSwipe: (ChapterList.Item, LibraryPreferences.ChapterSwipeAction) -> Unit,
    thumbnailRatio: Float,
) {
    items(
        items = chapters,
        key = { item ->
            when (item) {
                is ChapterList.MissingCount -> "missing-count-${item.id}"
                is ChapterList.Item -> "chapter-${item.id}"
            }
        },
        contentType = { MangaScreenItem.CHAPTER },
    ) { item ->
        val haptic = LocalHapticFeedback.current

        when (item) {
            is ChapterList.MissingCount -> {
                MissingChapterCountListItem(count = item.count)
            }
            is ChapterList.Item -> {
                MangaChapterListItem(
                    title = if (manga.displayMode == Manga.CHAPTER_DISPLAY_NUMBER) {
                        stringResource(
                            MR.strings.display_mode_chapter,
                            formatChapterNumber(item.chapter.chapterNumber),
                        )
                    } else {
                        item.chapter.name
                    },
                    date = relativeDateText(item.chapter.dateUpload),
                    readProgress = readProgressText(manga.source, item.chapter.read, item.chapter.lastPageRead),
                    scanlator = item.chapter.scanlator.takeIf { !it.isNullOrBlank() },
                    thumbnail = if (manga.showChapterThumbnail) {
                        item.chapter.thumbnail?.let { ChapterThumbnailImage(manga.source, it.url) }
                    } else {
                        null
                    },
                    thumbnailRatio = thumbnailRatio,
                    read = item.chapter.read,
                    bookmark = item.chapter.bookmark,
                    selected = item.selected,
                    downloadIndicatorEnabled = !isAnyChapterSelected && !manga.isLocal(),
                    downloadStateProvider = { item.downloadState },
                    downloadProgressProvider = { downloadProgressProvider(item.id) },
                    chapterSwipeStartAction = chapterSwipeStartAction,
                    chapterSwipeEndAction = chapterSwipeEndAction,
                    onLongClick = {
                        onChapterSelected(item, !item.selected, true)
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    },
                    onClick = {
                        onChapterItemClick(
                            chapterItem = item,
                            isAnyChapterSelected = isAnyChapterSelected,
                            onToggleSelection = { onChapterSelected(item, !item.selected, false) },
                            onChapterClicked = onChapterClicked,
                        )
                    },
                    onDownloadClick = if (onDownloadChapter != null) {
                        { onDownloadChapter(listOf(item), it) }
                    } else {
                        null
                    },
                    onChapterSwipe = {
                        onChapterSwipe(item, it)
                    },
                )
            }
        }
    }
}

private fun onChapterItemClick(
    chapterItem: ChapterList.Item,
    isAnyChapterSelected: Boolean,
    onToggleSelection: (Boolean) -> Unit,
    onChapterClicked: (Chapter) -> Unit,
) {
    when {
        chapterItem.selected -> onToggleSelection(false)
        isAnyChapterSelected -> onToggleSelection(true)
        else -> onChapterClicked(chapterItem.chapter)
    }
}
