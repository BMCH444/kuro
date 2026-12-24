package eu.kanade.tachiyomi.ui.kuro

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.binding
import dev.zacsweers.metrox.viewmodel.ViewModelKey
import eu.kanade.domain.kuro.KuroMood
import eu.kanade.domain.kuro.KuroMoodMatcher
import eu.kanade.domain.kuro.KuroReadingSessionStore
import eu.kanade.domain.kuro.KuroRecommendationEngine
import eu.kanade.domain.kuro.KuroRecommendationFeedbackStore
import eu.kanade.domain.kuro.KuroRecommendationPreferences
import eu.kanade.domain.kuro.KuroRecommendationUserData
import eu.kanade.domain.kuro.KuroRecommendedManga
import eu.kanade.tachiyomi.core.security.KuroSecretShelfManager
import eu.kanade.tachiyomi.data.kuro.KuroRecommendationDiscoverer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import tachiyomi.domain.chapter.model.Chapter
import tachiyomi.domain.history.interactor.GetHistory
import tachiyomi.domain.history.interactor.GetNextChapters
import tachiyomi.domain.library.model.LibraryManga
import tachiyomi.domain.manga.interactor.GetAllManga
import tachiyomi.domain.manga.interactor.GetLibraryManga
import tachiyomi.domain.manga.model.Manga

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
    private val getNextChapters: GetNextChapters,
    kuroSecretShelfManager: KuroSecretShelfManager,
) : ViewModel() {

    private val localMangaPool = MutableStateFlow<List<Manga>>(emptyList())
    private val moodState = MutableStateFlow<KuroMood?>(null)
    private val refreshSeed = MutableStateFlow(0)
    private val discoveringState = MutableStateFlow(false)
    private val discoverPageCounter = MutableStateFlow(1)

    private val _pick = MutableStateFlow<KuroPick?>(null)
    val pick: StateFlow<KuroPick?> = _pick.asStateFlow()
    private var pickJob: Job? = null

    private val _events = Channel<Event>(Channel.UNLIMITED)
    val events: Flow<Event> = _events.receiveAsFlow()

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
        moodState,
        refreshSeed,
        discoveringState,
    ) { enabled, excludeRead, mood, seed, isDiscovering ->
        ControlsSnapshot(
            enabled = enabled,
            excludeAlreadyRead = excludeRead,
            mood = mood,
            refreshSeed = seed,
            isDiscovering = isDiscovering,
        )
    }

    val state: StateFlow<KuroRecommendationsState> = combine(
        profileInputsFlow,
        uiControlFlow,
    ) { inputs, controls ->
        val unread = KuroMoodMatcher.unreadIn(inputs.library, controls.mood)
        if (!controls.enabled) {
            return@combine KuroRecommendationsState(
                isLoading = false,
                enabled = false,
                mood = controls.mood,
                unread = unread,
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
            mood = controls.mood,
            refreshSeed = controls.refreshSeed,
            limit = 40,
        )

        KuroRecommendationsState(
            isLoading = false,
            enabled = true,
            isDiscovering = controls.isDiscovering,
            items = items,
            mood = controls.mood,
            unread = unread,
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

    fun selectMood(mood: KuroMood) {
        moodState.update { if (it == mood) null else mood }
        pickJob?.cancel()
        _pick.value = null
    }

    fun pickFromLibrary() {
        val candidates = state.value.unread
        val picked = KuroMoodMatcher.pick(candidates, lastPickedId = _pick.value?.item?.id) ?: return
        pickJob?.cancel()
        pickJob = viewModelScope.launch {
            if (candidates.size > 1) {
                SHUFFLE_STEPS_MILLIS.forEach { step ->
                    val passing = KuroMoodMatcher.pick(candidates, lastPickedId = _pick.value?.item?.id) ?: picked
                    _pick.value = KuroPick(passing, isShuffling = true)
                    delay(step)
                }
            }
            _pick.value = KuroPick(picked, isShuffling = false)
        }
    }

    fun openNextChapter(mangaId: Long) {
        viewModelScope.launch {
            val chapter = getNextChapters.await(mangaId).firstOrNull()
            _events.send(Event.OpenChapter(chapter))
        }
    }

    sealed interface Event {
        data class OpenChapter(val chapter: Chapter?) : Event
    }

    private data class InputsSnapshot(
        val library: List<LibraryManga>,
        val history: List<tachiyomi.domain.history.model.HistoryWithRelations>,
        val sessions: List<eu.kanade.domain.kuro.KuroReadingSession>,
        val feedback: KuroRecommendationUserData,
        val allManga: List<Manga>,
    )

    private data class ControlsSnapshot(
        val enabled: Boolean,
        val excludeAlreadyRead: Boolean,
        val mood: KuroMood?,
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
    val mood: KuroMood? = null,
    val unread: List<LibraryManga> = emptyList(),
)

@Immutable
data class KuroPick(
    val item: LibraryManga,
    val isShuffling: Boolean,
)

private val SHUFFLE_STEPS_MILLIS = longArrayOf(60, 70, 85, 105, 130, 160, 200)
