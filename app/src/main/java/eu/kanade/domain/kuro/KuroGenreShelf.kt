package eu.kanade.domain.kuro

import dev.zacsweers.metro.Inject
import eu.kanade.tachiyomi.core.security.KuroSecretShelfManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import tachiyomi.domain.library.model.LibraryManga
import tachiyomi.domain.manga.interactor.GetLibraryManga

/** The genres to browse, starting with the ones the library has most of. */
@Inject
class KuroGenreShelf(
    private val getLibraryManga: GetLibraryManga,
    private val kuroSecretShelfManager: KuroSecretShelfManager,
) {
    fun subscribe(): Flow<List<KuroCanonicalGenre>> {
        return combine(getLibraryManga.subscribe(), kuroSecretShelfManager.filterState) { library, stealth ->
            val hiddenIds = stealth.hiddenMangaIds(library)
            arrange(library.filterNot { it.id in hiddenIds })
        }
            .distinctUntilChanged()
            .flowOn(Dispatchers.Default)
    }

    private fun arrange(library: List<LibraryManga>): List<KuroCanonicalGenre> {
        val libraryCounts = library
            .flatMap { item ->
                item.manga.genre.orEmpty()
                    .mapNotNull(KuroCrossSourceGenreMatcher::resolveCanonicalId)
                    .distinct()
            }
            .groupingBy { it }
            .eachCount()
        return KuroCrossSourceGenreMatcher.CANONICAL_GENRES.sortedByDescending { libraryCounts[it.id] ?: 0 }
    }
}
