package eu.kanade.domain.kuro

import io.kotest.matchers.collections.shouldHaveSize
import io.kotest.matchers.doubles.shouldBeGreaterThan
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.shouldBe
import kotlinx.serialization.json.Json
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.File
import java.nio.file.Path

class KuroTranslationTest {

    private val json = Json { ignoreUnknownKeys = true }

    @Test
    fun `snippet parser parses fenced json with vocabulary and detects arabic rtl`() {
        val raw = """
            Here is your translation:
            ```json
            {
              "original": "Watch out behind you!",
              "translation": "احترس خلفك!",
              "vocab": [
                { "word": "watch out", "meaning": "احترس" },
                { "word": "behind", "meaning": "خلف" }
              ]
            }
            ```
        """.trimIndent()

        val parsed = KuroSnippetResponseParser.parseSnippet(raw, KuroTargetLanguage.ARABIC, json)
        parsed.shouldNotBeNull()
        parsed.originalText shouldBe "Watch out behind you!"
        parsed.translatedText shouldBe "احترس خلفك!"
        parsed.isRtl shouldBe true
        parsed.vocabulary shouldHaveSize 2
        parsed.vocabulary.first() shouldBe KuroVocabItem(word = "watch out", meaning = "احترس")
    }

    @Test
    fun `snippet parser handles snake and camel keys and plain text fallback`() {
        val rawJson = """
            {
              "originalText": "大丈夫か？",
              "translatedText": "Are you okay?",
              "vocabulary": [
                { "word": "大丈夫", "meaning": "okay" }
              ]
            }
        """.trimIndent()
        val parsed = KuroSnippetResponseParser.parseSnippet(rawJson, KuroTargetLanguage.ENGLISH, json)
        parsed.shouldNotBeNull()
        parsed.originalText shouldBe "大丈夫か？"
        parsed.translatedText shouldBe "Are you okay?"
        parsed.isRtl shouldBe false
        parsed.vocabulary shouldHaveSize 1

        val plain = KuroSnippetResponseParser.parseSnippet(
            rawResponse = "```\nمعنى سريع للجملة\n```",
            targetLanguage = KuroTargetLanguage.ENGLISH,
            json = json,
        )
        plain.shouldNotBeNull()
        plain.originalText shouldBe ""
        plain.translatedText shouldBe "معنى سريع للجملة"
        plain.isRtl shouldBe true

        KuroSnippetResponseParser.parseSnippet("   ", KuroTargetLanguage.ARABIC, json).shouldBeNull()
        KuroSnippetResponseParser.parseSnippet(
            """{"translation": ""}""",
            KuroTargetLanguage.ARABIC,
            json,
        ).shouldBeNull()
    }

    @Test
    fun `snippet parser ignores JsonNull fields cleanly`() {
        val raw = """
            {
              "original": null,
              "translation": "مرحباً",
              "vocab": [
                { "word": null, "meaning": "ignored" },
                { "word": "hello", "meaning": "مرحباً" }
              ]
            }
        """.trimIndent()

        val parsed = KuroSnippetResponseParser.parseSnippet(raw, KuroTargetLanguage.ARABIC, json)
        parsed.shouldNotBeNull()
        parsed.originalText shouldBe ""
        parsed.translatedText shouldBe "مرحباً"
        parsed.vocabulary shouldHaveSize 1
        parsed.vocabulary.first() shouldBe KuroVocabItem(word = "hello", meaning = "مرحباً")
    }

