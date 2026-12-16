package eu.kanade.presentation.kuro

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import eu.kanade.domain.kuro.KuroCrossSourceGenreMatcher
import eu.kanade.domain.kuro.KuroGenreChipState
import eu.kanade.domain.kuro.KuroGenreStatusFilter
import eu.kanade.domain.kuro.KuroSavedGenreSearch
import eu.kanade.presentation.components.AppBar
import eu.kanade.presentation.components.AppBarActions
import eu.kanade.presentation.manga.components.MangaCover
import eu.kanade.tachiyomi.R
import eu.kanade.tachiyomi.source.Source
import eu.kanade.tachiyomi.ui.kuro.KuroGenreExploreState
import eu.kanade.tachiyomi.ui.kuro.KuroGenreSourceEntry
import eu.kanade.tachiyomi.ui.kuro.KuroGenreSourceStatus
import mihon.icons.materialsymbols.MaterialSymbols
import mihon.icons.materialsymbols.automirroredrounded.ArrowForward
import mihon.icons.materialsymbols.automirroredroundedfilled.ViewList
import mihon.icons.materialsymbols.rounded.BookmarkAdd
import mihon.icons.materialsymbols.rounded.Check
import mihon.icons.materialsymbols.rounded.Close
import mihon.icons.materialsymbols.rounded.FilterList
import mihon.icons.materialsymbols.rounded.Search
import mihon.icons.materialsymbols.rounded.TravelExplore
import mihon.icons.materialsymbols.roundedfilled.Bookmark
import mihon.icons.materialsymbols.roundedfilled.ViewModule
import tachiyomi.domain.manga.model.Manga
import tachiyomi.domain.manga.model.asMangaCover
import tachiyomi.domain.source.model.legacyLang
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.components.material.Scaffold
import tachiyomi.presentation.core.i18n.stringResource

