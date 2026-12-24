package eu.kanade.tachiyomi.ui.browse

import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.zacsweers.metrox.viewmodel.metroViewModel
import eu.kanade.presentation.components.AppBar
import eu.kanade.presentation.components.AppBarActions
import eu.kanade.presentation.components.TabbedScreen
import eu.kanade.tachiyomi.ui.browse.extension.ExtensionsViewModel
import eu.kanade.tachiyomi.ui.browse.extension.extensionsTab
import eu.kanade.tachiyomi.ui.browse.migration.sources.migrateSourceTab
import eu.kanade.tachiyomi.ui.browse.source.sourcesTab
import mihon.core.navigation.LocalNavigator
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.components.material.Scaffold
import tachiyomi.presentation.core.i18n.stringResource

@Composable
fun ManageSourcesScreen(showExtensions: Boolean) {
    val navigator = LocalNavigator.current
    val extensionsViewModel = metroViewModel<ExtensionsViewModel>()
    val searchQuery by extensionsViewModel.searchQuery.collectAsStateWithLifecycle()
    val tabs = listOf(
        sourcesTab(showSearchShortcuts = false).copy(titleRes = MR.strings.kuro_manage_sources_yours),
        extensionsTab(extensionsViewModel).copy(titleRes = MR.strings.kuro_manage_sources_add),
    )

    TabbedScreen(
        titleRes = MR.strings.kuro_manage_sources_title,
        tabs = tabs,
        navigateUp = navigator::pop,
        state = rememberPagerState(initialPage = if (showExtensions) 1 else 0) { tabs.size },
        searchQuery = searchQuery,
        onChangeSearchQuery = extensionsViewModel::search,
    )
}

@Composable
fun BrowseMigrateScreen() {
    val navigator = LocalNavigator.current
    val tab = migrateSourceTab()
    val snackbarHostState = remember { SnackbarHostState() }

    Scaffold(
        topBar = { scrollBehavior ->
            AppBar(
                title = stringResource(tab.titleRes),
                navigateUp = navigator::pop,
                actions = { AppBarActions(tab.actions) },
                scrollBehavior = scrollBehavior,
            )
        },
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
    ) { contentPadding ->
        tab.content(contentPadding, snackbarHostState)
    }
}
