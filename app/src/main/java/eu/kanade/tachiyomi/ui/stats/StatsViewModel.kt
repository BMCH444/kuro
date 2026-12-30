package eu.kanade.tachiyomi.ui.stats

import android.content.Context
import androidx.compose.ui.util.fastDistinctBy
import androidx.compose.ui.util.fastFilter
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.binding
import dev.zacsweers.metrox.viewmodel.ViewModelKey
import eu.kanade.core.util.fastCountNot
import eu.kanade.domain.kuro.KuroReadMangas
import eu.kanade.domain.kuro.KuroReadingGoals
import eu.kanade.domain.kuro.KuroReadingSessionStore
import eu.kanade.domain.kuro.KuroStatsCalculator
import eu.kanade.domain.kuro.KuroStatsExportFormat
import eu.kanade.domain.kuro.KuroStatsExporter
import eu.kanade.domain.kuro.KuroStatsPreferences
import eu.kanade.presentation.more.stats.StatsScreenState
import eu.kanade.presentation.more.stats.data.StatsData
import eu.kanade.tachiyomi.core.security.KuroSecretShelfManager
import eu.kanade.tachiyomi.data.download.DownloadManager
import eu.kanade.tachiyomi.data.track.TrackerManager
import eu.kanade.tachiyomi.util.storage.getUriCompat
import eu.kanade.tachiyomi.util.system.startActivityOrToast
import eu.kanade.tachiyomi.util.system.toShareIntent
import eu.kanade.tachiyomi.util.system.toast
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.WhileSubscribed
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import tachiyomi.domain.history.interactor.GetHistory
import tachiyomi.domain.history.interactor.GetTotalReadDuration
import tachiyomi.domain.library.model.LibraryManga
import tachiyomi.domain.library.service.LibraryPreferences
import tachiyomi.domain.library.service.LibraryPreferences.Companion.MANGA_HAS_UNREAD
import tachiyomi.domain.library.service.LibraryPreferences.Companion.MANGA_NON_COMPLETED
import tachiyomi.domain.library.service.LibraryPreferences.Companion.MANGA_NON_READ
import tachiyomi.domain.manga.interactor.GetLibraryManga
import tachiyomi.domain.manga.model.MangaStatus
import tachiyomi.domain.source.service.SourceManager
import tachiyomi.domain.track.interactor.GetTracksPerManga
import tachiyomi.domain.track.model.Track
import tachiyomi.i18n.MR
import tachiyomi.source.local.isLocal
import java.io.File
import kotlin.time.Clock
import kotlin.time.Duration.Companion.seconds

