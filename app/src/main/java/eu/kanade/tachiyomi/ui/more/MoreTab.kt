package eu.kanade.tachiyomi.ui.more

import android.graphics.Bitmap
import android.net.Uri
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation3.runtime.result.ResultEffect
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metro.Inject
import dev.zacsweers.metrox.viewmodel.ViewModelKey
import dev.zacsweers.metrox.viewmodel.metroViewModel
import eu.kanade.core.preference.asState
import eu.kanade.domain.base.BasePreferences
import eu.kanade.domain.kuro.KuroPeriodStatsCalculator
import eu.kanade.domain.kuro.KuroReadMangas
import eu.kanade.domain.kuro.KuroReadingRecord
import eu.kanade.domain.kuro.KuroReadingSession
import eu.kanade.domain.kuro.KuroReadingSessionStore
import eu.kanade.domain.kuro.KuroSky
import eu.kanade.domain.kuro.KuroSkyCalculator
import eu.kanade.domain.kuro.KuroStatsCalculator
import eu.kanade.domain.kuro.KuroStatsPreferences
import eu.kanade.domain.kuro.KuroUpNextQueueStore
import eu.kanade.domain.kuro.firstOfMonth
import eu.kanade.domain.kuro.hiddenMangaIds
import eu.kanade.domain.kuro.inMonth
import eu.kanade.presentation.kuro.KuroHubStats
import eu.kanade.presentation.kuro.KuroMoreHubScreen
import eu.kanade.presentation.more.settings.screen.SettingsDataScreen
import eu.kanade.presentation.more.settings.screen.openSettings
import eu.kanade.tachiyomi.core.security.KuroSecretShelfManager
import eu.kanade.tachiyomi.core.security.StealthFilterState
import eu.kanade.tachiyomi.data.download.DownloadManager
import eu.kanade.tachiyomi.data.saver.Image
import eu.kanade.tachiyomi.data.saver.ImageSaver
import eu.kanade.tachiyomi.data.saver.Location
import eu.kanade.tachiyomi.ui.home.TopLevelRoute
import eu.kanade.tachiyomi.ui.reader.ReaderActivity
import eu.kanade.tachiyomi.util.system.toShareIntent
import eu.kanade.tachiyomi.util.system.toast
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import logcat.LogPriority
import mihon.core.navigation.AboutRoute
import mihon.core.navigation.CategoryRoute
import mihon.core.navigation.DownloadQueueRoute
import mihon.core.navigation.LocalNavigator
import mihon.core.navigation.MangaRoute
import mihon.core.navigation.MomentsRoute
import mihon.core.navigation.RecommendationsRoute
import mihon.core.navigation.ReleaseRadarRoute
import mihon.core.navigation.SecretShelfRoute
import mihon.core.navigation.StatsRoute
import mihon.core.navigation.UpNextRoute
import mihon.presentation.core.util.isTabletUi
import tachiyomi.core.common.util.system.logcat
import tachiyomi.domain.history.interactor.GetHistory
import tachiyomi.domain.history.interactor.GetNextChapters
import tachiyomi.domain.library.model.LibraryManga
import tachiyomi.domain.manga.interactor.GetLibraryManga
import tachiyomi.i18n.MR
import java.io.IOException
import kotlin.time.Clock

