package eu.kanade.tachiyomi.data.kuro

import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import eu.kanade.domain.kuro.currentHiddenMangaIds
import eu.kanade.tachiyomi.core.security.KuroSecretShelfManager
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import mihon.domain.manga.model.toDomainManga
import tachiyomi.domain.manga.interactor.GetAllManga
import tachiyomi.domain.manga.interactor.GetFavorites
import tachiyomi.domain.manga.interactor.GetLibraryManga
import tachiyomi.domain.manga.interactor.NetworkToLocalManga
import tachiyomi.domain.manga.model.Manga
import tachiyomi.domain.source.model.StubSource
import tachiyomi.domain.source.service.SourceManager
import tachiyomi.source.local.isLocal

@Inject
@SingleIn(AppScope::class)
class KuroRecommendationDiscoverer(
    private val sourceManager: SourceManager,
    private val getFavorites: GetFavorites,
    private val getAllManga: GetAllManga,
    private val networkToLocalManga: NetworkToLocalManga,
    private val kuroSecretShelfManager: KuroSecretShelfManager,
    private val getLibraryManga: GetLibraryManga,
) {

    /**
     * Fetches candidate manga strictly on user demand from active sources used in the user's library,
     * saving metadata locally without uploading any reading history or preferences to any server.
     */
    suspend fun discoverLocalCandidates(pageOffset: Int = 1): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            val hiddenIds = kuroSecretShelfManager.currentHiddenMangaIds(getLibraryManga)
            val favorites = getFavorites.await().filterNot { it.id in hiddenIds }
            val existingLocal = getAllManga.await()
            val existingKeys = existingLocal.mapTo(HashSet()) { it.source to it.url }

            val sourceIds = favorites
                .groupingBy { it.source }
                .eachCount()
                .entries
                .sortedByDescending { it.value }
                .map { it.key }
                .take(3)

            var discoveredCount = 0
            for (sourceId in sourceIds) {
                val source = sourceManager.get(sourceId) ?: continue
                if (source is StubSource || source.isLocal()) continue

                val pageNum = ((pageOffset - 1) % 3) + 1
                val mangasPage = withTimeoutOrNull(12_000L) {
                    runCatching { source.getPopularManga(pageNum) }.getOrNull()
                        ?: if (source.supportsLatest) {
                            runCatching { source.getLatestUpdates(1) }.getOrNull()
                        } else {
                            null
                        }
                } ?: continue

                val freshCandidates = mangasPage.mangas
                    .filter { sManga -> (sourceId to sManga.url) !in existingKeys }
                    .take(8)
                    .map { sManga ->
                        val detailed = if (sManga.genre.isNullOrBlank()) {
                            withTimeoutOrNull(5_000L) {
                                runCatching {
                                    source.getMangaUpdate(
                                        manga = sManga,
                                        chapters = emptyList(),
                                        fetchDetails = true,
                                        fetchChapters = false,
                                    ).manga()
                                }.getOrNull()
                            } ?: sManga
                        } else {
                            sManga
                        }
                        existingKeys += (sourceId to detailed.url)
                        detailed.toDomainManga(sourceId)
                    }

                if (freshCandidates.isNotEmpty()) {
                    val inserted: List<Manga> = networkToLocalManga(freshCandidates)
                    discoveredCount += inserted.size
                }
            }
            discoveredCount
        }
            .onFailure { if (it is CancellationException) throw it }
    }
}
