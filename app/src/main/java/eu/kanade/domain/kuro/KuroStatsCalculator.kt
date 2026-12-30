package eu.kanade.domain.kuro

import androidx.compose.runtime.Immutable
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.isoDayNumber
import kotlinx.datetime.minus
import kotlinx.datetime.number
import kotlinx.datetime.plus
import kotlinx.datetime.toJavaLocalDate
import kotlinx.datetime.toLocalDateTime
import tachiyomi.domain.chapter.model.Chapter
import tachiyomi.domain.history.model.History
import tachiyomi.domain.history.model.HistoryWithRelations
import tachiyomi.domain.library.model.LibraryManga
import tachiyomi.domain.manga.model.MangaStatus
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.time.Clock
import kotlin.time.Instant

@Immutable
data class KuroReadingGoals(
    val dailyChapters: Int = 5,
    val weeklyChapters: Int = 25,
    val dailyMinutes: Int = 30,
)

@Immutable
data class KuroActivityBucket(
    val label: String,
    val chaptersRead: Int,
    val durationMillis: Long,
    val isCurrent: Boolean = false,
)

@Immutable
data class KuroRankedStat(
    val id: Long,
    val name: String,
    val chaptersRead: Int,
    val mangaCount: Int,
    val fraction: Float,
)

/** One time something was read. */
@Immutable
data class KuroReadingRecord(
    val mangaId: Long,
    val at: LocalDateTime,
    val durationMillis: Long,
    val isChapterFinished: Boolean,
)

@Immutable
data class KuroReadingStats(
    val totalChaptersRead: Int,
    val totalReadDurationMs: Long,
    val averageChapterDurationMs: Long,
    val completedMangaCount: Int,
    val readingMangaCount: Int,
    val currentStreakDays: Int,
    val longestStreakDays: Int,
    val readToday: Boolean,
    val todayChapters: Int,
    val todayDurationMs: Long,
    val weekChapters: Int,
    val weekDurationMs: Long,
    val goals: KuroReadingGoals,
    val dailyActivity: List<KuroActivityBucket>,
    val weeklyActivity: List<KuroActivityBucket>,
    val monthlyActivity: List<KuroActivityBucket>,
    val topGenres: List<KuroRankedStat>,
    val topSources: List<KuroRankedStat>,
    val records: List<KuroReadingRecord>,
)

@Immutable
data class KuroMangaReadingStats(
    val readChapters: Int,
    val totalChapters: Int,
    val totalReadDurationMs: Long,
    val averageChapterDurationMs: Long,
    val lastReadAtMillis: Long?,
    val sessionCount: Int,
)

object KuroStatsCalculator {

    private data class DayAggregate(
        var chapters: Int = 0,
        var durationMillis: Long = 0L,
        var hasActivity: Boolean = false,
    )

    private data class GenreAcc(
        var chapters: Int = 0,
        var mangaCount: Int = 0,
    )

    private data class SourceAcc(
        var chapters: Int = 0,
        var mangaCount: Int = 0,
    )

