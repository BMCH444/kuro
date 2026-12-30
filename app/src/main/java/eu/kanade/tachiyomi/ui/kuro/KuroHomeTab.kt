package eu.kanade.tachiyomi.ui.kuro

import androidx.compose.foundation.lazy.rememberLazyListState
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
import kotlinx.coroutines.launch
import mihon.core.navigation.GlobalSearchRoute
import mihon.core.navigation.HistoryRoute
import mihon.core.navigation.LocalNavigator
import mihon.core.navigation.MangaRoute
import mihon.core.navigation.RecommendationsRoute
import mihon.core.navigation.StatsRoute

@Composable
fun KuroHomeTab() {
    val navigator = LocalNavigator.current
    val resultEventBus = LocalResultEventBus.current
    val context = LocalContext.current
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()

    val viewModel = metroViewModel<KuroHomeViewModel>()
    val state by viewModel.state.collectAsStateWithLifecycle()
    val layoutState by viewModel.layoutState.collectAsStateWithLifecycle()

    var showCustomizeSheet by remember { mutableStateOf(false) }

    KuroHomeScreen(
        state = state,
        listState = listState,
        onClickSearch = { navigator.push(GlobalSearchRoute(searchQuery = "")) },
        onClickGoal = { navigator.push(StatsRoute) },
        onClickManga = { mangaId -> navigator.push(MangaRoute(mangaId)) },
        onClickRead = { item ->
            context.startActivity(ReaderActivity.newIntent(context, item.history.mangaId, item.nextChapter.id))
        },
        onClickViewHistory = { navigator.push(HistoryRoute) },
        onClickViewLibrary = { resultEventBus.sendResult<TabEvent>(TabEvent.Library()) },
        onClickViewRecommendations = { navigator.push(RecommendationsRoute) },
        onClickBrowse = { resultEventBus.sendResult<TabEvent>(TabEvent.Browse()) },
        onClickCustomize = { showCustomizeSheet = true },
    )

    if (showCustomizeSheet) {
        KuroHomeCustomizeSheet(
            sectionOrder = layoutState.sectionOrder,
            hiddenSections = layoutState.hiddenSections,
            onToggleSection = viewModel::toggleSectionVisibility,
            onMoveSection = viewModel::moveSection,
            onResetLayout = viewModel::resetLayout,
            onDismissRequest = { showCustomizeSheet = false },
        )
    }

    LaunchedEffect(state.isLoading) {
        if (!state.isLoading) {
            (context as? MainActivity)?.ready = true
        }
    }

    ResultEffect<Unit>(resultKey = TopLevelRoute.Home.reselectEventKey) {
        if (listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > 0) {
            scope.launch { listState.animateScrollToItem(0) }
        }
    }
}
