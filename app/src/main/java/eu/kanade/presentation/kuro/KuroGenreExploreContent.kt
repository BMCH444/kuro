package eu.kanade.presentation.kuro

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import eu.kanade.domain.kuro.KURO_GENRES
import eu.kanade.domain.kuro.KuroCanonicalGenre
import eu.kanade.domain.kuro.KuroCrossSourceGenreMatcher
import eu.kanade.domain.kuro.KuroGenreChipState
import eu.kanade.domain.kuro.KuroGenreOrder
import eu.kanade.domain.kuro.KuroGenreStatusFilter
import eu.kanade.domain.kuro.KuroSavedGenreSearch
import eu.kanade.domain.kuro.KuroSourceGenre
import eu.kanade.presentation.browse.components.InLibraryBadge
import eu.kanade.presentation.components.AdaptiveSheet
import eu.kanade.presentation.components.AppBar
import eu.kanade.presentation.components.AppBarActions
import eu.kanade.presentation.manga.components.MangaCover
import eu.kanade.tachiyomi.ui.kuro.KuroGenreExploreState
import eu.kanade.tachiyomi.ui.kuro.KuroGenreQuery
import eu.kanade.tachiyomi.ui.kuro.KuroGenreResult
import eu.kanade.tachiyomi.ui.kuro.KuroGenreSource
import eu.kanade.tachiyomi.ui.kuro.KuroGenreSourceStatus
import mihon.icons.materialsymbols.MaterialSymbols
import mihon.icons.materialsymbols.rounded.Add
import mihon.icons.materialsymbols.rounded.BookmarkAdd
import mihon.icons.materialsymbols.rounded.Check
import mihon.icons.materialsymbols.rounded.Close
import mihon.icons.materialsymbols.rounded.KeyboardArrowDown
import mihon.icons.materialsymbols.rounded.Search
import mihon.icons.materialsymbols.rounded.Tune
import tachiyomi.domain.manga.model.Manga
import tachiyomi.domain.manga.model.asMangaCover
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.components.MoonLoadingIndicator
import tachiyomi.presentation.core.components.material.Scaffold
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.screens.EmptyScreen
import tachiyomi.presentation.core.screens.EmptyScreenAction

@Composable
fun KuroGenreExploreContent(
    state: KuroGenreExploreState,
    onNavigateUp: () -> Unit,
    onOpenSavedSearch: (KuroSavedGenreSearch) -> Unit,
    onDeleteSavedSearch: (String) -> Unit,
    onSaveSearch: (String) -> Unit,
    onSearch: (KuroGenreQuery) -> Unit,
    onSelectSource: (Long?) -> Unit,
    onRetrySource: (Long) -> Unit,
    onLookInside: (Long) -> Unit,
    onLoadMore: () -> Unit,
    onClickManga: (Manga) -> Unit,
    onAddSources: () -> Unit,
) {
    var showSources by rememberSaveable { mutableStateOf(false) }
    var showFilters by rememberSaveable { mutableStateOf(false) }
    var showSaveDialog by rememberSaveable { mutableStateOf(false) }
    var resultToOpen by remember { mutableStateOf<KuroGenreResult?>(null) }
    val query = state.query
    val title = query?.let { queryLabel(it) } ?: stringResource(MR.strings.kuro_genre_explorer_title)

    Scaffold(
        topBar = { scrollBehavior ->
            AppBar(
                title = title,
                subtitle = stringResource(MR.strings.kuro_genre_everywhere),
                navigateUp = onNavigateUp,
                actions = {
                    val saveAction = AppBar.Action(
                        title = stringResource(MR.strings.kuro_genre_save_search),
                        icon = MaterialSymbols.Rounded.BookmarkAdd,
                        onClick = { showSaveDialog = true },
                    )
                    val filterAction = AppBar.Action(
                        title = stringResource(MR.strings.action_filter),
                        icon = MaterialSymbols.Rounded.Tune,
                        onClick = { showFilters = true },
                    )
                    AppBarActions(listOfNotNull(saveAction.takeIf { query != null }, filterAction))
                },
                scrollBehavior = scrollBehavior,
            )
        },
    ) { contentPadding ->
        // The results that are leaving keep what they showed until the animation ends
        AnimatedContent(targetState = state, contentKey = { it.query }, label = "genre_page") { shownState ->
            val shownQuery = shownState.query
            if (shownQuery == null) {
                GenreShelf(
                    state = shownState,
                    contentPadding = contentPadding,
                    onSearch = onSearch,
                    onOpenSavedSearch = onOpenSavedSearch,
                    onDeleteSavedSearch = onDeleteSavedSearch,
                )
            } else {
                GenreResults(
                    state = shownState,
                    contentPadding = contentPadding,
                    onSelectSource = onSelectSource,
                    onShowSources = { showSources = true },
                    onChangeGenres = { genres -> onSearch(shownQuery.copy(included = genres)) },
                    onLoadMore = onLoadMore,
                    onRetry = { onSearch(shownQuery) },
                    onAddSources = onAddSources,
                    onClickResult = { result ->
                        if (result.mangas.size > 1) resultToOpen = result else onClickManga(result.mangas.first())
                    },
                )
            }
        }
    }

    if (showFilters) {
        GenreFilterSheet(
            initialQuery = query ?: KuroGenreQuery(),
            genres = state.genres,
            sourceGenres = state.sourceGenres,
            onApply = {
                showFilters = false
                onSearch(it)
            },
            onDismissRequest = { showFilters = false },
        )
    }
    if (showSources && query != null) {
        SearchedSourcesSheet(
            state = state,
            onRetrySource = onRetrySource,
            onLookInside = onLookInside,
            onDismissRequest = { showSources = false },
        )
    }
    if (showSaveDialog) {
        SaveSearchDialog(
            suggestedName = title,
            onSave = {
                showSaveDialog = false
                onSaveSearch(it)
            },
            onDismissRequest = { showSaveDialog = false },
        )
    }
    resultToOpen?.let { result ->
        KuroSourceChoiceSheet(
            result = result,
            sourceName = { id -> state.sources.find { it.source.id == id }?.source?.name.orEmpty() },
            onClickManga = {
                resultToOpen = null
                onClickManga(it)
            },
            onDismissRequest = { resultToOpen = null },
        )
    }
}

