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
import eu.kanade.domain.kuro.KuroSourceFeed
import eu.kanade.domain.kuro.KuroSourcePriorityEngine
import eu.kanade.domain.kuro.currentHiddenMangaIds
import eu.kanade.domain.kuro.hiddenMangaIdsFlow
import eu.kanade.domain.manga.interactor.UpdateManga
import eu.kanade.domain.source.interactor.GetEnabledSources
import eu.kanade.domain.source.interactor.GetIncognitoState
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
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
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
import tachiyomi.domain.source.service.SourceManager
import tachiyomi.source.local.isLocal
import java.util.concurrent.ConcurrentHashMap
import kotlin.time.Clock
import kotlin.time.Duration.Companion.seconds
import tachiyomi.domain.source.model.Source as DomainSource

enum class KuroStorefrontFeedMode {
    POPULAR,
    LATEST,
    FILTERED,
}

sealed interface KuroFeedError {
    data object SourceNotInstalled : KuroFeedError
    data object TimedOut : KuroFeedError
    data object FailedToLoad : KuroFeedError
    data class Custom(val message: String) : KuroFeedError

    companion object {
        fun fromThrowable(error: Throwable): KuroFeedError {
            return when (error) {
                is SourceNotInstalledException -> SourceNotInstalled
                is StorefrontTimeoutException -> TimedOut
                else -> error.message?.takeIf { it.isNotBlank() }?.let(::Custom) ?: FailedToLoad
            }
        }
    }
}

/** One feed as it is shown. */
@Immutable
data class KuroFeed(
    val items: List<Manga> = emptyList(),
    val isLoading: Boolean = false,
    val hasNext: Boolean = false,
    val error: KuroFeedError? = null,
)

/** Covers starting the app and a novel source's code on a slow phone, not only the site's answer. */
private val FEED_TIMEOUT = 60.seconds

/** Several sources share the page, so one that is slow should not hold it back for as long. */
private val MIXED_FEED_TIMEOUT = 25.seconds

private class StorefrontTimeoutException : IllegalStateException()

private class SourceNotInstalledException : IllegalStateException()

private const val ALL_SOURCES = -1L

/** Asking every source would be slow with many of them, so the page takes the first in the order of the user. */
private const val MIXED_SOURCES = 8

private class SourceSession(val key: Long, val filters: FilterList) {
    val feeds = ConcurrentHashMap<KuroStorefrontFeedMode, KuroSourceFeed<Manga>>()
    val shown = ConcurrentHashMap<KuroStorefrontFeedMode, KuroFeed>()
    val jobs = ConcurrentHashMap<KuroStorefrontFeedMode, Job>()
}

