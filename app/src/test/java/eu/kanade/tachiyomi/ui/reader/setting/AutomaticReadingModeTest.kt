package eu.kanade.tachiyomi.ui.reader.setting

import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test
import tachiyomi.domain.manga.model.Manga

class AutomaticReadingModeTest {

    private val manga = Manga.create()

    @Test
    fun `the mode chosen for a title wins, then the one chosen for all`() {
        val chosen = manga.copy(
            viewerFlags = ReadingMode.VERTICAL.flagValue.toLong(),
            genre = listOf("Manhwa"),
        )

        resolveReadingMode(chosen, ReadingMode.LEFT_TO_RIGHT, isPaged = false) shouldBe ReadingMode.VERTICAL
        resolveReadingMode(manga, ReadingMode.LEFT_TO_RIGHT, isPaged = false) shouldBe ReadingMode.LEFT_TO_RIGHT
    }

    @Test
    fun `genres tell strips from pages`() {
        knownReadingMode(manga.copy(genre = listOf("Action", " مانهوا "))) shouldBe ReadingMode.WEBTOON
        knownReadingMode(manga.copy(genre = listOf("Manga"))) shouldBe ReadingMode.RIGHT_TO_LEFT
        knownReadingMode(manga.copy(genre = listOf("Action"))) shouldBe null
    }

    @Test
    fun `images decide when nothing else does`() {
        resolveReadingMode(manga, ReadingMode.DEFAULT, isPaged = true) shouldBe ReadingMode.RIGHT_TO_LEFT
        resolveReadingMode(manga, ReadingMode.DEFAULT, isPaged = false) shouldBe ReadingMode.WEBTOON

        arePages(listOf(1.42f, 1.5f, 0.7f)) shouldBe true
        arePages(listOf(1.42f, 6f)) shouldBe false
        arePages(emptyList()) shouldBe false
    }
}
