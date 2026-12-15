package eu.kanade.domain.kuro

import io.kotest.matchers.collections.shouldContain
import io.kotest.matchers.shouldBe
import kotlinx.datetime.TimeZone
import kotlinx.serialization.json.Json
import org.junit.jupiter.api.Test
import tachiyomi.domain.chapter.model.Chapter
import tachiyomi.domain.history.model.History
import tachiyomi.domain.history.model.HistoryWithRelations
import tachiyomi.domain.library.model.LibraryManga
import tachiyomi.domain.manga.model.Manga
import tachiyomi.domain.manga.model.MangaCover
import tachiyomi.domain.manga.model.MangaStatus
import java.util.Locale
import kotlin.time.Instant
import io.kotest.matchers.string.shouldContain as stringShouldContain

class KuroStatsCalculatorTest {

    private val json = Json { ignoreUnknownKeys = true }

    @Test
    fun `reading session store encode and decode handles corrupt input cleanly`() {
        val list = listOf(
            KuroReadingSession(mangaId = 1L, chapterId = 10L, timestampMillis = 1_000L, durationMillis = 30_000L, true),
        )
        val raw = KuroReadingSessionStore.encode(json, list)
        KuroReadingSessionStore.decode(json, raw) shouldBe list
        KuroReadingSessionStore.decode(json, "{corrupt") shouldBe emptyList()
        KuroReadingSessionStore.decode(json, "") shouldBe emptyList()
    }

    @Test
    fun `calculator computes streaks goals genres sources and deduplicates history`() {
        val dayMillis = 86_400_000L
        val nowMillis = 1_700_000_000_000L + (12 * 3_600_000L) // Fixed UTC timestamp cleanly mid-day

        val manga1 = Manga.create().copy(
            id = 1L,
            source = 100L,
            title = "Solo",
            genre = listOf("Action", "Fantasy"),
            status = MangaStatus.Completed,
            favoriteAt = Instant.fromEpochMilliseconds(nowMillis - 10 * dayMillis),
        )
        val manga2 = Manga.create().copy(
            id = 2L,
            source = 200L,
            title = "Ongoing",
            genre = listOf("Action", "Mystery"),
            status = MangaStatus.Ongoing,
            favoriteAt = Instant.fromEpochMilliseconds(nowMillis - 5 * dayMillis),
        )

        val library = listOf(
            LibraryManga(manga1, listOf(1L), 10L, 10L, 0L, null, null, null),
            LibraryManga(manga2, listOf(1L), 20L, 5L, 0L, null, null, null),
        )

        val sessions = listOf(
            // Today: chapter 101 completed + 20m reading
            KuroReadingSession(1L, 101L, nowMillis - 1_000L, 1_200_000L, chapterCompleted = true),
            // Yesterday: chapter 102 completed
            KuroReadingSession(1L, 102L, nowMillis - dayMillis, 600_000L, chapterCompleted = true),
            // Two days ago: chapter 103 completed
            KuroReadingSession(2L, 103L, nowMillis - 2 * dayMillis, 600_000L, chapterCompleted = true),
        )

        val history = listOf(
            // Same chapterId 101 -> must NOT be double counted in daily/today buckets!
            HistoryWithRelations(
                id = 1L,
                chapterId = 101L,
                mangaId = 1L,
                title = "Solo",
                chapterNumber = 10.0,
                readAt = Instant.fromEpochMilliseconds(nowMillis - 1_000L),
                readDuration = 1_200_000L,
                coverData = MangaCover(1L, 100L, true, null, null),
            ),
            // Different older chapter 99 three days ago -> extends streak to 4 days!
            HistoryWithRelations(
                id = 2L,
                chapterId = 99L,
                mangaId = 2L,
                title = "Ongoing",
                chapterNumber = 5.0,
                readAt = Instant.fromEpochMilliseconds(nowMillis - 3 * dayMillis),
                readDuration = 300_000L,
                coverData = MangaCover(2L, 200L, true, null, null),
            ),
        )

        val stats = KuroStatsCalculator.calculate(
            libraryManga = library,
            history = history,
            sessions = sessions,
            totalReadDurationFromDb = 3_000_000L,
            sourceNames = mapOf(100L to "Source A", 200L to "Source B"),
            goals = KuroReadingGoals(dailyChapters = 1, weeklyChapters = 10, dailyMinutes = 15),
            nowMillis = nowMillis,
            timeZone = TimeZone.UTC,
            locale = Locale.ENGLISH,
        )

        stats.totalChaptersRead shouldBe 15
        stats.totalReadDurationMs shouldBe 3_000_000L
        stats.averageChapterDurationMs shouldBe 200_000L
        stats.completedMangaCount shouldBe 1
        stats.readingMangaCount shouldBe 1
        stats.readToday shouldBe true
        stats.todayChapters shouldBe 1
        stats.todayDurationMs shouldBe 1_200_000L
        stats.weekChapters shouldBe 4
        stats.currentStreakDays shouldBe 4
        stats.longestStreakDays shouldBe 4
        stats.dailyActivity.size shouldBe 7
        stats.weeklyActivity.size shouldBe 8
        stats.monthlyActivity.size shouldBe 6
        stats.topGenres.first().name shouldBe "Action"
        stats.topGenres.first().chaptersRead shouldBe 15
        stats.topSources.first().name shouldBe "Source A"
        stats.achievements.filter { it.unlocked }.map { it.id } shouldContain KuroAchievementId.FIRST_CHAPTER
        stats.achievements.filter { it.unlocked }.map { it.id } shouldContain KuroAchievementId.STREAK_3
        stats.achievements.filter { it.unlocked }.map { it.id } shouldContain KuroAchievementId.GOAL_CRUSHER
    }