@Composable
private fun genreLabel(genre: String): String {
    val known = remember(genre) { KURO_GENRES.find { it.id == genre } }
    return known?.let { stringResource(it.labelRes) } ?: genre
}

@Composable
private fun queryLabel(query: KuroGenreQuery): String {
    val genres = query.included.map { genreLabel(it) }
    val minChapters = query.minChapters.takeIf { it > 0 }
        ?.let { stringResource(MR.strings.kuro_genre_min_chapters_label, it) }
    return when {
        genres.isNotEmpty() -> listOfNotNull(genres.joinToString(" + "), minChapters).joinToString(" • ")
        minChapters != null -> minChapters
        query.text.isNotBlank() -> query.text
        else -> stringResource(MR.strings.kuro_genre_explorer_title)
    }
}

@Composable
private fun GenreShelf(
    state: KuroGenreExploreState,
    contentPadding: PaddingValues,
    onSearch: (KuroGenreQuery) -> Unit,
    onOpenSavedSearch: (KuroSavedGenreSearch) -> Unit,
    onDeleteSavedSearch: (String) -> Unit,
) {
    var filter by rememberSaveable { mutableStateOf("") }
    var included by rememberSaveable { mutableStateOf(emptySet<String>()) }
    var excluded by rememberSaveable { mutableStateOf(emptySet<String>()) }
    val chosen = KuroGenreQuery(included = included, excluded = excluded)
    val toggle: (String) -> Unit = { genre ->
        val changed = chosen.cycle(genre)
        included = changed.included
        excluded = changed.excluded
    }
    val normalizedFilter = remember(filter) { KuroCrossSourceGenreMatcher.normalizeToken(filter) }
    val matches = state.genres.filter { it.matches(normalizedFilter) }
    val sourceGenreMatches = state.sourceGenres.filter { it.matches(normalizedFilter) }

    Box(modifier = Modifier.fillMaxSize()) {
        LazyVerticalGrid(
            columns = GridCells.Adaptive(150.dp),
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = 16.dp,
                top = contentPadding.calculateTopPadding() + 8.dp,
                end = 16.dp,
                bottom = contentPadding.calculateBottomPadding() + if (chosen.hasCriteria) 96.dp else 24.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item(key = "search", span = { GridItemSpan(maxLineSpan) }) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    GenreFindField(value = filter, onValueChange = { filter = it })
                    Text(
                        text = stringResource(MR.strings.kuro_genre_tap_hint),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            if (state.savedSearches.isNotEmpty() && filter.isEmpty()) {
                item(key = "saved", span = { GridItemSpan(maxLineSpan) }) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(state.savedSearches, key = { it.id }) { saved ->
                            InputChip(
                                selected = false,
                                onClick = { onOpenSavedSearch(saved) },
                                label = { Text(text = saved.name, maxLines = 1) },
                                trailingIcon = {
                                    Icon(
                                        imageVector = MaterialSymbols.Rounded.Close,
                                        contentDescription = stringResource(MR.strings.action_delete),
                                        modifier = Modifier
                                            .size(18.dp)
                                            .clickable(role = Role.Button) { onDeleteSavedSearch(saved.id) },
                                    )
                                },
                            )
                        }
                    }
                }
            }
            items(matches, key = { it.id }) { genre ->
                KuroGenreTile(
                    genre = genre,
                    chipState = chosen.stateOf(genre.id),
                    onClick = { toggle(genre.id) },
                    modifier = Modifier
                        .animateItem()
                        .fillMaxWidth(),
                )
            }
            if (sourceGenreMatches.isNotEmpty()) {
                item(key = "source_genres", span = { GridItemSpan(maxLineSpan) }) {
                    SourceGenres(genres = sourceGenreMatches, query = chosen, onToggle = toggle)
                }
            }
            if (normalizedFilter.isNotEmpty() && matches.isEmpty() && sourceGenreMatches.isEmpty()) {
                item(key = "custom", span = { GridItemSpan(maxLineSpan) }) {
                    Button(onClick = { onSearch(chosen.copy(included = included + filter.trim())) }) {
                        Text(text = stringResource(MR.strings.kuro_genre_search_custom, filter.trim()))
                    }
                }
            }
        }
        if (chosen.hasCriteria) {
            Button(
                onClick = { onSearch(chosen) },
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(horizontal = 16.dp)
                    .padding(bottom = contentPadding.calculateBottomPadding() + 16.dp)
                    .fillMaxWidth()
                    .height(52.dp),
            ) {
                Text(text = stringResource(MR.strings.kuro_genre_show_results))
            }
        }
    }
}

