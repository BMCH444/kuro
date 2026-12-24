package eu.kanade.domain.kuro

import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test
import tachiyomi.domain.chapter.model.Chapter

class KuroChapterCountTest {

    @Test
    fun `counts a chapter once however many groups translated it`() {
        count("Chapter 3", "Chapter 2", "Vol.1 Ch.2", "Chapter 1") shouldBe 3
    }

    @Test
    fun `counts every season`() {
        count("S2 - Chapter 2", "S2 - Chapter 1", "S1 - Chapter 2", "S1 - Chapter 1") shouldBe 4
    }

    @Test
    fun `counts nothing without chapters`() {
        count() shouldBe 0
    }

    private fun count(vararg names: String) =
        countKuroChapters("Title", names.map { Chapter.create().copy(name = it) })
}
