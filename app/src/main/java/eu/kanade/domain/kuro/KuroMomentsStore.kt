package eu.kanade.domain.kuro

import androidx.compose.runtime.Immutable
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

@Immutable
@Serializable
data class KuroMoment(
    val id: String,
    val mangaId: Long,
    val mangaTitle: String,
    val chapterId: Long,
    val chapterName: String,
    val pageIndex: Int,
    val pageNumber: Int,
    val imageFileName: String,
    val note: String = "",
    val tag: String = "",
    val createdAt: Long = 0L,
) {
    /** Novels have no pages to number. */
    val isFromNovel: Boolean get() = pageNumber == 0
}

object KuroMomentTag {
    const val EPIC = "epic"
    const val FUNNY = "funny"
    const val ART = "art"
    const val EMOTIONAL = "emotional"
    const val QUOTE = "quote"

    val all = listOf(EPIC, FUNNY, ART, EMOTIONAL, QUOTE)
}

@SingleIn(AppScope::class)
class KuroMomentsStore private constructor(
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

    private val _moments = MutableStateFlow(decode(json, preference.get()))
    val moments: StateFlow<List<KuroMoment>> = _moments.asStateFlow()

    init {
        scope?.launch {
            preference.changes()
                .drop(1)
                .collect { raw -> _moments.value = decode(json, raw) }
        }
    }

    fun getAllSnapshot(): List<KuroMoment> = _moments.value

    fun add(moment: KuroMoment): KuroMoment {
        val updated = (listOf(moment) + _moments.value.filterNot { it.id == moment.id })
            .take(MAX_MOMENTS)
        saveList(updated)
        return moment
    }

    fun updateNoteAndTag(id: String, note: String, tag: String) {
        val updated = _moments.value.map { item ->
            if (item.id == id) {
                item.copy(note = note.trim(), tag = tag.trim())
            } else {
                item
            }
        }
        saveList(updated)
    }

    fun delete(id: String): KuroMoment? {
        val target = _moments.value.firstOrNull { it.id == id } ?: return null
        saveList(_moments.value.filterNot { it.id == id })
        return target
    }

    fun replaceAll(list: List<KuroMoment>) {
        saveList(list.distinctBy { it.id }.take(MAX_MOMENTS))
    }

    private fun saveList(list: List<KuroMoment>) {
        preference.set(encode(json, list))
        _moments.value = list
    }

    companion object {
        const val PREFERENCE_KEY = "kuro_moments_v1"
        private const val MAX_MOMENTS = 1000

        fun encode(json: Json, list: List<KuroMoment>): String = json.encodeToString(list)

        fun decode(json: Json, raw: String): List<KuroMoment> {
            if (raw.isBlank()) return emptyList()
            return runCatching {
                json.decodeFromString<List<KuroMoment>>(raw)
            }.getOrElse { emptyList() }
        }
    }
}
