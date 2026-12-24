package eu.kanade.tachiyomi.ui.kuro

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.binding
import dev.zacsweers.metrox.viewmodel.ViewModelKey
import eu.kanade.domain.kuro.KuroCoverSize
import eu.kanade.domain.kuro.KuroFeaturePreferences
import eu.kanade.domain.kuro.KuroHomeDisplayMode
import eu.kanade.domain.kuro.KuroHomePreferences
import eu.kanade.domain.kuro.KuroHomeSection
import eu.kanade.domain.kuro.KuroReadingGoals
import eu.kanade.domain.kuro.KuroReadingSession
import eu.kanade.domain.kuro.KuroReadingSessionStore
import eu.kanade.domain.kuro.KuroRecommendationEngine
import eu.kanade.domain.kuro.KuroRecommendationFeedbackStore
import eu.kanade.domain.kuro.KuroRecommendationPreferences
import eu.kanade.domain.kuro.KuroRecommendationUserData
import eu.kanade.domain.kuro.KuroRecommendedManga
import eu.kanade.domain.kuro.KuroStatsCalculator
import eu.kanade.domain.kuro.KuroStatsPreferences
import eu.kanade.tachiyomi.core.security.KuroSecretShelfManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import tachiyomi.domain.category.interactor.GetCategories
import tachiyomi.domain.category.model.Category
import tachiyomi.domain.chapter.model.Chapter
import tachiyomi.domain.history.interactor.GetHistory
import tachiyomi.domain.history.interactor.GetNextChapters
import tachiyomi.domain.history.model.HistoryWithRelations
import tachiyomi.domain.library.model.LibraryManga
import tachiyomi.domain.manga.interactor.GetAllManga
import tachiyomi.domain.manga.interactor.GetLibraryManga
import tachiyomi.domain.manga.model.Manga
import tachiyomi.domain.manga.model.MangaStatus
import tachiyomi.domain.source.service.SourceManager

