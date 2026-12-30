package eu.kanade.tachiyomi.novel.reader

import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

class NovelChapterTitleTest {

    @Test
    fun `the number and the name are told apart`() {
        NovelChapterTitle.of("الفصل 7: ليلة بلا قمر") shouldBe NovelChapterTitle("الفصل 7", "ليلة بلا قمر")
        NovelChapterTitle.of("Chapter 12.5 - The Return") shouldBe NovelChapterTitle("Chapter 12.5", "The Return")
    }

    @Test
    fun `a name in one part stays whole`() {
        listOf("المقدمة", "Chapter 7", "The year 1999 was long", "7:").forEach {
            NovelChapterTitle.of(it) shouldBe NovelChapterTitle(null, it)
        }
    }
}
