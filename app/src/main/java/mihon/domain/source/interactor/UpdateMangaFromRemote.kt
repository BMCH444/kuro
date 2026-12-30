package mihon.domain.source.interactor

import dev.zacsweers.metro.Inject
import eu.kanade.domain.chapter.interactor.SyncChaptersWithSource
import eu.kanade.domain.chapter.model.toSChapter
import eu.kanade.domain.manga.model.hasCustomCover
import eu.kanade.domain.manga.model.toSManga
import eu.kanade.tachiyomi.data.cache.CoverCache
import eu.kanade.tachiyomi.data.download.DownloadManager
import eu.kanade.tachiyomi.source.Source
import eu.kanade.tachiyomi.source.model.SChapter
import eu.kanade.tachiyomi.source.model.SManga
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import logcat.LogPriority
import mihon.domain.manga.model.toDomain
import mihon.domain.source.models.RemoteMangaUpdate
import tachiyomi.core.common.util.system.logcat
import tachiyomi.domain.chapter.model.Chapter
import tachiyomi.domain.chapter.repository.ChapterRepository
import tachiyomi.domain.library.service.LibraryPreferences
import tachiyomi.domain.manga.model.Manga
import tachiyomi.domain.manga.model.MangaRemoteUpdate
import tachiyomi.domain.manga.model.MangaStatus
import tachiyomi.domain.manga.model.MangaUpdate
import tachiyomi.domain.manga.repository.MangaRepository
import tachiyomi.domain.source.service.SourceManager
import tachiyomi.source.local.isLocal
import kotlin.time.Clock
import kotlin.time.Instant

