package eu.kanade.tachiyomi.novel.reader

import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant

class NovelPaceMeterTest {
    private val start = Instant.fromEpochSeconds(0)

    @Test
    fun `the pace moves towards what is read in a minute`() {
        val meter = NovelPaceMeter()

        meter.onRead(1L, 0, start, current = 1000) shouldBe null
        meter.onRead(1L, 900, start + 30.seconds, current = 1000) shouldBe null
        meter.onRead(1L, 4000, start + 2.minutes, current = 1000) shouldBe 1300
    }

    @Test
    fun `a phone left lying and a jump say nothing`() {
        val meter = NovelPaceMeter()

        meter.onRead(1L, 0, start, current = 1000)
        meter.onRead(1L, 100, start + 10.minutes, current = 1000) shouldBe null
        meter.onRead(1L, 50_000, start + 11.minutes, current = 1000) shouldBe null
    }

    @Test
    fun `another chapter starts over`() {
        val meter = NovelPaceMeter()

        meter.onRead(1L, 0, start, current = 1000)
        meter.onRead(2L, 2000, start + 1.minutes, current = 1000) shouldBe null
        meter.onRead(2L, 4000, start + 2.minutes, current = 1000) shouldBe 1300
    }
}
