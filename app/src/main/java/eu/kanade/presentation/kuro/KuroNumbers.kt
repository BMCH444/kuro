package eu.kanade.presentation.kuro

import android.text.format.DateFormat
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import eu.kanade.domain.kuro.HOURS_IN_BUSIEST_WINDOW
import eu.kanade.domain.kuro.KURO_GENRES
import eu.kanade.domain.kuro.KuroGenreReading
import eu.kanade.domain.kuro.KuroPeriodStats
import eu.kanade.domain.kuro.KuroPeriodStatsCalculator
import eu.kanade.domain.kuro.KuroReadingRecord
import eu.kanade.domain.kuro.KuroReadingStats
import eu.kanade.domain.kuro.KuroStatsBar
import eu.kanade.domain.kuro.KuroStatsExportFormat
import eu.kanade.domain.kuro.KuroStatsPeriod
import eu.kanade.presentation.components.AdaptiveSheet
import eu.kanade.presentation.manga.components.MangaCover
import eu.kanade.presentation.util.toDurationString
import kotlinx.datetime.LocalDate
import kotlinx.datetime.daysUntil
import kotlinx.datetime.toJavaLocalDate
import mihon.icons.materialsymbols.MaterialSymbols
import mihon.icons.materialsymbols.rounded.KeyboardArrowDown
import mihon.icons.materialsymbols.rounded.KeyboardArrowUp
import tachiyomi.domain.manga.model.Manga
import tachiyomi.domain.manga.model.asMangaCover
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.components.Moon
import tachiyomi.presentation.core.i18n.pluralStringResource
import tachiyomi.presentation.core.i18n.stringResource
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.minutes

fun LazyListScope.kuroNumbersItems(
    stats: KuroReadingStats,
    periodStats: KuroPeriodStats,
    period: KuroStatsPeriod,
    today: LocalDate,
    onSelectPeriod: (KuroStatsPeriod) -> Unit,
    onSelectBar: (KuroStatsBar) -> Unit,
    onEditGoals: () -> Unit,
    onExport: (KuroStatsExportFormat) -> Unit,
) {
    item(key = "period") {
        PeriodPicker(selected = period, today = today, onSelect = onSelectPeriod)
    }
    item(key = "time") {
        ReadingTime(stats = periodStats, period = period)
    }
    item(key = "bars") {
        TimeBars(bars = periodStats.bars, onSelectBar = onSelectBar)
    }
    if (periodStats.durationMillis > 0) {
        item(key = "types") {
            TypeShares(comicsMillis = periodStats.comicsMillis, novelsMillis = periodStats.novelsMillis)
        }
    }
    item(key = "streak") {
        Streak(stats = stats, today = today, onEditGoals = onEditGoals)
    }
    if (periodStats.busiestHours != null) {
        item(key = "hours") {
            ReadingHours(stats = periodStats)
        }
    }
    if (periodStats.genres.isNotEmpty()) {
        item(key = "genres") {
            ReadGenres(genres = periodStats.genres.take(SHOWN_GENRES))
        }
    }
    item(key = "more") {
        MoreNumbers(stats = stats, onExport = onExport)
    }
}

@Composable
private fun NumbersTitle(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleLarge,
        fontWeight = FontWeight.Bold,
        modifier = modifier.semantics { heading() },
    )
}

@Composable
private fun PeriodPicker(selected: KuroStatsPeriod, today: LocalDate, onSelect: (KuroStatsPeriod) -> Unit) {
    Row(
        modifier = Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        KuroStatsPeriod.entries.forEach { period ->
            val isSelected = period == selected
            Surface(
                selected = isSelected,
                onClick = { onSelect(period) },
                shape = CircleShape,
                color = if (isSelected) MaterialTheme.colorScheme.onSurface else Color.Transparent,
                contentColor = if (isSelected) {
                    MaterialTheme.colorScheme.surface
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
            ) {
                Text(
                    text = when (period) {
                        KuroStatsPeriod.WEEK -> stringResource(MR.strings.kuro_numbers_week)
                        KuroStatsPeriod.MONTH -> today.monthName()
                        KuroStatsPeriod.YEAR -> today.year.toString()
                        KuroStatsPeriod.ALL -> stringResource(MR.strings.all)
                    },
                    style = MaterialTheme.typography.labelLarge,
                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp),
                )
            }
        }
    }
}

