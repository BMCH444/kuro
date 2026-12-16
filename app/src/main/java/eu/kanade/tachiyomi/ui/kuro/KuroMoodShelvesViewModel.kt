package eu.kanade.tachiyomi.ui.kuro

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.binding
import dev.zacsweers.metrox.viewmodel.ViewModelKey
import eu.kanade.domain.kuro.KuroMoodShelf
import eu.kanade.domain.kuro.KuroMoodShelfEngine
import eu.kanade.domain.kuro.KuroMoodShelfType
import eu.kanade.tachiyomi.core.security.KuroSecretShelfManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import tachiyomi.domain.chapter.model.Chapter
import tachiyomi.domain.history.interactor.GetNextChapters
import tachiyomi.domain.library.model.LibraryManga
import tachiyomi.domain.manga.interactor.GetLibraryManga

@Immutable
data class KuroMoodShelvesState(
    val isLoading: Boolean = true,
    val shelves: List<KuroMoodShelf> = emptyList(),
    val selectedMood: KuroMoodShelfType? = null,
) {
    val activeShelf: KuroMoodShelf?
        get() = shelves.firstOrNull { it.type == selectedMood } ?: shelves.firstOrNull()

    val activeItems: List<LibraryManga>
        get() = activeShelf?.items.orEmpty()
}

@Inject
@ViewModelKey
@ContributesIntoMap(AppScope::class, binding = binding<ViewModel>())
class KuroMoodShelvesViewModel(
    getLibraryManga: GetLibraryManga,
    kuroSecretShelfManager: KuroSecretShelfManager,
    private val getNextChapters: GetNextChapters,
) : ViewModel() {

    private val _events = Channel<Event>(Channel.UNLIMITED)
    val events: Flow<Event> = _events.receiveAsFlow()

    private val selectedMood = MutableStateFlow<KuroMoodShelfType?>(null)

    val state: StateFlow<KuroMoodShelvesState> = combine(
        getLibraryManga.subscribe().catch { emit(emptyList()) },
        kuroSecretShelfManager.filterState,
        selectedMood,
    ) { library, stealth, mood ->
        val visible = library.filterNot { stealth.isHidden(it.id, it.categories) }
        val shelves = KuroMoodShelfEngine.buildShelves(visible)
        val resolvedMood = mood?.takeIf { m -> shelves.any { it.type == m } } ?: shelves.firstOrNull()?.type
        KuroMoodShelvesState(
            isLoading = false,
            shelves = shelves,
            selectedMood = resolvedMood,
        )
    }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), KuroMoodShelvesState())

    fun selectMood(mood: KuroMoodShelfType) {
        selectedMood.value = mood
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
