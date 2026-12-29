package eu.kanade.presentation.kuro

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AssistChip
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.transformations
import eu.kanade.domain.kuro.KuroContentType
import eu.kanade.domain.kuro.KuroSourcePriorityEngine
import eu.kanade.presentation.browse.components.InLibraryBadge
import eu.kanade.presentation.components.AdaptiveSheet
import eu.kanade.presentation.components.DropdownMenu
import eu.kanade.presentation.library.components.CommonMangaItemDefaults
import eu.kanade.presentation.library.components.MangaComfortableGridItem
import eu.kanade.presentation.library.components.MangaListItem
import eu.kanade.presentation.manga.components.MangaCover
import eu.kanade.tachiyomi.R
import eu.kanade.tachiyomi.data.coil.InstalledSourceIcon
import eu.kanade.tachiyomi.data.coil.TrimTransparentEdgesTransformation
import eu.kanade.tachiyomi.ui.kuro.KuroBrowseSearchScope
import eu.kanade.tachiyomi.ui.kuro.KuroBrowseStorefrontState
import eu.kanade.tachiyomi.ui.kuro.KuroFeedError
import eu.kanade.tachiyomi.ui.kuro.KuroPrioritySearchEntry
import eu.kanade.tachiyomi.ui.kuro.KuroPrioritySearchStatus
import eu.kanade.tachiyomi.ui.kuro.KuroStorefrontFeedMode
import eu.kanade.tachiyomi.ui.kuro.KuroSwitcherTab
import eu.kanade.tachiyomi.util.system.LocaleHelper
import mihon.icons.materialsymbols.MaterialSymbols
import mihon.icons.materialsymbols.automirroredrounded.ArrowBack
import mihon.icons.materialsymbols.automirroredrounded.ArrowForward
import mihon.icons.materialsymbols.rounded.Check
import mihon.icons.materialsymbols.rounded.Close
import mihon.icons.materialsymbols.rounded.Download
import mihon.icons.materialsymbols.rounded.FilterList
import mihon.icons.materialsymbols.rounded.Keep
import mihon.icons.materialsymbols.rounded.KeyboardArrowDown
import mihon.icons.materialsymbols.rounded.KeyboardArrowUp
import mihon.icons.materialsymbols.rounded.MoreVert
import mihon.icons.materialsymbols.rounded.Search
import mihon.icons.materialsymbols.rounded.TravelExplore
import mihon.icons.materialsymbols.roundedfilled.Keep
import tachiyomi.domain.library.model.LibraryDisplayMode
import tachiyomi.domain.manga.model.Manga
import tachiyomi.domain.manga.model.asMangaCover
import tachiyomi.domain.source.model.Pin
import tachiyomi.domain.source.model.Source
import tachiyomi.domain.source.model.isNovelSource
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.components.material.Scaffold
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.source.local.isLocal

