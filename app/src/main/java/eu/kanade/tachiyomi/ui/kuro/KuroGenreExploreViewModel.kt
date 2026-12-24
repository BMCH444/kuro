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
import eu.kanade.domain.kuro.KuroCanonicalGenre
import eu.kanade.domain.kuro.KuroCrossSourceGenreMatcher
import eu.kanade.domain.kuro.KuroGenreResults
import eu.kanade.domain.kuro.KuroGenreShelf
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
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout
import logcat.LogPriority
import mihon.domain.manga.model.toDomainManga
import tachiyomi.core.common.util.system.logcat
import tachiyomi.domain.manga.interactor.GetLibraryManga
import tachiyomi.domain.manga.interactor.NetworkToLocalManga
import tachiyomi.domain.manga.model.Manga
import tachiyomi.domain.source.model.StubSource
import tachiyomi.domain.source.model.legacyLang
import tachiyomi.domain.source.service.SourceManager
import tachiyomi.source.local.isLocal
import kotlin.time.Duration.Companion.seconds

@AssistedInject
class KuroGenreExploreViewModel(
    @Assisted initialGenre: String?,
    private val sourcePreferences: SourcePreferences,
    private val sourceManager: SourceManager,
    private val networkToLocalManga: NetworkToLocalManga,
    private val savedGenreSearchStore: KuroSavedGenreSearchStore,
    private val kuroSecretShelfManager: KuroSecretShelfManager,
    private val getLibraryManga: GetLibraryManga,
    genreShelf: KuroGenreShelf,
) : ViewModel() {

    @AssistedFactory
    @ManualViewModelAssistedFactoryKey
    @ContributesIntoMap(AppScope::class)
    interface Factory : ManualViewModelAssistedFactory {
        fun create(initialGenre: String?): KuroGenreExploreViewModel
    }

    private val searchDispatcher = Dispatchers.IO.limitedParallelism(PARALLEL_SOURCES)
    private var searchJob: Job? = null
    private var session: Session? = null

    private val _state = MutableStateFlow(KuroGenreExploreState())
    val state: StateFlow<KuroGenreExploreState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            savedGenreSearchStore.savedSearches.collect { saved ->
                _state.update { it.copy(savedSearches = saved) }
            }
        }
        viewModelScope.launch {
            genreShelf.subscribe().collect { genres ->
                _state.update { it.copy(genres = genres) }
            }
        }
        if (!initialGenre.isNullOrBlank()) openGenre(initialGenre)
    }

    fun openGenre(genre: String) {
        val key = KuroCrossSourceGenreMatcher.resolveCanonicalId(genre) ?: genre.trim()
        search(KuroGenreQuery(included = setOf(key)))
    }

    fun openSavedSearch(saved: KuroSavedGenreSearch) {
        val status = KuroGenreStatusFilter.entries.find { it.name == saved.statusFilterName }
        search(
            KuroGenreQuery(
                text = saved.searchQuery,
                included = saved.includedGenres.toSet(),
                excluded = saved.excludedGenres.toSet(),
                status = status ?: KuroGenreStatusFilter.ANY,
                pinnedOnly = saved.pinnedOnly,
            ),
        )
    }

    fun saveSearch(name: String): Boolean {
        val query = _state.value.query ?: return false
        return savedGenreSearchStore.save(
            name = name,
            searchQuery = query.text,
            includedGenres = query.included,
            excludedGenres = query.excluded,
            customGenres = emptyList(),
            statusFilterName = query.status.name,
            pinnedOnly = query.pinnedOnly,
        ) != null
    }

    fun deleteSavedSearch(id: String) {
        savedGenreSearchStore.delete(id)
    }

    fun closeResults() {
        searchJob?.cancel()
        session = null
        _state.update { it.withoutResults() }
    }

    fun selectSource(sourceId: Long?) {
        _state.update { it.copy(selectedSourceId = sourceId) }
    }

    fun search(query: KuroGenreQuery) {
        searchJob?.cancel()
        _state.update { it.withoutResults().copy(query = query, isLoading = true) }
        searchJob = viewModelScope.launch(Dispatchers.Default) {
            val newSession = Session(query, findSources(query.pinnedOnly).map(::SourcePages))
            session = newSession
            loadRound(newSession)
        }
    }

    fun loadMore() {
        val currentSession = session ?: return
        if (_state.value.isLoading || currentSession.sources.none { it.hasNextPage }) return
        _state.update { it.copy(isLoading = true) }
        searchJob = viewModelScope.launch(Dispatchers.Default) { loadRound(currentSession) }
    }

    private suspend fun loadRound(session: Session) {
        val round = LinkedHashMap<Long, List<Manga>>()
        session.rounds += round
        publish(session, isLoading = true)

        channelFlow {
            session.sources.filter { it.hasNextPage }.forEach { pages ->
                launch(searchDispatcher) { send(pages to loadPage(pages, session.query)) }
            }
        }
            .collect { (pages, mangas) ->
                if (mangas.isNotEmpty()) round[pages.source.id] = mangas
                publish(session, isLoading = true)
            }
        publish(session, isLoading = false)
    }

    private fun publish(session: Session, isLoading: Boolean) {
        val merged = KuroGenreResults.merge(session.rounds.map { it.values.toList() }) { it.title }
        val sources = session.sources.map { pages ->
            KuroGenreSource(
                source = pages.source,
                status = pages.status,
                resultCount = session.rounds.sumOf { it[pages.source.id].orEmpty().size },
            )
        }
        _state.update { current ->
            // A newer search may have started while this one was still answering
            if (current.query != session.query) return@update current
            current.copy(
                sources = sources,
                results = merged.map(::KuroGenreResult),
                isLoading = isLoading,
                canLoadMore = session.sources.any { it.hasNextPage },
            )
        }
    }

    private suspend fun findSources(pinnedOnly: Boolean): List<Source> {
        val enabledLanguages = sourcePreferences.enabledLanguages.get()
        val disabledSources = sourcePreferences.disabledSources.get()
        val pinnedSources = sourcePreferences.pinnedSources.get()
        return KuroSourcePriorityEngine.sortByPriority(
            items = sourceManager.getAll()
                .filter { source ->
                    !source.isLocal() &&
                        source !is StubSource &&
                        source.legacyLang in enabledLanguages &&
                        "${source.id}" !in disabledSources &&
                        (!pinnedOnly || "${source.id}" in pinnedSources)
                },
            idSelector = { it.id },
            nameSelector = { it.name },
            primarySourceId = sourcePreferences.kuroPrimaryBrowseSourceId.get().takeIf { it >= 0L },
            customOrder = sourcePreferences.kuroSourcePriorityOrder.get(),
            pinnedIds = pinnedSources,
        )
    }

    private suspend fun loadPage(pages: SourcePages, query: KuroGenreQuery): List<Manga> {
        return try {
            val source = pages.source
            val filters = source.getFilterList()
            val match = KuroCrossSourceGenreMatcher.applyGenresToFilterList(
                filters = filters,
                includedGenres = query.included,
                excludedGenres = query.excluded,
                statusFilter = query.status,
            )
            val isMissingGenre = !match.matchedIncluded.containsAll(query.included)
            val isMissingStatus = query.status != KuroGenreStatusFilter.ANY && !match.matchedStatus
            val hasNothingToGoBy = !match.hasNativeMatch && query.text.isBlank()
            if (isMissingGenre || isMissingStatus || hasNothingToGoBy) {
                pages.status = KuroGenreSourceStatus.Unsupported
                return emptyList()
            }

            val page = withTimeout(SOURCE_TIMEOUT) {
                source.getSearchManga(pages.nextPage, query.text, filters)
            }
            pages.nextPage++
            pages.status = if (page.hasNextPage) KuroGenreSourceStatus.HasMore else KuroGenreSourceStatus.Finished

            val mangas = page.mangas
                .map { it.toDomainManga(source.id) }
                .distinctBy { it.url }
                .filterNot { KuroCrossSourceGenreMatcher.containsAny(it.genre.orEmpty(), query.excluded) }
            if (mangas.isEmpty()) return emptyList()
            val hiddenIds = kuroSecretShelfManager.currentHiddenMangaIds(getLibraryManga)
            networkToLocalManga(mangas).map { if (it.id in hiddenIds) it.copy(favoriteAt = null) else it }
        } catch (e: Exception) {
            if (e is CancellationException && e !is TimeoutCancellationException) throw e
            logcat(LogPriority.WARN, e) { "Failed to load a genre from ${pages.source.name}" }
            pages.status = KuroGenreSourceStatus.Failed
            emptyList()
        }
    }

    private class Session(
        val query: KuroGenreQuery,
        val sources: List<SourcePages>,
    ) {
        val rounds = mutableListOf<MutableMap<Long, List<Manga>>>()
    }

    private class SourcePages(val source: Source) {
        var nextPage = 1

        @Volatile
        var status = KuroGenreSourceStatus.Loading

        val hasNextPage get() = status == KuroGenreSourceStatus.Loading || status == KuroGenreSourceStatus.HasMore
    }
}

