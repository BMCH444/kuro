package eu.kanade.tachiyomi.data.download

import androidx.compose.runtime.Immutable
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import eu.kanade.tachiyomi.data.download.model.Download
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale

@Immutable
data class KuroDownloadMetricsSnapshot(
    val bytesPerSecond: Long = 0L,
    val etaSeconds: Long? = null,
    val isActive: Boolean = false,
)

@Inject
@SingleIn(AppScope::class)
class KuroDownloadMetrics {

    private val metricsLock = Any()
    private val byteWindow = ArrayDeque<Pair<Long, Long>>()

    private var avgBytesPerPage: Double = DEFAULT_BYTES_PER_PAGE
    private var avgPagesPerChapter: Double = DEFAULT_PAGES_PER_CHAPTER
    private var lastPendingBytesEstimate: Double = 0.0
    private var lastIsActive: Boolean = false
    private var lastEmitTimeMs: Long = 0L

    private val _snapshot = MutableStateFlow(KuroDownloadMetricsSnapshot())
    val snapshot: StateFlow<KuroDownloadMetricsSnapshot> = _snapshot.asStateFlow()

    fun recordBytes(bytes: Long, nowMs: Long = System.currentTimeMillis()) {
        if (bytes <= 0L) return
        val emitSnapshot = synchronized(metricsLock) {
            byteWindow.addLast(nowMs to bytes)
            pruneWindow(nowMs)
            if (lastIsActive && nowMs - lastEmitTimeMs >= EMIT_INTERVAL_MS) {
                lastEmitTimeMs = nowMs
                computeSnapshotLocked(nowMs)
            } else {
                null
            }
        }
        if (emitSnapshot != null) {
            _snapshot.value = emitSnapshot
        }
    }

    fun recordPageCompleted(pageBytes: Long) {
        if (pageBytes <= 0L) return
        synchronized(metricsLock) {
            avgBytesPerPage = (avgBytesPerPage * 0.7) + (pageBytes.toDouble() * 0.3)
        }
    }

    fun updateQueueSnapshot(
        queue: List<Download>,
        isRunning: Boolean,
        nowMs: Long = System.currentTimeMillis(),
    ) {
        val next = synchronized(metricsLock) {
            pruneWindow(nowMs)
            val pending = queue.filter {
                it.status == Download.State.QUEUE || it.status == Download.State.DOWNLOADING
            }
            val knownPageCounts = pending.mapNotNull { dl -> dl.pages?.size?.takeIf { it > 0 } }
            if (knownPageCounts.isNotEmpty()) {
                avgPagesPerChapter = (avgPagesPerChapter * 0.6) + (knownPageCounts.average() * 0.4)
            }
            val remainingPages = pending.sumOf { dl ->
                val pages = dl.pages
                if (pages != null) {
                    (pages.size - dl.downloadedImages).coerceAtLeast(0).toDouble()
                } else {
                    avgPagesPerChapter
                }
            }
            lastPendingBytesEstimate = remainingPages * avgBytesPerPage
            val wasActive = lastIsActive
            lastIsActive = isRunning && pending.isNotEmpty()
            if (!lastIsActive || !wasActive || nowMs - lastEmitTimeMs >= QUEUE_EMIT_INTERVAL_MS) {
                lastEmitTimeMs = nowMs
                computeSnapshotLocked(nowMs)
            } else {
                null
            }
        }
        if (next != null) {
            _snapshot.value = next
        }
    }

    fun reset() {
        synchronized(metricsLock) {
            byteWindow.clear()
            lastPendingBytesEstimate = 0.0
            lastIsActive = false
            lastEmitTimeMs = 0L
        }
        _snapshot.value = KuroDownloadMetricsSnapshot()
    }

    private fun pruneWindow(nowMs: Long) {
        val cutoff = nowMs - WINDOW_MS
        while (byteWindow.isNotEmpty() && byteWindow.first().first < cutoff) {
            byteWindow.removeFirst()
        }
    }

    private fun computeSnapshotLocked(nowMs: Long): KuroDownloadMetricsSnapshot {
        if (!lastIsActive) {
            return KuroDownloadMetricsSnapshot()
        }
        val bytesInWindow = byteWindow.sumOf { it.second }
        val oldestTs = byteWindow.firstOrNull()?.first ?: nowMs
        val elapsedMs = (nowMs - oldestTs).coerceIn(1_000L, WINDOW_MS)
        val bytesPerSec = if (bytesInWindow > 0L) {
            (bytesInWindow * 1000L) / elapsedMs
        } else {
            0L
        }
        val etaSeconds = if (bytesPerSec > 0L && lastPendingBytesEstimate > 0.0) {
            (lastPendingBytesEstimate / bytesPerSec.toDouble()).toLong().coerceAtLeast(1L)
        } else {
            null
        }
        return KuroDownloadMetricsSnapshot(
            bytesPerSecond = bytesPerSec,
            etaSeconds = etaSeconds,
            isActive = true,
        )
    }

    companion object {
        private const val WINDOW_MS = 5_000L
        private const val EMIT_INTERVAL_MS = 500L
        private const val QUEUE_EMIT_INTERVAL_MS = 300L
        private const val DEFAULT_BYTES_PER_PAGE = 350_000.0
        private const val DEFAULT_PAGES_PER_CHAPTER = 20.0

        fun formatSpeed(bytesPerSecond: Long): String {
            val safe = bytesPerSecond.coerceAtLeast(0L)
            return when {
                safe < 1024L -> "$safe B/s"
                safe < 10_240L -> "%.1f KB/s".format(Locale.ENGLISH, safe / 1024.0)
                safe < 1024L * 1024L -> "%.0f KB/s".format(Locale.ENGLISH, safe / 1024.0)
                else -> "%.1f MB/s".format(Locale.ENGLISH, safe / (1024.0 * 1024.0))
            }
        }

        fun formatEta(etaSeconds: Long): String {
            val safe = etaSeconds.coerceAtLeast(0L)
            val hours = safe / 3600L
            val minutes = (safe % 3600L) / 60L
            val seconds = safe % 60L
            return when {
                hours > 0L -> "${hours}h ${minutes}m"
                minutes > 0L -> "${minutes}m ${seconds}s"
                else -> "${seconds}s"
            }
        }

        fun formatStorageSize(bytes: Long): String {
            val safe = bytes.coerceAtLeast(0L)
            return when {
                safe == 0L -> "0 MB"
                safe < 1024L * 1024L * 1024L -> "%.1f MB".format(Locale.ENGLISH, safe / (1024.0 * 1024.0))
                else -> "%.2f GB".format(Locale.ENGLISH, safe / (1024.0 * 1024.0 * 1024.0))
            }
        }
    }
}
