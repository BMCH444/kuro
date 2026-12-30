package eu.kanade.domain.kuro

import dev.icerock.moko.resources.StringResource
import tachiyomi.domain.source.model.isNovelSource
import tachiyomi.i18n.MR

/** The two sides of the app. Only Home, updates and history show them together. */
enum class KuroContentType(val titleRes: StringResource) {
    COMICS(MR.strings.kuro_content_comics),
    NOVELS(MR.strings.kuro_content_novels),
    ;

    fun includes(sourceId: Long): Boolean = of(sourceId) == this

    /** Whether a source is on this side and wanted. Novel plugins are added one by one, so their language is. */
    fun wants(sourceId: Long, language: String, enabledLanguages: Set<String>): Boolean {
        return includes(sourceId) && (this == NOVELS || language in enabledLanguages)
    }

    companion object {
        fun of(sourceId: Long): KuroContentType = if (isNovelSource(sourceId)) NOVELS else COMICS
    }
}
