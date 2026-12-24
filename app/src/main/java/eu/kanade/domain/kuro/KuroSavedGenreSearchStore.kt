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
data class KuroSavedGenreSearch(
    val id: String,
    val name: String,
    val searchQuery: String = "",
    val includedGenres: List<String> = emptyList(),
    val excludedGenres: List<String> = emptyList(),
    val customGenres: List<String> = emptyList(),
    val statusFilterName: String = KuroGenreStatusFilter.ANY.name,
    val orderName: String = KuroGenreOrder.SOURCE_DEFAULT.name,
    val minChapters: Int = 0,
    val pinnedOnly: Boolean = false,
    val createdAt: Long = 0L,
)

@SingleIn(AppScope::class)
class KuroSavedGenreSearchStore private constructor(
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
        key = "kuro_saved_genre_searches_v1",
        defaultValue = "[]",
    )

    private val _savedSearches = MutableStateFlow(decode(json, preference.get()))
    val savedSearches: StateFlow<List<KuroSavedGenreSearch>> = _savedSearches.asStateFlow()

    init {
        scope?.launch {
            preference.changes()
                .drop(1)
                .collect { raw -> _savedSearches.value = decode(json, raw) }
        }
    }

    fun save(
        name: String,
        searchQuery: String,
        includedGenres: Collection<String>,
        excludedGenres: Collection<String>,
        customGenres: Collection<String>,
        statusFilterName: String,
        pinnedOnly: Boolean,
        orderName: String = KuroGenreOrder.SOURCE_DEFAULT.name,
        minChapters: Int = 0,
        nowMillis: Long = System.currentTimeMillis(),
    ): KuroSavedGenreSearch? {
        val cleanName = name.trim()
        if (cleanName.isEmpty()) return null
        val entry = KuroSavedGenreSearch(
            id = "genre_${nowMillis}_${cleanName.hashCode()}",
            name = cleanName,
            searchQuery = searchQuery.trim(),
            includedGenres = includedGenres.toList(),
            excludedGenres = excludedGenres.toList(),
            customGenres = customGenres.toList(),
            statusFilterName = statusFilterName,
            orderName = orderName,
            minChapters = minChapters,
            pinnedOnly = pinnedOnly,
            createdAt = nowMillis,
        )
        val updated = (listOf(entry) + _savedSearches.value.filterNot { it.name.equals(cleanName, ignoreCase = true) })
            .take(MAX_SAVED_SEARCHES)
        saveList(updated)
        return entry
    }

    fun delete(id: String) {
        saveList(_savedSearches.value.filterNot { it.id == id })
    }

    fun getAllSnapshot(): List<KuroSavedGenreSearch> = _savedSearches.value

    fun replaceAll(list: List<KuroSavedGenreSearch>) {
        saveList(list.distinctBy { it.id }.take(MAX_SAVED_SEARCHES))
    }

    private fun saveList(list: List<KuroSavedGenreSearch>) {
        preference.set(encode(json, list))
        _savedSearches.value = list
    }

    companion object {
        private const val MAX_SAVED_SEARCHES = 24

        fun encode(json: Json, list: List<KuroSavedGenreSearch>): String = json.encodeToString(list)

        fun decode(json: Json, raw: String): List<KuroSavedGenreSearch> {
            if (raw.isBlank()) return emptyList()
            return runCatching {
                json.decodeFromString<List<KuroSavedGenreSearch>>(raw)
            }.getOrElse { emptyList() }
        }
    }
}
