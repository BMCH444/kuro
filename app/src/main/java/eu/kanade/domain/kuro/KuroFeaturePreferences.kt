package eu.kanade.domain.kuro

import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import tachiyomi.core.common.preference.Preference
import tachiyomi.core.common.preference.PreferenceStore

@Inject
@SingleIn(AppScope::class)
class KuroFeaturePreferences(
    preferenceStore: PreferenceStore,
) {

    val releaseRadarEnabled: Preference<Boolean> = preferenceStore.getBoolean(
        "kuro_feature_release_radar_enabled",
        true,
    )

    val momentsEnabled: Preference<Boolean> = preferenceStore.getBoolean(
        "kuro_feature_moments_enabled",
        true,
    )

    val moodShelvesEnabled: Preference<Boolean> = preferenceStore.getBoolean(
        "kuro_feature_mood_shelves_enabled",
        true,
    )

    val rouletteEnabled: Preference<Boolean> = preferenceStore.getBoolean(
        "kuro_feature_roulette_enabled",
        true,
    )
}
