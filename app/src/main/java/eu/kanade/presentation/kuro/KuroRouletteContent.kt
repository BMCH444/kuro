package eu.kanade.presentation.kuro

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import eu.kanade.domain.kuro.KuroMoodShelfType
import eu.kanade.presentation.components.AppBar
import eu.kanade.presentation.manga.components.MangaCover
import eu.kanade.tachiyomi.ui.kuro.KuroRouletteState
import mihon.icons.materialsymbols.MaterialSymbols
import mihon.icons.materialsymbols.rounded.Autorenew
import mihon.icons.materialsymbols.rounded.Block
import mihon.icons.materialsymbols.rounded.Book
import mihon.icons.materialsymbols.rounded.FilterList
import mihon.icons.materialsymbols.rounded.KeyboardArrowDown
import mihon.icons.materialsymbols.roundedfilled.PlayArrow
import tachiyomi.domain.manga.model.asMangaCover
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.components.material.Scaffold
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.screens.LoadingScreen

@Composable
fun KuroRouletteContent(
    state: KuroRouletteState,
    snackbarHostState: SnackbarHostState,
    onNavigateUp: () -> Unit,
    onToggleOnlyUnread: () -> Unit,
    onToggleExcludeCompleted: () -> Unit,
    onToggleOnlyUpNext: () -> Unit,
    onSelectMood: (KuroMoodShelfType?) -> Unit,
    onSelectGenre: (String?) -> Unit,
    onSpin: () -> Unit,
    onExcludeAndRespin: () -> Unit,
    onClickStartReading: (Long) -> Unit,
    onClickOpenManga: (Long) -> Unit,
) {
    val haptic = LocalHapticFeedback.current
    var genreMenuExpanded by remember { mutableStateOf(false) }

    LaunchedEffect(state.spinTick, state.isSpinning) {
        if (state.isSpinning && state.spinTick > 0) {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        }
    }

    Scaffold(
        topBar = { scrollBehavior ->
            AppBar(
                title = stringResource(MR.strings.kuro_roulette_title),
                subtitle = stringResource(MR.strings.kuro_roulette_candidates, state.candidates.size),
                navigateUp = onNavigateUp,
                scrollBehavior = scrollBehavior,
            )
        },
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
    ) { contentPadding ->
        if (state.isLoading) {
            LoadingScreen(Modifier.padding(contentPadding))
            return@Scaffold
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(
                    top = contentPadding.calculateTopPadding() + 8.dp,
                    bottom = contentPadding.calculateBottomPadding() + 24.dp,
                ),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                item(key = "filter_unread") {
                    FilterChip(
                        selected = state.filter.onlyUnread,
                        onClick = onToggleOnlyUnread,
                        label = { Text(stringResource(MR.strings.kuro_roulette_filter_unread)) },
                    )
                }
                item(key = "filter_completed") {
                    FilterChip(
                        selected = state.filter.excludeCompleted,
                        onClick = onToggleExcludeCompleted,
                        label = { Text(stringResource(MR.strings.kuro_roulette_filter_no_completed)) },
                    )
                }
                item(key = "filter_upnext") {
                    FilterChip(
                        selected = state.filter.onlyUpNext,
                        onClick = onToggleOnlyUpNext,
                        label = { Text(stringResource(MR.strings.kuro_roulette_filter_up_next)) },
                    )
                }
                item(key = "filter_genre_menu") {
                    Box {
                        FilterChip(
                            selected = state.filter.genre != null,
                            onClick = { genreMenuExpanded = true },
                            label = {
                                Text(state.filter.genre ?: stringResource(MR.strings.kuro_roulette_all_genres))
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
                            expanded = genreMenuExpanded,
                            onDismissRequest = { genreMenuExpanded = false },
                        ) {
                            DropdownMenuItem(
                                text = { Text(stringResource(MR.strings.kuro_roulette_all_genres)) },
                                onClick = {
                                    genreMenuExpanded = false
                                    onSelectGenre(null)
                                },
                            )
                            state.availableGenres.forEach { genre ->
                                DropdownMenuItem(
                                    text = { Text(genre) },
                                    onClick = {
                                        genreMenuExpanded = false
                                        onSelectGenre(genre)
                                    },
                                )
                            }
                        }
                    }
                }
            }

            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                item(key = "mood_all") {
                    FilterChip(
                        selected = state.filter.mood == null,
                        onClick = { onSelectMood(null) },
                        label = { Text(stringResource(MR.strings.kuro_roulette_all_moods)) },
                    )
                }
                items(KuroMoodShelfType.entries, key = { it.name }) { mood ->
                    FilterChip(
                        selected = state.filter.mood == mood,
                        onClick = { onSelectMood(mood) },
                        label = { Text(stringResource(mood.titleRes)) },
                    )
                }
            }

            val current = state.currentDisplayItem
            Box(modifier = Modifier.padding(horizontal = 16.dp)) {
                when {
                    state.candidates.isEmpty() -> {
                        KuroGlassCard(
                            highlightBorder = true,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Icon(
                                    imageVector = MaterialSymbols.Rounded.FilterList,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(36.dp),
                                )
                                Text(
                                    text = stringResource(MR.strings.kuro_roulette_empty_title),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    textAlign = TextAlign.Center,
                                )
                                Text(
                                    text = stringResource(MR.strings.kuro_roulette_empty_sub),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center,
                                )
                            }
                        }
                    }
                    current == null -> {
                        KuroGlassCard(
                            highlightBorder = true,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(28.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Surface(
                                    shape = CircleShape,
                                    color = MaterialTheme.colorScheme.primaryContainer,
                                    modifier = Modifier.size(64.dp),
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = MaterialSymbols.Rounded.Autorenew,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                            modifier = Modifier.size(34.dp),
                                        )
                                    }
                                }
                                Text(
                                    text = stringResource(MR.strings.kuro_roulette_subtitle),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    textAlign = TextAlign.Center,
                                )
                                KuroGradientPillButton(
                                    text = stringResource(MR.strings.kuro_roulette_spin),
                                    icon = MaterialSymbols.Rounded.Autorenew,
                                    onClick = onSpin,
                                    enabled = state.candidates.isNotEmpty() && !state.isSpinning,
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }
                        }
                    }
                    else -> {
                        KuroGlassCard(
                            highlightBorder = !state.isSpinning,
                            modifier = Modifier
                                .fillMaxWidth()
                                .kuroBounceOnTrigger(trigger = state.landedCount, peakScale = 1.04f),
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(18.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                MangaCover.Book(
                                    data = current.manga.asMangaCover(),
                                    modifier = Modifier.width(156.dp),
                                    shape = RoundedCornerShape(16.dp),
                                )
                                Text(
                                    text = current.manga.title,
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold,
                                    textAlign = TextAlign.Center,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                val genreLine = current.manga.genre.orEmpty().take(3).joinToString(" • ")
                                if (genreLine.isNotEmpty()) {
                                    Text(
                                        text = genreLine,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        textAlign = TextAlign.Center,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                if (current.unreadCount > 0) {
                                    Surface(
                                        shape = CircleShape,
                                        color = MaterialTheme.colorScheme.primaryContainer,
                                    ) {
                                        Text(
                                            text = stringResource(
                                                MR.strings.kuro_home_unread_count,
                                                current.unreadCount.toInt(),
                                            ),
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                                        )
                                    }
                                }

                                Spacer(modifier = Modifier.height(2.dp))

                                KuroGradientPillButton(
                                    text = stringResource(
                                        if (state.isSpinning) {
                                            MR.strings.kuro_roulette_spin
                                        } else {
                                            MR.strings.kuro_roulette_spin_again
                                        },
                                    ),
                                    icon = MaterialSymbols.Rounded.Autorenew,
                                    onClick = onSpin,
                                    enabled = state.candidates.isNotEmpty() && !state.isSpinning,
                                    modifier = Modifier.fillMaxWidth(),
                                )

                                if (!state.isSpinning) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        Button(
                                            onClick = { onClickStartReading(current.id) },
                                            modifier = Modifier.weight(1f),
                                        ) {
                                            Icon(
                                                imageVector = MaterialSymbols.RoundedFilled.PlayArrow,
                                                contentDescription = null,
                                                modifier = Modifier.size(18.dp),
                                            )
                                            Text(
                                                text = stringResource(MR.strings.kuro_roulette_start_reading),
                                                modifier = Modifier.padding(start = 6.dp),
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                        OutlinedButton(
                                            onClick = { onClickOpenManga(current.id) },
                                            modifier = Modifier.weight(1f),
                                        ) {
                                            Icon(
                                                imageVector = MaterialSymbols.Rounded.Book,
                                                contentDescription = null,
                                                modifier = Modifier.size(18.dp),
                                            )
                                            Text(
                                                text = stringResource(MR.strings.kuro_roulette_open_manga),
                                                modifier = Modifier.padding(start = 6.dp),
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                    }
                                    if (state.candidates.size > 1) {
                                        OutlinedButton(
                                            onClick = onExcludeAndRespin,
                                            modifier = Modifier.fillMaxWidth(),
                                        ) {
                                            Icon(
                                                imageVector = MaterialSymbols.Rounded.Block,
                                                contentDescription = null,
                                                modifier = Modifier.size(18.dp),
                                            )
                                            Text(
                                                text = stringResource(MR.strings.kuro_roulette_exclude_respin),
                                                modifier = Modifier.padding(start = 6.dp),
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
