package eu.kanade.domain.kuro

/**
 * Pure domain helper for selecting Kuro's primary Browse storefront source
 * and ordering installed sources consistently across Search and Genre Explorer.
 */
object KuroSourcePriorityEngine {

    const val SWITCHER_ALL_LANGUAGES_KEY = "__kuro_switcher_filter_all__"

    /**
     * Builds a LazyRow item key for a source language filter chip that cannot collide with
     * [SWITCHER_ALL_LANGUAGES_KEY] even when extensions report `lang = "all"`.
     */
    fun switcherLanguageItemKey(lang: String): String = "kuro_switcher_lang_item_$lang"

    /**
     * Extracts normalized, distinct, sorted language codes from installed sources.
     */
    fun extractSwitcherLanguages(sourceLangs: Iterable<String>): List<String> {
        return sourceLangs.map { it.trim() }.distinct().sorted()
    }

    /**
     * Resolves which source should be displayed on the Browse storefront:
     * 1. Saved primary Browse source (if still installed/enabled)
     * 2. Last used source (if available)
     * 3. First pinned source (if available)
     * 4. First available enabled source
     */
    fun resolvePrimarySourceId(
        savedPrimaryId: Long,
        lastUsedSourceId: Long,
        pinnedIds: Set<String>,
        availableIds: List<Long>,
    ): Long? {
        if (availableIds.isEmpty()) return null
        if (savedPrimaryId in availableIds) return savedPrimaryId
        if (lastUsedSourceId in availableIds) return lastUsedSourceId
        val firstPinned = availableIds.firstOrNull { "$it" in pinnedIds }
        if (firstPinned != null) return firstPinned
        return availableIds.firstOrNull()
    }

    /**
     * Returns `(tier, index)` sorting key for a source:
     * - Tier 0: Primary Browse source (always #1)
     * - Tier 1: Explicitly prioritized order from `customOrder`
     * - Tier 2: Pinned sources
     * - Tier 3: All remaining sources
     */
    fun rankKey(
        sourceId: Long,
        primarySourceId: Long?,
        customOrder: List<Long>,
        pinnedIds: Set<String>,
    ): Pair<Int, Int> {
        if (primarySourceId != null && sourceId == primarySourceId) {
            return 0 to 0
        }
        val customWithoutPrimary = if (primarySourceId != null) {
            customOrder.filter { it != primarySourceId }
        } else {
            customOrder
        }
        val customIndex = customWithoutPrimary.indexOf(sourceId)
        if (customIndex >= 0) {
            return 1 to customIndex
        }
        if ("$sourceId" in pinnedIds) {
            return 2 to 0
        }
        return 3 to 0
    }

    /**
     * Sorts arbitrary items by Kuro priority tier, index, and then case-insensitive name.
     */
    fun <T> sortByPriority(
        items: List<T>,
        idSelector: (T) -> Long,
        nameSelector: (T) -> String,
        primarySourceId: Long?,
        customOrder: List<Long>,
        pinnedIds: Set<String>,
    ): List<T> {
        return items.sortedWith(
            compareBy<T>(
                { rankKey(idSelector(it), primarySourceId, customOrder, pinnedIds).first },
                { rankKey(idSelector(it), primarySourceId, customOrder, pinnedIds).second },
                { nameSelector(it).lowercase() },
            ),
        )
    }

    /**
     * Returns 1-based priority badge number for Primary (`1`) and ranked custom items (`2..N`),
     * or `null` for unranked sources.
     */
    fun effectivePriorityRank(
        sourceId: Long,
        primarySourceId: Long?,
        customOrder: List<Long>,
    ): Int? {
        if (primarySourceId != null && sourceId == primarySourceId) {
            return 1
        }
        val filteredOrder = if (primarySourceId != null) {
            customOrder.filter { it != primarySourceId }
        } else {
            customOrder
        }
        val idx = filteredOrder.indexOf(sourceId)
        if (idx < 0) return null
        return if (primarySourceId != null) idx + 2 else idx + 1
    }

    /**
     * Places [sourceId] at index 0 while preserving the relative order of all other IDs.
     */
    fun promoteToPrimary(
        sourceId: Long,
        currentOrder: List<Long>,
    ): List<Long> {
        return (listOf(sourceId) + currentOrder.filter { it != sourceId }).distinct()
    }

    /**
     * Moves [sourceId] by [delta] positions within [orderedIds], clamping to valid bounds.
     */
    fun movePriority(
        sourceId: Long,
        delta: Int,
        orderedIds: List<Long>,
    ): List<Long> {
        val list = orderedIds.distinct().toMutableList()
        val currentIndex = list.indexOf(sourceId)
        if (currentIndex < 0 || delta == 0 || list.size <= 1) return list
        val targetIndex = (currentIndex + delta).coerceIn(0, list.lastIndex)
        if (targetIndex == currentIndex) return list
        val item = list.removeAt(currentIndex)
        list.add(targetIndex, item)
        return list
    }

    /**
     * Filters stale/uninstalled IDs, enforces [primarySourceId] at index 0 when available,
     * preserves existing ranked order, and appends any remaining available sources at the end.
     */
    fun normalizeOrder(
        customOrder: List<Long>,
        availableIds: List<Long>,
        primarySourceId: Long?,
    ): List<Long> {
        val availableSet = availableIds.toSet()
        val result = ArrayList<Long>(availableIds.size)
        if (primarySourceId != null && primarySourceId in availableSet) {
            result.add(primarySourceId)
        }
        customOrder.forEach { id ->
            if (id in availableSet && id !in result) {
                result.add(id)
            }
        }
        availableIds.forEach { id ->
            if (id !in result) {
                result.add(id)
            }
        }
        return result
    }
}