@Inject
@ViewModelKey
@ContributesIntoMap(AppScope::class, binding = binding<ViewModel>())
class KuroHomeViewModel(
    getLibraryManga: GetLibraryManga,
    getHistory: GetHistory,
    getCategories: GetCategories,
    private val getNextChapters: GetNextChapters,
    private val sourceManager: SourceManager,
    private val kuroHomePreferences: KuroHomePreferences,
    private val getAllManga: GetAllManga,
    private val kuroReadingSessionStore: KuroReadingSessionStore,
    private val kuroRecommendationFeedbackStore: KuroRecommendationFeedbackStore,
    private val kuroRecommendationPreferences: KuroRecommendationPreferences,
    private val kuroSecretShelfManager: KuroSecretShelfManager,
    kuroFeaturePreferences: KuroFeaturePreferences,
    kuroStatsPreferences: KuroStatsPreferences,
) : ViewModel() {

    private val _events = Channel<Event>(Channel.UNLIMITED)
    val events: Flow<Event> = _events.receiveAsFlow()

    private val searchQuery = MutableStateFlow<String?>(null)
    private val filterCriteria = MutableStateFlow(FilterCriteria())
    private val selectedCategoryId = MutableStateFlow<Long?>(null)
    private val localMangaPool = MutableStateFlow<List<Manga>>(emptyList())

    private val _layoutState = MutableStateFlow(readLayoutState())
    val layoutState: StateFlow<KuroHomeLayoutState> = _layoutState.asStateFlow()

    init {
        refreshLocalPool()
        // Keep layout in sync with external changes (e.g. Vault restore).
        viewModelScope.launch {
            combine(
                kuroHomePreferences.sectionOrder.changes(),
                kuroHomePreferences.hiddenSections.changes(),
                kuroHomePreferences.displayMode.changes(),
                kuroHomePreferences.coverSize.changes(),
            ) { order, hidden, mode, size ->
                KuroHomeLayoutState(
                    sectionOrder = order,
                    hiddenSections = hidden,
                    displayMode = mode,
                    coverSize = size,
                )
            }
                .catch { }
                .collect { _layoutState.value = it }
        }
    }

    private fun refreshLocalPool() {
        viewModelScope.launch(Dispatchers.IO) {
            localMangaPool.value = runCatching { getAllManga.await() }.getOrElse { emptyList() }
        }
    }

    private val dataFlow = combine(
        getLibraryManga.subscribe().catch { emit(emptyList()) },
        getHistory.subscribe("").catch { emit(emptyList()) },
        getCategories.subscribe().catch { emit(emptyList()) },
        kuroSecretShelfManager.filterState,
    ) { rawLibrary, rawHistory, rawCategories, stealth ->
        val hiddenIds = if (!stealth.isActive) {
            emptySet()
        } else {
            val fromCats = rawLibrary
                .filter { item -> item.categories.any { it in stealth.secretCategoryIds } }
                .mapTo(HashSet()) { it.id }
            stealth.secretMangaIds + fromCats
        }
        val library = if (hiddenIds.isEmpty()) rawLibrary else rawLibrary.filterNot { it.id in hiddenIds }
        val history = if (hiddenIds.isEmpty()) rawHistory else rawHistory.filterNot { it.mangaId in hiddenIds }
        val categories = rawCategories
            .filterNot { it.isSystemCategory || stealth.isCategoryHidden(it.id) }
            .sortedBy { it.order }

        val sourceIds = library.map { it.manga.source }.distinct()
        val resolvedSources = sourceIds.associateWith { id ->
            runCatching { sourceManager.getOrStub(id) }.getOrNull()
        }
        val sourceNames = resolvedSources
            .mapNotNull { (id, src) -> src?.let { id to it.name } }
            .toMap()
        val sourceLanguages = resolvedSources
            .mapNotNull { (id, src) -> src?.let { id to it.language } }
            .toMap()
        LibrarySnapshot(
            library = library,
            history = history,
            categories = categories,
            sourceNames = sourceNames,
            sourceLanguages = sourceLanguages,
            hiddenMangaIds = hiddenIds,
        )
    }

    private val queryFlow = combine(
        searchQuery,
        filterCriteria,
        selectedCategoryId,
    ) { query, filters, categoryId ->
        QueryConfig(
            searchQuery = query,
            filters = filters,
            selectedCategoryId = categoryId,
        )
    }

    private val recSignalsFlow = combine(
        kuroReadingSessionStore.sessions,
        kuroRecommendationFeedbackStore.state,
        localMangaPool,
        kuroRecommendationPreferences.recommendationsEnabled.changes(),
        combine(
            kuroRecommendationPreferences.showOnHome.changes(),
            kuroRecommendationPreferences.excludeAlreadyRead.changes(),
            ::Pair,
        ),
    ) { sessions, feedback, allManga, recEnabled, (showOnHome, excludeRead) ->
        RecSnapshot(
            sessions = sessions,
            feedback = feedback,
            allManga = allManga,
            enabled = recEnabled && showOnHome,
            excludeAlreadyRead = excludeRead,
        )
    }

    // Kept so the resume button does not lose its chapter each time the page is shown again
    private var lastNextChapterNumbers = emptyMap<Long, Double?>()

    private val nextChapterNumbersFlow = dataFlow
        .map { snapshot -> snapshot.recentHistory.take(HERO_ITEMS).map { it.mangaId to it.chapterId } }
        .distinctUntilChanged()
        .mapLatest { entries ->
            entries.associate { (mangaId, chapterId) ->
                val nextChapter = getNextChapters.await(mangaId, chapterId, onlyUnread = false).firstOrNull()
                mangaId to nextChapter?.chapterNumber
            }
        }
        .onEach { lastNextChapterNumbers = it }
        .onStart { emit(lastNextChapterNumbers) }

    private val homeOptionsFlow = combine(
        kuroFeaturePreferences.rouletteEnabled.changes(),
        kuroStatsPreferences.dailyChapterGoal.changes(),
        nextChapterNumbersFlow,
        ::HomeOptions,
    )

    val state: StateFlow<KuroHomeState> = combine(
        dataFlow,
        _layoutState,
        queryFlow,
        recSignalsFlow,
        homeOptionsFlow,
    ) { snapshot, layout, queryCfg, rec, options ->
        buildState(snapshot, layout, queryCfg, rec, options)
    }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), KuroHomeState())

    private fun readLayoutState(): KuroHomeLayoutState {
        return KuroHomeLayoutState(
            sectionOrder = kuroHomePreferences.sectionOrder.get(),
            hiddenSections = kuroHomePreferences.hiddenSections.get(),
            displayMode = kuroHomePreferences.displayMode.get(),
            coverSize = kuroHomePreferences.coverSize.get(),
        )
    }

    private fun buildState(
        snapshot: LibrarySnapshot,
        layout: KuroHomeLayoutState,
        queryCfg: QueryConfig,
        rec: RecSnapshot,
        options: HomeOptions,
    ): KuroHomeState {
        val library = snapshot.library
        val libraryById = library.associateBy { it.id }

        val continueItems = snapshot.recentHistory
            .map { h ->
                val libManga = libraryById[h.mangaId]
                val srcName = libManga?.let { snapshot.sourceNames[it.manga.source] } ?: ""
                KuroContinueItem(
                    history = h,
                    libraryManga = libManga,
                    sourceName = srcName,
                    nextChapterNumber = options.nextChapterNumbers[h.mangaId],
                )
            }

        val heroItems = if (KuroHomeSection.HERO_WIDGET in layout.hiddenSections) {
            emptyList()
        } else {
            continueItems.take(HERO_ITEMS)
        }

        val recentlyAdded = library
            .sortedByDescending { it.manga.favoriteAt?.toEpochMilliseconds() ?: 0L }
            .take(15)

        val validCategoryId = queryCfg.selectedCategoryId?.takeIf { id ->
            snapshot.categories.any { it.id == id }
        }
        val favorites = library
            .let { list ->
                if (validCategoryId != null) {
                    list.filter { validCategoryId in it.categories }
                } else {
                    list
                }
            }
            .sortedBy { it.manga.title.lowercase() }

        val genres = library
            .flatMap { it.manga.genre.orEmpty() }
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinct()
            .sorted()

        val statuses = library
            .map { it.manga.status }
            .distinct()
            .sortedBy { it.code }

        val languages = library
            .mapNotNull { item ->
                val lang = item.manga.language?.takeIf { it.isNotBlank() }
                    ?: snapshot.sourceLanguages[item.manga.source]?.takeIf { it.isNotBlank() }
                lang?.lowercase()
            }
            .distinct()
            .sorted()

        val sourceOptions = library
            .map { it.manga.source }
            .distinct()
            .map { id ->
                KuroSourceOption(
                    id = id,
                    name = snapshot.sourceNames[id] ?: id.toString(),
                )
            }
            .sortedBy { it.name.lowercase() }

        val q = queryCfg.searchQuery?.trim().orEmpty()
        val f = queryCfg.filters
        val isSearchActive = q.isNotEmpty() || f.hasAny
        val searchResults = if (isSearchActive) {
            library
                .filter { item ->
                    val manga = item.manga
                    val matchesQuery = if (q.isEmpty()) {
                        true
                    } else {
                        manga.title.contains(q, ignoreCase = true) ||
                            manga.author.orEmpty().contains(q, ignoreCase = true) ||
                            manga.artist.orEmpty().contains(q, ignoreCase = true) ||
                            manga.genre.orEmpty().any { it.contains(q, ignoreCase = true) } ||
                            snapshot.sourceNames[manga.source].orEmpty().contains(q, ignoreCase = true)
                    }
                    val matchesGenre = f.genre == null ||
                        manga.genre.orEmpty().any { it.equals(f.genre, ignoreCase = true) }
                    val matchesStatus = f.status == null || manga.status == f.status
                    val itemLang = manga.language?.takeIf { it.isNotBlank() }
                        ?: snapshot.sourceLanguages[manga.source]
                    val matchesLanguage = f.language == null ||
                        itemLang?.equals(f.language, ignoreCase = true) == true
                    val matchesSource = f.sourceId == null || manga.source == f.sourceId
                    matchesQuery && matchesGenre && matchesStatus && matchesLanguage && matchesSource
                }
                .sortedBy { it.manga.title.lowercase() }
        } else {
            emptyList()
        }

        val visibleSessions = if (snapshot.hiddenMangaIds.isEmpty()) {
            rec.sessions
        } else {
            rec.sessions.filterNot { it.mangaId in snapshot.hiddenMangaIds }
        }
        val showsDailyGoal = !isSearchActive && KuroHomeSection.DAILY_GOAL !in layout.hiddenSections
        val dailyGoal = if (showsDailyGoal) {
            val stats = KuroStatsCalculator.calculate(
                libraryManga = library,
                history = snapshot.history,
                sessions = visibleSessions,
                totalReadDurationFromDb = 0L,
                sourceNames = emptyMap(),
                goals = KuroReadingGoals(dailyChapters = options.dailyChapterGoal),
            )
            KuroDailyGoal(
                chaptersRead = stats.todayChapters,
                target = options.dailyChapterGoal.coerceAtLeast(1),
                streakDays = stats.currentStreakDays,
            )
        } else {
            null
        }

        val recommended = if (rec.enabled) {
            val visiblePool = if (snapshot.hiddenMangaIds.isEmpty()) {
                rec.allManga
            } else {
                rec.allManga.filterNot { it.id in snapshot.hiddenMangaIds }
            }
            val pool = visiblePool.ifEmpty { library.map { it.manga } }
            val profile = KuroRecommendationEngine.buildTasteProfile(
                library = library,
                history = snapshot.history,
                sessions = visibleSessions,
                feedback = rec.feedback,
            )
            KuroRecommendationEngine.recommendForUser(
                profile = profile,
                allLocalManga = pool,
                library = library,
                history = snapshot.history,
                feedback = rec.feedback,
                excludeAlreadyRead = rec.excludeAlreadyRead,
                limit = 12,
            )
        } else {
            emptyList()
        }

        return KuroHomeState(
            isLoading = false,
            displayMode = layout.displayMode,
            coverSize = layout.coverSize,
            sectionOrder = layout.sectionOrder,
            hiddenSections = layout.hiddenSections,
            searchQuery = queryCfg.searchQuery,
            selectedGenre = f.genre,
            selectedStatus = f.status,
            selectedLanguage = f.language,
            selectedSourceId = f.sourceId,
            selectedCategoryId = validCategoryId,
            availableGenres = genres,
            availableStatuses = statuses,
            availableLanguages = languages,
            availableSources = sourceOptions,
            categories = snapshot.categories,
            heroItems = heroItems,
            dailyGoal = dailyGoal,
            continueReading = continueItems.drop(heroItems.size),
            recentlyAdded = recentlyAdded,
            favorites = favorites,
            recommendationsEnabled = rec.enabled,
            rouletteEnabled = options.rouletteEnabled,
            recommended = recommended,
            searchResults = searchResults,
            totalInLibrary = library.size,
            sourceNames = snapshot.sourceNames,
        )
    }

    fun updateSearchQuery(query: String?) {
        searchQuery.value = query
    }

    fun setGenreFilter(genre: String?) {
        filterCriteria.update { it.copy(genre = genre) }
    }

    fun setStatusFilter(status: MangaStatus?) {
        filterCriteria.update { it.copy(status = status) }
    }

    fun setLanguageFilter(language: String?) {
        filterCriteria.update { it.copy(language = language) }
    }

    fun setSourceFilter(sourceId: Long?) {
        filterCriteria.update { it.copy(sourceId = sourceId) }
    }

    fun clearFilters() {
        filterCriteria.value = FilterCriteria()
    }

    fun selectCategory(categoryId: Long?) {
        selectedCategoryId.value = categoryId
    }

    fun setDisplayMode(mode: KuroHomeDisplayMode) {
        kuroHomePreferences.displayMode.set(mode)
        _layoutState.update { it.copy(displayMode = mode) }
    }

    fun setCoverSize(size: KuroCoverSize) {
        kuroHomePreferences.coverSize.set(size)
        _layoutState.update { it.copy(coverSize = size) }
    }

    fun toggleSectionVisibility(section: KuroHomeSection) {
        val current = _layoutState.value.hiddenSections
        val updated = if (section in current) current - section else current + section
        kuroHomePreferences.hiddenSections.set(updated)
        _layoutState.update { it.copy(hiddenSections = updated) }
    }

    fun moveSectionUp(section: KuroHomeSection) {
        val current = _layoutState.value.sectionOrder.toMutableList()
        val index = current.indexOf(section)
        if (index > 0) {
            current.removeAt(index)
            current.add(index - 1, section)
            kuroHomePreferences.sectionOrder.set(current)
            _layoutState.update { it.copy(sectionOrder = current) }
        }
    }

    fun moveSectionDown(section: KuroHomeSection) {
        val current = _layoutState.value.sectionOrder.toMutableList()
        val index = current.indexOf(section)
        if (index in 0 until current.lastIndex) {
            current.removeAt(index)
            current.add(index + 1, section)
            kuroHomePreferences.sectionOrder.set(current)
            _layoutState.update { it.copy(sectionOrder = current) }
        }
    }

    fun resetLayout() {
        kuroHomePreferences.resetLayout()
        _layoutState.value = KuroHomeLayoutState()
    }

    fun toggleRecommendationLike(mangaId: Long) {
        kuroRecommendationFeedbackStore.toggleLike(mangaId)
    }

    fun toggleRecommendationDislike(mangaId: Long) {
        kuroRecommendationFeedbackStore.toggleDislike(mangaId)
    }

    fun refreshRecommendationsPool() {
        refreshLocalPool()
    }

    fun openNextChapter(mangaId: Long, chapterId: Long? = null) {
        viewModelScope.launch {
            val chapters = if (chapterId != null) {
                getNextChapters.await(mangaId, chapterId, onlyUnread = false)
            } else {
                getNextChapters.await(mangaId, onlyUnread = true)
                    .ifEmpty { getNextChapters.await(mangaId, onlyUnread = false) }
            }
            _events.send(Event.OpenChapter(chapters.firstOrNull()))
        }
    }

    private data class LibrarySnapshot(
        val library: List<LibraryManga>,
        val history: List<HistoryWithRelations>,
        val categories: List<Category>,
        val sourceNames: Map<Long, String>,
        val sourceLanguages: Map<Long, String>,
        val hiddenMangaIds: Set<Long> = emptySet(),
    ) {
        val recentHistory = history.distinctBy { it.mangaId }.take(15)
    }

    private data class HomeOptions(
        val rouletteEnabled: Boolean,
        val dailyChapterGoal: Int,
        val nextChapterNumbers: Map<Long, Double?>,
    )

    private data class FilterCriteria(
        val genre: String? = null,
        val status: MangaStatus? = null,
        val language: String? = null,
        val sourceId: Long? = null,
    ) {
        val hasAny: Boolean
            get() = genre != null || status != null || language != null || sourceId != null
    }

    private data class QueryConfig(
        val searchQuery: String?,
        val filters: FilterCriteria,
        val selectedCategoryId: Long?,
    )

    private data class RecSnapshot(
        val sessions: List<KuroReadingSession>,
        val feedback: KuroRecommendationUserData,
        val allManga: List<Manga>,
        val enabled: Boolean,
        val excludeAlreadyRead: Boolean,
    )

    sealed interface Event {
        data class OpenChapter(val chapter: Chapter?) : Event
    }
}