@Composable
fun MoreTab() {
    val navigator = LocalNavigator.current
    val isTabletUi = isTabletUi()
    val viewModel = metroViewModel<MoreViewModel>()
    val downloadQueueState by viewModel.downloadQueueState.collectAsState()
    val hubStats by viewModel.hubStats.collectAsState()
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    KuroMoreHubScreen(
        hubStats = hubStats,
        onSelectMonth = viewModel::selectMonth,
        onReadChapter = {
            context.startActivity(ReaderActivity.newIntent(context, it.mangaId, it.id))
        },
        onClickManga = { navigator.push(MangaRoute(it)) },
        onShareSky = { picture ->
            coroutineScope.launch {
                val uri = viewModel.savePicture(picture)
                if (uri == null) {
                    context.toast(MR.strings.kuro_novel_card_failed)
                } else {
                    context.startActivity(uri.toShareIntent(context))
                }
            }
        },
        downloadQueueStateProvider = { downloadQueueState },
        downloadedOnly = viewModel.downloadedOnly,
        onDownloadedOnlyChange = { viewModel.downloadedOnly = it },
        incognitoMode = viewModel.incognitoMode,
        onIncognitoModeChange = { viewModel.incognitoMode = it },
        onClickRecommendations = { navigator.push(RecommendationsRoute) },
        onClickUpNext = { navigator.push(UpNextRoute) },
        onClickReleaseRadar = { navigator.push(ReleaseRadarRoute) },
        onClickMoments = { navigator.push(MomentsRoute) },
        onClickSecretShelf = { navigator.push(SecretShelfRoute) },
        onClickDownloadQueue = { navigator.push(DownloadQueueRoute) },
        onClickCategories = { navigator.push(CategoryRoute) },
        onClickStats = { navigator.push(StatsRoute) },
        onClickDataAndStorage = {
            navigator.openSettings(SettingsDataScreen, isTabletUi)
        },
        onClickSettings = { navigator.openSettings(twoPane = isTabletUi) },
        onClickAbout = { navigator.openSettings(AboutRoute, isTabletUi) },
    )

    ResultEffect<Unit>(resultKey = TopLevelRoute.More.reselectEventKey) {
        navigator.openSettings(twoPane = isTabletUi)
    }
}

