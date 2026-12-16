package eu.kanade.tachiyomi.ui.kuro

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Assisted
import dev.zacsweers.metro.AssistedFactory
import dev.zacsweers.metro.AssistedInject
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metrox.viewmodel.ManualViewModelAssistedFactory
import dev.zacsweers.metrox.viewmodel.ManualViewModelAssistedFactoryKey
import eu.kanade.domain.kuro.KuroCrossSourceGenreMatcher
import eu.kanade.domain.kuro.KuroGenreChipState
import eu.kanade.domain.kuro.KuroGenreStatusFilter
import eu.kanade.domain.kuro.KuroSavedGenreSearch
import eu.kanade.domain.kuro.KuroSavedGenreSearchStore
import eu.kanade.domain.kuro.KuroSourcePriorityEngine
import eu.kanade.domain.kuro.currentHiddenMangaIds
import eu.kanade.domain.source.service.SourcePreferences
import eu.kanade.tachiyomi.core.security.KuroSecretShelfManager
import eu.kanade.tachiyomi.source.Source
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import mihon.domain.manga.model.toDomainManga
import tachiyomi.domain.manga.interactor.GetLibraryManga
import tachiyomi.domain.manga.interactor.NetworkToLocalManga
import tachiyomi.domain.manga.model.Manga
import tachiyomi.domain.source.model.StubSource
import tachiyomi.domain.source.model.legacyLang
import tachiyomi.domain.source.service.SourceManager
import tachiyomi.source.local.isLocal