@Inject
class UpdateMangaFromRemote(
    private val sourceManager: SourceManager,
    private val chapterRepository: ChapterRepository,
    private val mangaRepository: MangaRepository,
    private val syncChaptersWithSource: SyncChaptersWithSource,
    private val coverCache: CoverCache,
    private val libraryPreferences: LibraryPreferences,
    private val downloadManager: DownloadManager,
) {
    suspend operator fun invoke(
        manga: Manga,
        updateDetails: Boolean = false,
        updateChapters: Boolean = false,
        manualFetch: Boolean = false,
        fetchWindow: ClosedRange<Instant>? = null,
    ): Result<RemoteMangaUpdate> {
        val source = sourceManager.getOrStub(manga.source)
        return invoke(
            source = source,
            manga = manga,
            updateDetails = updateDetails,
            updateChapters = updateChapters,
            manualFetch = manualFetch,
            fetchWindow = fetchWindow,
        )
    }

    suspend operator fun invoke(
        source: Source,
        manga: Manga,
        updateDetails: Boolean = false,
        updateChapters: Boolean = false,
        manualFetch: Boolean = false,
        fetchWindow: ClosedRange<Instant>? = null,
    ): Result<RemoteMangaUpdate> = withContext(Dispatchers.IO) {
        try {
            val chapters = chapterRepository.getChapterByMangaId(manga.id)
                .sortedBy { it.sourceOrder }
            val update = source.getMangaUpdate(
                manga = manga.toSManga(),
                chapters = chapters.map(Chapter::toSChapter),
                fetchDetails = true,
                fetchChapters = updateChapters,
            )
            val growingChapters = update.growingChapters
            // An entry only counts as initialized once all of a growing list is saved, so one cut short is read again
            val hasAllChapters = manga.initialized && chapters.isNotEmpty()
            val isFirstOfGrowingList = growingChapters != null && !hasAllChapters
            val isCutShort = !updateChapters && !manga.initialized && chapters.isNotEmpty()
            val newChapters = coroutineScope {
                val sourceChapters = async { if (growingChapters == null) update.chapters() else emptyList() }
                val fetchedManga = update.manga()
                val remoteManga = if (updateDetails) {
                    fetchedManga
                } else {
                    manga.toSManga().apply { memo = fetchedManga.memo }
                }
                val language = (remoteManga.language?.takeIf { it.isNotEmpty() } ?: source.language).lowercase()
                awaitUpdateFromSource(
                    localManga = manga,
                    remoteManga = remoteManga,
                    language = language,
                    manualFetch = manualFetch,
                    isInitialized = !isFirstOfGrowingList && !isCutShort,
                )
                val firstFetchedAt = if (isFirstOfGrowingList) {
                    chapters.minOfOrNull { it.dateFetch } ?: Clock.System.now()
                } else {
                    null
                }
                val sync: suspend (List<SChapter>) -> List<Chapter> = { rawSourceChapters ->
                    syncChaptersWithSource.await(
                        rawSourceChapters = rawSourceChapters,
                        manga = manga.copy(language = language),
                        source = source,
                        manualFetch = manualFetch,
                        fetchWindow = fetchWindow,
                        firstFetchedAt = firstFetchedAt,
                    )
                }
                if (growingChapters == null) {
                    sync(sourceChapters.await())
                } else {
                    syncGrowingChapters(growingChapters, chapters, sync)
                }
            }
            if (isFirstOfGrowingList) {
                val _ = mangaRepository.update(MangaUpdate(manga.id) { initialized = true })
            }
            val updatedManga = mangaRepository.getMangaById(manga.id)

            Result.success(
                RemoteMangaUpdate(
                    manga = updatedManga,
                    // The back catalogue isn't news, even when it comes in several parts
                    newChapters = if (isFirstOfGrowingList) emptyList() else newChapters,
                ),
            )
        } catch (e: Exception) {
            logcat(LogPriority.ERROR, e)
            Result.failure(e)
        }
    }

    /** Saves a list that takes long to read as it grows, so that reading can start before all of it is there. */
    private suspend fun syncGrowingChapters(
        growingChapters: Flow<List<SChapter>>,
        knownChapters: List<Chapter>,
        sync: suspend (List<SChapter>) -> List<Chapter>,
    ): List<Chapter> {
        val knownUrls = knownChapters.map { it.url }
        val newChapters = mutableListOf<Chapter>()
        var unsynced: List<SChapter>? = null
        growingChapters.collect { sourceChapters ->
            // Known chapters missing from the list are deleted, so it has to reach them before it's saved
            val hasKnownChapters = sourceChapters.mapTo(HashSet()) { it.url }.containsAll(knownUrls)
            if (hasKnownChapters) newChapters += sync(sourceChapters)
            unsynced = sourceChapters.takeUnless { hasKnownChapters }
        }
        unsynced?.let { newChapters += sync(it) }
        return newChapters
    }

    @IgnorableReturnValue
    private suspend fun awaitUpdateFromSource(
        localManga: Manga,
        remoteManga: SManga,
        language: String,
        manualFetch: Boolean,
        isInitialized: Boolean,
    ): Boolean {
        val remoteTitle = remoteManga.title

        // if the manga isn't a favorite (or 'update titles' preference is enabled), set its title from source and update in db
        val title =
            if (remoteTitle.isNotEmpty() && (!localManga.favorite || libraryPreferences.updateMangaTitles.get())) {
                remoteTitle
            } else {
                null
            }

        val coverLastModified = when {
            // Never refresh covers if the url is empty to avoid "losing" existing covers
            remoteManga.thumbnail_url.isNullOrEmpty() -> null
            !manualFetch && localManga.thumbnailUrl == remoteManga.thumbnail_url -> null
            localManga.isLocal() -> Clock.System.now()
            localManga.hasCustomCover(coverCache) -> {
                coverCache.deleteFromCache(localManga, false)
                null
            }
            else -> {
                coverCache.deleteFromCache(localManga, false)
                Clock.System.now()
            }
        }

        val thumbnailUrl = remoteManga.thumbnail_url?.takeIf { it.isNotEmpty() }

        val success = mangaRepository.updateRemote(
            MangaRemoteUpdate(
                id = localManga.id,
                title = title,
                coverLastModified = coverLastModified,
                author = remoteManga.author,
                artist = remoteManga.artist,
                description = remoteManga.description,
                genre = remoteManga.genres.ifEmpty { null },
                thumbnailUrl = thumbnailUrl,
                altTitles = remoteManga.altTitles,
                banner = remoteManga.banner?.takeIf { it.isNotEmpty() },
                language = language,
                contentRating = remoteManga.contentRating?.toDomain(),
                rating = remoteManga.rating?.toDomain(),
                preferredReadingMode = remoteManga.readingMode?.toDomain(),
                originalLanguage = remoteManga.originalLanguage?.ifEmpty { null }?.lowercase(),
                externalLinks = remoteManga.externalLinks.toDomain(),
                extraInfo = remoteManga.extraInfo.toDomain(),
                trackers = remoteManga.trackers.toDomain(),
                stats = remoteManga.stats.toDomain(),
                status = MangaStatus.fromCode(remoteManga.status),
                updateStrategy = remoteManga.update_strategy,
                initialized = isInitialized,
                memo = remoteManga.memo,
            ),
        )
        if (success && title != null) {
            downloadManager.renameManga(localManga, title)
        }
        return success
    }
}
