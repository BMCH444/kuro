package eu.kanade.tachiyomi.ui.more

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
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
import eu.kanade.domain.kuro.KuroFeaturePreferences
import eu.kanade.domain.kuro.KuroMoment
import eu.kanade.domain.kuro.KuroMomentsStore
import eu.kanade.domain.kuro.KuroReadingGoals
import eu.kanade.domain.kuro.KuroReadingSession
import eu.kanade.domain.kuro.KuroReadingSessionStore
import eu.kanade.domain.kuro.KuroStatsCalculator
import eu.kanade.domain.kuro.KuroStatsPreferences
import eu.kanade.domain.kuro.KuroUpNextQueueStore
import eu.kanade.domain.kuro.hiddenMangaIds
import eu.kanade.presentation.kuro.KuroHubStats
import eu.kanade.presentation.more.MoreScreen
import eu.kanade.presentation.more.settings.screen.SettingsDataScreen
import eu.kanade.presentation.more.settings.screen.openSettings
import eu.kanade.tachiyomi.core.security.KuroSecretShelfManager
import eu.kanade.tachiyomi.core.security.StealthFilterState
import eu.kanade.tachiyomi.data.download.DownloadManager
import eu.kanade.tachiyomi.ui.home.TopLevelRoute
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
import mihon.core.navigation.AboutRoute
import mihon.core.navigation.CategoryRoute
import mihon.core.navigation.DownloadQueueRoute
import mihon.core.navigation.GenreExploreRoute
import mihon.core.navigation.LocalNavigator
import mihon.core.navigation.MomentsRoute
import mihon.core.navigation.MoodShelvesRoute
import mihon.core.navigation.RecommendationsRoute
import mihon.core.navigation.ReleaseRadarRoute
import mihon.core.navigation.RouletteRoute
import mihon.core.navigation.SecretShelfRoute
import mihon.core.navigation.StatsRoute
import mihon.core.navigation.SupportUsRoute
import mihon.core.navigation.UpNextRoute
import mihon.presentation.core.util.isTabletUi
import tachiyomi.domain.history.interactor.GetHistory
import tachiyomi.domain.history.interactor.GetTotalReadDuration
import tachiyomi.domain.manga.interactor.GetLibraryManga

