package eu.kanade.tachiyomi.ui.kuro

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.binding
import dev.zacsweers.metrox.viewmodel.ViewModelKey
import eu.kanade.domain.kuro.KuroHomePreferences
import eu.kanade.domain.kuro.KuroHomeSection
import eu.kanade.domain.kuro.KuroRadarPrediction
import eu.kanade.domain.kuro.KuroReadingGoals
import eu.kanade.domain.kuro.KuroReadingSession
import eu.kanade.domain.kuro.KuroReadingSessionStore
import eu.kanade.domain.kuro.KuroRecommendationEngine
import eu.kanade.domain.kuro.KuroRecommendationFeedbackStore
import eu.kanade.domain.kuro.KuroRecommendationPreferences
import eu.kanade.domain.kuro.KuroRecommendationUserData
import eu.kanade.domain.kuro.KuroRecommendedManga
import eu.kanade.domain.kuro.KuroReleaseBucket
import eu.kanade.domain.kuro.KuroReleaseRadarEngine
import eu.kanade.domain.kuro.KuroStatsCalculator
import eu.kanade.domain.kuro.KuroStatsPreferences
import eu.kanade.tachiyomi.core.security.KuroSecretShelfManager
import kotlinx.coroutines.Dispatchers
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
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import tachiyomi.domain.chapter.interactor.GetChaptersByMangaId
import tachiyomi.domain.chapter.model.Chapter
import tachiyomi.domain.history.interactor.GetHistory
import tachiyomi.domain.history.interactor.GetNextChapters
import tachiyomi.domain.history.model.HistoryWithRelations
import tachiyomi.domain.library.model.LibraryManga
import tachiyomi.domain.manga.interactor.GetAllManga
import tachiyomi.domain.manga.interactor.GetLibraryManga
import tachiyomi.domain.manga.model.Manga
import kotlin.time.Clock
import kotlin.time.Duration.Companion.days

