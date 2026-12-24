package eu.kanade.domain.kuro

import dev.zacsweers.metro.Inject
import eu.kanade.domain.source.service.SourcePreferences
import eu.kanade.tachiyomi.source.Source
import tachiyomi.domain.source.model.StubSource
import tachiyomi.domain.source.model.legacyLang
import tachiyomi.domain.source.service.SourceManager
import tachiyomi.source.local.isLocal

/** The online sources that are turned on, in the order the user prefers them. */
@Inject
class KuroSearchableSources(
    private val sourcePreferences: SourcePreferences,
    private val sourceManager: SourceManager,
) {
    suspend fun get(pinnedOnly: Boolean = false): List<Source> {
        val enabledLanguages = sourcePreferences.enabledLanguages.get()
        val disabledSources = sourcePreferences.disabledSources.get()
        val pinnedSources = sourcePreferences.pinnedSources.get()
        return KuroSourcePriorityEngine.sortByPriority(
            items = sourceManager.getAll()
                .filter { source ->
                    !source.isLocal() &&
                        source !is StubSource &&
                        source.legacyLang in enabledLanguages &&
                        "${source.id}" !in disabledSources &&
                        (!pinnedOnly || "${source.id}" in pinnedSources)
                },
            idSelector = { it.id },
            nameSelector = { it.name },
            primarySourceId = sourcePreferences.kuroPrimaryBrowseSourceId.get().takeIf { it >= 0L },
            customOrder = sourcePreferences.kuroSourcePriorityOrder.get(),
            pinnedIds = pinnedSources,
        )
    }
}
