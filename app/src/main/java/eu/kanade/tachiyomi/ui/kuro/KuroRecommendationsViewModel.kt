package eu.kanade.tachiyomi.ui.kuro

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.binding
import dev.zacsweers.metrox.viewmodel.ViewModelKey
import eu.kanade.domain.kuro.KuroReadingSessionStore
import eu.kanade.domain.kuro.KuroRecommendationEngine
import eu.kanade.domain.kuro.KuroRecommendationFeedbackStore
import eu.kanade.domain.kuro.KuroRecommendationFilters
import eu.kanade.domain.kuro.KuroRecommendationPreferences
import eu.kanade.domain.kuro.KuroRecommendationUserData
import eu.kanade.domain.kuro.KuroRecommendedManga
import eu.kanade.tachiyomi.core.security.KuroSecretShelfManager
import eu.kanade.tachiyomi.data.kuro.KuroRecommendationDiscoverer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import tachiyomi.domain.history.interactor.GetHistory
import tachiyomi.domain.manga.interactor.GetAllManga
import tachiyomi.domain.manga.interactor.GetLibraryManga
import tachiyomi.domain.manga.model.Manga
import tachiyomi.domain.manga.model.MangaStatus

@Inject
@ViewModelKey
@ContributesIntoMap(AppScope::class, binding = binding<ViewModel>())
class KuroRecommendationsViewModel(
    getLibraryManga: GetLibraryManga,
    getHistory: GetHistory,
    private val getAllManga: GetAllManga,
    private val kuroReadingSessionStore: KuroReadingSessionStore,
    private val feedbackStore: KuroRecommendationFeedbackStore,
    private val preferences: KuroRecommendationPreferences,
    private val discoverer: KuroRecommendationDiscoverer,
    kuroSecretShelfManager: KuroSecretShelfManager,
) : ViewModel() {

    private val localMangaPool = MutableStateFlow<List<Manga>>(emptyList())
    private val filterState = MutableStateFlow(KuroRecommendationFilters())
    private val refreshSeed = MutableStateFlow(0)
    private val discoveringState = MutableStateFlow(false)
    private val discoverPageCounter = MutableStateFlow(1)

    init {
        refreshLocalPool()
    }

    private val profileInputsFlow = combine(
        getLibraryManga.subscribe().catch { emit(emptyList()) },
        getHistory.subscribe("").catch { emit(emptyList()) },
        combine(kuroReadingSessionStore.sessions, feedbackStore.state, ::Pair),
        localMangaPool,
        kuroSecretShelfManager.filterState,
    ) { rawLibrary, rawHistory, (rawSessions, feedback), rawAllManga, stealth ->
        val hiddenIds = if (!stealth.isActive) {
            emptySet()
        } else {
            val fromCats = rawLibrary
                .filter { item -> item.categories.any { it in stealth.secretCategoryIds } }
                .mapTo(HashSet()) { it.id }
            stealth.secretMangaIds + fromCats
        }
        InputsSnapshot(
            library = if (hiddenIds.isEmpty()) rawLibrary else rawLibrary.filterNot { it.id in hiddenIds },
            history = if (hiddenIds.isEmpty()) rawHistory else rawHistory.filterNot { it.mangaId in hiddenIds },
            sessions = if (hiddenIds.isEmpty()) rawSessions else rawSessions.filterNot { it.mangaId in hiddenIds },
            feedback = feedback,
            allManga = if (hiddenIds.isEmpty()) rawAllManga else rawAllManga.filterNot { it.id in hiddenIds },
        )
    }

    private val uiControlFlow = combine(
        preferences.recommendationsEnabled.changes(),
        preferences.excludeAlreadyRead.changes(),
        filterState,
        refreshSeed,
        discoveringState,
    ) { enabled, excludeRead, filters, seed, isDiscovering ->
        ControlsSnapshot(
            enabled = enabled,
            excludeAlreadyRead = excludeRead,
            filters = filters,
            refreshSeed = seed,
            isDiscovering = isDiscovering,
        )
    }

    val state: StateFlow<KuroRecommendationsState> = combine(
        profileInputsFlow,
        uiControlFlow,
    ) { inputs, controls ->
        if (!controls.enabled) {
            return@combine KuroRecommendationsState(
                isLoading = false,
                enabled = false,
                isDiscovering = controls.isDiscovering,
                filters = controls.filters,
            )
        }

        val profile = KuroRecommendationEngine.buildTasteProfile(
            library = inputs.library,
            history = inputs.history,
            sessions = inputs.sessions,
            feedback = inputs.feedback,
        )

        val items = KuroRecommendationEngine.recommendForUser(
            profile = profile,
            allLocalManga = inputs.allManga,
            library = inputs.library,
            history = inputs.history,
            feedback = inputs.feedback,
            excludeAlreadyRead = controls.excludeAlreadyRead,
            filters = controls.filters,
            refreshSeed = controls.refreshSeed,
            limit = 40,
        )

        val availableGenres = inputs.allManga
            .flatMap { it.genre.orEmpty() }
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinct()
            .sorted()

        val availableStatuses = inputs.allManga
            .map { it.status }
            .distinct()
            .sortedBy { it.code }

        KuroRecommendationsState(
            isLoading = false,
            enabled = true,
            isDiscovering = controls.isDiscovering,
            items = items,
            filters = controls.filters,
            availableGenres = availableGenres,
            availableStatuses = availableStatuses,
            topProfileGenres = profile.genreWeights.entries
                .sortedByDescending { it.value }
                .take(4)
                .map { it.key },
        )
    }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), KuroRecommendationsState())

    fun refreshLocalPool() {
        viewModelScope.launch(Dispatchers.IO) {
            localMangaPool.value = runCatching { getAllManga.await() }.getOrDefault(emptyList())
        }
    }

    fun shuffleRecommendations() {
        val visibleIds = state.value.items.take(8).map { it.manga.id }
        feedbackStore.recordImpressions(visibleIds)
        refreshSeed.update { it + 1 }
    }

    fun discoverMore(onFinished: (Result<Int>) -> Unit) {
        if (discoveringState.value) return
        discoveringState.value = true
        viewModelScope.launch {
            try {
                val nextPage = discoverPageCounter.value
                val result = discoverer.discoverLocalCandidates(pageOffset = nextPage)
                discoverPageCounter.value = nextPage + 1
                if (result.getOrDefault(0) > 0) {
                    localMangaPool.value = runCatching { getAllManga.await() }.getOrDefault(emptyList())
                }
                onFinished(result)
            } finally {
                discoveringState.value = false
            }
        }
    }

    fun toggleLike(mangaId: Long) {
        feedbackStore.toggleLike(mangaId)
    }

    fun toggleDislike(mangaId: Long) {
        feedbackStore.toggleDislike(mangaId)
    }

    fun setRating(mangaId: Long, stars: Int) {
        feedbackStore.setRating(mangaId, stars)
    }

    fun setGenreFilter(genre: String?) {
        filterState.update { it.copy(genre = genre) }
    }

    fun setStatusFilter(status: MangaStatus?) {
        filterState.update { it.copy(status = status) }
    }

    fun setMinMatchFilter(minMatch: Int) {
        filterState.update { it.copy(minMatchPercent = minMatch) }
    }

    fun setMinStarsFilter(minStars: Int) {
        filterState.update { it.copy(minRatingStars = minStars) }
    }

    fun clearFilters() {
        filterState.value = KuroRecommendationFilters()
    }

    private data class InputsSnapshot(
        val library: List<tachiyomi.domain.library.model.LibraryManga>,
        val history: List<tachiyomi.domain.history.model.HistoryWithRelations>,
        val sessions: List<eu.kanade.domain.kuro.KuroReadingSession>,
        val feedback: KuroRecommendationUserData,
        val allManga: List<Manga>,
    )

    private data class ControlsSnapshot(
        val enabled: Boolean,
        val excludeAlreadyRead: Boolean,
        val filters: KuroRecommendationFilters,
        val refreshSeed: Int,
        val isDiscovering: Boolean,
    )
}

@Immutable
data class KuroRecommendationsState(
    val isLoading: Boolean = true,
    val enabled: Boolean = true,
    val isDiscovering: Boolean = false,
    val items: List<KuroRecommendedManga> = emptyList(),
    val filters: KuroRecommendationFilters = KuroRecommendationFilters(),
    val availableGenres: List<String> = emptyList(),
    val availableStatuses: List<MangaStatus> = emptyList(),
    val topProfileGenres: List<String> = emptyList(),
)
