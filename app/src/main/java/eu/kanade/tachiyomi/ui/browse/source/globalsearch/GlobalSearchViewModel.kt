package eu.kanade.tachiyomi.ui.browse.source.globalsearch

import androidx.lifecycle.viewModelScope
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Assisted
import dev.zacsweers.metro.AssistedFactory
import dev.zacsweers.metro.AssistedInject
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metrox.viewmodel.ManualViewModelAssistedFactory
import dev.zacsweers.metrox.viewmodel.ManualViewModelAssistedFactoryKey
import eu.kanade.domain.kuro.KuroContentType
import eu.kanade.domain.kuro.KuroGenreResults
import eu.kanade.domain.kuro.hiddenMangaIdsFlow
import eu.kanade.domain.source.service.SourcePreferences
import eu.kanade.tachiyomi.core.security.KuroSecretShelfManager
import eu.kanade.tachiyomi.extension.ExtensionManager
import eu.kanade.tachiyomi.source.Source
import eu.kanade.tachiyomi.ui.kuro.KuroGenreResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.WhileSubscribed
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import tachiyomi.domain.manga.interactor.GetLibraryManga
import tachiyomi.domain.manga.interactor.GetManga
import tachiyomi.domain.manga.interactor.NetworkToLocalManga
import tachiyomi.domain.manga.model.Manga
import tachiyomi.domain.source.service.SourceManager
import kotlin.time.Duration.Companion.seconds

@AssistedInject
class GlobalSearchViewModel(
    @Assisted initialQuery: String,
    @Assisted initialExtensionFilter: String?,
    @Assisted searchedType: KuroContentType?,
    sourcePreferences: SourcePreferences,
    sourceManager: SourceManager,
    extensionManager: ExtensionManager,
    networkToLocalManga: NetworkToLocalManga,
    getManga: GetManga,
    preferences: SourcePreferences,
    kuroSecretShelfManager: KuroSecretShelfManager,
    getLibraryManga: GetLibraryManga,
) : SearchViewModel(
    initialState = State(searchQuery = initialQuery),
    sourcePreferences = sourcePreferences,
    sourceManager = sourceManager,
    extensionManager = extensionManager,
    networkToLocalManga = networkToLocalManga,
    getManga = getManga,
    preferences = preferences,
    kuroSecretShelfManager = kuroSecretShelfManager,
    getLibraryManga = getLibraryManga,
) {

    @AssistedFactory
    @ManualViewModelAssistedFactoryKey
    @ContributesIntoMap(AppScope::class)
    interface Factory : ManualViewModelAssistedFactory {
        fun create(
            initialQuery: String,
            initialExtensionFilter: String?,
            searchedType: KuroContentType?,
        ): GlobalSearchViewModel
    }

    private val _searchedType = MutableStateFlow(searchedType)

    /** The side being searched, or null for both. */
    val searchedType: StateFlow<KuroContentType?> = _searchedType.asStateFlow()

    override val sourceChoice: Any get() = state.value.sourceFilter to _searchedType.value

    /** The sources keep their order whichever answers first, so that results stay close to where they appeared. */
    override val sortComparator = { map: Map<Source, SearchItemResult> ->
        val order = map.keys.withIndex().associate { (index, source) -> source to index }
        compareBy<Source> { order[it] }
    }

    val libraryMatches: StateFlow<List<Manga>> = combine(
        getLibraryManga.subscribe(),
        kuroSecretShelfManager.hiddenMangaIdsFlow(getLibraryManga),
        state.map { it.searchQuery.orEmpty().trim() }.distinctUntilChanged(),
        _searchedType,
    ) { library, hiddenIds, query, type ->
        if (query.isEmpty()) return@combine emptyList()
        library.map { it.manga }.filter { manga ->
            manga.id !in hiddenIds &&
                (type == null || type.includes(manga.source)) &&
                (query.isPartOf(manga.title) || manga.author?.let { query.isPartOf(it) } == true)
        }
    }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5.seconds), emptyList())

    /** Titles whose every copy is already among the [libraryMatches] are left out, as they are listed there. */
    val results: StateFlow<List<KuroGenreResult>> = combine(state, libraryMatches) { current, inLibrary ->
        val query = current.searchQuery.orEmpty().trim()
        val libraryIds = inLibrary.map { it.id }.toSet()
        val pages = current.items.values.map { (it as? SearchItemResult.Success)?.result.orEmpty() }
        KuroGenreResults.merge(listOf(pages)) { it.title }
            .filterNot { copies -> copies.all { it.id in libraryIds } }
            .map { KuroGenreResult(it) }
            .sortedBy { result -> matchRank(result.mangas.first().title, query) }
    }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5.seconds), emptyList())

    init {
        extensionFilter = initialExtensionFilter
        updateState { it.copy(sourceFilter = SourceFilter.All) }
        if (initialQuery.isNotBlank() || !initialExtensionFilter.isNullOrBlank()) search()
    }

    fun setSearchedType(type: KuroContentType?) {
        _searchedType.value = type
        search()
    }

    override suspend fun getEnabledSources(): List<Source> {
        val types = _searchedType.value?.let(::listOf) ?: KuroContentType.entries
        return types
            .flatMap { getEnabledSources(it) }
            .filter { state.value.sourceFilter != SourceFilter.PinnedOnly || "${it.id}" in pinnedSources }
    }

    private fun matchRank(title: String, query: String): Int = when {
        title.equals(query, ignoreCase = true) -> 0
        title.startsWith(query, ignoreCase = true) -> 1
        query.isPartOf(title) -> 2
        else -> 3
    }

    private fun String.isPartOf(text: String) = text.contains(this, ignoreCase = true)
}
