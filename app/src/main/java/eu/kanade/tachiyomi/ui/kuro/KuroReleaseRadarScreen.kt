package eu.kanade.tachiyomi.ui.kuro

import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.zacsweers.metrox.viewmodel.metroViewModel
import eu.kanade.presentation.kuro.KuroReleaseRadarContent
import kotlinx.coroutines.launch
import mihon.core.navigation.LocalNavigator
import mihon.core.navigation.MangaRoute
import tachiyomi.core.common.i18n.stringResource
import tachiyomi.i18n.MR

@Composable
fun KuroReleaseRadarScreen() {
    val navigator = LocalNavigator.current
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val viewModel = metroViewModel<KuroReleaseRadarViewModel>()
    val state by viewModel.state.collectAsStateWithLifecycle()

    KuroReleaseRadarContent(
        state = state,
        snackbarHostState = snackbarHostState,
        onNavigateUp = navigator::pop,
        onSelectBucket = viewModel::selectBucket,
        onToggleAllStatuses = viewModel::toggleIncludeAllStatuses,
        onRefresh = {
            scope.launch {
                val started = viewModel.refreshNow()
                val msgRes = if (started) {
                    MR.strings.updating_library
                } else {
                    MR.strings.update_already_running
                }
                snackbarHostState.showSnackbar(context.stringResource(msgRes))
            }
        },
        onClickManga = { mangaId ->
            navigator.push(MangaRoute(mangaId))
        },
    )
}