@Composable
fun KuroGenreExploreContent(
    state: KuroGenreExploreState,
    snackbarHostState: SnackbarHostState = remember { SnackbarHostState() },
    onNavigateUp: () -> Unit,
    onQueryChange: (String) -> Unit,
    onToggleGenre: (String) -> Unit,
    onAddCustomGenre: (String) -> Unit,
    onSelectStatus: (KuroGenreStatusFilter) -> Unit,
    onTogglePinnedOnly: () -> Unit,
    onToggleViewMode: () -> Unit,
    onClearAll: () -> Unit,
    onExecuteSearch: () -> Unit,
    onSaveSearch: (String) -> Unit = {},
    onApplySavedSearch: (KuroSavedGenreSearch) -> Unit = {},
    onDeleteSavedSearch: (String) -> Unit = {},
    onClickManga: (Long) -> Unit,
    onClickOpenSource: (Long) -> Unit,
) {
    var filtersExpanded by rememberSaveable { mutableStateOf(true) }
    var showSaveDialog by rememberSaveable { mutableStateOf(false) }

    Scaffold(
        topBar = { scrollBehavior ->
            AppBar(
                title = stringResource(MR.strings.kuro_genre_explorer_title),
                navigateUp = onNavigateUp,
                actions = {
                    val actions = buildList {
                        add(
                            AppBar.Action(
                                title = stringResource(MR.strings.action_filter),
                                icon = MaterialSymbols.Rounded.FilterList,
                                onClick = { filtersExpanded = !filtersExpanded },
                            ),
                        )
                        add(
                            AppBar.Action(
                                title = stringResource(
                                    if (state.unifiedGridMode) {
                                        MR.strings.kuro_genre_view_grouped
                                    } else {
                                        MR.strings.kuro_genre_view_unified
                                    },
                                ),
                                icon = if (state.unifiedGridMode) {
                                    MaterialSymbols.AutoMirroredRoundedFilled.ViewList
                                } else {
                                    MaterialSymbols.RoundedFilled.ViewModule
                                },
                                onClick = onToggleViewMode,
                            ),
                        )
                        if (state.activeSelectionCount > 0 || state.hasSearched || state.searchQuery.isNotBlank()) {
                            add(
                                AppBar.Action(
                                    title = stringResource(MR.strings.kuro_genre_clear),
                                    icon = MaterialSymbols.Rounded.Close,
                                    onClick = onClearAll,
                                ),
                            )
                        }
                    }
                    AppBarActions(actions)
                },
                scrollBehavior = scrollBehavior,
            )
        },
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
    ) { contentPadding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = 16.dp,
                top = contentPadding.calculateTopPadding() + 8.dp,
                end = 16.dp,
                bottom = contentPadding.calculateBottomPadding() + 24.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item(key = "genre_controls") {
                AnimatedVisibility(visible = filtersExpanded) {
                    GenreControlsCard(
                        state = state,
                        onQueryChange = onQueryChange,
                        onToggleGenre = onToggleGenre,
                        onAddCustomGenre = onAddCustomGenre,
                        onSelectStatus = onSelectStatus,
                        onTogglePinnedOnly = onTogglePinnedOnly,
                        onExecuteSearch = {
                            onExecuteSearch()
                        },
                        onRequestSaveSearch = { showSaveDialog = true },
                        onApplySavedSearch = onApplySavedSearch,
                        onDeleteSavedSearch = onDeleteSavedSearch,
                    )
                }
            }

            if (state.hasSearched) {
                item(key = "progress_summary") {
                    GenreProgressBanner(state = state)
                }
            }

            if (!state.hasSearched) {
                item(key = "initial_prompt") {
                    GenreEmptyPromptCard()
                }
            } else if (state.unifiedGridMode) {
                val merged = state.entries
                    .mapNotNull { entry ->
                        val ok = entry.status as? KuroGenreSourceStatus.Success ?: return@mapNotNull null
                        ok.mangas.map { manga -> entry.source to manga }
                    }
                    .flatten()
                    .distinctBy { (_, manga) -> manga.id }

                if (merged.isEmpty() && !state.isSearching) {
                    item(key = "unified_empty") {
                        Text(
                            text = stringResource(MR.strings.kuro_genre_no_results),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 24.dp),
                            textAlign = TextAlign.Center,
                        )
                    }
                } else {
                    val rows = merged.chunked(3)
                    items(
                        items = rows,
                        key = { row -> "grid_row_${row.first().second.id}" },
                    ) { rowItems ->
                        UnifiedMangaGridRow(
                            items = rowItems,
                            onClickManga = onClickManga,
                        )
                    }
                }
            } else {
                val visibleEntries = state.entries.filter {
                    it.status !is KuroGenreSourceStatus.Unsupported
                }
                items(
                    items = visibleEntries,
                    key = { "src_${it.source.id}" },
                ) { entry ->
                    SourceGenreResultCard(
                        entry = entry,
                        onClickManga = onClickManga,
                        onClickOpenSource = { onClickOpenSource(entry.source.id) },
                    )
                }
            }
        }
    }

    if (showSaveDialog) {
        val suggestedName = buildList {
            state.includedGenres.take(2).forEach { id ->
                val genre = KuroCrossSourceGenreMatcher.CANONICAL_GENRES.firstOrNull { it.id == id }
                add(if (genre != null) stringResource(genre.labelRes) else id)
            }
            if (isEmpty() && state.searchQuery.isNotBlank()) {
                add(state.searchQuery.trim())
            }
        }.joinToString(" + ").ifBlank { stringResource(MR.strings.kuro_genre_saved_title) }
        var nameInput by remember(showSaveDialog) { mutableStateOf(suggestedName) }

        AlertDialog(
            onDismissRequest = { showSaveDialog = false },
            title = { Text(stringResource(MR.strings.kuro_genre_save_dialog_title)) },
            text = {
                OutlinedTextField(
                    value = nameInput,
                    onValueChange = { nameInput = it },
                    singleLine = true,
                    label = { Text(stringResource(MR.strings.kuro_genre_save_name_hint)) },
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {
                TextButton(
                    enabled = nameInput.isNotBlank(),
                    onClick = {
                        onSaveSearch(nameInput)
                        showSaveDialog = false
                    },
                ) {
                    Text(stringResource(MR.strings.kuro_genre_save_search))
                }
            },
            dismissButton = {
                TextButton(onClick = { showSaveDialog = false }) {
                    Text(stringResource(MR.strings.action_cancel))
                }
            },
        )
    }
}

@Composable
private fun GenreControlsCard(
    state: KuroGenreExploreState,
    onQueryChange: (String) -> Unit,
    onToggleGenre: (String) -> Unit,
    onAddCustomGenre: (String) -> Unit,
    onSelectStatus: (KuroGenreStatusFilter) -> Unit,
    onTogglePinnedOnly: () -> Unit,
    onExecuteSearch: () -> Unit,
    onRequestSaveSearch: () -> Unit,
    onApplySavedSearch: (KuroSavedGenreSearch) -> Unit,
    onDeleteSavedSearch: (String) -> Unit,
) {
    KuroGlassCard(highlightBorder = state.activeSelectionCount > 0) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (state.savedSearches.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = stringResource(MR.strings.kuro_genre_saved_title),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(state.savedSearches, key = { it.id }) { saved ->
                            AssistChip(
                                onClick = { onApplySavedSearch(saved) },
                                leadingIcon = {
                                    Icon(
                                        imageVector = MaterialSymbols.RoundedFilled.Bookmark,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(16.dp),
                                    )
                                },
                                label = { Text(text = saved.name, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                trailingIcon = {
                                    Icon(
                                        imageVector = MaterialSymbols.Rounded.Close,
                                        contentDescription = stringResource(MR.strings.kuro_genre_clear),
                                        modifier = Modifier
                                            .size(16.dp)
                                            .clickable { onDeleteSavedSearch(saved.id) },
                                    )
                                },
                            )
                        }
                    }
                }
            }
            OutlinedTextField(
                value = state.searchQuery,
                onValueChange = onQueryChange,
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                placeholder = {
                    Text(
                        text = stringResource(MR.strings.kuro_genre_search_field_hint),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                leadingIcon = {
                    Icon(
                        imageVector = MaterialSymbols.Rounded.Search,
                        contentDescription = null,
                    )
                },
                trailingIcon = {
                    if (state.searchQuery.isNotEmpty()) {
                        IconButton(onClick = { onQueryChange("") }) {
                            Icon(
                                imageVector = MaterialSymbols.Rounded.Close,
                                contentDescription = stringResource(MR.strings.kuro_genre_clear),
                            )
                        }
                    }
                },
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { onExecuteSearch() }),
                modifier = Modifier.fillMaxWidth(),
            )

            val trimmedQuery = state.searchQuery.trim()
            val queryNorm = KuroCrossSourceGenreMatcher.normalizeToken(trimmedQuery)
            val exactCanonical = if (trimmedQuery.isNotEmpty()) {
                KuroCrossSourceGenreMatcher.resolveCanonicalId(trimmedQuery)
            } else {
                null
            }

            if (trimmedQuery.length >= 2 && exactCanonical == null) {
                AssistChip(
                    onClick = { onAddCustomGenre(trimmedQuery) },
                    label = { Text(stringResource(MR.strings.kuro_genre_add_custom, trimmedQuery)) },
                )
            }

            Text(
                text = stringResource(MR.strings.kuro_genre_tap_hint),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                state.customGenres.forEach { customTag ->
                    val chipState = when (customTag) {
                        in state.includedGenres -> KuroGenreChipState.INCLUDE
                        in state.excludedGenres -> KuroGenreChipState.EXCLUDE
                        else -> KuroGenreChipState.OFF
                    }
                    TriStateGenrePill(
                        label = customTag,
                        chipState = chipState,
                        onClick = { onToggleGenre(customTag) },
                    )
                }

                KuroCrossSourceGenreMatcher.CANONICAL_GENRES.forEach { genre ->
                    val label = stringResource(genre.labelRes)
                    val isSelected = genre.id in state.includedGenres || genre.id in state.excludedGenres
                    val matchesFilter = queryNorm.isEmpty() ||
                        KuroCrossSourceGenreMatcher.normalizeToken(label).contains(queryNorm) ||
                        genre.normalizedAliases.any { it.contains(queryNorm) }
                    if (isSelected || matchesFilter) {
                        val chipState = when (genre.id) {
                            in state.includedGenres -> KuroGenreChipState.INCLUDE
                            in state.excludedGenres -> KuroGenreChipState.EXCLUDE
                            else -> KuroGenreChipState.OFF
                        }
                        TriStateGenrePill(
                            label = label,
                            chipState = chipState,
                            onClick = { onToggleGenre(genre.id) },
                        )
                    }
                }
            }

            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                item(key = "status_any") {
                    FilterChip(
                        selected = state.statusFilter == KuroGenreStatusFilter.ANY,
                        onClick = { onSelectStatus(KuroGenreStatusFilter.ANY) },
                        label = { Text(stringResource(MR.strings.kuro_genre_status_any)) },
                    )
                }
                item(key = "status_ongoing") {
                    FilterChip(
                        selected = state.statusFilter == KuroGenreStatusFilter.ONGOING,
                        onClick = { onSelectStatus(KuroGenreStatusFilter.ONGOING) },
                        label = { Text(stringResource(MR.strings.ongoing)) },
                    )
                }
                item(key = "status_completed") {
                    FilterChip(
                        selected = state.statusFilter == KuroGenreStatusFilter.COMPLETED,
                        onClick = { onSelectStatus(KuroGenreStatusFilter.COMPLETED) },
                        label = { Text(stringResource(MR.strings.completed)) },
                    )
                }
                item(key = "scope_pinned") {
                    FilterChip(
                        selected = state.pinnedOnly,
                        onClick = onTogglePinnedOnly,
                        label = {
                            Text(
                                stringResource(
                                    if (state.pinnedOnly) {
                                        MR.strings.kuro_genre_pinned_only
                                    } else {
                                        MR.strings.kuro_genre_all_sources
                                    },
                                ),
                            )
                        },
                    )
                }
            }

            val canSearch = state.activeSelectionCount > 0 || state.searchQuery.isNotBlank()
            val btnLabel = if (state.activeSelectionCount > 0) {
                stringResource(MR.strings.kuro_genre_search_action, state.activeSelectionCount)
            } else {
                stringResource(MR.strings.kuro_genre_search_action_empty)
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                KuroGradientPillButton(
                    text = btnLabel,
                    onClick = onExecuteSearch,
                    icon = MaterialSymbols.Rounded.TravelExplore,
                    enabled = canSearch,
                    modifier = Modifier.weight(1f),
                )
                if (canSearch) {
                    OutlinedButton(
                        onClick = onRequestSaveSearch,
                        shape = CircleShape,
                    ) {
                        Icon(
                            imageVector = MaterialSymbols.Rounded.BookmarkAdd,
                            contentDescription = stringResource(MR.strings.kuro_genre_save_search),
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TriStateGenrePill(
    label: String,
    chipState: KuroGenreChipState,
    onClick: () -> Unit,
) {
    val haptic = LocalHapticFeedback.current
    val interactionSource = remember { MutableInteractionSource() }
    val bgColor = when (chipState) {
        KuroGenreChipState.OFF -> MaterialTheme.colorScheme.surfaceContainerHigh
        KuroGenreChipState.INCLUDE -> MaterialTheme.colorScheme.primaryContainer
        KuroGenreChipState.EXCLUDE -> MaterialTheme.colorScheme.errorContainer
    }
    val contentColor = when (chipState) {
        KuroGenreChipState.OFF -> MaterialTheme.colorScheme.onSurfaceVariant
        KuroGenreChipState.INCLUDE -> MaterialTheme.colorScheme.onPrimaryContainer
        KuroGenreChipState.EXCLUDE -> MaterialTheme.colorScheme.onErrorContainer
    }
    val borderColor = when (chipState) {
        KuroGenreChipState.OFF -> MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)
        KuroGenreChipState.INCLUDE -> MaterialTheme.colorScheme.primary
        KuroGenreChipState.EXCLUDE -> MaterialTheme.colorScheme.error
    }

    Surface(
        modifier = Modifier
            .kuroSpringPress(interactionSource, pressedScale = 0.90f)
            .clip(CircleShape)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onClick()
                },
            ),
        shape = CircleShape,
        color = bgColor,
        border = BorderStroke(1.dp, borderColor),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            if (chipState != KuroGenreChipState.OFF) {
                Icon(
                    imageVector = if (chipState == KuroGenreChipState.INCLUDE) {
                        MaterialSymbols.Rounded.Check
                    } else {
                        MaterialSymbols.Rounded.Close
                    },
                    contentDescription = null,
                    tint = contentColor,
                    modifier = Modifier
                        .size(14.dp)
                        .kuroBounceOnTrigger(chipState),
                )
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = if (chipState != KuroGenreChipState.OFF) FontWeight.Bold else FontWeight.Medium,
                color = contentColor,
            )
        }
    }
}

@Composable
private fun GenreProgressBanner(state: KuroGenreExploreState) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        if (state.isSearching) {
            LinearProgressIndicator(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(4.dp)
                    .clip(CircleShape),
            )
            Text(
                text = stringResource(
                    MR.strings.kuro_genre_searching_progress,
                    state.finishedCount,
                    state.entries.size,
                ),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
            )
        } else {
            Text(
                text = stringResource(
                    MR.strings.kuro_genre_native_summary,
                    state.nativeMatchedCount,
                    state.unsupportedCount,
                ),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun GenreEmptyPromptCard() {
    KuroGlassCard {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_kuro_sparkles),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(32.dp),
            )
            Text(
                text = stringResource(MR.strings.kuro_genre_empty_prompt_title),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
            )
            Text(
                text = stringResource(MR.strings.kuro_genre_empty_prompt_sub),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
private fun SourceGenreResultCard(
    entry: KuroGenreSourceEntry,
    onClickManga: (Long) -> Unit,
    onClickOpenSource: () -> Unit,
) {
    val matchedLabels = when (val s = entry.status) {
        is KuroGenreSourceStatus.Success -> s.matchedLabels
        is KuroGenreSourceStatus.Empty -> s.matchedLabels
        else -> emptyList()
    }

    KuroGlassCard {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = entry.source.name,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.surfaceContainerHighest,
                        ) {
                            Text(
                                text = entry.source.legacyLang.uppercase(),
                                style = MaterialTheme.typography.labelSmall,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                            )
                        }
                    }
                    if (matchedLabels.isNotEmpty()) {
                        Text(
                            text = matchedLabels.joinToString(" • "),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }

                TextButton(onClick = onClickOpenSource) {
                    Text(stringResource(MR.strings.kuro_genre_open_source))
                    Spacer(modifier = Modifier.width(2.dp))
                    Icon(
                        imageVector = MaterialSymbols.AutoMirroredRounded.ArrowForward,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }

            when (val status = entry.status) {
                KuroGenreSourceStatus.Loading -> {
                    LinearProgressIndicator(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp)
                            .height(3.dp)
                            .clip(CircleShape),
                    )
                }
                is KuroGenreSourceStatus.Empty -> {
                    Text(
                        text = stringResource(MR.strings.kuro_genre_no_results),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 14.dp),
                    )
                }
                is KuroGenreSourceStatus.Error -> {
                    Text(
                        text = when {
                            status.isTimeout -> stringResource(MR.strings.kuro_browse_request_timed_out)
                            !status.message.isNullOrBlank() -> status.message
                            else -> stringResource(MR.strings.unknown_error)
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 14.dp),
                    )
                }
                is KuroGenreSourceStatus.Success -> {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 14.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        items(
                            items = status.mangas,
                            key = { "src_${entry.source.id}_m_${it.id}" },
                        ) { manga ->
                            Column(
                                modifier = Modifier
                                    .width(104.dp)
                                    .clickable { onClickManga(manga.id) },
                                verticalArrangement = Arrangement.spacedBy(5.dp),
                            ) {
                                Box(modifier = Modifier.fillMaxWidth()) {
                                    MangaCover.Book(
                                        data = manga.asMangaCover(),
                                        modifier = Modifier.fillMaxWidth(),
                                        shape = RoundedCornerShape(12.dp),
                                        onClick = { onClickManga(manga.id) },
                                    )
                                    if (manga.favorite) {
                                        Surface(
                                            shape = CircleShape,
                                            color = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier
                                                .align(Alignment.TopStart)
                                                .padding(5.dp),
                                        ) {
                                            Icon(
                                                imageVector = MaterialSymbols.Rounded.Check,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.onPrimary,
                                                modifier = Modifier
                                                    .padding(3.dp)
                                                    .size(12.dp),
                                            )
                                        }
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
                    }
                }
                KuroGenreSourceStatus.Unsupported -> Unit
            }
        }
    }
}

@Composable
private fun UnifiedMangaGridRow(
    items: List<Pair<Source, Manga>>,
    onClickManga: (Long) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        items.forEach { (source, manga) ->
            Column(
                modifier = Modifier
                    .weight(1f)
                    .clickable { onClickManga(manga.id) },
                verticalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                Box(modifier = Modifier.fillMaxWidth()) {
                    MangaCover.Book(
                        data = manga.asMangaCover(),
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        onClick = { onClickManga(manga.id) },
                    )
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surfaceContainerLowest.copy(alpha = 0.88f),
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(5.dp),
                    ) {
                        Text(
                            text = source.name,
                            style = MaterialTheme.typography.labelSmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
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
        repeat(3 - items.size) {
            Spacer(modifier = Modifier.weight(1f))
        }
    }
}
