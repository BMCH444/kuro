package eu.kanade.domain.kuro

import dev.icerock.moko.resources.StringResource
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import tachiyomi.core.common.preference.Preference
import tachiyomi.core.common.preference.PreferenceStore
import tachiyomi.core.common.preference.getEnum
import tachiyomi.i18n.MR

enum class KuroHomeSection(val titleRes: StringResource) {
    HERO_WIDGET(MR.strings.kuro_home_section_hero),
    DAILY_GOAL(MR.strings.kuro_home_section_goal),
    STATS_WIDGET(MR.strings.kuro_home_section_stats),
    CONTINUE_READING(MR.strings.kuro_home_section_continue),
    RECOMMENDED(MR.strings.kuro_rec_section_home),
    RECENTLY_ADDED(MR.strings.kuro_home_section_recent),
    FAVORITES(MR.strings.kuro_home_section_favorites),
}

enum class KuroHomeDisplayMode(val titleRes: StringResource) {
    GRID(MR.strings.kuro_home_display_grid),
    LIST(MR.strings.kuro_home_display_list),
}

enum class KuroCoverSize(val titleRes: StringResource, val columns: Int) {
    SMALL(MR.strings.kuro_home_cover_small, 4),
    MEDIUM(MR.strings.kuro_home_cover_medium, 3),
    LARGE(MR.strings.kuro_home_cover_large, 2),
}

@Inject
@SingleIn(AppScope::class)
class KuroHomePreferences(
    preferenceStore: PreferenceStore,
) {

    val sectionOrder: Preference<List<KuroHomeSection>> = preferenceStore.getObjectFromString(
        key = "kuro_home_section_order",
        defaultValue = KuroHomeSection.entries,
        serializer = ::serializeSectionOrder,
        deserializer = ::deserializeSectionOrder,
    )

    val hiddenSections: Preference<Set<KuroHomeSection>> = preferenceStore.getObjectFromString(
        key = "kuro_home_hidden_sections_v2",
        defaultValue = emptySet(),
        serializer = ::serializeHiddenSections,
        deserializer = ::deserializeHiddenSections,
    )

    val displayMode: Preference<KuroHomeDisplayMode> = preferenceStore.getEnum(
        key = "kuro_home_display_mode",
        defaultValue = KuroHomeDisplayMode.GRID,
    )

    val coverSize: Preference<KuroCoverSize> = preferenceStore.getEnum(
        key = "kuro_home_cover_size",
        defaultValue = KuroCoverSize.MEDIUM,
    )

    fun resetLayout() {
        sectionOrder.delete()
        hiddenSections.delete()
        displayMode.delete()
        coverSize.delete()
    }

    companion object {
        fun serializeSectionOrder(sections: List<KuroHomeSection>): String {
            return sections.joinToString(",") { it.name }
        }

        fun deserializeSectionOrder(raw: String): List<KuroHomeSection> {
            val parsed = raw.split(",")
                .mapNotNull { token ->
                    val trimmed = token.trim()
                    if (trimmed.isEmpty()) {
                        null
                    } else {
                        KuroHomeSection.entries.firstOrNull { it.name == trimmed }
                    }
                }
                .distinct()
            val missing = KuroHomeSection.entries.filterNot { it in parsed }
            return parsed + missing
        }

        fun serializeHiddenSections(sections: Set<KuroHomeSection>): String {
            return sections.joinToString(",") { it.name }
        }

        fun deserializeHiddenSections(raw: String): Set<KuroHomeSection> {
            return raw.split(",")
                .mapNotNull { token ->
                    val trimmed = token.trim()
                    if (trimmed.isEmpty()) {
                        null
                    } else {
                        KuroHomeSection.entries.firstOrNull { it.name == trimmed }
                    }
                }
                .toSet()
        }
    }
}
