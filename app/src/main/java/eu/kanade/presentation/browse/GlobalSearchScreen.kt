package eu.kanade.presentation.browse

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import eu.kanade.domain.kuro.KuroContentType
import eu.kanade.presentation.browse.components.GlobalSearchCardRow
import eu.kanade.presentation.browse.components.GlobalSearchErrorResultItem
import eu.kanade.presentation.browse.components.GlobalSearchLoadingResultItem
import eu.kanade.presentation.browse.components.GlobalSearchResultItem
import eu.kanade.presentation.components.AdaptiveSheet
import eu.kanade.presentation.components.SearchToolbar
import eu.kanade.presentation.kuro.KuroCompactSourceIcon
import eu.kanade.presentation.kuro.KuroResultItem
import eu.kanade.presentation.kuro.KuroSkeletonBox
import eu.kanade.presentation.kuro.KuroSourceChoiceSheet
import eu.kanade.presentation.kuro.rememberKuroShimmerBrush
import eu.kanade.presentation.manga.components.MangaCover
import eu.kanade.tachiyomi.source.Source
import eu.kanade.tachiyomi.ui.browse.source.globalsearch.SearchItemResult
import eu.kanade.tachiyomi.ui.browse.source.globalsearch.SearchViewModel
import eu.kanade.tachiyomi.ui.browse.source.globalsearch.SourceFilter
import eu.kanade.tachiyomi.ui.kuro.KuroGenreResult
import eu.kanade.tachiyomi.util.system.LocaleHelper
import mihon.icons.materialsymbols.MaterialSymbols
import mihon.icons.materialsymbols.rounded.KeyboardArrowDown
import tachiyomi.domain.manga.model.Manga
import tachiyomi.domain.manga.model.asMangaCover
import tachiyomi.domain.source.model.legacyLang
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.components.material.Scaffold
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.util.plus
import tachiyomi.source.local.isLocal

/** One search through the library and every source, where a title found on several of them shows once. */
@Composable
fun GlobalSearchScreen(
    state: SearchViewModel.State,
    searchedType: KuroContentType?,
    libraryMatches: List<Manga>,
    results: List<KuroGenreResult>,
    navigateUp: () -> Unit,
    onChangeSearchQuery: (String?) -> Unit,
    onSearch: (String) -> Unit,
    onSelectType: (KuroContentType?) -> Unit,
    onChangeSearchFilter: (SourceFilter) -> Unit,
    onClickSource: (Source) -> Unit,
    onClickItem: (Manga) -> Unit,
) {
    var showsSources by rememberSaveable { mutableStateOf(false) }
    var resultToOpen by remember { mutableStateOf<KuroGenreResult?>(null) }

    Scaffold(
        topBar = { scrollBehavior ->
            Column(modifier = Modifier.background(MaterialTheme.colorScheme.surface)) {
                Box {
                    SearchToolbar(
                        searchQuery = state.searchQuery,
                        onChangeSearchQuery = onChangeSearchQuery,
                        placeholderText = stringResource(MR.strings.kuro_search_everything),
                        onSearch = onSearch,
                        onClickCloseSearch = navigateUp,
                        navigateUp = navigateUp,
                        scrollBehavior = scrollBehavior,
                    )
                    if (state.progress in 1..<state.total) {
                        LinearProgressIndicator(
                            progress = { state.progress / state.total.toFloat() },
                            modifier = Modifier.align(Alignment.BottomStart).fillMaxWidth(),
                        )
                    }
                }
                SearchScopes(
                    searchedType = searchedType,
                    onSelectType = onSelectType,
                    isPinnedOnly = state.sourceFilter == SourceFilter.PinnedOnly,
                    onTogglePinnedOnly = { isPinnedOnly ->
                        onChangeSearchFilter(if (isPinnedOnly) SourceFilter.PinnedOnly else SourceFilter.All)
                    },
                )
            }
        },
    ) { contentPadding ->
        LazyVerticalGrid(
            columns = GridCells.Adaptive(104.dp),
            modifier = Modifier.fillMaxSize(),
            contentPadding = contentPadding + PaddingValues(horizontal = 12.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (libraryMatches.isNotEmpty()) {
                item(key = "library", span = { GridItemSpan(maxLineSpan) }) {
                    LibraryMatches(mangas = libraryMatches, onClickItem = onClickItem)
                }
            }
            if (state.total > 0) {
                item(key = "sources", span = { GridItemSpan(maxLineSpan) }) {
                    SearchedSourcesLine(state = state, onClick = { showsSources = true })
                }
            }
            items(results, key = { it.mangas.first().id }) { result ->
                KuroResultItem(
                    result = result,
                    sourceName = state.items.keys.find { it.id == result.mangas.first().source }?.name,
                    onClick = {
                        if (result.mangas.size > 1) resultToOpen = result else onClickItem(result.mangas.first())
                    },
                    modifier = Modifier.animateItem(),
                )
            }
            if (results.isEmpty() && state.total > 0) {
                if (state.progress < state.total) {
                    items(SKELETON_COUNT) {
                        KuroSkeletonBox(
                            modifier = Modifier.fillMaxWidth().aspectRatio(MangaCover.Book.ratio),
                            shape = RoundedCornerShape(14.dp),
                            brush = rememberKuroShimmerBrush(),
                        )
                    }
                } else if (libraryMatches.isEmpty()) {
                    item(key = "empty", span = { GridItemSpan(maxLineSpan) }) {
                        Text(
                            text = stringResource(MR.strings.no_results_found),
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(vertical = 48.dp),
                        )
                    }
                }
            }
        }
    }

    if (showsSources) {
        SearchedSourcesSheet(
            state = state,
            onClickSource = {
                showsSources = false
                onClickSource(it)
            },
            onDismissRequest = { showsSources = false },
        )
    }
    resultToOpen?.let { result ->
        KuroSourceChoiceSheet(
            result = result,
            sourceName = { id -> state.items.keys.find { it.id == id }?.name.orEmpty() },
            onClickManga = {
                resultToOpen = null
                onClickItem(it)
            },
            onDismissRequest = { resultToOpen = null },
        )
    }
}

@Composable
private fun SearchScopes(
    searchedType: KuroContentType?,
    onSelectType: (KuroContentType?) -> Unit,
    isPinnedOnly: Boolean,
    onTogglePinnedOnly: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        (listOf(null) + KuroContentType.entries).forEach { type ->
            FilterChip(
                selected = searchedType == type,
                onClick = { onSelectType(type) },
                label = { Text(stringResource(type?.titleRes ?: MR.strings.all)) },
            )
        }
        FilterChip(
            selected = isPinnedOnly,
            onClick = { onTogglePinnedOnly(!isPinnedOnly) },
            label = { Text(stringResource(MR.strings.pinned_sources)) },
        )
    }
}