    fun calculate(
        libraryManga: List<LibraryManga>,
        history: List<HistoryWithRelations>,
        sessions: List<KuroReadingSession>,
        totalReadDurationFromDb: Long,
        sourceNames: Map<Long, String>,
        goals: KuroReadingGoals,
        nowMillis: Long = Clock.System.now().toEpochMilliseconds(),
        timeZone: TimeZone = TimeZone.currentSystemDefault(),
        locale: Locale = Locale.getDefault(),
    ): KuroReadingStats {
        val distinctManga = libraryManga.distinctBy { it.id }
        val libraryIds = distinctManga.mapTo(HashSet()) { it.id }
        val today = Instant.fromEpochMilliseconds(nowMillis).toLocalDateTime(timeZone).date

        val dayMap = HashMap<LocalDate, DayAggregate>()
        val records = readingRecords(history, sessions, timeZone)
        for (record in records) {
            val day = dayMap.getOrPut(record.at.date) { DayAggregate() }
            if (record.isChapterFinished) day.chapters += 1
            day.durationMillis += record.durationMillis
            if (record.isChapterFinished || record.durationMillis >= MIN_ACTIVE_SESSION_MS) day.hasActivity = true
        }

        val activeDates = dayMap.entries
            .asSequence()
            .filter { it.value.hasActivity }
            .map { it.key }
            .toSet()

        val readToday = today in activeDates
        var currentStreak = 0
        var cursor = if (readToday) today else today.minus(DatePeriod(days = 1))
        while (cursor in activeDates) {
            currentStreak++
            cursor = cursor.minus(DatePeriod(days = 1))
        }

        val sortedDates = activeDates.sorted()
        var longestStreak = currentStreak
        var run = 0
        var prevDate: LocalDate? = null
        for (date in sortedDates) {
            run = if (prevDate != null && prevDate.plus(DatePeriod(days = 1)) == date) {
                run + 1
            } else {
                1
            }
            if (run > longestStreak) longestStreak = run
            prevDate = date
        }

        val todayAgg = dayMap[today]
        val todayChapters = todayAgg?.chapters ?: 0
        val todayDurationMs = todayAgg?.durationMillis ?: 0L

        val weekStart = today.minus(DatePeriod(days = 6))
        var weekChapters = 0
        var weekDurationMs = 0L
        for (offset in 0..6) {
            val d = weekStart.plus(DatePeriod(days = offset))
            dayMap[d]?.let { agg ->
                weekChapters += agg.chapters
                weekDurationMs += agg.durationMillis
            }
        }

        val dayFormatter = DateTimeFormatter.ofPattern("EEE", locale)
        val weekFormatter = DateTimeFormatter.ofPattern("d/M", locale)
        val monthFormatter = DateTimeFormatter.ofPattern("MMM", locale)

        val dailyActivity = (6 downTo 0).map { daysAgo ->
            val date = today.minus(DatePeriod(days = daysAgo))
            val agg = dayMap[date]
            KuroActivityBucket(
                label = dayFormatter.format(date.toJavaLocalDate()),
                chaptersRead = agg?.chapters ?: 0,
                durationMillis = agg?.durationMillis ?: 0L,
                isCurrent = daysAgo == 0,
            )
        }

        val currentWeekMonday = today.minus(DatePeriod(days = today.dayOfWeek.isoDayNumber - 1))
        val weeklyActivity = (7 downTo 0).map { weeksAgo ->
            val ws = currentWeekMonday.minus(DatePeriod(days = weeksAgo * 7))
            var ch = 0
            var dur = 0L
            for (d in 0..6) {
                dayMap[ws.plus(DatePeriod(days = d))]?.let { agg ->
                    ch += agg.chapters
                    dur += agg.durationMillis
                }
            }
            KuroActivityBucket(
                label = weekFormatter.format(ws.toJavaLocalDate()),
                chaptersRead = ch,
                durationMillis = dur,
                isCurrent = weeksAgo == 0,
            )
        }

        val currentMonthIdx = (today.year * 12) + (today.month.number - 1)
        val monthlyActivity = (5 downTo 0).map { monthsAgo ->
            val idx = currentMonthIdx - monthsAgo
            val yr = idx / 12
            val mo = (idx % 12) + 1
            var ch = 0
            var dur = 0L
            for ((date, agg) in dayMap) {
                if (date.year == yr && date.month.number == mo) {
                    ch += agg.chapters
                    dur += agg.durationMillis
                }
            }
            val labelDate = LocalDate(yr, mo, 1)
            KuroActivityBucket(
                label = monthFormatter.format(labelDate.toJavaLocalDate()),
                chaptersRead = ch,
                durationMillis = dur,
                isCurrent = monthsAgo == 0,
            )
        }

        val libraryChaptersRead = distinctManga.sumOf { it.readCount.coerceAtLeast(0L) }.toInt()
        val nonLibraryCompleted = sessions.count { it.chapterCompleted && it.mangaId !in libraryIds }
        val totalChaptersRead = libraryChaptersRead + nonLibraryCompleted

        val totalSessionDuration = sessions.sumOf { it.durationMillis.coerceAtLeast(0L) }
        val totalReadDurationMs = maxOf(totalReadDurationFromDb.coerceAtLeast(0L), totalSessionDuration)
        val averageChapterDurationMs = if (totalChaptersRead > 0 && totalReadDurationMs > 0L) {
            totalReadDurationMs / totalChaptersRead
        } else {
            0L
        }

        val completedMangaCount = distinctManga.count {
            it.manga.status == MangaStatus.Completed && it.unreadCount == 0L
        }
        val readingMangaCount = distinctManga.count {
            it.hasStarted && it.unreadCount > 0L
        }

        val genreAcc = HashMap<String, GenreAcc>()
        val sourceAcc = HashMap<Long, SourceAcc>()
        for (item in distinctManga) {
            val readCnt = item.readCount.coerceAtLeast(0L).toInt()
            if (readCnt <= 0 && !item.hasStarted) continue
            val effectiveChapters = readCnt.coerceAtLeast(1)

            item.manga.genre.orEmpty()
                .map { it.trim() }
                .filter { it.isNotEmpty() }
                .distinct()
                .forEach { genreName ->
                    val acc = genreAcc.getOrPut(genreName) { GenreAcc() }
                    acc.chapters += effectiveChapters
                    acc.mangaCount += 1
                }

            val src = sourceAcc.getOrPut(item.manga.source) { SourceAcc() }
            src.chapters += effectiveChapters
            src.mangaCount += 1
        }

        val sortedGenres = genreAcc.entries
            .sortedWith(
                compareByDescending<Map.Entry<String, GenreAcc>> { it.value.chapters }
                    .thenByDescending { it.value.mangaCount },
            )
            .take(8)
        val maxGenreChapters = sortedGenres.maxOfOrNull { it.value.chapters }?.coerceAtLeast(1) ?: 1
        val topGenres = sortedGenres.mapIndexed { idx, (name, acc) ->
            KuroRankedStat(
                id = idx.toLong(),
                name = name,
                chaptersRead = acc.chapters,
                mangaCount = acc.mangaCount,
                fraction = acc.chapters.toFloat() / maxGenreChapters.toFloat(),
            )
        }

        val sortedSources = sourceAcc.entries
            .sortedWith(
                compareByDescending<Map.Entry<Long, SourceAcc>> { it.value.chapters }
                    .thenByDescending { it.value.mangaCount },
            )
            .take(6)
        val maxSourceChapters = sortedSources.maxOfOrNull { it.value.chapters }?.coerceAtLeast(1) ?: 1
        val topSources = sortedSources.map { (sourceId, acc) ->
            KuroRankedStat(
                id = sourceId,
                name = sourceNames[sourceId] ?: sourceId.toString(),
                chaptersRead = acc.chapters,
                mangaCount = acc.mangaCount,
                fraction = acc.chapters.toFloat() / maxSourceChapters.toFloat(),
            )
        }

        return KuroReadingStats(
            totalChaptersRead = totalChaptersRead,
            totalReadDurationMs = totalReadDurationMs,
            averageChapterDurationMs = averageChapterDurationMs,
            completedMangaCount = completedMangaCount,
            readingMangaCount = readingMangaCount,
            currentStreakDays = currentStreak,
            longestStreakDays = longestStreak,
            readToday = readToday,
            todayChapters = todayChapters,
            todayDurationMs = todayDurationMs,
            weekChapters = weekChapters,
            weekDurationMs = weekDurationMs,
            goals = goals,
            dailyActivity = dailyActivity,
            weeklyActivity = weeklyActivity,
            monthlyActivity = monthlyActivity,
            topGenres = topGenres,
            topSources = topSources,
            records = records,
        )
    }

