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
import eu.kanade.domain.chapter.model.copyFromSChapter
import eu.kanade.domain.kuro.KuroCanonicalGenre
import eu.kanade.domain.kuro.KuroCrossSourceGenreMatcher
import eu.kanade.domain.kuro.KuroFilterMatchResult
import eu.kanade.domain.kuro.KuroGenreOrder
import eu.kanade.domain.kuro.KuroGenreResults
import eu.kanade.domain.kuro.KuroGenreShelf
import eu.kanade.domain.kuro.KuroGenreStatusFilter
import eu.kanade.domain.kuro.KuroSavedGenreSearch
import eu.kanade.domain.kuro.KuroSavedGenreSearchStore
import eu.kanade.domain.kuro.KuroSearchableSources
import eu.kanade.domain.kuro.KuroSourceGenre
import eu.kanade.domain.kuro.KuroSourceGenres
import eu.kanade.domain.kuro.countKuroChapters
import eu.kanade.domain.kuro.currentHiddenMangaIds
import eu.kanade.tachiyomi.core.security.KuroSecretShelfManager
import eu.kanade.tachiyomi.source.Source
import eu.kanade.tachiyomi.source.model.FilterList
import eu.kanade.tachiyomi.source.model.MangasPage
import eu.kanade.tachiyomi.source.model.SManga
import eu.kanade.tachiyomi.source.model.SMangaUpdate
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.job
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withTimeout
import logcat.LogPriority
import mihon.domain.manga.model.toDomainManga
import tachiyomi.core.common.util.system.logcat
import tachiyomi.domain.chapter.interactor.GetChaptersByMangaId
import tachiyomi.domain.chapter.model.Chapter
import tachiyomi.domain.manga.interactor.GetLibraryManga
import tachiyomi.domain.manga.interactor.NetworkToLocalManga
import tachiyomi.domain.manga.model.Manga
import tachiyomi.domain.manga.model.MangaStatus
import java.util.concurrent.ConcurrentHashMap
import kotlin.time.Duration.Companion.seconds