@Immutable
data class KuroHomeLayoutState(
    val sectionOrder: List<KuroHomeSection> = KuroHomeSection.entries,
    val hiddenSections: Set<KuroHomeSection> = emptySet(),
    val displayMode: KuroHomeDisplayMode = KuroHomeDisplayMode.GRID,
    val coverSize: KuroCoverSize = KuroCoverSize.MEDIUM,
)

@Immutable
data class KuroContinueItem(
    val history: HistoryWithRelations,
    val libraryManga: LibraryManga?,
    val sourceName: String,
    val nextChapterNumber: Double?,
)

@Immutable
data class KuroDailyGoal(
    val chaptersRead: Int,
    val target: Int,
    val streakDays: Int,
)

@Immutable
data class KuroSourceOption(
    val id: Long,
    val name: String,
)

@Immutable
data class KuroHomeState(
    val isLoading: Boolean = true,
    val displayMode: KuroHomeDisplayMode = KuroHomeDisplayMode.GRID,
    val coverSize: KuroCoverSize = KuroCoverSize.MEDIUM,
    val sectionOrder: List<KuroHomeSection> = KuroHomeSection.entries,
    val hiddenSections: Set<KuroHomeSection> = emptySet(),
    val searchQuery: String? = null,
    val selectedGenre: String? = null,
    val selectedStatus: MangaStatus? = null,
    val selectedLanguage: String? = null,
    val selectedSourceId: Long? = null,
    val selectedCategoryId: Long? = null,
    val availableGenres: List<String> = emptyList(),
    val availableStatuses: List<MangaStatus> = emptyList(),
    val availableLanguages: List<String> = emptyList(),
    val availableSources: List<KuroSourceOption> = emptyList(),
    val categories: List<Category> = emptyList(),
    val heroItems: List<KuroContinueItem> = emptyList(),
    val dailyGoal: KuroDailyGoal? = null,
    val continueReading: List<KuroContinueItem> = emptyList(),
    val recentlyAdded: List<LibraryManga> = emptyList(),
    val favorites: List<LibraryManga> = emptyList(),
    val recommendationsEnabled: Boolean = false,
    val rouletteEnabled: Boolean = true,
    val recommended: List<KuroRecommendedManga> = emptyList(),
    val searchResults: List<LibraryManga> = emptyList(),
    val totalInLibrary: Int = 0,
    val sourceNames: Map<Long, String> = emptyMap(),
) {
    val activeFilterCount: Int
        get() = listOfNotNull(selectedGenre, selectedStatus, selectedLanguage, selectedSourceId).size

    val isSearchOrFilterActive: Boolean
        get() = !searchQuery.isNullOrBlank() || activeFilterCount > 0

    val visibleSections: List<KuroHomeSection>
        get() = sectionOrder.filterNot { it in hiddenSections }
}

private const val HERO_ITEMS = 4
