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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import eu.kanade.domain.kuro.KuroReleaseBucket
import eu.kanade.presentation.components.AppBar
import eu.kanade.presentation.components.AppBarActions
import eu.kanade.presentation.manga.components.MangaCover
import eu.kanade.tachiyomi.ui.kuro.KuroReleaseRadarItem
import eu.kanade.tachiyomi.ui.kuro.KuroReleaseRadarState
import mihon.icons.materialsymbols.MaterialSymbols
import mihon.icons.materialsymbols.rounded.CalendarMonth
import mihon.icons.materialsymbols.rounded.Schedule
import mihon.icons.materialsymbols.rounded.Sync
import tachiyomi.core.common.i18n.withLatinDigits
import tachiyomi.domain.manga.model.asMangaCover
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.components.material.Scaffold
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.screens.LoadingScreen
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

@Composable
fun KuroReleaseRadarContent(
    state: KuroReleaseRadarState,
    snackbarHostState: SnackbarHostState,
    onNavigateUp: () -> Unit,
    onSelectBucket: (KuroReleaseBucket?) -> Unit,
    onToggleAllStatuses: () -> Unit,
    onRefresh: () -> Unit,
    onClickManga: (Long) -> Unit,
) {
    val dateFormatter = remember { SimpleDateFormat("EEE, MMM d", Locale.getDefault()) }

    Scaffold(
        topBar = { scrollBehavior ->
            AppBar(
                title = stringResource(MR.strings.kuro_radar_title),
                subtitle = stringResource(MR.strings.kuro_radar_subtitle),
                navigateUp = onNavigateUp,
                actions = {
                    AppBarActions(
                        listOf(
                            AppBar.Action(
                                title = stringResource(MR.strings.kuro_radar_refresh),
                                icon = MaterialSymbols.Rounded.Sync,
                                onClick = onRefresh,
                            ),
                        ),
                    )
                },
                scrollBehavior = scrollBehavior,
            )
        },
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
    ) { contentPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = contentPadding.calculateTopPadding()),
        ) {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                item(key = "bucket_all") {
                    FilterChip(
                        selected = state.selectedBucket == null,
                        onClick = { onSelectBucket(null) },
                        label = {
                            Text("${stringResource(MR.strings.kuro_radar_bucket_all)} (${state.items.size})")
                        },
                    )
                }
                items(KuroReleaseBucket.entries, key = { it.name }) { bucket ->
                    val count = state.bucketCounts[bucket] ?: 0
                    if (count > 0 || state.selectedBucket == bucket) {
                        FilterChip(
                            selected = state.selectedBucket == bucket,
                            onClick = { onSelectBucket(bucket) },
                            label = { Text("${bucketLabel(bucket)} ($count)") },
                        )
                    }
                }
                item(key = "all_statuses") {
                    FilterChip(
                        selected = state.includeAllStatuses,
                        onClick = onToggleAllStatuses,
                        label = { Text(stringResource(MR.strings.kuro_radar_include_all)) },
                    )
                }
            }

            when {
                state.isLoading -> {
                    LoadingScreen(Modifier.fillMaxSize())
                }
                state.visibleItems.isEmpty() -> {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(24.dp),
                        contentAlignment = Alignment.Center,
                    ) {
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
                                Surface(
                                    shape = CircleShape,
                                    color = MaterialTheme.colorScheme.primaryContainer,
                                    modifier = Modifier.size(52.dp),
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = MaterialSymbols.Rounded.CalendarMonth,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                            modifier = Modifier.size(28.dp),
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = stringResource(MR.strings.kuro_radar_empty_title),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                )
                                Text(
                                    text = stringResource(MR.strings.kuro_radar_empty_sub),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
                else -> {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(
                            start = 16.dp,
                            top = 4.dp,
                            end = 16.dp,
                            bottom = contentPadding.calculateBottomPadding() + 24.dp,
                        ),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        items(
                            items = state.visibleItems,
                            key = { it.prediction.manga.id },
                        ) { item ->
                            KuroRadarPredictionCard(
                                item = item,
                                dateLabel = dateFormatter.format(Date(item.prediction.predictedNextEpochMillis))
                                    .withLatinDigits(),
                                onClick = { onClickManga(item.prediction.manga.id) },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun KuroRadarPredictionCard(
    item: KuroReleaseRadarItem,
    dateLabel: String,
    onClick: () -> Unit,
) {
    val pred = item.prediction
    val isUrgent = pred.bucket == KuroReleaseBucket.TODAY || pred.bucket == KuroReleaseBucket.TOMORROW
    val badgeColor = when (pred.bucket) {
        KuroReleaseBucket.TODAY, KuroReleaseBucket.TOMORROW -> MaterialTheme.colorScheme.primary
        KuroReleaseBucket.OVERDUE -> MaterialTheme.colorScheme.error
        else -> MaterialTheme.colorScheme.surfaceContainerHighest
    }
    val badgeTextColor = when (pred.bucket) {
        KuroReleaseBucket.TODAY, KuroReleaseBucket.TOMORROW -> MaterialTheme.colorScheme.onPrimary
        KuroReleaseBucket.OVERDUE -> MaterialTheme.colorScheme.onError
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }

    val dueText = when {
        pred.bucket == KuroReleaseBucket.IRREGULAR -> bucketLabel(KuroReleaseBucket.IRREGULAR)
        pred.daysUntilNext == 0 -> stringResource(MR.strings.kuro_radar_due_today)
        pred.daysUntilNext == 1 -> stringResource(MR.strings.kuro_radar_due_tomorrow)
        pred.daysUntilNext < 0 -> stringResource(MR.strings.kuro_radar_overdue_days, abs(pred.daysUntilNext))
        else -> stringResource(MR.strings.kuro_radar_in_days, pred.daysUntilNext)
    }

    KuroGlassCard(
        highlightBorder = isUrgent,
        onClick = onClick,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            MangaCover.Book(
                data = pred.manga.asMangaCover(),
                modifier = Modifier.width(50.dp),
                shape = RoundedCornerShape(10.dp),
            )

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = pred.manga.title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(
                        imageVector = MaterialSymbols.Rounded.Schedule,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(14.dp),
                    )
                    Text(
                        text = "${stringResource(MR.strings.kuro_radar_cadence, pred.cadenceDays)} • $dateLabel",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                val meta = buildString {
                    if (item.sourceName.isNotEmpty()) append(item.sourceName)
                    if (isNotEmpty()) append(" • ")
                    append(stringResource(MR.strings.kuro_radar_confidence, (pred.confidence * 100f).roundToInt()))
                }
                Text(
                    text = meta,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            Surface(
                shape = CircleShape,
                color = badgeColor,
            ) {
                Text(
                    text = dueText,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = badgeTextColor,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                )
            }
        }
    }
}

@Composable
private fun bucketLabel(bucket: KuroReleaseBucket): String {
    return when (bucket) {
        KuroReleaseBucket.OVERDUE -> stringResource(MR.strings.kuro_radar_bucket_overdue)
        KuroReleaseBucket.TODAY -> stringResource(MR.strings.kuro_radar_bucket_today)
        KuroReleaseBucket.TOMORROW -> stringResource(MR.strings.kuro_radar_bucket_tomorrow)
        KuroReleaseBucket.THIS_WEEK -> stringResource(MR.strings.kuro_radar_bucket_this_week)
        KuroReleaseBucket.LATER -> stringResource(MR.strings.kuro_radar_bucket_later)
        KuroReleaseBucket.IRREGULAR -> stringResource(MR.strings.kuro_radar_bucket_irregular)
    }
}
