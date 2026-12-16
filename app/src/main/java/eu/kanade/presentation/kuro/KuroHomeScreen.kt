package eu.kanade.presentation.kuro

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import eu.kanade.domain.kuro.KuroCoverSize
import eu.kanade.domain.kuro.KuroHomeDisplayMode
import eu.kanade.domain.kuro.KuroHomeSection
import eu.kanade.domain.kuro.KuroRecommendedManga
import eu.kanade.presentation.components.AppBarTitle
import eu.kanade.presentation.components.SearchToolbar
import eu.kanade.presentation.manga.components.MangaCover
import eu.kanade.presentation.util.formatChapterNumber
import eu.kanade.tachiyomi.R
import eu.kanade.tachiyomi.ui.kuro.KuroContinueItem
import eu.kanade.tachiyomi.ui.kuro.KuroHomeState
import mihon.icons.materialsymbols.MaterialSymbols
import mihon.icons.materialsymbols.automirroredrounded.ArrowForward
import mihon.icons.materialsymbols.automirroredrounded.Label
import mihon.icons.materialsymbols.rounded.Autorenew
import mihon.icons.materialsymbols.rounded.CalendarMonth
import mihon.icons.materialsymbols.rounded.Close
import mihon.icons.materialsymbols.rounded.CollectionsBookmark
import mihon.icons.materialsymbols.rounded.Download
import mihon.icons.materialsymbols.rounded.Explore
import mihon.icons.materialsymbols.rounded.FilterList
import mihon.icons.materialsymbols.rounded.KeyboardArrowDown
import mihon.icons.materialsymbols.rounded.Photo
import mihon.icons.materialsymbols.rounded.QueryStats
import mihon.icons.materialsymbols.rounded.Schedule
import mihon.icons.materialsymbols.rounded.TravelExplore
import mihon.icons.materialsymbols.roundedfilled.Brush
import mihon.icons.materialsymbols.roundedfilled.PlayArrow
import tachiyomi.domain.library.model.LibraryManga
import tachiyomi.domain.manga.model.MangaStatus
import tachiyomi.domain.manga.model.asMangaCover
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.components.material.Scaffold
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.screens.EmptyScreen
import tachiyomi.presentation.core.screens.EmptyScreenAction

