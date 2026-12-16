package eu.kanade.tachiyomi.ui.kuro

import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation3.runtime.result.LocalResultEventBus
import androidx.navigation3.runtime.result.ResultEffect
import dev.zacsweers.metrox.viewmodel.metroViewModel
import eu.kanade.presentation.kuro.KuroHomeCustomizeSheet
import eu.kanade.presentation.kuro.KuroHomeScreen
import eu.kanade.tachiyomi.ui.home.TabEvent
import eu.kanade.tachiyomi.ui.home.TopLevelRoute
import eu.kanade.tachiyomi.ui.main.MainActivity
import eu.kanade.tachiyomi.ui.reader.ReaderActivity
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import mihon.core.navigation.CategoryRoute
import mihon.core.navigation.DownloadQueueRoute
import mihon.core.navigation.GenreExploreRoute
import mihon.core.navigation.GlobalSearchRoute
import mihon.core.navigation.HistoryRoute
import mihon.core.navigation.LocalNavigator
import mihon.core.navigation.MangaRoute
import mihon.core.navigation.MomentsRoute
import mihon.core.navigation.MoodShelvesRoute
import mihon.core.navigation.RecommendationsRoute
import mihon.core.navigation.ReleaseRadarRoute
import mihon.core.navigation.RouletteRoute
import mihon.core.navigation.StatsRoute
import tachiyomi.core.common.i18n.stringResource
import tachiyomi.i18n.MR

@Composable
fun KuroHomeTab() {
    val navigator = LocalNavigator.current
    val resultEventBus = LocalResultEventBus.current
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()

    val viewModel = metroViewModel<KuroHomeViewModel>()
    val state by viewModel.state.collectAsStateWithLifecycle()
    val layoutState by viewModel.layoutState.collectAsStateWithLifecycle()

    var showCustomizeSheet by remember { mutableStateOf(false) }

    KuroHomeScreen(
        state = state,
        listState = listState,
        snackbarHostState = snackbarHostState,
        onSearchQueryChange = viewModel::updateSearchQuery,
        onGlobalSearch = { query ->
            navigator.push(GlobalSearchRoute(searchQuery = query))
        },
        onSelectGenre = viewModel::setGenreFilter,
        onSelectStatus = viewModel::setStatusFilter,
        onSelectLanguage = viewModel::setLanguageFilter,
        onSelectSource = viewModel::setSourceFilter,
        onClearFilters = viewModel::clearFilters,
        onSelectCategory = viewModel::selectCategory,
        onClickManga = { mangaId ->
            navigator.push(MangaRoute(mangaId))
        },
        onClickResume = viewModel::openNextChapter,
        onClickViewHistory = { navigator.push(HistoryRoute) },
        onClickViewLibrary = { resultEventBus.sendResult<TabEvent>(TabEvent.Library()) },
        onClickViewUpdates = { resultEventBus.sendResult<TabEvent>(TabEvent.Updates) },
        onClickViewDownloads = { navigator.push(DownloadQueueRoute) },
        onClickViewCategories = { navigator.push(CategoryRoute) },
        onClickViewStats = { navigator.push(StatsRoute) },
        onClickViewRecommendations = { navigator.push(RecommendationsRoute) },
        onClickGenreExplorer = { navigator.push(GenreExploreRoute()) },
        onClickReleaseRadar = { navigator.push(ReleaseRadarRoute) },
        onClickMoments = { navigator.push(MomentsRoute) },
        onClickMoodShelves = { navigator.push(MoodShelvesRoute) },
        onClickRoulette = { navigator.push(RouletteRoute()) },
        onToggleRecLike = viewModel::toggleRecommendationLike,
        onToggleRecDislike = viewModel::toggleRecommendationDislike,
        onClickBrowse = { resultEventBus.sendResult<TabEvent>(TabEvent.Browse()) },
        onClickCustomize = { showCustomizeSheet = true },
    )

    if (showCustomizeSheet) {
        KuroHomeCustomizeSheet(
            sectionOrder = layoutState.sectionOrder,
            hiddenSections = layoutState.hiddenSections,
            displayMode = layoutState.displayMode,
            coverSize = layoutState.coverSize,
            onSelectDisplayMode = viewModel::setDisplayMode,
            onSelectCoverSize = viewModel::setCoverSize,
            onToggleSection = viewModel::toggleSectionVisibility,
            onMoveSectionUp = viewModel::moveSectionUp,
            onMoveSectionDown = viewModel::moveSectionDown,
            onResetLayout = viewModel::resetLayout,
            onDismissRequest = { showCustomizeSheet = false },
        )
    }

    LaunchedEffect(state.isLoading) {
        if (!state.isLoading) {
            (context as? MainActivity)?.ready = true
        }
    }

    LaunchedEffect(Unit) {
        viewModel.events.collectLatest { event ->
            when (event) {
                is KuroHomeViewModel.Event.OpenChapter -> {
                    val chapter = event.chapter
                    if (chapter != null) {
                        context.startActivity(
                            ReaderActivity.newIntent(context, chapter.mangaId, chapter.id),
                        )
                    } else {
                        snackbarHostState.showSnackbar(context.stringResource(MR.strings.no_next_chapter))
                    }
                }
            }
        }
    }

    ResultEffect<Unit>(resultKey = TopLevelRoute.Home.reselectEventKey) {
        if (listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > 0) {
            scope.launch { listState.animateScrollToItem(0) }
        }
    }
}
