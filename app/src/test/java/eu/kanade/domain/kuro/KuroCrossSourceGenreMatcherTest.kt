package eu.kanade.domain.kuro

import eu.kanade.tachiyomi.source.model.Filter
import eu.kanade.tachiyomi.source.model.FilterList
import io.kotest.matchers.collections.shouldBeUnique
import io.kotest.matchers.collections.shouldContain
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

class KuroCrossSourceGenreMatcherTest {

    private class TestCheckBox(name: String, state: Boolean = false) : Filter.CheckBox(name, state)

    private class TestTriState(
        name: String,
        state: Int = STATE_IGNORE,
    ) : Filter.TriState(name, state)

    private class TestSelect(
        name: String,
        values: Array<String>,
        state: Int = 0,
    ) : Filter.Select<String>(name, values, state)

    private class TestGroup(
        name: String,
        state: List<Filter<*>>,
    ) : Filter.Group<Filter<*>>(name, state)

    private class TestSort(
        name: String,
        values: Array<String>,
    ) : Filter.Sort(name, values, Selection(0, false))

    @Test
    fun `normalizeToken folds arabic letters diacritics and punctuation cleanly`() {
        KuroCrossSourceGenreMatcher.normalizeToken("  أَكْشِن  ") shouldBe "اكشن"
        KuroCrossSourceGenreMatcher.normalizeToken("فنون-قتالية") shouldBe "فنون قتاليه"
        KuroCrossSourceGenreMatcher.normalizeToken("Martial-Arts") shouldBe "martial arts"
        KuroCrossSourceGenreMatcher.normalizeToken("Sci-Fi") shouldBe "sci fi"
        KuroCrossSourceGenreMatcher.resolveCanonicalId("أكشن") shouldBe "action"
        KuroCrossSourceGenreMatcher.resolveCanonicalId("خيال علمي") shouldBe "sci_fi"
    }

    @Test
    fun `applyGenresToFilterList sets checkboxes tristate include exclude and status select`() {
        val actionCheck = TestCheckBox("أكشن")
        val fantasyTri = TestTriState("Fantasy")
        val horrorTri = TestTriState("Horror")
        val statusSelect = TestSelect("Status", arrayOf("All", "Ongoing", "Completed"))
        val sortFilter = TestSort("Sort By", arrayOf("Latest", "Popular"))

        val filters = FilterList(
            sortFilter,
            statusSelect,
            TestGroup(
                "Genres",
                listOf(actionCheck, fantasyTri, horrorTri),
            ),
        )

        val result = KuroCrossSourceGenreMatcher.applyGenresToFilterList(
            filters = filters,
            includedGenres = setOf("action", "fantasy"),
            excludedGenres = setOf("horror"),
            statusFilter = KuroGenreStatusFilter.COMPLETED,
        )

        result.hasNativeMatch shouldBe true
        result.matchedIncluded shouldContain "action"
        result.matchedIncluded shouldContain "fantasy"
        result.matchedExcluded shouldContain "horror"
        result.matchedStatus shouldBe true

        actionCheck.state shouldBe true
        fantasyTri.state shouldBe Filter.TriState.STATE_INCLUDE
        horrorTri.state shouldBe Filter.TriState.STATE_EXCLUDE
        statusSelect.state shouldBe 2
    }

    @Test
    fun `applyGenresToFilterList matches select dropdown genres and custom tags`() {
        val genreSelect = TestSelect("Genre", arrayOf("All", "Isekai", "Reincarnation", "Mystery"))
        val filters = FilterList(genreSelect)

        val customResult = KuroCrossSourceGenreMatcher.applyGenresToFilterList(
            filters = filters,
            includedGenres = setOf("Reincarnation"),
            excludedGenres = emptySet(),
        )

        customResult.hasNativeMatch shouldBe true
        genreSelect.state shouldBe 2

        val unmatched = KuroCrossSourceGenreMatcher.applyGenresToFilterList(
            filters = FilterList(TestSelect("Genre", arrayOf("All", "Cooking"))),
            includedGenres = setOf("mecha"),
            excludedGenres = emptySet(),
        )
        unmatched.hasNativeMatch shouldBe false
    }

