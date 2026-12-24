package eu.kanade.domain.kuro

import eu.kanade.tachiyomi.source.model.Filter
import eu.kanade.tachiyomi.source.model.FilterList
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

class KuroSourceGenresTest {

    private class Box(name: String) : Filter.CheckBox(name)

    private class Choice(name: String, vararg values: String) : Filter.Select<String>(name, arrayOf(*values))

    private class Boxes(name: String, vararg labels: String) : Filter.Group<Box>(name, labels.map(::Box))

    @Test
    fun `keeps what two sites agree on under its usual spelling`() {
        merge(
            listOf("Military", "Murim Life", "Time Loops", "Oddity"),
            listOf("murim-life", "Harems"),
            listOf("Murim Life", "Harem", "2024", "All"),
            listOf("2024", "All"),
        ) shouldBe listOf("Murim Life" to 3, "Harems" to 2)
    }

    @Test
    fun `a single site is taken at its word`() {
        merge(listOf("Murim Life", "Action")) shouldBe listOf("Murim Life" to 1)
    }

    @Test
    fun `reads only the lists that hold genres`() {
        val filters = FilterList(
            Boxes("Genres", "Action", "Full Color"),
            Boxes("Categorie", "Drama", "Comedy", "Horror", "Office Lady"),
            Boxes("Year", "2023", "2024"),
            Boxes("Status", "Ongoing", "Completed"),
            Choice("Tag", "All", "Villain"),
            Choice("Language", "English", "Arabic"),
        )
        KuroCrossSourceGenreMatcher.genreLabels(filters) shouldBe
            listOf("Action", "Full Color", "Drama", "Comedy", "Horror", "Office Lady", "All", "Villain")
    }

    private fun merge(vararg labels: List<String>) =
        KuroSourceGenres.merge(labels.toList()).map { it.label to it.siteCount }
}
