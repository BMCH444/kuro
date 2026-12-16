package eu.kanade.tachiyomi.ui.kuro

import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.zacsweers.metrox.viewmodel.metroViewModel
import eu.kanade.presentation.kuro.KuroMoodShelvesContent
import eu.kanade.tachiyomi.ui.reader.ReaderActivity
import kotlinx.coroutines.flow.collectLatest
import mihon.core.navigation.LocalNavigator
import mihon.core.navigation.MangaRoute
import mihon.core.navigation.RouletteRoute
import tachiyomi.core.common.i18n.stringResource
import tachiyomi.i18n.MR

@Composable
fun KuroMoodShelvesScreen() {
    val navigator = LocalNavigator.current
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    val viewModel = metroViewModel<KuroMoodShelvesViewModel>()
    val state by viewModel.state.collectAsStateWithLifecycle()

    KuroMoodShelvesContent(
        state = state,
        snackbarHostState = snackbarHostState,
        onNavigateUp = navigator::pop,
        onSelectMood = viewModel::selectMood,
        onClickManga = { mangaId -> navigator.push(MangaRoute(mangaId)) },
        onClickReadNow = viewModel::openNextChapter,
        onSpinMood = { mood -> navigator.push(RouletteRoute(initialMood = mood.name)) },
    )

    LaunchedEffect(Unit) {
        viewModel.events.collectLatest { event ->
            when (event) {
                is KuroMoodShelvesViewModel.Event.OpenChapter -> {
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
