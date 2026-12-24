package eu.kanade.domain.kuro

import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

class KuroGenreShelfTest {

    private val shelf = KuroGenreShelf.arrange(
        listOf(
            setOf("romance", "drama"),
            setOf("romance", "drama", "comedy"),
            setOf("romance", "magic"),
        ),
    )

    @Test
    fun `starts with the genres the library has most of and keeps the rest`() {
        shelf.genres.take(2).map { it.id } shouldBe listOf("romance", "drama")
        shelf.genres.size shouldBe KURO_GENRES.size
    }

    @Test
    fun `knows which genres go together`() {
        shelf.companions.getValue("romance").first() shouldBe "drama"
        shelf.companions.getValue("drama") shouldBe listOf("romance", "comedy")
        shelf.companions.getValue("horror") shouldBe emptyList()
    }
}
