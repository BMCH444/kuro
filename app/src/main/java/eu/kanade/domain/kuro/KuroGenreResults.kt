package eu.kanade.domain.kuro

object KuroGenreResults {

    /**
     * Mixes what several sources found into one list, taking one title from each in turn, and puts the same title
     * from different sources together. [rounds] holds the pages that were loaded at the same time, so later pages
     * never move the titles already on screen.
     */
    fun <T> merge(rounds: List<List<List<T>>>, titleOf: (T) -> String): List<List<T>> {
        val groups = LinkedHashMap<String, MutableList<T>>()
        rounds.forEach { pages ->
            val longestPage = pages.maxOfOrNull { it.size } ?: 0
            repeat(longestPage) { index ->
                pages.mapNotNull { it.getOrNull(index) }.forEach { item ->
                    val title = titleOf(item)
                    val key = KuroCrossSourceGenreMatcher.normalizeToken(title).ifEmpty { title }
                    groups.getOrPut(key) { mutableListOf() } += item
                }
            }
        }
        return groups.values.toList()
    }
}