@Composable
private fun LibraryMatches(mangas: List<Manga>, onClickItem: (Manga) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = stringResource(MR.strings.kuro_search_in_library),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
        )
        LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            items(mangas, key = { it.id }) { manga ->
                Column(
                    modifier = Modifier.width(92.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    MangaCover.Book(
                        data = manga.asMangaCover(),
                        shape = RoundedCornerShape(14.dp),
                        onClick = { onClickItem(manga) },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Text(
                        text = manga.title,
                        style = MaterialTheme.typography.bodySmall,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

/** How many sources answered, opening the list of them. */
@Composable
private fun SearchedSourcesLine(state: SearchViewModel.State, onClick: () -> Unit) {
    val failedCount = state.items.values.count { it is SearchItemResult.Error }
    val answered = stringResource(MR.strings.kuro_search_sources_answered, state.progress - failedCount, state.total)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onClick)
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = if (failedCount == 0) {
                answered
            } else {
                "$answered • ${stringResource(MR.strings.kuro_genre_no_answer, failedCount)}"
            },
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f),
        )
        Icon(imageVector = MaterialSymbols.Rounded.KeyboardArrowDown, contentDescription = null)
    }
}

@Composable
private fun SearchedSourcesSheet(
    state: SearchViewModel.State,
    onClickSource: (Source) -> Unit,
    onDismissRequest: () -> Unit,
) {
    AdaptiveSheet(onDismissRequest = onDismissRequest) {
        LazyColumn(contentPadding = PaddingValues(vertical = 16.dp)) {
            items(state.items.toList(), key = { (source, _) -> source.id }) { (source, result) ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(role = Role.Button) { onClickSource(source) }
                        .padding(horizontal = 20.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    KuroCompactSourceIcon(sourceId = source.id, isLocal = source.isLocal(), size = 36.dp)
                    Column(modifier = Modifier.weight(1f)) {
                        Text(text = source.name, style = MaterialTheme.typography.titleSmall)
                        Text(
                            text = when (result) {
                                SearchItemResult.Loading -> stringResource(MR.strings.loading)
                                is SearchItemResult.Error ->
                                    result.throwable.message ?: stringResource(MR.strings.kuro_genre_source_failed)
                                is SearchItemResult.Success ->
                                    stringResource(MR.strings.kuro_genre_titles_found, result.result.size)
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = if (result is SearchItemResult.Error) {
                                MaterialTheme.colorScheme.error
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}

private const val SKELETON_COUNT = 9

@Composable
internal fun GlobalSearchContent(
    items: Map<Source, SearchItemResult>,
    contentPadding: PaddingValues,
    getManga: @Composable (Manga) -> State<Manga>,
    onClickSource: (Source) -> Unit,
    onClickItem: (Manga) -> Unit,
    onLongClickItem: (Manga) -> Unit,
    fromSourceId: Long? = null,
) {
    LazyColumn(
        contentPadding = contentPadding,
    ) {
        items.forEach { (source, result) ->
            item(key = source.id) {
                GlobalSearchResultItem(
                    title = fromSourceId?.let {
                        "▶ ${source.name}".takeIf { source.id == fromSourceId }
                    } ?: source.name,
                    subtitle = LocaleHelper.getLocalizedDisplayName(source.legacyLang),
                    onClick = { onClickSource(source) },
                    modifier = Modifier.animateItem(),
                ) {
                    when (result) {
                        SearchItemResult.Loading -> {
                            GlobalSearchLoadingResultItem()
                        }
                        is SearchItemResult.Success -> {
                            GlobalSearchCardRow(
                                titles = result.result,
                                getManga = getManga,
                                onClick = onClickItem,
                                onLongClick = onLongClickItem,
                            )
                        }
                        is SearchItemResult.Error -> {
                            GlobalSearchErrorResultItem(message = result.throwable.message)
                        }
                    }
                }
            }
        }
    }
}
