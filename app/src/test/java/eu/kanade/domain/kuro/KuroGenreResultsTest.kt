package eu.kanade.domain.kuro

import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

class KuroGenreResultsTest {

    @Test
    fun `takes one title from each source in turn`() {
        merge(listOf(listOf("A1", "A2", "A3"), listOf("B1"))) shouldBe
            listOf(listOf("A1"), listOf("B1"), listOf("A2"), listOf("A3"))
    }

    @Test
    fun `puts the same title from different sources together`() {
        merge(listOf(listOf("Solo Leveling"), listOf("Other", "solo-leveling"))) shouldBe
            listOf(listOf("Solo Leveling", "solo-leveling"), listOf("Other"))
    }

    @Test
    fun `keeps earlier titles in place when more pages arrive`() {
        val first = listOf(listOf("A1", "A2"), listOf("B1"))
        val second = listOf(listOf("A3"), listOf("B2", "A1"))
        merge(first, second).map { it.first() } shouldBe listOf("A1", "B1", "A2", "A3", "B2")
    }

    @Test
    fun `sees through edition notes accents and spacing`() {
        val titles = listOf("The Été Hunter", "Ete Hunter (Official)", "ETE-HUNTER [Manhwa]", "Été Hunter (Season 2)")
        merge(titles.map(::listOf)) shouldBe listOf(titles.take(3), titles.drop(3))
    }

    private fun merge(vararg rounds: List<List<String>>) = KuroGenreResults.merge(rounds.toList()) { it }
}