@Inject
@ViewModelKey
@ContributesIntoMap(AppScope::class)
class MoreViewModel(
    private val downloadManager: DownloadManager,
    preferences: BasePreferences,
    getLibraryManga: GetLibraryManga,
    getHistory: GetHistory,
    private val getNextChapters: GetNextChapters,
    private val readMangas: KuroReadMangas,
    private val imageSaver: ImageSaver,
    kuroReadingSessionStore: KuroReadingSessionStore,
    kuroUpNextQueueStore: KuroUpNextQueueStore,
    kuroStatsPreferences: KuroStatsPreferences,
    kuroSecretShelfManager: KuroSecretShelfManager,
) : ViewModel() {

    var downloadedOnly by preferences.downloadedOnly.asState(viewModelScope)
    var incognitoMode by preferences.incognitoMode.asState(viewModelScope)

    private var _downloadQueueState: MutableStateFlow<DownloadQueueState> = MutableStateFlow(DownloadQueueState.Stopped)
    val downloadQueueState: StateFlow<DownloadQueueState> = _downloadQueueState.asStateFlow()

    private val kuroSignalsFlow = combine(
        kuroReadingSessionStore.sessions,
        kuroUpNextQueueStore.queueIds,
        kuroSecretShelfManager.filterState,
        kuroStatsPreferences.dailyChapterGoal.changes(),
    ) { sessions, queueIds, stealth, dailyChapterGoal ->
        KuroSignalsSnapshot(
            sessions = sessions,
            queueIds = queueIds,
            stealth = stealth,
            dailyGoal = dailyChapterGoal,
        )
    }

    private val selectedMonth = MutableStateFlow<LocalDate?>(null)

    val hubStats: StateFlow<KuroHubStats> = combine(
        getLibraryManga.subscribe().catch { emit(emptyList()) },
        getHistory.subscribe("").catch { emit(emptyList()) },
        kuroSignalsFlow,
        selectedMonth,
    ) { rawLibrary, rawHistory, kuro, month ->
        val rawDistinct = rawLibrary.distinctBy { it.id }
        val categoriesByManga = rawDistinct.associate { it.id to it.categories }
        val stealth = kuro.stealth
        fun isHidden(mangaId: Long) = stealth.isHidden(mangaId, categoriesByManga[mangaId].orEmpty())

        val records = KuroStatsCalculator.readingRecords(
            history = rawHistory.filterNot { isHidden(it.mangaId) },
            sessions = kuro.sessions.filterNot { isHidden(it.mangaId) },
        )
        val today = Clock.System.now().toLocalDateTime(TimeZone.currentSystemDefault()).date
        KuroHubStats(
            sky = sky(records, rawDistinct.filterNot { isHidden(it.id) }, today, month ?: today.firstOfMonth()),
            todayChapters = records.count { it.isChapterFinished && it.at.date == today },
            dailyGoal = kuro.dailyGoal,
            upNextCount = kuro.queueIds.count { !isHidden(it) },
            stealthEnabled = stealth.enabled,
        )
    }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), KuroHubStats())

    private suspend fun sky(
        records: List<KuroReadingRecord>,
        library: List<LibraryManga>,
        today: LocalDate,
        month: LocalDate,
    ): KuroSky {
        val mangas = readMangas.await(records, library)
        val monthRecords = records.inMonth(month)
        val titles = KuroSkyCalculator.titles(records, mangas, month)
        return KuroSky(
            month = month,
            months = KuroSkyCalculator.months(records, today),
            chapterCount = monthRecords.count { it.isChapterFinished },
            topGenre = KuroPeriodStatsCalculator.genres(monthRecords, mangas).firstOrNull()?.genre,
            moons = titles.take(MOONS_IN_SKY).map { title ->
                val chapters = getNextChapters.await(title.manga.id, onlyUnread = false)
                KuroSky.Moon(
                    title = title,
                    readCount = chapters.count { it.read },
                    totalCount = chapters.size,
                    nextChapter = chapters.drop(chapters.indexOfLast { it.read } + 1).firstOrNull()
                        ?: chapters.firstOrNull { !it.read },
                )
            },
            otherTitleCount = (titles.size - MOONS_IN_SKY).coerceAtLeast(0),
        )
    }

    fun selectMonth(month: LocalDate) {
        selectedMonth.value = month
    }

    /** Saves [sky] where other apps can get it. */
    suspend fun savePicture(sky: Bitmap): Uri? = withContext(Dispatchers.IO) {
        try {
            imageSaver.save(Image.Cover(bitmap = sky, name = "kuro_sky", location = Location.Cache))
        } catch (e: IOException) {
            logcat(LogPriority.ERROR, e)
            null
        }
    }

    private data class KuroSignalsSnapshot(
        val sessions: List<KuroReadingSession>,
        val queueIds: List<Long>,
        val stealth: StealthFilterState,
        val dailyGoal: Int,
    )

    private val visibleDownloadQueueSizeFlow = combine(
        downloadManager.queueState,
        getLibraryManga.subscribe().catch { emit(emptyList()) },
        kuroSecretShelfManager.filterState,
    ) { queue, library, stealth ->
        if (!stealth.isActive) {
            queue.size
        } else {
            val hiddenIds = stealth.hiddenMangaIds(library)
            queue.count { it.manga.id !in hiddenIds }
        }
    }

    init {
        // Handle running/paused status change and queue progress updating
        viewModelScope.launch {
            combine(
                downloadManager.isDownloaderRunning,
                visibleDownloadQueueSizeFlow,
            ) { isRunning, downloadQueueSize -> Pair(isRunning, downloadQueueSize) }
                .collectLatest { (isDownloading, downloadQueueSize) ->
                    val pendingDownloadExists = downloadQueueSize != 0
                    _downloadQueueState.value = when {
                        !pendingDownloadExists -> DownloadQueueState.Stopped
                        !isDownloading -> DownloadQueueState.Paused(downloadQueueSize)
                        else -> DownloadQueueState.Downloading(downloadQueueSize)
                    }
                }
        }
    }
}

private const val MOONS_IN_SKY = 7

sealed interface DownloadQueueState {
    data object Stopped : DownloadQueueState
    data class Paused(val pending: Int) : DownloadQueueState
    data class Downloading(val pending: Int) : DownloadQueueState
}
