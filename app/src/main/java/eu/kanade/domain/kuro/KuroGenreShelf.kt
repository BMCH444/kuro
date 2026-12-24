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
import tachiyomi.domain.manga.model.MangaCover
import tachiyomi.domain.manga.model.asMangaCover

data class KuroShelfGenre(
    val genre: KuroCanonicalGenre,
    val cover: MangaCover?,
)

/** The genres to browse, starting with the ones the library has most of, each with a cover from it. */
@Inject
class KuroGenreShelf(
    private val getLibraryManga: GetLibraryManga,
    private val kuroSecretShelfManager: KuroSecretShelfManager,
) {
    fun subscribe(): Flow<List<KuroShelfGenre>> {
        return combine(getLibraryManga.subscribe(), kuroSecretShelfManager.filterState) { library, stealth ->
            val hiddenIds = stealth.hiddenMangaIds(library)
            arrange(library.filterNot { it.id in hiddenIds })
        }
            .distinctUntilChanged()
            .flowOn(Dispatchers.Default)
    }

    private fun arrange(library: List<LibraryManga>): List<KuroShelfGenre> {
        val mangaByGenre = library
            .flatMap { item ->
                item.manga.genre.orEmpty()
                    .mapNotNull(KuroCrossSourceGenreMatcher::resolveCanonicalId)
                    .distinct()
                    .map { genreId -> genreId to item.manga }
            }
            .groupBy({ it.first }, { it.second })
        val shownMangaIds = mutableSetOf<Long>()
        return KuroCrossSourceGenreMatcher.CANONICAL_GENRES
            .sortedByDescending { mangaByGenre[it.id].orEmpty().size }
            .map { genre ->
                val candidates = mangaByGenre[genre.id].orEmpty()
                val manga = candidates.firstOrNull { it.id !in shownMangaIds } ?: candidates.firstOrNull()
                if (manga != null) shownMangaIds += manga.id
                KuroShelfGenre(genre = genre, cover = manga?.asMangaCover())
            }
    }
}
