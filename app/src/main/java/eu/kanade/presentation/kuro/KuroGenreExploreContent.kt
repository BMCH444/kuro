package eu.kanade.presentation.kuro

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.width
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import eu.kanade.domain.kuro.KuroCrossSourceGenreMatcher
import eu.kanade.domain.kuro.KuroGenreChipState
import eu.kanade.domain.kuro.KuroGenreStatusFilter
import eu.kanade.domain.kuro.KuroSavedGenreSearch
import eu.kanade.domain.kuro.KuroShelfGenre
import eu.kanade.presentation.browse.components.InLibraryBadge
import eu.kanade.presentation.components.AdaptiveSheet
import eu.kanade.presentation.components.AppBar
import eu.kanade.presentation.components.AppBarActions
import eu.kanade.presentation.manga.components.MangaCover
import eu.kanade.tachiyomi.ui.kuro.KuroGenreExploreState
import eu.kanade.tachiyomi.ui.kuro.KuroGenreQuery
import eu.kanade.tachiyomi.ui.kuro.KuroGenreResult
import mihon.icons.materialsymbols.MaterialSymbols
import mihon.icons.materialsymbols.rounded.Add
import mihon.icons.materialsymbols.rounded.BookmarkAdd
import mihon.icons.materialsymbols.rounded.Check
import mihon.icons.materialsymbols.rounded.Close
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
    onOpenGenre: (String) -> Unit,
    onOpenSavedSearch: (KuroSavedGenreSearch) -> Unit,
    onDeleteSavedSearch: (String) -> Unit,
    onSaveSearch: (String) -> Unit,
    onSearch: (KuroGenreQuery) -> Unit,
    onSelectSource: (Long?) -> Unit,
    onLoadMore: () -> Unit,
    onClickManga: (Manga) -> Unit,
    onAddSources: () -> Unit,
) {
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
                    if (query != null) {
                        AppBarActions(
                            listOf(
                                AppBar.Action(
                                    title = stringResource(MR.strings.kuro_genre_save_search),
                                    icon = MaterialSymbols.Rounded.BookmarkAdd,
                                    onClick = { showSaveDialog = true },
                                ),
                                AppBar.Action(
                                    title = stringResource(MR.strings.action_filter),
                                    icon = MaterialSymbols.Rounded.Tune,
                                    onClick = { showFilters = true },
                                ),
                            ),
                        )
                    }
                },
                scrollBehavior = scrollBehavior,
            )
        },
    ) { contentPadding ->
        AnimatedContent(targetState = query, label = "genre_page") { shownQuery ->
            if (shownQuery == null) {
                GenreShelf(
                    state = state,
                    contentPadding = contentPadding,
                    onOpenGenre = onOpenGenre,
                    onOpenSavedSearch = onOpenSavedSearch,
                    onDeleteSavedSearch = onDeleteSavedSearch,
                )
            } else {
                GenreResults(
                    state = state,
                    contentPadding = contentPadding,
                    onSelectSource = onSelectSource,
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

    if (showFilters && query != null) {
        GenreFilterSheet(
            initialQuery = query,
            genres = state.genres,
            onApply = {
                showFilters = false
                onSearch(it)
            },
            onDismissRequest = { showFilters = false },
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
        SourceChoiceSheet(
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
    val known = remember(genre) { KuroCrossSourceGenreMatcher.CANONICAL_GENRES.find { it.id == genre } }
    return known?.let { stringResource(it.labelRes) } ?: genre
}

@Composable
private fun queryLabel(query: KuroGenreQuery): String {
    val genres = query.included.map { genreLabel(it) }
    return when {
        genres.isNotEmpty() -> genres.joinToString(" + ")
        query.text.isNotBlank() -> query.text
        else -> stringResource(MR.strings.kuro_genre_explorer_title)
    }
}

@Composable
private fun GenreShelf(
    state: KuroGenreExploreState,
    contentPadding: PaddingValues,
    onOpenGenre: (String) -> Unit,
    onOpenSavedSearch: (KuroSavedGenreSearch) -> Unit,
    onDeleteSavedSearch: (String) -> Unit,
) {
    var filter by rememberSaveable { mutableStateOf("") }
    val normalizedFilter = remember(filter) { KuroCrossSourceGenreMatcher.normalizeToken(filter) }
    val matches = state.genres.filter { item ->
        val label = KuroCrossSourceGenreMatcher.normalizeToken(stringResource(item.genre.labelRes))
        normalizedFilter in label || item.genre.normalizedAliases.any { normalizedFilter in it }
    }

    LazyVerticalGrid(
        columns = GridCells.Adaptive(150.dp),
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = 16.dp,
            top = contentPadding.calculateTopPadding() + 8.dp,
            end = 16.dp,
            bottom = contentPadding.calculateBottomPadding() + 24.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item(key = "search", span = { GridItemSpan(maxLineSpan) }) {
            OutlinedTextField(
                value = filter,
                onValueChange = { filter = it },
                singleLine = true,
                shape = CircleShape,
                placeholder = { Text(text = stringResource(MR.strings.kuro_genre_find)) },
                leadingIcon = { Icon(imageVector = MaterialSymbols.Rounded.Search, contentDescription = null) },
                trailingIcon = {
                    if (filter.isNotEmpty()) {
                        IconButton(onClick = { filter = "" }) {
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
        items(matches, key = { it.genre.id }) { item ->
            KuroGenreTile(
                item = item,
                onClick = { onOpenGenre(item.genre.id) },
                modifier = Modifier
                    .animateItem()
                    .fillMaxWidth()
                    .height(92.dp),
            )
        }
        if (filter.isNotBlank() && matches.isEmpty()) {
            item(key = "custom", span = { GridItemSpan(maxLineSpan) }) {
                Button(onClick = { onOpenGenre(filter) }) {
                    Text(text = stringResource(MR.strings.kuro_genre_search_custom, filter.trim()))
                }
            }
        }
    }
}

/** A genre as a coloured card, with a cover from the library leaning in its corner. */
@Composable
fun KuroGenreTile(
    item: KuroShelfGenre,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    coverWidth: Dp = 58.dp,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val hue = remember(item.genre.id) {
        val position = KuroCrossSourceGenreMatcher.CANONICAL_GENRES.indexOfFirst { it.id == item.genre.id }
        (position * HUE_STEP) % 360f
    }
    Box(
        modifier = modifier
            .kuroSpringPress(interactionSource)
            .clip(GenreTileShape)
            .background(
                Brush.linearGradient(
                    listOf(
                        Color.hsv(hue, saturation = 0.62f, value = 0.62f),
                        Color.hsv((hue + 28f) % 360f, saturation = 0.75f, value = 0.3f),
                    ),
                ),
            )
            .clickable(interactionSource = interactionSource, indication = null, role = Role.Button, onClick = onClick),
    ) {
        if (item.cover != null) {
            MangaCover.Book(
                data = item.cover,
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .offset(x = coverWidth * 0.18f, y = coverWidth * 0.28f)
                    .rotate(18f)
                    .width(coverWidth),
            )
        }
        Text(
            text = stringResource(item.genre.labelRes),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = Color.White,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(start = 14.dp, top = 12.dp, end = coverWidth * 0.8f),
        )
    }
}

@Composable
private fun GenreResults(
    state: KuroGenreExploreState,
    contentPadding: PaddingValues,
    onSelectSource: (Long?) -> Unit,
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
                    ResultSources(state = state, onSelectSource = onSelectSource)
                }
            }
            itemsIndexed(results, key = { _, result -> result.mangas.first().id }) { index, result ->
                if (index >= results.size - LOAD_MORE_DISTANCE && state.canLoadMore && !state.isLoading) {
                    LaunchedEffect(results.size) { onLoadMore() }
                }
                ResultItem(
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
                results.isEmpty() -> item(key = "empty", span = { fullWidth(maxLineSpan) }) {
                    KuroDiscoverMessage(
                        text = stringResource(
                            if (state.hasFailedSources) {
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
        Text(
            text = stringResource(
                MR.strings.kuro_genre_found_on,
                state.results.size,
                state.sourcesWithResults.size,
                state.sources.size,
            ),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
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

@Composable
private fun ResultItem(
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
                    .padding(6.dp),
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
private fun SourceChoiceSheet(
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
                    InLibraryBadge(enabled = manga.favorite)
                }
            }
        }
    }
}

@Composable
private fun GenreFilterSheet(
    initialQuery: KuroGenreQuery,
    genres: List<KuroShelfGenre>,
    onApply: (KuroGenreQuery) -> Unit,
    onDismissRequest: () -> Unit,
) {
    var query by remember { mutableStateOf(initialQuery) }
    val knownIds = genres.map { it.genre.id }
    val customGenres = (initialQuery.included + initialQuery.excluded).filterNot { it in knownIds }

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
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                (customGenres + knownIds).forEach { genre ->
                    GenreChip(
                        label = genreLabel(genre),
                        chipState = when (genre) {
                            in query.included -> KuroGenreChipState.INCLUDE
                            in query.excluded -> KuroGenreChipState.EXCLUDE
                            else -> KuroGenreChipState.OFF
                        },
                        onClick = { query = query.cycle(genre) },
                    )
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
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
                enabled = query.included.isNotEmpty() || query.status != KuroGenreStatusFilter.ANY,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(text = stringResource(MR.strings.kuro_genre_show_results))
            }
        }
    }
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

private val GenreTileShape = RoundedCornerShape(18.dp)
private val CoverShape = RoundedCornerShape(14.dp)

// Keeps neighbouring genres far apart on the colour wheel
private const val HUE_STEP = 137.5f
private const val SKELETON_COUNT = 9
private const val LOAD_MORE_DISTANCE = 6
