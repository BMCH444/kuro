package eu.kanade.tachiyomi.ui.download

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metro.Inject
import dev.zacsweers.metrox.viewmodel.ViewModelKey
import eu.kanade.domain.kuro.hiddenMangaIdsFlow
import eu.kanade.tachiyomi.core.security.KuroSecretShelfManager
import eu.kanade.tachiyomi.data.download.DownloadManager
import eu.kanade.tachiyomi.data.download.KuroDownloadMetricsSnapshot
import eu.kanade.tachiyomi.data.download.KuroSmartDownloadManager
import eu.kanade.tachiyomi.data.download.model.Download
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.WhileSubscribed
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import tachiyomi.domain.download.service.KuroDownloadSchedule
import tachiyomi.domain.download.service.KuroSmartDownloadPreferences
import tachiyomi.domain.manga.interactor.GetLibraryManga
import kotlin.time.Duration.Companion.seconds

@Inject
@ViewModelKey
@ContributesIntoMap(AppScope::class)
class DownloadQueueViewModel(
    private val downloadManager: DownloadManager,
    private val kuroSmartDownloadPreferences: KuroSmartDownloadPreferences,
    private val smartDownloadManager: KuroSmartDownloadManager,
    kuroSecretShelfManager: KuroSecretShelfManager,
    getLibraryManga: GetLibraryManga,
) : ViewModel() {

    val state: StateFlow<List<DownloadQueueSection>> = combine(
        downloadManager.queueState,
        kuroSecretShelfManager.hiddenMangaIdsFlow(getLibraryManga),
    ) { queue, hiddenIds ->
        if (hiddenIds.isEmpty()) queue else queue.filterNot { it.manga.id in hiddenIds }
    }
        .map { downloads ->
            downloads
                .groupBy { it.source.id }
                .map { (id, downloads) -> DownloadQueueSection(id, downloads.first().source.name, downloads) }
        }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5.seconds), emptyList())

    val isDownloaderRunning = downloadManager.isDownloaderRunning
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5.seconds), false)

    val metricsState: StateFlow<KuroDownloadMetricsSnapshot> = downloadManager.downloadMetrics.snapshot

    val usedStorageBytes: StateFlow<Long?> = smartDownloadManager.usedStorageBytes

    val smartDownloadsEnabled: StateFlow<Boolean> = kuroSmartDownloadPreferences.smartDownloadsEnabled
        .changes()
        .stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5.seconds),
            kuroSmartDownloadPreferences.smartDownloadsEnabled.get(),
        )

    val storageCapMb: StateFlow<Int> = kuroSmartDownloadPreferences.storageCapMb
        .changes()
        .stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5.seconds),
            kuroSmartDownloadPreferences.storageCapMb.get(),
        )

    val waitingScheduleWindow: StateFlow<String?> = combine(
        kuroSmartDownloadPreferences.smartDownloadsEnabled.changes(),
        kuroSmartDownloadPreferences.scheduleEnabled.changes(),
        kuroSmartDownloadPreferences.scheduleStartHour.changes(),
        kuroSmartDownloadPreferences.scheduleEndHour.changes(),
    ) { smart, sched, start, end ->
        if (smart && sched && !kuroSmartDownloadPreferences.isNowWithinSchedule()) {
            KuroDownloadSchedule.formatWindow(start, end)
        } else {
            null
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5.seconds), null)

    private val _priorityMangaIds = MutableStateFlow(kuroSmartDownloadPreferences.priorityMangaIds.get())
    val priorityMangaIds: StateFlow<Set<Long>> = _priorityMangaIds.asStateFlow()

    init {
        viewModelScope.launch {
            smartDownloadManager.refreshUsedStorageBytes(force = false)
        }
    }

    fun togglePriority(download: Download) {
        val mangaId = download.manga.id
        val next = mangaId !in _priorityMangaIds.value
        kuroSmartDownloadPreferences.setPriorityManga(mangaId, next)
        _priorityMangaIds.value = kuroSmartDownloadPreferences.priorityMangaIds.get()
        if (next) {
            moveSeries(download, toTop = true)
        }
    }

    fun startDownloads() {
        downloadManager.startDownloads()
    }

    fun pauseDownloads() {
        viewModelScope.launch { downloadManager.pauseDownloads() }
    }

    fun clearQueue() {
        viewModelScope.launch { downloadManager.clearQueue() }
    }

    fun reorder(downloads: List<Download>) {
        viewModelScope.launch { downloadManager.reorderQueue(downloads) }
    }

    fun cancel(downloads: List<Download>) {
        viewModelScope.launch { downloadManager.cancelQueuedDownloads(downloads) }
    }

    /**
     * Moves [download] to the top or bottom of its section.
     */
    fun move(download: Download, toTop: Boolean) {
        reorder(
            state.value.flatMap { section ->
                if (download in section.downloads) {
                    val others = section.downloads - download
                    if (toTop) listOf(download) + others else others + download
                } else {
                    section.downloads
                }
            },
        )
    }

    /**
     * Moves all the downloads of the manga of [download] to the top or bottom of the queue.
     */
    fun moveSeries(download: Download, toTop: Boolean) {
        val (selectedSeries, otherSeries) = state.value
            .flatMap { it.downloads }
            .partition { it.manga.id == download.manga.id }
        reorder(if (toTop) selectedSeries + otherSeries else otherSeries + selectedSeries)
    }

    fun cancelSeries(download: Download) {
        val allDownloadsForSeries = state.value
            .flatMap { it.downloads }
            .filter { it.manga.id == download.manga.id }
        if (allDownloadsForSeries.isNotEmpty()) {
            cancel(allDownloadsForSeries)
        }
    }

    /**
     * Sorts the downloads of every section by [selector].
     */
    fun <R : Comparable<R>> reorderQueue(selector: (Download) -> R?, reverse: Boolean = false) {
        reorder(
            state.value.flatMap { section ->
                section.downloads.sortedBy(selector).let { if (reverse) it.reversed() else it }
            },
        )
    }
}

/**
 * Downloads of the queue from one source.
 */
@Immutable
data class DownloadQueueSection(
    val id: Long,
    val name: String,
    val downloads: List<Download>,
)