@AssistedInject
class KuroGenreExploreViewModel(
    @Assisted initialGenre: String?,
    private val searchableSources: KuroSearchableSources,
    private val networkToLocalManga: NetworkToLocalManga,
    private val savedGenreSearchStore: KuroSavedGenreSearchStore,
    private val kuroSecretShelfManager: KuroSecretShelfManager,
    private val getLibraryManga: GetLibraryManga,
    private val getChaptersByMangaId: GetChaptersByMangaId,
    genreShelf: KuroGenreShelf,
    sourceGenres: KuroSourceGenres,
) : ViewModel() {

    @AssistedFactory
    @ManualViewModelAssistedFactoryKey
    @ContributesIntoMap(AppScope::class)
    interface Factory : ManualViewModelAssistedFactory {
        fun create(initialGenre: String?): KuroGenreExploreViewModel
    }

    private val searchDispatcher = Dispatchers.IO.limitedParallelism(PARALLEL_SOURCES)

    // One at a time, as pages from several sources add to the same session
    private val sessionDispatcher = Dispatchers.Default.limitedParallelism(1)
    private var searchJob: Job = SupervisorJob(viewModelScope.coroutineContext.job)

    // Counting takes opening the title, so asking for another minimum shouldn't do it again
    private val chapterCounts = ConcurrentHashMap<Long, Int>()

    @Volatile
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
            genreShelf.subscribe().collect { shelf ->
                _state.update { it.copy(genres = shelf.genres, companions = shelf.companions) }
            }
        }
        viewModelScope.launch {
            val genres = sourceGenres.await()
            _state.update { it.copy(sourceGenres = genres) }
        }
        if (!initialGenre.isNullOrBlank()) openGenre(initialGenre)
    }

    private fun openGenre(genre: String) {
        val key = KuroCrossSourceGenreMatcher.resolveCanonicalId(genre) ?: genre.trim()
        search(KuroGenreQuery(included = setOf(key)))
    }

    fun openSavedSearch(saved: KuroSavedGenreSearch) {
        val status = KuroGenreStatusFilter.entries.find { it.name == saved.statusFilterName }
        val order = KuroGenreOrder.entries.find { it.name == saved.orderName }
        search(
            KuroGenreQuery(
                text = saved.searchQuery,
                included = saved.includedGenres.toSet(),
                excluded = saved.excludedGenres.toSet(),
                status = status ?: KuroGenreStatusFilter.ANY,
                order = order ?: KuroGenreOrder.SOURCE_DEFAULT,
                minChapters = saved.minChapters,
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
            orderName = query.order.name,
            minChapters = query.minChapters,
        ) != null
    }

    fun deleteSavedSearch(id: String) {
        savedGenreSearchStore.delete(id)
    }

    fun closeResults() {
        searchJob.cancel()
        session = null
        _state.update { it.withoutResults() }
    }

    fun selectSource(sourceId: Long?) {
        _state.update { it.copy(selectedSourceId = sourceId) }
    }

    fun search(query: KuroGenreQuery) {
        searchJob.cancel()
        searchJob = SupervisorJob(viewModelScope.coroutineContext.job)
        _state.update { it.withoutResults().copy(query = query, isLoading = true) }
        launchSearch {
            val newSession = Session(query, searchableSources.get(query.pinnedOnly).map(::SourcePages))
            session = newSession
            loadRound(newSession, newSession.sources)
        }
    }

    fun loadMore() {
        val currentSession = session ?: return
        val unfinishedSources = currentSession.sources.filter { it.status == KuroGenreSourceStatus.HasMore }
        if (_state.value.isLoading || unfinishedSources.isEmpty()) return
        _state.update { it.copy(isLoading = true) }
        launchSearch { loadRound(currentSession, unfinishedSources) }
    }

    /** Asks a source that failed again. */
    fun retrySource(sourceId: Long) {
        val currentSession = session ?: return
        val pages = currentSession.find(sourceId, KuroGenreSourceStatus.Failed) ?: return
        if (pages.isLookedInside) {
            pages.status = KuroGenreSourceStatus.LookingInside
            launchSearch { lookInside(currentSession, pages) }
        } else {
            pages.status = KuroGenreSourceStatus.Loading
            launchSearch { loadRound(currentSession, listOf(pages)) }
        }
    }

    /** Goes through the titles of a source that can't filter by the genres, reading the genres of each. */
    fun lookInside(sourceId: Long) {
        val currentSession = session ?: return
        val pages = currentSession.find(
            sourceId,
            KuroGenreSourceStatus.Unsupported,
            KuroGenreSourceStatus.LookedInside,
        ) ?: return
        pages.status = KuroGenreSourceStatus.LookingInside
        pages.isLookedInside = true
        launchSearch { lookInside(currentSession, pages) }
    }

    private fun launchSearch(block: suspend () -> Unit) {
        viewModelScope.launch(searchJob + sessionDispatcher) { block() }
    }

    private suspend fun loadRound(session: Session, sources: List<SourcePages>) {
        val round = LinkedHashMap<Long, List<Manga>>()
        session.rounds += round
        session.loadingRounds++
        publish(session)

        channelFlow {
            sources.forEach { pages ->
                launch(searchDispatcher) {
                    loadPage(pages, session.query) { send(pages to it) }
                    // Nothing more, but the status changed
                    send(pages to emptyList())
                }
            }
        }
            .collect { (pages, mangas) ->
                if (mangas.isNotEmpty()) round[pages.source.id] = round[pages.source.id].orEmpty() + mangas
                publish(session)
            }
        session.loadingRounds--
        publish(session)
    }

    private suspend fun lookInside(session: Session, pages: SourcePages) {
        val found = mutableListOf<Manga>()
        session.rounds += mutableMapOf(pages.source.id to found)
        publish(session)
        pages.status = try {
            // Whatever the source does know narrows down what is left to go through
            val filters = pages.source.getFilterList()
            val page = loadPage(pages, session.query, filters, applyQuery(pages, filters, session.query))
            findMatches(pages.source, page.mangas, session.query, readsGenres = true)
                .collect { manga ->
                    found += manga
                    publish(session)
                }
            if (page.hasNextPage) KuroGenreSourceStatus.LookedInside else KuroGenreSourceStatus.Finished
        } catch (e: Exception) {
            failedStatus(e, pages.source)
        }
        publish(session)
    }

    private fun publish(session: Session) {
        val merged = KuroGenreResults.merge(session.rounds.map { it.values.toList() }) { it.title }
        val sources = session.sources.map { pages ->
            KuroGenreSource(
                source = pages.source,
                status = pages.status,
                resultCount = session.rounds.sumOf { it[pages.source.id].orEmpty().size },
                missingGenres = pages.missingGenres,
                isMissingStatus = pages.isMissingStatus,
                isLookedInside = pages.isLookedInside,
            )
        }
        _state.update { current ->
            // A newer search may have started while this one was still answering
            if (current.query != session.query) return@update current
            current.copy(
                sources = sources,
                results = merged.map(::KuroGenreResult),
                isLoading = session.loadingRounds > 0,
                canLoadMore = session.sources.any { it.status == KuroGenreSourceStatus.HasMore },
            )
        }
    }

    private suspend fun loadPage(
        pages: SourcePages,
        query: KuroGenreQuery,
        onFound: suspend (List<Manga>) -> Unit,
    ) {
        try {
            val source = pages.source
            val filters = source.getFilterList()
            val match = applyQuery(pages, filters, query)
            val isMissingGenre = !match.matchedIncluded.containsAll(query.included)
            val hasNothingToGoBy = !match.hasNativeMatch && query.text.isBlank() && query.minChapters == 0
            if (isMissingGenre || pages.isMissingStatus || hasNothingToGoBy) {
                pages.status = KuroGenreSourceStatus.Unsupported
                return
            }

            val page = loadPage(pages, query, filters, match)
            if (query.minChapters > 0) {
                findMatches(source, page.mangas, query, readsGenres = false).collect { onFound(listOf(it)) }
            } else {
                val mangas = page.mangas
                    .map { it.toDomainManga(source.id) }
                    .distinctBy { it.url }
                onFound(toLocalManga(mangas).filterNot { it.hasExcludedGenre(query) })
            }
            pages.status = if (page.hasNextPage) KuroGenreSourceStatus.HasMore else KuroGenreSourceStatus.Finished
        } catch (e: Exception) {
            pages.status = failedStatus(e, pages.source)
        }
    }

    private suspend fun loadPage(
        pages: SourcePages,
        query: KuroGenreQuery,
        filters: FilterList,
        match: KuroFilterMatchResult,
    ): MangasPage {
        val page = withTimeout(SOURCE_TIMEOUT) {
            if (match.hasNativeMatch || query.text.isNotBlank()) {
                pages.source.getSearchManga(pages.nextPage, query.text, filters)
            } else {
                pages.source.getPopularManga(pages.nextPage)
            }
        }
        pages.nextPage++
        return page
    }

    /** The source may not know how to leave genres out, but titles opened before have theirs stored. */
    private fun Manga.hasExcludedGenre(query: KuroGenreQuery): Boolean {
        return KuroCrossSourceGenreMatcher.containsAny(genre.orEmpty(), query.excluded)
    }

    private fun applyQuery(pages: SourcePages, filters: FilterList, query: KuroGenreQuery): KuroFilterMatchResult {
        val match = KuroCrossSourceGenreMatcher.applyGenresToFilterList(
            filters = filters,
            includedGenres = query.included,
            excludedGenres = query.excluded,
            statusFilter = query.status,
        )
        KuroCrossSourceGenreMatcher.applyOrder(filters, query.order)
        pages.missingGenres = (query.included - match.matchedIncluded) + (query.excluded - match.matchedExcluded)
        pages.isMissingStatus = query.status != KuroGenreStatusFilter.ANY && !match.matchedStatus
        return match
    }

    /** Opens the titles of a page to keep the ones that fit what the source can't filter by. */
    private fun findMatches(
        source: Source,
        mangas: List<SManga>,
        query: KuroGenreQuery,
        readsGenres: Boolean,
    ): Flow<Manga> = channelFlow {
        val requests = Semaphore(PARALLEL_TITLES)
        mangas.distinctBy { it.url }.forEach { manga ->
            launch(searchDispatcher) {
                val match = requests.withPermit { matchOrNull(source, manga, query, readsGenres) }
                if (match != null) send(match)
            }
        }
    }

    private suspend fun matchOrNull(
        source: Source,
        manga: SManga,
        query: KuroGenreQuery,
        readsGenres: Boolean,
    ): Manga? {
        return try {
            val local = toLocalManga(listOf(manga.toDomainManga(source.id))).first()
            val hasStoredGenres = !local.genre.isNullOrEmpty()
            val isTurnedDown = local.hasExcludedGenre(query) ||
                (readsGenres && hasStoredGenres && !query.accepts(local.genre.orEmpty(), local.status))
            if (isTurnedDown) return null

            val fetchesGenres = readsGenres && !hasStoredGenres
            val fetchesChapters = storedChapterCount(local, query) < query.minChapters
            if (!fetchesGenres && !fetchesChapters) return local

            withTimeout(SOURCE_TIMEOUT) {
                val update = source.getMangaUpdate(
                    manga = manga,
                    chapters = emptyList(),
                    fetchDetails = fetchesGenres,
                    fetchChapters = fetchesChapters,
                )
                val hasGenres = !fetchesGenres ||
                    update.manga().let { query.accepts(it.genres, MangaStatus.fromCode(it.status)) }
                val hasChapters = !fetchesChapters || fetchChapterCount(local, update) >= query.minChapters
                local.takeIf { hasGenres && hasChapters }
            }
        } catch (e: Exception) {
            failedStatus(e, source)
            null
        }
    }

    private suspend fun storedChapterCount(manga: Manga, query: KuroGenreQuery): Int {
        if (query.minChapters == 0) return 0
        return chapterCounts[manga.id] ?: countKuroChapters(manga.title, getChaptersByMangaId.await(manga.id))
    }

    private suspend fun fetchChapterCount(manga: Manga, update: SMangaUpdate): Int {
        val chapters = update.chapters().map { Chapter.create().copyFromSChapter(it) }
        return countKuroChapters(manga.title, chapters).also { chapterCounts[manga.id] = it }
    }

    private suspend fun toLocalManga(mangas: List<Manga>): List<Manga> {
        if (mangas.isEmpty()) return emptyList()
        val hiddenIds = kuroSecretShelfManager.currentHiddenMangaIds(getLibraryManga)
        return networkToLocalManga(mangas).map { if (it.id in hiddenIds) it.copy(favoriteAt = null) else it }
    }

    private fun failedStatus(e: Exception, source: Source): KuroGenreSourceStatus {
        if (e is CancellationException && e !is TimeoutCancellationException) throw e
        logcat(LogPriority.WARN, e) { "Failed to load a genre from ${source.name}" }
        return KuroGenreSourceStatus.Failed
    }

    private class Session(
        val query: KuroGenreQuery,
        val sources: List<SourcePages>,
    ) {
        val rounds = mutableListOf<Map<Long, List<Manga>>>()
        var loadingRounds = 0

        fun find(sourceId: Long, vararg statuses: KuroGenreSourceStatus): SourcePages? {
            return sources.find { it.source.id == sourceId && it.status in statuses }
        }
    }

    private class SourcePages(val source: Source) {
        var nextPage = 1

        @Volatile
        var status = KuroGenreSourceStatus.Loading
        var isLookedInside = false
        var missingGenres = emptySet<String>()
        var isMissingStatus = false
    }
}

