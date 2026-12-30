package eu.kanade.domain.kuro

import dev.zacsweers.metro.Inject
import tachiyomi.domain.library.model.LibraryManga
import tachiyomi.domain.manga.interactor.GetManga
import tachiyomi.domain.manga.model.Manga

/** Finds the mangas that were read, which aren't all in the library. */
@Inject
class KuroReadMangas(private val getManga: GetManga) {

    suspend fun await(records: List<KuroReadingRecord>, library: List<LibraryManga>): Map<Long, Manga> {
        val libraryMangas = library.associate { it.id to it.manga }
        val otherIds = records.mapTo(HashSet()) { it.mangaId } - libraryMangas.keys
        return libraryMangas + otherIds.mapNotNull { getManga.await(it) }.associateBy { it.id }
    }
}
