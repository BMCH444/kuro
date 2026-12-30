package eu.kanade.domain.kuro

import androidx.compose.runtime.Immutable
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.LocalDate
import kotlinx.datetime.daysUntil
import kotlinx.datetime.minus
import kotlinx.datetime.number
import kotlinx.datetime.plus
import tachiyomi.domain.manga.model.Manga
import tachiyomi.domain.source.model.isNovelSource

enum class KuroStatsPeriod { WEEK, MONTH, YEAR, ALL }

/** A day, or a month when the period is long. [end] is the day after its last. */
@Immutable
data class KuroStatsBar(
    val start: LocalDate,
    val end: LocalDate,
    val durationMillis: Long,
)

/** What was read of one title. */
@Immutable
data class KuroTitleReading(
    val manga: Manga,
    val durationMillis: Long,
    val chapterCount: Int,
)

@Immutable
data class KuroGenreReading(val genre: String, val chapterCount: Int)

/** The [HOURS_IN_BUSIEST_WINDOW] hours in a row with the most reading. */
@Immutable
data class KuroBusiestHours(val startHour: Int, val share: Float)

@Immutable
data class KuroPeriodStats(
    val durationMillis: Long,
    /** How long was read by this point of the period before, null when nothing was. */
    val previousDurationMillis: Long?,
    val previousStart: LocalDate?,
    val bars: List<KuroStatsBar>,
    val comicsMillis: Long,
    val novelsMillis: Long,
    val hourMillis: List<Long>,
    val busiestHours: KuroBusiestHours?,
    val genres: List<KuroGenreReading>,
)

object KuroPeriodStatsCalculator {

    fun calculate(
        records: List<KuroReadingRecord>,
        mangas: Map<Long, Manga>,
        period: KuroStatsPeriod,
        today: LocalDate,
    ): KuroPeriodStats {
        val firstRead = records.minOfOrNull { it.at.date } ?: today
        val start = when (period) {
            KuroStatsPeriod.WEEK -> today.minus(DatePeriod(days = 6))
            KuroStatsPeriod.MONTH -> today.firstOfMonth()
            KuroStatsPeriod.YEAR -> LocalDate(today.year, 1, 1)
            KuroStatsPeriod.ALL -> maxOf(firstRead, today.minus(DatePeriod(months = MAX_MONTH_BARS - 1))).firstOfMonth()
        }
        val end = when (period) {
            KuroStatsPeriod.WEEK -> today.plus(DatePeriod(days = 1))
            KuroStatsPeriod.MONTH, KuroStatsPeriod.ALL -> today.firstOfMonth().plus(DatePeriod(months = 1))
            KuroStatsPeriod.YEAR -> LocalDate(today.year + 1, 1, 1)
        }
        val shown = if (period == KuroStatsPeriod.ALL) records else records.between(start, end)
        val previousStart = when (period) {
            KuroStatsPeriod.WEEK -> start.minus(DatePeriod(days = 7))
            KuroStatsPeriod.MONTH -> start.minus(DatePeriod(months = 1))
            KuroStatsPeriod.YEAR -> start.minus(DatePeriod(years = 1))
            KuroStatsPeriod.ALL -> null
        }
        val previousDuration = previousStart?.let {
            val elapsedDays = start.daysUntil(today) + 1
            records.between(it, minOf(it.plus(DatePeriod(days = elapsedDays)), start)).sumOf { it.durationMillis }
        }
        val (novelRecords, comicRecords) = shown.partition { record ->
            mangas[record.mangaId]?.let { isNovelSource(it.source) } == true
        }
        val hourMillis = List(HOURS_IN_DAY) { hour ->
            shown.sumOf { if (it.at.hour == hour) it.durationMillis else 0L }
        }
        return KuroPeriodStats(
            durationMillis = shown.sumOf { it.durationMillis },
            previousDurationMillis = previousDuration?.takeIf { it > 0L },
            previousStart = previousStart,
            bars = bars(shown, start, end, isByDay = period == KuroStatsPeriod.WEEK || period == KuroStatsPeriod.MONTH),
            comicsMillis = comicRecords.sumOf { it.durationMillis },
            novelsMillis = novelRecords.sumOf { it.durationMillis },
            hourMillis = hourMillis,
            busiestHours = busiestHours(hourMillis),
            genres = genres(shown, mangas),
        )
    }

    /** The titles read from [start] until [end], those that took longest first. */
    fun titlesRead(
        records: List<KuroReadingRecord>,
        mangas: Map<Long, Manga>,
        start: LocalDate,
        end: LocalDate,
    ): List<KuroTitleReading> {
        return records.between(start, end)
            .groupBy { it.mangaId }
            .mapNotNull { (mangaId, mangaRecords) ->
                KuroTitleReading(
                    manga = mangas[mangaId] ?: return@mapNotNull null,
                    durationMillis = mangaRecords.sumOf { it.durationMillis },
                    chapterCount = mangaRecords.count { it.isChapterFinished },
                )
            }
            .sortedWith(
                compareByDescending<KuroTitleReading> {
                    it.durationMillis
                }.thenByDescending { it.chapterCount },
            )
    }

    /** How often each genre was read, whatever way the sources spell it. */
    fun genres(records: List<KuroReadingRecord>, mangas: Map<Long, Manga>): List<KuroGenreReading> {
        val finishedCounts = records.filter { it.isChapterFinished }.groupingBy { it.mangaId }.eachCount()
        val chapterCounts = mutableMapOf<String, Int>()
        finishedCounts.forEach { (mangaId, count) ->
            val genres = mangas[mangaId]?.genre.orEmpty().filter { it.isNotBlank() }.map(::genreIdOrLabel).distinct()
            genres.forEach { chapterCounts.merge(it, count, Int::plus) }
        }
        return chapterCounts.map { KuroGenreReading(it.key, it.value) }.sortedByDescending { it.chapterCount }
    }

    private fun genreIdOrLabel(label: String): String {
        val normalizedLabel = KuroCrossSourceGenreMatcher.normalizeToken(label)
        return KURO_GENRES.find { normalizedLabel in it.normalizedAliases }?.id ?: label.trim()
    }

    private fun bars(
        records: List<KuroReadingRecord>,
        start: LocalDate,
        end: LocalDate,
        isByDay: Boolean,
    ): List<KuroStatsBar> {
        val step = if (isByDay) DatePeriod(days = 1) else DatePeriod(months = 1)
        return generateSequence(start) { it.plus(step) }.takeWhile { it < end }.map { barStart ->
            val barEnd = barStart.plus(step)
            KuroStatsBar(barStart, barEnd, records.between(barStart, barEnd).sumOf { it.durationMillis })
        }.toList()
    }

    private fun busiestHours(hourMillis: List<Long>): KuroBusiestHours? {
        val total = hourMillis.sum()
        if (total == 0L) return null
        fun windowMillis(startHour: Int) = List(HOURS_IN_BUSIEST_WINDOW) { hourMillis[(startHour + it) % HOURS_IN_DAY] }
            .sum()
        val startHour = hourMillis.indices.maxBy(::windowMillis)
        return KuroBusiestHours(startHour, windowMillis(startHour).toFloat() / total)
    }

    private fun List<KuroReadingRecord>.between(start: LocalDate, end: LocalDate): List<KuroReadingRecord> {
        return filter { it.at.date >= start && it.at.date < end }
    }
}

const val HOURS_IN_BUSIEST_WINDOW = 2
private const val HOURS_IN_DAY = 24
private const val MAX_MONTH_BARS = 24