@Composable
fun KuroBrowseStorefrontContent(
    state: KuroBrowseStorefrontState,
    columns: GridCells,
    skeletonColumnCount: Int,
    focusSearchTrigger: Int,
    observeManga: @Composable (Manga) -> State<Manga>,
    onSelectContentType: (KuroContentType) -> Unit,
    onOpenSwitcher: (KuroSwitcherTab) -> Unit,
    onSelectSwitcherTab: (KuroSwitcherTab) -> Unit,
    onCloseSwitcher: () -> Unit,
    onSelectPrimarySource: (Long) -> Unit,
    onMovePriority: (Long, Int) -> Unit,
    onResetPriority: () -> Unit,
    onTogglePin: (Source) -> Unit,
    onSelectFeedMode: (KuroStorefrontFeedMode) -> Unit,
    onRefreshPrimary: () -> Unit,
    onRetryFeed: () -> Unit,
    onLoadMore: () -> Unit,
    onOpenFilterSheet: () -> Unit,
    onToggleDisplayMode: () -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onActivateSearch: () -> Unit,
    onExecuteSearch: () -> Unit,
    onExitSearch: () -> Unit,
    onSelectSearchScope: (KuroBrowseSearchScope) -> Unit,
    onToggleOnlyWithResults: () -> Unit,
    onOpenGenres: (String?) -> Unit,
    onOpenExtensions: () -> Unit,
    onUpdateExtensions: () -> Unit,
    onOpenMigrate: () -> Unit,
    onOpenAllSources: () -> Unit,
    onOpenWebView: () -> Unit,
    onOpenSourceSettings: () -> Unit,
    onClickManga: (Manga) -> Unit,
    onLongClickManga: (Manga) -> Unit,
    onOpenSource: (sourceId: Long, query: String?) -> Unit,
) {
    val searchFocusRequester = remember { FocusRequester() }
    val focusManager = LocalFocusManager.current

    LaunchedEffect(focusSearchTrigger) {
        if (focusSearchTrigger > 0) {
            onActivateSearch()
            runCatching { searchFocusRequester.requestFocus() }
        }
    }

    BackHandler(enabled = state.isSearchActive) {
        focusManager.clearFocus()
        onExitSearch()
    }

    Scaffold(
        topBar = {
            KuroBrowseStorefrontHeader(
                state = state,
                focusRequester = searchFocusRequester,
                onSelectContentType = onSelectContentType,
                onOpenPriority = { onOpenSwitcher(KuroSwitcherTab.PRIORITY) },
                onOpenMigrate = onOpenMigrate,
                onOpenWebView = onOpenWebView,
                onOpenSourceSettings = onOpenSourceSettings,
                onRefreshPrimary = onRefreshPrimary,
                onSearchQueryChange = onSearchQueryChange,
                onActivateSearch = onActivateSearch,
                onExecuteSearch = onExecuteSearch,
                onExitSearch = onExitSearch,
            )
        },
    ) { contentPadding ->
        if (state.isSearchActive) {
            KuroPrioritySearchResultsView(
                state = state,
                contentPadding = contentPadding,
                observeManga = observeManga,
                onSelectScope = onSelectSearchScope,
                onToggleOnlyWithResults = onToggleOnlyWithResults,
                onEditPriority = { onOpenSwitcher(KuroSwitcherTab.PRIORITY) },
                onClickManga = onClickManga,
                onLongClickManga = onLongClickManga,
                onOpenSource = { sourceId ->
                    onOpenSource(sourceId, state.searchQuery.trim().ifEmpty { null })
                },
            )
        } else {
            KuroStorefrontFeedView(
                state = state,
                columns = columns,
                skeletonColumnCount = skeletonColumnCount,
                contentPadding = contentPadding,
                observeManga = observeManga,
                onOpenExtensions = onOpenExtensions,
                onUpdateExtensions = onUpdateExtensions,
                onManageSources = onOpenAllSources,
                onSelectSource = onSelectPrimarySource,
                onOpenGenres = onOpenGenres,
                onOpenWebView = onOpenWebView,
                onSelectFeedMode = onSelectFeedMode,
                onRetryFeed = onRetryFeed,
                onLoadMore = onLoadMore,
                onOpenFilterSheet = onOpenFilterSheet,
                onToggleDisplayMode = onToggleDisplayMode,
                onClickManga = onClickManga,
                onLongClickManga = onLongClickManga,
            )
        }
    }

    if (state.switcherOpen) {
        KuroSourceSwitcherSheet(
            state = state,
            onSelectTab = onSelectSwitcherTab,
            onClose = onCloseSwitcher,
            onSelectPrimary = onSelectPrimarySource,
            onMovePriority = onMovePriority,
            onResetPriority = onResetPriority,
            onTogglePin = onTogglePin,
            onOpenExtensions = {
                onCloseSwitcher()
                onOpenExtensions()
            },
            onOpenAllSources = {
                onCloseSwitcher()
                onOpenAllSources()
            },
        )
    }
}

