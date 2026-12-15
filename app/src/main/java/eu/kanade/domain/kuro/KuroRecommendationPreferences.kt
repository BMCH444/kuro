package eu.kanade.domain.kuro

import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import tachiyomi.core.common.preference.Preference
import tachiyomi.core.common.preference.PreferenceStore

@Inject
@SingleIn(AppScope::class)
class KuroRecommendationPreferences(
    preferenceStore: PreferenceStore,
) {

    val recommendationsEnabled: Preference<Boolean> = preferenceStore.getBoolean(
        "kuro_recommendations_enabled",
        true,
    )

    val showOnHome: Preference<Boolean> = preferenceStore.getBoolean(
        "kuro_recommendations_show_on_home",
        true,
    )

    val showSimilarOnDetails: Preference<Boolean> = preferenceStore.getBoolean(
        "kuro_recommendations_show_similar_details",
        true,
    )

    val excludeAlreadyRead: Preference<Boolean> = preferenceStore.getBoolean(
        "kuro_recommendations_exclude_read",
        true,
    )
}
