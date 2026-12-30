package eu.kanade.domain.kuro

import dev.zacsweers.metro.Inject
import eu.kanade.domain.source.service.SourcePreferences
import eu.kanade.tachiyomi.core.security.KuroSecretShelfManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import tachiyomi.domain.manga.interactor.GetLibraryManga

/** [companions] holds, for each genre, the others that titles of the library most often have beside it. */
data class KuroShelfContent(
    val genres: List<KuroCanonicalGenre> = emptyList(),
    val companions: Map<String, List<String>> = emptyMap(),
)

/** The genres to browse, starting with the ones the library has most of. */
@Inject
class KuroGenreShelf(
    private val getLibraryManga: GetLibraryManga,
    private val kuroSecretShelfManager: KuroSecretShelfManager,
    private val sourcePreferences: SourcePreferences,
) {
    fun subscribe(): Flow<KuroShelfContent> {
        return combine(
            getLibraryManga.subscribe(),
            kuroSecretShelfManager.filterState,
            sourcePreferences.kuroContentType.changes(),
        ) { library, stealth, contentType ->
            val hiddenIds = stealth.hiddenMangaIds(library)
            val visibleLibrary = library.filter { it.id !in hiddenIds && contentType.includes(it.manga.source) }
            arrange(visibleLibrary.map { KuroCrossSourceGenreMatcher.resolveCanonicalIds(it.manga.genre.orEmpty()) })
        }
            .distinctUntilChanged()
            .flowOn(Dispatchers.Default)
    }

    companion object {
        internal fun arrange(genresByTitle: List<Set<String>>): KuroShelfContent {
            val titlesByGenre = KURO_GENRES.associate { genre -> genre.id to genresByTitle.filter { genre.id in it } }
            return KuroShelfContent(
                genres = KURO_GENRES.sortedByDescending { titlesByGenre.getValue(it.id).size },
                companions = titlesByGenre.mapValues { (genreId, titles) ->
                    val timesTogether = titles.flatten().groupingBy { it }.eachCount() - genreId
                    timesTogether.entries.sortedByDescending { it.value }.map { it.key }
                },
            )
        }
    }
}
