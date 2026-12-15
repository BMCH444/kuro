package eu.kanade.presentation.kuro

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import eu.kanade.domain.kuro.KuroRecommendedManga
import eu.kanade.presentation.components.AppBar
import eu.kanade.presentation.components.AppBarActions
import eu.kanade.presentation.manga.components.MangaCover
import eu.kanade.tachiyomi.R
import eu.kanade.tachiyomi.ui.kuro.KuroRecommendationsState
import mihon.icons.materialsymbols.MaterialSymbols
import mihon.icons.materialsymbols.rounded.Explore
import mihon.icons.materialsymbols.rounded.Refresh
import tachiyomi.domain.manga.model.MangaStatus
import tachiyomi.domain.manga.model.asMangaCover
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.components.material.Scaffold
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.screens.EmptyScreen
import tachiyomi.presentation.core.screens.LoadingScreen

@Composable
fun KuroRecommendationsContent(
    state: KuroRecommendationsState,
    snackbarHostState: SnackbarHostState,
    onNavigateUp: () -> Unit,
    onClickManga: (Long) -> Unit,
    onToggleLike: (Long) -> Unit,
    onToggleDislike: (Long) -> Unit,
    onSelectRating: (Long, Int) -> Unit,
    onShuffle: () -> Unit,
    onDiscoverMore: () -> Unit,
    onSelectGenre: (String?) -> Unit,
    onSelectStatus: (MangaStatus?) -> Unit,
    onSelectMinMatch: (Int) -> Unit,
    onSelectMinStars: (Int) -> Unit,
    onClearFilters: () -> Unit,
) {
    Scaffold(
        topBar = { scrollBehavior ->
            AppBar(
                title = stringResource(MR.strings.kuro_rec_title),
                navigateUp = onNavigateUp,
                actions = {
                    if (state.enabled) {
                        AppBarActions(
                            listOf(
                                AppBar.Action(
                                    title = stringResource(MR.strings.kuro_rec_refresh),
                                    icon = MaterialSymbols.Rounded.Refresh,
                                    onClick = onShuffle,
                                ),
                                AppBar.Action(
                                    title = stringResource(MR.strings.kuro_rec_discover_more),
                                    icon = MaterialSymbols.Rounded.Explore,
                                    onClick = onDiscoverMore,
                                ),
                            ),
                        )
                    }
                },
                scrollBehavior = scrollBehavior,
            )
        },
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
    ) { contentPadding ->
        when {
            state.isLoading -> LoadingScreen()
            !state.enabled -> {
                EmptyScreen(
                    stringRes = MR.strings.kuro_rec_disabled,
                    modifier = Modifier.padding(contentPadding),
                )
            }
            else -> {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(
                        top = contentPadding.calculateTopPadding() + 8.dp,
                        bottom = contentPadding.calculateBottomPadding() + 24.dp,
                    ),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    if (state.isDiscovering) {
                        item(key = "rec_discovering") {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Text(
                                    text = stringResource(MR.strings.kuro_rec_discovering),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                            }
                        }
                    }

                    item(key = "rec_privacy") {
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp),
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(
                                1.dp,
                                MaterialTheme.colorScheme.primary.copy(alpha = 0.25f),
                            ),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_kuro_sparkles),
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp),
                                )
                                Text(
                                    text = stringResource(MR.strings.kuro_rec_privacy_badge),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                    }

                    item(key = "rec_filters") {
                        RecommendationFiltersBar(
                            state = state,
                            onSelectGenre = onSelectGenre,
                            onSelectStatus = onSelectStatus,
                            onSelectMinMatch = onSelectMinMatch,
                            onSelectMinStars = onSelectMinStars,
                            onClearFilters = onClearFilters,
                        )
                    }

                    if (state.items.isEmpty()) {
                        item(key = "rec_empty") {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 24.dp, vertical = 32.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Text(
                                    text = stringResource(MR.strings.kuro_rec_empty_title),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                Text(
                                    text = stringResource(MR.strings.kuro_rec_empty_subtitle),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    if (state.filters.hasActive) {
                                        OutlinedButton(onClick = onClearFilters) {
                                            Text(stringResource(MR.strings.action_reset))
                                        }
                                    }
                                    Button(
                                        onClick = onDiscoverMore,
                                        enabled = !state.isDiscovering,
                                    ) {
                                        Text(stringResource(MR.strings.kuro_rec_discover_more))
                                    }
                                }
                            }
                        }
                    } else {
                        items(
                            items = state.items,
                            key = { "rec_item_${it.manga.id}" },
                        ) { item ->
                            RecommendationCard(
                                item = item,
                                onClickManga = { onClickManga(item.manga.id) },
                                onToggleLike = { onToggleLike(item.manga.id) },
                                onToggleDislike = { onToggleDislike(item.manga.id) },
                                onSelectRating = { stars -> onSelectRating(item.manga.id, stars) },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RecommendationFiltersBar(
    state: KuroRecommendationsState,
    onSelectGenre: (String?) -> Unit,
    onSelectStatus: (MangaStatus?) -> Unit,
    onSelectMinMatch: (Int) -> Unit,
    onSelectMinStars: (Int) -> Unit,
    onClearFilters: () -> Unit,
) {
    LazyRow(
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item(key = "f_genre") {
            RecDropdownFilterChip(
                label = state.filters.genre ?: stringResource(MR.strings.kuro_home_filter_genre),
                selected = state.filters.genre != null,
                enabled = state.availableGenres.isNotEmpty(),
                options = state.availableGenres.map { it to it },
                onSelect = onSelectGenre,
            )
        }
        item(key = "f_status") {
            val statusText = state.filters.status?.let { recStatusLabel(it) }
                ?: stringResource(MR.strings.kuro_home_filter_status)
            RecDropdownFilterChip(
                label = statusText,
                selected = state.filters.status != null,
                enabled = state.availableStatuses.isNotEmpty(),
                options = state.availableStatuses.map { it to recStatusLabel(it) },
                onSelect = onSelectStatus,
            )
        }
        item(key = "f_match") {
            val nextMatch = when (state.filters.minMatchPercent) {
                0 -> 50
                50 -> 70
                else -> 0
            }
            FilterChip(
                selected = state.filters.minMatchPercent > 0,
                onClick = { onSelectMinMatch(nextMatch) },
                label = {
                    Text(
                        stringResource(
                            MR.strings.kuro_rec_filter_min_match,
                            state.filters.minMatchPercent,
                        ),
                    )
                },
            )
        }
        item(key = "f_stars") {
            val nextStars = when (state.filters.minRatingStars) {
                0 -> 3
                3 -> 4
                else -> 0
            }
            FilterChip(
                selected = state.filters.minRatingStars > 0,
                onClick = { onSelectMinStars(nextStars) },
                label = {
                    val labelStars = if (state.filters.minRatingStars > 0) {
                        state.filters.minRatingStars
                    } else {
                        1
                    }
                    Text(stringResource(MR.strings.kuro_rec_filter_min_stars, labelStars))
                },
            )
        }
        if (state.filters.hasActive) {
            item(key = "f_clear") {
                TextButton(onClick = onClearFilters) {
                    Text(stringResource(MR.strings.action_reset))
                }
            }
        }
    }
}

@Composable
private fun RecommendationCard(
    item: KuroRecommendedManga,
    onClickManga: () -> Unit,
    onToggleLike: () -> Unit,
    onToggleDislike: () -> Unit,
    onSelectRating: (Int) -> Unit,
) {
    ElevatedCard(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .clickable(onClick = onClickManga),
        shape = RoundedCornerShape(18.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                MangaCover.Book(
                    data = item.manga.asMangaCover(),
                    modifier = Modifier.width(78.dp),
                    shape = RoundedCornerShape(12.dp),
                    onClick = onClickManga,
                )
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Surface(
                            color = MaterialTheme.colorScheme.primaryContainer,
                            shape = RoundedCornerShape(8.dp),
                        ) {
                            Text(
                                text = stringResource(
                                    MR.strings.kuro_rec_match_percent,
                                    item.matchPercent,
                                ),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                            )
                        }
                        Text(
                            text = recStatusLabel(item.manga.status),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Text(
                        text = item.manga.title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = recommendationReasonText(item.reason),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    val genresLine = item.manga.genre.orEmpty().take(3).joinToString(" • ")
                    if (genresLine.isNotBlank()) {
                        Text(
                            text = genresLine,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                KuroStarRatingBar(
                    rating = item.userRating,
                    onSelectRating = onSelectRating,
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
}

@Composable
private fun <T> RecDropdownFilterChip(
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
            label = { Text(text = label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        )
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
        ) {
            DropdownMenuItem(
                text = { Text(stringResource(MR.strings.label_all)) },
                onClick = {
                    expanded = false
                    onSelect(null)
                },
            )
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
private fun recStatusLabel(status: MangaStatus): String = when (status) {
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