@Composable
private fun KuroBrowseStorefrontHeader(
    state: KuroBrowseStorefrontState,
    focusRequester: FocusRequester,
    onSelectContentType: (KuroContentType) -> Unit,
    onOpenPriority: () -> Unit,
    onOpenMigrate: () -> Unit,
    onOpenWebView: () -> Unit,
    onOpenSourceSettings: () -> Unit,
    onRefreshPrimary: () -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onActivateSearch: () -> Unit,
    onExecuteSearch: () -> Unit,
    onExitSearch: () -> Unit,
) {
    var menuExpanded by remember { mutableStateOf(false) }
    val keyboardController = LocalSoftwareKeyboardController.current
    val focusManager = LocalFocusManager.current
    val primarySource = state.primarySource

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surface)
            .windowInsetsPadding(TopAppBarDefaults.windowInsets)
            .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = stringResource(MR.strings.kuro_tab_discover),
                style = MaterialTheme.typography.headlineLarge,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(horizontal = 4.dp),
            )
            Box {
                IconButton(onClick = { menuExpanded = true }) {
                    Icon(
                        imageVector = MaterialSymbols.Rounded.MoreVert,
                        contentDescription = stringResource(MR.strings.action_menu_overflow_description),
                    )
                }
                DropdownMenu(
                    expanded = menuExpanded,
                    onDismissRequest = { menuExpanded = false },
                ) {
                    DropdownMenuItem(
                        text = { Text(stringResource(MR.strings.kuro_browse_search_priority)) },
                        onClick = {
                            menuExpanded = false
                            onOpenPriority()
                        },
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(MR.strings.label_migration)) },
                        onClick = {
                            menuExpanded = false
                            onOpenMigrate()
                        },
                    )
                    if (state.primaryHomeUrl != null) {
                        DropdownMenuItem(
                            text = { Text(stringResource(MR.strings.action_open_in_web_view)) },
                            onClick = {
                                menuExpanded = false
                                onOpenWebView()
                            },
                        )
                    }
                    if (state.isPrimaryConfigurable) {
                        DropdownMenuItem(
                            text = { Text(stringResource(MR.strings.action_settings)) },
                            onClick = {
                                menuExpanded = false
                                onOpenSourceSettings()
                            },
                        )
                    }
                    if (primarySource != null) {
                        DropdownMenuItem(
                            text = { Text(stringResource(MR.strings.action_retry)) },
                            onClick = {
                                menuExpanded = false
                                onRefreshPrimary()
                            },
                        )
                    }
                }
            }
        }

        KuroContentTypeSwitch(
            selected = state.contentType,
            onSelect = onSelectContentType,
        )

        val borderBrush = rememberKuroGlassBorderBrush(highlighted = state.isSearchActive)
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(18.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            border = BorderStroke(1.dp, borderBrush),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (state.isSearchActive) {
                    Icon(
                        imageVector = MaterialSymbols.AutoMirroredRounded.ArrowBack,
                        contentDescription = stringResource(MR.strings.action_cancel),
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier
                            .size(20.dp)
                            .clickable {
                                keyboardController?.hide()
                                focusManager.clearFocus()
                                onExitSearch()
                            },
                    )
                } else {
                    Icon(
                        imageVector = MaterialSymbols.Rounded.Search,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp),
                    )
                }

                Box(
                    modifier = Modifier.weight(1f),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    if (state.searchQuery.isEmpty()) {
                        Text(
                            text = stringResource(MR.strings.kuro_browse_search_all_hint),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    BasicTextField(
                        value = state.searchQuery,
                        onValueChange = onSearchQueryChange,
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodyMedium.copy(
                            color = MaterialTheme.colorScheme.onSurface,
                        ),
                        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        keyboardActions = KeyboardActions(
                            onSearch = {
                                keyboardController?.hide()
                                focusManager.clearFocus()
                                onExecuteSearch()
                            },
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .focusRequester(focusRequester)
                            .onFocusChanged { focusState ->
                                if (focusState.isFocused && !state.isSearchActive) {
                                    onActivateSearch()
                                }
                            },
                    )
                }

                if (state.searchQuery.isNotBlank()) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier
                            .clip(CircleShape)
                            .clickable {
                                keyboardController?.hide()
                                focusManager.clearFocus()
                                onExecuteSearch()
                            },
                    ) {
                        Icon(
                            imageVector = MaterialSymbols.AutoMirroredRounded.ArrowForward,
                            contentDescription = stringResource(MR.strings.action_search),
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier
                                .padding(horizontal = 8.dp, vertical = 4.dp)
                                .size(16.dp),
                        )
                    }
                    Icon(
                        imageVector = MaterialSymbols.Rounded.Close,
                        contentDescription = stringResource(MR.strings.action_reset),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier
                            .size(20.dp)
                            .clickable { onSearchQueryChange("") },
                    )
                }
            }
        }
    }
}

