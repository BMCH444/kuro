package eu.kanade.tachiyomi.ui.kuro

import android.content.res.Configuration
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.produceState
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.binding
import dev.zacsweers.metrox.viewmodel.ViewModelKey
import eu.kanade.domain.kuro.KuroCanonicalGenre
import eu.kanade.domain.kuro.KuroContentType
import eu.kanade.domain.kuro.KuroGenreShelf
import eu.kanade.domain.kuro.KuroSourcePriorityEngine
import eu.kanade.domain.kuro.currentHiddenMangaIds
import eu.kanade.domain.kuro.hiddenMangaIdsFlow
import eu.kanade.domain.manga.interactor.UpdateManga
import eu.kanade.domain.source.interactor.GetEnabledSources
import eu.kanade.domain.source.interactor.GetIncognitoState
import eu.kanade.domain.source.interactor.ToggleSource
import eu.kanade.domain.source.interactor.ToggleSourcePin
import eu.kanade.domain.source.service.SourcePreferences
import eu.kanade.domain.track.interactor.AddTracks
import eu.kanade.tachiyomi.core.security.KuroSecretShelfManager
import eu.kanade.tachiyomi.data.cache.CoverCache
import eu.kanade.tachiyomi.extension.ExtensionManager
import eu.kanade.tachiyomi.novel.plugin.NovelPluginManager
import eu.kanade.tachiyomi.source.ConfigurableSource
import eu.kanade.tachiyomi.source.model.FilterList
import eu.kanade.tachiyomi.source.online.HttpSource
import eu.kanade.tachiyomi.util.removeCovers
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import mihon.core.metro.AppCoroutineScope
import mihon.domain.manga.model.toDomainManga
import tachiyomi.core.common.preference.CheckboxState
import tachiyomi.core.common.preference.mapAsCheckboxState
import tachiyomi.domain.category.interactor.GetCategories
import tachiyomi.domain.category.interactor.SetMangaCategories
import tachiyomi.domain.category.model.Category
import tachiyomi.domain.chapter.interactor.SetMangaDefaultChapterFlags
import tachiyomi.domain.library.model.LibraryDisplayMode
import tachiyomi.domain.library.service.LibraryPreferences
import tachiyomi.domain.manga.interactor.GetDuplicateLibraryManga
import tachiyomi.domain.manga.interactor.GetLibraryManga
import tachiyomi.domain.manga.interactor.GetManga
import tachiyomi.domain.manga.interactor.NetworkToLocalManga
import tachiyomi.domain.manga.model.Manga
import tachiyomi.domain.manga.model.MangaUpdate
import tachiyomi.domain.manga.model.MangaWithChapterCount
import tachiyomi.domain.source.model.StubSource
import tachiyomi.domain.source.model.legacyLang
import tachiyomi.domain.source.service.SourceManager
import tachiyomi.source.local.isLocal
import java.util.concurrent.ConcurrentHashMap
import kotlin.time.Clock
import kotlin.time.Duration.Companion.seconds
import eu.kanade.tachiyomi.source.Source as CatalogueSource
import tachiyomi.domain.source.model.Source as DomainSource

enum class KuroStorefrontFeedMode {
    POPULAR,
    LATEST,
    FILTERED,
}

enum class KuroBrowseSearchScope {
    ALL_BY_PRIORITY,
    PRIMARY_ONLY,
}

enum class KuroSwitcherTab {
    CHOOSE_SITE,
    PRIORITY,
}

sealed interface KuroFeedError {
    data object SourceNotInstalled : KuroFeedError
    data object TimedOut : KuroFeedError
    data object FailedToLoad : KuroFeedError
    data class Custom(val message: String) : KuroFeedError

    companion object {
        fun fromThrowable(error: Throwable): KuroFeedError {
            return if (error is StorefrontTimeoutException) {
                TimedOut
            } else {
                error.message?.takeIf { it.isNotBlank() }?.let(::Custom) ?: FailedToLoad
            }
        }
    }
}

/** Covers starting the app and a novel source's code on a slow phone, not only the site's answer. */
private val FEED_TIMEOUT = 60.seconds

private class StorefrontTimeoutException : IllegalStateException()

sealed interface KuroPrioritySearchStatus {
    data object Loading : KuroPrioritySearchStatus
    data class Success(val mangas: List<Manga>) : KuroPrioritySearchStatus
    data class Error(val error: KuroFeedError) : KuroPrioritySearchStatus

    fun isVisible(onlyWithResults: Boolean): Boolean {
        return !onlyWithResults || (this is Success && mangas.isNotEmpty())
    }
}

@Immutable
data class KuroPrioritySearchEntry(
    val sourceId: Long,
    val sourceName: String,
    val sourceLang: String,
    val isLocal: Boolean,
    val isPrimary: Boolean,
    val priorityRank: Int?,
    val status: KuroPrioritySearchStatus,
)

private data class CachedStorefrontFeed(
    val popularItems: List<Manga> = emptyList(),
    val popularPage: Int = 1,
    val popularHasNext: Boolean = false,
    val latestItems: List<Manga> = emptyList(),
    val latestPage: Int = 1,
    val latestHasNext: Boolean = false,
    val filteredItems: List<Manga> = emptyList(),
    val filteredPage: Int = 1,
    val filteredHasNext: Boolean = false,
    val filters: FilterList = FilterList(),
)

private data class PrioritizedSourceMeta(
    val contentType: KuroContentType,
    val sources: List<DomainSource>,
    val primaryId: Long?,
    val customOrder: List<Long>,
    val pinnedIds: Set<String>,
)

