package eu.kanade.tachiyomi.ui.kuro

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.binding
import dev.zacsweers.metrox.viewmodel.ViewModelKey
import eu.kanade.domain.kuro.KuroUpNextQueueStore
import eu.kanade.tachiyomi.core.security.KuroSecretShelfManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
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
import tachiyomi.domain.manga.interactor.GetLibraryManga
import tachiyomi.domain.manga.interactor.GetManga
import tachiyomi.domain.manga.model.Manga

@Immutable
data class KuroUpNextEntry(
    val manga: Manga,
    val unreadCount: Long,
    val totalChapters: Long,
)

@Immutable
data class KuroUpNextState(
    val isLoading: Boolean = true,
    val items: List<KuroUpNextEntry> = emptyList(),
)

@Inject
@ViewModelKey
@ContributesIntoMap(AppScope::class, binding = binding<ViewModel>())
class KuroUpNextViewModel(
    private val queueStore: KuroUpNextQueueStore,
    getLibraryManga: GetLibraryManga,
    private val getManga: GetManga,
    private val getNextChapters: GetNextChapters,
    kuroSecretShelfManager: KuroSecretShelfManager,
) : ViewModel() {

    private val _events = Channel<Event>(Channel.UNLIMITED)
    val events: Flow<Event> = _events.receiveAsFlow()

    val state: StateFlow<KuroUpNextState> = combine(
        queueStore.queueIds,
        getLibraryManga.subscribe().catch { emit(emptyList()) },
        kuroSecretShelfManager.filterState,
    ) { ids, library, stealth ->
        val rawLibraryById = library.associateBy { it.id }
        val visibleIds = ids.filterNot { id ->
            stealth.isHidden(id, rawLibraryById[id]?.categories.orEmpty())
        }
        val libraryById = rawLibraryById.filterValues { !stealth.isHidden(it.id, it.categories) }
        val entries = visibleIds.mapNotNull { id ->
            val lib = libraryById[id]
            if (lib != null) {
                KuroUpNextEntry(
                    manga = lib.manga,
                    unreadCount = lib.unreadCount,
                    totalChapters = lib.totalChapters,
                )
            } else {
                val manga = runCatching { getManga.await(id) }.getOrNull() ?: return@mapNotNull null
                KuroUpNextEntry(
                    manga = manga,
                    unreadCount = 0L,
                    totalChapters = 0L,
                )
            }
        }
        KuroUpNextState(
            isLoading = false,
            items = entries,
        )
    }
        .flowOn(Dispatchers.IO)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), KuroUpNextState())

    fun moveUp(mangaId: Long) = queueStore.moveUp(mangaId)

    fun moveDown(mangaId: Long) = queueStore.moveDown(mangaId)

    fun remove(mangaId: Long) {
        queueStore.remove(mangaId)
    }

    fun clearAll() = queueStore.clear()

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
