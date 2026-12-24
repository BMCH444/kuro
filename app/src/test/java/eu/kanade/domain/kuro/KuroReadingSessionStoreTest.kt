package eu.kanade.domain.kuro

import io.kotest.matchers.shouldBe
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toInstant
import org.junit.jupiter.api.Test

class KuroReadingSessionStoreTest {

    private val timeZone = TimeZone.of("Africa/Algiers")

    @Test
    fun `only chapters finished since midnight count for today`() {
        val sessions = listOf(
            session("2026-03-04T23:59", completed = true),
            session("2026-03-05T00:00", completed = true),
            session("2026-03-05T09:00", completed = false),
            session("2026-03-05T09:30", completed = true),
        )

        sessions.countFinishedOnDayOf(instant("2026-03-05T10:00"), timeZone) shouldBe 2
    }

    private fun session(time: String, completed: Boolean) = KuroReadingSession(
        mangaId = 1,
        chapterId = 1,
        timestampMillis = instant(time).toEpochMilliseconds(),
        durationMillis = 60_000,
        chapterCompleted = completed,
    )

    private fun instant(time: String) = LocalDateTime.parse(time).toInstant(timeZone)
}
