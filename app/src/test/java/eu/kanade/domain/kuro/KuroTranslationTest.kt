package eu.kanade.domain.kuro

import io.kotest.matchers.collections.shouldHaveSize
import io.kotest.matchers.doubles.shouldBeGreaterThan
import io.kotest.matchers.floats.shouldBeWithinPercentageOf
import io.kotest.matchers.shouldBe
import kotlinx.serialization.json.Json
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.File
import java.nio.file.Path

class KuroTranslationTest {

    private val json = Json { ignoreUnknownKeys = true }

    @Test
    fun `response parser parses 0-to-1000 boxes inside markdown fence and detects arabic rtl`() {
        val raw = """
            Here is your translation:
            ```json
            {
              "bubbles": [
                {
                  "original_text": "大丈夫か？",
                  "translated_text": "هل أنت بخير؟",
                  "box_2d": [100, 200, 350, 450]
                }
              ]
            }
            ```
            Done!
        """.trimIndent()

        val bubbles = KuroTranslationResponseParser.parseBubbles(raw, KuroTargetLanguage.ARABIC, json)
        bubbles shouldHaveSize 1
        val b = bubbles.first()
        b.originalText shouldBe "大丈夫か？"
        b.translatedText shouldBe "هل أنت بخير؟"
        b.top.shouldBeWithinPercentageOf(0.10f, 0.1)
        b.left.shouldBeWithinPercentageOf(0.20f, 0.1)
        b.bottom.shouldBeWithinPercentageOf(0.35f, 0.1)
        b.right.shouldBeWithinPercentageOf(0.45f, 0.1)
        b.isRtl shouldBe true
    }

    @Test
    fun `response parser handles 0-to-1 coordinates left-top-right-bottom and clamps outliers`() {
        val raw = """
            [
              {
                "originalText": "WAIT!",
                "translatedText": "Wait!",
                "left": -0.2,
                "top": 0.4,
                "right": 1.3,
                "bottom": 0.7
              },
              {
                "originalText": "tiny",
                "translatedText": "skipped",
                "box_2d": [100, 100, 102, 102]
              }
            ]
        """.trimIndent()

        val bubbles = KuroTranslationResponseParser.parseBubbles(raw, KuroTargetLanguage.ENGLISH, json)
        bubbles shouldHaveSize 1
        bubbles.first().left shouldBe 0f
        bubbles.first().right shouldBe 1f
        bubbles.first().isRtl shouldBe false
    }

    @Test
    fun `response parser returns empty on empty list or malformed non-json text`() {
        val emptyBubbles = KuroTranslationResponseParser.parseBubbles(
            """{"bubbles": []}""",
            KuroTargetLanguage.ARABIC,
            json,
        )
        emptyBubbles shouldBe emptyList()

        val garbage = KuroTranslationResponseParser.parseBubbles(
            "Sorry, I cannot read this page.",
            KuroTargetLanguage.ARABIC,
            json,
        )
        garbage shouldBe emptyList()
    }

    @Test
    fun `tiling keeps standard pages unsplit and splits tall webtoon strips cleanly`() {
        val normal = KuroTranslationTiling.computeTileSlices(width = 1080, height = 1600)
        normal shouldHaveSize 1
        normal.first().yStartNorm shouldBe 0f
        normal.first().yEndNorm shouldBe 1f

        val tall = KuroTranslationTiling.computeTileSlices(width = 800, height = 9000, maxTiles = 5)
        tall shouldHaveSize 5
        tall.first().topPx shouldBe 0
        tall.last().bottomPx shouldBe 9000

        val tileBubble = KuroTranslatedBubble(
            id = 1,
            originalText = "안녕",
            translatedText = "مرحباً بك",
            left = 0.1f,
            top = 0.25f,
            right = 0.6f,
            bottom = 0.75f,
            isRtl = true,
        )
        val mapped = KuroTranslationTiling.remapTileBubble(tileBubble, tall[1])
        val expectedSpan = tall[1].yEndNorm - tall[1].yStartNorm
        val expectedTop = tall[1].yStartNorm + 0.25f * expectedSpan
        mapped.top.shouldBeWithinPercentageOf(expectedTop, 0.2)
    }

