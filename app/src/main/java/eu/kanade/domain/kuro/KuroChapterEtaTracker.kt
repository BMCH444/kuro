package eu.kanade.domain.kuro

import kotlin.math.roundToInt

/**
 * Tracks live per-page reading pace within the active chapter to estimate time remaining.
 */
class KuroChapterEtaTracker(
    private val defaultSecondsPerPage: Double = 12.0,
) {
    private var activeChapterId: Long? = null
    private var lastPage: Int = 0
    private var lastChangeMillis: Long = 0L
    private val sampleSeconds = ArrayDeque<Double>(MAX_SAMPLES)

    fun resetForChapter(chapterId: Long, nowMillis: Long) {
        activeChapterId = chapterId
        lastPage = 0
        lastChangeMillis = nowMillis
        sampleSeconds.clear()
    }

    fun onPageChanged(chapterId: Long, currentPage: Int, nowMillis: Long) {
        if (currentPage <= 0) return
        if (activeChapterId != chapterId) {
            activeChapterId = chapterId
            lastPage = currentPage
            lastChangeMillis = nowMillis
            sampleSeconds.clear()
            return
        }

        if (currentPage == lastPage) return

        val deltaPages = currentPage - lastPage
        val elapsedSec = (nowMillis - lastChangeMillis) / 1000.0
        if (deltaPages == 1 && lastChangeMillis > 0L && elapsedSec in MIN_VALID_PAGE_SEC..MAX_VALID_PAGE_SEC) {
            if (sampleSeconds.size >= MAX_SAMPLES) {
                sampleSeconds.removeFirst()
            }
            sampleSeconds.addLast(elapsedSec)
        }
        lastPage = currentPage
        lastChangeMillis = nowMillis
    }

    fun averageSecondsPerPage(): Double {
        return if (sampleSeconds.size >= MIN_SAMPLES_FOR_PACE) {
            sampleSeconds.average()
        } else {
            defaultSecondsPerPage
        }
    }

    fun estimateRemainingSeconds(currentPage: Int, totalPages: Int): Int? {
        if (totalPages <= 1 || currentPage <= 0 || currentPage >= totalPages) return null
        val remainingPages = totalPages - currentPage
        return (remainingPages * averageSecondsPerPage()).roundToInt().coerceAtLeast(1)
    }

    companion object {
        private const val MIN_VALID_PAGE_SEC = 1.5
        private const val MAX_VALID_PAGE_SEC = 120.0
        private const val MIN_SAMPLES_FOR_PACE = 2
        private const val MAX_SAMPLES = 12

        fun progressFraction(currentPage: Int, totalPages: Int): Float {
            if (totalPages <= 0 || currentPage <= 0) return 0f
            return (currentPage.toFloat() / totalPages.toFloat()).coerceIn(0f, 1f)
        }
    }
}
