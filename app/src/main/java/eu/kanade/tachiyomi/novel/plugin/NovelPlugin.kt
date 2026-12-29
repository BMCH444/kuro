package eu.kanade.tachiyomi.novel.plugin

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject
import tachiyomi.domain.source.model.novelSourceId

/** A plugin as listed by its repository. */
@Serializable
data class NovelPlugin(
    val id: String,
    val name: String,
    val site: String,
    val lang: String,
    val version: String,
    val url: String,
    val iconUrl: String = "",
) {
    val sourceId: Long
        get() = novelSourceId(id)

    /** Repositories write the language's own name, sometimes behind a direction mark. */
    val language: String
        get() = lang.trim { it.isWhitespace() || Character.getType(it) == Character.FORMAT.toInt() }

    val languageCode: String
        get() = LANGUAGE_CODES[language] ?: "other"
}

/** What a plugin says about itself once it runs, kept so its source can be listed without running it. */
@Serializable
data class NovelPluginDescription(
    val id: String,
    val filters: List<JsonObject> = emptyList(),
    val imageHeaders: Map<String, String> = emptyMap(),
    val hasPages: Boolean = false,
    val novelUrl: String? = null,
    val chapterUrl: String? = null,
)

@Serializable
data class InstalledNovelPlugin(
    val plugin: NovelPlugin,
    val description: NovelPluginDescription,
)

internal fun isNewerVersion(candidate: String, current: String): Boolean {
    val candidateParts = candidate.split('.').map { it.toIntOrNull() ?: 0 }
    val currentParts = current.split('.').map { it.toIntOrNull() ?: 0 }
    for (index in 0 until maxOf(candidateParts.size, currentParts.size)) {
        val difference = candidateParts.getOrElse(index) { 0 } - currentParts.getOrElse(index) { 0 }
        if (difference != 0) return difference > 0
    }
    return false
}

private val LANGUAGE_CODES = mapOf(
    "العربية" to "ar",
    "English" to "en",
    "Français" to "fr",
    "Español" to "es",
    "Português" to "pt",
    "Türkçe" to "tr",
    "Русский" to "ru",
    "Українська" to "uk",
    "Polski" to "pl",
    "Bahasa Indonesia" to "id",
    "Tiếng Việt" to "vi",
    "ไทย" to "th",
    "日本語" to "ja",
    "조선말, 한국어" to "ko",
    "中文, 汉语, 漢語" to "zh",
    "বাংলা" to "bn",
    "Multi" to "all",
)
