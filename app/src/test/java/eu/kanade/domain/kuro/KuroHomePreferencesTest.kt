package eu.kanade.domain.kuro

import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

class KuroHomePreferencesTest {

    @Test
    fun `serialize and deserialize preserves custom order`() {
        val custom = listOf(
            KuroHomeSection.RECOMMENDED,
            KuroHomeSection.CONTINUE_READING,
            KuroHomeSection.HERO_WIDGET,
            KuroHomeSection.DAILY_GOAL,
            KuroHomeSection.RECENTLY_ADDED,
        )
        val raw = KuroHomePreferences.serializeSectionOrder(custom)
        KuroHomePreferences.deserializeSectionOrder(raw) shouldBe custom
    }

    @Test
    fun `deserialize drops unknown tokens and appends missing sections`() {
        // FAVORITES is a section that older versions saved
        val raw = "FAVORITES,RECENTLY_ADDED,UNKNOWN_SECTION,CONTINUE_READING,RECENTLY_ADDED"
        KuroHomePreferences.deserializeSectionOrder(raw) shouldBe listOf(
            KuroHomeSection.RECENTLY_ADDED,
            KuroHomeSection.CONTINUE_READING,
            KuroHomeSection.HERO_WIDGET,
            KuroHomeSection.DAILY_GOAL,
            KuroHomeSection.RECOMMENDED,
        )
    }

    @Test
    fun `deserialize empty string falls back to default order`() {
        KuroHomePreferences.deserializeSectionOrder("") shouldBe KuroHomeSection.entries
    }

    @Test
    fun `serialize and deserialize hidden sections handles valid and invalid tokens`() {
        val hidden = setOf(KuroHomeSection.DAILY_GOAL, KuroHomeSection.RECOMMENDED)
        val raw = KuroHomePreferences.serializeHiddenSections(hidden)
        KuroHomePreferences.deserializeHiddenSections(raw) shouldBe hidden
        KuroHomePreferences.deserializeHiddenSections("FAVORITES,RECOMMENDED,UNKNOWN,") shouldBe setOf(
            KuroHomeSection.RECOMMENDED,
        )
        KuroHomePreferences.deserializeHiddenSections("") shouldBe emptySet()
    }
}
