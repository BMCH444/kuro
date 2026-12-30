package eu.kanade.tachiyomi.novel.reader

import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

class NovelTextSearchTest {

    private fun found(text: String, query: String) = findInNovel(text, query).map(text::substring)

    @Test
    fun `finds every place, whatever the case`() {
        found("Moon by moon", "MOON") shouldBe listOf("Moon", "moon")
        found("aaaa", "aa") shouldBe listOf("aa", "aa")
        found("text", " ") shouldBe emptyList()
    }

    @Test
    fun `Arabic is found however it is spelled`() {
        found("ثم رأى القَمَر وأحمد", "القمر") shouldBe listOf("القَمَر")
        found("إلى المدينة", "الي المدينه") shouldBe listOf("إلى المدينة")
    }
}