    @Test
    fun `calculator preserves yesterday streak before midnight and resets when two days skipped`() {
        val dayMillis = 86_400_000L
        val nowMillis = 1_700_000_000_000L
        val yesterdaySession = listOf(
            KuroReadingSession(1L, 1L, nowMillis - dayMillis, 60_000L, chapterCompleted = true),
        )
        val activeGrace = KuroStatsCalculator.calculate(
            libraryManga = emptyList(),
            history = emptyList(),
            sessions = yesterdaySession,
            totalReadDurationFromDb = 60_000L,
            sourceNames = emptyMap(),
            goals = KuroReadingGoals(),
            nowMillis = nowMillis,
            timeZone = TimeZone.UTC,
            locale = Locale.ENGLISH,
        )
        activeGrace.readToday shouldBe false
        activeGrace.currentStreakDays shouldBe 1

        val brokenSession = listOf(
            KuroReadingSession(1L, 1L, nowMillis - 2 * dayMillis, 60_000L, chapterCompleted = true),
        )
        val broken = KuroStatsCalculator.calculate(
            libraryManga = emptyList(),
            history = emptyList(),
            sessions = brokenSession,
            totalReadDurationFromDb = 60_000L,
            sourceNames = emptyMap(),
            goals = KuroReadingGoals(),
            nowMillis = nowMillis,
            timeZone = TimeZone.UTC,
            locale = Locale.ENGLISH,
        )
        broken.currentStreakDays shouldBe 0
        broken.longestStreakDays shouldBe 1
    }

    @Test
    fun `per manga stats and csv json export produce valid outputs`() {
        val chapters = listOf(
            Chapter.create().copy(id = 1L, mangaId = 10L, read = true),
            Chapter.create().copy(id = 2L, mangaId = 10L, read = true),
            Chapter.create().copy(id = 3L, mangaId = 10L, read = false),
        )
        val history = listOf(
            History(1L, 1L, Instant.fromEpochMilliseconds(10_000L), 120_000L),
            History(2L, 2L, Instant.fromEpochMilliseconds(20_000L), 180_000L),
        )
        val mangaStats = KuroStatsCalculator.calculateMangaStats(chapters, history, emptyList())
        mangaStats.readChapters shouldBe 2
        mangaStats.totalChapters shouldBe 3
        mangaStats.totalReadDurationMs shouldBe 300_000L
        mangaStats.averageChapterDurationMs shouldBe 150_000L
        mangaStats.sessionCount shouldBe 2

        val fullStats = KuroStatsCalculator.calculate(
            libraryManga = emptyList(),
            history = emptyList(),
            sessions = emptyList(),
            totalReadDurationFromDb = 0L,
            sourceNames = mapOf(1L to "Src, \"Quoted\""),
            goals = KuroReadingGoals(),
            nowMillis = 1_700_000_000_000L,
            timeZone = TimeZone.UTC,
            locale = Locale.ENGLISH,
        ).copy(
            topGenres = listOf(KuroRankedStat(1L, "Sci-Fi, Action", 12, 2, 1f)),
        )

        val csv = KuroStatsExporter.toCsv(fullStats, "2026-12-15T12:00:00Z")
        csv stringShouldContain "\"Sci-Fi, Action\""
        val jsonOut = KuroStatsExporter.toJson(fullStats, "2026-12-15T12:00:00Z", json)
        jsonOut stringShouldContain "\"totalChaptersRead\":0"
    }
}
