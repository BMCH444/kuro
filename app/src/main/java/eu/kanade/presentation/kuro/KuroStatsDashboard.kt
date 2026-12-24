package eu.kanade.presentation.kuro

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import eu.kanade.domain.kuro.KuroAchievement
import eu.kanade.domain.kuro.KuroAchievementId
import eu.kanade.domain.kuro.KuroActivityBucket
import eu.kanade.domain.kuro.KuroRankedStat
import eu.kanade.domain.kuro.KuroReadingStats
import eu.kanade.presentation.manga.components.MangaCover
import eu.kanade.presentation.util.formatChapterNumber
import eu.kanade.presentation.util.relativeTimeSpanString
import eu.kanade.presentation.util.toDurationString
import mihon.icons.materialsymbols.MaterialSymbols
import mihon.icons.materialsymbols.rounded.Book
import mihon.icons.materialsymbols.rounded.CollectionsBookmark
import mihon.icons.materialsymbols.rounded.LocalLibrary
import mihon.icons.materialsymbols.rounded.RocketLaunch
import mihon.icons.materialsymbols.rounded.Schedule
import mihon.icons.materialsymbols.rounded.Verified
import mihon.icons.materialsymbols.roundedfilled.CheckCircle
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.i18n.stringResource
import kotlin.time.DurationUnit
import kotlin.time.toDuration

private enum class ActivityPeriod {
    DAILY,
    WEEKLY,
    MONTHLY,
}

private enum class ActivityMetric {
    CHAPTERS,
    DURATION,
}

fun LazyListScope.kuroStatsDashboardItems(
    stats: KuroReadingStats,
    onEditGoals: () -> Unit,
    onClickManga: (Long) -> Unit,
) {
    item(key = "kuro_hero_summary") {
        KuroHeroSummaryGrid(stats = stats)
    }
    item(key = "kuro_streak_and_goals") {
        KuroStreakAndGoalsCard(stats = stats, onEditGoals = onEditGoals)
    }
    item(key = "kuro_activity_chart") {
        KuroActivityChartCard(stats = stats)
    }
    if (stats.topGenres.isNotEmpty()) {
        item(key = "kuro_top_genres") {
            KuroRankedListCard(
                title = stringResource(MR.strings.kuro_stats_top_genres),
                items = stats.topGenres,
            )
        }
    }
    if (stats.topSources.isNotEmpty()) {
        item(key = "kuro_top_sources") {
            KuroRankedListCard(
                title = stringResource(MR.strings.kuro_stats_top_sources),
                items = stats.topSources,
            )
        }
    }
    if (stats.recentlyRead.isNotEmpty()) {
        item(key = "kuro_recent_reads") {
            KuroRecentReadsCard(stats = stats, onClickManga = onClickManga)
        }
    }
    item(key = "kuro_achievements") {
        KuroAchievementsCard(achievements = stats.achievements)
    }
}

