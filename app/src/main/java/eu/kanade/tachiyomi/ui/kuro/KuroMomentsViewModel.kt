package eu.kanade.tachiyomi.ui.kuro

import android.content.Context
import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.binding
import dev.zacsweers.metrox.viewmodel.ViewModelKey
import eu.kanade.domain.kuro.KuroMoment
import eu.kanade.domain.kuro.KuroMomentsStore
import eu.kanade.tachiyomi.core.security.KuroSecretShelfManager
import eu.kanade.tachiyomi.data.kuro.KuroMomentImageSaver
import eu.kanade.tachiyomi.util.storage.getUriCompat
import eu.kanade.tachiyomi.util.system.startActivityOrToast
import eu.kanade.tachiyomi.util.system.toShareIntent
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import tachiyomi.domain.manga.interactor.GetLibraryManga

@Immutable
data class KuroMomentsState(
    val isLoading: Boolean = true,
    val selectedTag: String? = null,
    val items: List<KuroMoment> = emptyList(),
    val totalCount: Int = 0,
    val viewingMoment: KuroMoment? = null,
    val editingMoment: KuroMoment? = null,
)

@Inject
@ViewModelKey
@ContributesIntoMap(AppScope::class, binding = binding<ViewModel>())
class KuroMomentsViewModel(
    private val context: Context,
    private val momentsStore: KuroMomentsStore,
    getLibraryManga: GetLibraryManga,
    kuroSecretShelfManager: KuroSecretShelfManager,
) : ViewModel() {

    private val selectedTag = MutableStateFlow<String?>(null)
    private val viewingMomentId = MutableStateFlow<String?>(null)
    private val editingMomentId = MutableStateFlow<String?>(null)

    val state: StateFlow<KuroMomentsState> = combine(
        momentsStore.moments,
        getLibraryManga.subscribe().catch { emit(emptyList()) },
        kuroSecretShelfManager.filterState,
        selectedTag,
        combine(viewingMomentId, editingMomentId, ::Pair),
    ) { allMoments, library, stealth, tag, (viewId, editId) ->
        val categoriesByManga = library.associate { it.id to it.categories }
        val visible = allMoments.filterNot { moment ->
            stealth.isHidden(moment.mangaId, categoriesByManga[moment.mangaId].orEmpty())
        }
        val filtered = if (tag.isNullOrBlank()) {
            visible
        } else {
            visible.filter { it.tag == tag }
        }
        KuroMomentsState(
            isLoading = false,
            selectedTag = tag,
            items = filtered,
            totalCount = visible.size,
            viewingMoment = viewId?.let { id -> visible.firstOrNull { it.id == id } },
            editingMoment = editId?.let { id -> visible.firstOrNull { it.id == id } },
        )
    }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), KuroMomentsState())

    fun selectTag(tag: String?) {
        selectedTag.value = if (selectedTag.value == tag) null else tag
    }

    fun openViewer(moment: KuroMoment) {
        viewingMomentId.value = moment.id
    }

    fun closeViewer() {
        viewingMomentId.value = null
    }

    fun openEditor(moment: KuroMoment) {
        editingMomentId.value = moment.id
    }

    fun closeEditor() {
        editingMomentId.value = null
    }

    fun updateMoment(id: String, note: String, tag: String) {
        momentsStore.updateNoteAndTag(id = id, note = note, tag = tag)
        editingMomentId.value = null
    }

    fun deleteMoment(id: String) {
        if (viewingMomentId.value == id) viewingMomentId.value = null
        if (editingMomentId.value == id) editingMomentId.value = null
        val deleted = momentsStore.delete(id)
        if (deleted != null) {
            viewModelScope.launch(Dispatchers.IO) {
                KuroMomentImageSaver.deleteImage(context, deleted.imageFileName)
            }
        }
    }

    fun shareMoment(activityContext: Context, moment: KuroMoment) {
        val file = KuroMomentImageSaver.resolveImageFile(activityContext, moment.imageFileName)
        if (!file.exists()) return
        val uri = file.getUriCompat(activityContext)
        activityContext.startActivityOrToast(uri.toShareIntent(activityContext, type = "image/jpeg"))
    }
}