    @Test
    fun `cost estimator uses updated default models handles free endpoints and masks keys`() {
        KuroTranslationCostEstimator.resolveEffectiveModel(
            provider = KuroTranslationProvider.GEMINI,
            customModel = "",
            costSavingMode = true,
        ) shouldBe "gemini-3.5-flash-lite"

        KuroTranslationCostEstimator.resolveEffectiveModel(
            provider = KuroTranslationProvider.OPENROUTER,
            customModel = "",
            costSavingMode = true,
        ) shouldBe "openrouter/free"

        KuroTranslationCostEstimator.resolveEffectiveModel(
            provider = KuroTranslationProvider.CUSTOM_OPENAI,
            customModel = "qwen2.5-vl-7b",
            costSavingMode = true,
        ) shouldBe "qwen2.5-vl-7b"

        KuroTranslationCostEstimator.estimateCostUsd(
            provider = KuroTranslationProvider.OPENROUTER,
            model = "openrouter/free",
            inputTokens = 10_000,
            outputTokens = 2_000,
        ) shouldBe 0.0

        KuroTranslationCostEstimator.estimateCostUsd(
            provider = KuroTranslationProvider.OPENROUTER,
            model = "meta-llama/llama-3.2-11b-vision-instruct:free",
            inputTokens = 5_000,
            outputTokens = 1_000,
        ) shouldBe 0.0

        val cost = KuroTranslationCostEstimator.estimateCostUsd(
            provider = KuroTranslationProvider.OPENAI,
            model = "gpt-4o-mini",
            inputTokens = 100_000,
            outputTokens = 10_000,
        )
        cost shouldBeGreaterThan 0.015

        KuroTranslationCostEstimator.estimateCostUsd(
            provider = KuroTranslationProvider.OCR_SPACE,
            model = "ocr-engine-2",
            inputTokens = 5_000,
            outputTokens = 1_000,
        ) shouldBe 0.0

        KuroTranslationCostEstimator.maskApiKey("AIzaSyD123456789xyz") shouldBe "AIza••••9xyz"
        KuroTranslationCostEstimator.maskApiKey("") shouldBe ""
    }

    @Test
    fun `snippet cache persists to disk isolates target languages and evicts oldest`(@TempDir tempDir: Path) {
        val historyFile = File(tempDir.toFile(), "kuro_snippet_history.json")
        val cache = KuroTranslationCache(historyFile = historyFile, json = json, maxEntries = 2)

        val hash1 = KuroTranslationCache.sha256Hex(byteArrayOf(1, 2, 3, 4))
        val hash2 = KuroTranslationCache.sha256Hex(byteArrayOf(5, 6, 7, 8))
        hash1.length shouldBe 24

        val s1Ar = KuroSnippetTranslation(
            id = "",
            originalText = "Stay sharp",
            translatedText = "ابق متيقظاً",
            vocabulary = listOf(KuroVocabItem("sharp", "متيقظ")),
            sourceLang = "en",
            targetLang = "ar",
            provider = "gemini",
            model = "gemini-3.5-flash-lite",
            isRtl = true,
            createdAtMillis = 1000L,
        )
        val s1Fr = s1Ar.copy(targetLang = "fr", translatedText = "Reste vigilant", isRtl = false)
        cache.save(hash1, s1Ar)
        cache.save(hash1, s1Fr)

        val reloaded = KuroTranslationCache(historyFile = historyFile, json = json, maxEntries = 2)
        reloaded.findByKey(hash1, "en", "ar")?.translatedText shouldBe "ابق متيقظاً"
        reloaded.findByKey(hash1, "en", "fr")?.translatedText shouldBe "Reste vigilant"
        reloaded.stats().first shouldBe 2

        reloaded.save(hash2, s1Ar.copy(originalText = "Run", translatedText = "اركض"))
        reloaded.stats().first shouldBe 2
        reloaded.findByKey(hash1, "en", "ar").shouldBeNull()

        reloaded.removeByKey(hash1, "en", "fr")
        reloaded.stats().first shouldBe 1

        reloaded.clearAll()
        reloaded.stats().first shouldBe 0
    }

    @Test
    fun `usage store serialization roundtrips safely`() {
        val usage = KuroTranslationUsage(
            totalRequests = 12L,
            cacheHits = 5L,
            skippedBlankPages = 2L,
            totalInputTokens = 18_400L,
            totalOutputTokens = 2_150L,
            estimatedCostUsd = 0.042,
        )
        val encoded = KuroTranslationUsageStore.encode(json, usage)
        KuroTranslationUsageStore.decode(json, encoded) shouldBe usage
        KuroTranslationUsageStore.decode(json, "{broken") shouldBe KuroTranslationUsage()
    }
}