private const val PARALLEL_SOURCES = 5
private val SOURCE_TIMEOUT = 15.seconds

enum class KuroGenreSourceStatus {
    Loading,
    HasMore,
    Finished,

    /** Its filters don't offer the genres asked for. */
    Unsupported,
    Failed,
}

@Immutable
data class KuroGenreQuery(
    val text: String = "",
    val included: Set<String> = emptySet(),
    val excluded: Set<String> = emptySet(),
    val status: KuroGenreStatusFilter = KuroGenreStatusFilter.ANY,
    val pinnedOnly: Boolean = false,
)

@Immutable
data class KuroGenreSource(
    val source: Source,
    val status: KuroGenreSourceStatus,
    val resultCount: Int,
)

/** One title, as found on one or more sources. */
@Immutable
data class KuroGenreResult(val mangas: List<Manga>) {
    val sourceCount = mangas.distinctBy { it.source }.size
}

@Immutable
data class KuroGenreExploreState(
    val genres: List<KuroCanonicalGenre> = emptyList(),
    val savedSearches: List<KuroSavedGenreSearch> = emptyList(),
    val query: KuroGenreQuery? = null,
    val sources: List<KuroGenreSource> = emptyList(),
    val results: List<KuroGenreResult> = emptyList(),
    val selectedSourceId: Long? = null,
    val isLoading: Boolean = false,
    val canLoadMore: Boolean = false,
) {
    val sourcesWithResults = sources.filter { it.resultCount > 0 }

    val visibleResults = when (selectedSourceId) {
        null -> results
        else -> results.mapNotNull { result ->
            result.mangas.filter { it.source == selectedSourceId }.takeIf { it.isNotEmpty() }?.let(::KuroGenreResult)
        }
    }

    val answeredCount = sources.count { it.status != KuroGenreSourceStatus.Loading }

    val hasFailedSources = sources.any { it.status == KuroGenreSourceStatus.Failed }

    fun withoutResults() = copy(
        query = null,
        sources = emptyList(),
        results = emptyList(),
        selectedSourceId = null,
        isLoading = false,
        canLoadMore = false,
    )
}