@Composable
private fun KuroHeroSummaryGrid(stats: KuroReadingStats) {
    val context = LocalContext.current
    val none = stringResource(MR.strings.none)
    val totalDuration = remember(stats.totalReadDurationMs, none) {
        stats.totalReadDurationMs
            .toDuration(DurationUnit.MILLISECONDS)
            .toDurationString(context, fallback = none)
    }
    val avgDuration = remember(stats.averageChapterDurationMs, none) {
        stats.averageChapterDurationMs
            .toDuration(DurationUnit.MILLISECONDS)
            .toDurationString(context, fallback = none)
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            HeroKpiCard(
                value = stats.totalChaptersRead.toString(),
                label = stringResource(MR.strings.kuro_stats_total_read),
                icon = MaterialSymbols.Rounded.Book,
                modifier = Modifier.weight(1f),
            )
            HeroKpiCard(
                value = totalDuration,
                label = stringResource(MR.strings.label_read_duration),
                icon = MaterialSymbols.Rounded.Schedule,
                modifier = Modifier.weight(1f),
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            HeroKpiCard(
                value = avgDuration,
                label = stringResource(MR.strings.kuro_stats_avg_chapter),
                icon = MaterialSymbols.Rounded.LocalLibrary,
                modifier = Modifier.weight(1f),
            )
            val statusLabel = stringResource(MR.strings.kuro_stats_reading_now) +
                " • " +
                stringResource(MR.strings.kuro_stats_completed)
            HeroKpiCard(
                value = "${stats.readingMangaCount} / ${stats.completedMangaCount}",
                label = statusLabel,
                icon = MaterialSymbols.Rounded.CollectionsBookmark,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun HeroKpiCard(
    value: String,
    label: String,
    icon: ImageVector,
    modifier: Modifier = Modifier,
) {
    ElevatedCard(
        modifier = modifier,
        shape = RoundedCornerShape(18.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp),
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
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
private fun KuroStreakAndGoalsCard(
    stats: KuroReadingStats,
    onEditGoals: () -> Unit,
) {
    val context = LocalContext.current
    val none = stringResource(MR.strings.none)
    val todayTimeText = remember(stats.todayDurationMs, none) {
        stats.todayDurationMs
            .toDuration(DurationUnit.MILLISECONDS)
            .toDurationString(context, fallback = none)
    }
    val dailyGoalMinText = stringResource(MR.strings.kuro_stats_minutes_value, stats.goals.dailyMinutes)
    val todayMinutes = (stats.todayDurationMs / 60_000L).toInt()

    ElevatedCard(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        shape = RoundedCornerShape(18.dp),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = stringResource(MR.strings.kuro_stats_streak_title),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                )
                TextButton(onClick = onEditGoals) {
                    Text(stringResource(MR.strings.kuro_stats_edit_goals))
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Surface(
                    modifier = Modifier.weight(1f),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                    shape = RoundedCornerShape(14.dp),
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Text(
                            text = stringResource(MR.strings.kuro_stats_days_count, stats.currentStreakDays),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = stringResource(MR.strings.kuro_stats_current_streak),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                Surface(
                    modifier = Modifier.weight(1f),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    shape = RoundedCornerShape(14.dp),
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Text(
                            text = stringResource(MR.strings.kuro_stats_days_count, stats.longestStreakDays),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = stringResource(MR.strings.kuro_stats_best_streak),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(
                    imageVector = MaterialSymbols.Rounded.RocketLaunch,
                    contentDescription = null,
                    tint = if (stats.readToday) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    modifier = Modifier.size(16.dp),
                )
                Text(
                    text = if (stats.readToday) {
                        stringResource(MR.strings.kuro_stats_read_today)
                    } else {
                        stringResource(MR.strings.kuro_stats_not_read_today)
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = if (stats.readToday) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                )
            }

            GoalProgressRow(
                label = stringResource(MR.strings.kuro_stats_goal_daily_ch),
                valueLabel = "${stats.todayChapters} / ${stats.goals.dailyChapters}",
                current = stats.todayChapters,
                target = stats.goals.dailyChapters,
            )
            GoalProgressRow(
                label = stringResource(MR.strings.kuro_stats_goal_weekly_ch),
                valueLabel = "${stats.weekChapters} / ${stats.goals.weeklyChapters}",
                current = stats.weekChapters,
                target = stats.goals.weeklyChapters,
            )
            GoalProgressRow(
                label = stringResource(MR.strings.kuro_stats_goal_daily_time),
                valueLabel = "$todayTimeText / $dailyGoalMinText",
                current = todayMinutes,
                target = stats.goals.dailyMinutes,
            )
        }
    }
}

@Composable
private fun GoalProgressRow(
    label: String,
    valueLabel: String,
    current: Int,
    target: Int,
) {
    val fraction = if (target > 0) (current.toFloat() / target.toFloat()).coerceIn(0f, 1f) else 0f
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = valueLabel,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
            )
        }
        LinearProgressIndicator(
            progress = { fraction },
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun KuroActivityChartCard(stats: KuroReadingStats) {
    var period by remember { mutableStateOf(ActivityPeriod.DAILY) }
    var metric by remember { mutableStateOf(ActivityMetric.CHAPTERS) }
    val buckets = when (period) {
        ActivityPeriod.DAILY -> stats.dailyActivity
        ActivityPeriod.WEEKLY -> stats.weeklyActivity
        ActivityPeriod.MONTHLY -> stats.monthlyActivity
    }
    var selectedIndex by remember(period, buckets.size) {
        mutableIntStateOf((buckets.indexOfLast { it.isCurrent }.takeIf { it >= 0 } ?: 0))
    }

    val context = LocalContext.current
    val none = stringResource(MR.strings.none)

    ElevatedCard(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        shape = RoundedCornerShape(18.dp),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = stringResource(MR.strings.kuro_stats_activity_title),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    ActivityPeriod.entries.forEach { p ->
                        val label = when (p) {
                            ActivityPeriod.DAILY -> stringResource(MR.strings.kuro_stats_period_daily)
                            ActivityPeriod.WEEKLY -> stringResource(MR.strings.kuro_stats_period_weekly)
                            ActivityPeriod.MONTHLY -> stringResource(MR.strings.kuro_stats_period_monthly)
                        }
                        FilterChip(
                            selected = period == p,
                            onClick = { period = p },
                            label = { Text(label, maxLines = 1) },
                        )
                    }
                }
            }

            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = metric == ActivityMetric.CHAPTERS,
                    onClick = { metric = ActivityMetric.CHAPTERS },
                    label = { Text(stringResource(MR.strings.kuro_stats_metric_chapters)) },
                )
                FilterChip(
                    selected = metric == ActivityMetric.DURATION,
                    onClick = { metric = ActivityMetric.DURATION },
                    label = { Text(stringResource(MR.strings.kuro_stats_metric_time)) },
                )
            }

            val selectedBucket = buckets.getOrNull(selectedIndex)
            if (selectedBucket != null) {
                val durText = selectedBucket.durationMillis
                    .toDuration(DurationUnit.MILLISECONDS)
                    .toDurationString(context, fallback = none)
                val chText = stringResource(MR.strings.kuro_stats_chapters_value, selectedBucket.chaptersRead)
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    shape = RoundedCornerShape(10.dp),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = selectedBucket.label,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            text = "$chText • $durText",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
            }

            KuroBarChartRow(
                buckets = buckets,
                metric = metric,
                selectedIndex = selectedIndex,
                onSelect = { selectedIndex = it },
            )
        }
    }
}

@Composable
private fun KuroBarChartRow(
    buckets: List<KuroActivityBucket>,
    metric: ActivityMetric,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
) {
    val maxVal = buckets.maxOfOrNull { bucket ->
        when (metric) {
            ActivityMetric.CHAPTERS -> bucket.chaptersRead.toLong()
            ActivityMetric.DURATION -> bucket.durationMillis
        }
    }?.coerceAtLeast(1L) ?: 1L

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(140.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.Bottom,
    ) {
        buckets.forEachIndexed { idx, bucket ->
            val rawVal = when (metric) {
                ActivityMetric.CHAPTERS -> bucket.chaptersRead.toLong()
                ActivityMetric.DURATION -> bucket.durationMillis
            }
            val heightFraction = if (rawVal <= 0L) 0.04f else (rawVal.toFloat() / maxVal.toFloat()).coerceIn(0.08f, 1f)
            val isSelected = idx == selectedIndex
            val barColor = when {
                isSelected -> MaterialTheme.colorScheme.primary
                rawVal > 0L -> MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)
                else -> MaterialTheme.colorScheme.surfaceContainerHighest
            }
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(8.dp))
                    .clickable { onSelect(idx) }
                    .padding(vertical = 2.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Bottom,
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentAlignment = Alignment.BottomCenter,
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(0.68f)
                            .fillMaxHeight(heightFraction)
                            .clip(RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp))
                            .background(barColor),
                    )
                }
                Text(
                    text = bucket.label,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (isSelected) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(top = 4.dp),
                )
            }
        }
    }
}

