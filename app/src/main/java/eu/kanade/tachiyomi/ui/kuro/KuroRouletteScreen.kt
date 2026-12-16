package eu.kanade.tachiyomi.ui.kuro

import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.zacsweers.metrox.viewmodel.metroViewModel
import eu.kanade.presentation.kuro.KuroRouletteContent
import eu.kanade.tachiyomi.ui.reader.ReaderActivity
import kotlinx.coroutines.flow.collectLatest
import mihon.core.navigation.LocalNavigator
import mihon.core.navigation.MangaRoute
import tachiyomi.core.common.i18n.stringResource
import tachiyomi.i18n.MR

@Composable
fun KuroRouletteScreen(
    initialMood: String? = null,
) {
    val navigator = LocalNavigator.current
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    val viewModel = metroViewModel<KuroRouletteViewModel>()
    val state by viewModel.state.collectAsStateWithLifecycle()
    var appliedInitial by rememberSaveable(initialMood) { mutableStateOf(false) }

    LaunchedEffect(initialMood) {
        if (!appliedInitial && initialMood != null) {
            appliedInitial = true
            viewModel.applyInitialMood(initialMood)
        }
    }

    KuroRouletteContent(
        state = state,
        snackbarHostState = snackbarHostState,
        onNavigateUp = navigator::pop,
        onToggleOnlyUnread = viewModel::toggleOnlyUnread,
        onToggleExcludeCompleted = viewModel::toggleExcludeCompleted,
        onToggleOnlyUpNext = viewModel::toggleOnlyUpNext,
        onSelectMood = viewModel::selectMood,
        onSelectGenre = viewModel::selectGenre,
        onSpin = viewModel::spin,
        onExcludeAndRespin = viewModel::excludeCurrentAndRespin,
        onClickStartReading = viewModel::openNextChapter,
        onClickOpenManga = { mangaId -> navigator.push(MangaRoute(mangaId)) },
    )

    LaunchedEffect(Unit) {
        viewModel.events.collectLatest { event ->
            when (event) {
                is KuroRouletteViewModel.Event.OpenChapter -> {
                    val ch = event.chapter
                    if (ch != null) {
                        context.startActivity(ReaderActivity.newIntent(context, ch.mangaId, ch.id))
                    } else {
                        snackbarHostState.showSnackbar(context.stringResource(MR.strings.no_next_chapter))
                    }
                }
            }
        }
    }
}