    /** Everything that was read. History fills in what came before sessions were kept, without counting it twice. */
    fun readingRecords(
        history: List<HistoryWithRelations>,
        sessions: List<KuroReadingSession>,
        timeZone: TimeZone = TimeZone.currentSystemDefault(),
    ): List<KuroReadingRecord> {
        val fromSessions = sessions.filter { it.timestampMillis > 0L }.map { session ->
            KuroReadingRecord(
                mangaId = session.mangaId,
                at = Instant.fromEpochMilliseconds(session.timestampMillis).toLocalDateTime(timeZone),
                durationMillis = session.durationMillis.coerceAtLeast(0L),
                isChapterFinished = session.chapterCompleted,
            )
        }
        val sessionChapterIds = sessions.mapTo(HashSet()) { it.chapterId }
        val fromHistory = history.filter { it.chapterId !in sessionChapterIds }.mapNotNull { item ->
            val readAt = item.readAt ?: return@mapNotNull null
            KuroReadingRecord(
                mangaId = item.mangaId,
                at = readAt.toLocalDateTime(timeZone),
                durationMillis = item.readDuration.coerceAtLeast(0L),
                isChapterFinished = true,
            )
        }
        return fromSessions + fromHistory
    }

    fun calculateMangaStats(
        chapters: List<Chapter>,
        history: List<History>,
        sessionsForManga: List<KuroReadingSession>,
    ): KuroMangaReadingStats {
        val totalChapters = chapters.size
        val readChapters = chapters.count { it.read }
        val historyDuration = history.sumOf { it.readDuration.coerceAtLeast(0L) }
        val sessionDuration = sessionsForManga.sumOf { it.durationMillis.coerceAtLeast(0L) }
        val totalDurationMs = maxOf(historyDuration, sessionDuration)
        val averageChapterMs = if (readChapters > 0 && totalDurationMs > 0L) {
            totalDurationMs / readChapters
        } else {
            0L
        }
        val historyMaxReadAt = history.mapNotNull { it.readAt?.toEpochMilliseconds() }.maxOrNull() ?: 0L
        val sessionMaxReadAt = sessionsForManga.maxOfOrNull { it.timestampMillis } ?: 0L
        val lastReadAt = maxOf(historyMaxReadAt, sessionMaxReadAt).takeIf { it > 0L }
        val sessionCount = maxOf(
            sessionsForManga.count { it.durationMillis > 0L },
            history.count { it.readAt != null },
        )
        return KuroMangaReadingStats(
            readChapters = readChapters,
            totalChapters = totalChapters,
            totalReadDurationMs = totalDurationMs,
            averageChapterDurationMs = averageChapterMs,
            lastReadAtMillis = lastReadAt,
            sessionCount = sessionCount,
        )
    }

    private const val MIN_ACTIVE_SESSION_MS = 10_000L
}
