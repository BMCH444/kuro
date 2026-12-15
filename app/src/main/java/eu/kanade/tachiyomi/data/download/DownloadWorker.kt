package eu.kanade.tachiyomi.data.download

import android.content.Context
import android.content.pm.ServiceInfo
import android.os.Build
import androidx.lifecycle.asFlow
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.ForegroundInfo
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import dev.zacsweers.metro.Inject
import eu.kanade.tachiyomi.data.notification.Notifications
import eu.kanade.tachiyomi.util.system.activeNetworkState
import eu.kanade.tachiyomi.util.system.notificationBuilder
import eu.kanade.tachiyomi.util.system.setForegroundSafely
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import mihon.app.di.AppGraph
import mihon.core.metro.metroGraph
import tachiyomi.domain.download.service.DownloadPreferences
import tachiyomi.domain.download.service.KuroSmartDownloadPreferences
import tachiyomi.i18n.R
import kotlin.time.Duration.Companion.seconds

/**
 * This worker owns the lifecycle of the downloader: it starts the downloader and stops it when the
 * worker is stopped by the system or there's no suitable network available.
 */
class DownloadWorker(context: Context, workerParams: WorkerParameters) : CoroutineWorker(context, workerParams) {

    private val graph: AppGraph = context.metroGraph()

    @Inject private lateinit var downloader: Downloader

    @Inject private lateinit var downloadPreferences: DownloadPreferences

    @Inject private lateinit var kuroSmartDownloadPreferences: KuroSmartDownloadPreferences

    init {
        graph.inject(this)
    }

    override suspend fun getForegroundInfo(): ForegroundInfo {
        val notification = applicationContext.notificationBuilder(Notifications.CHANNEL_DOWNLOADER_PROGRESS) {
            setContentTitle(applicationContext.getString(R.string.download_notifier_downloader_title))
            setSmallIcon(android.R.drawable.stat_sys_download)
        }.build()
        return ForegroundInfo(
            Notifications.ID_DOWNLOAD_CHAPTER_PROGRESS,
            notification,
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
            } else {
                0
            },
        )
    }

    override suspend fun doWork(): Result {
        val respectSchedule = inputData.getBoolean(KEY_RESPECT_SCHEDULE, false)
        if (respectSchedule &&
            kuroSmartDownloadPreferences.isScheduleActive() &&
            !kuroSmartDownloadPreferences.isNowWithinSchedule()
        ) {
            KuroDownloadTriggerWorker.scheduleAtNextWindow(
                context = applicationContext,
                delayMillis = kuroSmartDownloadPreferences.delayUntilNextWindowMillis(),
                wifiOnly = downloadPreferences.downloadOnlyOverWifi.get(),
            )
            return Result.success()
        }

        var networkIssue = networkIssue()
        if (networkIssue != null) {
            if (kuroSmartDownloadPreferences.smartDownloadsEnabled.get() &&
                kuroSmartDownloadPreferences.autoResumeOnReconnect.get() &&
                !downloader.manuallyPaused &&
                downloader.queueState.value.isNotEmpty()
            ) {
                KuroDownloadTriggerWorker.scheduleOnReconnect(
                    context = applicationContext,
                    wifiOnly = downloadPreferences.downloadOnlyOverWifi.get(),
                )
            }
            downloader.stop(networkIssue)
            return Result.failure()
        }

        if (!downloader.start()) return Result.failure()

        var pausedForSchedule = false
        try {
            setForegroundSafely()

            while (networkIssue == null && downloader.isRunning) {
                delay(1.seconds)
                if (respectSchedule &&
                    kuroSmartDownloadPreferences.isScheduleActive() &&
                    !kuroSmartDownloadPreferences.isNowWithinSchedule()
                ) {
                    pausedForSchedule = true
                    KuroDownloadTriggerWorker.scheduleAtNextWindow(
                        context = applicationContext,
                        delayMillis = kuroSmartDownloadPreferences.delayUntilNextWindowMillis(),
                        wifiOnly = downloadPreferences.downloadOnlyOverWifi.get(),
                    )
                    break
                }
                networkIssue = networkIssue()
            }
        } finally {
            // Stopped by WorkManager means already canceled, and taking the lock would then throw instead of stopping
            if (pausedForSchedule) {
                withContext(NonCancellable) { downloader.pause() }
            } else if (downloader.isRunning && (networkIssue != null || isStopped)) {
                if (networkIssue != null &&
                    kuroSmartDownloadPreferences.smartDownloadsEnabled.get() &&
                    kuroSmartDownloadPreferences.autoResumeOnReconnect.get() &&
                    !downloader.manuallyPaused &&
                    downloader.queueState.value.isNotEmpty()
                ) {
                    KuroDownloadTriggerWorker.scheduleOnReconnect(
                        context = applicationContext,
                        wifiOnly = downloadPreferences.downloadOnlyOverWifi.get(),
                    )
                }
                withContext(NonCancellable) { downloader.stop(networkIssue) }
            }
        }

        return Result.success()
    }

    private fun networkIssue(): String? {
        val state = applicationContext.activeNetworkState()
        return when {
            !state.isOnline -> applicationContext.getString(R.string.download_notifier_no_network)
            downloadPreferences.downloadOnlyOverWifi.get() && !state.isWifi ->
                applicationContext.getString(R.string.download_notifier_text_only_wifi)
            else -> null
        }
    }

    companion object {
        private const val TAG = "Downloader"
        private const val KEY_RESPECT_SCHEDULE = "respect_schedule"

        fun start(context: Context, respectSchedule: Boolean = false) {
            if (!respectSchedule) {
                KuroDownloadTriggerWorker.cancelAll(context)
            }
            val request = OneTimeWorkRequestBuilder<DownloadWorker>()
                .addTag(TAG)
                .setInputData(workDataOf(KEY_RESPECT_SCHEDULE to respectSchedule))
                .build()
            WorkManager.getInstance(context)
                .enqueueUniqueWork(TAG, ExistingWorkPolicy.REPLACE, request)
        }

        fun isRunningFlow(context: Context): Flow<Boolean> {
            return WorkManager.getInstance(context)
                .getWorkInfosForUniqueWorkLiveData(TAG)
                .asFlow()
                .map { list -> list.count { it.state == WorkInfo.State.RUNNING } == 1 }
        }
    }
}