@Composable
private fun KuroRankedListCard(
    title: String,
    items: List<KuroRankedStat>,
) {
    ElevatedCard(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        shape = RoundedCornerShape(18.dp),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
            )
            items.forEach { entry ->
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = entry.name,
                            style = MaterialTheme.typography.bodyMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        Text(
                            text = "${stringResource(MR.strings.kuro_stats_chapters_value, entry.chaptersRead)} • " +
                                stringResource(MR.strings.kuro_stats_titles_count, entry.mangaCount),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    LinearProgressIndicator(
                        progress = { entry.fraction.coerceIn(0f, 1f) },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }
    }
}

@Composable
private fun KuroRecentReadsCard(
    stats: KuroReadingStats,
    onClickManga: (Long) -> Unit,
) {
    ElevatedCard(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        shape = RoundedCornerShape(18.dp),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                text = stringResource(MR.strings.kuro_stats_recent_reads),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
            )
            stats.recentlyRead.forEach { item ->
                Surface(
                    onClick = { onClickManga(item.mangaId) },
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    shape = RoundedCornerShape(12.dp),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        MangaCover.Book(
                            data = item.coverData,
                            modifier = Modifier.width(42.dp),
                            shape = RoundedCornerShape(8.dp),
                            onClick = { onClickManga(item.mangaId) },
                        )
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Text(
                                text = item.title,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            val chStr = if (item.chapterNumber >= 0.0) {
                                stringResource(
                                    MR.strings.kuro_stats_chapter_num,
                                    formatChapterNumber(item.chapterNumber),
                                )
                            } else {
                                ""
                            }
                            Text(
                                text = listOf(chStr, relativeTimeSpanString(item.readAtMillis))
                                    .filter { it.isNotEmpty() }
                                    .joinToString(" • "),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun KuroAchievementsCard(achievements: List<KuroAchievement>) {
    val unlockedCount = achievements.count { it.unlocked }
    ElevatedCard(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        shape = RoundedCornerShape(18.dp),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = stringResource(MR.strings.kuro_stats_achievements_title),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = stringResource(MR.strings.kuro_stats_achievements_count, unlockedCount, achievements.size),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
            }

            achievements.forEach { badge ->
                val (title, description) = kuroAchievementText(badge.id)
                val fraction = if (badge.target > 0) {
                    (badge.current.toFloat() / badge.target.toFloat()).coerceIn(0f, 1f)
                } else {
                    0f
                }
                Surface(
                    color = if (badge.unlocked) {
                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                    } else {
                        MaterialTheme.colorScheme.surfaceContainer
                    },
                    shape = RoundedCornerShape(12.dp),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Icon(
                                imageVector = if (badge.unlocked) {
                                    MaterialSymbols.RoundedFilled.CheckCircle
                                } else {
                                    MaterialSymbols.Rounded.Verified
                                },
                                contentDescription = null,
                                tint = if (badge.unlocked) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                modifier = Modifier.size(20.dp),
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = title,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                Text(
                                    text = description,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Text(
                                text = "${badge.current}/${badge.target}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                        LinearProgressIndicator(
                            progress = { fraction },
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun kuroAchievementText(id: KuroAchievementId): Pair<String, String> {
    return when (id) {
        KuroAchievementId.FIRST_CHAPTER -> {
            stringResource(MR.strings.kuro_stats_badge_first) to
                stringResource(MR.strings.kuro_stats_badge_first_desc)
        }
        KuroAchievementId.READER_50 -> {
            stringResource(MR.strings.kuro_stats_badge_50) to
                stringResource(MR.strings.kuro_stats_badge_50_desc)
        }
        KuroAchievementId.READER_250 -> {
            stringResource(MR.strings.kuro_stats_badge_250) to
                stringResource(MR.strings.kuro_stats_badge_250_desc)
        }
        KuroAchievementId.READER_1000 -> {
            stringResource(MR.strings.kuro_stats_badge_1000) to
                stringResource(MR.strings.kuro_stats_badge_1000_desc)
        }
        KuroAchievementId.STREAK_3 -> {
            stringResource(MR.strings.kuro_stats_badge_streak_3) to
                stringResource(MR.strings.kuro_stats_badge_streak_3_desc)
        }
        KuroAchievementId.STREAK_7 -> {
            stringResource(MR.strings.kuro_stats_badge_streak_7) to
                stringResource(MR.strings.kuro_stats_badge_streak_7_desc)
        }
        KuroAchievementId.STREAK_30 -> {
            stringResource(MR.strings.kuro_stats_badge_streak_30) to
                stringResource(MR.strings.kuro_stats_badge_streak_30_desc)
        }
        KuroAchievementId.TIME_10H -> {
            stringResource(MR.strings.kuro_stats_badge_time_10h) to
                stringResource(MR.strings.kuro_stats_badge_time_10h_desc)
        }
        KuroAchievementId.COMPLETED_5 -> {
            stringResource(MR.strings.kuro_stats_badge_completed_5) to
                stringResource(MR.strings.kuro_stats_badge_completed_5_desc)
        }
        KuroAchievementId.GOAL_CRUSHER -> {
            stringResource(MR.strings.kuro_stats_badge_goal) to
                stringResource(MR.strings.kuro_stats_badge_goal_desc)
        }
    }
}
