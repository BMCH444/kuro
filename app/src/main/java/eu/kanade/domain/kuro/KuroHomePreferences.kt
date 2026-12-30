package eu.kanade.domain.kuro

import dev.icerock.moko.resources.StringResource
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import tachiyomi.core.common.preference.Preference
import tachiyomi.core.common.preference.PreferenceStore
import tachiyomi.i18n.MR

enum class KuroHomeSection(val titleRes: StringResource) {
    HERO_WIDGET(MR.strings.kuro_home_section_hero),
    DAILY_GOAL(MR.strings.kuro_home_section_goal),
    CONTINUE_READING(MR.strings.kuro_home_section_continue),
    RECOMMENDED(MR.strings.kuro_rec_section_home),
    RECENTLY_ADDED(MR.strings.kuro_home_section_recent),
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
        defaultValue = HIDDEN_BY_DEFAULT,
        serializer = ::serializeHiddenSections,
        deserializer = ::deserializeHiddenSections,
    )

    fun resetLayout() {
        sectionOrder.delete()
        hiddenSections.delete()
    }

    companion object {
        val HIDDEN_BY_DEFAULT = setOf(KuroHomeSection.RECENTLY_ADDED)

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
