package eu.kanade.domain.kuro

import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

class KuroSourcePriorityEngineTest {

    private data class DummySource(
        val id: Long,
        val name: String,
    )

    @Test
    fun `resolvePrimarySourceId follows saved primary, last used, pinned, then first available`() {
        val available = listOf(10L, 20L, 30L, 40L)

        KuroSourcePriorityEngine.resolvePrimarySourceId(
            savedPrimaryId = 30L,
            lastUsedSourceId = 20L,
            pinnedIds = setOf("40"),
            availableIds = available,
        ) shouldBe 30L

        KuroSourcePriorityEngine.resolvePrimarySourceId(
            savedPrimaryId = 999L,
            lastUsedSourceId = 20L,
            pinnedIds = setOf("40"),
            availableIds = available,
        ) shouldBe 20L

        KuroSourcePriorityEngine.resolvePrimarySourceId(
            savedPrimaryId = 999L,
            lastUsedSourceId = -1L,
            pinnedIds = setOf("40"),
            availableIds = available,
        ) shouldBe 40L

        KuroSourcePriorityEngine.resolvePrimarySourceId(
            savedPrimaryId = -1L,
            lastUsedSourceId = -1L,
            pinnedIds = emptySet(),
            availableIds = available,
        ) shouldBe 10L

        KuroSourcePriorityEngine.resolvePrimarySourceId(
            savedPrimaryId = 10L,
            lastUsedSourceId = 20L,
            pinnedIds = setOf("30"),
            availableIds = emptyList(),
        ) shouldBe null
    }

    @Test
    fun `sortByPriority puts primary first even if customOrder puts another source first`() {
        val sources = listOf(
            DummySource(1L, "Zeta"),
            DummySource(2L, "Beta"),
            DummySource(3L, "Alpha"),
            DummySource(4L, "Delta"),
            DummySource(5L, "Gamma"),
        )

        val sorted = KuroSourcePriorityEngine.sortByPriority(
            items = sources,
            idSelector = { it.id },
            nameSelector = { it.name },
            primarySourceId = 1L,
            customOrder = listOf(4L, 5L, 1L),
            pinnedIds = setOf("2"),
        )

        sorted.map { it.id } shouldContainExactly listOf(1L, 4L, 5L, 2L, 3L)
    }

    @Test
    fun `effectivePriorityRank returns 1 for primary, 2 plus for custom order, null for unranked`() {
        val order = listOf(100L, 200L, 300L)

        KuroSourcePriorityEngine.effectivePriorityRank(200L, 200L, order) shouldBe 1
        KuroSourcePriorityEngine.effectivePriorityRank(100L, 200L, order) shouldBe 2
        KuroSourcePriorityEngine.effectivePriorityRank(300L, 200L, order) shouldBe 3
        KuroSourcePriorityEngine.effectivePriorityRank(999L, 200L, order) shouldBe null
        KuroSourcePriorityEngine.effectivePriorityRank(100L, null, order) shouldBe 1
    }

    @Test
    fun `promoteToPrimary puts selected source first without duplicates`() {
        KuroSourcePriorityEngine.promoteToPrimary(
            sourceId = 30L,
            currentOrder = listOf(10L, 20L, 30L, 40L, 30L),
        ) shouldContainExactly listOf(30L, 10L, 20L, 40L)

        KuroSourcePriorityEngine.promoteToPrimary(
            sourceId = 50L,
            currentOrder = listOf(10L, 20L),
        ) shouldContainExactly listOf(50L, 10L, 20L)
    }

    @Test
    fun `movePriority moves elements cleanly and clamps at list boundaries`() {
        val initial = listOf(1L, 2L, 3L, 4L)

        KuroSourcePriorityEngine.movePriority(3L, -1, initial) shouldContainExactly listOf(1L, 3L, 2L, 4L)
        KuroSourcePriorityEngine.movePriority(2L, +1, initial) shouldContainExactly listOf(1L, 3L, 2L, 4L)
        KuroSourcePriorityEngine.movePriority(1L, -1, initial) shouldContainExactly listOf(1L, 2L, 3L, 4L)
        KuroSourcePriorityEngine.movePriority(4L, +1, initial) shouldContainExactly listOf(1L, 2L, 3L, 4L)
        KuroSourcePriorityEngine.movePriority(99L, -1, initial) shouldContainExactly listOf(1L, 2L, 3L, 4L)
    }

    @Test
    fun `normalizeOrder removes uninstalled ids keeps primary first and appends remaining`() {
        val normalized = KuroSourcePriorityEngine.normalizeOrder(
            customOrder = listOf(999L, 30L, 10L, 30L),
            availableIds = listOf(10L, 20L, 30L, 40L),
            primarySourceId = 20L,
        )

        normalized shouldContainExactly listOf(20L, 30L, 10L, 40L)
    }

    @Test
    fun `rankKey maintains deterministic tier precedence across primary custom pinned and others`() {
        val pinned = setOf("3")
        val order = listOf(2L)

        val primaryKey = KuroSourcePriorityEngine.rankKey(1L, 1L, order, pinned)
        val customKey = KuroSourcePriorityEngine.rankKey(2L, 1L, order, pinned)
        val pinnedKey = KuroSourcePriorityEngine.rankKey(3L, 1L, order, pinned)
        val otherKey = KuroSourcePriorityEngine.rankKey(4L, 1L, order, pinned)

        primaryKey shouldBe (0 to 0)
        customKey shouldBe (1 to 0)
        pinnedKey shouldBe (2 to 0)
        otherKey shouldBe (3 to 0)
    }

    @Test
    fun `switcher language keys never collide when sources report lang all`() {
        val languages = KuroSourcePriorityEngine.extractSwitcherLanguages(
            listOf("en", "all", "ar", " all ", "", "en"),
        )

        languages shouldContainExactly listOf("", "all", "ar", "en")

        val itemKeys = languages.map { KuroSourcePriorityEngine.switcherLanguageItemKey(it) }
        itemKeys.distinct().size shouldBe itemKeys.size
        itemKeys.none { it == KuroSourcePriorityEngine.SWITCHER_ALL_LANGUAGES_KEY } shouldBe true
    }
}