@Composable
private fun KuroCanonicalGenre.matches(normalizedFilter: String): Boolean {
    val label = KuroCrossSourceGenreMatcher.normalizeToken(stringResource(labelRes))
    return normalizedFilter in label || normalizedAliases.any { normalizedFilter in it }
}

private fun KuroSourceGenre.matches(normalizedFilter: String): Boolean {
    return normalizedFilter in KuroCrossSourceGenreMatcher.normalizeToken(label)
}

@Composable
private fun GenreFindField(value: String, onValueChange: (String) -> Unit) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        singleLine = true,
        shape = CircleShape,
        placeholder = { Text(text = stringResource(MR.strings.kuro_genre_find)) },
        leadingIcon = { Icon(imageVector = MaterialSymbols.Rounded.Search, contentDescription = null) },
        trailingIcon = {
            if (value.isNotEmpty()) {
                IconButton(onClick = { onValueChange("") }) {
                    Icon(
                        imageVector = MaterialSymbols.Rounded.Close,
                        contentDescription = stringResource(MR.strings.action_reset),
                    )
                }
            }
        },
        modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
private fun SourceGenres(
    genres: List<KuroSourceGenre>,
    query: KuroGenreQuery,
    onToggle: (String) -> Unit,
) {
    var showAll by rememberSaveable { mutableStateOf(false) }
    Column(
        modifier = Modifier.padding(top = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            text = stringResource(MR.strings.kuro_genre_from_sources),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
        )
        GenreChips {
            genres.take(if (showAll) genres.size else FEW_SOURCE_GENRES).forEach { genre ->
                GenreChip(
                    label = genre.label,
                    chipState = query.stateOf(genre.label),
                    onClick = { onToggle(genre.label) },
                )
            }
            if (!showAll && genres.size > FEW_SOURCE_GENRES) {
                TextButton(onClick = { showAll = true }) { Text(text = stringResource(MR.strings.manga_info_expand)) }
            }
        }
    }
}

@Composable
private fun GenreChips(content: @Composable () -> Unit) {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        content()
    }
}

