package eu.kanade.domain.kuro

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlin.math.min

enum class KuroTranslationProvider(
    val id: String,
    val defaultModel: String,
    val costSavingModel: String,
    val defaultBaseUrl: String,
    val requiresApiKey: Boolean = true,
    val supportsCustomBaseUrl: Boolean = false,
    val supportsCustomModel: Boolean = true,
) {
    GEMINI(
        id = "gemini",
        defaultModel = "gemini-3.5-flash-lite",
        costSavingModel = "gemini-3.5-flash-lite",
        defaultBaseUrl = "https://generativelanguage.googleapis.com/v1beta",
    ),
    OPENAI(
        id = "openai",
        defaultModel = "gpt-4o",
        costSavingModel = "gpt-4o-mini",
        defaultBaseUrl = "https://api.openai.com/v1",
    ),
    OPENROUTER(
        id = "openrouter",
        defaultModel = "google/gemini-2.5-flash",
        costSavingModel = "openrouter/free",
        defaultBaseUrl = "https://openrouter.ai/api/v1",
    ),
    CLAUDE(
        id = "claude",
        defaultModel = "claude-sonnet-4-20250514",
        costSavingModel = "claude-haiku-4-5-20251001",
        defaultBaseUrl = "https://api.anthropic.com/v1",
    ),
    CUSTOM_OPENAI(
        id = "custom_openai",
        defaultModel = "gpt-4o-mini",
        costSavingModel = "gpt-4o-mini",
        defaultBaseUrl = "https://api.openai.com/v1",
        requiresApiKey = false,
        supportsCustomBaseUrl = true,
    ),
    OCR_SPACE(
        id = "ocr_space",
        defaultModel = "ocr-engine-2",
        costSavingModel = "ocr-engine-1",
        defaultBaseUrl = "https://api.ocr.space/parse/image",
        supportsCustomModel = false,
    ),
}

enum class KuroSourceLanguage(
    val code: String,
    val ocrSpaceCode: String,
    val promptLabel: String,
) {
    AUTO("auto", "eng", "English, Japanese, Korean, or Chinese"),
    ENGLISH("en", "eng", "English"),
    JAPANESE("ja", "jpn", "Japanese"),
    KOREAN("ko", "kor", "Korean"),
    CHINESE("zh", "chs", "Chinese"),
}

enum class KuroTargetLanguage(
    val code: String,
    val promptLabel: String,
    val isRtl: Boolean,
) {
    ARABIC("ar", "Arabic", isRtl = true),
    ENGLISH("en", "English", isRtl = false),
    FRENCH("fr", "French", isRtl = false),
    SPANISH("es", "Spanish", isRtl = false),
    GERMAN("de", "German", isRtl = false),
    TURKISH("tr", "Turkish", isRtl = false),
    INDONESIAN("id", "Indonesian", isRtl = false),
    RUSSIAN("ru", "Russian", isRtl = false),
    JAPANESE("ja", "Japanese", isRtl = false),
}

@Serializable
data class KuroVocabItem(
    val word: String,
    val meaning: String,
)

@Serializable
data class KuroSnippetTranslation(
    val id: String,
    val originalText: String,
    val translatedText: String,
    val vocabulary: List<KuroVocabItem> = emptyList(),
    val sourceLang: String,
    val targetLang: String,
    val provider: String,
    val model: String,
    val isRtl: Boolean = true,
    val createdAtMillis: Long,
)

@Serializable
data class KuroTranslationUsage(
    val totalRequests: Long = 0L,
    val cacheHits: Long = 0L,
    val skippedBlankPages: Long = 0L,
    val totalInputTokens: Long = 0L,
    val totalOutputTokens: Long = 0L,
    val estimatedCostUsd: Double = 0.0,
)

data class KuroParsedSnippet(
    val originalText: String,
    val translatedText: String,
    val vocabulary: List<KuroVocabItem>,
    val isRtl: Boolean,
)

object KuroTranslationCostEstimator {

    fun resolveEffectiveModel(
        provider: KuroTranslationProvider,
        customModel: String,
        costSavingMode: Boolean,
    ): String {
        val trimmed = customModel.trim()
        if (trimmed.isNotEmpty()) {
            return trimmed
        }
        return if (costSavingMode) provider.costSavingModel else provider.defaultModel
    }

