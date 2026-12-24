package eu.kanade.presentation.manga

import eu.kanade.presentation.manga.components.findKuroChapters
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test
import tachiyomi.domain.chapter.model.Chapter
import tachiyomi.domain.chapter.service.ChapterRecognition

class KuroChapterFinderTest {

    @Test
    fun `starts with the exact number then the ones that begin with it`() {
        find("12") shouldBe listOf(12.0, 12.5, 120.0)
    }

    @Test
    fun `reads Arabic digits`() {
        find("١٢٠") shouldBe listOf(120.0)
    }

    @Test
    fun `finds nothing for a number that is not there or no number`() {
        find("99") shouldBe emptyList()
        find(" ") shouldBe emptyList()
    }

    private fun find(typed: String): List<Double> {
        val chapters = listOf(120.0, 12.5, 12.0, 1.0, -1.0).mapIndexed { index, number ->
            Chapter.create().copy(id = index.toLong(), number = ChapterRecognition.fromDouble(number))
        }
        return findKuroChapters(chapters, typed).map { it.chapterNumber }
    }
}