/** A genre as a coloured card, with its icon showing faintly in the corner. */
@Composable
fun KuroGenreTile(
    genre: KuroCanonicalGenre,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    chipState: KuroGenreChipState = KuroGenreChipState.OFF,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val look = kuroGenreLook(genre.id)
    Box(
        modifier = modifier
            .height(GenreTileHeight)
            .kuroSpringPress(interactionSource)
            .clip(GenreTileShape)
            .background(look.brush, alpha = if (chipState == KuroGenreChipState.EXCLUDE) 0.35f else 1f)
            .then(
                if (chipState == KuroGenreChipState.INCLUDE) {
                    Modifier.border(3.dp, MaterialTheme.colorScheme.onSurface, GenreTileShape)
                } else {
                    Modifier
                },
            )
            .clickable(interactionSource = interactionSource, indication = null, role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.CenterStart,
    ) {
        Icon(
            imageVector = look.icon,
            contentDescription = null,
            tint = Color.White.copy(alpha = 0.32f),
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .offset(x = 6.dp, y = 6.dp)
                .rotate(-12f)
                .size(GenreTileHeight),
        )
        Text(
            text = stringResource(genre.labelRes),
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = if (chipState == KuroGenreChipState.EXCLUDE) MaterialTheme.colorScheme.onSurface else Color.White,
            textDecoration = if (chipState == KuroGenreChipState.EXCLUDE) TextDecoration.LineThrough else null,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(start = 14.dp, end = 44.dp),
        )
    }
}

@Composable
private fun GenreResults(
    state: KuroGenreExploreState,
    contentPadding: PaddingValues,
    onSelectSource: (Long?) -> Unit,
    onShowSources: () -> Unit,
    onChangeGenres: (Set<String>) -> Unit,
    onLoadMore: () -> Unit,
    onRetry: () -> Unit,
    onAddSources: () -> Unit,
    onClickResult: (KuroGenreResult) -> Unit,
) {
    if (state.sources.isEmpty() && !state.isLoading) {
        EmptyScreen(
            stringRes = MR.strings.kuro_browse_no_sources_title,
            modifier = Modifier.padding(contentPadding),
            actions = listOf(
                EmptyScreenAction(
                    stringRes = MR.strings.kuro_browse_install_extensions,
                    icon = MaterialSymbols.Rounded.Add,
                    onClick = onAddSources,
                ),
            ),
        )
        return
    }

    val results = state.visibleResults
    // Opening titles to count their chapters is slow and heavy on the sources, so it doesn't run on its own
    val asksBeforeMore = results.isEmpty() || (state.query?.minChapters ?: 0) > 0
    val fullWidth: (Int) -> GridItemSpan = { GridItemSpan(it) }
    key(state.query) {
        LazyVerticalGrid(
            columns = GridCells.Adaptive(104.dp),
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = 12.dp,
                top = contentPadding.calculateTopPadding() + 8.dp,
                end = 12.dp,
                bottom = contentPadding.calculateBottomPadding() + 24.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (state.sources.isNotEmpty()) {
                item(key = "sources", span = { fullWidth(maxLineSpan) }) {
                    ResultSources(
                        state = state,
                        onSelectSource = onSelectSource,
                        onShowSources = onShowSources,
                    )
                }
            }
            // Both items come at once, as the list would stay on the second one if the first came later
            val included = state.query?.included.orEmpty()
            if (state.sources.isNotEmpty() && included.isNotEmpty()) {
                item(key = "narrowing", span = { fullWidth(maxLineSpan) }) {
                    NarrowingGenres(
                        included = included,
                        suggested = state.narrowingGenres,
                        onChangeGenres = onChangeGenres,
                    )
                }
            }
            itemsIndexed(results, key = { _, result -> result.mangas.first().id }) { index, result ->
                val isNearEnd = index >= results.size - LOAD_MORE_DISTANCE
                if (isNearEnd && state.canLoadMore && !state.isLoading && !asksBeforeMore) {
                    LaunchedEffect(results.size) { onLoadMore() }
                }
                KuroResultItem(
                    result = result,
                    sourceName = state.sources.find { it.source.id == result.mangas.first().source }?.source?.name,
                    onClick = { onClickResult(result) },
                    modifier = Modifier.animateItem(),
                )
            }
            when {
                results.isEmpty() && state.isLoading -> items(SKELETON_COUNT) {
                    KuroSkeletonBox(
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(MangaCover.Book.ratio),
                        shape = CoverShape,
                        brush = rememberKuroShimmerBrush(),
                    )
                }
                state.canLoadMore && !state.isLoading && asksBeforeMore -> {
                    item(key = "more", span = { fullWidth(maxLineSpan) }) {
                        Button(onClick = onLoadMore) {
                            Text(text = stringResource(MR.strings.kuro_genre_look_further))
                        }
                    }
                }
                results.isEmpty() -> item(key = "empty", span = { fullWidth(maxLineSpan) }) {
                    KuroDiscoverMessage(
                        text = stringResource(
                            if (state.failedCount > 0) {
                                MR.strings.kuro_genre_unreachable
                            } else {
                                MR.strings.kuro_genre_nowhere
                            },
                        ),
                        onRetry = onRetry,
                        onOpenWebView = null,
                    )
                }
                state.isLoading -> item(key = "loading", span = { fullWidth(maxLineSpan) }) {
                    Box(modifier = Modifier.padding(16.dp), contentAlignment = Alignment.Center) {
                        MoonLoadingIndicator()
                    }
                }
            }
        }
    }
}

@Composable
private fun ResultSources(
    state: KuroGenreExploreState,
    onSelectSource: (Long?) -> Unit,
    onShowSources: () -> Unit,
) {
    Column(
        modifier = Modifier.animateContentSize(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (state.answeredCount < state.sources.size) {
            val progress by animateFloatAsState(
                targetValue = state.answeredCount / state.sources.size.toFloat(),
                label = "genre_progress",
            )
            LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth())
        }
        SearchSummary(state = state, onClick = onShowSources)
        if (state.sourcesWithResults.size > 1) {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item(key = "all") {
                    FilterChip(
                        selected = state.selectedSourceId == null,
                        onClick = { onSelectSource(null) },
                        label = { Text(text = stringResource(MR.strings.all)) },
                    )
                }
                items(state.sourcesWithResults, key = { it.source.id }) { item ->
                    FilterChip(
                        selected = state.selectedSourceId == item.source.id,
                        onClick = { onSelectSource(item.source.id) },
                        leadingIcon = {
                            KuroCompactSourceIcon(sourceId = item.source.id, isLocal = false, size = 20.dp)
                        },
                        label = { Text(text = item.source.name, maxLines = 1) },
                    )
                }
            }
        }
    }
}

