package eu.kanade.tachiyomi.ui.kuro

import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.zacsweers.metrox.viewmodel.metroViewModel
import eu.kanade.presentation.kuro.KuroMomentsContent
import eu.kanade.tachiyomi.ui.reader.ReaderActivity
import kotlinx.coroutines.launch
import mihon.core.navigation.LocalNavigator
import mihon.core.navigation.MangaRoute
import tachiyomi.core.common.i18n.stringResource
import tachiyomi.i18n.MR

@Composable
fun KuroMomentsScreen() {
    val navigator = LocalNavigator.current
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val viewModel = metroViewModel<KuroMomentsViewModel>()
    val state by viewModel.state.collectAsStateWithLifecycle()

    KuroMomentsContent(
        state = state,
        snackbarHostState = snackbarHostState,
        onNavigateUp = navigator::pop,
        onSelectTag = viewModel::selectTag,
        onClickMoment = viewModel::openViewer,
        onDismissViewer = viewModel::closeViewer,
        onEditMoment = viewModel::openEditor,
        onDismissEditor = viewModel::closeEditor,
        onSaveEdit = { id, note, tag ->
            viewModel.updateMoment(id, note, tag)
            scope.launch {
                snackbarHostState.showSnackbar(context.stringResource(MR.strings.kuro_moments_updated_toast))
            }
        },
        onDeleteMoment = { moment ->
            viewModel.deleteMoment(moment.id)
            scope.launch {
                snackbarHostState.showSnackbar(context.stringResource(MR.strings.kuro_moments_deleted_toast))
            }
        },
        onShareMoment = { moment ->
            viewModel.shareMoment(context, moment)
        },
        onOpenManga = { mangaId ->
            viewModel.closeViewer()
            navigator.push(MangaRoute(mangaId))
        },
        onJumpToReader = { moment ->
            viewModel.closeViewer()
            context.startActivity(
                ReaderActivity.newIntent(
                    context = context,
                    mangaId = moment.mangaId,
                    chapterId = moment.chapterId,
                    pageIndex = moment.pageIndex,
                ),
            )
        },
    )
}