@Inject
@ViewModelKey
@ContributesIntoMap(AppScope::class, binding = binding<ViewModel>())
class StatsViewModel(
    private val downloadManager: DownloadManager,
    private val getLibraryManga: GetLibraryManga,
    private val getHistory: GetHistory,
    private val getTotalReadDuration: GetTotalReadDuration,
    private val getTracksPerManga: GetTracksPerManga,
    private val preferences: LibraryPreferences,
    private val trackerManager: TrackerManager,
    private val sourceManager: SourceManager,
    private val kuroStatsPreferences: KuroStatsPreferences,
    private val kuroReadingSessionStore: KuroReadingSessionStore,
    private val kuroSecretShelfManager: KuroSecretShelfManager,
    private val readMangas: KuroReadMangas,
    private val json: Json,
) : ViewModel() {

    private val loggedInTrackers by lazy { trackerManager.loggedInTrackers() }

    private val goalsState = MutableStateFlow(readGoals())

    init {
        viewModelScope.launch {
            combine(
                kuroStatsPreferences.dailyChapterGoal.changes(),
                kuroStatsPreferences.weeklyChapterGoal.changes(),
                kuroStatsPreferences.dailyMinutesGoal.changes(),
            ) { daily, weekly, minutes ->
                KuroReadingGoals(
                    dailyChapters = daily,
                    weeklyChapters = weekly,
                    dailyMinutes = minutes,
                )
            }.collect { goalsState.value = it }
        }
    }

    val state: StateFlow<StatsScreenState> = combine(
        getLibraryManga.subscribe().catch { emit(emptyList()) },
        getHistory.subscribe("").catch { emit(emptyList()) },
        kuroReadingSessionStore.sessions,
        combine(
            kuroStatsPreferences.statsEnabled.changes(),
            goalsState,
            kuroSecretShelfManager.filterState,
            ::Triple,
        ),
    ) { rawLibraryManga, rawHistory, rawSessions, (kuroStatsEnabled, goals, stealth) ->
        val rawDistinct = rawLibraryManga.fastDistinctBy { it.id }
        val hiddenIds = if (!stealth.isActive) {
            emptySet()
        } else {
            val fromCats = rawDistinct
                .filter { item -> item.categories.any { it in stealth.secretCategoryIds } }
                .mapTo(HashSet()) { it.id }
            stealth.secretMangaIds + fromCats
        }
        val libraryManga = if (hiddenIds.isEmpty()) {
            rawLibraryManga
        } else {
            rawLibraryManga.filterNot { it.id in hiddenIds }
        }
        val distinctLibraryManga = libraryManga.fastDistinctBy { it.id }
        val history = if (hiddenIds.isEmpty()) {
            rawHistory
        } else {
            rawHistory.filterNot { it.mangaId in hiddenIds }
        }
        val sessions = if (hiddenIds.isEmpty()) {
            rawSessions
        } else {
            rawSessions.filterNot { it.mangaId in hiddenIds }
        }

        val mangaTrackMap = getMangaTrackMap(distinctLibraryManga)
        val scoredMangaTrackerMap = getScoredMangaTrackMap(mangaTrackMap)
        val meanScore = getTrackMeanScore(scoredMangaTrackerMap)

        val totalReadDuration = if (stealth.isActive) {
            sessions.sumOf { it.durationMillis }
        } else {
            getTotalReadDuration.await()
        }

        val overviewStatData = StatsData.Overview(
            libraryMangaCount = distinctLibraryManga.size,
            completedMangaCount = distinctLibraryManga.count {
                it.manga.status == MangaStatus.Completed && it.unreadCount == 0L
            },
            totalReadDuration = totalReadDuration,
        )

        val titlesStatData = StatsData.Titles(
            globalUpdateItemCount = getGlobalUpdateItemCount(libraryManga),
            startedMangaCount = distinctLibraryManga.count { it.hasStarted },
            localMangaCount = distinctLibraryManga.count { it.manga.isLocal() },
        )

        val downloadCount = if (stealth.isActive) {
            downloadManager.getDownloadCounts(distinctLibraryManga.map { it.manga }).values.sum()
        } else {
            downloadManager.getDownloadCount()
        }

        val chaptersStatData = StatsData.Chapters(
            totalChapterCount = distinctLibraryManga.sumOf { it.totalChapters }.toInt(),
            readChapterCount = distinctLibraryManga.sumOf { it.readCount }.toInt(),
            downloadCount = downloadCount,
        )

        val trackersStatData = StatsData.Trackers(
            trackedTitleCount = mangaTrackMap.count { it.value.isNotEmpty() },
            meanScore = meanScore,
            trackerCount = loggedInTrackers.size,
        )

        val kuroStats = if (kuroStatsEnabled) {
            val sourceNames = distinctLibraryManga
                .asSequence()
                .map { it.manga.source }
                .distinct()
                .associateWith { sourceId ->
                    runCatching { sourceManager.getOrStub(sourceId).name }.getOrDefault(sourceId.toString())
                }
            KuroStatsCalculator.calculate(
                libraryManga = distinctLibraryManga,
                history = history,
                sessions = sessions,
                totalReadDurationFromDb = totalReadDuration,
                sourceNames = sourceNames,
                goals = goals,
            )
        } else {
            null
        }

        val mangas = if (kuroStats != null) readMangas.await(kuroStats.records, distinctLibraryManga) else emptyMap()

        StatsScreenState.Success(
            overview = overviewStatData,
            titles = titlesStatData,
            chapters = chaptersStatData,
            trackers = trackersStatData,
            kuroStats = kuroStats,
            mangas = mangas,
        )
    }
        .flowOn(Dispatchers.IO)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5.seconds), StatsScreenState.Loading)

    private fun readGoals(): KuroReadingGoals {
        return KuroReadingGoals(
            dailyChapters = kuroStatsPreferences.dailyChapterGoal.get(),
            weeklyChapters = kuroStatsPreferences.weeklyChapterGoal.get(),
            dailyMinutes = kuroStatsPreferences.dailyMinutesGoal.get(),
        )
    }

    fun updateGoals(goals: KuroReadingGoals) {
        kuroStatsPreferences.dailyChapterGoal.set(goals.dailyChapters)
        kuroStatsPreferences.weeklyChapterGoal.set(goals.weeklyChapters)
        kuroStatsPreferences.dailyMinutesGoal.set(goals.dailyMinutes)
        goalsState.value = goals
    }

    fun exportStats(context: Context, format: KuroStatsExportFormat) {
        val currentStats = (state.value as? StatsScreenState.Success)?.kuroStats ?: return
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val exportedAt = Clock.System.now().toString()
                val payload = when (format) {
                    KuroStatsExportFormat.JSON -> KuroStatsExporter.toJson(currentStats, exportedAt, json)
                    KuroStatsExportFormat.CSV -> KuroStatsExporter.toCsv(currentStats, exportedAt)
                }
                val dir = context.externalCacheDir ?: context.cacheDir
                val file = File(dir, "kuro_reading_stats.${format.fileExtension}")
                file.writeText(payload)
                val uri = file.getUriCompat(context)
                withContext(Dispatchers.Main) {
                    context.startActivityOrToast(uri.toShareIntent(context, type = format.mimeType))
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                withContext(Dispatchers.Main) {
                    context.toast(MR.strings.internal_error)
                }
            }
        }
    }

    private fun getGlobalUpdateItemCount(libraryManga: List<LibraryManga>): Int {
        val includedCategories = preferences.updateCategories.get().map { it.toLong() }
        val excludedCategories = preferences.updateCategoriesExclude.get().map { it.toLong() }
        val updateRestrictions = preferences.autoUpdateMangaRestrictions.get()

        return libraryManga.filter {
            val included = includedCategories.isEmpty() || it.categories.intersect(includedCategories).isNotEmpty()
            val excluded = it.categories.intersect(excludedCategories).isNotEmpty()
            included && !excluded
        }
            .fastCountNot {
                (MANGA_NON_COMPLETED in updateRestrictions && it.manga.status == MangaStatus.Completed) ||
                    (MANGA_HAS_UNREAD in updateRestrictions && it.unreadCount != 0L) ||
                    (MANGA_NON_READ in updateRestrictions && it.totalChapters > 0 && !it.hasStarted)
            }
    }

    private suspend fun getMangaTrackMap(libraryManga: List<LibraryManga>): Map<Long, List<Track>> {
        val loggedInTrackerIds = loggedInTrackers.map { it.id }.toHashSet()
        if (loggedInTrackerIds.isEmpty()) return emptyMap()

        val tracksPerManga = getTracksPerManga.await()
        return libraryManga.associate { manga ->
            val tracks = tracksPerManga[manga.id].orEmpty()
                .fastFilter { it.trackerId in loggedInTrackerIds }

            manga.id to tracks
        }
    }

    private fun getScoredMangaTrackMap(mangaTrackMap: Map<Long, List<Track>>): Map<Long, List<Track>> {
        return mangaTrackMap.mapNotNull { (mangaId, tracks) ->
            val trackList = tracks.mapNotNull { track ->
                track.takeIf { it.score > 0.0 }
            }
            if (trackList.isEmpty()) return@mapNotNull null
            mangaId to trackList
        }.toMap()
    }

    private fun getTrackMeanScore(scoredMangaTrackMap: Map<Long, List<Track>>): Double {
        return scoredMangaTrackMap
            .map { (_, tracks) ->
                tracks.map(::get10PointScore).average()
            }
            .fastFilter { !it.isNaN() }
            .average()
    }

    private fun get10PointScore(track: Track): Double {
        val service = trackerManager.get(track.trackerId)!!
        return service.get10PointScore(track)
    }
}