@Composable
private fun ReadingTime(stats: KuroPeriodStats, period: KuroStatsPeriod) {
    Column(
        modifier = Modifier.padding(horizontal = 20.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(
            text = shortDuration(stats.durationMillis),
            style = MaterialTheme.typography.displayMedium,
            fontWeight = FontWeight.Bold,
        )
        val previousMillis = stats.previousDurationMillis ?: return@Column
        val previousStart = stats.previousStart ?: return@Column
        val difference = stats.durationMillis - previousMillis
        if (difference == 0L) return@Column
        val amount = shortDuration(if (difference > 0) difference else -difference)
        val isMore = difference > 0
        Text(
            text = when (period) {
                KuroStatsPeriod.WEEK -> stringResource(
                    if (isMore) {
                        MR.strings.kuro_numbers_more_than_last_week
                    } else {
                        MR.strings.kuro_numbers_less_than_last_week
                    },
                    amount,
                )
                else -> stringResource(
                    if (isMore) MR.strings.kuro_numbers_more_than else MR.strings.kuro_numbers_less_than,
                    amount,
                    if (period == KuroStatsPeriod.YEAR) previousStart.year.toString() else previousStart.monthName(),
                )
            },
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** Reading time by day or month. Tapping one shows what was read then. */
@Composable
private fun TimeBars(bars: List<KuroStatsBar>, onSelectBar: (KuroStatsBar) -> Unit) {
    val longest = bars.maxOf { it.durationMillis }
    val colors = MaterialTheme.colorScheme
    val isByDay = bars.first().isDay
    val labelEvery = if (bars.size > MOST_LABELS) (bars.size + MOST_LABELS - 1) / MOST_LABELS else 1
    Column(
        modifier = Modifier.padding(horizontal = 20.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        if (longest > 0) {
            Text(
                text = stringResource(MR.strings.kuro_numbers_longest, shortDuration(longest)),
                style = MaterialTheme.typography.bodySmall,
                color = colors.onSurfaceVariant,
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth().height(150.dp),
            verticalAlignment = Alignment.Bottom,
        ) {
            bars.forEach { bar ->
                val description = "${bar.name()}, ${shortDuration(bar.durationMillis)}"
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clickable(
                            enabled = bar.durationMillis > 0,
                            interactionSource = null,
                            indication = null,
                            role = Role.Button,
                            onClick = { onSelectBar(bar) },
                        )
                        .semantics { contentDescription = description },
                    contentAlignment = Alignment.BottomCenter,
                ) {
                    val share = if (longest > 0) bar.durationMillis / longest.toFloat() else 0f
                    Box(
                        modifier = Modifier
                            .widthIn(max = 44.dp)
                            .fillMaxWidth(BAR_WIDTH)
                            .fillMaxHeight(share.coerceAtLeast(EMPTY_BAR))
                            .clip(RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp))
                            .background(if (bar.durationMillis > 0) colors.primary else colors.outlineVariant),
                    )
                }
            }
        }
        Row(modifier = Modifier.fillMaxWidth().clearAndSetSemantics {}) {
            bars.chunked(labelEvery).forEach { labelled ->
                Text(
                    text = labelled.first().start.shortLabel(isByDay, isWeek = isByDay && bars.size == 7),
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.onSurfaceVariant,
                    maxLines = 1,
                    softWrap = false,
                    textAlign = if (labelEvery == 1) TextAlign.Center else TextAlign.Start,
                    modifier = Modifier.weight(labelled.size.toFloat()),
                )
            }
        }
    }
}

@Composable
private fun TypeShares(comicsMillis: Long, novelsMillis: Long) {
    val comicsColor = MaterialTheme.colorScheme.primary
    val novelsColor = MaterialTheme.colorScheme.tertiary
    Column(
        modifier = Modifier.padding(horizontal = 20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(modifier = Modifier.fillMaxWidth().height(8.dp), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
            listOf(comicsMillis to comicsColor, novelsMillis to novelsColor).forEach { (millis, color) ->
                if (millis > 0) {
                    Box(
                        modifier = Modifier
                            .weight(millis.toFloat())
                            .fillMaxHeight()
                            .clip(CircleShape)
                            .background(color),
                    )
                }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(24.dp)) {
            TypeShare(stringResource(MR.strings.kuro_content_comics), comicsMillis, comicsColor)
            TypeShare(stringResource(MR.strings.kuro_content_novels), novelsMillis, novelsColor)
        }
    }
}

@Composable
private fun TypeShare(name: String, millis: Long, color: Color) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Box(modifier = Modifier.size(10.dp).clip(CircleShape).background(color))
        Text(
            text = name,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(text = shortDuration(millis), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
    }
}

/** The last seven days, each a moon that fills as its goal is met. */
@Composable
private fun Streak(stats: KuroReadingStats, today: LocalDate, onEditGoals: () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.padding(start = 20.dp, end = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            NumbersTitle(
                text = if (stats.currentStreakDays > 0) {
                    pluralStringResource(
                        MR.plurals.kuro_numbers_streak,
                        count = stats.currentStreakDays,
                        stats.currentStreakDays,
                    )
                } else {
                    stringResource(MR.strings.kuro_numbers_last_days)
                },
                modifier = Modifier.weight(1f),
            )
            TextButton(onClick = onEditGoals) { Text(stringResource(MR.strings.kuro_numbers_change_goal)) }
        }
        val days = stats.dailyActivity
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            days.forEachIndexed { index, day ->
                val date = LocalDate.fromEpochDays(today.toEpochDays() - (days.lastIndex - index))
                val goalShare = day.chaptersRead / stats.goals.dailyChapters.coerceAtLeast(1).toFloat()
                Column(
                    modifier = Modifier.weight(1f),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Moon(phase = { goalShare.coerceAtMost(1f) }, modifier = Modifier.size(34.dp))
                    Text(
                        text = date.format("EEEEE"),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = if (day.isCurrent) FontWeight.Bold else null,
                        color = if (day.isCurrent) {
                            MaterialTheme.colorScheme.onSurface
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                    )
                }
            }
        }
    }
}

/** The hours of the day around a clock with midnight on top. */
@Composable
private fun ReadingHours(stats: KuroPeriodStats) {
    val busiest = stats.busiestHours ?: return
    val hours = stats.hourMillis
    val busiestRange = List(HOURS_IN_BUSIEST_WINDOW) { (busiest.startHour + it) % hours.size }
    val longest = hours.max().coerceAtLeast(1)
    val colors = MaterialTheme.colorScheme
    val summary = stringResource(
        MR.strings.kuro_numbers_busiest,
        (busiest.share * 100).roundToInt(),
        hourName(busiest.startHour),
        hourName((busiest.startHour + HOURS_IN_BUSIEST_WINDOW) % hours.size),
    )
    Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        NumbersTitle(stringResource(MR.strings.kuro_numbers_when))
        Text(text = summary, style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
        Column(
            modifier = Modifier.fillMaxWidth().padding(top = 16.dp).clearAndSetSemantics {},
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            HourLabel(0)
            // The clock turns the same way in every language, so its sides must not swap
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    HourLabel(18)
                    Box(modifier = Modifier.size(210.dp), contentAlignment = Alignment.Center) {
                        Canvas(modifier = Modifier.fillMaxWidth().aspectRatio(1f)) {
                            val innerRadius = size.minDimension * 0.26f
                            val room = size.minDimension / 2 - innerRadius - 6.dp.toPx()
                            hours.forEachIndexed { hour, millis ->
                                val angle = 2 * PI * hour / hours.size - PI / 2
                                val length = (room * millis / longest).coerceAtLeast(2.dp.toPx())
                                val direction = Offset(
                                    cos(angle).toFloat(),
                                    sin(angle).toFloat(),
                                )
                                drawLine(
                                    color = when {
                                        millis == 0L -> colors.outlineVariant
                                        hour in busiestRange -> colors.primary
                                        else -> colors.primary.copy(alpha = 0.5f)
                                    },
                                    start = center + direction * innerRadius,
                                    end = center + direction * (innerRadius + length),
                                    strokeWidth = 9.dp.toPx(),
                                    cap = StrokeCap.Butt,
                                )
                            }
                        }
                        Text(
                            text = hourName(hours.indices.maxBy { hours[it] }),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                    HourLabel(6)
                }
            }
            HourLabel(12)
        }
    }
}

@Composable
private fun HourLabel(hour: Int) {
    Text(
        text = hourName(hour),
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(4.dp),
    )
}

@Composable
private fun ReadGenres(genres: List<KuroGenreReading>) {
    val most = genres.maxOf { it.chapterCount }
    Column(
        modifier = Modifier.padding(horizontal = 20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Row(verticalAlignment = Alignment.Bottom) {
            NumbersTitle(stringResource(MR.strings.kuro_numbers_what), modifier = Modifier.weight(1f))
            Text(
                text = stringResource(MR.strings.chapters),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        genres.forEach { genre ->
            val known = remember(genre.genre) { KURO_GENRES.find { it.id == genre.genre } }
            val look = known?.let { kuroGenreLook(it.id) }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainerHighest)
                        .then(if (look != null) Modifier.background(look.brush) else Modifier),
                    contentAlignment = Alignment.Center,
                ) {
                    if (look != null) {
                        Icon(imageVector = look.icon, contentDescription = null, tint = Color.White)
                    } else {
                        Text(text = genre.genre.take(1), fontWeight = FontWeight.Bold)
                    }
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = kuroGenreName(genre.genre),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Box(modifier = Modifier.weight(1f)) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(genre.chapterCount / most.toFloat())
                                    .height(8.dp)
                                    .clip(RoundedCornerShape(topEnd = 4.dp, bottomEnd = 4.dp))
                                    .background(MaterialTheme.colorScheme.primary),
                            )
                        }
                        Text(
                            text = genre.chapterCount.toString(),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.width(40.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MoreNumbers(stats: KuroReadingStats, onExport: (KuroStatsExportFormat) -> Unit) {
    var showsSources by rememberSaveable { mutableStateOf(false) }
    var showsFormats by remember { mutableStateOf(false) }
    Column(modifier = Modifier.animateContentSize()) {
        NumbersTitle(
            text = stringResource(MR.strings.label_more),
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
        )
        NumberRow(
            title = stringResource(MR.strings.kuro_stats_total_read),
            value = stats.totalChaptersRead.toString(),
        )
        if (stats.averageChapterDurationMs > 0) {
            NumberRow(
                title = stringResource(MR.strings.kuro_stats_avg_chapter),
                value = shortDuration(stats.averageChapterDurationMs),
            )
        }
        NumberRow(
            title = stringResource(MR.strings.kuro_numbers_works_finished),
            value = stats.completedMangaCount.toString(),
        )
        NumberRow(
            title = stringResource(MR.strings.kuro_stats_best_streak),
            value = pluralStringResource(MR.plurals.day, count = stats.longestStreakDays, stats.longestStreakDays),
        )
        if (stats.topSources.isNotEmpty()) {
            NumberRow(
                title = stringResource(MR.strings.kuro_stats_top_sources),
                icon = if (showsSources) {
                    MaterialSymbols.Rounded.KeyboardArrowUp
                } else {
                    MaterialSymbols.Rounded.KeyboardArrowDown
                },
                onClick = { showsSources = !showsSources },
            )
            if (showsSources) {
                stats.topSources.forEach { source ->
                    NumberRow(
                        title = source.name,
                        value = pluralStringResource(
                            MR.plurals.manga_num_chapters,
                            count = source.chaptersRead,
                            source.chaptersRead,
                        ),
                        isSmall = true,
                    )
                }
            }
        }
        Box {
            NumberRow(
                title = stringResource(MR.strings.kuro_stats_export),
                icon = MaterialSymbols.Rounded.KeyboardArrowDown,
                onClick = { showsFormats = true },
            )
            DropdownMenu(expanded = showsFormats, onDismissRequest = { showsFormats = false }) {
                val formats = listOf(
                    KuroStatsExportFormat.JSON to MR.strings.kuro_stats_export_json,
                    KuroStatsExportFormat.CSV to MR.strings.kuro_stats_export_csv,
                )
                formats.forEach { (format, labelRes) ->
                    DropdownMenuItem(
                        text = { Text(stringResource(labelRes)) },
                        onClick = {
                            showsFormats = false
                            onExport(format)
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun NumberRow(
    title: String,
    value: String? = null,
    icon: ImageVector? = null,
    isSmall: Boolean = false,
    onClick: (() -> Unit)? = null,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (onClick != null) Modifier.clickable(role = Role.Button, onClick = onClick) else Modifier)
            .padding(horizontal = 20.dp, vertical = if (isSmall) 8.dp else 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title,
            style = if (isSmall) MaterialTheme.typography.bodyMedium else MaterialTheme.typography.bodyLarge,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f).padding(end = 12.dp),
        )
        if (value != null) {
            Text(
                text = value,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** The titles read on the day or in the month of a bar. */
@Composable
fun KuroNumbersBarSheet(
    bar: KuroStatsBar,
    records: List<KuroReadingRecord>,
    mangas: Map<Long, Manga>,
    onClickManga: (Long) -> Unit,
    onDismissRequest: () -> Unit,
) {
    val titles = remember(bar, records, mangas) {
        KuroPeriodStatsCalculator.titlesRead(records, mangas, bar.start, bar.end)
    }
    AdaptiveSheet(onDismissRequest = onDismissRequest) {
        LazyColumn(contentPadding = PaddingValues(vertical = 20.dp)) {
            item(key = "title") {
                Column(modifier = Modifier.padding(horizontal = 20.dp)) {
                    NumbersTitle(bar.name())
                    Text(
                        text = shortDuration(bar.durationMillis),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                }
            }
            items(titles.size, key = { titles[it].manga.id }) { index ->
                val title = titles[index]
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(role = Role.Button) { onClickManga(title.manga.id) }
                        .padding(horizontal = 20.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    MangaCover.Book(
                        data = title.manga.asMangaCover(),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.width(44.dp),
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = title.manga.title,
                            style = MaterialTheme.typography.titleSmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = pluralStringResource(
                                MR.plurals.manga_num_chapters,
                                count = title.chapterCount,
                                title.chapterCount,
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Text(
                        text = shortDuration(title.durationMillis),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

private val KuroStatsBar.isDay: Boolean get() = start.daysUntil(end) == 1

private fun KuroStatsBar.name(): String {
    return if (isDay) start.format("EEEE d MMMM") else start.format("LLLL yyyy")
}

private fun LocalDate.shortLabel(isByDay: Boolean, isWeek: Boolean): String = when {
    isWeek -> format("EEEEE")
    isByDay -> day.toString()
    else -> format("LLLLL")
}

internal fun LocalDate.monthName(): String = format("LLLL")

internal fun LocalDate.dayAndMonth(): String = format("d MMMM")

private fun LocalDate.format(pattern: String): String =
    DateTimeFormatter.ofPattern(pattern).format(toJavaLocalDate())

@Composable
private fun hourName(hour: Int): String {
    val pattern = if (DateFormat.is24HourFormat(LocalContext.current)) "HH:mm" else "h a"
    return LocalTime.of(hour, 0).format(DateTimeFormatter.ofPattern(pattern))
}

/** The name of a genre from [KURO_GENRES], or of one that only a source knows. */
@Composable
internal fun kuroGenreName(genre: String): String {
    return KURO_GENRES.find { it.id == genre }?.let { stringResource(it.labelRes) } ?: genre
}

/** Hours without days, and seconds only when there is less than a minute. */
@Composable
private fun shortDuration(millis: Long): String {
    val duration = millis.milliseconds
    if (duration >= 1.hours) {
        val hours = stringResource(MR.strings.hour_short, duration.inWholeHours.toInt())
        val minutesLeft = (duration.inWholeMinutes % 60).toInt()
        if (minutesLeft == 0 || duration >= 10.hours) return hours
        return "$hours ${stringResource(MR.strings.minute_short, minutesLeft)}"
    }
    val rounded = if (duration >= 1.minutes) duration.inWholeMinutes.minutes else duration
    return rounded.toDurationString(LocalContext.current, fallback = stringResource(MR.strings.minute_short, 0))
}

private const val SHOWN_GENRES = 6
private const val MOST_LABELS = 12
private const val BAR_WIDTH = 0.7f
private const val EMPTY_BAR = 0.012f
