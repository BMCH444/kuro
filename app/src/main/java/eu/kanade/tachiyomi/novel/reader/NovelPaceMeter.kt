package eu.kanade.tachiyomi.novel.reader

import kotlin.math.roundToInt
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant

/** Learns how many letters are read a minute from how far the page has moved on and in what time. */
class NovelPaceMeter {
    private var since: Instant? = null
    private var chapterId = -1L
    private var letters = 0

    fun reset() {
        since = null
    }

    /** Tells the pace, up to now [current], once enough of the chapter was read to know it better. */
    fun onRead(readChapterId: Long, readLetters: Int, now: Instant, current: Int): Int? {
        val start = since
        if (start == null || readChapterId != chapterId || readLetters < letters) {
            since = now
            chapterId = readChapterId
            letters = readLetters
            return null
        }
        val elapsed = now - start
        if (elapsed < 1.minutes) return null
        val pace = (readLetters - letters) / (elapsed / 1.minutes)
        since = now
        letters = readLetters
        // Slower is a phone left lying, and faster is looking for a place
        if (pace !in SLOWEST..FASTEST) return null
        return (current * (1 - WEIGHT) + pace * WEIGHT).roundToInt()
    }

    private companion object {
        const val SLOWEST = 200.0
        const val FASTEST = 3000.0
        const val WEIGHT = 0.3
    }
}
