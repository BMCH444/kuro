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
import eu.kanade.domain.kuro.KuroRadarPrediction
import eu.kanade.domain.kuro.KuroReleaseBucket
import eu.kanade.domain.kuro.KuroReleaseRadarEngine
import eu.kanade.tachiyomi.core.security.KuroSecretShelfManager
import eu.kanade.tachiyomi.data.library.LibraryUpdateWorker
import eu.kanade.tachiyomi.util.system.workManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.stateIn
import tachiyomi.domain.chapter.interactor.GetChaptersByMangaId
import tachiyomi.domain.chapter.model.Chapter
import tachiyomi.domain.library.model.LibraryManga
import tachiyomi.domain.manga.interactor.GetLibraryManga
import tachiyomi.domain.source.service.SourceManager

@Immutable
data class KuroReleaseRadarItem(
    val prediction: KuroRadarPrediction,
    val sourceName: String,
)

@Immutable
data class KuroReleaseRadarState(
    val isLoading: Boolean = true,
    val selectedBucket: KuroReleaseBucket? = null,
    val includeAllStatuses: Boolean = false,
    val items: List<KuroReleaseRadarItem> = emptyList(),
    val bucketCounts: Map<KuroReleaseBucket, Int> = emptyMap(),
) {
    val visibleItems: List<KuroReleaseRadarItem>
        get() = if (selectedBucket == null) {
            items
        } else {
            items.filter { it.prediction.bucket == selectedBucket }
        }
}

@Inject
@ViewModelKey
@ContributesIntoMap(AppScope::class, binding = binding<ViewModel>())
class KuroReleaseRadarViewModel(
    private val context: Context,
    getLibraryManga: GetLibraryManga,
    private val getChaptersByMangaId: GetChaptersByMangaId,
    private val sourceManager: SourceManager,
    kuroSecretShelfManager: KuroSecretShelfManager,
) : ViewModel() {

    private val selectedBucket = MutableStateFlow<KuroReleaseBucket?>(null)
    private val includeAllStatuses = MutableStateFlow(false)
    private val refreshNonce = MutableStateFlow(0)

    private data class RadarDataSnapshot(
        val library: List<LibraryManga>,
        val chaptersByManga: Map<Long, List<Chapter>>,
        val sourceNames: Map<Long, String>,
    )

    private val dataSnapshotFlow = combine(
        getLibraryManga.subscribe().catch { emit(emptyList()) },
        kuroSecretShelfManager.filterState,
        refreshNonce,
    ) { library, stealth, _ ->
        library.filterNot { stealth.isHidden(it.id, it.categories) }
    }.mapLatest { visibleLibrary ->
        val chaptersMap = HashMap<Long, List<Chapter>>(visibleLibrary.size)
        val sourceIds = HashSet<Long>(visibleLibrary.size)
        for (item in visibleLibrary) {
            chaptersMap[item.id] = getChaptersByMangaId.await(item.id, applyScanlatorFilter = true)
            sourceIds.add(item.manga.source)
        }
        val sourceNames = sourceIds.associateWith { id ->
            runCatching { sourceManager.getOrStub(id).name }.getOrDefault(id.toString())
        }
        RadarDataSnapshot(
            library = visibleLibrary,
            chaptersByManga = chaptersMap,
            sourceNames = sourceNames,
        )
    }.flowOn(Dispatchers.IO)

    val state: StateFlow<KuroReleaseRadarState> = combine(
        dataSnapshotFlow,
        selectedBucket,
        includeAllStatuses,
    ) { snapshot, bucket, allStatuses ->
        val predictions = KuroReleaseRadarEngine.buildSchedule(
            library = snapshot.library,
            chaptersByManga = snapshot.chaptersByManga,
            includeAllStatuses = allStatuses,
        )
        val items = predictions.map { pred ->
            KuroReleaseRadarItem(
                prediction = pred,
                sourceName = snapshot.sourceNames[pred.manga.source].orEmpty(),
            )
        }
        val counts = KuroReleaseBucket.entries.associateWith { b ->
            items.count { it.prediction.bucket == b }
        }
        KuroReleaseRadarState(
            isLoading = false,
            selectedBucket = bucket,
            includeAllStatuses = allStatuses,
            items = items,
            bucketCounts = counts,
        )
    }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), KuroReleaseRadarState())

    fun selectBucket(bucket: KuroReleaseBucket?) {
        selectedBucket.value = if (selectedBucket.value == bucket) null else bucket
    }

    fun toggleIncludeAllStatuses() {
        includeAllStatuses.value = !includeAllStatuses.value
    }

    suspend fun refreshNow(): Boolean {
        refreshNonce.value++
        return LibraryUpdateWorker.startNow(context.workManager)
    }
}