@Immutable
data class KuroBrowseStorefrontState(
    val isInitializing: Boolean = true,
    val contentType: KuroContentType = KuroContentType.COMICS,
    val availableSources: List<DomainSource> = emptyList(),
    val priorityOrderedSources: List<DomainSource> = emptyList(),
    val primarySource: DomainSource? = null,
    val primaryHomeUrl: String? = null,
    val isPrimaryConfigurable: Boolean = false,
    val supportsLatest: Boolean = false,
    val feedMode: KuroStorefrontFeedMode = KuroStorefrontFeedMode.POPULAR,
    val popularItems: List<Manga> = emptyList(),
    val popularLoading: Boolean = false,
    val popularError: KuroFeedError? = null,
    val popularHasNext: Boolean = false,
    val latestItems: List<Manga> = emptyList(),
    val latestLoading: Boolean = false,
    val latestError: KuroFeedError? = null,
    val latestHasNext: Boolean = false,
    val filteredItems: List<Manga> = emptyList(),
    val filteredLoading: Boolean = false,
    val filteredError: KuroFeedError? = null,
    val filteredHasNext: Boolean = false,
    val isLoadingMore: Boolean = false,
    val filters: FilterList = FilterList(),
    val displayMode: LibraryDisplayMode = LibraryDisplayMode.CompactGrid,
    val extensionUpdatesCount: Int = 0,
    val isUpdatingExtensions: Boolean = false,
    val genres: List<KuroCanonicalGenre> = emptyList(),
    val customPriorityOrder: List<Long> = emptyList(),
    val switcherOpen: Boolean = false,
    val switcherTab: KuroSwitcherTab = KuroSwitcherTab.CHOOSE_SITE,
    val isSearchActive: Boolean = false,
    val searchQuery: String = "",
    val searchScope: KuroBrowseSearchScope = KuroBrowseSearchScope.ALL_BY_PRIORITY,
    val onlyShowWithResults: Boolean = false,
    val isSearching: Boolean = false,
    val searchProgress: Int = 0,
    val searchTotal: Int = 0,
    val searchEntries: List<KuroPrioritySearchEntry> = emptyList(),
    val dialog: KuroStorefrontDialog? = null,
) {
    val visibleSearchEntries: List<KuroPrioritySearchEntry>
        get() = searchEntries.filter { it.status.isVisible(onlyShowWithResults) }

    val activeItems: List<Manga>
        get() = when (feedMode) {
            KuroStorefrontFeedMode.POPULAR -> popularItems
            KuroStorefrontFeedMode.LATEST -> latestItems
            KuroStorefrontFeedMode.FILTERED -> filteredItems
        }

    val isActiveFeedLoading: Boolean
        get() = when (feedMode) {
            KuroStorefrontFeedMode.POPULAR -> popularLoading
            KuroStorefrontFeedMode.LATEST -> latestLoading
            KuroStorefrontFeedMode.FILTERED -> filteredLoading
        }

    val activeFeedError: KuroFeedError?
        get() = when (feedMode) {
            KuroStorefrontFeedMode.POPULAR -> popularError
            KuroStorefrontFeedMode.LATEST -> latestError
            KuroStorefrontFeedMode.FILTERED -> filteredError
        }

    val activeHasNext: Boolean
        get() = when (feedMode) {
            KuroStorefrontFeedMode.POPULAR -> popularHasNext
            KuroStorefrontFeedMode.LATEST -> latestHasNext
            KuroStorefrontFeedMode.FILTERED -> filteredHasNext
        }
}

sealed interface KuroStorefrontDialog {
    data object Filter : KuroStorefrontDialog
    data class RemoveManga(val manga: Manga) : KuroStorefrontDialog
    data class AddDuplicateManga(
        val manga: Manga,
        val duplicates: List<MangaWithChapterCount>,
    ) : KuroStorefrontDialog
    data class ChangeMangaCategory(
        val manga: Manga,
        val initialSelection: List<CheckboxState.State<Category>>,
    ) : KuroStorefrontDialog
    data class Migrate(val target: Manga, val current: Manga) : KuroStorefrontDialog
}