@AssistedInject
class KuroGenreExploreViewModel(
    @Assisted initialGenre: String?,
    private val sourcePreferences: SourcePreferences,
    private val sourceManager: SourceManager,
    private val networkToLocalManga: NetworkToLocalManga,
    private val savedGenreSearchStore: KuroSavedGenreSearchStore,
    private val kuroSecretShelfManager: KuroSecretShelfManager,
    private val getLibraryManga: GetLibraryManga,
) : ViewModel() {

    @AssistedFactory
    @ManualViewModelAssistedFactoryKey
    @ContributesIntoMap(AppScope::class)
    interface Factory : ManualViewModelAssistedFactory {
        fun create(initialGenre: String?): KuroGenreExploreViewModel
    }

    private val searchDispatcher = Dispatchers.IO.limitedParallelism(5)
    private var activeSearchJob: Job? = null

    private val _state = MutableStateFlow(createInitialState(initialGenre))
    val state: StateFlow<KuroGenreExploreState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            savedGenreSearchStore.savedSearches.collect { list ->
                _state.update { it.copy(savedSearches = list) }
            }
        }
        if (!initialGenre.isNullOrBlank()) {
            executeSearch()
        }
    }

    private fun createInitialState(initialGenre: String?): KuroGenreExploreState {
        val raw = initialGenre?.trim().orEmpty()
        if (raw.isEmpty()) return KuroGenreExploreState()
        val canonicalId = KuroCrossSourceGenreMatcher.resolveCanonicalId(raw)
        return if (canonicalId != null) {
            KuroGenreExploreState(includedGenres = setOf(canonicalId))
        } else {
            KuroGenreExploreState(
                customGenres = listOf(raw),
                includedGenres = setOf(raw),
            )
        }
    }

    fun updateSearchQuery(query: String) {
        _state.update { it.copy(searchQuery = query) }
    }

    fun toggleGenre(genreIdOrTag: String) {
        _state.update { current ->
            val currentChip = when (genreIdOrTag) {
                in current.includedGenres -> KuroGenreChipState.INCLUDE
                in current.excludedGenres -> KuroGenreChipState.EXCLUDE
                else -> KuroGenreChipState.OFF
            }
            when (currentChip) {
                KuroGenreChipState.OFF -> current.copy(
                    includedGenres = current.includedGenres + genreIdOrTag,
                    excludedGenres = current.excludedGenres - genreIdOrTag,
                )
                KuroGenreChipState.INCLUDE -> current.copy(
                    includedGenres = current.includedGenres - genreIdOrTag,
                    excludedGenres = current.excludedGenres + genreIdOrTag,
                )
                KuroGenreChipState.EXCLUDE -> current.copy(
                    includedGenres = current.includedGenres - genreIdOrTag,
                    excludedGenres = current.excludedGenres - genreIdOrTag,
                )
            }
        }
    }

    fun addCustomGenre(rawTag: String) {
        val clean = rawTag.trim()
        if (clean.isEmpty()) return
        val canonicalId = KuroCrossSourceGenreMatcher.resolveCanonicalId(clean)
        _state.update { current ->
            if (canonicalId != null) {
                current.copy(
                    includedGenres = current.includedGenres + canonicalId,
                    excludedGenres = current.excludedGenres - canonicalId,
                    searchQuery = "",
                )
            } else {
                val updatedCustom = if (current.customGenres.any { it.equals(clean, ignoreCase = true) }) {
                    current.customGenres
                } else {
                    current.customGenres + clean
                }
                val matchingKey = updatedCustom.first { it.equals(clean, ignoreCase = true) }
                current.copy(
                    customGenres = updatedCustom,
                    includedGenres = current.includedGenres + matchingKey,
                    excludedGenres = current.excludedGenres - matchingKey,
                    searchQuery = "",
                )
            }
        }
    }

    fun setStatusFilter(status: KuroGenreStatusFilter) {
        _state.update { it.copy(statusFilter = status) }
    }

    fun togglePinnedOnly() {
        _state.update { it.copy(pinnedOnly = !it.pinnedOnly) }
    }

    fun toggleViewMode() {
        _state.update { it.copy(unifiedGridMode = !it.unifiedGridMode) }
    }

    fun saveCurrentSearch(name: String): Boolean {
        val snapshot = _state.value
        return savedGenreSearchStore.save(
            name = name,
            searchQuery = snapshot.searchQuery,
            includedGenres = snapshot.includedGenres,
            excludedGenres = snapshot.excludedGenres,
            customGenres = snapshot.customGenres,
            statusFilterName = snapshot.statusFilter.name,
            pinnedOnly = snapshot.pinnedOnly,
        ) != null
    }

    fun applySavedSearch(saved: KuroSavedGenreSearch) {
        val resolvedStatus = runCatching {
            KuroGenreStatusFilter.valueOf(saved.statusFilterName)
        }.getOrDefault(KuroGenreStatusFilter.ANY)
        _state.update { current ->
            current.copy(
                searchQuery = saved.searchQuery,
                customGenres = saved.customGenres,
                includedGenres = saved.includedGenres.toSet(),
                excludedGenres = saved.excludedGenres.toSet(),
                statusFilter = resolvedStatus,
                pinnedOnly = saved.pinnedOnly,
            )
        }
        executeSearch()
    }

    fun deleteSavedSearch(id: String) {
        savedGenreSearchStore.delete(id)
    }

    fun clearAll() {
        activeSearchJob?.cancel()
        _state.update { current ->
            current.copy(
                searchQuery = "",
                includedGenres = emptySet(),
                excludedGenres = emptySet(),
                statusFilter = KuroGenreStatusFilter.ANY,
                isSearching = false,
                hasSearched = false,
                entries = emptyList(),
            )
        }
    }

    fun executeSearch() {
        val snapshot = _state.value
        val hasGenreOrStatus = snapshot.includedGenres.isNotEmpty() ||
            snapshot.excludedGenres.isNotEmpty() ||
            snapshot.statusFilter != KuroGenreStatusFilter.ANY
        val textQuery = snapshot.searchQuery.trim()
        if (!hasGenreOrStatus && textQuery.isEmpty()) return

        activeSearchJob?.cancel()
        activeSearchJob = viewModelScope.launch(Dispatchers.IO) {
            val enabledLanguages = sourcePreferences.enabledLanguages.get()
            val disabledSources = sourcePreferences.disabledSources.get()
            val pinnedSources = sourcePreferences.pinnedSources.get()
            val primaryId = sourcePreferences.kuroPrimaryBrowseSourceId.get().takeIf { it >= 0L }
            val priorityOrder = sourcePreferences.kuroSourcePriorityOrder.get()

            val targetSources = KuroSourcePriorityEngine.sortByPriority(
                items = sourceManager.getAll()
                    .filter { src ->
                        !src.isLocal() &&
                            src !is StubSource &&
                            src.legacyLang in enabledLanguages &&
                            "${src.id}" !in disabledSources &&
                            (!snapshot.pinnedOnly || "${src.id}" in pinnedSources)
                    },
                idSelector = { it.id },
                nameSelector = { it.name },
                primarySourceId = primaryId,
                customOrder = priorityOrder,
                pinnedIds = pinnedSources,
            )

            if (targetSources.isEmpty()) {
                _state.update {
                    it.copy(
                        isSearching = false,
                        hasSearched = true,
                        entries = emptyList(),
                    )
                }
                return@launch
            }

            val initialEntries = targetSources.map { src ->
                KuroGenreSourceEntry(
                    source = src,
                    isPinned = "${src.id}" in pinnedSources,
                    status = KuroGenreSourceStatus.Loading,
                )
            }
            _state.update {
                it.copy(
                    isSearching = true,
                    hasSearched = true,
                    entries = initialEntries,
                )
            }

            targetSources.map { source ->
                async {
                    val outcome = querySource(
                        source = source,
                        textQuery = textQuery,
                        includedGenres = snapshot.includedGenres,
                        excludedGenres = snapshot.excludedGenres,
                        statusFilter = snapshot.statusFilter,
                    )
                    if (isActive) {
                        updateEntry(
                            sourceId = source.id,
                            status = outcome,
                            pinnedSources = pinnedSources,
                            primarySourceId = primaryId,
                            priorityOrder = priorityOrder,
                        )
                    }
                }
            }.awaitAll()

            if (isActive) {
                _state.update { it.copy(isSearching = false) }
            }
        }
    }

    private suspend fun querySource(
        source: Source,
        textQuery: String,
        includedGenres: Set<String>,
        excludedGenres: Set<String>,
        statusFilter: KuroGenreStatusFilter,
    ): KuroGenreSourceStatus {
        val filters = runCatching { source.getFilterList() }.getOrNull()
            ?: return KuroGenreSourceStatus.Unsupported
        val matchResult = KuroCrossSourceGenreMatcher.applyGenresToFilterList(
            filters = filters,
            includedGenres = includedGenres,
            excludedGenres = excludedGenres,
            statusFilter = statusFilter,
        )

        if (!matchResult.hasNativeMatch && textQuery.isEmpty()) {
            return KuroGenreSourceStatus.Unsupported
        }

        return try {
            val page = withTimeoutOrNull(12_000L) {
                withContext(searchDispatcher) {
                    source.getSearchManga(1, textQuery, filters)
                }
            } ?: return KuroGenreSourceStatus.Error(isTimeout = true)

            val persisted = page.mangas
                .map { it.toDomainManga(source.id) }
                .distinctBy { it.url }
                .let { list ->
                    if (list.isEmpty()) emptyList() else networkToLocalManga(list)
                }
            val hiddenIds = kuroSecretShelfManager.currentHiddenMangaIds(getLibraryManga)
            val masked = if (hiddenIds.isEmpty()) {
                persisted
            } else {
                persisted.map { if (it.id in hiddenIds) it.copy(favoriteAt = null) else it }
            }

            if (masked.isEmpty()) {
                KuroGenreSourceStatus.Empty(matchResult.displayMatchedLabels)
            } else {
                KuroGenreSourceStatus.Success(
                    mangas = masked,
                    matchedLabels = matchResult.displayMatchedLabels,
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            KuroGenreSourceStatus.Error(message = e.message)
        }
    }

    private fun updateEntry(
        sourceId: Long,
        status: KuroGenreSourceStatus,
        pinnedSources: Set<String>,
        primarySourceId: Long?,
        priorityOrder: List<Long>,
    ) {
        _state.update { current ->
            val updated = current.entries.map { entry ->
                if (entry.source.id == sourceId) entry.copy(status = status) else entry
            }.sortedWith(
                compareBy<KuroGenreSourceEntry>(
                    { it.status.sortBucket() },
                    { entry ->
                        KuroSourcePriorityEngine.rankKey(
                            entry.source.id,
                            primarySourceId,
                            priorityOrder,
                            pinnedSources,
                        ).first
                    },
                    { entry ->
                        KuroSourcePriorityEngine.rankKey(
                            entry.source.id,
                            primarySourceId,
                            priorityOrder,
                            pinnedSources,
                        ).second
                    },
                    { it.source.name.lowercase() },
                ),
            )
            current.copy(entries = updated)
        }
    }
}

sealed interface KuroGenreSourceStatus {
    data object Loading : KuroGenreSourceStatus
    data object Unsupported : KuroGenreSourceStatus
    data class Empty(val matchedLabels: List<String>) : KuroGenreSourceStatus
    data class Error(
        val message: String? = null,
        val isTimeout: Boolean = false,
    ) : KuroGenreSourceStatus
    data class Success(
        val mangas: List<Manga>,
        val matchedLabels: List<String>,
    ) : KuroGenreSourceStatus

    fun sortBucket(): Int = when (this) {
        is Success -> 0
        Loading -> 1
        is Empty -> 2
        is Error -> 3
        Unsupported -> 4
    }
}

@Immutable
data class KuroGenreSourceEntry(
    val source: Source,
    val isPinned: Boolean,
    val status: KuroGenreSourceStatus,
)

@Immutable
data class KuroGenreExploreState(
    val searchQuery: String = "",
    val customGenres: List<String> = emptyList(),
    val includedGenres: Set<String> = emptySet(),
    val excludedGenres: Set<String> = emptySet(),
    val statusFilter: KuroGenreStatusFilter = KuroGenreStatusFilter.ANY,
    val pinnedOnly: Boolean = false,
    val unifiedGridMode: Boolean = false,
    val isSearching: Boolean = false,
    val hasSearched: Boolean = false,
    val entries: List<KuroGenreSourceEntry> = emptyList(),
    val savedSearches: List<KuroSavedGenreSearch> = emptyList(),
) {
    val activeSelectionCount: Int
        get() = includedGenres.size + excludedGenres.size + if (statusFilter != KuroGenreStatusFilter.ANY) 1 else 0

    val finishedCount: Int
        get() = entries.count { it.status !is KuroGenreSourceStatus.Loading }

    val nativeMatchedCount: Int
        get() = entries.count {
            it.status is KuroGenreSourceStatus.Success || it.status is KuroGenreSourceStatus.Empty
        }

    val unsupportedCount: Int
        get() = entries.count { it.status is KuroGenreSourceStatus.Unsupported }
}
