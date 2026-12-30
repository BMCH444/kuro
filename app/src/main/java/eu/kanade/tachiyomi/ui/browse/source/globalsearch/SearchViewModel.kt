package eu.kanade.tachiyomi.ui.browse.source.globalsearch

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.produceState
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import eu.kanade.domain.kuro.KuroContentType
import eu.kanade.domain.kuro.KuroSourcePriorityEngine
import eu.kanade.domain.kuro.currentHiddenMangaIds
import eu.kanade.domain.kuro.hiddenMangaIdsFlow
import eu.kanade.domain.source.service.SourcePreferences
import eu.kanade.tachiyomi.core.security.KuroSecretShelfManager
import eu.kanade.tachiyomi.extension.ExtensionManager
import eu.kanade.tachiyomi.source.Source
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import mihon.domain.manga.model.toDomainManga
import tachiyomi.core.common.preference.toggle
import tachiyomi.domain.manga.interactor.GetLibraryManga
import tachiyomi.domain.manga.interactor.GetManga
import tachiyomi.domain.manga.interactor.NetworkToLocalManga
import tachiyomi.domain.manga.model.Manga
import tachiyomi.domain.source.model.legacyLang
import tachiyomi.domain.source.service.SourceManager
import tachiyomi.source.local.isLocal

