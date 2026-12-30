package eu.kanade.domain.kuro

import androidx.compose.runtime.Immutable
import kotlinx.datetime.LocalDate
import kotlinx.datetime.number
import tachiyomi.domain.chapter.model.Chapter
import tachiyomi.domain.manga.model.Manga

/** A month of reading in which every title is a moon. */
@Immutable
data class KuroSky(
    /** The first day of the month. */
    val month: LocalDate,
    /** The months with reading in them and the current one, latest first. */
    val months: List<LocalDate>,
    val chapterCount: Int,
    val topGenre: String?,
    val moons: List<Moon>,
    /** The titles that didn't get a moon. */
    val otherTitleCount: Int,
) {

    @Immutable
    data class Moon(
        val title: KuroSkyTitle,
        val readCount: Int,
        val totalCount: Int,
        val nextChapter: Chapter?,
    ) {
        val phase: Float get() = if (totalCount > 0) readCount / totalCount.toFloat() else 0f
    }
}

/** What was read of [manga] in a month. */
@Immutable
data class KuroSkyTitle(
    val manga: Manga,
    val chapterCount: Int,
    val dayCount: Int,
    /** The first day it was ever read. */
    val firstRead: LocalDate,
)

object KuroSkyCalculator {

    fun months(records: List<KuroReadingRecord>, today: LocalDate): List<LocalDate> {
        return (records.map { it.at.date.firstOfMonth() } + today.firstOfMonth()).distinct().sortedDescending()
    }

    /** The titles read in [month], the most read first. */
    fun titles(
        records: List<KuroReadingRecord>,
        mangas: Map<Long, Manga>,
        month: LocalDate,
    ): List<KuroSkyTitle> {
        val firstReads = records.groupingBy { it.mangaId }.fold(LocalDate(9999, 1, 1)) { first, record ->
            minOf(first, record.at.date)
        }
        return records.inMonth(month)
            .groupBy { it.mangaId }
            .mapNotNull { (mangaId, titleRecords) ->
                KuroSkyTitle(
                    manga = mangas[mangaId] ?: return@mapNotNull null,
                    chapterCount = titleRecords.count { it.isChapterFinished },
                    dayCount = titleRecords.distinctBy { it.at.date }.size,
                    firstRead = firstReads.getValue(mangaId),
                )
            }
            .sortedWith(compareByDescending<KuroSkyTitle> { it.chapterCount }.thenByDescending { it.dayCount })
    }
}

fun List<KuroReadingRecord>.inMonth(month: LocalDate): List<KuroReadingRecord> {
    return filter { it.at.date.firstOfMonth() == month }
}

internal fun LocalDate.firstOfMonth() = LocalDate(year, month.number, 1)
