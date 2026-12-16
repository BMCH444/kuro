package eu.kanade.tachiyomi.data.download

import com.hippo.unifile.UniFile
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import tachiyomi.domain.chapter.interactor.GetChaptersByMangaId
import tachiyomi.domain.chapter.model.Chapter
import tachiyomi.domain.download.service.DownloadPreferences
import tachiyomi.domain.download.service.KuroSmartDownloadPreferences
import tachiyomi.domain.history.interactor.GetHistory
import tachiyomi.domain.manga.interactor.GetLibraryManga
import tachiyomi.domain.manga.model.Manga
import tachiyomi.domain.source.service.SourceManager
import tachiyomi.domain.storage.service.StorageManager

@Inject
@SingleIn(AppScope::class)
class KuroSmartDownloadManager(
    private val storageManager: StorageManager,
    private val provider: DownloadProvider,
    private val downloadPreferences: DownloadPreferences,
    private val kuroSmartDownloadPreferences: KuroSmartDownloadPreferences,
    private val getLibraryManga: GetLibraryManga,
    private val getChaptersByMangaId: GetChaptersByMangaId,
    private val getHistory: GetHistory,
    private val sourceManager: SourceManager,
    private val downloadManager: Lazy<DownloadManager>,
) {

    private val sizeMutex = Mutex()
    private val pruneMutex = Mutex()

    private val _usedStorageBytes = MutableStateFlow<Long?>(null)
    val usedStorageBytes: StateFlow<Long?> = _usedStorageBytes.asStateFlow()

    @Volatile
    private var lastMeasuredAtMs: Long = 0L

    suspend fun refreshUsedStorageBytes(force: Boolean = false): Long = withContext(Dispatchers.IO) {
        sizeMutex.withLock {
            val cached = _usedStorageBytes.value
            val now = System.currentTimeMillis()
            if (!force && cached != null && now - lastMeasuredAtMs < CACHE_TTL_MS) {
                return@withLock cached
            }
            val dir = storageManager.getDownloadsDirectory()
            val total = if (dir != null) computeUniFileSize(dir) else 0L
            _usedStorageBytes.value = total
            lastMeasuredAtMs = System.currentTimeMillis()
            total
        }
    }

    fun adjustCachedBytes(deltaBytes: Long) {
        _usedStorageBytes.update { current ->
            current?.let { (it + deltaBytes).coerceAtLeast(0L) }
        }
    }

    suspend fun ensureStorageCapacity(
        excludeMangaId: Long,
        excludeChapterId: Long,
    ): Boolean = withContext(Dispatchers.IO) {
        if (!kuroSmartDownloadPreferences.smartDownloadsEnabled.get()) return@withContext true
        val capMb = kuroSmartDownloadPreferences.storageCapMb.get()
        if (capMb <= 0) return@withContext true
        val capBytes = capMb.toLong() * BYTES_PER_MB

        var used = refreshUsedStorageBytes(force = false)
        if (used < capBytes) return@withContext true

        // Re-check disk directly in case files were cleared externally.
        used = refreshUsedStorageBytes(force = true)
        if (used < capBytes) return@withContext true

        if (!kuroSmartDownloadPreferences.autoPruneOnStorageCap.get()) {
            return@withContext false
        }

        pruneMutex.withLock {
            val currentUsed = refreshUsedStorageBytes(force = false)
            if (currentUsed < capBytes) return@withLock true
            val targetBytes = (capBytes * 9L) / 10L
            pruneOldestReadChapters(
                currentUsedBytes = currentUsed,
                targetBytes = targetBytes,
                excludeMangaId = excludeMangaId,
                excludeChapterId = excludeChapterId,
            )
            val refreshed = refreshUsedStorageBytes(force = true)
            refreshed < capBytes
        }
    }

    suspend fun enforceKeepLastChapters(
        manga: Manga,
        protectChapterId: Long? = null,
    ): Int = withContext(Dispatchers.IO) {
        if (!kuroSmartDownloadPreferences.smartDownloadsEnabled.get()) return@withContext 0
        val keepCount = kuroSmartDownloadPreferences.keepLastChapters.get()
        if (keepCount <= 0) return@withContext 0
        val source = sourceManager.get(manga.source) ?: return@withContext 0
        val dm = downloadManager.value
        val keepUnread = kuroSmartDownloadPreferences.keepUnreadChapters.get()
        val removeBookmarked = downloadPreferences.removeBookmarkedChapters.get()

        val chapters = getChaptersByMangaId.await(manga.id, applyScanlatorFilter = false)
        if (chapters.isEmpty()) return@withContext 0
        val downloadedIds = dm.getDownloadedChapterIds(chapters, manga)
        if (downloadedIds.size <= keepCount) return@withContext 0

        val sortedNewestFirst = chapters
            .filter { it.id in downloadedIds || it.id == protectChapterId }
            .sortedWith(compareBy<Chapter> { it.sourceOrder }.thenByDescending { it.chapterNumber })

        val toPrune = selectChaptersToPruneForKeepLast(
            sortedNewestFirst = sortedNewestFirst,
            keepCount = keepCount,
            keepUnread = keepUnread,
            removeBookmarked = removeBookmarked,
            protectChapterId = protectChapterId,
        )
        if (toPrune.isEmpty()) return@withContext 0

        dm.deleteChapters(toPrune, manga, source)
        val remainingIds = dm.getDownloadedChapterIds(toPrune, manga)
        val deletedCount = (toPrune.size - remainingIds.size).coerceAtLeast(0)
        if (deletedCount > 0) {
            refreshUsedStorageBytes(force = true)
        }
        deletedCount
    }

    suspend fun runManualCleanup(): Int = withContext(Dispatchers.IO) {
        if (!kuroSmartDownloadPreferences.smartDownloadsEnabled.get()) return@withContext 0
        var totalDeleted = 0
        val dm = downloadManager.value
        val libraryManga = getLibraryManga.await().distinctBy { it.id }

        if (kuroSmartDownloadPreferences.keepLastChapters.get() > 0) {
            for (item in libraryManga) {
                if (dm.getDownloadCount(item.manga) > kuroSmartDownloadPreferences.keepLastChapters.get()) {
                    totalDeleted += enforceKeepLastChapters(item.manga, protectChapterId = null)
                }
            }
        }

        val capMb = kuroSmartDownloadPreferences.storageCapMb.get()
        if (capMb > 0 && kuroSmartDownloadPreferences.autoPruneOnStorageCap.get()) {
            val capBytes = capMb.toLong() * BYTES_PER_MB
            pruneMutex.withLock {
                val used = refreshUsedStorageBytes(force = true)
                if (used > capBytes) {
                    totalDeleted += pruneOldestReadChapters(
                        currentUsedBytes = used,
                        targetBytes = (capBytes * 9L) / 10L,
                        excludeMangaId = -1L,
                        excludeChapterId = -1L,
                    )
                }
            }
        }

        refreshUsedStorageBytes(force = true)
        totalDeleted
    }

    private suspend fun pruneOldestReadChapters(
        currentUsedBytes: Long,
        targetBytes: Long,
        excludeMangaId: Long,
        excludeChapterId: Long,
    ): Int {
        val dm = downloadManager.value
        val removeBookmarked = downloadPreferences.removeBookmarkedChapters.get()
        val excludedCategories = downloadPreferences.removeExcludeCategories.get()
            .mapNotNull { it.toLongOrNull() }
            .toSet()

        val libraryItems = getLibraryManga.await().distinctBy { it.id }
        val candidates = mutableListOf<PruneCandidate>()

        for (item in libraryItems) {
            if (dm.getDownloadCount(item.manga) <= 0) continue
            val mangaCats = item.categories.ifEmpty { listOf(0L) }
            if (mangaCats.any { it in excludedCategories }) continue
            val source = sourceManager.get(item.manga.source) ?: continue

            val chapters = getChaptersByMangaId.await(item.id, applyScanlatorFilter = false)
            val downloadedIds = dm.getDownloadedChapterIds(chapters, item.manga)
            if (downloadedIds.isEmpty()) continue
            val historyMap = getHistory.await(item.id).associateBy { it.chapterId }

            chapters.asSequence()
                .filter { chapter ->
                    chapter.id in downloadedIds &&
                        chapter.read &&
                        !(item.id == excludeMangaId && chapter.id == excludeChapterId) &&
                        (removeBookmarked || !chapter.bookmark)
                }
                .forEach { chapter ->
                    val readAtMillis = historyMap[chapter.id]?.readAt?.toEpochMilliseconds() ?: 0L
                    candidates += PruneCandidate(
                        manga = item.manga,
                        chapter = chapter,
                        sourceId = source.id,
                        readAtMillis = readAtMillis,
                    )
                }
        }

        if (candidates.isEmpty()) return 0

        candidates.sortWith(
            compareBy<PruneCandidate> { it.readAtMillis }
                .thenByDescending { it.chapter.sourceOrder }
                .thenBy { it.chapter.chapterNumber },
        )

        var estimatedUsed = currentUsedBytes
        var deletedCount = 0
        for (candidate in candidates) {
            if (estimatedUsed <= targetBytes) break
            val source = sourceManager.get(candidate.sourceId) ?: continue
            val dirSize = provider.findChapterDir(
                candidate.chapter.name,
                candidate.chapter.scanlator,
                candidate.chapter.url,
                candidate.manga.title,
                source,
            )?.let(::computeUniFileSize) ?: 0L

            dm.deleteChapters(listOf(candidate.chapter), candidate.manga, source)
            deletedCount++
            if (dirSize > 0L) {
                estimatedUsed = (estimatedUsed - dirSize).coerceAtLeast(0L)
            }
        }
        return deletedCount
    }

    private fun computeUniFileSize(file: UniFile): Long {
        if (!file.exists()) return 0L
        if (file.isFile) return file.length().coerceAtLeast(0L)
        var total = 0L
        for (child in file.listFiles().orEmpty()) {
            total += computeUniFileSize(child)
        }
        return total
    }

    private data class PruneCandidate(
        val manga: Manga,
        val chapter: Chapter,
        val sourceId: Long,
        val readAtMillis: Long,
    )

    companion object {
        private const val CACHE_TTL_MS = 5 * 60 * 1000L
        private const val BYTES_PER_MB = 1024L * 1024L

        fun selectChaptersToPruneForKeepLast(
            sortedNewestFirst: List<Chapter>,
            keepCount: Int,
            keepUnread: Boolean,
            removeBookmarked: Boolean = false,
            protectChapterId: Long? = null,
        ): List<Chapter> {
            if (keepCount <= 0 || sortedNewestFirst.size <= keepCount) return emptyList()
            val protectedByOrder = sortedNewestFirst.take(keepCount).mapTo(HashSet()) { it.id }
            return sortedNewestFirst.filter { chapter ->
                chapter.id !in protectedByOrder &&
                    chapter.id != protectChapterId &&
                    (removeBookmarked || !chapter.bookmark) &&
                    (!keepUnread || chapter.read)
            }
        }
    }
}
