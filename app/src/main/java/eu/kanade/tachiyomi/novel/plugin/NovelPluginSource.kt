package eu.kanade.tachiyomi.novel.plugin

import eu.kanade.tachiyomi.source.model.FilterList
import eu.kanade.tachiyomi.source.model.MangasPage
import eu.kanade.tachiyomi.source.model.Page
import eu.kanade.tachiyomi.source.model.SChapter
import eu.kanade.tachiyomi.source.model.SManga
import eu.kanade.tachiyomi.source.model.SMangaUpdate
import eu.kanade.tachiyomi.source.online.HttpSource
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.atStartOfDayIn
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.add
import kotlinx.serialization.json.addJsonObject
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.put
import okhttp3.Headers
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger
import kotlin.time.Instant

/** A source whose chapters are text. */
interface NovelSource {
    /** The chapter as HTML. */
    suspend fun getChapterText(chapter: SChapter): String
}

class NovelPluginSource(
    val installed: InstalledNovelPlugin,
    private val createRuntime: () -> NovelPluginRuntime,
) : HttpSource(), NovelSource {

    val plugin: NovelPlugin get() = installed.plugin
    private val description: NovelPluginDescription get() = installed.description

    private val runtime by lazy(createRuntime)

    override val id = plugin.sourceId
    override val name = plugin.name
    override val baseUrl = plugin.site.trimEnd('/')

    @Deprecated("Use the language API instead", ReplaceWith("language"))
    override val lang = plugin.languageCode

    override val supportsLatest = true

    /** The first novel of each page, by listing. Some plugins answer every page with the first one. */
    private val firstNovels = ConcurrentHashMap<String, String>()

    override fun headersBuilder(): Headers.Builder = super.headersBuilder().apply {
        set("Referer", "$baseUrl/")
        description.imageHeaders.forEach { (name, value) -> set(name, value) }
    }

    override fun getFilterList(): FilterList = description.filters.toFilterList()

    override suspend fun getPopularManga(page: Int): MangasPage {
        return listNovels(page, showLatest = false, filters = getFilterList())
    }

    override suspend fun getLatestUpdates(page: Int): MangasPage {
        return listNovels(page, showLatest = true, filters = getFilterList())
    }

    override suspend fun getSearchManga(page: Int, query: String, filters: FilterList): MangasPage {
        if (query.isBlank()) return listNovels(page, showLatest = false, filters = filters)

        val args = buildJsonArray {
            add(query)
            add(page)
        }
        return runtime.call("searchNovels", args).toMangasPage(page, listing = "search:$query")
    }

    private suspend fun listNovels(page: Int, showLatest: Boolean, filters: FilterList): MangasPage {
        val filterValues = filters.toPluginValues()
        val args = buildJsonArray {
            add(page)
            addJsonObject {
                put("showLatestNovels", showLatest)
                if (filterValues.isNotEmpty()) put("filters", filterValues)
            }
        }
        return runtime.call("popularNovels", args).toMangasPage(page, listing = "$showLatest:$filterValues")
    }

    private fun JsonElement.toMangasPage(page: Int, listing: String): MangasPage {
        val novels = objects().mapNotNull { novel ->
            val path = novel.text("path") ?: return@mapNotNull null
            SManga.create().apply {
                url = path
                title = novel.text("name")?.trim() ?: path
                thumbnail_url = novel.coverUrl()
            }
        }
        val first = novels.firstOrNull()?.url ?: return MangasPage(emptyList(), hasNextPage = false)
        firstNovels["$listing#$page"] = first
        val isRepeated = page > 1 && firstNovels["$listing#${page - 1}"] == first
        return MangasPage(if (isRepeated) emptyList() else novels, hasNextPage = !isRepeated)
    }

    override suspend fun getMangaUpdate(
        manga: SManga,
        chapters: List<SChapter>,
        fetchDetails: Boolean,
        fetchChapters: Boolean,
    ): SMangaUpdate {
        val novel = runtime.call("parseNovel", buildJsonArray { add(manga.url) }) as? JsonObject
            ?: throw NovelPluginException("$name has no such novel")
        val details = novel.toSManga(manga)
        if (!fetchChapters) return SMangaUpdate(details, chapters)

        val listed = novel["chapters"].objects().toSChapters()
        val pageCount = (novel["totalPages"] as? JsonPrimitive)?.intOrNull ?: 0
        if (!description.hasPages || pageCount == 0) return SMangaUpdate(details, listed.toAppOrder())

        val growingChapters = readChapterPages(manga.url, pageCount, listed, known = chapters.asReversed())
        return SMangaUpdate(details, growingChapters.map { it.toAppOrder() })
    }

    /** Plugins list the oldest chapter first, the app the newest. */
    private fun List<SChapter>.toAppOrder(): List<SChapter> = distinctBy { it.url }.asReversed()

    /**
     * Long novels spread their chapters over dozens of pages, so what is read so far is given after every few. The
     * [known] chapters are reused for the pages that are full already, as long as the first page still starts with
     * them.
     */
    private fun readChapterPages(
        novelPath: String,
        pageCount: Int,
        listed: List<SChapter>,
        known: List<SChapter>,
    ): Flow<List<SChapter>> = flow {
        val firstPage = listed.ifEmpty { fetchChapterPage(runtime, novelPath, page = 1) }
        val startsWithKnown = firstPage.isNotEmpty() &&
            known.take(firstPage.size).map { it.url } == firstPage.map { it.url }
        val fullPages = if (startsWithKnown) (known.size / firstPage.size).coerceAtMost(pageCount) else 0
        var chapters = if (fullPages > 0) known.take(fullPages * firstPage.size) else firstPage
        emit(chapters)

        val missingPages = (maxOf(fullPages, 1) + 1..pageCount).toList()
        val extraWorkers = missingPages.drop(1).take(PARALLEL_PAGES - 1).map { createRuntime() }
        try {
            missingPages.chunked(PAGES_PER_VALUE).forEach { pages ->
                chapters = chapters + fetchInParallel(extraWorkers + runtime, novelPath, pages)
                emit(chapters)
            }
        } finally {
            extraWorkers.forEach { it.closeSoon() }
        }
    }

    private suspend fun fetchInParallel(
        workers: List<NovelPluginRuntime>,
        novelPath: String,
        pages: List<Int>,
    ): List<SChapter> {
        val nextIndex = AtomicInteger()
        val fetched = ConcurrentHashMap<Int, List<SChapter>>()
        coroutineScope {
            workers.map { worker ->
                async {
                    while (true) {
                        val page = pages.getOrNull(nextIndex.getAndIncrement()) ?: break
                        fetched[page] = fetchChapterPage(worker, novelPath, page)
                    }
                }
            }.awaitAll()
        }
        return pages.flatMap { fetched.getValue(it) }
    }

    private suspend fun fetchChapterPage(worker: NovelPluginRuntime, novelPath: String, page: Int): List<SChapter> {
        val args = buildJsonArray {
            add(novelPath)
            add(page.toString())
        }
        return (worker.call("parsePage", args) as? JsonObject)?.get("chapters").objects().toSChapters()
    }

    private fun JsonObject.toSManga(current: SManga): SManga = SManga.create().also { manga ->
        manga.url = current.url
        // The page itself sometimes has no title the plugin finds, while the listing had one
        manga.title = text("name")?.trim()?.takeIf { it != UNTITLED } ?: current.title
        manga.thumbnail_url = coverUrl() ?: current.thumbnail_url
        manga.author = text("author")
        manga.artist = text("artist")
        manga.description = text("summary")?.trim()
        manga.genres = text("genres").orEmpty()
            .split(',')
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinct()
        manga.status = when (text("status")) {
            "Ongoing" -> SManga.ONGOING
            "Completed" -> SManga.COMPLETED
            "Licensed" -> SManga.LICENSED
            "Publishing Finished" -> SManga.PUBLISHING_FINISHED
            "Cancelled" -> SManga.CANCELLED
            "On Hiatus" -> SManga.ON_HIATUS
            else -> SManga.UNKNOWN
        }
        manga.initialized = true
    }

    private fun List<JsonObject>.toSChapters(): List<SChapter> = mapNotNull { chapter ->
        val path = chapter.text("path") ?: return@mapNotNull null
        SChapter.create().apply {
            url = path
            name = chapter.text("name")?.trim() ?: path
            date_upload = parseReleaseTime(chapter.text("releaseTime"))
            number = (chapter["chapterNumber"] as? JsonPrimitive)?.contentOrNull ?: "nan"
            scanlators = when (val value = chapter["scanlator"]) {
                is JsonArray -> value.mapNotNull { (it as? JsonPrimitive)?.contentOrNull }
                is JsonPrimitive -> listOfNotNull(value.contentOrNull)
                else -> emptyList()
            }
        }
    }

    override suspend fun getChapterText(chapter: SChapter): String {
        val text = runtime.call("parseChapter", buildJsonArray { add(chapter.url) })
        return (text as? JsonPrimitive)?.contentOrNull.orEmpty()
    }

    override suspend fun getPageList(chapter: SChapter): List<Page> = throw UnsupportedOperationException()

    override fun getMangaUrl(manga: SManga): String = resolve(description.novelUrl, manga.url)

    override fun getChapterUrl(chapter: SChapter): String = resolve(description.chapterUrl, chapter.url)

    private fun resolve(template: String?, path: String): String {
        return template?.replace(PATH_PLACEHOLDER, path)
            ?: "$baseUrl/".toHttpUrlOrNull()?.resolve(path)?.toString()
            ?: baseUrl
    }

    private fun JsonObject.coverUrl(): String? = text("cover")?.let { cover ->
        "$baseUrl/".toHttpUrlOrNull()?.resolve(cover)?.toString() ?: cover
    }

    suspend fun close() = runtime.close()

    private companion object {
        const val PATH_PLACEHOLDER = "KURO_PATH"
        const val UNTITLED = "Untitled"
        const val PARALLEL_PAGES = 4

        /** Few enough for the first ones to show at once, enough not to save thousands of chapters over and over. */
        const val PAGES_PER_VALUE = 20
    }
}

private fun JsonElement?.objects(): List<JsonObject> = (this as? JsonArray).orEmpty().filterIsInstance<JsonObject>()

private fun JsonObject.text(name: String): String? {
    return (get(name) as? JsonPrimitive)?.contentOrNull?.takeIf { it.isNotBlank() }
}

/** Plugins give a date, a date with a time, or whatever the site wrote, which is left out. */
internal fun parseReleaseTime(value: String?): Long {
    if (value == null) return 0L
    Instant.parseOrNull(value)?.let { return it.toEpochMilliseconds() }
    val date = LocalDate.Formats.ISO.parseOrNull(value.take(ISO_DATE_LENGTH)) ?: return 0L
    return date.atStartOfDayIn(TimeZone.currentSystemDefault()).toEpochMilliseconds()
}

private const val ISO_DATE_LENGTH = 10
