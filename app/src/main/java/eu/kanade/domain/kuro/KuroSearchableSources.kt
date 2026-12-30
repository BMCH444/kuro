package eu.kanade.domain.kuro

import dev.zacsweers.metro.Inject
import eu.kanade.domain.source.service.SourcePreferences
import eu.kanade.tachiyomi.source.Source
import tachiyomi.domain.source.model.StubSource
import tachiyomi.domain.source.model.legacyLang
import tachiyomi.domain.source.service.SourceManager
import tachiyomi.source.local.isLocal

/** The online sources of the side being browsed that are turned on, in the order the user prefers them. */
@Inject
class KuroSearchableSources(
    private val sourcePreferences: SourcePreferences,
    private val sourceManager: SourceManager,
) {
    suspend fun get(pinnedOnly: Boolean = false): List<Source> {
        val contentType = sourcePreferences.kuroContentType.get()
        val enabledLanguages = sourcePreferences.enabledLanguages.get()
        val disabledSources = sourcePreferences.disabledSources.get()
        val pinnedSources = sourcePreferences.pinnedSources.get()
        return KuroSourcePriorityEngine.sortByPriority(
            items = sourceManager.getAll()
                .filter { source ->
                    !source.isLocal() &&
                        source !is StubSource &&
                        contentType.wants(source.id, source.legacyLang, enabledLanguages) &&
                        "${source.id}" !in disabledSources &&
                        (!pinnedOnly || "${source.id}" in pinnedSources)
                },
            idSelector = { it.id },
            nameSelector = { it.name },
            primarySourceId = sourcePreferences.primarySourceId(contentType).get().takeIf { it >= 0L },
            customOrder = sourcePreferences.sourcePriorityOrder(contentType).get(),
            pinnedIds = pinnedSources,
        )
    }
}
