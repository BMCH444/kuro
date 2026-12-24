package eu.kanade.tachiyomi.ui.library

import tachiyomi.domain.library.model.LibraryManga
import tachiyomi.domain.manga.model.MangaStatus
import kotlin.time.Clock
import kotlin.time.Duration
import kotlin.time.Duration.Companion.hours
import kotlin.time.Instant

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

    /** When chapters last arrived after the manga was already in the library, null if there are none to read. */
    val newChaptersAt: Instant? = libraryManga.chapterFetchedAt?.takeIf { fetchedAt ->
        val favoriteAt = libraryManga.manga.favoriteAt
        libraryManga.unreadCount > 0 && favoriteAt != null && fetchedAt > favoriteAt + FIRST_FETCH_WINDOW
    }

    fun hasChaptersNewerThan(age: Duration): Boolean {
        return newChaptersAt != null && Clock.System.now() - newChaptersAt < age
    }

    data class Badges(
        val downloadCount: Int,
        val unreadCount: Long,
        val isLocal: Boolean,
        val sourceLanguage: String,
        val status: MangaStatus? = null,
    )
}

// Adding a manga fetches all of its chapters, which are not news
private val FIRST_FETCH_WINDOW = 1.hours
