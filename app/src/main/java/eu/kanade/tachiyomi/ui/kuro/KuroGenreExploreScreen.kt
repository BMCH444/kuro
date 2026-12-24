package eu.kanade.tachiyomi.ui.kuro

import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.zacsweers.metrox.viewmodel.assistedMetroViewModel
import eu.kanade.presentation.kuro.KuroGenreExploreContent
import eu.kanade.tachiyomi.util.system.toast
import mihon.core.navigation.LocalNavigator
import mihon.core.navigation.ManageSourcesRoute
import mihon.core.navigation.MangaRoute
import tachiyomi.core.common.i18n.stringResource
import tachiyomi.i18n.MR

@Composable
fun KuroGenreExploreScreen(
    initialGenre: String? = null,
) {
    val navigator = LocalNavigator.current
    val context = LocalContext.current
    val viewModel = assistedMetroViewModel<KuroGenreExploreViewModel, KuroGenreExploreViewModel.Factory> {
        create(initialGenre = initialGenre)
    }
    val state by viewModel.state.collectAsStateWithLifecycle()

    val closesResultsFirst = initialGenre == null && state.query != null

    BackHandler(enabled = closesResultsFirst, onBack = viewModel::closeResults)

    KuroGenreExploreContent(
        state = state,
        onNavigateUp = { if (closesResultsFirst) viewModel.closeResults() else navigator.pop() },
        onOpenGenre = viewModel::openGenre,
        onOpenSavedSearch = viewModel::openSavedSearch,
        onDeleteSavedSearch = viewModel::deleteSavedSearch,
        onSaveSearch = { name ->
            if (viewModel.saveSearch(name)) {
                context.toast(context.stringResource(MR.strings.kuro_genre_saved_toast, name.trim()))
            }
        },
        onSearch = viewModel::search,
        onSelectSource = viewModel::selectSource,
        onRetrySource = viewModel::retrySource,
        onLookInside = viewModel::lookInside,
        onLoadMore = viewModel::loadMore,
        onClickManga = { navigator.push(MangaRoute(it.id, fromSource = true)) },
        onAddSources = { navigator.push(ManageSourcesRoute(showExtensions = true)) },
    )
}
