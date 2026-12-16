package eu.kanade.domain.kuro

import androidx.compose.runtime.Immutable
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toJavaLocalDate
import kotlinx.datetime.toLocalDateTime
import tachiyomi.domain.chapter.model.Chapter
import tachiyomi.domain.library.model.LibraryManga
import tachiyomi.domain.manga.model.Manga
import tachiyomi.domain.manga.model.MangaStatus
import java.time.temporal.ChronoUnit
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.time.Instant

enum class KuroReleaseBucket {
    TODAY,
    TOMORROW,
    OVERDUE,
    THIS_WEEK,
    LATER,
    IRREGULAR,
}

@Immutable
data class KuroRadarPrediction(
    val manga: Manga,
    val unreadCount: Long,
    val cadenceDays: Int,
    val lastReleaseEpochMillis: Long,
    val predictedNextEpochMillis: Long,
    val daysUntilNext: Int,
    val confidence: Float,
    val bucket: KuroReleaseBucket,
)

object KuroReleaseRadarEngine {

    private const val DAY_MS = 86_400_000L
    private const val BURST_COLLAPSE_MS = 18 * 3_600_000L
    private const val MAX_RECENT_EVENTS = 12
    private const val MAX_REGULAR_CADENCE_DAYS = 90.0

    fun predictForManga(
        item: LibraryManga,
        chapters: List<Chapter>,
        nowMillis: Long = System.currentTimeMillis(),
        timeZone: TimeZone = TimeZone.currentSystemDefault(),
    ): KuroRadarPrediction? {
        val rawTimestamps = chapters
            .mapNotNull { ch ->
                val upload = ch.dateUpload?.toEpochMilliseconds()?.takeIf { it > 0L }
                upload ?: ch.dateFetch.toEpochMilliseconds().takeIf { it > 0L }
            }
            .sorted()

        if (rawTimestamps.size < 2) return null

        // Collapse multi-chapter batch uploads released within 18 hours into a single drop event.
        val releaseEvents = ArrayList<Long>(rawTimestamps.size)
        for (ts in rawTimestamps) {
            val prev = releaseEvents.lastOrNull()
            if (prev == null || ts - prev >= BURST_COLLAPSE_MS) {
                releaseEvents.add(ts)
            } else {
                releaseEvents[releaseEvents.lastIndex] = ts
            }
        }

        if (releaseEvents.size < 2) return null

        val recent = releaseEvents.takeLast(MAX_RECENT_EVENTS)
        val intervalsDays = ArrayList<Double>(recent.size - 1)
        for (i in 1 until recent.size) {
            val deltaDays = (recent[i] - recent[i - 1]).toDouble() / DAY_MS.toDouble()
            intervalsDays.add(deltaDays.coerceAtLeast(1.0))
        }
        if (intervalsDays.isEmpty()) return null

        val sortedIntervals = intervalsDays.sorted()
        val medianIntervalDays = medianOfSorted(sortedIntervals)
        val cadenceDays = medianIntervalDays.coerceIn(1.0, MAX_REGULAR_CADENCE_DAYS).roundToInt().coerceAtLeast(1)

        val confidence = if (intervalsDays.size == 1) {
            0.45f
        } else {
            val deviations = intervalsDays.map { abs(it - medianIntervalDays) }.sorted()
            val mad = medianOfSorted(deviations)
            val dispersionRatio = (mad / medianIntervalDays.coerceAtLeast(1.0)).toFloat()
            (1f - dispersionRatio).coerceIn(0.15f, 0.98f)
        }

        val lastReleaseMillis = recent.last()
        val predictedMillis = lastReleaseMillis + (cadenceDays * DAY_MS)

        val today = Instant.fromEpochMilliseconds(nowMillis).toLocalDateTime(timeZone).date
        val predictedDate = Instant.fromEpochMilliseconds(predictedMillis).toLocalDateTime(timeZone).date
        val daysDelta = ChronoUnit.DAYS.between(today.toJavaLocalDate(), predictedDate.toJavaLocalDate()).toInt()

        val isIrregular = medianIntervalDays > MAX_REGULAR_CADENCE_DAYS ||
            (intervalsDays.size >= 3 && confidence < 0.25f) ||
            daysDelta < -cadenceDays.coerceAtLeast(14) * 2

        val bucket = when {
            isIrregular -> KuroReleaseBucket.IRREGULAR
            daysDelta == 0 -> KuroReleaseBucket.TODAY
            daysDelta == 1 -> KuroReleaseBucket.TOMORROW
            daysDelta < 0 -> KuroReleaseBucket.OVERDUE
            daysDelta in 2..7 -> KuroReleaseBucket.THIS_WEEK
            else -> KuroReleaseBucket.LATER
        }

        return KuroRadarPrediction(
            manga = item.manga,
            unreadCount = item.unreadCount,
            cadenceDays = cadenceDays,
            lastReleaseEpochMillis = lastReleaseMillis,
            predictedNextEpochMillis = predictedMillis,
            daysUntilNext = daysDelta,
            confidence = confidence,
            bucket = bucket,
        )
    }

    fun buildSchedule(
        library: List<LibraryManga>,
        chaptersByManga: Map<Long, List<Chapter>>,
        nowMillis: Long = System.currentTimeMillis(),
        timeZone: TimeZone = TimeZone.currentSystemDefault(),
        includeAllStatuses: Boolean = false,
    ): List<KuroRadarPrediction> {
        val eligible = if (includeAllStatuses) {
            library
        } else {
            library.filter {
                val st = it.manga.status
                st == MangaStatus.Ongoing || st == MangaStatus.Unknown || st == MangaStatus.PublishingFinished
            }
        }
        return eligible
            .mapNotNull { item ->
                val chapters = chaptersByManga[item.manga.id].orEmpty()
                predictForManga(
                    item = item,
                    chapters = chapters,
                    nowMillis = nowMillis,
                    timeZone = timeZone,
                )
            }
            .sortedWith(
                compareBy<KuroRadarPrediction> { bucketPriority(it.bucket) }
                    .thenBy { abs(it.daysUntilNext) }
                    .thenByDescending { it.confidence }
                    .thenBy { it.manga.title.lowercase() },
            )
    }

    private fun bucketPriority(bucket: KuroReleaseBucket): Int {
        return when (bucket) {
            KuroReleaseBucket.TODAY -> 0
            KuroReleaseBucket.TOMORROW -> 1
            KuroReleaseBucket.OVERDUE -> 2
            KuroReleaseBucket.THIS_WEEK -> 3
            KuroReleaseBucket.LATER -> 4
            KuroReleaseBucket.IRREGULAR -> 5
        }
    }

    private fun medianOfSorted(sorted: List<Double>): Double {
        val mid = sorted.size / 2
        return if (sorted.size % 2 == 1) {
            sorted[mid]
        } else {
            (sorted[mid - 1] + sorted[mid]) / 2.0
        }
    }
}
