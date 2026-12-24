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
import kotlinx.serialization.json.Json
import mihon.core.metro.AppCoroutineScope
import tachiyomi.core.common.preference.PreferenceStore

@SingleIn(AppScope::class)
class KuroUpNextQueueStore private constructor(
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

    private val _queueIds = MutableStateFlow(decode(json, preference.get()))
    val queueIds: StateFlow<List<Long>> = _queueIds.asStateFlow()

    init {
        scope?.launch {
            preference.changes()
                .drop(1)
                .collect { raw -> _queueIds.value = decode(json, raw) }
        }
    }

    fun contains(mangaId: Long): Boolean = mangaId in _queueIds.value

    fun add(mangaId: Long): Boolean {
        val current = _queueIds.value
        if (mangaId in current) return false
        save(current + mangaId)
        return true
    }

    fun addAll(mangaIds: Collection<Long>): Int {
        val current = _queueIds.value
        val existing = current.toHashSet()
        val toAdd = mangaIds.filter { it !in existing }.distinct()
        if (toAdd.isEmpty()) return 0
        save(current + toAdd)
        return toAdd.size
    }

    fun remove(mangaId: Long): Boolean {
        val current = _queueIds.value
        if (mangaId !in current) return false
        save(current.filterNot { it == mangaId })
        return true
    }

    fun toggle(mangaId: Long): Boolean {
        return if (contains(mangaId)) {
            remove(mangaId)
            false
        } else {
            add(mangaId)
            true
        }
    }

    fun moveUp(mangaId: Long) {
        val list = _queueIds.value.toMutableList()
        val idx = list.indexOf(mangaId)
        if (idx > 0) {
            list.removeAt(idx)
            list.add(idx - 1, mangaId)
            save(list)
        }
    }

    fun moveDown(mangaId: Long) {
        val list = _queueIds.value.toMutableList()
        val idx = list.indexOf(mangaId)
        if (idx >= 0 && idx < list.lastIndex) {
            list.removeAt(idx)
            list.add(idx + 1, mangaId)
            save(list)
        }
    }

    fun clear() {
        save(emptyList())
    }

    fun nextAfter(currentMangaId: Long?): Long? {
        return _queueIds.value.firstOrNull { it != currentMangaId }
    }

    fun getAllSnapshot(): List<Long> = _queueIds.value

    fun replaceAll(ids: List<Long>) {
        save(ids)
    }

    private fun save(ids: List<Long>) {
        val distinct = ids.distinct()
        preference.set(encode(json, distinct))
        _queueIds.value = distinct
    }

    companion object {
        const val PREFERENCE_KEY = "kuro_up_next_queue_v1"
        fun encode(json: Json, ids: List<Long>): String = json.encodeToString(ids)

        fun decode(json: Json, raw: String): List<Long> {
            if (raw.isBlank()) return emptyList()
            return runCatching {
                json.decodeFromString<List<Long>>(raw).distinct()
            }.getOrElse { emptyList() }
        }
    }
}
