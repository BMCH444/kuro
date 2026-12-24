package eu.kanade.domain.kuro

import tachiyomi.domain.chapter.model.Chapter
import tachiyomi.domain.chapter.service.ChapterRecognition

/** How many chapters a title has, counting one once when several groups translated it. */
fun countKuroChapters(mangaTitle: String, chapters: List<Chapter>): Int {
    val (numbered, unnumbered) = ChapterRecognition.parseChapterNumbers(mangaTitle, chapters)
        .partition { it.chapter != null }
    // Chapters may start over with each season, but a volume only some of them name says nothing
    val startsOver = numbered.all { it.volume != null }
    return numbered.distinctBy { if (startsOver) it else it.chapter }.size + unnumbered.size
}
