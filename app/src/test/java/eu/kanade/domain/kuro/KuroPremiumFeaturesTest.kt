package eu.kanade.domain.kuro

import io.kotest.matchers.shouldBe
import io.kotest.matchers.shouldNotBe
import kotlinx.serialization.json.Json
import org.junit.jupiter.api.Test
import tachiyomi.core.common.preference.InMemoryPreferenceStore
import kotlin.math.abs

class KuroPremiumFeaturesTest {

    private val json = Json { ignoreUnknownKeys = true }

    @Test
    fun `cover color extractor picks vibrant pigment and skips monochrome`() {
        val monochrome = IntArray(80) { idx ->
            if (idx % 2 == 0) 0xFFFFFFFF.toInt() else 0xFF202020.toInt()
        }
        KuroCoverColorExtractor.extractVibrantAccentColor(monochrome) shouldBe null

        val transparent = IntArray(80) { 0x00A855F7 }
        KuroCoverColorExtractor.extractVibrantAccentColor(transparent) shouldBe null

        val vividPurple = IntArray(80) { 0xFFA855F7.toInt() }
        val extracted = KuroCoverColorExtractor.extractVibrantAccentColor(vividPurple)
        extracted shouldNotBe null
        val color = extracted!!
        val r = (color ushr 16) and 0xFF
        val g = (color ushr 8) and 0xFF
        val b = color and 0xFF
        (r > g && b > g) shouldBe true
    }

    @Test
    fun `reader preset color matrix handles amoled ink scan enhance and prevents double invert`() {
        KuroReaderPreset.buildViewerColorMatrixArray(
            grayscale = false,
            invertedColors = false,
            scanEnhance = false,
            amoledInkInvert = false,
        ) shouldBe null

        val amoled = KuroReaderPreset.buildViewerColorMatrixArray(
            grayscale = false,
            invertedColors = true,
            scanEnhance = false,
            amoledInkInvert = true,
        )!!
        amoled.size shouldBe 20
        (amoled[0] < 0f) shouldBe true
        (abs(amoled[4] - 248f) < 0.01f) shouldBe true

        val enhancedGray = KuroReaderPreset.buildViewerColorMatrixArray(
            grayscale = true,
            invertedColors = false,
            scanEnhance = true,
            amoledInkInvert = false,
        )!!
        enhancedGray.size shouldBe 20
        (abs(enhancedGray[0] - 0.2126f * 1.24f) < 0.001f) shouldBe true
    }

    @Test
    fun `reader preset store saves overwrites deletes and handles corrupt json`() {
        KuroReaderPresetStore.decode(json, "{broken") shouldBe emptyList()

        val store = KuroReaderPresetStore(InMemoryPreferenceStore(), json)
        store.builtInPresets.size shouldBe 5

        val first = store.saveCustomPreset(
            name = "Night Manhwa",
            readingModeValue = 4,
            cropBorders = true,
            scanEnhance = true,
            amoledInkInvert = false,
            screenWarmth = true,
            screenWarmthLevel = 40,
            grayscale = false,
            nowMillis = 100L,
        )
        first shouldNotBe null
        store.customPresets.value.size shouldBe 1

        store.saveCustomPreset(
            name = "night manhwa",
            readingModeValue = 4,
            cropBorders = false,
            scanEnhance = false,
            amoledInkInvert = true,
            screenWarmth = false,
            screenWarmthLevel = 35,
            grayscale = true,
            nowMillis = 200L,
        )
        store.customPresets.value.size shouldBe 1
        store.customPresets.value.first().amoledInkInvert shouldBe true

        val encoded = KuroReaderPresetStore.encode(json, store.customPresets.value)
        KuroReaderPresetStore.decode(json, encoded).size shouldBe 1

        store.deleteCustomPreset(store.customPresets.value.first().id)
        store.customPresets.value.size shouldBe 0
    }

    @Test
    fun `saved genre search store persists deletes and caps safely`() {
        KuroSavedGenreSearchStore.decode(json, "bad") shouldBe emptyList()

        val store = KuroSavedGenreSearchStore(InMemoryPreferenceStore(), json)
        val saved = store.save(
            name = "Action Fantasy",
            searchQuery = "",
            includedGenres = listOf("action", "fantasy"),
            excludedGenres = listOf("horror"),
            customGenres = listOf("cultivation"),
            statusFilterName = KuroGenreStatusFilter.ONGOING.name,
            pinnedOnly = true,
            nowMillis = 500L,
        )
        saved shouldNotBe null
        store.savedSearches.value.size shouldBe 1

        val encoded = KuroSavedGenreSearchStore.encode(json, store.savedSearches.value)
        KuroSavedGenreSearchStore.decode(json, encoded).first().includedGenres shouldBe listOf("action", "fantasy")

        store.delete(saved!!.id)
        store.savedSearches.value shouldBe emptyList()
    }

    @Test
    fun `chapter eta tracker computes rolling pace ignores outliers and handles last page`() {
        val tracker = KuroChapterEtaTracker(defaultSecondsPerPage = 12.0)

        tracker.onPageChanged(chapterId = 7L, currentPage = 1, nowMillis = 1_000L)
        tracker.estimateRemainingSeconds(currentPage = 1, totalPages = 11) shouldBe 120

        // Valid +1 page turns: 8s and 10s -> average 9s/page
        tracker.onPageChanged(chapterId = 7L, currentPage = 2, nowMillis = 9_000L)
        // Too quick outlier (0.5s) should be ignored
        tracker.onPageChanged(chapterId = 7L, currentPage = 3, nowMillis = 9_500L)
        tracker.onPageChanged(chapterId = 7L, currentPage = 4, nowMillis = 19_500L)
        // Too long idle outlier (200s) should be ignored
        tracker.onPageChanged(chapterId = 7L, currentPage = 5, nowMillis = 219_500L)

        (abs(tracker.averageSecondsPerPage() - 9.0) < 0.01) shouldBe true
        tracker.estimateRemainingSeconds(currentPage = 5, totalPages = 15) shouldBe 90
        tracker.estimateRemainingSeconds(currentPage = 15, totalPages = 15) shouldBe null
        KuroChapterEtaTracker.progressFraction(5, 10) shouldBe 0.5f
    }

    @Test
    fun `up next queue deduplicates reorders skips active manga and survives corrupt json`() {
        KuroUpNextQueueStore.decode(json, "{oops") shouldBe emptyList()

        val store = KuroUpNextQueueStore(InMemoryPreferenceStore(), json)
        store.add(10L) shouldBe true
        store.add(10L) shouldBe false
        store.addAll(listOf(10L, 20L, 30L, 20L)) shouldBe 2
        store.queueIds.value shouldBe listOf(10L, 20L, 30L)

        store.nextAfter(currentMangaId = 10L) shouldBe 20L
        store.moveDown(10L)
        store.queueIds.value shouldBe listOf(20L, 10L, 30L)
        store.moveUp(30L)
        store.queueIds.value shouldBe listOf(20L, 30L, 10L)

        store.toggle(20L) shouldBe false
        store.contains(20L) shouldBe false

        val raw = KuroUpNextQueueStore.encode(json, store.queueIds.value)
        KuroUpNextQueueStore.decode(json, raw) shouldBe listOf(30L, 10L)

        store.clear()
        store.queueIds.value shouldBe emptyList()
    }
}