/** The genres in use when they can be taken off again, then the ones to add for fewer but closer titles. */
@Composable
private fun NarrowingGenres(
    included: Set<String>,
    suggested: List<String>,
    onChangeGenres: (Set<String>) -> Unit,
) {
    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        if (included.size > 1) {
            items(included.toList(), key = { it }) { genre ->
                InputChip(
                    selected = true,
                    onClick = { onChangeGenres(included - genre) },
                    label = { Text(text = genreLabel(genre)) },
                    trailingIcon = {
                        Icon(
                            imageVector = MaterialSymbols.Rounded.Close,
                            contentDescription = stringResource(MR.strings.action_remove),
                            modifier = Modifier.size(18.dp),
                        )
                    },
                )
            }
        }
        items(suggested, key = { it }) { genre ->
            AssistChip(
                onClick = { onChangeGenres(included + genre) },
                label = { Text(text = genreLabel(genre)) },
                leadingIcon = {
                    Icon(
                        imageVector = MaterialSymbols.Rounded.Add,
                        contentDescription = stringResource(MR.strings.action_add),
                        modifier = Modifier.size(18.dp),
                    )
                },
            )
        }
    }
}

/** What the search came to, opening the list of every source and how it went there. */
@Composable
private fun SearchSummary(state: KuroGenreExploreState, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        shape = CoverShape,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.padding(start = 16.dp, top = 10.dp, end = 12.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(
                        MR.strings.kuro_genre_found_on,
                        state.results.size,
                        state.sourcesWithResults.size,
                        state.sources.size,
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                )
                val problems = listOfNotNull(
                    state.unsupportedCount.takeIf { it > 0 }
                        ?.let { stringResource(MR.strings.kuro_genre_cannot_filter, it) },
                    state.failedCount.takeIf { it > 0 }
                        ?.let { stringResource(MR.strings.kuro_genre_no_answer, it) },
                )
                if (problems.isNotEmpty()) {
                    Text(
                        text = problems.joinToString(" • "),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }
            Icon(imageVector = MaterialSymbols.Rounded.KeyboardArrowDown, contentDescription = null)
        }
    }
}

