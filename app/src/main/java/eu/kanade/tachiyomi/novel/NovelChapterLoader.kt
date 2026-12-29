package eu.kanade.tachiyomi.novel

import android.net.Uri
import com.hippo.unifile.UniFile
import dev.zacsweers.metro.Inject
import eu.kanade.domain.chapter.model.toSChapter
import eu.kanade.tachiyomi.data.download.DownloadProvider
import eu.kanade.tachiyomi.novel.plugin.NovelSource
import eu.kanade.tachiyomi.source.Source
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import mihon.data.cache.ChapterCache
import tachiyomi.domain.chapter.model.Chapter
import tachiyomi.domain.manga.model.Manga

/** The text of a chapter, with the images that were downloaded along with it by their number. */
class NovelChapterText(val html: String, val downloadedImages: Map<Int, Uri> = emptyMap())

/** Finds a chapter's text: downloaded, read recently, or from its source. */
@Inject
class NovelChapterLoader(
    private val downloadProvider: DownloadProvider,
    private val chapterCache: ChapterCache,
) {
    suspend fun load(manga: Manga, chapter: Chapter, source: Source, forceRefresh: Boolean = false): NovelChapterText {
        findDownloaded(manga, chapter, source)?.let { return it }
        if (!forceRefresh) chapterCache.getText(chapter)?.let { return NovelChapterText(it) }

        val novelSource = source as? NovelSource ?: throw NovelSourceMissingException()
        val html = novelSource.getChapterText(chapter.toSChapter())
        chapterCache.putText(chapter, html)
        return NovelChapterText(html)
    }

    private suspend fun findDownloaded(manga: Manga, chapter: Chapter, source: Source): NovelChapterText? {
        val directory = downloadProvider.findChapterDir(
            chapter.name,
            chapter.scanlator,
            chapter.url,
            manga.title,
            source,
        ) ?: return null
        return withContext(Dispatchers.IO) {
            val files = directory.listFiles().orEmpty()
            val textFile = files.find { it.name == TEXT_FILE_NAME } ?: return@withContext null
            NovelChapterText(
                html = textFile.openInputStream().use { it.readBytes().decodeToString() },
                downloadedImages = files.mapNotNull { it.asImage() }.toMap(),
            )
        }
    }

    private fun UniFile.asImage(): Pair<Int, Uri>? {
        val number = name?.substringBeforeLast('.')?.toIntOrNull() ?: return null
        return number to uri
    }

    companion object {
        /** The file in a downloaded chapter's folder that holds its text. */
        const val TEXT_FILE_NAME = "chapter.html"
    }
}

/** The plugin of the novel isn't installed any more. */
class NovelSourceMissingException : IllegalStateException()
