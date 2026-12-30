package eu.kanade.tachiyomi.ui.library

import androidx.activity.compose.BackHandler
import androidx.activity.compose.ReportDrawnWhen
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.util.fastAll
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation3.runtime.result.LocalResultEventBus
import androidx.navigation3.runtime.result.ResultEffect
import dev.zacsweers.metrox.viewmodel.metroViewModel
import eu.kanade.presentation.category.components.ChangeCategoryDialog
import eu.kanade.presentation.kuro.KuroGlassHeaderShape
import eu.kanade.presentation.kuro.glass
import eu.kanade.presentation.kuro.glassSource
import eu.kanade.presentation.kuro.rememberGlassBackdrop
import eu.kanade.presentation.library.DeleteLibraryMangaDialog
import eu.kanade.presentation.library.LibrarySettingsSheet
import eu.kanade.presentation.library.components.LibraryCategoryTabs
import eu.kanade.presentation.library.components.LibraryContent
import eu.kanade.presentation.library.components.LibraryToolbar
import eu.kanade.presentation.manga.components.LibraryBottomActionMenu
import eu.kanade.tachiyomi.data.library.LibraryUpdateWorker
import eu.kanade.tachiyomi.ui.home.ShowBottomNavEvent
import eu.kanade.tachiyomi.ui.home.TabEvent
import eu.kanade.tachiyomi.ui.home.TopLevelRoute
import eu.kanade.tachiyomi.ui.main.MainActivity
import eu.kanade.tachiyomi.ui.reader.ReaderActivity
import eu.kanade.tachiyomi.util.system.workManager
import kotlinx.coroutines.launch
import mihon.app.di.appGraph
import mihon.core.navigation.CategoryRoute
import mihon.core.navigation.GlobalSearchRoute
import mihon.core.navigation.LocalNavigator
import mihon.core.navigation.MangaRoute
import mihon.core.navigation.MigrationConfigRoute
import mihon.core.navigation.UpdatesRoute
import mihon.icons.materialsymbols.MaterialSymbols
import mihon.icons.materialsymbols.rounded.Explore
import tachiyomi.core.common.i18n.stringResource
import tachiyomi.domain.category.model.Category
import tachiyomi.domain.library.model.LibraryManga
import tachiyomi.domain.manga.model.Manga
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.components.material.Scaffold
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.screens.EmptyScreen
import tachiyomi.presentation.core.screens.EmptyScreenAction
import tachiyomi.presentation.core.screens.LoadingScreen
import tachiyomi.presentation.core.util.collectAsState
import tachiyomi.source.local.isLocal

