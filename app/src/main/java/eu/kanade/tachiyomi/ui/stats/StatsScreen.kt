package eu.kanade.tachiyomi.ui.stats

import androidx.compose.foundation.layout.Box
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.zacsweers.metrox.viewmodel.metroViewModel
import eu.kanade.domain.kuro.KuroStatsExportFormat
import eu.kanade.presentation.components.AppBar
import eu.kanade.presentation.components.AppBarActions
import eu.kanade.presentation.components.DropdownMenu
import eu.kanade.presentation.kuro.KuroStatsGoalsSheet
import eu.kanade.presentation.more.stats.StatsScreenContent
import eu.kanade.presentation.more.stats.StatsScreenState
import mihon.core.navigation.LocalNavigator
import mihon.core.navigation.MangaRoute
import mihon.icons.materialsymbols.MaterialSymbols
import mihon.icons.materialsymbols.rounded.Edit
import mihon.icons.materialsymbols.rounded.Share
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
    val showKuroActions = successState?.kuroStatsEnabled == true && successState.kuroStats != null

    var showGoalsSheet by remember { mutableStateOf(false) }
    var showExportMenu by remember { mutableStateOf(false) }

    Scaffold(
        topBar = { scrollBehavior ->
            AppBar(
                title = stringResource(MR.strings.label_stats),
                navigateUp = navigator::pop,
                actions = {
                    if (showKuroActions) {
                        Box {
                            AppBarActions(
                                listOf(
                                    AppBar.Action(
                                        title = stringResource(MR.strings.kuro_stats_edit_goals),
                                        icon = MaterialSymbols.Rounded.Edit,
                                        onClick = { showGoalsSheet = true },
                                    ),
                                    AppBar.Action(
                                        title = stringResource(MR.strings.kuro_stats_export),
                                        icon = MaterialSymbols.Rounded.Share,
                                        onClick = { showExportMenu = true },
                                    ),
                                ),
                            )
                            DropdownMenu(
                                expanded = showExportMenu,
                                onDismissRequest = { showExportMenu = false },
                            ) {
                                DropdownMenuItem(
                                    text = { Text(stringResource(MR.strings.kuro_stats_export_json)) },
                                    onClick = {
                                        showExportMenu = false
                                        viewModel.exportStats(context, KuroStatsExportFormat.JSON)
                                    },
                                )
                                DropdownMenuItem(
                                    text = { Text(stringResource(MR.strings.kuro_stats_export_csv)) },
                                    onClick = {
                                        showExportMenu = false
                                        viewModel.exportStats(context, KuroStatsExportFormat.CSV)
                                    },
                                )
                            }
                        }
                    }
                },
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