private const val PARALLEL_SOURCES = 5
private const val PARALLEL_TITLES = 3
private const val NARROWING_GENRES = 8
private val SOURCE_TIMEOUT = 15.seconds

enum class KuroGenreSourceStatus {
    Loading,
    HasMore,
    Finished,

    /** Its filters don't offer everything asked for. */
    Unsupported,

    /** Its titles are being opened one by one, as its filters can't tell which ones fit. */
    LookingInside,

    /** Some of its titles were opened, and more are left. */
    LookedInside,
    Failed,
}

@Immutable
data class KuroGenreQuery(
    val text: String = "",
    val included: Set<String> = emptySet(),
    val excluded: Set<String> = emptySet(),
    val status: KuroGenreStatusFilter = KuroGenreStatusFilter.ANY,
    val order: KuroGenreOrder = KuroGenreOrder.SOURCE_DEFAULT,
    val minChapters: Int = 0,
    val pinnedOnly: Boolean = false,
) {
    val hasCriteria = included.isNotEmpty() || status != KuroGenreStatusFilter.ANY || minChapters > 0

    fun accepts(genres: List<String>, mangaStatus: MangaStatus): Boolean {
        val isStatusFitting = when (status) {
            KuroGenreStatusFilter.ANY -> true
            KuroGenreStatusFilter.ONGOING -> mangaStatus == MangaStatus.Ongoing
            KuroGenreStatusFilter.COMPLETED ->
                mangaStatus == MangaStatus.Completed || mangaStatus == MangaStatus.PublishingFinished
        }
        return isStatusFitting &&
            KuroCrossSourceGenreMatcher.containsAll(genres, included) &&
            !KuroCrossSourceGenreMatcher.containsAny(genres, excluded)
    }
}

