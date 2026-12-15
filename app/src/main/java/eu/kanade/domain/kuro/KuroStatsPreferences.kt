package eu.kanade.domain.kuro

import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import tachiyomi.core.common.preference.Preference
import tachiyomi.core.common.preference.PreferenceStore

@Inject
@SingleIn(AppScope::class)
class KuroStatsPreferences(
    preferenceStore: PreferenceStore,
) {

    val statsEnabled: Preference<Boolean> = preferenceStore.getBoolean(
        "kuro_stats_enabled",
        true,
    )

    val mangaStatsCardEnabled: Preference<Boolean> = preferenceStore.getBoolean(
        "kuro_stats_manga_card_enabled",
        true,
    )

    val dailyChapterGoal: Preference<Int> = preferenceStore.getInt(
        "kuro_stats_daily_chapter_goal",
        5,
    )

    val weeklyChapterGoal: Preference<Int> = preferenceStore.getInt(
        "kuro_stats_weekly_chapter_goal",
        25,
    )

    val dailyMinutesGoal: Preference<Int> = preferenceStore.getInt(
        "kuro_stats_daily_minutes_goal",
        30,
    )
}
