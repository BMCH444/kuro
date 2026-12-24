package eu.kanade.domain.kuro

import androidx.compose.runtime.Immutable
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.LocalDate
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
import tachiyomi.domain.manga.model.MangaCover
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

@Immutable
data class KuroRecentReadItem(
    val mangaId: Long,
    val title: String,
    val chapterNumber: Double,
    val readAtMillis: Long,
    val readDurationMs: Long,
    val coverData: MangaCover,
)

enum class KuroAchievementId {
    FIRST_CHAPTER,
    READER_50,
    READER_250,
    READER_1000,
    STREAK_3,
    STREAK_7,
    STREAK_30,
    TIME_10H,
    COMPLETED_5,
    GOAL_CRUSHER,
}

@Immutable
data class KuroAchievement(
    val id: KuroAchievementId,
    val current: Int,
    val target: Int,
    val unlocked: Boolean,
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
    val recentlyRead: List<KuroRecentReadItem>,
    val achievements: List<KuroAchievement>,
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
        val sessionChapterIds = HashSet<Long>()

        for (session in sessions) {
            if (session.timestampMillis <= 0L) continue
            sessionChapterIds += session.chapterId
            val date = Instant.fromEpochMilliseconds(session.timestampMillis).toLocalDateTime(timeZone).date
            val agg = dayMap.getOrPut(date) { DayAggregate() }
            if (session.chapterCompleted) {
                agg.chapters += 1
                agg.hasActivity = true
            }
            if (session.durationMillis > 0L) {
                agg.durationMillis += session.durationMillis
                if (session.durationMillis >= MIN_ACTIVE_SESSION_MS) {
                    agg.hasActivity = true
                }
            }
        }

        // Backfill pre-v0.4.0 activity from history without double-counting session-tracked chapters.
        for (item in history) {
            val readAt = item.readAt ?: continue
            if (item.chapterId in sessionChapterIds) continue
            val date = readAt.toLocalDateTime(timeZone).date
            val agg = dayMap.getOrPut(date) { DayAggregate() }
            agg.chapters += 1
            agg.durationMillis += item.readDuration.coerceAtLeast(0L)
            agg.hasActivity = true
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

        val recentlyRead = history
            .filter { it.readAt != null }
            .sortedByDescending { it.readAt?.toEpochMilliseconds() ?: 0L }
            .distinctBy { it.mangaId }
            .take(8)
            .map { h ->
                KuroRecentReadItem(
                    mangaId = h.mangaId,
                    title = h.title,
                    chapterNumber = h.chapterNumber,
                    readAtMillis = h.readAt?.toEpochMilliseconds() ?: 0L,
                    readDurationMs = h.readDuration.coerceAtLeast(0L),
                    coverData = h.coverData,
                )
            }

        val totalMinutes = (totalReadDurationMs / 60_000L).toInt()
        val dailyGoalTarget = goals.dailyChapters.coerceAtLeast(1)
        val bestDayChapters = dayMap.values.maxOfOrNull { it.chapters } ?: 0
        val achievements = listOf(
            KuroAchievement(
                id = KuroAchievementId.FIRST_CHAPTER,
                current = totalChaptersRead.coerceAtMost(1),
                target = 1,
                unlocked = totalChaptersRead >= 1,
            ),
            KuroAchievement(
                id = KuroAchievementId.READER_50,
                current = totalChaptersRead.coerceAtMost(50),
                target = 50,
                unlocked = totalChaptersRead >= 50,
            ),
            KuroAchievement(
                id = KuroAchievementId.READER_250,
                current = totalChaptersRead.coerceAtMost(250),
                target = 250,
                unlocked = totalChaptersRead >= 250,
            ),
            KuroAchievement(
                id = KuroAchievementId.READER_1000,
                current = totalChaptersRead.coerceAtMost(1000),
                target = 1000,
                unlocked = totalChaptersRead >= 1000,
            ),
            KuroAchievement(
                id = KuroAchievementId.STREAK_3,
                current = longestStreak.coerceAtMost(3),
                target = 3,
                unlocked = longestStreak >= 3,
            ),
            KuroAchievement(
                id = KuroAchievementId.STREAK_7,
                current = longestStreak.coerceAtMost(7),
                target = 7,
                unlocked = longestStreak >= 7,
            ),
            KuroAchievement(
                id = KuroAchievementId.STREAK_30,
                current = longestStreak.coerceAtMost(30),
                target = 30,
                unlocked = longestStreak >= 30,
            ),
            KuroAchievement(
                id = KuroAchievementId.TIME_10H,
                current = totalMinutes.coerceAtMost(600),
                target = 600,
                unlocked = totalReadDurationMs >= TEN_HOURS_MS,
            ),
            KuroAchievement(
                id = KuroAchievementId.COMPLETED_5,
                current = completedMangaCount.coerceAtMost(5),
                target = 5,
                unlocked = completedMangaCount >= 5,
            ),
            KuroAchievement(
                id = KuroAchievementId.GOAL_CRUSHER,
                current = bestDayChapters.coerceAtMost(dailyGoalTarget),
                target = dailyGoalTarget,
                unlocked = bestDayChapters >= dailyGoalTarget,
            ),
        )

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
            recentlyRead = recentlyRead,
            achievements = achievements,
        )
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
    private const val TEN_HOURS_MS = 10L * 3600L * 1000L
}
