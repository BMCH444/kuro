package eu.kanade.domain.kuro

import io.kotest.matchers.shouldBe
import kotlinx.serialization.json.Json
import org.junit.jupiter.api.Test
import tachiyomi.core.common.preference.InMemoryPreferenceStore

class KuroPageBookmarkStoreTest {

    private val json = Json { ignoreUnknownKeys = true }

    @Test
    fun `encode and decode preserves page bookmarks`() {
        val list = listOf(
            KuroPageBookmark(1L, 10L, "Ch 1", 4, 1000L),
            KuroPageBookmark(1L, 11L, "Ch 2", 8, 2000L),
        )
        val raw = KuroPageBookmarkStore.encode(json, list)
        KuroPageBookmarkStore.decode(json, raw) shouldBe list
    }

    @Test
    fun `decode handles corrupt json safely`() {
        KuroPageBookmarkStore.decode(json, "{invalid") shouldBe emptyList()
        KuroPageBookmarkStore.decode(json, "") shouldBe emptyList()
    }

    @Test
    fun `toggle adds removes and filters by manga`() {
        val store = KuroPageBookmarkStore(InMemoryPreferenceStore(), json)

        val added = store.toggleBookmark(1L, 10L, "Ch 10", 5, nowMillis = 500L)
        added shouldBe true
        store.isBookmarked(1L, 10L, 5) shouldBe true
        store.getForManga(1L).size shouldBe 1
        store.getForManga(2L).size shouldBe 0

        store.toggleBookmark(2L, 20L, "Ch 20", 2, nowMillis = 600L) shouldBe true
        store.getForManga(2L).size shouldBe 1

        val removed = store.toggleBookmark(1L, 10L, "Ch 10", 5, nowMillis = 700L)
        removed shouldBe false
        store.isBookmarked(1L, 10L, 5) shouldBe false
        store.getForManga(1L).size shouldBe 0
    }
}