@Composable
private fun KuroPrioritySearchResultsView(
    state: KuroBrowseStorefrontState,
    contentPadding: PaddingValues,
    observeManga: @Composable (Manga) -> State<Manga>,
    onSelectScope: (KuroBrowseSearchScope) -> Unit,
    onToggleOnlyWithResults: () -> Unit,
    onEditPriority: () -> Unit,
    onClickManga: (Manga) -> Unit,
    onLongClickManga: (Manga) -> Unit,
    onOpenSource: (Long) -> Unit,
) {
    val entries = state.visibleSearchEntries
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = 12.dp,
            top = contentPadding.calculateTopPadding() + 8.dp,
            end = 12.dp,
            bottom = contentPadding.calculateBottomPadding() + 20.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item(key = "priority_search_controls") {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    FilterChip(
                        selected = state.searchScope == KuroBrowseSearchScope.ALL_BY_PRIORITY,
                        onClick = { onSelectScope(KuroBrowseSearchScope.ALL_BY_PRIORITY) },
                        label = { Text(stringResource(MR.strings.kuro_browse_scope_all_priority)) },
                    )
                    state.primarySource?.let { primary ->
                        FilterChip(
                            selected = state.searchScope == KuroBrowseSearchScope.PRIMARY_ONLY,
                            onClick = { onSelectScope(KuroBrowseSearchScope.PRIMARY_ONLY) },
                            label = {
                                Text(stringResource(MR.strings.kuro_browse_scope_primary_only, primary.name))
                            },
                        )
                    }
                    FilterChip(
                        selected = state.onlyShowWithResults,
                        onClick = onToggleOnlyWithResults,
                        leadingIcon = {
                            Icon(
                                imageVector = MaterialSymbols.Rounded.FilterList,
                                contentDescription = null,
                                modifier = Modifier.size(FilterChipDefaults.IconSize),
                            )
                        },
                        label = { Text(stringResource(MR.strings.action_filter)) },
                    )
                    AssistChip(
                        onClick = onEditPriority,
                        label = { Text(stringResource(MR.strings.kuro_browse_search_priority)) },
                    )
                }

                if (state.isSearching && state.searchTotal > 0) {
                    val progress = (state.searchProgress.toFloat() / state.searchTotal.toFloat()).coerceIn(0f, 1f)
                    LinearProgressIndicator(
                        progress = { progress },
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(CircleShape),
                    )
                    Text(
                        text = stringResource(
                            MR.strings.kuro_browse_searching_progress,
                            state.searchProgress,
                            state.searchTotal,
                        ),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        if (entries.isEmpty() && !state.isSearching) {
            item(key = "priority_search_empty") {
                KuroGlassCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = MaterialSymbols.Rounded.TravelExplore,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(34.dp),
                        )
                        Text(
                            text = if (state.searchTotal == 0) {
                                stringResource(MR.strings.kuro_browse_search_all_hint)
                            } else {
                                stringResource(MR.strings.no_results_found)
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            }
        } else {
            items(
                items = entries,
                key = { "psearch_${it.sourceId}" },
            ) { entry ->
                KuroPrioritySearchResultCard(
                    entry = entry,
                    observeManga = observeManga,
                    onClickSource = { onOpenSource(entry.sourceId) },
                    onClickManga = onClickManga,
                    onLongClickManga = onLongClickManga,
                )
            }
        }
    }
}

@Composable
private fun KuroPrioritySearchResultCard(
    entry: KuroPrioritySearchEntry,
    observeManga: @Composable (Manga) -> State<Manga>,
    onClickSource: () -> Unit,
    onClickManga: (Manga) -> Unit,
    onLongClickManga: (Manga) -> Unit,
) {
    KuroGlassCard(
        modifier = Modifier.fillMaxWidth(),
        highlightBorder = entry.isPrimary,
        shape = RoundedCornerShape(18.dp),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onClickSource)
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                KuroCompactSourceIcon(
                    sourceId = entry.sourceId,
                    isLocal = entry.isLocal,
                    size = 28.dp,
                )
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = entry.sourceName,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        if (entry.isPrimary) {
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.primaryContainer,
                            ) {
                                Text(
                                    text = stringResource(MR.strings.kuro_browse_active_site),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    maxLines = 1,
                                    softWrap = false,
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                                )
                            }
                        } else if (entry.priorityRank != null) {
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            ) {
                                Text(
                                    text = stringResource(MR.strings.kuro_browse_rank_badge, entry.priorityRank),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.primary,
                                    maxLines = 1,
                                    softWrap = false,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                )
                            }
                        }
                    }
                    Text(
                        text = LocaleHelper.getLocalizedDisplayName(entry.sourceLang),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Icon(
                    imageVector = MaterialSymbols.AutoMirroredRounded.ArrowForward,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp),
                )
            }

            when (val st = entry.status) {
                KuroPrioritySearchStatus.Loading -> {
                    val brush = rememberKuroShimmerBrush()
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 12.dp, end = 12.dp, bottom = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        repeat(3) {
                            KuroSkeletonBox(
                                modifier = Modifier
                                    .weight(1f)
                                    .aspectRatio(MangaCover.Book.ratio),
                                shape = RoundedCornerShape(12.dp),
                                brush = brush,
                            )
                        }
                    }
                }
                is KuroPrioritySearchStatus.Error -> {
                    Text(
                        text = st.error.asText(),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(start = 12.dp, end = 12.dp, bottom = 12.dp),
                    )
                }
                is KuroPrioritySearchStatus.Success -> {
                    if (st.mangas.isEmpty()) {
                        Text(
                            text = stringResource(MR.strings.no_results_found),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(start = 12.dp, end = 12.dp, bottom = 12.dp),
                        )
                    } else {
                        LazyRow(
                            contentPadding = PaddingValues(start = 12.dp, end = 12.dp, bottom = 12.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            itemsIndexed(
                                items = st.mangas,
                                key = { index, item -> "res_${entry.sourceId}_${item.url}_$index" },
                            ) { _, rawManga ->
                                val liveManga by observeManga(rawManga)
                                KuroStorefrontMiniCard(
                                    manga = liveManga,
                                    width = 96.dp,
                                    onClick = { onClickManga(liveManga) },
                                    onLongClick = { onLongClickManga(liveManga) },
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun KuroStorefrontFeedView(
    state: KuroBrowseStorefrontState,
    columns: GridCells,
    skeletonColumnCount: Int,
    contentPadding: PaddingValues,
    observeManga: @Composable (Manga) -> State<Manga>,
    onOpenExtensions: () -> Unit,
    onUpdateExtensions: () -> Unit,
    onManageSources: () -> Unit,
    onSelectSource: (Long) -> Unit,
    onOpenGenres: (String?) -> Unit,
    onOpenWebView: () -> Unit,
    onSelectFeedMode: (KuroStorefrontFeedMode) -> Unit,
    onRetryFeed: () -> Unit,
    onLoadMore: () -> Unit,
    onOpenFilterSheet: () -> Unit,
    onToggleDisplayMode: () -> Unit,
    onClickManga: (Manga) -> Unit,
    onLongClickManga: (Manga) -> Unit,
) {
    if (!state.isInitializing && state.availableSources.isEmpty()) {
        val isNovels = state.contentType == KuroContentType.NOVELS
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(contentPadding)
                .padding(20.dp),
            contentAlignment = Alignment.Center,
        ) {
            KuroGlassCard(highlightBorder = true) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(22.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Icon(
                        imageVector = MaterialSymbols.Rounded.Download,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(38.dp),
                    )
                    Text(
                        text = stringResource(
                            if (isNovels) {
                                MR.strings.kuro_novel_no_sources_title
                            } else {
                                MR.strings.kuro_browse_no_sources_title
                            },
                        ),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center,
                    )
                    Text(
                        text = stringResource(
                            if (isNovels) {
                                MR.strings.kuro_novel_no_sources_sub
                            } else {
                                MR.strings.kuro_browse_no_sources_sub
                            },
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                    KuroGradientPillButton(
                        text = stringResource(
                            if (isNovels) {
                                MR.strings.kuro_novel_add_sources
                            } else {
                                MR.strings.kuro_browse_install_extensions
                            },
                        ),
                        onClick = onOpenExtensions,
                    )
                }
            }
        }
        return
    }

    val activeItems = state.activeItems
    val isLoading = state.isInitializing || (state.isActiveFeedLoading && activeItems.isEmpty())
    val isListMode = state.displayMode == LibraryDisplayMode.List
    val effectiveColumns = if (isListMode && !isLoading) GridCells.Fixed(1) else columns

    val skeletonBrush = rememberKuroShimmerBrush()

    LazyVerticalGrid(
        columns = effectiveColumns,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = 12.dp,
            top = contentPadding.calculateTopPadding() + 8.dp,
            end = 12.dp,
            bottom = contentPadding.calculateBottomPadding() + 20.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item(key = "discover_sources", span = { GridItemSpan(maxLineSpan) }) {
            KuroDiscoverSources(
                sources = state.availableSources,
                selectedSourceId = state.primarySource?.id,
                onSelectSource = onSelectSource,
                onAddSource = onOpenExtensions,
                onManageSources = onManageSources,
            )
        }

        if (state.extensionUpdatesCount > 0 && state.contentType == KuroContentType.COMICS) {
            item(key = "discover_updates", span = { GridItemSpan(maxLineSpan) }) {
                KuroSourceUpdatesCard(
                    count = state.extensionUpdatesCount,
                    isUpdating = state.isUpdatingExtensions,
                    onUpdateAll = onUpdateExtensions,
                )
            }
        }

        if (state.genres.isNotEmpty()) {
            item(key = "discover_genres", span = { GridItemSpan(maxLineSpan) }) {
                KuroDiscoverGenres(
                    genres = state.genres,
                    onOpenGenre = onOpenGenres,
                    onOpenAll = { onOpenGenres(null) },
                )
            }
        }

        item(key = "discover_feeds", span = { GridItemSpan(maxLineSpan) }) {
            KuroDiscoverFeedChips(
                feedMode = state.feedMode,
                supportsLatest = state.supportsLatest,
                hasFilters = state.filters.isNotEmpty(),
                isListMode = isListMode,
                onSelectFeedMode = onSelectFeedMode,
                onOpenFilterSheet = onOpenFilterSheet,
                onToggleDisplayMode = onToggleDisplayMode,
            )
        }

        if (isLoading) {
            items(skeletonColumnCount * 3) {
                KuroSkeletonBox(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(MangaCover.Book.ratio),
                    shape = RoundedCornerShape(14.dp),
                    brush = skeletonBrush,
                )
            }
            return@LazyVerticalGrid
        }

        if (activeItems.isEmpty()) {
            item(key = "discover_message", span = { GridItemSpan(maxLineSpan) }) {
                KuroDiscoverMessage(
                    text = state.activeFeedError?.asText() ?: stringResource(MR.strings.no_results_found),
                    onRetry = onRetryFeed,
                    onOpenWebView = onOpenWebView.takeIf { state.primaryHomeUrl != null },
                )
            }
            return@LazyVerticalGrid
        }

        itemsIndexed(
            items = activeItems,
            key = { index, item -> "grid_${state.feedMode}_${item.url}_$index" },
        ) { index, rawManga ->
            if (index >= activeItems.size - 4 && state.activeHasNext && !state.isLoadingMore) {
                LaunchedEffect(index, activeItems.size, state.feedMode) {
                    onLoadMore()
                }
            }
            val liveManga by observeManga(rawManga)
            if (isListMode) {
                MangaListItem(
                    title = liveManga.title,
                    coverData = liveManga.asMangaCover(),
                    coverAlpha = if (liveManga.favorite) CommonMangaItemDefaults.BrowseFavoriteCoverAlpha else 1f,
                    badge = { InLibraryBadge(enabled = liveManga.favorite) },
                    onClick = { onClickManga(liveManga) },
                    onLongClick = { onLongClickManga(liveManga) },
                )
            } else {
                MangaComfortableGridItem(
                    title = liveManga.title,
                    coverData = liveManga.asMangaCover(),
                    coverAlpha = if (liveManga.favorite) CommonMangaItemDefaults.BrowseFavoriteCoverAlpha else 1f,
                    coverBadgeStart = { InLibraryBadge(enabled = liveManga.favorite) },
                    onClick = { onClickManga(liveManga) },
                    onLongClick = { onLongClickManga(liveManga) },
                )
            }
        }

        if (state.isLoadingMore || state.activeHasNext) {
            item(key = "storefront_footer_loader", span = { GridItemSpan(maxLineSpan) }) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    if (state.isLoadingMore) {
                        val brush = rememberKuroShimmerBrush()
                        KuroSkeletonBox(
                            modifier = Modifier
                                .fillMaxWidth(0.55f)
                                .height(36.dp),
                            shape = CircleShape,
                            brush = brush,
                        )
                    } else {
                        OutlinedButton(onClick = onLoadMore) {
                            Text(stringResource(MR.strings.kuro_browse_load_more))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun KuroStorefrontMiniCard(
    manga: Manga,
    width: Dp,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
) {
    val shape = RoundedCornerShape(14.dp)
    Box(
        modifier = Modifier
            .width(width)
            .aspectRatio(MangaCover.Book.ratio)
            .clip(shape)
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick,
            ),
    ) {
        MangaCover.Book(
            data = manga.asMangaCover(),
            shape = shape,
            modifier = Modifier
                .fillMaxSize()
                .alpha(if (manga.favorite) CommonMangaItemDefaults.BrowseFavoriteCoverAlpha else 1f),
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.45f)
                .align(Alignment.BottomCenter)
                .background(
                    Brush.verticalGradient(
                        0f to Color.Transparent,
                        1f to Color(0xEB0B0714),
                    ),
                ),
        )
        Text(
            text = manga.title,
            style = MaterialTheme.typography.labelSmall.copy(
                color = Color.White,
                fontWeight = FontWeight.SemiBold,
                shadow = Shadow(color = Color.Black, blurRadius = 4f),
            ),
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(6.dp),
        )
        if (manga.favorite) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(4.dp),
            ) {
                InLibraryBadge(enabled = true)
            }
        }
    }
}

@Composable
private fun KuroSourceSwitcherSheet(
    state: KuroBrowseStorefrontState,
    onSelectTab: (KuroSwitcherTab) -> Unit,
    onClose: () -> Unit,
    onSelectPrimary: (Long) -> Unit,
    onMovePriority: (Long, Int) -> Unit,
    onResetPriority: () -> Unit,
    onTogglePin: (Source) -> Unit,
    onOpenExtensions: () -> Unit,
    onOpenAllSources: () -> Unit,
) {
    val context = LocalContext.current
    var siteFilter by remember { mutableStateOf("") }
    var selectedLang by remember { mutableStateOf<String?>(null) }

    AdaptiveSheet(onDismissRequest = onClose) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp)
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            KuroSheetDragHandle()

            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    val tabs = listOf(
                        KuroSwitcherTab.CHOOSE_SITE to stringResource(MR.strings.kuro_browse_choose_site),
                        KuroSwitcherTab.PRIORITY to stringResource(MR.strings.kuro_browse_search_priority),
                    )
                    tabs.forEach { (tab, label) ->
                        val selected = state.switcherTab == tab
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(16.dp))
                                .clickable { onSelectTab(tab) },
                            shape = RoundedCornerShape(16.dp),
                            color = if (selected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent,
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                color = if (selected) {
                                    MaterialTheme.colorScheme.onPrimaryContainer
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp),
                            )
                        }
                    }
                }
            }

            if (state.switcherTab == KuroSwitcherTab.CHOOSE_SITE) {
                OutlinedTextField(
                    value = siteFilter,
                    onValueChange = { siteFilter = it },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    placeholder = { Text(stringResource(MR.strings.kuro_browse_filter_sites_hint)) },
                    leadingIcon = {
                        Icon(imageVector = MaterialSymbols.Rounded.Search, contentDescription = null)
                    },
                    trailingIcon = {
                        if (siteFilter.isNotEmpty()) {
                            IconButton(onClick = { siteFilter = "" }) {
                                Icon(imageVector = MaterialSymbols.Rounded.Close, contentDescription = null)
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                )

                val languages = remember(state.availableSources) {
                    KuroSourcePriorityEngine.extractSwitcherLanguages(
                        state.availableSources.map { it.lang },
                    )
                }
                val activeLang = selectedLang?.takeIf { it in languages }
                if (languages.size > 1) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        item(key = KuroSourcePriorityEngine.SWITCHER_ALL_LANGUAGES_KEY) {
                            FilterChip(
                                selected = activeLang == null,
                                onClick = { selectedLang = null },
                                label = { Text(stringResource(MR.strings.kuro_browse_all_languages)) },
                            )
                        }
                        items(
                            items = languages,
                            key = { lang -> KuroSourcePriorityEngine.switcherLanguageItemKey(lang) },
                        ) { lang ->
                            FilterChip(
                                selected = activeLang == lang,
                                onClick = { selectedLang = if (activeLang == lang) null else lang },
                                label = { Text(LocaleHelper.getSourceDisplayName(lang, context)) },
                            )
                        }
                    }
                }

                val filteredSources = remember(state.availableSources, siteFilter, activeLang) {
                    val needle = siteFilter.trim().lowercase()
                    state.availableSources
                        .distinctBy { it.id }
                        .filter { src ->
                            (activeLang == null || src.lang.trim() == activeLang) &&
                                (needle.isEmpty() || src.name.lowercase().contains(needle))
                        }
                }

                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 320.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(
                        items = filteredSources,
                        key = { "switch_${it.id}" },
                    ) { source ->
                        val isPrimary = source.id == state.primarySource?.id
                        val isPinned = Pin.Pinned in source.pin
                        KuroGlassCard(
                            highlightBorder = isPrimary,
                            shape = RoundedCornerShape(16.dp),
                            onClick = { onSelectPrimary(source.id) },
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                KuroCompactSourceIcon(
                                    sourceId = source.id,
                                    isLocal = source.isLocal(),
                                    size = 32.dp,
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = source.name,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = LocaleHelper.getSourceDisplayName(source.lang, context),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                if (isPrimary) {
                                    Surface(
                                        shape = CircleShape,
                                        color = MaterialTheme.colorScheme.primaryContainer,
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                                        ) {
                                            Icon(
                                                imageVector = MaterialSymbols.Rounded.Check,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                                modifier = Modifier.size(14.dp),
                                            )
                                            Text(
                                                text = stringResource(MR.strings.kuro_browse_active_site),
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                                maxLines = 1,
                                                softWrap = false,
                                            )
                                        }
                                    }
                                }
                                IconButton(onClick = { onTogglePin(source) }) {
                                    Icon(
                                        imageVector = if (isPinned) {
                                            MaterialSymbols.RoundedFilled.Keep
                                        } else {
                                            MaterialSymbols.Rounded.Keep
                                        },
                                        contentDescription = null,
                                        tint = if (isPinned) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        },
                                    )
                                }
                            }
                        }
                    }
                }

                HorizontalDivider()
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedButton(
                        onClick = onOpenExtensions,
                        modifier = Modifier.weight(1f),
                    ) {
                        Text(
                            text = stringResource(MR.strings.kuro_browse_manage_extensions),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    OutlinedButton(
                        onClick = onOpenAllSources,
                        modifier = Modifier.weight(1f),
                    ) {
                        Text(
                            text = stringResource(MR.strings.kuro_browse_all_sources_item),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = stringResource(MR.strings.kuro_browse_priority_hint),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(onClick = onResetPriority) {
                        Text(stringResource(MR.strings.kuro_browse_reset_priority))
                    }
                }

                val orderedSources = remember(state.priorityOrderedSources) {
                    state.priorityOrderedSources.distinctBy { it.id }
                }
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 360.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    itemsIndexed(
                        items = orderedSources,
                        key = { _, src -> "prio_${src.id}" },
                    ) { index, source ->
                        val isPrimary = index == 0
                        KuroGlassCard(
                            highlightBorder = isPrimary,
                            shape = RoundedCornerShape(16.dp),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Surface(
                                    shape = CircleShape,
                                    color = if (isPrimary) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.surfaceContainerHigh
                                    },
                                ) {
                                    Text(
                                        text = stringResource(MR.strings.kuro_browse_rank_badge, index + 1),
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = if (isPrimary) {
                                            MaterialTheme.colorScheme.onPrimary
                                        } else {
                                            MaterialTheme.colorScheme.onSurface
                                        },
                                        maxLines = 1,
                                        softWrap = false,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                    )
                                }
                                KuroCompactSourceIcon(
                                    sourceId = source.id,
                                    isLocal = source.isLocal(),
                                    size = 28.dp,
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = source.name,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = LocaleHelper.getSourceDisplayName(source.lang, context),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                if (!isPrimary) {
                                    Surface(
                                        shape = CircleShape,
                                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
                                        modifier = Modifier
                                            .clip(CircleShape)
                                            .clickable { onSelectPrimary(source.id) },
                                    ) {
                                        Text(
                                            text = stringResource(MR.strings.kuro_browse_make_primary),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                                            maxLines = 1,
                                            softWrap = false,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                        )
                                    }
                                }
                                Box(
                                    modifier = Modifier
                                        .size(32.dp)
                                        .clip(CircleShape)
                                        .clickable(enabled = index > 0) {
                                            onMovePriority(source.id, -1)
                                        },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        imageVector = MaterialSymbols.Rounded.KeyboardArrowUp,
                                        contentDescription = null,
                                        tint = if (index > 0) {
                                            MaterialTheme.colorScheme.onSurface
                                        } else {
                                            MaterialTheme.colorScheme.onSurface.copy(alpha = 0.35f)
                                        },
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                                Box(
                                    modifier = Modifier
                                        .size(32.dp)
                                        .clip(CircleShape)
                                        .clickable(enabled = index < orderedSources.lastIndex) {
                                            onMovePriority(source.id, +1)
                                        },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        imageVector = MaterialSymbols.Rounded.KeyboardArrowDown,
                                        contentDescription = null,
                                        tint = if (index < orderedSources.lastIndex) {
                                            MaterialTheme.colorScheme.onSurface
                                        } else {
                                            MaterialTheme.colorScheme.onSurface.copy(alpha = 0.35f)
                                        },
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun KuroCompactSourceIcon(
    sourceId: Long,
    isLocal: Boolean,
    size: Dp,
    modifier: Modifier = Modifier,
) {
    val iconShape = RoundedCornerShape(percent = 30)
    if (isLocal) {
        Image(
            painter = painterResource(R.mipmap.ic_local_source),
            contentDescription = null,
            modifier = modifier
                .size(size)
                .clip(iconShape),
        )
    } else {
        val defaultIcon = painterResource(R.mipmap.ic_default_source)
        AsyncImage(
            model = ImageRequest.Builder(LocalContext.current)
                .data(InstalledSourceIcon(sourceId))
                .transformations(TrimTransparentEdgesTransformation)
                .build(),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            placeholder = defaultIcon,
            error = defaultIcon,
            modifier = modifier
                .size(size)
                .clip(iconShape)
                // Sites draw their icons for a white page, and many are black and see-through
                .then(if (isNovelSource(sourceId)) Modifier.background(Color.White) else Modifier),
        )
    }
}

@Composable
private fun KuroFeedError.asText(): String = when (this) {
    KuroFeedError.SourceNotInstalled -> stringResource(MR.strings.kuro_browse_source_not_installed)
    KuroFeedError.TimedOut -> stringResource(MR.strings.kuro_browse_request_timed_out)
    KuroFeedError.FailedToLoad -> stringResource(MR.strings.kuro_browse_failed_to_load)
    is KuroFeedError.Custom -> message
}
