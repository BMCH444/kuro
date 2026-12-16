package eu.kanade.tachiyomi.data.download

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import dev.zacsweers.metro.Inject
import mihon.app.di.AppGraph
import mihon.core.metro.metroGraph
import tachiyomi.domain.download.service.DownloadPreferences
import tachiyomi.domain.download.service.KuroSmartDownloadPreferences
import java.util.concurrent.TimeUnit

class KuroDownloadTriggerWorker(
    context: Context,
    workerParams: WorkerParameters,
) : CoroutineWorker(context, workerParams) {

    private val graph: AppGraph = context.metroGraph()

    @Inject private lateinit var downloader: Downloader

    @Inject private lateinit var downloadPreferences: DownloadPreferences

    @Inject private lateinit var kuroSmartDownloadPreferences: KuroSmartDownloadPreferences

    init {
        graph.inject(this)
    }

    override suspend fun doWork(): Result {
        if (downloader.manuallyPaused || downloader.queueState.value.isEmpty()) {
            return Result.success()
        }

        if (kuroSmartDownloadPreferences.isScheduleActive() && !kuroSmartDownloadPreferences.isNowWithinSchedule()) {
            scheduleAtNextWindow(
                context = applicationContext,
                delayMillis = kuroSmartDownloadPreferences.delayUntilNextWindowMillis(),
                wifiOnly = downloadPreferences.downloadOnlyOverWifi.get(),
            )
            return Result.success()
        }

        DownloadWorker.start(applicationContext, respectSchedule = true)
        return Result.success()
    }

    companion object {
        private const val WORK_RECONNECT = "KuroDownloadReconnectTrigger"
        private const val WORK_SCHEDULE = "KuroDownloadScheduleTrigger"

        fun scheduleOnReconnect(context: Context, wifiOnly: Boolean) {
            val networkType = if (wifiOnly) NetworkType.UNMETERED else NetworkType.CONNECTED
            val request = OneTimeWorkRequestBuilder<KuroDownloadTriggerWorker>()
                .setConstraints(Constraints.Builder().setRequiredNetworkType(networkType).build())
                .build()
            WorkManager.getInstance(context)
                .enqueueUniqueWork(WORK_RECONNECT, ExistingWorkPolicy.REPLACE, request)
        }

        fun scheduleAtNextWindow(context: Context, delayMillis: Long, wifiOnly: Boolean) {
            val networkType = if (wifiOnly) NetworkType.UNMETERED else NetworkType.CONNECTED
            val safeDelayMs = delayMillis.coerceAtLeast(60_000L)
            val request = OneTimeWorkRequestBuilder<KuroDownloadTriggerWorker>()
                .setInitialDelay(safeDelayMs, TimeUnit.MILLISECONDS)
                .setConstraints(Constraints.Builder().setRequiredNetworkType(networkType).build())
                .build()
            WorkManager.getInstance(context)
                .enqueueUniqueWork(WORK_SCHEDULE, ExistingWorkPolicy.REPLACE, request)
        }

        fun cancelSchedule(context: Context) {
            WorkManager.getInstance(context).cancelUniqueWork(WORK_SCHEDULE)
        }

        fun cancelAll(context: Context) {
            val wm = WorkManager.getInstance(context)
            wm.cancelUniqueWork(WORK_RECONNECT)
            wm.cancelUniqueWork(WORK_SCHEDULE)
        }
    }
}
