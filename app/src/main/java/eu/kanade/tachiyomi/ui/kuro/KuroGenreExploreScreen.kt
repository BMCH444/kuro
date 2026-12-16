package eu.kanade.tachiyomi.ui.kuro

import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.zacsweers.metrox.viewmodel.assistedMetroViewModel
import eu.kanade.presentation.kuro.KuroGenreExploreContent
import kotlinx.coroutines.launch
import mihon.core.navigation.BrowseSourceRoute
import mihon.core.navigation.LocalNavigator
import mihon.core.navigation.MangaRoute
import tachiyomi.core.common.i18n.stringResource
import tachiyomi.i18n.MR

@Composable
fun KuroGenreExploreScreen(
    initialGenre: String? = null,
) {
    val navigator = LocalNavigator.current
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val viewModel = assistedMetroViewModel<KuroGenreExploreViewModel, KuroGenreExploreViewModel.Factory> {
        create(initialGenre = initialGenre)
    }
    val state by viewModel.state.collectAsStateWithLifecycle()

    KuroGenreExploreContent(
        state = state,
        snackbarHostState = snackbarHostState,
        onNavigateUp = navigator::pop,
        onQueryChange = viewModel::updateSearchQuery,
        onToggleGenre = viewModel::toggleGenre,
        onAddCustomGenre = viewModel::addCustomGenre,
        onSelectStatus = viewModel::setStatusFilter,
        onTogglePinnedOnly = viewModel::togglePinnedOnly,
        onToggleViewMode = viewModel::toggleViewMode,
        onClearAll = viewModel::clearAll,
        onExecuteSearch = viewModel::executeSearch,
        onSaveSearch = { name ->
            if (viewModel.saveCurrentSearch(name)) {
                scope.launch {
                    snackbarHostState.showSnackbar(
                        context.stringResource(MR.strings.kuro_genre_saved_toast, name.trim()),
                    )
                }
            }
        },
        onApplySavedSearch = viewModel::applySavedSearch,
        onDeleteSavedSearch = viewModel::deleteSavedSearch,
        onClickManga = { mangaId ->
            navigator.push(MangaRoute(mangaId, fromSource = true))
        },
        onClickOpenSource = { sourceId ->
            navigator.push(BrowseSourceRoute(sourceId, null))
        },
    )
}
