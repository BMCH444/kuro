package eu.kanade.tachiyomi.ui.library

import tachiyomi.domain.library.model.LibraryManga
import tachiyomi.domain.manga.model.MangaStatus
import kotlin.time.Clock
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.hours

data class LibraryItem(
    val libraryManga: LibraryManga,
    val downloadCount: Int,
    val unreadCount: Long,
    val isLocal: Boolean,
    val sourceName: String,
    val sourceLanguage: String,
    val badges: Badges,
) {
    val id: Long = libraryManga.id

    /** Whether chapters arrived lately, after it was added and since it was last read. */
    val hasNewChapters: Boolean = libraryManga.unreadCount > 0 && libraryManga.chapterFetchedAt?.let { fetchedAt ->
        val favoriteAt = libraryManga.manga.favoriteAt
        val lastRead = libraryManga.lastRead
        favoriteAt != null &&
            fetchedAt > favoriteAt + FIRST_FETCH_WINDOW &&
            (lastRead == null || fetchedAt > lastRead) &&
            Clock.System.now() - fetchedAt < NEWS_WINDOW
    } == true

    data class Badges(
        val downloadCount: Int,
        val unreadCount: Long,
        val sourceLanguage: String,
        val status: MangaStatus? = null,
    )
}

// Adding a manga fetches all of its chapters, which are not news
private val FIRST_FETCH_WINDOW = 1.hours
private val NEWS_WINDOW = 14.days
