package eu.kanade.tachiyomi.ui.browse

import androidx.activity.compose.BackHandler
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.zacsweers.metrox.viewmodel.metroViewModel
import eu.kanade.presentation.components.AppBar
import eu.kanade.presentation.components.AppBarActions
import eu.kanade.presentation.components.AppBarTitle
import eu.kanade.presentation.components.SearchToolbar
import eu.kanade.tachiyomi.ui.browse.extension.ExtensionsViewModel
import eu.kanade.tachiyomi.ui.browse.extension.extensionsTab
import eu.kanade.tachiyomi.ui.browse.migration.sources.migrateSourceTab
import eu.kanade.tachiyomi.ui.browse.source.sourcesTab
import mihon.core.navigation.LocalNavigator
import tachiyomi.presentation.core.components.material.Scaffold
import tachiyomi.presentation.core.i18n.stringResource

@Composable
fun BrowseExtensionsScreen() {
    val navigator = LocalNavigator.current
    val extensionsViewModel = metroViewModel<ExtensionsViewModel>()
    val searchQuery by extensionsViewModel.searchQuery.collectAsStateWithLifecycle()
    val tab = extensionsTab(extensionsViewModel)
    val snackbarHostState = remember { SnackbarHostState() }

    BackHandler(enabled = searchQuery != null) {
        extensionsViewModel.search(null)
    }

    Scaffold(
        topBar = { scrollBehavior ->
            SearchToolbar(
                titleContent = { AppBarTitle(stringResource(tab.titleRes)) },
                navigateUp = navigator::pop,
                searchEnabled = tab.searchEnabled,
                searchQuery = searchQuery,
                onChangeSearchQuery = extensionsViewModel::search,
                actions = { AppBarActions(tab.actions) },
                scrollBehavior = scrollBehavior,
            )
        },
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
    ) { contentPadding ->
        tab.content(contentPadding, snackbarHostState)
    }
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

@Composable
fun BrowseAllSourcesScreen() {
    val navigator = LocalNavigator.current
    val tab = sourcesTab()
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
