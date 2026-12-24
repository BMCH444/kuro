package eu.kanade.tachiyomi.ui.kuro

import eu.kanade.domain.kuro.KuroGenreStatusFilter
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test
import tachiyomi.domain.manga.model.MangaStatus

class KuroGenreQueryTest {

    private val query = KuroGenreQuery(
        included = setOf("action", "Murim Life"),
        excluded = setOf("horror"),
        status = KuroGenreStatusFilter.COMPLETED,
    )

    @Test
    fun `accepts a title with every genre asked for`() {
        query.accepts(listOf("Action & Drama", "murim-life"), MangaStatus.Completed) shouldBe true
    }

    @Test
    fun `turns down a missing genre an unwanted one or another status`() {
        query.accepts(listOf("Action"), MangaStatus.Completed) shouldBe false
        query.accepts(listOf("Action", "Murim Life", "رعب"), MangaStatus.Completed) shouldBe false
        query.accepts(listOf("Action", "Murim Life"), MangaStatus.Ongoing) shouldBe false
    }
}
