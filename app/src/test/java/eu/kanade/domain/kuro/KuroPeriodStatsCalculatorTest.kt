package eu.kanade.domain.kuro

import io.kotest.matchers.shouldBe
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import org.junit.jupiter.api.Test
import tachiyomi.domain.manga.model.Manga

class KuroPeriodStatsCalculatorTest {

    private val today = LocalDate(2026, 12, 11)
    private val mangas = mapOf(
        1L to Manga.create().copy(id = 1, source = 100, genre = listOf("Action", "أكشن", "Kuro test genre")),
        2L to Manga.create().copy(id = 2, source = 100, genre = listOf("Romance")),
    )
    private val records = listOf(
        record(1, LocalDateTime(2026, 12, 11, 23, 10), minutes = 30),
        record(1, LocalDateTime(2026, 12, 3, 0, 30), minutes = 20),
        record(2, LocalDateTime(2026, 12, 3, 12, 0), minutes = 10),
        record(2, LocalDateTime(2026, 11, 5, 12, 0), minutes = 15),
        record(2, LocalDateTime(2026, 11, 20, 12, 0), minutes = 99),
        record(2, LocalDateTime(2025, 6, 1, 12, 0), minutes = 5),
    )

    @Test
    fun `a month has a bar for each day and compares with the same days of the month before`() {
        val stats = calculate(KuroStatsPeriod.MONTH)

        stats.durationMillis shouldBe 60.minutesInMillis()
        stats.previousDurationMillis shouldBe 15.minutesInMillis()
        stats.previousStart shouldBe LocalDate(2026, 11, 1)
        stats.bars.size shouldBe 31
        stats.bars[2].durationMillis shouldBe 30.minutesInMillis()
    }

    @Test
    fun `a week ends today and a year has a bar for each month`() {
        val week = calculate(KuroStatsPeriod.WEEK)
        week.bars.size shouldBe 7
        week.bars.last().start shouldBe today
        week.durationMillis shouldBe 30.minutesInMillis()

        val year = calculate(KuroStatsPeriod.YEAR)
        year.bars.size shouldBe 12
        year.bars[10].durationMillis shouldBe 114.minutesInMillis()
    }

    @Test
    fun `all time starts with the first month something was read`() {
        val stats = calculate(KuroStatsPeriod.ALL)

        stats.previousDurationMillis shouldBe null
        stats.bars.first().start shouldBe LocalDate(2025, 6, 1)
        stats.bars.last().start shouldBe LocalDate(2026, 12, 1)
    }

    @Test
    fun `the busiest hours go past midnight`() {
        val stats = calculate(KuroStatsPeriod.MONTH)

        stats.busiestHours?.startHour shouldBe 23
        stats.busiestHours?.share shouldBe 50f / 60f
    }

    @Test
    fun `a genre counts once however the source spells it`() {
        calculate(KuroStatsPeriod.MONTH).genres shouldBe listOf(
            KuroGenreReading("action", 2),
            KuroGenreReading("Kuro test genre", 2),
            KuroGenreReading("romance", 1),
        )
    }

    @Test
    fun `titles of a day come by the time they took`() {
        val titles = KuroPeriodStatsCalculator.titlesRead(
            records,
            mangas,
            LocalDate(2026, 12, 3),
            LocalDate(2026, 12, 4),
        )

        titles.map { it.manga.id } shouldBe listOf(1L, 2L)
        titles.first().chapterCount shouldBe 1
    }

    private fun calculate(period: KuroStatsPeriod) =
        KuroPeriodStatsCalculator.calculate(records, mangas, period, today)

    private fun record(mangaId: Long, at: LocalDateTime, minutes: Int) =
        KuroReadingRecord(mangaId, at, minutes.minutesInMillis(), isChapterFinished = true)

    private fun Int.minutesInMillis() = this * 60_000L
}
