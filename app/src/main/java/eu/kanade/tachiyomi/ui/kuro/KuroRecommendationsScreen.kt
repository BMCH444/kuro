package eu.kanade.tachiyomi.ui.kuro

import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.zacsweers.metrox.viewmodel.metroViewModel
import eu.kanade.presentation.kuro.KuroRecommendationsContent
import kotlinx.coroutines.launch
import mihon.core.navigation.LocalNavigator
import mihon.core.navigation.MangaRoute
import tachiyomi.core.common.i18n.stringResource
import tachiyomi.i18n.MR

@Composable
fun KuroRecommendationsScreen() {
    val navigator = LocalNavigator.current
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    val viewModel = metroViewModel<KuroRecommendationsViewModel>()
    val state by viewModel.state.collectAsStateWithLifecycle()

    KuroRecommendationsContent(
        state = state,
        snackbarHostState = snackbarHostState,
        onNavigateUp = navigator::pop,
        onClickManga = { mangaId ->
            navigator.push(MangaRoute(mangaId))
        },
        onToggleLike = { mangaId ->
            val wasLiked = state.items.firstOrNull { it.manga.id == mangaId }?.isLiked == true
            viewModel.toggleLike(mangaId)
            if (!wasLiked) {
                scope.launch {
                    snackbarHostState.showSnackbar(context.stringResource(MR.strings.kuro_rec_liked_toast))
                }
            }
        },
        onToggleDislike = { mangaId ->
            viewModel.toggleDislike(mangaId)
            scope.launch {
                val res = snackbarHostState.showSnackbar(
                    message = context.stringResource(MR.strings.kuro_rec_disliked_toast),
                    actionLabel = context.stringResource(MR.strings.kuro_rec_undo),
                    duration = SnackbarDuration.Short,
                )
                if (res == SnackbarResult.ActionPerformed) {
                    viewModel.toggleDislike(mangaId)
                }
            }
        },
        onSelectRating = viewModel::setRating,
        onShuffle = viewModel::shuffleRecommendations,
        onDiscoverMore = {
            viewModel.discoverMore { result ->
                scope.launch {
                    val count = result.getOrDefault(0)
                    val msg = if (count > 0) {
                        context.stringResource(MR.strings.kuro_rec_discovered_toast, count)
                    } else {
                        context.stringResource(MR.strings.kuro_rec_discovered_none)
                    }
                    snackbarHostState.showSnackbar(msg)
                }
            }
        },
        onSelectGenre = viewModel::setGenreFilter,
        onSelectStatus = viewModel::setStatusFilter,
        onSelectMinMatch = viewModel::setMinMatchFilter,
        onSelectMinStars = viewModel::setMinStarsFilter,
        onClearFilters = viewModel::clearFilters,
    )
}
