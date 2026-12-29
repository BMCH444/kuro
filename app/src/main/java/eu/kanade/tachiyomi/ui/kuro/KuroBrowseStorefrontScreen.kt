package eu.kanade.tachiyomi.ui.kuro

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalHapticFeedback
import dev.zacsweers.metrox.viewmodel.metroViewModel
import eu.kanade.domain.kuro.KuroContentType
import eu.kanade.presentation.browse.components.RemoveMangaDialog
import eu.kanade.presentation.category.components.ChangeCategoryDialog
import eu.kanade.presentation.kuro.KuroBrowseStorefrontContent
import eu.kanade.presentation.manga.DuplicateMangaDialog
import eu.kanade.tachiyomi.ui.browse.source.browse.SourceFilterDialog
import mihon.core.navigation.BrowseMigrateRoute
import mihon.core.navigation.BrowseSourceRoute
import mihon.core.navigation.CategoryRoute
import mihon.core.navigation.GenreExploreRoute
import mihon.core.navigation.LocalNavigator
import mihon.core.navigation.ManageSourcesRoute
import mihon.core.navigation.MangaRoute
import mihon.core.navigation.NovelPluginsRoute
import mihon.core.navigation.SourcePreferencesRoute
import mihon.core.navigation.WebViewRoute
import mihon.feature.migration.dialog.MigrateMangaDialog

@Composable
fun KuroBrowseStorefrontScreen(
    focusSearchTrigger: Int,
) {
    val navigator = LocalNavigator.current
    val haptic = LocalHapticFeedback.current
    val viewModel = metroViewModel<KuroBrowseStorefrontViewModel>()
    val state by viewModel.state.collectAsState()
    val orientation = LocalConfiguration.current.orientation

    fun openSources(showExtensions: Boolean) {
        navigator.push(
            when (state.contentType) {
                KuroContentType.COMICS -> ManageSourcesRoute(showExtensions)
                KuroContentType.NOVELS -> NovelPluginsRoute
            },
        )
    }

    KuroBrowseStorefrontContent(
        state = state,
        columns = viewModel.getColumnsPreference(orientation),
        skeletonColumnCount = viewModel.getColumnCount(orientation),
        focusSearchTrigger = focusSearchTrigger,
        observeManga = { manga -> viewModel.observeManga(manga) },
        onSelectContentType = viewModel::selectContentType,
        onOpenSwitcher = viewModel::openSwitcher,
        onSelectSwitcherTab = viewModel::setSwitcherTab,
        onCloseSwitcher = viewModel::closeSwitcher,
        onSelectPrimarySource = viewModel::selectPrimarySource,
        onMovePriority = viewModel::moveSourcePriority,
        onResetPriority = viewModel::resetPriorityOrder,
        onTogglePin = viewModel::toggleSourcePin,
        onSelectFeedMode = viewModel::selectFeedMode,
        onRefreshPrimary = viewModel::refreshPrimarySource,
        onRetryFeed = viewModel::retryActiveFeed,
        onLoadMore = viewModel::loadMore,
        onOpenFilterSheet = viewModel::openFilterSheet,
        onToggleDisplayMode = viewModel::toggleDisplayMode,
        onSearchQueryChange = viewModel::updateSearchQuery,
        onActivateSearch = viewModel::activateSearch,
        onExecuteSearch = { viewModel.executeSearch() },
        onExitSearch = viewModel::exitSearch,
        onSelectSearchScope = viewModel::setSearchScope,
        onToggleOnlyWithResults = viewModel::toggleOnlyWithResults,
        onOpenGenres = { navigator.push(GenreExploreRoute(initialGenre = it)) },
        onOpenExtensions = { openSources(true) },
        onUpdateExtensions = viewModel::updateExtensions,
        onOpenMigrate = { navigator.push(BrowseMigrateRoute) },
        onOpenAllSources = { openSources(false) },
        onOpenWebView = {
            val primary = state.primarySource
            val url = state.primaryHomeUrl
            if (primary != null && url != null) {
                navigator.push(
                    WebViewRoute(
                        url = url,
                        initialTitle = primary.name,
                        sourceId = primary.id,
                    ),
                )
            }
        },
        onOpenSourceSettings = {
            state.primarySource?.let { primary ->
                navigator.push(SourcePreferencesRoute(primary.id))
            }
        },
        onClickManga = { manga -> navigator.push(MangaRoute(manga.id, true)) },
        onLongClickManga = { manga ->
            viewModel.onMangaLongClick(manga) {
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
            }
        },
        onOpenSource = { sourceId, query ->
            navigator.push(BrowseSourceRoute(sourceId, query))
        },
    )

    val onDismissDialog = { viewModel.setDialog(null) }
    when (val dialog = state.dialog) {
        KuroStorefrontDialog.Filter -> {
            SourceFilterDialog(
                onDismissRequest = onDismissDialog,
                filters = state.filters,
                onReset = viewModel::resetFilters,
                onFilter = viewModel::applyFilters,
                onUpdate = viewModel::updateFilters,
            )
        }
        is KuroStorefrontDialog.AddDuplicateManga -> {
            DuplicateMangaDialog(
                duplicates = dialog.duplicates,
                onDismissRequest = onDismissDialog,
                onConfirm = { viewModel.addFavorite(dialog.manga) },
                onOpenManga = { navigator.push(MangaRoute(it.id)) },
                onMigrate = {
                    viewModel.setDialog(KuroStorefrontDialog.Migrate(dialog.manga, it))
                },
            )
        }
        is KuroStorefrontDialog.Migrate -> {
            MigrateMangaDialog(
                current = dialog.current,
                target = dialog.target,
                onClickTitle = { navigator.push(MangaRoute(dialog.current.id)) },
                onDismissRequest = onDismissDialog,
            )
        }
        is KuroStorefrontDialog.RemoveManga -> {
            RemoveMangaDialog(
                onDismissRequest = onDismissDialog,
                onConfirm = { viewModel.changeMangaFavorite(dialog.manga) },
                mangaToRemove = dialog.manga,
            )
        }
        is KuroStorefrontDialog.ChangeMangaCategory -> {
            ChangeCategoryDialog(
                initialSelection = dialog.initialSelection,
                onDismissRequest = onDismissDialog,
                onEditCategories = { navigator.push(CategoryRoute) },
                onConfirm = { include, _ ->
                    viewModel.changeMangaFavorite(dialog.manga)
                    viewModel.moveMangaToCategories(dialog.manga, include)
                },
            )
        }
        null -> Unit
    }
}
