package eu.kanade.domain.kuro

import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

class KuroHomePreferencesTest {

    @Test
    fun `serialize and deserialize preserves custom order`() {
        val custom = listOf(
            KuroHomeSection.FAVORITES,
            KuroHomeSection.RECOMMENDED,
            KuroHomeSection.CONTINUE_READING,
            KuroHomeSection.HERO_WIDGET,
            KuroHomeSection.DAILY_GOAL,
            KuroHomeSection.RECENTLY_ADDED,
            KuroHomeSection.STATS_WIDGET,
        )
        val raw = KuroHomePreferences.serializeSectionOrder(custom)
        KuroHomePreferences.deserializeSectionOrder(raw) shouldBe custom
    }

    @Test
    fun `deserialize drops unknown tokens and appends missing sections`() {
        val raw = "FAVORITES,UNKNOWN_SECTION,CONTINUE_READING,FAVORITES"
        KuroHomePreferences.deserializeSectionOrder(raw) shouldBe listOf(
            KuroHomeSection.FAVORITES,
            KuroHomeSection.CONTINUE_READING,
            KuroHomeSection.HERO_WIDGET,
            KuroHomeSection.DAILY_GOAL,
            KuroHomeSection.STATS_WIDGET,
            KuroHomeSection.RECOMMENDED,
            KuroHomeSection.RECENTLY_ADDED,
        )
    }

    @Test
    fun `deserialize empty string falls back to default order`() {
        KuroHomePreferences.deserializeSectionOrder("") shouldBe KuroHomeSection.entries
    }

    @Test
    fun `serialize and deserialize hidden sections handles valid and invalid tokens`() {
        val hidden = setOf(KuroHomeSection.STATS_WIDGET, KuroHomeSection.FAVORITES)
        val raw = KuroHomePreferences.serializeHiddenSections(hidden)
        KuroHomePreferences.deserializeHiddenSections(raw) shouldBe hidden
        KuroHomePreferences.deserializeHiddenSections("FAVORITES,UNKNOWN,") shouldBe setOf(
            KuroHomeSection.FAVORITES,
        )
        KuroHomePreferences.deserializeHiddenSections("") shouldBe emptySet()
    }
}
