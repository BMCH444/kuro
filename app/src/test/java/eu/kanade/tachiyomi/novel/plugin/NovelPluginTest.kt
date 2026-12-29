package eu.kanade.tachiyomi.novel.plugin

import eu.kanade.domain.kuro.KuroContentType
import eu.kanade.tachiyomi.source.model.Filter
import io.kotest.matchers.shouldBe
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import org.junit.jupiter.api.Test
import tachiyomi.domain.source.model.isNovelSource
import tachiyomi.domain.source.model.novelSourceId

class NovelPluginTest {

    private val plugin = NovelPlugin(
        id = "rewayat",
        name = "Rewayat",
        site = "https://example.org",
        lang = "\u200eالعربية",
        version = "1.0.2",
        url = "https://example.org/plugin.js",
    )

    @Test
    fun `a novel source is known by its id`() {
        isNovelSource(novelSourceId("rewayat")) shouldBe true
        isNovelSource(novelSourceId("rewayat") + 1) shouldBe true
        isNovelSource(6_902_314_522_314_522L) shouldBe false
        isNovelSource(-1L) shouldBe false
        isNovelSource(0L) shouldBe false
        (novelSourceId("a") == novelSourceId("b")) shouldBe false
    }

    @Test
    fun `novels are wanted in every language but never among comics`() {
        KuroContentType.NOVELS.wants(plugin.sourceId, "ar", setOf("en")) shouldBe true
        KuroContentType.COMICS.wants(plugin.sourceId, "ar", setOf("ar")) shouldBe false
        KuroContentType.COMICS.wants(5L, "ar", setOf("en")) shouldBe false
        KuroContentType.NOVELS.wants(5L, "en", setOf("en")) shouldBe false
    }

    @Test
    fun `the direction mark before a language is ignored`() {
        plugin.language shouldBe "العربية"
        plugin.languageCode shouldBe "ar"
        plugin.copy(lang = "Klingon").languageCode shouldBe "other"
    }

    @Test
    fun `versions are compared by number`() {
        isNewerVersion("1.0.10", "1.0.9") shouldBe true
        isNewerVersion("1.1", "1.0.9") shouldBe true
        isNewerVersion("1.0.0", "1.0") shouldBe false
        isNewerVersion("1.0.1", "1.0.2") shouldBe false
    }

    @Test
    fun `a release time the app can't read counts as unknown`() {
        parseReleaseTime("2024-05-01T10:00:00.000Z") shouldBe 1_714_557_600_000L
        parseReleaseTime(null) shouldBe 0L
        parseReleaseTime("yesterday") shouldBe 0L
        (parseReleaseTime("2024-05-01") > 0L) shouldBe true
    }

    @Test
    fun `filters keep the plugin's defaults and give back its values`() {
        val filters = listOf(
            """{"key":"sort","type":"Picker","label":"Sort","value":"new",
                "options":[{"label":"Popular","value":"pop"},{"label":"New","value":"new"}]}""",
            """{"key":"author","type":"Text","label":"Author","value":""}""",
            """{"key":"done","type":"Switch","label":"Completed","value":true}""",
            """{"key":"genre","type":"Checkbox","label":"Genre","value":["a"],
                "options":[{"label":"Action","value":"a"},{"label":"Drama","value":"d"}]}""",
            """{"key":"tag","type":"XCheckbox","label":"Tag","value":{"include":["x"],"exclude":["y"]},
                "options":[{"label":"X","value":"x"},{"label":"Y","value":"y"},{"label":"Z","value":"z"}]}""",
            """{"key":"unknown","type":"Slider","label":"?"}""",
        ).map { Json.parseToJsonElement(it).jsonObject }.toFilterList()

        filters.size shouldBe 5
        (filters[0] as Filter.Select<*>).state = 0
        (filters[1] as Filter.Text).state = "Er Gen"

        filters.toPluginValues() shouldBe json(
            """{"sort":{"type":"Picker","value":"pop"},"author":{"type":"Text","value":"Er Gen"},
                "done":{"type":"Switch","value":true},"genre":{"type":"Checkbox","value":["a"]},
                "tag":{"type":"XCheckbox","value":{"include":["x"],"exclude":["y"]}}}""",
        )
    }

    private fun json(text: String): JsonObject = Json.parseToJsonElement(text).jsonObject
}