@Immutable
data class KuroGenreSource(
    val source: Source,
    val status: KuroGenreSourceStatus,
    val resultCount: Int,
    val missingGenres: Set<String> = emptySet(),
    val isMissingStatus: Boolean = false,
    val isLookedInside: Boolean = false,
)

/** One title, as found on one or more sources. */
@Immutable
data class KuroGenreResult(val mangas: List<Manga>) {
    val sourceCount = mangas.distinctBy { it.source }.size
}

@Immutable
data class KuroGenreExploreState(
    val genres: List<KuroCanonicalGenre> = emptyList(),
    val companions: Map<String, List<String>> = emptyMap(),
    val sourceGenres: List<KuroSourceGenre> = emptyList(),
    val savedSearches: List<KuroSavedGenreSearch> = emptyList(),
    val query: KuroGenreQuery? = null,
    val sources: List<KuroGenreSource> = emptyList(),
    val results: List<KuroGenreResult> = emptyList(),
    val selectedSourceId: Long? = null,
    val isLoading: Boolean = false,
    val canLoadMore: Boolean = false,
) {
    /** Genres to narrow the results down with, starting with those the library has beside the ones chosen. */
    val narrowingGenres: List<String> = query?.let { shown ->
        (shown.included.flatMap { companions[it].orEmpty() } + genres.map { it.id })
            .distinct()
            .filterNot { it in shown.included || it in shown.excluded }
            .take(NARROWING_GENRES)
    }.orEmpty()

    val sourcesWithResults = sources.filter { it.resultCount > 0 }

    val visibleResults = when (selectedSourceId) {
        null -> results
        else -> results.mapNotNull { result ->
            result.mangas.filter { it.source == selectedSourceId }.takeIf { it.isNotEmpty() }?.let(::KuroGenreResult)
        }
    }

    val answeredCount = sources.count { it.status != KuroGenreSourceStatus.Loading }

    val failedCount = sources.count { it.status == KuroGenreSourceStatus.Failed }

    val unsupportedCount = sources.count { it.status == KuroGenreSourceStatus.Unsupported }

    fun withoutResults() = copy(
        query = null,
        sources = emptyList(),
        results = emptyList(),
        selectedSourceId = null,
        isLoading = false,
        canLoadMore = false,
    )
}
