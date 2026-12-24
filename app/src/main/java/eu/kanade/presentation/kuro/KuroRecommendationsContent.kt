package eu.kanade.presentation.kuro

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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.FilterChip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import eu.kanade.domain.kuro.KuroMood
import eu.kanade.domain.kuro.KuroRecommendedManga
import eu.kanade.presentation.components.AppBar
import eu.kanade.presentation.components.AppBarActions
import eu.kanade.presentation.manga.components.MangaCover
import eu.kanade.tachiyomi.ui.kuro.KuroPick
import eu.kanade.tachiyomi.ui.kuro.KuroRecommendationsState
import mihon.icons.materialsymbols.MaterialSymbols
import mihon.icons.materialsymbols.rounded.Explore
import mihon.icons.materialsymbols.rounded.Refresh
import tachiyomi.domain.library.model.LibraryManga
import tachiyomi.domain.manga.model.MangaStatus
import tachiyomi.domain.manga.model.asMangaCover
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.components.material.Scaffold
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.screens.LoadingScreen

@Composable
fun KuroRecommendationsContent(
    state: KuroRecommendationsState,
    pick: KuroPick?,
    snackbarHostState: SnackbarHostState,
    onNavigateUp: () -> Unit,
    onClickManga: (Long) -> Unit,
    onToggleLike: (Long) -> Unit,
    onToggleDislike: (Long) -> Unit,
    onShuffle: () -> Unit,
    onDiscoverMore: () -> Unit,
    onSelectMood: (KuroMood) -> Unit,
    onPick: () -> Unit,
    onClickRead: (Long) -> Unit,
) {
    Scaffold(
        topBar = { scrollBehavior ->
            AppBar(
                title = stringResource(MR.strings.kuro_home_shortcut_for_you),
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
        if (state.isLoading) {
            LoadingScreen(Modifier.padding(contentPadding))
            return@Scaffold
        }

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

            item(key = "for_you_moods") {
                MoodRow(selected = state.mood, onSelect = onSelectMood)
            }

            if (state.unread.isNotEmpty()) {
                item(key = "for_you_pick") {
                    PickCard(
                        unread = state.unread,
                        pick = pick,
                        onPick = onPick,
                        onClickRead = onClickRead,
                        onClickManga = onClickManga,
                    )
                }
            }

            if (state.mood != null && state.unread.isNotEmpty()) {
                item(key = "for_you_library") {
                    LibraryShelf(items = state.unread, onClickManga = onClickManga)
                }
            }

            if (!state.enabled) return@LazyColumn

            item(key = "for_you_header") {
                Text(
                    text = stringResource(MR.strings.kuro_rec_section_home),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 8.dp),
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
                        Button(
                            onClick = onDiscoverMore,
                            enabled = !state.isDiscovering,
                        ) {
                            Text(stringResource(MR.strings.kuro_rec_discover_more))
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
                    )
                }
            }
        }
    }
}

@Composable
private fun MoodRow(
    selected: KuroMood?,
    onSelect: (KuroMood) -> Unit,
) {
    LazyRow(
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        items(KuroMood.entries, key = { it.name }) { mood ->
            FilterChip(
                selected = selected == mood,
                onClick = { onSelect(mood) },
                label = { Text(stringResource(mood.titleRes)) },
                shape = CircleShape,
            )
        }
    }
}

@Composable
private fun PickCard(
    unread: List<LibraryManga>,
    pick: KuroPick?,
    onPick: () -> Unit,
    onClickRead: (Long) -> Unit,
    onClickManga: (Long) -> Unit,
) {
    val haptic = LocalHapticFeedback.current
    LaunchedEffect(pick) {
        if (pick != null) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
    }
    val landed = pick?.takeUnless { it.isShuffling }

    KuroGlassCard(
        highlightBorder = landed != null,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .kuroBounceOnTrigger(trigger = landed?.item?.id, peakScale = 1.04f),
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Box(modifier = Modifier.width(112.dp), contentAlignment = Alignment.Center) {
                if (pick == null) {
                    PickFan(covers = unread.take(3))
                } else {
                    MangaCover.Book(
                        data = pick.item.manga.asMangaCover(),
                        modifier = Modifier.width(96.dp),
                        shape = RoundedCornerShape(12.dp),
                        onClick = { onClickManga(pick.item.id) },
                    )
                }
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = landed?.item?.manga?.title ?: stringResource(MR.strings.kuro_pick_title),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = if (landed != null) {
                        stringResource(MR.strings.kuro_home_unread_count, landed.item.unreadCount.toInt())
                    } else {
                        stringResource(MR.strings.kuro_pick_count, unread.size)
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (landed != null) {
                    Button(onClick = { onClickRead(landed.item.id) }, modifier = Modifier.fillMaxWidth()) {
                        Text(stringResource(MR.strings.kuro_pick_read), maxLines = 1)
                    }
                    TextButton(
                        onClick = onPick,
                        enabled = unread.size > 1,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(stringResource(MR.strings.kuro_pick_again), maxLines = 1)
                    }
                } else {
                    Button(onClick = onPick, enabled = pick == null, modifier = Modifier.fillMaxWidth()) {
                        Text(stringResource(MR.strings.kuro_pick_action), maxLines = 1)
                    }
                }
            }
        }
    }
}

@Composable
private fun PickFan(covers: List<LibraryManga>) {
    Box(contentAlignment = Alignment.Center) {
        covers.forEachIndexed { index, item ->
            val offsetFromMiddle = index - (covers.size - 1) / 2f
            MangaCover.Book(
                data = item.manga.asMangaCover(),
                modifier = Modifier
                    .width(72.dp)
                    .graphicsLayer {
                        rotationZ = offsetFromMiddle * 11f
                        translationX = offsetFromMiddle * 18.dp.toPx()
                    },
                shape = RoundedCornerShape(10.dp),
            )
        }
    }
}

@Composable
private fun LibraryShelf(
    items: List<LibraryManga>,
    onClickManga: (Long) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
            text = stringResource(MR.strings.kuro_pick_from_library),
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 16.dp),
        )
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            items(items, key = { it.id }) { item ->
                Column(
                    modifier = Modifier.width(104.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    MangaCover.Book(
                        data = item.manga.asMangaCover(),
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        onClick = { onClickManga(item.id) },
                    )
                    Text(
                        text = item.manga.title,
                        style = MaterialTheme.typography.bodySmall,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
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
                horizontalArrangement = Arrangement.End,
            ) {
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