abstract class SearchViewModel(
    initialState: State = State(),
    sourcePreferences: SourcePreferences,
    private val sourceManager: SourceManager,
    private val extensionManager: ExtensionManager,
    private val networkToLocalManga: NetworkToLocalManga,
    private val getManga: GetManga,
    private val preferences: SourcePreferences,
    private val kuroSecretShelfManager: KuroSecretShelfManager,
    private val getLibraryManga: GetLibraryManga,
) : ViewModel() {

    private val hiddenIdsFlow = kuroSecretShelfManager.hiddenMangaIdsFlow(getLibraryManga)
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptySet())

    val state: StateFlow<State>
        field = MutableStateFlow<State>(initialState)

    // Subclasses can't touch the backing field (Kotlin forbids a visibility modifier on one),
    // so state writes from them go through here.
    protected fun updateState(function: (State) -> State) {
        state.update(function)
    }

    private val coroutineDispatcher = Dispatchers.IO.limitedParallelism(5)
    private var searchJob: Job? = null

    private val enabledLanguages get() = preferences.enabledLanguages.get()
    private val disabledSources get() = preferences.disabledSources.get()
    protected val pinnedSources get() = preferences.pinnedSources.get()

    private var lastQuery: String? = null
    private var lastSourceChoice: Any? = null

    protected var extensionFilter: String? = null

    protected open val contentType: KuroContentType = KuroContentType.COMICS

    /** What decides which sources are asked, so that the same search only runs again when it changes. */
    protected open val sourceChoice: Any get() = state.value.sourceFilter

    open val sortComparator = { map: Map<Source, SearchItemResult> ->
        val primaryId = preferences.primarySourceId(contentType).get().takeIf { it >= 0L }
        val customOrder = preferences.sourcePriorityOrder(contentType).get()
        val currentPinned = pinnedSources
        compareBy<Source>(
            { (map[it] as? SearchItemResult.Success)?.isEmpty ?: true },
            { KuroSourcePriorityEngine.rankKey(it.id, primaryId, customOrder, currentPinned).first },
            { KuroSourcePriorityEngine.rankKey(it.id, primaryId, customOrder, currentPinned).second },
            { "${it.name.lowercase()} (${it.legacyLang})" },
        )
    }

    init {
        viewModelScope.launch {
            preferences.globalSearchFilterState.changes().collectLatest { onlyShowHasResults ->
                state.update { it.copy(onlyShowHasResults = onlyShowHasResults) }
            }
        }
    }

    @Composable
    fun getManga(initialManga: Manga): androidx.compose.runtime.State<Manga> {
        return produceState(initialValue = initialManga, initialManga.id, initialManga.url, initialManga.source) {
            combine(
                getManga.subscribe(initialManga.url, initialManga.source).filterNotNull(),
                hiddenIdsFlow,
            ) { manga, hiddenIds ->
                if (manga.id in hiddenIds) manga.copy(favoriteAt = null) else manga
            }
                .collectLatest { manga ->
                    value = manga
                }
        }
    }

    open suspend fun getEnabledSources(): List<Source> = getEnabledSources(contentType)

    protected suspend fun getEnabledSources(contentType: KuroContentType): List<Source> {
        val sources = sourceManager.getAll()
            .filter {
                contentType.wants(it.id, it.legacyLang, enabledLanguages) ||
                    (it.isLocal() && contentType.includes(it.id))
            }
            .filter { "${it.id}" !in disabledSources }
        return KuroSourcePriorityEngine.sortByPriority(
            items = sources,
            idSelector = { it.id },
            nameSelector = { "${it.name} (${it.legacyLang})" },
            primarySourceId = preferences.primarySourceId(contentType).get().takeIf { it >= 0L },
            customOrder = preferences.sourcePriorityOrder(contentType).get(),
            pinnedIds = pinnedSources,
        )
    }

    private suspend fun getSelectedSources(): List<Source> {
        val enabledSources = getEnabledSources()

        val filter = extensionFilter
        if (filter.isNullOrEmpty()) {
            return enabledSources
        }

        return extensionManager.getLoadedExtensions()
            .filter { it.pkgName == filter }
            .flatMap { it.sources }
            .filter { it in enabledSources }
    }

    fun updateSearchQuery(query: String?) {
        state.update { it.copy(searchQuery = query) }
    }

    fun setSourceFilter(filter: SourceFilter) {
        state.update { it.copy(sourceFilter = filter) }
        search()
    }

    fun toggleFilterResults() {
        preferences.globalSearchFilterState.toggle()
    }

    fun search() {
        val query = state.value.searchQuery
        val chosenSources = sourceChoice

        if (query.isNullOrBlank()) return

        val sameQuery = this.lastQuery == query
        if (sameQuery && this.lastSourceChoice == chosenSources) return

        this.lastQuery = query
        this.lastSourceChoice = chosenSources

        searchJob?.cancel()

        searchJob = viewModelScope.launch(Dispatchers.IO) {
            val sources = getSelectedSources()

            // Reuse previous results if possible
            if (sameQuery) {
                val existingResults = state.value.items
                updateItems(
                    sources
                        .associateWith { existingResults[it] ?: SearchItemResult.Loading },
                )
            } else {
                updateItems(
                    sources
                        .associateWith { SearchItemResult.Loading },
                )
            }

            sources.map { source ->
                async {
                    if (state.value.items[source] !is SearchItemResult.Loading) {
                        return@async
                    }

                    try {
                        val page = withContext(coroutineDispatcher) {
                            source.getSearchManga(1, query, source.getFilterList())
                        }

                        val persisted = page.mangas
                            .map { it.toDomainManga(source.id) }
                            .distinctBy { it.url }
                            .let { networkToLocalManga(it) }
                        val hiddenIds = kuroSecretShelfManager.currentHiddenMangaIds(getLibraryManga)
                        val titles = if (hiddenIds.isEmpty()) {
                            persisted
                        } else {
                            persisted.map { if (it.id in hiddenIds) it.copy(favoriteAt = null) else it }
                        }

                        if (isActive) {
                            updateItem(source, SearchItemResult.Success(titles))
                        }
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        if (isActive) {
                            updateItem(source, SearchItemResult.Error(e))
                        }
                    }
                }
            }
                .awaitAll()
        }
    }

    private fun updateItems(items: Map<Source, SearchItemResult>) {
        state.update {
            it.copy(
                items = items.sorted(),
            )
        }
    }

    private fun updateItem(source: Source, result: SearchItemResult) {
        state.update { currentState ->
            val key = currentState.items.keys.find { it.id == source.id } ?: return@update currentState
            val newItems = currentState.items + (key to result)
            currentState.copy(
                items = newItems.sorted(),
            )
        }
    }

    private fun Map<Source, SearchItemResult>.sorted(): Map<Source, SearchItemResult> {
        return toList()
            .sortedWith(compareBy(sortComparator(this)) { it.first })
            .toMap()
    }

    fun setMigrateDialog(currentId: Long, target: Manga) {
        viewModelScope.launch(Dispatchers.IO) {
            val current = getManga.await(currentId) ?: return@launch
            state.update { it.copy(dialog = Dialog.Migrate(target, current)) }
        }
    }

    fun clearDialog() {
        state.update { it.copy(dialog = null) }
    }

    @Immutable
    data class State(
        val from: Manga? = null,
        val searchQuery: String? = null,
        val sourceFilter: SourceFilter = SourceFilter.PinnedOnly,
        val onlyShowHasResults: Boolean = false,
        val items: Map<Source, SearchItemResult> = mapOf(),
        val dialog: Dialog? = null,
    ) {
        val progress: Int = items.count { it.value !is SearchItemResult.Loading }
        val total: Int = items.size
        val filteredItems = items.filter { (_, result) -> result.isVisible(onlyShowHasResults) }
    }

    sealed interface Dialog {
        data class Migrate(val target: Manga, val current: Manga) : Dialog
    }
}

enum class SourceFilter {
    All,
    PinnedOnly,
}

sealed interface SearchItemResult {
    data object Loading : SearchItemResult

    data class Error(
        val throwable: Throwable,
    ) : SearchItemResult

    data class Success(
        val result: List<Manga>,
    ) : SearchItemResult {
        val isEmpty: Boolean
            get() = result.isEmpty()
    }

    fun isVisible(onlyShowHasResults: Boolean): Boolean {
        return !onlyShowHasResults || (this is Success && !this.isEmpty)
    }
}
