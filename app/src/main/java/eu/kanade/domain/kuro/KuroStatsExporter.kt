package eu.kanade.domain.kuro

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

enum class KuroStatsExportFormat(val fileExtension: String, val mimeType: String) {
    JSON("json", "application/json"),
    CSV("csv", "text/csv"),
}

object KuroStatsExporter {

    fun toJson(
        stats: KuroReadingStats,
        exportedAtIso: String,
        json: Json,
    ): String {
        val payload = ExportPayload(
            exportedAt = exportedAtIso,
            totalChaptersRead = stats.totalChaptersRead,
            totalReadDurationMs = stats.totalReadDurationMs,
            averageChapterDurationMs = stats.averageChapterDurationMs,
            completedMangaCount = stats.completedMangaCount,
            readingMangaCount = stats.readingMangaCount,
            currentStreakDays = stats.currentStreakDays,
            longestStreakDays = stats.longestStreakDays,
            todayChapters = stats.todayChapters,
            todayDurationMs = stats.todayDurationMs,
            weekChapters = stats.weekChapters,
            weekDurationMs = stats.weekDurationMs,
            dailyGoalChapters = stats.goals.dailyChapters,
            weeklyGoalChapters = stats.goals.weeklyChapters,
            dailyGoalMinutes = stats.goals.dailyMinutes,
            dailyActivity = stats.dailyActivity.map {
                BucketDto(it.label, it.chaptersRead, it.durationMillis)
            },
            weeklyActivity = stats.weeklyActivity.map {
                BucketDto(it.label, it.chaptersRead, it.durationMillis)
            },
            monthlyActivity = stats.monthlyActivity.map {
                BucketDto(it.label, it.chaptersRead, it.durationMillis)
            },
            topGenres = stats.topGenres.map {
                RankDto(it.name, it.chaptersRead, it.mangaCount)
            },
            topSources = stats.topSources.map {
                RankDto(it.name, it.chaptersRead, it.mangaCount)
            },
            achievements = stats.achievements.map {
                AchievementDto(it.id.name, it.current, it.target, it.unlocked)
            },
        )
        return json.encodeToString(payload)
    }

    fun toCsv(
        stats: KuroReadingStats,
        exportedAtIso: String,
    ): String {
        val sb = StringBuilder()
        sb.appendLine("section,key,value,extra")
        fun row(section: String, key: String, value: Any, extra: Any = "") {
            sb.append(escapeCsv(section))
                .append(',')
                .append(escapeCsv(key))
                .append(',')
                .append(escapeCsv(value.toString()))
                .append(',')
                .append(escapeCsv(extra.toString()))
                .appendLine()
        }

        row("meta", "exported_at", exportedAtIso)
        row("summary", "total_chapters_read", stats.totalChaptersRead)
        row("summary", "total_read_duration_ms", stats.totalReadDurationMs)
        row("summary", "average_chapter_duration_ms", stats.averageChapterDurationMs)
        row("summary", "completed_manga", stats.completedMangaCount)
        row("summary", "reading_manga", stats.readingMangaCount)
        row("summary", "current_streak_days", stats.currentStreakDays)
        row("summary", "longest_streak_days", stats.longestStreakDays)
        row("summary", "today_chapters", stats.todayChapters, stats.todayDurationMs)
        row("summary", "week_chapters", stats.weekChapters, stats.weekDurationMs)
        row("goals", "daily_chapters", stats.goals.dailyChapters)
        row("goals", "weekly_chapters", stats.goals.weeklyChapters)
        row("goals", "daily_minutes", stats.goals.dailyMinutes)

        stats.dailyActivity.forEach { row("daily", it.label, it.chaptersRead, it.durationMillis) }
        stats.weeklyActivity.forEach { row("weekly", it.label, it.chaptersRead, it.durationMillis) }
        stats.monthlyActivity.forEach { row("monthly", it.label, it.chaptersRead, it.durationMillis) }
        stats.topGenres.forEach { row("genre", it.name, it.chaptersRead, it.mangaCount) }
        stats.topSources.forEach { row("source", it.name, it.chaptersRead, it.mangaCount) }
        stats.achievements.forEach { row("achievement", it.id.name, it.unlocked, "${it.current}/${it.target}") }
        return sb.toString()
    }

    private fun escapeCsv(value: String): String {
        val needsQuotes = value.any { it == ',' || it == '"' || it == '\n' || it == '\r' }
        return if (!needsQuotes) {
            value
        } else {
            "\"" + value.replace("\"", "\"\"") + "\""
        }
    }

    @Serializable
    private data class ExportPayload(
        val exportedAt: String,
        val totalChaptersRead: Int,
        val totalReadDurationMs: Long,
        val averageChapterDurationMs: Long,
        val completedMangaCount: Int,
        val readingMangaCount: Int,
        val currentStreakDays: Int,
        val longestStreakDays: Int,
        val todayChapters: Int,
        val todayDurationMs: Long,
        val weekChapters: Int,
        val weekDurationMs: Long,
        val dailyGoalChapters: Int,
        val weeklyGoalChapters: Int,
        val dailyGoalMinutes: Int,
        val dailyActivity: List<BucketDto>,
        val weeklyActivity: List<BucketDto>,
        val monthlyActivity: List<BucketDto>,
        val topGenres: List<RankDto>,
        val topSources: List<RankDto>,
        val achievements: List<AchievementDto>,
    )

    @Serializable
    private data class BucketDto(
        val label: String,
        val chaptersRead: Int,
        val durationMillis: Long,
    )

    @Serializable
    private data class RankDto(
        val name: String,
        val chaptersRead: Int,
        val mangaCount: Int,
    )

    @Serializable
    private data class AchievementDto(
        val id: String,
        val current: Int,
        val target: Int,
        val unlocked: Boolean,
    )
}
