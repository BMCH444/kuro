package eu.kanade.domain.kuro

import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import mihon.core.metro.AppCoroutineScope
import tachiyomi.core.common.preference.PreferenceStore

@Serializable
data class KuroPageBookmark(
    val mangaId: Long,
    val chapterId: Long,
    val chapterName: String,
    val pageIndex: Int,
    val createdAt: Long,
)

@SingleIn(AppScope::class)
class KuroPageBookmarkStore private constructor(
    scope: CoroutineScope?,
    preferenceStore: PreferenceStore,
    private val json: Json,
) {
    @Inject
    constructor(
        preferenceStore: PreferenceStore,
        json: Json,
        @AppCoroutineScope scope: CoroutineScope,
    ) : this(scope, preferenceStore, json)

    constructor(
        preferenceStore: PreferenceStore,
        json: Json,
    ) : this(null, preferenceStore, json)

    private val preference = preferenceStore.getString(
        key = PREFERENCE_KEY,
        defaultValue = "[]",
    )

    private val _bookmarks = MutableStateFlow(decode(json, preference.get()))
    val bookmarks: StateFlow<List<KuroPageBookmark>> = _bookmarks.asStateFlow()

    init {
        scope?.launch {
            preference.changes()
                .drop(1)
                .collect { raw -> _bookmarks.value = decode(json, raw) }
        }
    }

    fun isBookmarked(mangaId: Long, chapterId: Long, pageIndex: Int): Boolean {
        return _bookmarks.value.any {
            it.mangaId == mangaId && it.chapterId == chapterId && it.pageIndex == pageIndex
        }
    }

    /**
     * Toggles a page bookmark and returns true if the page is now bookmarked.
     */
    fun toggleBookmark(
        mangaId: Long,
        chapterId: Long,
        chapterName: String,
        pageIndex: Int,
        nowMillis: Long = System.currentTimeMillis(),
    ): Boolean {
        val current = _bookmarks.value
        val existingIndex = current.indexOfFirst {
            it.mangaId == mangaId && it.chapterId == chapterId && it.pageIndex == pageIndex
        }
        val updated = if (existingIndex >= 0) {
            current.toMutableList().apply { removeAt(existingIndex) }
        } else {
            val item = KuroPageBookmark(
                mangaId = mangaId,
                chapterId = chapterId,
                chapterName = chapterName,
                pageIndex = pageIndex,
                createdAt = nowMillis,
            )
            listOf(item) + current
        }
        save(updated)
        return existingIndex < 0
    }

    fun removeBookmark(mangaId: Long, chapterId: Long, pageIndex: Int) {
        val updated = _bookmarks.value.filterNot {
            it.mangaId == mangaId && it.chapterId == chapterId && it.pageIndex == pageIndex
        }
        save(updated)
    }

    fun getForManga(mangaId: Long): List<KuroPageBookmark> {
        return _bookmarks.value
            .filter { it.mangaId == mangaId }
            .sortedWith(compareByDescending<KuroPageBookmark> { it.createdAt }.thenBy { it.pageIndex })
    }

    fun getAllSnapshot(): List<KuroPageBookmark> = _bookmarks.value

    fun replaceAll(list: List<KuroPageBookmark>) {
        val cleaned = list.distinctBy { Triple(it.mangaId, it.chapterId, it.pageIndex) }
        save(cleaned)
    }

    private fun save(list: List<KuroPageBookmark>) {
        preference.set(encode(json, list))
        _bookmarks.value = list
    }

    companion object {
        const val PREFERENCE_KEY = "kuro_reader_page_bookmarks_v1"
        fun encode(json: Json, list: List<KuroPageBookmark>): String {
            return json.encodeToString(list)
        }

        fun decode(json: Json, raw: String): List<KuroPageBookmark> {
            if (raw.isBlank()) return emptyList()
            return runCatching {
                json.decodeFromString<List<KuroPageBookmark>>(raw)
            }.getOrElse { emptyList() }
        }
    }
}
