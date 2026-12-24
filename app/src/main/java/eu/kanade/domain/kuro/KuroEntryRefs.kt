package eu.kanade.domain.kuro

import dev.zacsweers.metro.Inject
import kotlinx.serialization.Serializable
import tachiyomi.domain.category.interactor.GetCategories
import tachiyomi.domain.chapter.repository.ChapterRepository
import tachiyomi.domain.manga.interactor.GetManga
import tachiyomi.domain.manga.interactor.GetMangaByUrlAndSourceId
import kotlin.math.abs

@Serializable
data class KuroMangaRef(val sourceId: Long, val url: String)

@Serializable
data class KuroChapterRef(val mangaId: Long, val url: String)

/**
 * What the database ids in a backup stand for. The ids differ between installs, so without these a restored
 * queue, bookmark or moment points at whichever manga holds the same id there.
 */
@Serializable
data class KuroEntryRefs(
    val mangas: Map<Long, KuroMangaRef> = emptyMap(),
    val chapters: Map<Long, KuroChapterRef> = emptyMap(),
    val categories: Map<Long, String> = emptyMap(),
)

/** Ids from a backup mapped to the ids of the same entries in this install. */
data class KuroIdMapping(
    val mangas: Map<Long, Long>,
    val chapters: Map<Long, Long>,
    val categories: Map<Long, Long>,
) {
    fun mapMangaIds(ids: Collection<Long>): List<Long> = ids.mapNotNull(mangas::get)

    fun mapBookmarks(bookmarks: List<KuroPageBookmark>): List<KuroPageBookmark> = bookmarks.mapNotNull {
        val mangaId = mangas[it.mangaId] ?: return@mapNotNull null
        val chapterId = chapters[it.chapterId] ?: return@mapNotNull null
        it.copy(mangaId = mangaId, chapterId = chapterId)
    }

    fun mapMoments(moments: List<KuroMoment>): List<KuroMoment> = moments.mapNotNull {
        val mangaId = mangas[it.mangaId] ?: return@mapNotNull null
        it.copy(mangaId = mangaId, chapterId = chapters[it.chapterId] ?: UNKNOWN_ID)
    }

    /** Keeps sessions of missing entries, since they still count towards streaks and reading time. */
    fun mapSessions(sessions: List<KuroReadingSession>): List<KuroReadingSession> = sessions.map {
        it.copy(
            mangaId = mangas[it.mangaId] ?: -abs(it.mangaId),
            chapterId = chapters[it.chapterId] ?: -abs(it.chapterId),
        )
    }

    fun mapFeedback(feedback: KuroRecommendationUserData): KuroRecommendationUserData = feedback.copy(
        likedMangaIds = mapMangaIds(feedback.likedMangaIds).toSet(),
        dislikedMangaIds = mapMangaIds(feedback.dislikedMangaIds).toSet(),
        userRatings = feedback.userRatings.mapMangaKeys(),
        shownCounts = feedback.shownCounts.mapMangaKeys(),
        lastShownMillis = feedback.lastShownMillis.mapMangaKeys(),
    )

    private fun <T> Map<Long, T>.mapMangaKeys(): Map<Long, T> = entries
        .mapNotNull { (id, value) -> mangas[id]?.let { it to value } }
        .toMap()

    companion object {
        private const val UNKNOWN_ID = -1L
    }
}

@Inject
class KuroEntryRefResolver(
    private val getManga: GetManga,
    private val getMangaByUrlAndSourceId: GetMangaByUrlAndSourceId,
    private val getCategories: GetCategories,
    private val chapterRepository: ChapterRepository,
) {

    suspend fun describe(
        mangaIds: Set<Long>,
        chapterIds: Set<Long>,
        categoryIds: Set<Long> = emptySet(),
    ): KuroEntryRefs {
        val mangas = mangaIds
            .mapNotNull { id -> getManga.await(id)?.let { id to KuroMangaRef(it.source, it.url) } }
            .toMap()
        val chapters = getChapters(mangas.keys)
            .filter { it.id in chapterIds }
            .associate { it.id to KuroChapterRef(it.mangaId, it.url) }
        val categories = getCategories.await()
            .filter { it.id in categoryIds }
            .associate { it.id to it.name }
        return KuroEntryRefs(mangas, chapters, categories)
    }

    suspend fun resolve(refs: KuroEntryRefs): KuroIdMapping {
        val mangas = refs.mangas
            .mapNotNull { (id, ref) -> getMangaByUrlAndSourceId.await(ref.url, ref.sourceId)?.let { id to it.id } }
            .toMap()
        val localChapterIds = getChapters(mangas.values).associate { (it.mangaId to it.url) to it.id }
        val chapters = refs.chapters
            .mapNotNull { (id, ref) -> localChapterIds[mangas[ref.mangaId] to ref.url]?.let { id to it } }
            .toMap()
        val localCategoryIds = getCategories.await().associate { it.name to it.id }
        val categories = refs.categories
            .mapNotNull { (id, name) -> localCategoryIds[name]?.let { id to it } }
            .toMap()
        return KuroIdMapping(mangas, chapters, categories)
    }

    private suspend fun getChapters(mangaIds: Collection<Long>) = mangaIds
        .chunked(MANGA_CHUNK_SIZE)
        .flatMap { chunk -> chapterRepository.getChaptersByMangaIds(chunk).values.flatten() }

    companion object {
        // SQLite limits how many values one query can take
        private const val MANGA_CHUNK_SIZE = 500
    }
}