    @Test
    fun `understands accents plurals counts and other languages`() {
        mapOf(
            "Comédie" to "comedy",
            "Vampires" to "vampires",
            "Martial-Arts (120)" to "martial_arts",
            "الخيال العلمي" to "sci_fi",
            "Sihir" to "magic",
            "Боевые искусства" to "martial_arts",
            "Manhua" to "manhua",
        ).forEach { (label, id) -> KuroCrossSourceGenreMatcher.resolveCanonicalId(label) shouldBe id }
    }

    @Test
    fun `no spelling belongs to two genres`() {
        KURO_GENRES.flatMap { it.aliasKeys }.shouldBeUnique()
    }

    @Test
    fun `picks only the option that names the genre best`() {
        val combined = TestCheckBox("Action & Adventure")
        val war = TestCheckBox("War")
        val military = TestCheckBox("Military")
        val action = TestCheckBox("Action")
        apply(FilterList(combined, war, military, action), included = setOf("action", "military"))
        listOf(combined, war, military, action).map { it.state } shouldBe listOf(false, false, true, true)
    }

    @Test
    fun `falls back to an option that names several genres`() {
        val combined = TestCheckBox("أكشن ومغامرة")
        val result = apply(FilterList(combined), included = setOf("action", "adventure"))
        result.matchedIncluded shouldBe setOf("action", "adventure")
        combined.state shouldBe true
    }

    @Test
    fun `a dropdown takes one genre and reports the others as missing`() {
        val select = TestSelect("Genre", arrayOf("All", "Action", "Romance"))
        apply(FilterList(select), included = setOf("romance", "action")).matchedIncluded shouldBe setOf("romance")
        select.state shouldBe 2
    }

    @Test
    fun `leaves genres out through the source's own exclusion list`() {
        val includedHorror = TestCheckBox("Horror")
        val excludedHorror = TestCheckBox("Horror")
        val filters = FilterList(
            TestGroup("Genres", listOf(includedHorror)),
            TestGroup("Exclude genres", listOf(excludedHorror)),
        )
        apply(filters, excluded = setOf("horror")).matchedExcluded shouldBe setOf("horror")
        includedHorror.state shouldBe false
        excludedHorror.state shouldBe true
    }

    @Test
    fun `asks for every genre when the source lets it choose`() {
        val mode = TestSelect("Included tags mode", arrayOf("OR", "AND"))
        val genres = TestGroup("Tags", listOf(TestTriState("Action"), TestTriState("Drama")))
        apply(FilterList(mode, genres), included = setOf("action"))
        mode.state shouldBe 0
        apply(FilterList(mode, genres), included = setOf("action", "drama"))
        mode.state shouldBe 1
    }

    @Test
    fun `sorts through a sort filter or a dropdown`() {
        val sort = TestSort("Sort by", arrayOf("Name", "Most views", "Last updated"))
        val select = TestSelect("Order by", arrayOf("A-Z", "الأعلى تقييما", "Popular"))
        val genres = TestSelect("Genre", arrayOf("All", "Popular"))
        KuroCrossSourceGenreMatcher.applyOrder(FilterList(sort, select, genres), KuroGenreOrder.POPULAR)
        sort.state?.index shouldBe 1
        select.state shouldBe 2
        genres.state shouldBe 0
        KuroCrossSourceGenreMatcher.applyOrder(FilterList(sort, select, genres), KuroGenreOrder.TOP_RATED)
        sort.state?.index shouldBe 1
        select.state shouldBe 1
    }

    private fun apply(
        filters: FilterList,
        included: Set<String> = emptySet(),
        excluded: Set<String> = emptySet(),
    ) = KuroCrossSourceGenreMatcher.applyGenresToFilterList(filters, included, excluded)
}
