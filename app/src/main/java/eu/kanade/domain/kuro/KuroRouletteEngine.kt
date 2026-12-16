package eu.kanade.domain.kuro

import androidx.compose.runtime.Immutable
import tachiyomi.domain.library.model.LibraryManga
import tachiyomi.domain.manga.model.MangaStatus
import kotlin.random.Random

@Immutable
data class KuroRouletteFilter(
    val onlyUnread: Boolean = true,
    val excludeCompleted: Boolean = false,
    val onlyUpNext: Boolean = false,
    val mood: KuroMoodShelfType? = null,
    val genre: String? = null,
    val excludedMangaIds: Set<Long> = emptySet(),
)

object KuroRouletteEngine {

    fun filterCandidates(
        library: List<LibraryManga>,
        filter: KuroRouletteFilter,
        upNextIds: Set<Long> = emptySet(),
    ): List<LibraryManga> {
        val normGenre = filter.genre?.let(KuroCrossSourceGenreMatcher::normalizeToken)?.takeIf { it.isNotEmpty() }
        return library.filter { item ->
            if (item.manga.id in filter.excludedMangaIds) return@filter false
            if (filter.onlyUnread && item.unreadCount <= 0L) return@filter false
            if (filter.excludeCompleted && item.manga.status == MangaStatus.Completed) return@filter false
            if (filter.onlyUpNext && item.manga.id !in upNextIds) return@filter false
            if (filter.mood != null && !KuroMoodShelfEngine.matchesMood(item, filter.mood)) return@filter false
            if (normGenre != null) {
                val hasGenre = item.manga.genre.orEmpty().any { raw ->
                    val token = KuroCrossSourceGenreMatcher.normalizeToken(raw)
                    token == normGenre || token.contains(normGenre)
                }
                if (!hasGenre) return@filter false
            }
            true
        }
    }

    fun pickCandidate(
        candidates: List<LibraryManga>,
        lastPickedId: Long? = null,
        random: Random = Random.Default,
    ): LibraryManga? {
        if (candidates.isEmpty()) return null
        val pool = if (candidates.size > 1 && lastPickedId != null) {
            candidates.filterNot { it.manga.id == lastPickedId }
        } else {
            candidates
        }
        return pool[random.nextInt(pool.size)]
    }
}