@Composable
fun KuroHomeScreen(
    state: KuroHomeState,
    listState: LazyListState,
    snackbarHostState: SnackbarHostState,
    onSearchQueryChange: (String?) -> Unit,
    onGlobalSearch: (String) -> Unit,
    onSelectGenre: (String?) -> Unit,
    onSelectStatus: (MangaStatus?) -> Unit,
    onSelectLanguage: (String?) -> Unit,
    onSelectSource: (Long?) -> Unit,
    onClearFilters: () -> Unit,
    onSelectCategory: (Long?) -> Unit,
    onClickManga: (Long) -> Unit,
    onClickResume: (mangaId: Long, chapterId: Long?) -> Unit,
    onClickViewHistory: () -> Unit,
    onClickViewLibrary: () -> Unit,
    onClickViewUpdates: () -> Unit,
    onClickViewDownloads: () -> Unit,
    onClickViewCategories: () -> Unit,
    onClickViewStats: () -> Unit = {},
    onClickViewRecommendations: () -> Unit = {},
    onClickGenreExplorer: () -> Unit = {},
    onClickReleaseRadar: () -> Unit = {},
    onClickMoments: () -> Unit = {},
    onClickMoodShelves: () -> Unit = {},
    onClickRoulette: () -> Unit = {},
    onToggleRecLike: (Long) -> Unit = {},
    onToggleRecDislike: (Long) -> Unit = {},
    onClickBrowse: () -> Unit,
    onClickCustomize: () -> Unit,
) {
    var filtersExpanded by rememberSaveable { mutableStateOf(false) }

    BackHandler(enabled = state.searchQuery != null || filtersExpanded || state.activeFilterCount > 0) {
        if (state.searchQuery != null) {
            onSearchQueryChange(null)
        }
        if (filtersExpanded || state.activeFilterCount > 0) {
            filtersExpanded = false
            onClearFilters()
        }
    }

    Scaffold(
        topBar = { scrollBehavior ->
            SearchToolbar(
                titleContent = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Image(
                            painter = painterResource(R.drawable.kuro_logo),
                            contentDescription = null,
                            modifier = Modifier
                                .size(28.dp)
                                .clip(RoundedCornerShape(8.dp)),
                        )
                        AppBarTitle(stringResource(MR.strings.app_name))
                    }
                },
                searchQuery = state.searchQuery,
                onChangeSearchQuery = onSearchQueryChange,
                placeholderText = stringResource(MR.strings.kuro_home_search_hint),
                onSearch = onGlobalSearch,
                actions = {
                    IconButton(onClick = { filtersExpanded = !filtersExpanded }) {
                        BadgedBox(
                            badge = {
                                if (state.activeFilterCount > 0) {
                                    Badge { Text(state.activeFilterCount.toString()) }
                                }
                            },
                        ) {
                            Icon(
                                imageVector = MaterialSymbols.Rounded.FilterList,
                                contentDescription = stringResource(MR.strings.kuro_home_filters),
                                tint = if (filtersExpanded || state.activeFilterCount > 0) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurface
                                },
                            )
                        }
                    }
                    IconButton(onClick = onClickCustomize) {
                        Icon(
                            imageVector = MaterialSymbols.RoundedFilled.Brush,
                            contentDescription = stringResource(MR.strings.kuro_home_customize),
                        )
                    }
                },
                scrollBehavior = scrollBehavior,
            )
        },
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
    ) { contentPadding ->
        if (state.isLoading) {
            KuroHomeSkeleton(contentPadding = contentPadding)
        } else {
            LazyColumn(
                state = listState,
                contentPadding = PaddingValues(
                    top = contentPadding.calculateTopPadding() + 8.dp,
                    bottom = contentPadding.calculateBottomPadding() + 24.dp,
                ),
                verticalArrangement = Arrangement.spacedBy(18.dp),
                modifier = Modifier.fillMaxSize(),
            ) {
                item(key = "filter_bar") {
                    AnimatedVisibility(visible = filtersExpanded || state.activeFilterCount > 0) {
                        KuroFilterBar(
                            state = state,
                            onSelectGenre = onSelectGenre,
                            onSelectStatus = onSelectStatus,
                            onSelectLanguage = onSelectLanguage,
                            onSelectSource = onSelectSource,
                            onClearFilters = onClearFilters,
                            onGlobalSearch = {
                                onGlobalSearch(state.searchQuery.orEmpty())
                            },
                        )
                    }
                }

                when {
                    state.isSearchOrFilterActive -> {
                        item(key = "search_header") {
                            KuroSearchResultsHeader(
                                count = state.searchResults.size,
                                query = state.searchQuery,
                                onGlobalSearch = onGlobalSearch,
                            )
                        }

                        if (state.searchResults.isEmpty()) {
                            item(key = "search_empty") {
                                EmptyScreen(
                                    stringRes = MR.strings.no_results_found,
                                    modifier = Modifier.fillParentMaxHeight(0.6f),
                                )
                            }
                        } else if (state.displayMode == KuroHomeDisplayMode.GRID) {
                            val columns = state.coverSize.columns
                            val rows = state.searchResults.chunked(columns)
                            items(
                                items = rows,
                                key = { row -> "search_row_${row.first().id}" },
                            ) { rowItems ->
                                KuroGridRow(
                                    items = rowItems,
                                    columns = columns,
                                    onClickManga = onClickManga,
                                )
                            }
                        } else {
                            items(
                                items = state.searchResults,
                                key = { "search_list_${it.id}" },
                            ) { item ->
                                KuroMangaListCard(
                                    item = item,
                                    sourceName = state.sourceNames[item.manga.source].orEmpty(),
                                    onClick = { onClickManga(item.id) },
                                )
                            }
                        }
                    }

                    state.totalInLibrary == 0 && state.continueReading.isEmpty() -> {
                        item(key = "empty_home") {
                            EmptyScreen(
                                message = stringResource(MR.strings.kuro_home_empty_title) +
                                    "\n\n" +
                                    stringResource(MR.strings.kuro_home_empty_subtitle),
                                modifier = Modifier.fillParentMaxHeight(0.75f),
                                actions = listOf(
                                    EmptyScreenAction(
                                        stringRes = MR.strings.kuro_home_empty_browse,
                                        icon = MaterialSymbols.Rounded.Explore,
                                        onClick = onClickBrowse,
                                    ),
                                ),
                            )
                        }
                    }

                    state.visibleSections.isEmpty() -> {
                        item(key = "all_hidden") {
                            EmptyScreen(
                                message = stringResource(MR.strings.kuro_home_all_hidden),
                                modifier = Modifier.fillParentMaxHeight(0.7f),
                                actions = listOf(
                                    EmptyScreenAction(
                                        stringRes = MR.strings.kuro_home_customize,
                                        icon = MaterialSymbols.RoundedFilled.Brush,
                                        onClick = onClickCustomize,
                                    ),
                                ),
                            )
                        }
                    }

                    else -> {
                        state.visibleSections.forEach { section ->
                            when (section) {
                                KuroHomeSection.HERO_WIDGET -> {
                                    val hero = state.heroItem
                                    if (hero != null) {
                                        item(key = "section_hero") {
                                            KuroHeroResumeWidget(
                                                item = hero,
                                                onClickManga = { onClickManga(hero.history.mangaId) },
                                                onClickResume = {
                                                    onClickResume(hero.history.mangaId, hero.history.chapterId)
                                                },
                                            )
                                        }
                                    }
                                }

                                KuroHomeSection.STATS_WIDGET -> {
                                    item(key = "section_stats") {
                                        KuroStatsAndShortcutsWidget(
                                            totalInLibrary = state.totalInLibrary,
                                            totalUnread = state.totalUnreadChapters,
                                            totalCompleted = state.totalCompleted,
                                            showRecommendationsChip = state.recommendationsEnabled,
                                            showReleaseRadarChip = state.releaseRadarEnabled,
                                            showMomentsChip = state.momentsEnabled,
                                            showMoodShelvesChip = state.moodShelvesEnabled,
                                            showRouletteChip = state.rouletteEnabled,
                                            onClickHistory = onClickViewHistory,
                                            onClickUpdates = onClickViewUpdates,
                                            onClickDownloads = onClickViewDownloads,
                                            onClickCategories = onClickViewCategories,
                                            onClickStats = onClickViewStats,
                                            onClickRecommendations = onClickViewRecommendations,
                                            onClickGenreExplorer = onClickGenreExplorer,
                                            onClickReleaseRadar = onClickReleaseRadar,
                                            onClickMoments = onClickMoments,
                                            onClickMoodShelves = onClickMoodShelves,
                                            onClickRoulette = onClickRoulette,
                                        )
                                    }
                                }

                                KuroHomeSection.CONTINUE_READING -> {
                                    if (state.continueReading.isNotEmpty()) {
                                        item(key = "section_continue_header") {
                                            KuroSectionHeader(
                                                title = stringResource(MR.strings.kuro_home_section_continue),
                                                onClickAction = onClickViewHistory,
                                            )
                                        }
                                        if (state.displayMode == KuroHomeDisplayMode.GRID) {
                                            item(key = "section_continue_row") {
                                                val cardWidth = state.coverSize.horizontalCardWidth()
                                                LazyRow(
                                                    contentPadding = PaddingValues(horizontal = 16.dp),
                                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                                ) {
                                                    items(
                                                        items = state.continueReading,
                                                        key = { "cont_${it.history.mangaId}" },
                                                    ) { item ->
                                                        KuroContinueGridCard(
                                                            item = item,
                                                            width = cardWidth,
                                                            onClickCover = { onClickManga(item.history.mangaId) },
                                                            onClickResume = {
                                                                onClickResume(
                                                                    item.history.mangaId,
                                                                    item.history.chapterId,
                                                                )
                                                            },
                                                        )
                                                    }
                                                }
                                            }
                                        } else {
                                            items(
                                                items = state.continueReading.take(6),
                                                key = { "cont_list_${it.history.mangaId}" },
                                            ) { item ->
                                                KuroContinueListCard(
                                                    item = item,
                                                    onClickCover = { onClickManga(item.history.mangaId) },
                                                    onClickResume = {
                                                        onClickResume(item.history.mangaId, item.history.chapterId)
                                                    },
                                                )
                                            }
                                        }
                                    }
                                }

                                KuroHomeSection.RECOMMENDED -> {
                                    if (state.recommendationsEnabled) {
                                        item(key = "section_recommended_header") {
                                            KuroSectionHeader(
                                                title = stringResource(MR.strings.kuro_rec_section_home),
                                                onClickAction = onClickViewRecommendations,
                                            )
                                        }
                                        if (state.recommended.isNotEmpty()) {
                                            item(key = "section_recommended_row") {
                                                LazyRow(
                                                    contentPadding = PaddingValues(horizontal = 16.dp),
                                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                                ) {
                                                    items(
                                                        items = state.recommended,
                                                        key = { "rec_${it.manga.id}" },
                                                    ) { item ->
                                                        KuroHomeRecommendedCard(
                                                            item = item,
                                                            onClick = { onClickManga(item.manga.id) },
                                                            onToggleLike = { onToggleRecLike(item.manga.id) },
                                                            onToggleDislike = { onToggleRecDislike(item.manga.id) },
                                                        )
                                                    }
                                                }
                                            }
                                        } else {
                                            item(key = "section_recommended_empty") {
                                                KuroRecommendedEmptyCard(
                                                    onClickDiscover = onClickViewRecommendations,
                                                )
                                            }
                                        }
                                    }
                                }

                                KuroHomeSection.RECENTLY_ADDED -> {
                                    if (state.recentlyAdded.isNotEmpty()) {
                                        item(key = "section_recent_header") {
                                            KuroSectionHeader(
                                                title = stringResource(MR.strings.kuro_home_section_recent),
                                                onClickAction = onClickViewLibrary,
                                            )
                                        }
                                        if (state.displayMode == KuroHomeDisplayMode.GRID) {
                                            item(key = "section_recent_row") {
                                                val cardWidth = state.coverSize.horizontalCardWidth()
                                                LazyRow(
                                                    contentPadding = PaddingValues(horizontal = 16.dp),
                                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                                ) {
                                                    items(
                                                        items = state.recentlyAdded,
                                                        key = { "recent_${it.id}" },
                                                    ) { item ->
                                                        KuroLibraryCard(
                                                            item = item,
                                                            modifier = Modifier.width(cardWidth),
                                                            onClick = { onClickManga(item.id) },
                                                        )
                                                    }
                                                }
                                            }
                                        } else {
                                            items(
                                                items = state.recentlyAdded.take(6),
                                                key = { "recent_list_${it.id}" },
                                            ) { item ->
                                                KuroMangaListCard(
                                                    item = item,
                                                    sourceName = state.sourceNames[item.manga.source].orEmpty(),
                                                    onClick = { onClickManga(item.id) },
                                                )
                                            }
                                        }
                                    }
                                }

                                KuroHomeSection.FAVORITES -> {
                                    if (state.totalInLibrary > 0) {
                                        item(key = "section_favorites_header") {
                                            KuroSectionHeader(
                                                title = stringResource(MR.strings.kuro_home_section_favorites),
                                                onClickAction = onClickViewLibrary,
                                            )
                                        }
                                        if (state.categories.isNotEmpty()) {
                                            item(key = "section_favorites_categories") {
                                                LazyRow(
                                                    contentPadding = PaddingValues(horizontal = 16.dp),
                                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                ) {
                                                    item(key = "cat_all") {
                                                        FilterChip(
                                                            selected = state.selectedCategoryId == null,
                                                            onClick = { onSelectCategory(null) },
                                                            label = {
                                                                Text(
                                                                    text = stringResource(
                                                                        MR.strings.kuro_home_all_categories,
                                                                    ),
                                                                )
                                                            },
                                                        )
                                                    }
                                                    items(
                                                        items = state.categories,
                                                        key = { "cat_${it.id}" },
                                                    ) { category ->
                                                        FilterChip(
                                                            selected = state.selectedCategoryId == category.id,
                                                            onClick = { onSelectCategory(category.id) },
                                                            label = { Text(category.name) },
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                        val favSlice = state.favorites.take(18)
                                        if (state.displayMode == KuroHomeDisplayMode.GRID) {
                                            val columns = state.coverSize.columns
                                            val rows = favSlice.chunked(columns)
                                            items(
                                                items = rows,
                                                key = { row -> "fav_row_${row.first().id}" },
                                            ) { rowItems ->
                                                KuroGridRow(
                                                    items = rowItems,
                                                    columns = columns,
                                                    onClickManga = onClickManga,
                                                )
                                            }
                                        } else {
                                            items(
                                                items = favSlice,
                                                key = { "fav_list_${it.id}" },
                                            ) { item ->
                                                KuroMangaListCard(
                                                    item = item,
                                                    sourceName = state.sourceNames[item.manga.source].orEmpty(),
                                                    onClick = { onClickManga(item.id) },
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
        }
    }
}

@Composable
private fun KuroFilterBar(
    state: KuroHomeState,
    onSelectGenre: (String?) -> Unit,
    onSelectStatus: (MangaStatus?) -> Unit,
    onSelectLanguage: (String?) -> Unit,
    onSelectSource: (Long?) -> Unit,
    onClearFilters: () -> Unit,
    onGlobalSearch: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            item(key = "filter_genre") {
                KuroDropdownFilterChip(
                    label = state.selectedGenre ?: stringResource(MR.strings.kuro_home_filter_genre),
                    selected = state.selectedGenre != null,
                    enabled = state.availableGenres.isNotEmpty(),
                    options = state.availableGenres.map { it to it },
                    onSelect = onSelectGenre,
                )
            }
            item(key = "filter_status") {
                val statusLabel = state.selectedStatus?.let { statusDisplayName(it) }
                    ?: stringResource(MR.strings.kuro_home_filter_status)
                KuroDropdownFilterChip(
                    label = statusLabel,
                    selected = state.selectedStatus != null,
                    enabled = state.availableStatuses.isNotEmpty(),
                    options = state.availableStatuses.map { it to statusDisplayName(it) },
                    onSelect = onSelectStatus,
                )
            }
            item(key = "filter_language") {
                KuroDropdownFilterChip(
                    label = state.selectedLanguage?.uppercase()
                        ?: stringResource(MR.strings.kuro_home_filter_language),
                    selected = state.selectedLanguage != null,
                    enabled = state.availableLanguages.isNotEmpty(),
                    options = state.availableLanguages.map { it to it.uppercase() },
                    onSelect = onSelectLanguage,
                )
            }
            item(key = "filter_source") {
                val selectedSourceName = state.availableSources
                    .firstOrNull { it.id == state.selectedSourceId }
                    ?.name
                    ?: stringResource(MR.strings.kuro_home_filter_source)
                KuroDropdownFilterChip(
                    label = selectedSourceName,
                    selected = state.selectedSourceId != null,
                    enabled = state.availableSources.isNotEmpty(),
                    options = state.availableSources.map { it.id to it.name },
                    onSelect = onSelectSource,
                )
            }
            if (state.activeFilterCount > 0) {
                item(key = "filter_clear") {
                    FilterChip(
                        selected = false,
                        onClick = onClearFilters,
                        label = { Text(stringResource(MR.strings.kuro_home_clear_filters)) },
                        leadingIcon = {
                            Icon(
                                imageVector = MaterialSymbols.Rounded.Close,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                        },
                    )
                }
            }
        }

        if (!state.searchQuery.isNullOrBlank()) {
            OutlinedButton(
                onClick = onGlobalSearch,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
            ) {
                Icon(
                    imageVector = MaterialSymbols.Rounded.TravelExplore,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(stringResource(MR.strings.kuro_home_search_global))
            }
        }
    }
}

@Composable
private fun <T> KuroDropdownFilterChip(
    label: String,
    selected: Boolean,
    enabled: Boolean,
    options: List<Pair<T, String>>,
    onSelect: (T?) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }

    Box {
        FilterChip(
            selected = selected,
            onClick = { if (enabled) expanded = true },
            enabled = enabled,
            label = {
                Text(
                    text = label,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            },
            trailingIcon = {
                Icon(
                    imageVector = MaterialSymbols.Rounded.KeyboardArrowDown,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
            },
        )
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
        ) {
            if (selected) {
                DropdownMenuItem(
                    text = { Text(stringResource(MR.strings.kuro_home_all_categories)) },
                    onClick = {
                        expanded = false
                        onSelect(null)
                    },
                )
            }
            options.forEach { (value, title) ->
                DropdownMenuItem(
                    text = { Text(title) },
                    onClick = {
                        expanded = false
                        onSelect(value)
                    },
                )
            }
        }
    }
}

@Composable
private fun KuroSearchResultsHeader(
    count: Int,
    query: String?,
    onGlobalSearch: (String) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = stringResource(MR.strings.kuro_home_results_count, count),
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        if (!query.isNullOrBlank()) {
            TextButton(onClick = { onGlobalSearch(query) }) {
                Text(stringResource(MR.strings.kuro_home_search_global))
            }
        }
    }
}

@Composable
private fun KuroHeroResumeWidget(
    item: KuroContinueItem,
    onClickManga: () -> Unit,
    onClickResume: () -> Unit,
) {
    val brush = Brush.horizontalGradient(
        colors = listOf(
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
            MaterialTheme.colorScheme.surfaceContainerHigh,
        ),
    )
    ElevatedCard(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        shape = RoundedCornerShape(20.dp),
        onClick = onClickManga,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(brush)
                .padding(14.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            MangaCover.Book(
                data = item.history.coverData,
                modifier = Modifier.width(82.dp),
                shape = RoundedCornerShape(12.dp),
                onClick = onClickManga,
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = stringResource(MR.strings.kuro_home_section_continue),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = item.history.title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                if (item.history.chapterNumber > -1) {
                    Text(
                        text = stringResource(
                            MR.strings.kuro_home_chapter_fmt,
                            formatChapterNumber(item.history.chapterNumber),
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                val lib = item.libraryManga
                if (lib != null && lib.totalChapters > 0) {
                    val progress = (lib.readCount.toFloat() / lib.totalChapters.toFloat()).coerceIn(0f, 1f)
                    LinearProgressIndicator(
                        progress = { progress },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(CircleShape),
                    )
                }
                Spacer(modifier = Modifier.height(2.dp))
                Button(
                    onClick = onClickResume,
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                ) {
                    Icon(
                        imageVector = MaterialSymbols.RoundedFilled.PlayArrow,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(stringResource(MR.strings.kuro_home_resume))
                }
            }
        }
    }
}

@Composable
private fun KuroStatsAndShortcutsWidget(
    totalInLibrary: Int,
    totalUnread: Long,
    totalCompleted: Int,
    showRecommendationsChip: Boolean,
    showReleaseRadarChip: Boolean,
    showMomentsChip: Boolean,
    showMoodShelvesChip: Boolean,
    showRouletteChip: Boolean,
    onClickHistory: () -> Unit,
    onClickUpdates: () -> Unit,
    onClickDownloads: () -> Unit,
    onClickCategories: () -> Unit,
    onClickStats: () -> Unit,
    onClickRecommendations: () -> Unit,
    onClickGenreExplorer: () -> Unit,
    onClickReleaseRadar: () -> Unit,
    onClickMoments: () -> Unit,
    onClickMoodShelves: () -> Unit,
    onClickRoulette: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            KuroStatCard(
                value = totalInLibrary.toString(),
                label = stringResource(MR.strings.kuro_home_stat_library),
                modifier = Modifier.weight(1f),
            )
            KuroStatCard(
                value = totalUnread.toString(),
                label = stringResource(MR.strings.kuro_home_stat_unread),
                modifier = Modifier.weight(1f),
            )
            KuroStatCard(
                value = totalCompleted.toString(),
                label = stringResource(MR.strings.kuro_home_stat_completed),
                modifier = Modifier.weight(1f),
            )
        }

        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            item(key = "quick_history") {
                KuroQuickJumpChip(
                    label = stringResource(MR.strings.history),
                    icon = MaterialSymbols.Rounded.Schedule,
                    onClick = onClickHistory,
                )
            }
            item(key = "quick_updates") {
                KuroQuickJumpChip(
                    label = stringResource(MR.strings.label_recent_updates),
                    icon = MaterialSymbols.Rounded.CollectionsBookmark,
                    onClick = onClickUpdates,
                )
            }
            item(key = "quick_downloads") {
                KuroQuickJumpChip(
                    label = stringResource(MR.strings.label_download_queue),
                    icon = MaterialSymbols.Rounded.Download,
                    onClick = onClickDownloads,
                )
            }
            item(key = "quick_categories") {
                KuroQuickJumpChip(
                    label = stringResource(MR.strings.categories),
                    icon = MaterialSymbols.AutoMirroredRounded.Label,
                    onClick = onClickCategories,
                )
            }
            item(key = "quick_stats") {
                KuroQuickJumpChip(
                    label = stringResource(MR.strings.label_stats),
                    icon = MaterialSymbols.Rounded.QueryStats,
                    onClick = onClickStats,
                )
            }
            if (showRecommendationsChip) {
                item(key = "quick_recommendations") {
                    KuroQuickJumpPainterChip(
                        label = stringResource(MR.strings.kuro_rec_title),
                        iconRes = R.drawable.ic_kuro_sparkles,
                        onClick = onClickRecommendations,
                    )
                }
            }
            item(key = "quick_genres") {
                KuroQuickJumpChip(
                    label = stringResource(MR.strings.kuro_genre_explorer_short),
                    icon = MaterialSymbols.Rounded.TravelExplore,
                    onClick = onClickGenreExplorer,
                )
            }
            if (showReleaseRadarChip) {
                item(key = "quick_radar") {
                    KuroQuickJumpChip(
                        label = stringResource(MR.strings.kuro_radar_title),
                        icon = MaterialSymbols.Rounded.CalendarMonth,
                        onClick = onClickReleaseRadar,
                    )
                }
            }
            if (showMoodShelvesChip) {
                item(key = "quick_moods") {
                    KuroQuickJumpChip(
                        label = stringResource(MR.strings.kuro_mood_title),
                        icon = MaterialSymbols.Rounded.CollectionsBookmark,
                        onClick = onClickMoodShelves,
                    )
                }
            }
            if (showRouletteChip) {
                item(key = "quick_roulette") {
                    KuroQuickJumpChip(
                        label = stringResource(MR.strings.kuro_roulette_title),
                        icon = MaterialSymbols.Rounded.Autorenew,
                        onClick = onClickRoulette,
                    )
                }
            }
            if (showMomentsChip) {
                item(key = "quick_moments") {
                    KuroQuickJumpChip(
                        label = stringResource(MR.strings.kuro_moments_title),
                        icon = MaterialSymbols.Rounded.Photo,
                        onClick = onClickMoments,
                    )
                }
            }
        }
    }
}

@Composable
private fun KuroQuickJumpPainterChip(
    label: String,
    iconRes: Int,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = CircleShape,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(
                painter = painterResource(iconRes),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(16.dp),
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun KuroHomeRecommendedCard(
    item: KuroRecommendedManga,
    onClick: () -> Unit,
    onToggleLike: () -> Unit,
    onToggleDislike: () -> Unit,
) {
    ElevatedCard(
        modifier = Modifier
            .width(148.dp)
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(14.dp),
    ) {
        Column(
            modifier = Modifier.padding(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Box(modifier = Modifier.fillMaxWidth()) {
                MangaCover.Book(
                    data = item.manga.asMangaCover(),
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(10.dp),
                    onClick = onClick,
                )
                Surface(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(6.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.92f),
                    shape = CircleShape,
                ) {
                    Text(
                        text = stringResource(MR.strings.kuro_rec_match_percent, item.matchPercent),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                    )
                }
            }
            Text(
                text = item.manga.title,
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.SemiBold,
                maxLines = 2,
                minLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = recommendationReasonText(item.reason),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            KuroLikeDislikeRow(
                isLiked = item.isLiked,
                isDisliked = item.isDisliked,
                onToggleLike = onToggleLike,
                onToggleDislike = onToggleDislike,
            )
        }
    }
}

@Composable
private fun KuroRecommendedEmptyCard(
    onClickDiscover: () -> Unit,
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_kuro_sparkles),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp),
                )
                Text(
                    text = stringResource(MR.strings.kuro_rec_empty_subtitle),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            OutlinedButton(
                onClick = onClickDiscover,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(stringResource(MR.strings.kuro_rec_discover_more))
            }
        }
    }
}

@Composable
private fun KuroStatCard(
    value: String,
    label: String,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        shape = RoundedCornerShape(16.dp),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun KuroQuickJumpChip(
    label: String,
    icon: ImageVector,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = CircleShape,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(16.dp),
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun KuroSectionHeader(
    title: String,
    onClickAction: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
        )
        TextButton(onClick = onClickAction) {
            Text(stringResource(MR.strings.kuro_home_view_all))
            Spacer(modifier = Modifier.width(4.dp))
            Icon(
                imageVector = MaterialSymbols.AutoMirroredRounded.ArrowForward,
                contentDescription = null,
                modifier = Modifier.size(16.dp),
            )
        }
    }
}

@Composable
private fun KuroContinueGridCard(
    item: KuroContinueItem,
    width: Dp,
    onClickCover: () -> Unit,
    onClickResume: () -> Unit,
) {
    Column(
        modifier = Modifier
            .width(width)
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClickCover),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(MangaCover.Book.ratio),
        ) {
            MangaCover.Book(
                data = item.history.coverData,
                modifier = Modifier.fillMaxSize(),
                shape = RoundedCornerShape(12.dp),
                onClick = onClickCover,
            )
            FilledTonalIconButton(
                onClick = onClickResume,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(6.dp)
                    .size(34.dp),
            ) {
                Icon(
                    imageVector = MaterialSymbols.RoundedFilled.PlayArrow,
                    contentDescription = stringResource(MR.strings.kuro_home_resume),
                    modifier = Modifier.size(18.dp),
                )
            }
        }
        Text(
            text = item.history.title,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.SemiBold,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        if (item.history.chapterNumber > -1) {
            Text(
                text = stringResource(
                    MR.strings.kuro_home_chapter_fmt,
                    formatChapterNumber(item.history.chapterNumber),
                ),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun KuroContinueListCard(
    item: KuroContinueItem,
    onClickCover: () -> Unit,
    onClickResume: () -> Unit,
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = RoundedCornerShape(14.dp),
        onClick = onClickCover,
    ) {
        Row(
            modifier = Modifier.padding(10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            MangaCover.Book(
                data = item.history.coverData,
                modifier = Modifier.width(52.dp),
                shape = RoundedCornerShape(8.dp),
                onClick = onClickCover,
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = item.history.title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (item.history.chapterNumber > -1) {
                    Text(
                        text = stringResource(
                            MR.strings.kuro_home_chapter_fmt,
                            formatChapterNumber(item.history.chapterNumber),
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            FilledTonalIconButton(onClick = onClickResume) {
                Icon(
                    imageVector = MaterialSymbols.RoundedFilled.PlayArrow,
                    contentDescription = stringResource(MR.strings.kuro_home_resume),
                )
            }
        }
    }
}

@Composable
private fun KuroGridRow(
    items: List<LibraryManga>,
    columns: Int,
    onClickManga: (Long) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        items.forEach { item ->
            KuroLibraryCard(
                item = item,
                modifier = Modifier.weight(1f),
                onClick = { onClickManga(item.id) },
            )
        }
        repeat(columns - items.size) {
            Spacer(modifier = Modifier.weight(1f))
        }
    }
}

@Composable
private fun KuroLibraryCard(
    item: LibraryManga,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(MangaCover.Book.ratio),
        ) {
            MangaCover.Book(
                data = item.manga.asMangaCover(),
                modifier = Modifier.fillMaxSize(),
                shape = RoundedCornerShape(12.dp),
                onClick = onClick,
            )
            if (item.unreadCount > 0) {
                Surface(
                    color = MaterialTheme.colorScheme.secondary,
                    contentColor = MaterialTheme.colorScheme.onSecondary,
                    shape = RoundedCornerShape(6.dp),
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(6.dp),
                ) {
                    Text(
                        text = item.unreadCount.toString(),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                    )
                }
            }
        }
        Text(
            text = item.manga.title,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.Medium,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun KuroMangaListCard(
    item: LibraryManga,
    sourceName: String,
    onClick: () -> Unit,
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = RoundedCornerShape(14.dp),
        onClick = onClick,
    ) {
        Row(
            modifier = Modifier.padding(10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            MangaCover.Book(
                data = item.manga.asMangaCover(),
                modifier = Modifier.width(54.dp),
                shape = RoundedCornerShape(8.dp),
                onClick = onClick,
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = item.manga.title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                val subtitle = listOfNotNull(
                    sourceName.takeIf { it.isNotBlank() },
                    statusDisplayName(item.manga.status),
                ).joinToString(" • ")
                if (subtitle.isNotBlank()) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            if (item.unreadCount > 0) {
                Surface(
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                    shape = CircleShape,
                ) {
                    Text(
                        text = stringResource(MR.strings.kuro_home_unread_count, item.unreadCount.toInt()),
                        style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    )
                }
            }
        }
    }
}

private fun KuroCoverSize.horizontalCardWidth(): Dp = when (this) {
    KuroCoverSize.SMALL -> 104.dp
    KuroCoverSize.MEDIUM -> 124.dp
    KuroCoverSize.LARGE -> 150.dp
}

@Composable
private fun statusDisplayName(status: MangaStatus): String = when (status) {
    MangaStatus.Ongoing -> stringResource(MR.strings.ongoing)
    MangaStatus.Completed -> stringResource(MR.strings.completed)
    MangaStatus.Licensed -> stringResource(MR.strings.licensed)
    MangaStatus.PublishingFinished -> stringResource(MR.strings.publishing_finished)
    MangaStatus.Cancelled -> stringResource(MR.strings.cancelled)
    MangaStatus.OnHiatus -> stringResource(MR.strings.on_hiatus)
    MangaStatus.Dropped -> stringResource(MR.strings.dropped)
    MangaStatus.Upcoming -> stringResource(MR.strings.upcoming)
    else -> stringResource(MR.strings.unknown)
}
