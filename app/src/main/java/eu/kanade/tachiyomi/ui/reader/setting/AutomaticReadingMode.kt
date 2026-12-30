package eu.kanade.tachiyomi.ui.reader.setting

import eu.kanade.domain.manga.model.readingMode
import tachiyomi.domain.manga.model.Manga
import tachiyomi.domain.manga.model.PreferredReadingMode

/**
 * The mode [manga] is read in: the one chosen for it, else the reader's [defaultMode], else the one its pages suit.
 * [isPaged] tells that its images were measured and are pages rather than parts of a strip.
 */
fun resolveReadingMode(manga: Manga, defaultMode: ReadingMode, isPaged: Boolean): ReadingMode {
    val chosen = ReadingMode.fromPreference(manga.readingMode.toInt())
    return when {
        chosen != ReadingMode.DEFAULT -> chosen
        defaultMode != ReadingMode.DEFAULT -> defaultMode
        else -> knownReadingMode(manga) ?: if (isPaged) ReadingMode.RIGHT_TO_LEFT else ReadingMode.WEBTOON
    }
}

/** What the source says about how [manga] is read, by itself or through its genres. */
fun knownReadingMode(manga: Manga): ReadingMode? {
    when (manga.preferredReadingMode) {
        PreferredReadingMode.RightToLeft -> return ReadingMode.RIGHT_TO_LEFT
        PreferredReadingMode.LeftToRight -> return ReadingMode.LEFT_TO_RIGHT
        PreferredReadingMode.LongStrip -> return ReadingMode.WEBTOON
        null -> {}
    }
    val genres = manga.genre.orEmpty().map { it.trim().lowercase() }
    return when {
        genres.any { it in STRIP_GENRES } -> ReadingMode.WEBTOON
        genres.any { it in PAGED_GENRES } -> ReadingMode.RIGHT_TO_LEFT
        else -> null
    }
}

/** Whether images of these heights divided by their widths are book pages. Parts of a strip are far taller. */
fun arePages(heightToWidth: List<Float>): Boolean = heightToWidth.isNotEmpty() && heightToWidth.all { it < 1.58f }

private val STRIP_GENRES = setOf(
    "manhwa", "manhua", "webtoon", "webtoons", "long strip", "long-strip",
    "مانهوا", "مانها", "ويبتون", "ويب تون",
)
private val PAGED_GENRES = setOf("manga", "مانجا")
