package eu.kanade.tachiyomi.ui.stats

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.zacsweers.metrox.viewmodel.metroViewModel
import eu.kanade.presentation.components.AppBar
import eu.kanade.presentation.kuro.KuroStatsGoalsSheet
import eu.kanade.presentation.more.stats.StatsScreenContent
import eu.kanade.presentation.more.stats.StatsScreenState
import mihon.core.navigation.LocalNavigator
import mihon.core.navigation.MangaRoute
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.components.material.Scaffold
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.screens.LoadingScreen

@Composable
fun StatsScreen() {
    val navigator = LocalNavigator.current
    val context = LocalContext.current

    val viewModel = metroViewModel<StatsViewModel>()
    val state by viewModel.state.collectAsStateWithLifecycle()
    val successState = state as? StatsScreenState.Success

    var showGoalsSheet by remember { mutableStateOf(false) }

    Scaffold(
        topBar = { scrollBehavior ->
            AppBar(
                title = stringResource(MR.strings.kuro_numbers_title),
                navigateUp = navigator::pop,
                scrollBehavior = scrollBehavior,
            )
        },
    ) { paddingValues ->
        if (successState == null) {
            LoadingScreen()
            return@Scaffold
        }

        StatsScreenContent(
            state = successState,
            paddingValues = paddingValues,
            onEditGoals = { showGoalsSheet = true },
            onClickManga = { mangaId -> navigator.push(MangaRoute(mangaId)) },
            onExport = { viewModel.exportStats(context, it) },
        )
    }

    if (showGoalsSheet && successState?.kuroStats != null) {
        KuroStatsGoalsSheet(
            goals = successState.kuroStats.goals,
            onSave = viewModel::updateGoals,
            onDismissRequest = { showGoalsSheet = false },
        )
    }
}