    /**
     * Estimates request USD cost using published per-1M token rates; returns 0 for free endpoints.
     */
    fun estimateCostUsd(
        provider: KuroTranslationProvider,
        model: String,
        inputTokens: Int,
        outputTokens: Int,
    ): Double {
        if (inputTokens <= 0 && outputTokens <= 0) return 0.0
        val normalized = model.lowercase().trim()
        if (provider == KuroTranslationProvider.OCR_SPACE ||
            normalized == "openrouter/free" ||
            normalized.endsWith(":free")
        ) {
            return 0.0
        }
        val (inPerMillion, outPerMillion) = when {
            normalized.contains("flash-lite") -> 0.10 to 0.40
            normalized.contains("flash") -> 0.30 to 2.50
            normalized.contains("gemini") && normalized.contains("pro") -> 1.25 to 10.00
            normalized.contains("gpt-4o-mini") -> 0.15 to 0.60
            normalized.contains("gpt-4.1-mini") -> 0.40 to 1.60
            normalized.contains("gpt-4.1-nano") -> 0.10 to 0.40
            normalized.contains("gpt-4o") -> 2.50 to 10.00
            normalized.contains("haiku") -> 0.80 to 4.00
            normalized.contains("sonnet") -> 3.00 to 15.00
            normalized.contains("opus") -> 15.00 to 75.00
            provider == KuroTranslationProvider.GEMINI -> 0.10 to 0.40
            provider == KuroTranslationProvider.OPENAI -> 0.15 to 0.60
            provider == KuroTranslationProvider.OPENROUTER -> 0.30 to 2.50
            provider == KuroTranslationProvider.CLAUDE -> 0.80 to 4.00
            else -> 0.15 to 0.60
        }
        val inputCost = (inputTokens.coerceAtLeast(0) / 1_000_000.0) * inPerMillion
        val outputCost = (outputTokens.coerceAtLeast(0) / 1_000_000.0) * outPerMillion
        return inputCost + outputCost
    }

    fun maskApiKey(rawKey: String): String {
        val trimmed = rawKey.trim()
        if (trimmed.isEmpty()) return ""
        return if (trimmed.length <= 8) {
            "••••${trimmed.takeLast(2)}"
        } else {
            "${trimmed.take(4)}••••${trimmed.takeLast(4)}"
        }
    }
}

object KuroSnippetResponseParser {

    fun parseSnippet(
        rawResponse: String,
        targetLanguage: KuroTargetLanguage,
        json: Json = Json { ignoreUnknownKeys = true },
    ): KuroParsedSnippet? {
        val trimmed = rawResponse.trim()
        if (trimmed.isEmpty()) return null

        val extracted = extractJsonPayload(trimmed)
        val obj = extracted?.let {
            runCatching { json.parseToJsonElement(it) as? JsonObject }.getOrNull()
        }

        if (obj == null) {
            val cleanedPlain = stripCodeFences(trimmed).trim()
            if (cleanedPlain.isEmpty()) return null
            val hasArabic = cleanedPlain.any { ch -> ch in '\u0600'..'\u06FF' }
            return KuroParsedSnippet(
                originalText = "",
                translatedText = cleanedPlain,
                vocabulary = emptyList(),
                isRtl = targetLanguage.isRtl || hasArabic,
            )
        }

        val translated = (
            obj.stringField("translation")
                ?: obj.stringField("translated_text")
                ?: obj.stringField("translatedText")
                ?: obj.stringField("text")
            )
            .orEmpty()
            .trim()

        if (translated.isEmpty()) return null

        val original = (
            obj.stringField("original")
                ?: obj.stringField("original_text")
                ?: obj.stringField("originalText")
                ?: obj.stringField("source")
                ?: ""
            ).trim()

        val vocabList = (obj["vocab"] as? JsonArray ?: obj["vocabulary"] as? JsonArray)
            ?.mapNotNull { elem ->
                val vObj = elem as? JsonObject ?: return@mapNotNull null
                val word = vObj.stringField("word")?.trim().orEmpty()
                val meaning = vObj.stringField("meaning")?.trim().orEmpty()
                if (word.isEmpty() || meaning.isEmpty()) null else KuroVocabItem(word = word, meaning = meaning)
            }
            .orEmpty()
            .take(6)

        val hasArabic = translated.any { ch -> ch in '\u0600'..'\u06FF' }
        return KuroParsedSnippet(
            originalText = original,
            translatedText = translated,
            vocabulary = vocabList,
            isRtl = targetLanguage.isRtl || hasArabic,
        )
    }

    internal fun extractJsonPayload(raw: String): String? {
        val stripped = stripCodeFences(raw).trim()
        if (stripped.startsWith("{") && stripped.endsWith("}")) {
            return stripped
        }
        val firstObj = stripped.indexOf('{')
        val firstArr = stripped.indexOf('[')
        val startIdx = when {
            firstObj >= 0 && firstArr >= 0 -> min(firstObj, firstArr)
            firstObj >= 0 -> firstObj
            firstArr >= 0 -> firstArr
            else -> return null
        }
        val closeChar = if (stripped[startIdx] == '{') '}' else ']'
        val endIdx = stripped.lastIndexOf(closeChar)
        if (endIdx <= startIdx) return null
        return stripped.substring(startIdx, endIdx + 1)
    }

    private fun stripCodeFences(raw: String): String {
        val fencedStart = raw.indexOf("```")
        if (fencedStart < 0) return raw
        val afterTick = raw.substring(fencedStart + 3)
        val newline = afterTick.indexOf('\n')
        val contentStart = if (newline >= 0) afterTick.substring(newline + 1) else afterTick
        val fencedEnd = contentStart.indexOf("```")
        return if (fencedEnd >= 0) contentStart.substring(0, fencedEnd) else contentStart
    }

    private fun JsonObject.stringField(key: String): String? {
        val elem: JsonElement = this[key] ?: return null
        return (elem as? JsonPrimitive)?.contentOrNull
    }
}