@Composable
private fun SearchedSourcesSheet(
    state: KuroGenreExploreState,
    onRetrySource: (Long) -> Unit,
    onLookInside: (Long) -> Unit,
    onDismissRequest: () -> Unit,
) {
    AdaptiveSheet(onDismissRequest = onDismissRequest) {
        LazyColumn(contentPadding = PaddingValues(vertical = 16.dp)) {
            if (state.unsupportedCount > 0) {
                item(key = "hint") {
                    Text(
                        text = stringResource(MR.strings.kuro_genre_look_inside_hint),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
                    )
                }
            }
            items(state.sources, key = { it.source.id }) { item ->
                SearchedSourceItem(
                    item = item,
                    onRetry = { onRetrySource(item.source.id) },
                    onLookInside = { onLookInside(item.source.id) },
                )
            }
        }
    }
}

@Composable
private fun SearchedSourceItem(
    item: KuroGenreSource,
    onRetry: () -> Unit,
    onLookInside: () -> Unit,
) {
    val missing = item.missingGenres.map { genreLabel(it) } +
        listOfNotNull(stringResource(MR.strings.status).takeIf { item.isMissingStatus })
    val cannotFilterBy = stringResource(MR.strings.kuro_genre_missing_filters, missing.joinToString())
    val found = stringResource(MR.strings.kuro_genre_titles_found, item.resultCount)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        KuroCompactSourceIcon(sourceId = item.source.id, isLocal = false, size = 40.dp)
        Column(modifier = Modifier.weight(1f)) {
            Text(text = item.source.name, style = MaterialTheme.typography.bodyLarge)
            Text(
                text = when (item.status) {
                    KuroGenreSourceStatus.Loading -> stringResource(MR.strings.loading)
                    KuroGenreSourceStatus.Unsupported -> cannotFilterBy
                    KuroGenreSourceStatus.LookingInside -> stringResource(MR.strings.kuro_genre_looking_inside)
                    KuroGenreSourceStatus.Failed -> stringResource(MR.strings.kuro_genre_source_failed)
                    KuroGenreSourceStatus.LookedInside -> found
                    KuroGenreSourceStatus.HasMore, KuroGenreSourceStatus.Finished -> when {
                        missing.isEmpty() || item.isLookedInside -> found
                        else -> "$found • $cannotFilterBy"
                    }
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        when (item.status) {
            KuroGenreSourceStatus.Unsupported -> TextButton(onClick = onLookInside) {
                Text(text = stringResource(MR.strings.kuro_genre_look_inside))
            }
            KuroGenreSourceStatus.LookedInside -> TextButton(onClick = onLookInside) {
                Text(text = stringResource(MR.strings.kuro_genre_look_further))
            }
            KuroGenreSourceStatus.Failed -> TextButton(onClick = onRetry) {
                Text(text = stringResource(MR.strings.action_retry))
            }
            KuroGenreSourceStatus.Loading, KuroGenreSourceStatus.LookingInside ->
                CircularProgressIndicator(modifier = Modifier.size(24.dp), strokeWidth = 2.dp)
            KuroGenreSourceStatus.HasMore, KuroGenreSourceStatus.Finished -> Unit
        }
    }
}

/** A title that was found, with the source it is on or how many have it. */
@Composable
internal fun KuroResultItem(
    result: KuroGenreResult,
    sourceName: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val manga = result.mangas.first()
    val interactionSource = remember { MutableInteractionSource() }
    Column(
        modifier = modifier
            .kuroSpringPress(interactionSource)
            .clickable(interactionSource = interactionSource, indication = null, role = Role.Button, onClick = onClick),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box {
            MangaCover.Book(
                data = manga.asMangaCover(),
                shape = CoverShape,
                modifier = Modifier.fillMaxWidth(),
            )
            Box(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(6.dp)
                    .clip(BadgeShape),
            ) {
                InLibraryBadge(enabled = result.mangas.any { it.favorite })
            }
            val badge = when {
                result.sourceCount > 1 -> stringResource(MR.strings.kuro_genre_on_sources, result.sourceCount)
                else -> sourceName.orEmpty()
            }
            Surface(
                shape = CircleShape,
                color = Color.Black.copy(alpha = 0.72f),
                contentColor = Color.White,
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(6.dp),
            ) {
                Text(
                    text = badge,
                    style = MaterialTheme.typography.labelSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                )
            }
        }
        Text(
            text = manga.title,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.Medium,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
internal fun KuroSourceChoiceSheet(
    result: KuroGenreResult,
    sourceName: (Long) -> String,
    onClickManga: (Manga) -> Unit,
    onDismissRequest: () -> Unit,
) {
    AdaptiveSheet(onDismissRequest = onDismissRequest) {
        Column(
            modifier = Modifier
                .verticalScroll(rememberScrollState())
                .padding(vertical = 16.dp),
        ) {
            Text(
                text = stringResource(MR.strings.kuro_genre_choose_source),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
            )
            result.mangas.forEach { manga ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(role = Role.Button) { onClickManga(manga) }
                        .padding(horizontal = 20.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    KuroCompactSourceIcon(sourceId = manga.source, isLocal = false, size = 40.dp)
                    Column(modifier = Modifier.weight(1f)) {
                        Text(text = sourceName(manga.source), style = MaterialTheme.typography.bodyLarge)
                        Text(
                            text = manga.title,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Box(modifier = Modifier.clip(BadgeShape)) {
                        InLibraryBadge(enabled = manga.favorite)
                    }
                }
            }
        }
    }
}

@Composable
private fun GenreFilterSheet(
    initialQuery: KuroGenreQuery,
    genres: List<KuroCanonicalGenre>,
    sourceGenres: List<KuroSourceGenre>,
    onApply: (KuroGenreQuery) -> Unit,
    onDismissRequest: () -> Unit,
) {
    var query by remember { mutableStateOf(initialQuery) }
    var filter by rememberSaveable { mutableStateOf("") }
    var showAll by rememberSaveable { mutableStateOf(false) }
    val normalizedFilter = KuroCrossSourceGenreMatcher.normalizeToken(filter)
    val knownIds = genres.filter { it.matches(normalizedFilter) }.map { it.id }
    val sourceLabels = sourceGenres.filter { it.matches(normalizedFilter) }.map { it.label }
    val isShort = normalizedFilter.isEmpty() && !showAll
    // What is chosen already stays in reach, even when it would not be offered
    val chosen = initialQuery.included + initialQuery.excluded + query.included + query.excluded
    val offered = if (isShort) knownIds.take(FEW_GENRES) else knownIds + sourceLabels
    val shownGenres = (chosen.takeIf { normalizedFilter.isEmpty() }.orEmpty() + offered).distinct()

    AdaptiveSheet(onDismissRequest = onDismissRequest) {
        Column(
            modifier = Modifier
                .verticalScroll(rememberScrollState())
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text(
                text = stringResource(MR.strings.kuro_genre_tap_hint),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            GenreFindField(value = filter, onValueChange = { filter = it })
            GenreChips {
                shownGenres.forEach { genre ->
                    GenreChip(
                        label = genreLabel(genre),
                        chipState = query.stateOf(genre),
                        onClick = { query = query.cycle(genre) },
                    )
                }
                if (isShort) {
                    TextButton(onClick = { showAll = true }) {
                        Text(text = stringResource(MR.strings.manga_info_expand))
                    }
                }
            }
            Text(text = stringResource(MR.strings.action_sort), style = MaterialTheme.typography.titleSmall)
            GenreChips {
                KuroGenreOrder.entries.forEach { order ->
                    FilterChip(
                        selected = query.order == order,
                        onClick = { query = query.copy(order = order) },
                        label = {
                            Text(
                                text = stringResource(
                                    when (order) {
                                        KuroGenreOrder.SOURCE_DEFAULT -> MR.strings.label_default
                                        KuroGenreOrder.POPULAR -> MR.strings.popular
                                        KuroGenreOrder.LATEST -> MR.strings.latest
                                        KuroGenreOrder.TOP_RATED -> MR.strings.kuro_genre_top_rated
                                    },
                                ),
                            )
                        },
                    )
                }
            }
            Text(text = stringResource(MR.strings.status), style = MaterialTheme.typography.titleSmall)
            GenreChips {
                KuroGenreStatusFilter.entries.forEach { status ->
                    FilterChip(
                        selected = query.status == status,
                        onClick = { query = query.copy(status = status) },
                        label = {
                            Text(
                                text = stringResource(
                                    when (status) {
                                        KuroGenreStatusFilter.ANY -> MR.strings.all
                                        KuroGenreStatusFilter.ONGOING -> MR.strings.ongoing
                                        KuroGenreStatusFilter.COMPLETED -> MR.strings.completed
                                    },
                                ),
                            )
                        },
                    )
                }
            }
            MinChaptersField(value = query.minChapters, onValueChange = { query = query.copy(minChapters = it) })
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = stringResource(MR.strings.kuro_genre_pinned_only),
                    modifier = Modifier.weight(1f),
                )
                Switch(
                    checked = query.pinnedOnly,
                    onCheckedChange = { query = query.copy(pinnedOnly = it) },
                )
            }
            Button(
                onClick = { onApply(query) },
                enabled = query.hasCriteria,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(text = stringResource(MR.strings.kuro_genre_show_results))
            }
        }
    }
}

/** Zero stands for any number of chapters. */
@Composable
private fun MinChaptersField(value: Int, onValueChange: (Int) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = stringResource(MR.strings.kuro_genre_min_chapters),
            style = MaterialTheme.typography.titleSmall,
        )
        OutlinedTextField(
            value = if (value > 0) value.toString() else "",
            onValueChange = { text -> onValueChange(text.filter(Char::isDigit).take(MAX_DIGITS).toIntOrNull() ?: 0) },
            singleLine = true,
            shape = CircleShape,
            placeholder = { Text(text = stringResource(MR.strings.kuro_genre_min_chapters_hint)) },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            modifier = Modifier.fillMaxWidth(),
        )
        GenreChips {
            MIN_CHAPTERS.forEach { count ->
                FilterChip(
                    selected = value == count,
                    onClick = { onValueChange(if (value == count) 0 else count) },
                    label = { Text(text = "$count+") },
                )
            }
        }
        if (value > 0) {
            Text(
                text = stringResource(MR.strings.kuro_genre_min_chapters_slow),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

private fun KuroGenreQuery.stateOf(genre: String): KuroGenreChipState = when (genre) {
    in included -> KuroGenreChipState.INCLUDE
    in excluded -> KuroGenreChipState.EXCLUDE
    else -> KuroGenreChipState.OFF
}

private fun KuroGenreQuery.cycle(genre: String): KuroGenreQuery = when (genre) {
    in included -> copy(included = included - genre, excluded = excluded + genre)
    in excluded -> copy(excluded = excluded - genre)
    else -> copy(included = included + genre)
}

@Composable
private fun GenreChip(
    label: String,
    chipState: KuroGenreChipState,
    onClick: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = when (chipState) {
            KuroGenreChipState.OFF -> colors.surfaceContainerHighest
            KuroGenreChipState.INCLUDE -> colors.primary
            KuroGenreChipState.EXCLUDE -> colors.errorContainer
        },
    ) {
        Row(
            modifier = Modifier
                .animateContentSize()
                .padding(horizontal = 14.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            if (chipState != KuroGenreChipState.OFF) {
                val isIncluded = chipState == KuroGenreChipState.INCLUDE
                Icon(
                    imageVector = if (isIncluded) MaterialSymbols.Rounded.Check else MaterialSymbols.Rounded.Close,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                )
            }
            Text(text = label, style = MaterialTheme.typography.labelLarge)
        }
    }
}

@Composable
private fun SaveSearchDialog(
    suggestedName: String,
    onSave: (String) -> Unit,
    onDismissRequest: () -> Unit,
) {
    var name by rememberSaveable { mutableStateOf(suggestedName) }
    AlertDialog(
        onDismissRequest = onDismissRequest,
        title = { Text(text = stringResource(MR.strings.kuro_genre_save_dialog_title)) },
        text = {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                singleLine = true,
                label = { Text(text = stringResource(MR.strings.kuro_genre_save_name_hint)) },
            )
        },
        confirmButton = {
            TextButton(enabled = name.isNotBlank(), onClick = { onSave(name) }) {
                Text(text = stringResource(MR.strings.action_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismissRequest) {
                Text(text = stringResource(MR.strings.action_cancel))
            }
        },
    )
}

private val GenreTileHeight = 60.dp
private val GenreTileShape = RoundedCornerShape(18.dp)
private val CoverShape = RoundedCornerShape(14.dp)
private val BadgeShape = RoundedCornerShape(6.dp)

private val MIN_CHAPTERS = listOf(20, 50, 100, 150, 200)
private const val MAX_DIGITS = 4
private const val FEW_GENRES = 12
private const val FEW_SOURCE_GENRES = 30
private const val SKELETON_COUNT = 9
private const val LOAD_MORE_DISTANCE = 6