private data class PrioritizedSourceMeta(
    val browsesAll: Boolean,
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
    /** Whether the sources are mixed together, or only [primarySource] is shown. */
    val browsesAll: Boolean = false,
    val feeds: Map<KuroStorefrontFeedMode, KuroFeed> = emptyMap(),
    /** What each source last answered with, null for one that works. Those not asked yet are missing. */
    val sourceErrors: Map<Long, KuroFeedError?> = emptyMap(),
    val filters: FilterList = FilterList(),
    val displayMode: LibraryDisplayMode = LibraryDisplayMode.CompactGrid,
    val extensionUpdatesCount: Int = 0,
    val isUpdatingExtensions: Boolean = false,
    val genres: List<KuroCanonicalGenre> = emptyList(),
    val customPriorityOrder: List<Long> = emptyList(),
    val switcherOpen: Boolean = false,
    val dialog: KuroStorefrontDialog? = null,
) {
    val feed: KuroFeed = feeds[feedMode] ?: KuroFeed(isLoading = true)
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

    private val sessions = ConcurrentHashMap<Long, SourceSession>()
    private var session: SourceSession? = null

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
                            browsesAll = meta.browsesAll,
                            supportsLatest = when {
                                meta.browsesAll -> meta.sources.any { it.supportsLatest }
                                else -> primary?.supportsLatest == true
                            },
                            displayMode = displayMode,
                            extensionUpdatesCount = updatesCount,
                            customPriorityOrder = normalizedOrder,
                        )
                    }

                    if (primary == null) {
                        session = null
                        _state.update { it.copy(feeds = emptyMap()) }
                    } else {
                        val key = if (meta.browsesAll) ALL_SOURCES else primary.id
                        if (key != session?.key) openSession(key)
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
            combine(
                sourcePreferences.lastUsedSource.changes(),
                sourcePreferences.browsesAllSources(contentType).changes(),
                ::Pair,
            ),
        ) { sources, savedPrimaryId, customOrder, pinnedIds, (lastUsedId, browsesAll) ->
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
                browsesAll = browsesAll && sorted.size > 1,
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

    /** Shows the feeds of a source, or of all of them for [ALL_SOURCES], as they were left. */
    private suspend fun openSession(key: Long) {
        val source = if (key == ALL_SOURCES) null else sourceManager.getOrStub(key)
        val opened = sessions.getOrPut(key) {
            val filters = source?.let { runCatching { it.getFilterList() }.getOrNull() }
            SourceSession(key, filters ?: FilterList())
        }
        session = opened
        _state.update { current ->
            current.copy(
                feedMode = KuroStorefrontFeedMode.POPULAR,
                feeds = opened.shown.toMap(),
                filters = opened.filters,
                primaryHomeUrl = (source as? HttpSource)?.getHomeUrl(),
                isPrimaryConfigurable = source is ConfigurableSource,
            )
        }
        if (opened.shown[KuroStorefrontFeedMode.POPULAR] == null) loadFeed(KuroStorefrontFeedMode.POPULAR)
    }

    private fun loadFeed(mode: KuroStorefrontFeedMode) {
        val current = session ?: return
        val filters = _state.value.filters
        val feed = current.feeds.getOrPut(mode) {
            val sourceIds = if (current.key == ALL_SOURCES) {
                _state.value.priorityOrderedSources
                    .filter { mode != KuroStorefrontFeedMode.LATEST || it.supportsLatest }
                    .take(MIXED_SOURCES)
                    .map { it.id }
            } else {
                listOf(current.key)
            }
            KuroSourceFeed(
                sourceIds = sourceIds,
                titleOf = { it.title },
                loadPage = { sourceId, page -> loadPage(sourceId, mode, filters, page, sourceIds.size) },
            )
        }
        current.jobs[mode]?.cancel()
        current.jobs[mode] = viewModelScope.launch(Dispatchers.IO) {
            showFeed(current, mode) { it.copy(isLoading = true, error = null) }
            feed.loadMore().collect { snapshot ->
                val errors = snapshot.errors.mapValues { (_, error) -> error?.let(KuroFeedError::fromThrowable) }
                _state.update { it.copy(sourceErrors = it.sourceErrors + errors) }
                showFeed(current, mode) {
                    KuroFeed(
                        items = snapshot.items,
                        isLoading = true,
                        hasNext = snapshot.hasNext,
                        error = errors.values.firstOrNull { error -> error != null },
                    )
                }
            }
            showFeed(current, mode) { it.copy(isLoading = false) }
        }
    }

    private fun showFeed(shownSession: SourceSession, mode: KuroStorefrontFeedMode, change: (KuroFeed) -> KuroFeed) {
        val changed = change(shownSession.shown[mode] ?: KuroFeed())
        shownSession.shown[mode] = changed
        if (session === shownSession) _state.update { it.copy(feeds = it.feeds + (mode to changed)) }
    }

    private suspend fun loadPage(
        sourceId: Long,
        mode: KuroStorefrontFeedMode,
        filters: FilterList,
        page: Int,
        sourceCount: Int,
    ): KuroSourceFeed.Page<Manga> {
        val source = sourceManager.getOrStub(sourceId)
        if (source is StubSource) throw SourceNotInstalledException()
        val result = withTimeoutOrNull(if (sourceCount > 1) MIXED_FEED_TIMEOUT else FEED_TIMEOUT) {
            when (mode) {
                KuroStorefrontFeedMode.POPULAR -> source.getPopularManga(page)
                KuroStorefrontFeedMode.LATEST -> source.getLatestUpdates(page)
                KuroStorefrontFeedMode.FILTERED -> source.getSearchManga(page, "", filters)
            }
        } ?: throw StorefrontTimeoutException()
        val mangas = convertMangas(sourceId, result.mangas)
        val shownMangas = if (sourcePreferences.hideInLibraryItems.get()) mangas.filterNot { it.favorite } else mangas
        return KuroSourceFeed.Page(shownMangas, result.hasNextPage)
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
        _state.update { it.copy(feedMode = mode) }
        if (session?.shown?.get(mode) == null) loadFeed(mode)
    }

    fun retryActiveFeed() {
        val mode = _state.value.feedMode
        session?.feeds?.remove(mode)
        loadFeed(mode)
    }

    fun loadMore() {
        val current = _state.value
        if (current.feed.isLoading || !current.feed.hasNext) return
        loadFeed(current.feedMode)
    }

    fun openFilterSheet() {
        _state.update { it.copy(dialog = KuroStorefrontDialog.Filter) }
    }

    fun updateFilters(filters: FilterList) {
        _state.update { it.copy(filters = filters) }
    }

    fun resetFilters() {
        val source = _state.value.primarySource ?: return
        viewModelScope.launch {
            val defaults = runCatching { sourceManager.getOrStub(source.id).getFilterList() }.getOrDefault(FilterList())
            _state.update { it.copy(filters = defaults) }
        }
    }

    fun applyFilters() {
        _state.update { it.copy(feedMode = KuroStorefrontFeedMode.FILTERED) }
        session?.run {
            feeds.remove(KuroStorefrontFeedMode.FILTERED)
            shown.remove(KuroStorefrontFeedMode.FILTERED)
        }
        loadFeed(KuroStorefrontFeedMode.FILTERED)
    }

    fun toggleDisplayMode() {
        val next = when (_state.value.displayMode) {
            LibraryDisplayMode.List -> LibraryDisplayMode.CompactGrid
            else -> LibraryDisplayMode.List
        }
        sourcePreferences.sourceDisplayMode.set(next)
    }

    fun openSwitcher() {
        _state.update { it.copy(switcherOpen = true) }
    }

    fun closeSwitcher() {
        _state.update { it.copy(switcherOpen = false) }
    }

    fun selectAllSources() {
        sourcePreferences.browsesAllSources(_state.value.contentType).set(true)
        closeSwitcher()
    }

    fun selectPrimarySource(sourceId: Long) {
        val updatedOrder = KuroSourcePriorityEngine.promoteToPrimary(
            sourceId = sourceId,
            currentOrder = _state.value.customPriorityOrder,
        )
        val contentType = _state.value.contentType
        sourcePreferences.browsesAllSources(contentType).set(false)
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
    }

    fun resetPriorityOrder() {
        val primaryId = _state.value.primarySource?.id
        val resetList = if (primaryId != null) listOf(primaryId) else emptyList()
        sourcePreferences.sourcePriorityOrder(_state.value.contentType).set(resetList)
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