    @Test
    fun `mergeTileBubbles deduplicates overlapping bubbles and keeps longer translation`() {
        val short = KuroTranslatedBubble(
            id = 1,
            originalText = "Hello",
            translatedText = "مرحباً",
            left = 0.2f,
            top = 0.2f,
            right = 0.5f,
            bottom = 0.3f,
            isRtl = true,
        )
        val complete = KuroTranslatedBubble(
            id = 2,
            originalText = "Hello my friend",
            translatedText = "مرحباً يا صديقي العزيز",
            left = 0.21f,
            top = 0.205f,
            right = 0.51f,
            bottom = 0.305f,
            isRtl = true,
        )
        val separate = KuroTranslatedBubble(
            id = 3,
            originalText = "Bye",
            translatedText = "وداعاً",
            left = 0.6f,
            top = 0.7f,
            right = 0.85f,
            bottom = 0.8f,
            isRtl = true,
        )

        val merged = KuroTranslationTiling.mergeTileBubbles(listOf(short, complete, separate))
        merged shouldHaveSize 2
        merged.any { it.translatedText == "مرحباً يا صديقي العزيز" } shouldBe true
        merged.any { it.translatedText == "وداعاً" } shouldBe true
    }

    @Test
    fun `ocr line grouper merges adjacent lines into speech bubbles`() {
        val lines = listOf(
            KuroOcrLine("THIS IS", left = 100f, top = 100f, right = 220f, bottom = 125f),
            KuroOcrLine("MANGA!", left = 105f, top = 132f, right = 215f, bottom = 158f),
            KuroOcrLine("FAR AWAY", left = 700f, top = 750f, right = 860f, bottom = 780f),
        )
        val grouped = KuroOcrLineGrouper.groupLinesIntoBubbles(lines, imageWidth = 1000, imageHeight = 1000)
        grouped shouldHaveSize 2
        grouped[0].text shouldBe "THIS IS MANGA!"
        grouped[1].text shouldBe "FAR AWAY"
    }

    @Test
    fun `cost estimator selects models estimates usd costs and masks api keys`() {
        KuroTranslationCostEstimator.resolveEffectiveModel(
            provider = KuroTranslationProvider.GEMINI,
            customModel = "",
            costSavingMode = true,
        ) shouldBe "gemini-2.5-flash-lite"

        KuroTranslationCostEstimator.resolveEffectiveModel(
            provider = KuroTranslationProvider.CUSTOM_OPENAI,
            customModel = "qwen2.5-vl-7b",
            costSavingMode = true,
        ) shouldBe "qwen2.5-vl-7b"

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
    fun `translation cache persists to disk isolates languages and evicts oldest entries`(@TempDir tempDir: Path) {
        val dir = File(tempDir.toFile(), "cache")
        val cache = KuroTranslationCache(cacheDir = dir, json = json, maxEntries = 2)

        val p1 = KuroPageTranslation(
            chapterId = 42L,
            pageIndex = 0,
            sourceLang = "ja",
            targetLang = "ar",
            provider = "gemini",
            model = "gemini-2.5-flash",
            createdAtMillis = 1000L,
            bubbles = listOf(
                KuroTranslatedBubble(1, "おはよう", "صباح الخير", 0.1f, 0.1f, 0.4f, 0.25f, isRtl = true),
            ),
        )
        val p1En = p1.copy(targetLang = "en")
        cache.put(p1)
        cache.put(p1En)

        val reloadedCache = KuroTranslationCache(cacheDir = dir, json = json, maxEntries = 2)
        reloadedCache.get(42L, 0, "ja", "ar")?.bubbles?.first()?.translatedText shouldBe "صباح الخير"
        reloadedCache.get(42L, 0, "ja", "en")?.targetLang shouldBe "en"
        reloadedCache.cacheStats().first shouldBe 2

        val p2 = p1.copy(pageIndex = 1)
        Thread.sleep(15)
        cache.put(p2)
        cache.cacheStats().first shouldBe 2

        cache.clearAll()
        cache.cacheStats().first shouldBe 0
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
