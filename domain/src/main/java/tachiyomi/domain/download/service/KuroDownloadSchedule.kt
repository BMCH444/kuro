package tachiyomi.domain.download.service

import java.util.Locale

object KuroDownloadSchedule {

    fun isWithinWindow(currentHour: Int, startHour: Int, endHour: Int): Boolean {
        val hour = currentHour.coerceIn(0, 23)
        val start = startHour.coerceIn(0, 23)
        val end = endHour.coerceIn(0, 23)
        return when {
            start == end -> true
            start < end -> hour in start until end
            else -> hour >= start || hour < end
        }
    }

    fun delayMillisUntilWindowStart(
        nowHour: Int,
        nowMinute: Int,
        nowSecond: Int,
        startHour: Int,
        endHour: Int,
    ): Long {
        if (isWithinWindow(nowHour, startHour, endHour)) return 0L
        val nowTotalSeconds = (nowHour.coerceIn(0, 23) * 3600) +
            (nowMinute.coerceIn(0, 59) * 60) +
            nowSecond.coerceIn(0, 59)
        val startTotalSeconds = startHour.coerceIn(0, 23) * 3600
        var diffSeconds = startTotalSeconds - nowTotalSeconds
        if (diffSeconds <= 0) {
            diffSeconds += 24 * 3600
        }
        return (diffSeconds * 1000L).coerceAtLeast(60_000L)
    }

    fun formatHour(hour: Int): String {
        return "%02d:00".format(Locale.ENGLISH, hour.coerceIn(0, 23))
    }

    fun formatWindow(startHour: Int, endHour: Int): String {
        return "${formatHour(startHour)} – ${formatHour(endHour)}"
    }
}
