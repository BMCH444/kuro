package eu.kanade.domain.kuro

import eu.kanade.tachiyomi.source.model.Filter
import eu.kanade.tachiyomi.source.model.FilterList
import io.kotest.matchers.collections.shouldContain
import io.kotest.matchers.collections.shouldContainExactly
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
    fun `extractGenreLabels returns genre filters and skips status group`() {
        val filters = FilterList(
            TestGroup("الحالة", listOf(TestCheckBox("مستمر"), TestCheckBox("مكتمل"))),
            TestGroup("التصنيفات", listOf(TestCheckBox("أكشن"), TestTriState("فانتازيا"))),
        )
        KuroCrossSourceGenreMatcher.extractGenreLabels(filters) shouldContainExactly listOf("أكشن", "فانتازيا")
    }
}