@Inject
@ViewModelKey
@ContributesIntoMap(AppScope::class, binding = binding<ViewModel>())
class KuroBrowseStorefrontViewModel(
    private val sourceManager: SourceManager,
    private val sourcePreferences: SourcePreferences,
    private val getEnabledSources: GetEnabledSources,
    private val networkToLocalManga: NetworkToLocalManga,
    private val getManga: GetManga,
    private val updateManga: UpdateManga,
    private val getCategories: GetCategories,
    private val setMangaCategories: SetMangaCategories,
    private val setMangaDefaultChapterFlags: SetMangaDefaultChapterFlags,
    private val addTracks: AddTracks,
    private val coverCache: CoverCache,
    private val libraryPreferences: LibraryPreferences,
    private val getDuplicateLibraryManga: GetDuplicateLibraryManga,
    private val toggleSourcePin: ToggleSourcePin,
    private val toggleSource: ToggleSource,
    private val getIncognitoState: GetIncognitoState,
    private val getLibraryManga: GetLibraryManga,
    private val kuroSecretShelfManager: KuroSecretShelfManager,
    private val extensionManager: ExtensionManager,
    private val novelPluginManager: NovelPluginManager,
    genreShelf: KuroGenreShelf,
    @AppCoroutineScope private val appScope: CoroutineScope,
) : ViewModel() {

    private val hiddenIdsFlow = kuroSecretShelfManager.hiddenMangaIdsFlow(getLibraryManga)
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptySet())

    private val _state = MutableStateFlow(KuroBrowseStorefrontState())
    val state: StateFlow<KuroBrowseStorefrontState> = _state.asStateFlow()

    private val feedCache = ConcurrentHashMap<Long, CachedStorefrontFeed>()
    private val searchDispatcher = Dispatchers.IO.limitedParallelism(5)

    private var activePrimaryLoadJob: Job? = null
    private var loadMoreJob: Job? = null
    private var filterJob: Job? = null
    private var searchJob: Job? = null
    private var loadedPrimarySourceId: Long? = null
    private var lastExecutedQuery: String? = null
    private var lastExecutedScope: KuroBrowseSearchScope? = null

    init {
        observeSourcesAndPrefs()
        sourcePreferences.kuroContentType.changes()
            .onEach { if (it == KuroContentType.NOVELS) novelPluginManager.refreshIfStale() }
            .launchIn(viewModelScope)
        genreShelf.subscribe()
            .onEach { shelf -> _state.update { it.copy(genres = shelf.genres) } }
            .launchIn(viewModelScope)
    }

    private fun observeSourcesAndPrefs() {
        val priorityMetaFlow = sourcePreferences.kuroContentType.changes().flatMapLatest(::prioritizedSources)

        val uiMetaFlow = combine(
            sourcePreferences.extensionUpdatesCount.changes(),
            sourcePreferences.sourceDisplayMode.changes(),
        ) { updatesCount, displayMode ->
            updatesCount to displayMode
        }

        viewModelScope.launch {
            combine(priorityMetaFlow, uiMetaFlow) { meta, ui -> meta to ui }
                .collectLatest { (meta, ui) ->
                    val (updatesCount, displayMode) = ui
                    val primary = meta.primaryId?.let { id -> meta.sources.find { it.id == id } }
                    val normalizedOrder = KuroSourcePriorityEngine.normalizeOrder(
                        customOrder = meta.customOrder,
                        availableIds = meta.sources.map { it.id },
                        primarySourceId = primary?.id,
                    )
                    val orderedForPriorityTab = normalizedOrder.mapNotNull { id ->
                        meta.sources.find { it.id == id }
                    }

                    _state.update { current ->
                        current.copy(
                            isInitializing = false,
                            contentType = meta.contentType,
                            availableSources = meta.sources,
                            priorityOrderedSources = orderedForPriorityTab,
                            primarySource = primary,
                            supportsLatest = primary?.supportsLatest ?: false,
                            displayMode = displayMode,
                            extensionUpdatesCount = updatesCount,
                            customPriorityOrder = normalizedOrder,
                        )
                    }

                    if (primary == null) {
                        loadedPrimarySourceId = null
                        _state.update {
                            it.copy(
                                popularItems = emptyList(),
                                latestItems = emptyList(),
                                filteredItems = emptyList(),
                                popularLoading = false,
                                latestLoading = false,
                                filteredLoading = false,
                            )
                        }
                    } else if (primary.id != loadedPrimarySourceId) {
                        loadedPrimarySourceId = primary.id
                        loadPrimarySource(primary.id, forceRefresh = false)
                    }
                }
        }
    }

    private fun prioritizedSources(contentType: KuroContentType): Flow<PrioritizedSourceMeta> {
        return combine(
            getEnabledSources.subscribe().map { list -> list.distinctBy { it.id } },
            sourcePreferences.primarySourceId(contentType).changes(),
            sourcePreferences.sourcePriorityOrder(contentType).changes(),
            sourcePreferences.pinnedSources.changes(),
            sourcePreferences.lastUsedSource.changes(),
        ) { sources, savedPrimaryId, customOrder, pinnedIds, lastUsedId ->
            val shown = sources.filter { contentType.includes(it.id) }
            val onlineOrEnabled = shown.filterNot { it.isLocal() }.ifEmpty { shown }
            val availableIds = onlineOrEnabled.map { it.id }
            val resolvedPrimaryId = KuroSourcePriorityEngine.resolvePrimarySourceId(
                savedPrimaryId = savedPrimaryId,
                lastUsedSourceId = lastUsedId,
                pinnedIds = pinnedIds,
                availableIds = availableIds,
            )
            val sorted = KuroSourcePriorityEngine.sortByPriority(
                items = onlineOrEnabled,
                idSelector = { it.id },
                nameSelector = { it.name },
                primarySourceId = resolvedPrimaryId,
                customOrder = customOrder,
                pinnedIds = pinnedIds,
            )
            PrioritizedSourceMeta(
                contentType = contentType,
                sources = sorted,
                primaryId = resolvedPrimaryId,
                customOrder = customOrder,
                pinnedIds = pinnedIds,
            )
        }
    }

    fun selectContentType(contentType: KuroContentType) {
        if (contentType == _state.value.contentType) return
        exitSearch()
        sourcePreferences.kuroContentType.set(contentType)
    }

    fun getColumnsPreference(orientation: Int): GridCells {
        val isLandscape = orientation == Configuration.ORIENTATION_LANDSCAPE
        val columns = if (isLandscape) {
            libraryPreferences.landscapeColumns
        } else {
            libraryPreferences.portraitColumns
        }.get()
        return if (columns == 0) GridCells.Adaptive(104.dp) else GridCells.Fixed(columns)
    }

    fun getColumnCount(orientation: Int): Int {
        val isLandscape = orientation == Configuration.ORIENTATION_LANDSCAPE
        val columns = if (isLandscape) {
            libraryPreferences.landscapeColumns
        } else {
            libraryPreferences.portraitColumns
        }.get()
        return if (columns == 0) 3 else columns.coerceIn(2, 4)
    }

    @Composable
    fun observeManga(manga: Manga): androidx.compose.runtime.State<Manga> {
        return produceState(initialValue = manga, manga.id, manga.url, manga.source) {
            combine(
                getManga.subscribe(manga.url, manga.source).filterNotNull(),
                hiddenIdsFlow,
            ) { resolved, hiddenIds ->
                if (resolved.id in hiddenIds) resolved.copy(favoriteAt = null) else resolved
            }
                .collectLatest { value = it }
        }
    }

    fun refreshPrimarySource() {
        val primaryId = _state.value.primarySource?.id ?: return
        loadPrimarySource(primaryId, forceRefresh = true)
    }

    private fun loadPrimarySource(sourceId: Long, forceRefresh: Boolean) {
        activePrimaryLoadJob?.cancel()
        loadMoreJob?.cancel()
        filterJob?.cancel()

        activePrimaryLoadJob = viewModelScope.launch(Dispatchers.IO) {
            val catalogue = sourceManager.getOrStub(sourceId)
            val httpSource = catalogue as? HttpSource
            val defaultFilters = runCatching { catalogue.getFilterList() }.getOrDefault(FilterList())
            val cached = if (!forceRefresh) feedCache[sourceId] else null

            _state.update { current ->
                current.copy(
                    feedMode = KuroStorefrontFeedMode.POPULAR,
                    primaryHomeUrl = httpSource?.getHomeUrl(),
                    isPrimaryConfigurable = catalogue is ConfigurableSource,
                    supportsLatest = catalogue.supportsLatest,
                    filters = cached?.filters ?: defaultFilters,
                    popularItems = cached?.popularItems ?: emptyList(),
                    popularError = null,
                    popularHasNext = cached?.popularHasNext ?: false,
                    latestItems = cached?.latestItems ?: emptyList(),
                    latestError = null,
                    latestHasNext = cached?.latestHasNext ?: false,
                    filteredItems = cached?.filteredItems ?: emptyList(),
                    filteredError = null,
                    filteredHasNext = cached?.filteredHasNext ?: false,
                    isLoadingMore = false,
                )
            }

            if (catalogue is StubSource) {
                _state.update {
                    it.copy(
                        popularLoading = false,
                        latestLoading = false,
                        popularError = KuroFeedError.SourceNotInstalled,
                    )
                }
                return@launch
            }

            val needPopular = forceRefresh || cached == null || cached.popularItems.isEmpty()
            if (!needPopular) return@launch

            _state.update { it.copy(popularLoading = true, popularError = null) }
            fetchPopularPage(catalogue, page = 1, append = false)
        }
    }

    private suspend fun fetchPopularPage(
        catalogue: CatalogueSource,
        page: Int,
        append: Boolean,
    ) {
        try {
            val result = withTimeoutOrNull(FEED_TIMEOUT) {
                withContext(Dispatchers.IO) { catalogue.getPopularManga(page) }
            } ?: throw StorefrontTimeoutException()

            val converted = convertMangas(catalogue.id, result.mangas)
            val hideInLib = sourcePreferences.hideInLibraryItems.get()
            val visible = if (hideInLib) converted.filterNot { it.favorite } else converted

            feedCache.compute(catalogue.id) { _, old ->
                val base = old ?: CachedStorefrontFeed(filters = _state.value.filters)
                val merged = if (append) {
                    (base.popularItems + visible).distinctBy { it.url }
                } else {
                    visible
                }
                base.copy(
                    popularItems = merged,
                    popularPage = page,
                    popularHasNext = result.hasNextPage,
                )
            }

            val updatedCache = feedCache[catalogue.id]
            if (_state.value.primarySource?.id == catalogue.id) {
                _state.update {
                    it.copy(
                        popularItems = updatedCache?.popularItems ?: visible,
                        popularHasNext = result.hasNextPage,
                        popularLoading = false,
                        popularError = null,
                        isLoadingMore = false,
                    )
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (_state.value.primarySource?.id == catalogue.id) {
                _state.update {
                    it.copy(
                        popularLoading = false,
                        popularError = KuroFeedError.fromThrowable(e),
                        isLoadingMore = false,
                    )
                }
            }
        }
    }

    private suspend fun fetchLatestPage(
        catalogue: CatalogueSource,
        page: Int,
        append: Boolean,
    ) {
        try {
            val result = withTimeoutOrNull(FEED_TIMEOUT) {
                withContext(Dispatchers.IO) { catalogue.getLatestUpdates(page) }
            } ?: throw StorefrontTimeoutException()

            val converted = convertMangas(catalogue.id, result.mangas)
            val hideInLib = sourcePreferences.hideInLibraryItems.get()
            val visible = if (hideInLib) converted.filterNot { it.favorite } else converted

            feedCache.compute(catalogue.id) { _, old ->
                val base = old ?: CachedStorefrontFeed(filters = _state.value.filters)
                val merged = if (append) {
                    (base.latestItems + visible).distinctBy { it.url }
                } else {
                    visible
                }
                base.copy(
                    latestItems = merged,
                    latestPage = page,
                    latestHasNext = result.hasNextPage,
                )
            }

            val updatedCache = feedCache[catalogue.id]
            if (_state.value.primarySource?.id == catalogue.id) {
                _state.update {
                    it.copy(
                        latestItems = updatedCache?.latestItems ?: visible,
                        latestHasNext = result.hasNextPage,
                        latestLoading = false,
                        latestError = null,
                        isLoadingMore = false,
                    )
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (_state.value.primarySource?.id == catalogue.id) {
                _state.update {
                    it.copy(
                        latestLoading = false,
                        latestError = KuroFeedError.fromThrowable(e),
                        isLoadingMore = false,
                    )
                }
            }
        }
    }

    private suspend fun fetchFilteredPage(
        catalogue: CatalogueSource,
        filters: FilterList,
        page: Int,
        append: Boolean,
    ) {
        try {
            val result = withTimeoutOrNull(FEED_TIMEOUT) {
                withContext(Dispatchers.IO) { catalogue.getSearchManga(page, "", filters) }
            } ?: throw StorefrontTimeoutException()

            val converted = convertMangas(catalogue.id, result.mangas)
            val hideInLib = sourcePreferences.hideInLibraryItems.get()
            val visible = if (hideInLib) converted.filterNot { it.favorite } else converted

            feedCache.compute(catalogue.id) { _, old ->
                val base = old ?: CachedStorefrontFeed(filters = filters)
                val merged = if (append) {
                    (base.filteredItems + visible).distinctBy { it.url }
                } else {
                    visible
                }
                base.copy(
                    filteredItems = merged,
                    filteredPage = page,
                    filteredHasNext = result.hasNextPage,
                    filters = filters,
                )
            }

            val updatedCache = feedCache[catalogue.id]
            if (_state.value.primarySource?.id == catalogue.id) {
                _state.update {
                    it.copy(
                        filteredItems = updatedCache?.filteredItems ?: visible,
                        filteredHasNext = result.hasNextPage,
                        filteredLoading = false,
                        filteredError = null,
                        isLoadingMore = false,
                    )
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (_state.value.primarySource?.id == catalogue.id) {
                _state.update {
                    it.copy(
                        filteredLoading = false,
                        filteredError = KuroFeedError.fromThrowable(e),
                        isLoadingMore = false,
                    )
                }
            }
        }
    }

    private suspend fun convertMangas(
        sourceId: Long,
        raw: List<eu.kanade.tachiyomi.source.model.SManga>,
    ): List<Manga> {
        val distinct = raw.map { it.toDomainManga(sourceId) }.distinctBy { it.url }
        if (distinct.isEmpty()) return emptyList()
        val persisted = networkToLocalManga(distinct)
        val hiddenIds = kuroSecretShelfManager.currentHiddenMangaIds(getLibraryManga)
        return if (hiddenIds.isEmpty()) {
            persisted
        } else {
            persisted.map { if (it.id in hiddenIds) it.copy(favoriteAt = null) else it }
        }
    }

    fun selectFeedMode(mode: KuroStorefrontFeedMode) {
        val current = _state.value
        val primaryId = current.primarySource?.id ?: return
        _state.update { it.copy(feedMode = mode) }

        if (mode == KuroStorefrontFeedMode.LATEST &&
            current.supportsLatest &&
            current.latestItems.isEmpty() &&
            !current.latestLoading
        ) {
            viewModelScope.launch(Dispatchers.IO) {
                val catalogue = sourceManager.getOrStub(primaryId)
                _state.update { it.copy(latestLoading = true, latestError = null) }
                fetchLatestPage(catalogue, page = 1, append = false)
            }
        } else if (mode == KuroStorefrontFeedMode.POPULAR &&
            current.popularItems.isEmpty() &&
            !current.popularLoading
        ) {
            viewModelScope.launch(Dispatchers.IO) {
                val catalogue = sourceManager.getOrStub(primaryId)
                _state.update { it.copy(popularLoading = true, popularError = null) }
                fetchPopularPage(catalogue, page = 1, append = false)
            }
        }
    }

    fun retryActiveFeed() {
        val current = _state.value
        val primaryId = current.primarySource?.id ?: return
        viewModelScope.launch(Dispatchers.IO) {
            val catalogue = sourceManager.getOrStub(primaryId)
            when (current.feedMode) {
                KuroStorefrontFeedMode.POPULAR -> {
                    _state.update { it.copy(popularLoading = true, popularError = null) }
                    fetchPopularPage(catalogue, page = 1, append = false)
                }
                KuroStorefrontFeedMode.LATEST -> {
                    _state.update { it.copy(latestLoading = true, latestError = null) }
                    fetchLatestPage(catalogue, page = 1, append = false)
                }
                KuroStorefrontFeedMode.FILTERED -> {
                    _state.update { it.copy(filteredLoading = true, filteredError = null) }
                    fetchFilteredPage(catalogue, current.filters, page = 1, append = false)
                }
            }
        }
    }

    fun loadMore() {
        val current = _state.value
        val primaryId = current.primarySource?.id ?: return
        if (current.isLoadingMore || current.isActiveFeedLoading || !current.activeHasNext) return
        val cached = feedCache[primaryId] ?: return

        loadMoreJob?.cancel()
        loadMoreJob = viewModelScope.launch(Dispatchers.IO) {
            _state.update { it.copy(isLoadingMore = true) }
            val catalogue = sourceManager.getOrStub(primaryId)
            when (current.feedMode) {
                KuroStorefrontFeedMode.POPULAR -> {
                    fetchPopularPage(catalogue, page = cached.popularPage + 1, append = true)
                }
                KuroStorefrontFeedMode.LATEST -> {
                    fetchLatestPage(catalogue, page = cached.latestPage + 1, append = true)
                }
                KuroStorefrontFeedMode.FILTERED -> {
                    fetchFilteredPage(
                        catalogue = catalogue,
                        filters = current.filters,
                        page = cached.filteredPage + 1,
                        append = true,
                    )
                }
            }
        }
    }

    fun openFilterSheet() {
        _state.update { it.copy(dialog = KuroStorefrontDialog.Filter) }
    }

    fun updateFilters(filters: FilterList) {
        _state.update { it.copy(filters = filters) }
    }

    fun resetFilters() {
        val primaryId = _state.value.primarySource?.id ?: return
        viewModelScope.launch(Dispatchers.IO) {
            val defaults = runCatching { sourceManager.getOrStub(primaryId).getFilterList() }
                .getOrDefault(FilterList())
            feedCache.computeIfPresent(primaryId) { _, old ->
                old.copy(filters = defaults)
            }
            _state.update { it.copy(filters = defaults) }
        }
    }

    fun applyFilters() {
        val current = _state.value
        val primaryId = current.primarySource?.id ?: return
        val filtersToApply = current.filters

        filterJob?.cancel()
        filterJob = viewModelScope.launch(Dispatchers.IO) {
            _state.update {
                it.copy(
                    feedMode = KuroStorefrontFeedMode.FILTERED,
                    filteredLoading = true,
                    filteredError = null,
                    filteredItems = emptyList(),
                )
            }
            val catalogue = sourceManager.getOrStub(primaryId)
            fetchFilteredPage(catalogue, filtersToApply, page = 1, append = false)
        }
    }

    fun toggleDisplayMode() {
        val next = when (_state.value.displayMode) {
            LibraryDisplayMode.List -> LibraryDisplayMode.CompactGrid
            else -> LibraryDisplayMode.List
        }
        sourcePreferences.sourceDisplayMode.set(next)
    }

    fun openSwitcher(tab: KuroSwitcherTab = KuroSwitcherTab.CHOOSE_SITE) {
        _state.update { it.copy(switcherOpen = true, switcherTab = tab) }
    }

    fun setSwitcherTab(tab: KuroSwitcherTab) {
        _state.update { it.copy(switcherTab = tab) }
    }

    fun closeSwitcher() {
        _state.update { it.copy(switcherOpen = false) }
    }

    fun selectPrimarySource(sourceId: Long) {
        val updatedOrder = KuroSourcePriorityEngine.promoteToPrimary(
            sourceId = sourceId,
            currentOrder = _state.value.customPriorityOrder,
        )
        val contentType = _state.value.contentType
        sourcePreferences.primarySourceId(contentType).set(sourceId)
        sourcePreferences.sourcePriorityOrder(contentType).set(updatedOrder)
        viewModelScope.launch {
            if (!getIncognitoState.await(sourceId)) {
                sourcePreferences.lastUsedSource.set(sourceId)
            }
        }
        _state.update { it.copy(switcherOpen = false) }
    }

    fun moveSourcePriority(sourceId: Long, delta: Int) {
        val current = _state.value
        val normalized = KuroSourcePriorityEngine.normalizeOrder(
            customOrder = current.customPriorityOrder,
            availableIds = current.availableSources.map { it.id },
            primarySourceId = current.primarySource?.id,
        )
        val moved = KuroSourcePriorityEngine.movePriority(
            sourceId = sourceId,
            delta = delta,
            orderedIds = normalized,
        )
        sourcePreferences.sourcePriorityOrder(current.contentType).set(moved)
        val newTopId = moved.firstOrNull()
        if (newTopId != null && newTopId != current.primarySource?.id) {
            sourcePreferences.primarySourceId(current.contentType).set(newTopId)
        }
        if (current.isSearchActive && current.searchEntries.isNotEmpty()) {
            resortActiveSearchEntries(
                newPrimaryId = newTopId,
                newOrder = moved,
            )
        }
    }

    fun resetPriorityOrder() {
        val primaryId = _state.value.primarySource?.id
        val resetList = if (primaryId != null) listOf(primaryId) else emptyList()
        sourcePreferences.sourcePriorityOrder(_state.value.contentType).set(resetList)
        if (_state.value.isSearchActive && _state.value.searchEntries.isNotEmpty()) {
            resortActiveSearchEntries(
                newPrimaryId = primaryId,
                newOrder = resetList,
            )
        }
    }

    fun toggleSourcePin(source: DomainSource) {
        toggleSourcePin.await(source)
    }

    fun updateExtensions() {
        viewModelScope.launch(Dispatchers.IO) {
            _state.update { it.copy(isUpdatingExtensions = true) }
            extensionManager.updateAllExtensions()
            _state.update { it.copy(isUpdatingExtensions = false) }
        }
    }

    fun disableSource(source: DomainSource) {
        toggleSource.await(source)
    }

    fun updateSearchQuery(query: String) {
        val wasBlank = _state.value.searchQuery.isEmpty()
        _state.update {
            it.copy(
                searchQuery = query,
                isSearchActive = query.isNotEmpty() || it.isSearchActive,
            )
        }
        if (wasBlank && query.isEmpty()) {
            exitSearch()
        }
    }

    fun activateSearch() {
        _state.update { it.copy(isSearchActive = true) }
    }

    fun exitSearch() {
        searchJob?.cancel()
        lastExecutedQuery = null
        lastExecutedScope = null
        _state.update {
            it.copy(
                isSearchActive = false,
                searchQuery = "",
                isSearching = false,
                searchProgress = 0,
                searchTotal = 0,
                searchEntries = emptyList(),
            )
        }
    }

    fun setSearchScope(scope: KuroBrowseSearchScope) {
        if (_state.value.searchScope == scope) return
        _state.update { it.copy(searchScope = scope) }
        if (_state.value.searchQuery.isNotBlank()) {
            executeSearch(forceRefresh = false)
        }
    }

    fun toggleOnlyWithResults() {
        _state.update { it.copy(onlyShowWithResults = !it.onlyShowWithResults) }
    }

    fun executeSearch(forceRefresh: Boolean = false) {
        val snapshot = _state.value
        val query = snapshot.searchQuery.trim()
        if (query.isEmpty()) return

        if (!forceRefresh &&
            lastExecutedQuery == query &&
            lastExecutedScope == snapshot.searchScope &&
            snapshot.searchEntries.isNotEmpty()
        ) {
            return
        }

        lastExecutedQuery = query
        lastExecutedScope = snapshot.searchScope
        searchJob?.cancel()

        searchJob = viewModelScope.launch(Dispatchers.IO) {
            val enabledLanguages = sourcePreferences.enabledLanguages.get()
            val disabledSources = sourcePreferences.disabledSources.get()
            val pinnedIds = sourcePreferences.pinnedSources.get()
            val contentType = snapshot.contentType
            val customOrder = sourcePreferences.sourcePriorityOrder(contentType).get()
            val savedPrimaryId = sourcePreferences.primarySourceId(contentType).get()
            val lastUsedId = sourcePreferences.lastUsedSource.get()

            val onlineSources = sourceManager.getAll()
                .filter { src ->
                    !src.isLocal() &&
                        src !is StubSource &&
                        contentType.wants(src.id, src.legacyLang, enabledLanguages) &&
                        "${src.id}" !in disabledSources
                }

            val resolvedPrimaryId = KuroSourcePriorityEngine.resolvePrimarySourceId(
                savedPrimaryId = savedPrimaryId,
                lastUsedSourceId = lastUsedId,
                pinnedIds = pinnedIds,
                availableIds = onlineSources.map { it.id },
            )

            val orderedSources = KuroSourcePriorityEngine.sortByPriority(
                items = onlineSources,
                idSelector = { it.id },
                nameSelector = { "${it.name} (${it.legacyLang})" },
                primarySourceId = resolvedPrimaryId,
                customOrder = customOrder,
                pinnedIds = pinnedIds,
            ).let { list ->
                if (snapshot.searchScope == KuroBrowseSearchScope.PRIMARY_ONLY && resolvedPrimaryId != null) {
                    list.filter { it.id == resolvedPrimaryId }
                } else {
                    list
                }
            }

            if (orderedSources.isEmpty()) {
                _state.update {
                    it.copy(
                        isSearchActive = true,
                        isSearching = false,
                        searchProgress = 0,
                        searchTotal = 0,
                        searchEntries = emptyList(),
                    )
                }
                return@launch
            }

            val existingMap = if (!forceRefresh && lastExecutedQuery == query) {
                snapshot.searchEntries.associateBy { it.sourceId }
            } else {
                emptyMap()
            }

            val initialEntries = orderedSources.map { src ->
                val rank = KuroSourcePriorityEngine.effectivePriorityRank(
                    sourceId = src.id,
                    primarySourceId = resolvedPrimaryId,
                    customOrder = customOrder,
                )
                val reused = existingMap[src.id]
                KuroPrioritySearchEntry(
                    sourceId = src.id,
                    sourceName = src.name,
                    sourceLang = src.legacyLang,
                    isLocal = src.isLocal(),
                    isPrimary = src.id == resolvedPrimaryId,
                    priorityRank = rank,
                    status = if (reused != null && reused.status !is KuroPrioritySearchStatus.Loading) {
                        reused.status
                    } else {
                        KuroPrioritySearchStatus.Loading
                    },
                )
            }.let { entries ->
                sortSearchEntries(entries, resolvedPrimaryId, customOrder, pinnedIds)
            }

            _state.update {
                it.copy(
                    isSearchActive = true,
                    isSearching = initialEntries.any { entry -> entry.status is KuroPrioritySearchStatus.Loading },
                    searchProgress = initialEntries.count { entry ->
                        entry.status !is KuroPrioritySearchStatus.Loading
                    },
                    searchTotal = initialEntries.size,
                    searchEntries = initialEntries,
                )
            }

            val sourcesToQuery = orderedSources.filter { src ->
                val existing = existingMap[src.id]
                forceRefresh || existing == null || existing.status is KuroPrioritySearchStatus.Loading
            }

            sourcesToQuery.map { source ->
                async {
                    val status = querySingleSource(source, query)
                    if (isActive) {
                        updateSearchEntry(
                            sourceId = source.id,
                            status = status,
                            primarySourceId = resolvedPrimaryId,
                            customOrder = customOrder,
                            pinnedIds = pinnedIds,
                        )
                    }
                }
            }.awaitAll()

            if (isActive) {
                _state.update { it.copy(isSearching = false) }
            }
        }
    }

    private suspend fun querySingleSource(
        source: CatalogueSource,
        query: String,
    ): KuroPrioritySearchStatus {
        return try {
            val page = withTimeoutOrNull(20_000L) {
                withContext(searchDispatcher) {
                    source.getSearchManga(1, query, source.getFilterList())
                }
            } ?: return KuroPrioritySearchStatus.Error(KuroFeedError.TimedOut)

            val converted = convertMangas(source.id, page.mangas)
            KuroPrioritySearchStatus.Success(converted)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            KuroPrioritySearchStatus.Error(KuroFeedError.fromThrowable(e))
        }
    }

    private fun updateSearchEntry(
        sourceId: Long,
        status: KuroPrioritySearchStatus,
        primarySourceId: Long?,
        customOrder: List<Long>,
        pinnedIds: Set<String>,
    ) {
        _state.update { current ->
            val updated = current.searchEntries.map { entry ->
                if (entry.sourceId == sourceId) entry.copy(status = status) else entry
            }
            val sorted = sortSearchEntries(updated, primarySourceId, customOrder, pinnedIds)
            val finishedCount = sorted.count { it.status !is KuroPrioritySearchStatus.Loading }
            current.copy(
                searchEntries = sorted,
                searchProgress = finishedCount,
                isSearching = finishedCount < sorted.size,
            )
        }
    }

    private fun resortActiveSearchEntries(
        newPrimaryId: Long?,
        newOrder: List<Long>,
    ) {
        val pinnedIds = sourcePreferences.pinnedSources.get()
        _state.update { current ->
            val refreshed = current.searchEntries.map { entry ->
                entry.copy(
                    isPrimary = entry.sourceId == newPrimaryId,
                    priorityRank = KuroSourcePriorityEngine.effectivePriorityRank(
                        sourceId = entry.sourceId,
                        primarySourceId = newPrimaryId,
                        customOrder = newOrder,
                    ),
                )
            }
            current.copy(
                searchEntries = sortSearchEntries(refreshed, newPrimaryId, newOrder, pinnedIds),
            )
        }
    }

    private fun sortSearchEntries(
        entries: List<KuroPrioritySearchEntry>,
        primarySourceId: Long?,
        customOrder: List<Long>,
        pinnedIds: Set<String>,
    ): List<KuroPrioritySearchEntry> {
        return entries.sortedWith(
            compareBy<KuroPrioritySearchEntry>(
                { entry -> entry.searchDisplayBucket() },
                { entry ->
                    KuroSourcePriorityEngine.rankKey(
                        entry.sourceId,
                        primarySourceId,
                        customOrder,
                        pinnedIds,
                    ).first
                },
                { entry ->
                    KuroSourcePriorityEngine.rankKey(
                        entry.sourceId,
                        primarySourceId,
                        customOrder,
                        pinnedIds,
                    ).second
                },
                { entry -> entry.sourceName.lowercase() },
            ),
        )
    }

    private fun KuroPrioritySearchEntry.searchDisplayBucket(): Int {
        return when (val st = status) {
            is KuroPrioritySearchStatus.Success -> if (st.mangas.isNotEmpty()) {
                if (isPrimary) 0 else 1
            } else {
                3
            }
            KuroPrioritySearchStatus.Loading -> if (isPrimary) 0 else 2
            is KuroPrioritySearchStatus.Error -> 3
        }
    }

    fun onMangaLongClick(manga: Manga, onHaptic: () -> Unit) {
        viewModelScope.launch(Dispatchers.IO) {
            val duplicates = getVisibleDuplicates(manga)
            when {
                manga.favorite -> setDialog(KuroStorefrontDialog.RemoveManga(manga))
                duplicates.isNotEmpty() -> {
                    setDialog(KuroStorefrontDialog.AddDuplicateManga(manga, duplicates))
                }
                else -> addFavorite(manga)
            }
            withContext(Dispatchers.Main) {
                onHaptic()
            }
        }
    }

    private suspend fun getVisibleDuplicates(manga: Manga): List<MangaWithChapterCount> {
        val hiddenIds = kuroSecretShelfManager.currentHiddenMangaIds(getLibraryManga)
        val duplicates = getDuplicateLibraryManga.invoke(manga)
        return if (hiddenIds.isEmpty()) duplicates else duplicates.filterNot { it.manga.id in hiddenIds }
    }

    fun changeMangaFavorite(manga: Manga) {
        appScope.launch {
            val update = if (manga.favorite) {
                manga.removeCovers(coverCache)
                MangaUpdate(manga.id) { favoriteAt = null }
            } else {
                setMangaDefaultChapterFlags.await(manga)
                addTracks.bindEnhancedTrackers(manga, sourceManager.getOrStub(manga.source))
                MangaUpdate(manga.id) { favoriteAt = Clock.System.now() }
            }
            updateManga.await(update)
        }
    }

    fun addFavorite(manga: Manga) {
        viewModelScope.launch {
            val categories = getAvailableCategories()
            val defaultCategoryId = libraryPreferences.defaultCategory.get()
            val defaultCategory = categories.find { it.id == defaultCategoryId.toLong() }

            when {
                defaultCategory != null -> {
                    moveMangaToCategories(manga, listOf(defaultCategory.id))
                    changeMangaFavorite(manga)
                }
                defaultCategoryId == 0 || categories.isEmpty() -> {
                    moveMangaToCategories(manga, emptyList())
                    changeMangaFavorite(manga)
                }
                else -> {
                    val preselectedIds = getCategories.await(manga.id).map { it.id }
                    setDialog(
                        KuroStorefrontDialog.ChangeMangaCategory(
                            manga = manga,
                            initialSelection = categories.mapAsCheckboxState { it.id in preselectedIds },
                        ),
                    )
                }
            }
        }
    }

    private suspend fun getAvailableCategories(): List<Category> {
        val stealth = kuroSecretShelfManager.currentFilterState()
        return getCategories.subscribe()
            .firstOrNull()
            ?.filterNot { it.isSystemCategory || stealth.isCategoryHidden(it.id) }
            .orEmpty()
    }

    fun moveMangaToCategories(manga: Manga, categoryIds: List<Long>) {
        viewModelScope.launch(Dispatchers.IO) {
            val stealth = kuroSecretShelfManager.currentFilterState()
            val preservedSecret = if (stealth.isActive && stealth.secretCategoryIds.isNotEmpty()) {
                getCategories.await(manga.id)
                    .map { it.id }
                    .filter { it in stealth.secretCategoryIds }
            } else {
                emptyList()
            }
            setMangaCategories.await(
                mangaId = manga.id,
                categoryIds = (categoryIds.filter { it != 0L } + preservedSecret).distinct(),
            )
        }
    }

    fun setDialog(dialog: KuroStorefrontDialog?) {
        _state.update { it.copy(dialog = dialog) }
    }
}
