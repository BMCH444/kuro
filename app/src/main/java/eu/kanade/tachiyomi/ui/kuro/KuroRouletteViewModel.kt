package eu.kanade.tachiyomi.ui.kuro

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.binding
import dev.zacsweers.metrox.viewmodel.ViewModelKey
import eu.kanade.domain.kuro.KuroMoodShelfType
import eu.kanade.domain.kuro.KuroRouletteEngine
import eu.kanade.domain.kuro.KuroRouletteFilter
import eu.kanade.domain.kuro.KuroUpNextQueueStore
import eu.kanade.tachiyomi.core.security.KuroSecretShelfManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import tachiyomi.domain.chapter.model.Chapter
import tachiyomi.domain.history.interactor.GetNextChapters
import tachiyomi.domain.library.model.LibraryManga
import tachiyomi.domain.manga.interactor.GetLibraryManga

@Immutable
data class KuroRouletteState(
    val isLoading: Boolean = true,
    val filter: KuroRouletteFilter = KuroRouletteFilter(),
    val availableGenres: List<String> = emptyList(),
    val candidates: List<LibraryManga> = emptyList(),
    val currentDisplayItem: LibraryManga? = null,
    val isSpinning: Boolean = false,
    val spinTick: Int = 0,
    val landedCount: Int = 0,
)

@Inject
@ViewModelKey
@ContributesIntoMap(AppScope::class, binding = binding<ViewModel>())
class KuroRouletteViewModel(
    getLibraryManga: GetLibraryManga,
    private val getNextChapters: GetNextChapters,
    kuroUpNextQueueStore: KuroUpNextQueueStore,
    kuroSecretShelfManager: KuroSecretShelfManager,
) : ViewModel() {

    private val _events = Channel<Event>(Channel.UNLIMITED)
    val events: Flow<Event> = _events.receiveAsFlow()

    private val filterState = MutableStateFlow(KuroRouletteFilter())
    private val displayedMangaId = MutableStateFlow<Long?>(null)
    private val isSpinning = MutableStateFlow(false)
    private val spinTick = MutableStateFlow(0)
    private val landedCount = MutableStateFlow(0)
    private var spinJob: Job? = null

    private data class ControlState(
        val filter: KuroRouletteFilter,
        val displayId: Long?,
        val spinning: Boolean,
        val tick: Int,
        val landed: Int,
    )

    private val controlsFlow = combine(
        filterState,
        displayedMangaId,
        isSpinning,
        spinTick,
        landedCount,
    ) { filter, displayId, spinning, tick, landed ->
        ControlState(
            filter = filter,
            displayId = displayId,
            spinning = spinning,
            tick = tick,
            landed = landed,
        )
    }

    val state: StateFlow<KuroRouletteState> = combine(
        getLibraryManga.subscribe().catch { emit(emptyList()) },
        kuroSecretShelfManager.filterState,
        kuroUpNextQueueStore.queueIds,
        controlsFlow,
    ) { library, stealth, upNextIds, ctrl ->
        val visible = library.filterNot { stealth.isHidden(it.id, it.categories) }
        val genres = visible
            .flatMap { it.manga.genre.orEmpty() }
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinct()
            .sorted()
        val candidates = KuroRouletteEngine.filterCandidates(
            library = visible,
            filter = ctrl.filter,
            upNextIds = upNextIds.toSet(),
        )
        val displayItem = ctrl.displayId?.let { id ->
            candidates.firstOrNull { it.id == id } ?: visible.firstOrNull { it.id == id }
        }
        KuroRouletteState(
            isLoading = false,
            filter = ctrl.filter,
            availableGenres = genres,
            candidates = candidates,
            currentDisplayItem = displayItem,
            isSpinning = ctrl.spinning,
            spinTick = ctrl.tick,
            landedCount = ctrl.landed,
        )
    }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), KuroRouletteState())

    fun applyInitialMood(moodName: String?) {
        val mood = moodName?.let { name -> KuroMoodShelfType.entries.firstOrNull { it.name == name } }
        if (mood != null) {
            filterState.update { it.copy(mood = mood) }
        }
    }

    fun toggleOnlyUnread() {
        filterState.update { it.copy(onlyUnread = !it.onlyUnread, excludedMangaIds = emptySet()) }
    }

    fun toggleExcludeCompleted() {
        filterState.update { it.copy(excludeCompleted = !it.excludeCompleted, excludedMangaIds = emptySet()) }
    }

    fun toggleOnlyUpNext() {
        filterState.update { it.copy(onlyUpNext = !it.onlyUpNext, excludedMangaIds = emptySet()) }
    }

    fun selectMood(mood: KuroMoodShelfType?) {
        filterState.update {
            it.copy(
                mood = if (it.mood == mood) null else mood,
                excludedMangaIds = emptySet(),
            )
        }
    }

    fun selectGenre(genre: String?) {
        filterState.update { it.copy(genre = genre, excludedMangaIds = emptySet()) }
    }

    fun spin() {
        val candidates = state.value.candidates
        if (candidates.isEmpty()) return
        val winner = KuroRouletteEngine.pickCandidate(
            candidates = candidates,
            lastPickedId = displayedMangaId.value,
        ) ?: return

        spinJob?.cancel()
        spinJob = viewModelScope.launch {
            if (candidates.size == 1) {
                displayedMangaId.value = winner.id
                isSpinning.value = false
                spinTick.value++
                landedCount.value++
                return@launch
            }
            isSpinning.value = true
            val stepDelays = longArrayOf(45, 50, 60, 70, 85, 100, 120, 145, 175, 210)
            var lastShown = displayedMangaId.value
            for (ms in stepDelays) {
                val framePick = KuroRouletteEngine.pickCandidate(candidates, lastPickedId = lastShown) ?: winner
                displayedMangaId.value = framePick.id
                lastShown = framePick.id
                spinTick.value++
                delay(ms)
            }
            displayedMangaId.value = winner.id
            isSpinning.value = false
            landedCount.value++
        }
    }

    fun excludeCurrentAndRespin() {
        val currentId = state.value.currentDisplayItem?.id ?: return
        filterState.update { it.copy(excludedMangaIds = it.excludedMangaIds + currentId) }
        viewModelScope.launch {
            delay(40)
            spin()
        }
    }

    fun openNextChapter(mangaId: Long) {
        viewModelScope.launch(Dispatchers.IO) {
            val chapter = runCatching {
                getNextChapters.await(mangaId, onlyUnread = true)
                    .ifEmpty { getNextChapters.await(mangaId, onlyUnread = false) }
                    .firstOrNull()
            }.getOrNull()
            _events.send(Event.OpenChapter(chapter))
        }
    }

    sealed interface Event {
        data class OpenChapter(val chapter: Chapter?) : Event
    }
}
