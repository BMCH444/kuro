package eu.kanade.domain.kuro

import io.kotest.matchers.shouldBe
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import org.junit.jupiter.api.Test
import tachiyomi.domain.manga.model.Manga

class KuroSkyCalculatorTest {

    private val mangas = (1L..2L).associateWith { Manga.create().copy(id = it) }
    private val records = listOf(
        record(1, LocalDateTime(2026, 10, 30, 9, 0)),
        record(1, LocalDateTime(2026, 12, 2, 9, 0)),
        record(2, LocalDateTime(2026, 12, 2, 10, 0)),
        record(2, LocalDateTime(2026, 12, 2, 11, 0)),
        record(2, LocalDateTime(2026, 12, 3, 11, 0), isChapterFinished = false),
        record(3, LocalDateTime(2026, 12, 4, 11, 0)),
    )

    @Test
    fun `months are those with reading and the current one`() {
        KuroSkyCalculator.months(records, today = LocalDate(2027, 1, 5)) shouldBe listOf(
            LocalDate(2027, 1, 1),
            LocalDate(2026, 12, 1),
            LocalDate(2026, 10, 1),
        )
    }

    @Test
    fun `titles of a month start with the most read and leave out unknown ones`() {
        val titles = KuroSkyCalculator.titles(records, mangas, month = LocalDate(2026, 12, 1))

        titles.map { it.manga.id } shouldBe listOf(2L, 1L)
        titles.first().chapterCount shouldBe 2
        titles.first().dayCount shouldBe 2
        titles.last().firstRead shouldBe LocalDate(2026, 10, 30)
    }

    private fun record(mangaId: Long, at: LocalDateTime, isChapterFinished: Boolean = true) =
        KuroReadingRecord(mangaId, at, durationMillis = 60_000, isChapterFinished = isChapterFinished)
}