@Composable
fun MoreTab() {
    val navigator = LocalNavigator.current
    val isTabletUi = isTabletUi()
    val viewModel = metroViewModel<MoreViewModel>()
    val downloadQueueState by viewModel.downloadQueueState.collectAsState()
    val hubStats by viewModel.hubStats.collectAsState()
    MoreScreen(
        hubStats = hubStats,
        downloadQueueStateProvider = { downloadQueueState },
        downloadedOnly = viewModel.downloadedOnly,
        onDownloadedOnlyChange = { viewModel.downloadedOnly = it },
        incognitoMode = viewModel.incognitoMode,
        onIncognitoModeChange = { viewModel.incognitoMode = it },
        onClickRecommendations = { navigator.push(RecommendationsRoute) },
        onClickGenreExplorer = { navigator.push(GenreExploreRoute()) },
        onClickUpNext = { navigator.push(UpNextRoute) },
        onClickReleaseRadar = { navigator.push(ReleaseRadarRoute) },
        onClickMoments = { navigator.push(MomentsRoute) },
        onClickMoodShelves = { navigator.push(MoodShelvesRoute) },
        onClickRoulette = { navigator.push(RouletteRoute()) },
        onClickSecretShelf = { navigator.push(SecretShelfRoute) },
        onClickDownloadQueue = { navigator.push(DownloadQueueRoute) },
        onClickCategories = { navigator.push(CategoryRoute) },
        onClickStats = { navigator.push(StatsRoute) },
        onClickDataAndStorage = {
            navigator.openSettings(SettingsDataScreen, isTabletUi)
        },
        onClickSettings = { navigator.openSettings(twoPane = isTabletUi) },
        onClickSupport = { navigator.push(SupportUsRoute) },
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
    private val getTotalReadDuration: GetTotalReadDuration,
    kuroReadingSessionStore: KuroReadingSessionStore,
    kuroUpNextQueueStore: KuroUpNextQueueStore,
    kuroMomentsStore: KuroMomentsStore,
    kuroFeaturePreferences: KuroFeaturePreferences,
    kuroStatsPreferences: KuroStatsPreferences,
    kuroSecretShelfManager: KuroSecretShelfManager,
) : ViewModel() {

    var downloadedOnly by preferences.downloadedOnly.asState(viewModelScope)
    var incognitoMode by preferences.incognitoMode.asState(viewModelScope)

    private var _downloadQueueState: MutableStateFlow<DownloadQueueState> = MutableStateFlow(DownloadQueueState.Stopped)
    val downloadQueueState: StateFlow<DownloadQueueState> = _downloadQueueState.asStateFlow()

    private val featureFlagsFlow = combine(
        kuroFeaturePreferences.releaseRadarEnabled.changes(),
        kuroFeaturePreferences.momentsEnabled.changes(),
        kuroFeaturePreferences.moodShelvesEnabled.changes(),
        kuroFeaturePreferences.rouletteEnabled.changes(),
    ) { radar, moments, mood, roulette ->
        FeatureFlagsSnapshot(
            releaseRadarEnabled = radar,
            momentsEnabled = moments,
            moodShelvesEnabled = mood,
            rouletteEnabled = roulette,
        )
    }

    private val kuroSignalsFlow = combine(
        kuroReadingSessionStore.sessions,
        kuroUpNextQueueStore.queueIds,
        kuroMomentsStore.moments,
        kuroSecretShelfManager.filterState,
        combine(featureFlagsFlow, kuroStatsPreferences.dailyChapterGoal.changes(), ::Pair),
    ) { sessions, queueIds, moments, stealth, (features, dailyChapterGoal) ->
        KuroSignalsSnapshot(
            sessions = sessions,
            queueIds = queueIds,
            moments = moments,
            stealth = stealth,
            features = features,
            goals = KuroReadingGoals(dailyChapters = dailyChapterGoal),
        )
    }

    val hubStats: StateFlow<KuroHubStats> = combine(
        getLibraryManga.subscribe().catch { emit(emptyList()) },
        getHistory.subscribe("").catch { emit(emptyList()) },
        kuroSignalsFlow,
    ) { rawLibrary, rawHistory, kuro ->
        val rawDistinct = rawLibrary.distinctBy { it.id }
        val categoriesByManga = rawDistinct.associate { it.id to it.categories }
        val stealth = kuro.stealth
        val visibleLibrary = rawDistinct.filterNot { stealth.isHidden(it.id, it.categories) }
        val visibleHistory = rawHistory.filterNot {
            stealth.isHidden(it.mangaId, categoriesByManga[it.mangaId].orEmpty())
        }
        val visibleSessions = kuro.sessions.filterNot {
            stealth.isHidden(it.mangaId, categoriesByManga[it.mangaId].orEmpty())
        }
        val visibleQueueIds = kuro.queueIds.filterNot {
            stealth.isHidden(it, categoriesByManga[it].orEmpty())
        }
        val visibleMoments = kuro.moments.filterNot {
            stealth.isHidden(it.mangaId, categoriesByManga[it.mangaId].orEmpty())
        }
        val totalReadDuration = if (stealth.isActive) {
            visibleSessions.sumOf { it.durationMillis }
        } else {
            runCatching { getTotalReadDuration.await() }.getOrDefault(0L)
        }
        val computed = KuroStatsCalculator.calculate(
            libraryManga = visibleLibrary,
            history = visibleHistory,
            sessions = visibleSessions,
            totalReadDurationFromDb = totalReadDuration,
            sourceNames = emptyMap(),
            goals = kuro.goals,
        )
        KuroHubStats(
            libraryCount = visibleLibrary.size,
            streakDays = computed.currentStreakDays,
            totalReadingMinutes = (computed.totalReadDurationMs / 60_000L).coerceAtLeast(0L),
            upNextCount = visibleQueueIds.size,
            momentsCount = visibleMoments.size,
            achievements = computed.achievements,
            recentMoments = visibleMoments.sortedByDescending { it.createdAt }.take(RECENT_MOMENTS),
            releaseRadarEnabled = kuro.features.releaseRadarEnabled,
            momentsEnabled = kuro.features.momentsEnabled,
            moodShelvesEnabled = kuro.features.moodShelvesEnabled,
            rouletteEnabled = kuro.features.rouletteEnabled,
            stealthEnabled = stealth.enabled,
        )
    }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), KuroHubStats())

    private data class FeatureFlagsSnapshot(
        val releaseRadarEnabled: Boolean,
        val momentsEnabled: Boolean,
        val moodShelvesEnabled: Boolean,
        val rouletteEnabled: Boolean,
    )

    private data class KuroSignalsSnapshot(
        val sessions: List<KuroReadingSession>,
        val queueIds: List<Long>,
        val moments: List<KuroMoment>,
        val stealth: StealthFilterState,
        val features: FeatureFlagsSnapshot,
        val goals: KuroReadingGoals,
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

private const val RECENT_MOMENTS = 10

sealed interface DownloadQueueState {
    data object Stopped : DownloadQueueState
    data class Paused(val pending: Int) : DownloadQueueState
    data class Downloading(val pending: Int) : DownloadQueueState
}