@Inject
@ViewModelKey
@ContributesIntoMap(AppScope::class, binding = binding<ViewModel>())
class KuroHomeViewModel(
    getLibraryManga: GetLibraryManga,
    getHistory: GetHistory,
    private val getNextChapters: GetNextChapters,
    private val getChaptersByMangaId: GetChaptersByMangaId,
    private val kuroHomePreferences: KuroHomePreferences,
    private val getAllManga: GetAllManga,
    private val kuroReadingSessionStore: KuroReadingSessionStore,
    private val kuroRecommendationFeedbackStore: KuroRecommendationFeedbackStore,
    private val kuroRecommendationPreferences: KuroRecommendationPreferences,
    private val kuroSecretShelfManager: KuroSecretShelfManager,
    kuroStatsPreferences: KuroStatsPreferences,
) : ViewModel() {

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
                ::KuroHomeLayoutState,
            )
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
        kuroSecretShelfManager.filterState,
    ) { rawLibrary, rawHistory, stealth ->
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
        LibrarySnapshot(
            library = library,
            history = history,
            hiddenMangaIds = hiddenIds,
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

    // Kept so the page is there at once each time it is shown again
    private var lastReadingPosition: ReadingPosition? = null

    private val readingPositionFlow: Flow<ReadingPosition?> = dataFlow
        .map { snapshot -> snapshot.recentHistory.map { HistoryEntry(it, snapshot.libraryById[it.mangaId]) } }
        .distinctUntilChanged()
        .mapLatest<List<HistoryEntry>, ReadingPosition?> { entries ->
            val nextChapters = entries.associate { (history) ->
                history.mangaId to getNextChapters
                    .await(history.mangaId, history.chapterId, onlyUnread = false)
                    .firstOrNull()
            }
            ReadingPosition(
                nextChapters = nextChapters,
                expectedChapter = if (nextChapters.values.all { it == null }) findExpectedChapter(entries) else null,
            )
        }
        .onEach { lastReadingPosition = it }
        .onStart { emit(lastReadingPosition) }

    private suspend fun findExpectedChapter(entries: List<HistoryEntry>): KuroRadarPrediction? {
        val libraryItems = entries.mapNotNull { it.libraryManga }
        return KuroReleaseRadarEngine
            .buildSchedule(
                library = libraryItems,
                chaptersByManga = libraryItems.associate { it.id to getChaptersByMangaId.await(it.id) },
            )
            .filter { it.daysUntilNext >= 0 && it.bucket != KuroReleaseBucket.IRREGULAR }
            .minByOrNull { it.predictedNextEpochMillis }
    }

    val state: StateFlow<KuroHomeState> = combine(
        dataFlow,
        _layoutState,
        recSignalsFlow,
        kuroStatsPreferences.dailyChapterGoal.changes(),
        readingPositionFlow,
    ) { snapshot, layout, rec, dailyChapterGoal, position ->
        if (position == null) KuroHomeState() else buildState(snapshot, layout, rec, dailyChapterGoal, position)
    }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), KuroHomeState())

    private fun readLayoutState(): KuroHomeLayoutState {
        return KuroHomeLayoutState(
            sectionOrder = kuroHomePreferences.sectionOrder.get(),
            hiddenSections = kuroHomePreferences.hiddenSections.get(),
        )
    }

    private fun buildState(
        snapshot: LibrarySnapshot,
        layout: KuroHomeLayoutState,
        rec: RecSnapshot,
        dailyChapterGoal: Int,
        position: ReadingPosition,
    ): KuroHomeState {
        val library = snapshot.library

        val unfinishedItems = snapshot.recentHistory.mapNotNull { history ->
            val nextChapter = position.nextChapters[history.mangaId] ?: return@mapNotNull null
            KuroContinueItem(
                history = history,
                libraryManga = snapshot.libraryById[history.mangaId],
                nextChapter = nextChapter,
            )
        }
        val newestChapterItem = unfinishedItems
            .filter { it.isNewChapter && Clock.System.now() - it.nextChapter.dateFetch < NEW_CHAPTER_LEADS_FOR }
            .maxByOrNull { it.nextChapter.dateFetch }
        val heroItem = (newestChapterItem ?: unfinishedItems.firstOrNull())
            .takeUnless { KuroHomeSection.HERO_WIDGET in layout.hiddenSections }

        val recentlyAdded = library
            .sortedByDescending { it.manga.favoriteAt?.toEpochMilliseconds() ?: 0L }
            .take(15)

        val visibleSessions = if (snapshot.hiddenMangaIds.isEmpty()) {
            rec.sessions
        } else {
            rec.sessions.filterNot { it.mangaId in snapshot.hiddenMangaIds }
        }
        val dailyGoal = if (KuroHomeSection.DAILY_GOAL !in layout.hiddenSections) {
            val stats = KuroStatsCalculator.calculate(
                libraryManga = library,
                history = snapshot.history,
                sessions = visibleSessions,
                totalReadDurationFromDb = 0L,
                sourceNames = emptyMap(),
                goals = KuroReadingGoals(dailyChapters = dailyChapterGoal),
            )
            KuroDailyGoal(
                chaptersRead = stats.todayChapters,
                target = dailyChapterGoal.coerceAtLeast(1),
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
                limit = RECOMMENDED_ITEMS,
            )
        } else {
            emptyList()
        }

        val hasReadNothing = snapshot.recentHistory.isEmpty()
        return KuroHomeState(
            isLoading = false,
            sections = layout.sectionOrder.filterNot { section ->
                section in layout.hiddenSections &&
                    // With nothing read yet there would be little else to show
                    !(section == KuroHomeSection.RECENTLY_ADDED && hasReadNothing)
            },
            heroItem = heroItem,
            isAllRead = unfinishedItems.isEmpty() && !hasReadNothing,
            expectedChapter = position.expectedChapter,
            dailyGoal = dailyGoal,
            continueReading = unfinishedItems.filterNot { it == heroItem }.take(CONTINUE_ITEMS),
            recentlyAdded = recentlyAdded,
            recommended = recommended,
            isLibraryEmpty = library.isEmpty(),
        )
    }

    fun toggleSectionVisibility(section: KuroHomeSection) {
        val current = _layoutState.value.hiddenSections
        val updated = if (section in current) current - section else current + section
        kuroHomePreferences.hiddenSections.set(updated)
        _layoutState.update { it.copy(hiddenSections = updated) }
    }

    fun moveSection(section: KuroHomeSection, offset: Int) {
        val order = _layoutState.value.sectionOrder.toMutableList()
        val target = order.indexOf(section) + offset
        if (target !in order.indices) return
        order.remove(section)
        order.add(target, section)
        kuroHomePreferences.sectionOrder.set(order)
        _layoutState.update { it.copy(sectionOrder = order) }
    }

    fun resetLayout() {
        kuroHomePreferences.resetLayout()
        _layoutState.value = KuroHomeLayoutState()
    }

    private data class LibrarySnapshot(
        val library: List<LibraryManga>,
        val history: List<HistoryWithRelations>,
        val hiddenMangaIds: Set<Long> = emptySet(),
    ) {
        val recentHistory = history.distinctBy { it.mangaId }.take(15)
        val libraryById = library.associateBy { it.id }
    }

    private data class HistoryEntry(
        val history: HistoryWithRelations,
        val libraryManga: LibraryManga?,
    )

    private data class ReadingPosition(
        val nextChapters: Map<Long, Chapter?>,
        val expectedChapter: KuroRadarPrediction?,
    )

    private data class RecSnapshot(
        val sessions: List<KuroReadingSession>,
        val feedback: KuroRecommendationUserData,
        val allManga: List<Manga>,
        val enabled: Boolean,
        val excludeAlreadyRead: Boolean,
    )
}

@Immutable
data class KuroHomeLayoutState(
    val sectionOrder: List<KuroHomeSection> = KuroHomeSection.entries,
    val hiddenSections: Set<KuroHomeSection> = KuroHomePreferences.HIDDEN_BY_DEFAULT,
)

@Immutable
data class KuroContinueItem(
    val history: HistoryWithRelations,
    val libraryManga: LibraryManga?,
    val nextChapter: Chapter,
) {
    /** Whether the user had read everything there was before this chapter came out. */
    val isNewChapter: Boolean
        get() = history.readAt != null && nextChapter.dateFetch > history.readAt!!

    val unreadCount: Int
        get() = libraryManga?.unreadCount?.toInt() ?: 0

    val readShare: Float?
        get() = libraryManga?.takeIf { it.totalChapters > 0 }?.let { it.readCount.toFloat() / it.totalChapters }
}

@Immutable
data class KuroDailyGoal(
    val chaptersRead: Int,
    val target: Int,
)

@Immutable
data class KuroHomeState(
    val isLoading: Boolean = true,
    val sections: List<KuroHomeSection> = emptyList(),
    val heroItem: KuroContinueItem? = null,
    val isAllRead: Boolean = false,
    val expectedChapter: KuroRadarPrediction? = null,
    val dailyGoal: KuroDailyGoal? = null,
    val continueReading: List<KuroContinueItem> = emptyList(),
    val recentlyAdded: List<LibraryManga> = emptyList(),
    val recommended: List<KuroRecommendedManga> = emptyList(),
    val isLibraryEmpty: Boolean = false,
)

private const val CONTINUE_ITEMS = 6
private const val RECOMMENDED_ITEMS = 3
private val NEW_CHAPTER_LEADS_FOR = 2.days