@Composable
fun LibraryTab() {
    val navigator = LocalNavigator.current
    val context = LocalContext.current
    val resultBus = LocalResultEventBus.current
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current

    val viewModel = metroViewModel<LibraryViewModel>()
    val settingsViewModel = metroViewModel<LibrarySettingsViewModel>()
    val state by viewModel.state.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    val upNextQueueStore = remember { context.appGraph.kuroUpNextQueueStore }
    val securityPreferences = remember { context.appGraph.securityPreferences }
    val stealthEnabled by securityPreferences.kuroStealthShelfEnabled.collectAsState()
    val secretShelfManager = remember { context.appGraph.kuroSecretShelfManager }

    val onClickRefresh: suspend (Category?) -> Boolean = { category ->
        val updatesWholeLibrary = category == null || category.isWholeLibrary
        val started = LibraryUpdateWorker.startNow(context.workManager, category.takeIf { !updatesWholeLibrary })
        scope.launch {
            val msgRes = when {
                !started -> MR.strings.update_already_running
                updatesWholeLibrary -> MR.strings.updating_library
                else -> MR.strings.updating_category
            }
            snackbarHostState.showSnackbar(context.stringResource(msgRes))
        }
        started
    }

    val onReadManga: (LibraryManga) -> Unit = {
        scope.launch {
            val chapter = viewModel.getNextUnreadChapter(it.manga)
            if (chapter != null) {
                context.startActivity(ReaderActivity.newIntent(context, chapter.mangaId, chapter.id))
            } else {
                snackbarHostState.showSnackbar(context.stringResource(MR.strings.no_next_chapter))
            }
        }
    }

    val backdrop = rememberGlassBackdrop()
    var isScrolled by remember { mutableStateOf(false) }
    val onClickRandom: () -> Unit = {
        viewModel.closeDialog()
        val randomItem = viewModel.getRandomLibraryItemForCurrentCategory()
        if (randomItem != null) {
            navigator.push(MangaRoute(randomItem.libraryManga.manga.id))
        } else {
            scope.launch {
                snackbarHostState.showSnackbar(context.stringResource(MR.strings.information_no_entries_found))
            }
        }
    }

    Scaffold(
        topBar = {
            val title = state.getToolbarTitle(
                defaultTitle = stringResource(MR.strings.label_library),
                defaultCategoryTitle = stringResource(MR.strings.label_default),
                wholeLibraryTitle = stringResource(MR.strings.kuro_home_all_categories),
                page = state.coercedActiveCategoryIndex,
            )
            Column(
                modifier = if (isScrolled) Modifier.glass(backdrop, KuroGlassHeaderShape) else Modifier,
            ) {
                LibraryToolbar(
                    hasActiveFilters = state.hasActiveFilters,
                    selectedCount = state.selection.size,
                    title = title,
                    contentType = state.libraryData.contentType,
                    onSelectContentType = viewModel::selectContentType,
                    onClickUnselectAll = viewModel::clearSelection,
                    onClickSelectAll = viewModel::selectAll,
                    onClickInvertSelection = viewModel::invertSelection,
                    onClickFilter = viewModel::showSettingsDialog,
                    searchQuery = state.searchQuery,
                    onSearchQueryChange = viewModel::search,
                )
                if (state.displayedCategories.size > 1 &&
                    (state.showCategoryTabs || !state.searchQuery.isNullOrEmpty())
                ) {
                    LibraryCategoryTabs(
                        categories = state.displayedCategories,
                        selectedIndex = state.coercedActiveCategoryIndex,
                        getItemCountForCategory = state::getItemCountForCategory,
                        onSelect = viewModel::updateActiveCategoryIndex,
                    )
                }
            }
        },
        bottomBar = {
            LibraryBottomActionMenu(
                visible = state.selectionMode,
                onChangeCategoryClicked = viewModel::openChangeCategoryDialog,
                onMarkAsReadClicked = { viewModel.markReadSelection(true) },
                onMarkAsUnreadClicked = { viewModel.markReadSelection(false) },
                onDownloadClicked = viewModel::performDownloadAction
                    .takeIf { state.selectedManga.fastAll { !it.isLocal() } },
                onDeleteClicked = viewModel::openDeleteMangaDialog,
                onMigrateClicked = {
                    val selection = state.selection
                    viewModel.clearSelection()
                    navigator.push(MigrationConfigRoute(selection.toList()))
                },
                onAddToUpNextClicked = {
                    val added = upNextQueueStore.addAll(state.selection)
                    viewModel.clearSelection()
                    scope.launch {
                        snackbarHostState.showSnackbar(
                            context.stringResource(MR.strings.kuro_up_next_added_bulk_toast, added),
                        )
                    }
                },
                onHideInSecretShelfClicked = if (stealthEnabled) {
                    {
                        val hidden = secretShelfManager.addSecretMangaIds(state.selection)
                        viewModel.clearSelection()
                        scope.launch {
                            snackbarHostState.showSnackbar(
                                context.stringResource(MR.strings.kuro_stealth_added_bulk_toast, hidden),
                            )
                        }
                    }
                } else {
                    null
                },
            )
        },
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
    ) { contentPadding ->
        when {
            state.isLoading -> {
                LoadingScreen(Modifier.padding(contentPadding))
            }
            state.searchQuery.isNullOrEmpty() && !state.hasActiveFilters && state.isLibraryEmpty -> {
                EmptyScreen(
                    stringRes = MR.strings.information_empty_library,
                    modifier = Modifier.padding(contentPadding),
                    actions = listOf(
                        EmptyScreenAction(
                            stringRes = MR.strings.kuro_tab_discover,
                            icon = MaterialSymbols.Rounded.Explore,
                            onClick = { resultBus.sendResult<TabEvent>(TabEvent.Browse()) },
                        ),
                    ),
                )
            }
            else -> {
                LibraryContent(
                    categories = state.displayedCategories,
                    searchQuery = state.searchQuery,
                    selection = state.selection,
                    contentPadding = contentPadding,
                    currentPage = state.coercedActiveCategoryIndex,
                    hasActiveFilters = state.hasActiveFilters,
                    onChangeCurrentPage = viewModel::updateActiveCategoryIndex,
                    onClickManga = { navigator.push(MangaRoute(it)) },
                    onContinueReadingClicked = onReadManga.takeIf { state.showMangaContinueButton },
                    onToggleSelection = viewModel::toggleSelection,
                    onToggleRangeSelection = { category, manga ->
                        viewModel.toggleRangeSelection(category, manga)
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    },
                    onRefresh = { onClickRefresh(state.activeCategory) },
                    onGlobalSearchClicked = {
                        navigator.push(GlobalSearchRoute(viewModel.state.value.searchQuery ?: ""))
                    },
                    getDisplayMode = { viewModel.getDisplayMode() },
                    getColumnsForOrientation = { viewModel.getColumnsForOrientation(it) },
                    getItemsForCategory = { state.getItemsForCategory(it) },
                    onClickNewChapters = { navigator.push(UpdatesRoute) },
                    onScrolledChange = { isScrolled = it },
                    modifier = Modifier.glassSource(backdrop),
                )
            }
        }
    }

    val onDismissRequest = viewModel::closeDialog
    when (val dialog = state.dialog) {
        LibraryViewModel.Dialog.SettingsSheet -> {
            LibrarySettingsSheet(
                onDismissRequest = onDismissRequest,
                viewModel = settingsViewModel,
                category = state.activeCategory,
                shownCount = state.getItemsForCategoryId(state.activeCategory?.id).size,
                onClickRandom = onClickRandom,
                onClickUpdateAll = {
                    viewModel.closeDialog()
                    scope.launch { val _ = onClickRefresh(null) }
                },
            )
        }
        is LibraryViewModel.Dialog.ChangeCategory -> {
            ChangeCategoryDialog(
                initialSelection = dialog.initialSelection,
                onDismissRequest = onDismissRequest,
                onEditCategories = {
                    viewModel.clearSelection()
                    navigator.push(CategoryRoute)
                },
                onConfirm = { include, exclude ->
                    viewModel.clearSelection()
                    viewModel.setMangaCategories(dialog.manga, include, exclude)
                },
            )
        }
        is LibraryViewModel.Dialog.DeleteManga -> {
            DeleteLibraryMangaDialog(
                containsLocalManga = dialog.manga.any(Manga::isLocal),
                onDismissRequest = onDismissRequest,
                onConfirm = { deleteManga, deleteChapter ->
                    viewModel.removeMangas(dialog.manga, deleteManga, deleteChapter)
                    viewModel.clearSelection()
                },
            )
        }
        null -> {}
    }

    BackHandler(enabled = state.selectionMode || state.searchQuery != null) {
        when {
            state.selectionMode -> viewModel.clearSelection()
            state.searchQuery != null -> viewModel.search(null)
        }
    }

    LaunchedEffect(state.selectionMode, state.dialog) {
        resultBus.sendResult(
            result = ShowBottomNavEvent(!state.selectionMode),
        )
    }

    LaunchedEffect(state.isLoading) {
        if (!state.isLoading) {
            (context as? MainActivity)?.ready = true
        }
    }
    // Lets startup be measured up to the library, not just its loading screen
    ReportDrawnWhen { !state.isLoading }

    ResultEffect<LibrarySearchEvent> {
        viewModel.search(it.query)
    }

    ResultEffect<Unit>(resultKey = TopLevelRoute.Library.reselectEventKey) {
        viewModel.showSettingsDialog()
    }
}

data class LibrarySearchEvent(val query: String)
