package eu.kanade.tachiyomi.ui.kuro

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.zacsweers.metrox.viewmodel.assistedMetroViewModel
import eu.kanade.presentation.kuro.KuroGenreExploreContent
import mihon.core.navigation.BrowseSourceRoute
import mihon.core.navigation.LocalNavigator
import mihon.core.navigation.MangaRoute

@Composable
fun KuroGenreExploreScreen(
    initialGenre: String? = null,
) {
    val navigator = LocalNavigator.current
    val viewModel = assistedMetroViewModel<KuroGenreExploreViewModel, KuroGenreExploreViewModel.Factory> {
        create(initialGenre = initialGenre)
    }
    val state by viewModel.state.collectAsStateWithLifecycle()

    KuroGenreExploreContent(
        state = state,
        onNavigateUp = navigator::pop,
        onQueryChange = viewModel::updateSearchQuery,
        onToggleGenre = viewModel::toggleGenre,
        onAddCustomGenre = viewModel::addCustomGenre,
        onSelectStatus = viewModel::setStatusFilter,
        onTogglePinnedOnly = viewModel::togglePinnedOnly,
        onToggleViewMode = viewModel::toggleViewMode,
        onClearAll = viewModel::clearAll,
        onExecuteSearch = viewModel::executeSearch,
        onClickManga = { mangaId ->
            navigator.push(MangaRoute(mangaId, fromSource = true))
        },
        onClickOpenSource = { sourceId ->
            navigator.push(BrowseSourceRoute(sourceId, null))
        },
    )
}
