package eu.kanade.domain.kuro

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.floatOrNull
import kotlinx.serialization.json.jsonPrimitive
import kotlin.math.max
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
        defaultModel = "gemini-2.5-flash",
        costSavingModel = "gemini-2.5-flash-lite",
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
        costSavingModel = "google/gemini-2.5-flash-lite",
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
    AUTO("auto", "jpn", "Japanese, Korean, Chinese, or English"),
    JAPANESE("ja", "jpn", "Japanese"),
    KOREAN("ko", "kor", "Korean"),
    CHINESE("zh", "chs", "Chinese"),
    ENGLISH("en", "eng", "English"),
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

enum class KuroTranslationDisplayMode {
    OVERLAY,
    TRANSLATION_ONLY,
    ORIGINAL,
}

enum class KuroBubbleFont {
    AUTO,
    TAJAWAL,
    IBM_PLEX_ARABIC,
    SYSTEM,
}

enum class KuroBubbleTextColor(val argb: Int) {
    BLACK(0xFF111111.toInt()),
    WHITE(0xFFFFFFFF.toInt()),
    DARK_PURPLE(0xFF2E1065.toInt()),
    CREAM(0xFFFFF8E7.toInt()),
    YELLOW(0xFFFFEB3B.toInt()),
}

enum class KuroBubbleBgColor(val argb: Int) {
    AUTO_MATCH(0x00000000),
    WHITE(0xFFFFFFFF.toInt()),
    DARK(0xFF14141C.toInt()),
    KURO_PURPLE(0xFF23113A.toInt()),
    CREAM(0xFFFFF8E7.toInt()),
}

@Serializable
data class KuroTranslatedBubble(
    val id: Int,
    val originalText: String,
    val translatedText: String,
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float,
    val isVertical: Boolean = false,
    val isRtl: Boolean = false,
) {
    val width: Float get() = (right - left).coerceAtLeast(0f)
    val height: Float get() = (bottom - top).coerceAtLeast(0f)
}

@Serializable
data class KuroPageTranslation(
    val chapterId: Long,
    val pageIndex: Int,
    val sourceLang: String,
    val targetLang: String,
    val provider: String,
    val model: String,
    val createdAtMillis: Long,
    val bubbles: List<KuroTranslatedBubble>,
)

data class KuroTranslationRenderStyle(
    val font: KuroBubbleFont,
    val fontScalePercent: Int,
    val textColor: KuroBubbleTextColor,
    val bgColor: KuroBubbleBgColor,
    val bgOpacityPercent: Int,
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

data class KuroChapterTranslationProgress(
    val chapterId: Long,
    val completed: Int,
    val total: Int,
    val failed: Int,
    val currentPageNumber: Int,
    val isRunning: Boolean,
)

data class KuroTileSlice(
    val topPx: Int,
    val bottomPx: Int,
    val yStartNorm: Float,
    val yEndNorm: Float,
)

data class KuroOcrLine(
    val text: String,
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float,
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
     * Estimates request USD cost using published per-1M token rates for common vision models.
     */
    fun estimateCostUsd(
        provider: KuroTranslationProvider,
        model: String,
        inputTokens: Int,
        outputTokens: Int,
    ): Double {
        if (inputTokens <= 0 && outputTokens <= 0) return 0.0
        val normalized = model.lowercase()
        val (inPerMillion, outPerMillion) = when {
            provider == KuroTranslationProvider.OCR_SPACE -> 0.0 to 0.0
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
            provider == KuroTranslationProvider.GEMINI -> 0.30 to 2.50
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

object KuroTranslationResponseParser {

    fun parseBubbles(
        rawResponse: String,
        targetLanguage: KuroTargetLanguage,
        json: Json = Json { ignoreUnknownKeys = true },
    ): List<KuroTranslatedBubble> {
        val extracted = extractJsonPayload(rawResponse) ?: return emptyList()
        val root = runCatching { json.parseToJsonElement(extracted) }.getOrNull() ?: return emptyList()

        val array = when (root) {
            is JsonArray -> root
            is JsonObject -> root["bubbles"] as? JsonArray
                ?: root["regions"] as? JsonArray
                ?: root["translations"] as? JsonArray
                ?: return emptyList()
            else -> return emptyList()
        }

        val bubbles = mutableListOf<KuroTranslatedBubble>()
        array.forEachIndexed { index, element ->
            val obj = element as? JsonObject ?: return@forEachIndexed
            val translated = (
                obj.stringField("translated_text")
                    ?: obj.stringField("translatedText")
                    ?: obj.stringField("translation")
                    ?: obj.stringField("text")
                )
                .orEmpty()
                .trim()
            if (translated.isBlank()) return@forEachIndexed

            val original = (
                obj.stringField("original_text")
                    ?: obj.stringField("originalText")
                    ?: obj.stringField("source_text")
                    ?: obj.stringField("sourceText")
                    ?: ""
                ).trim()

            val coords = parseNormalizedRect(obj) ?: return@forEachIndexed
            val (left, top, right, bottom) = coords
            if (right - left < 0.01f || bottom - top < 0.01f) return@forEachIndexed

            val hasArabicChars = translated.any { ch -> ch in '\u0600'..'\u06FF' }
            val isRtl = targetLanguage.isRtl || hasArabicChars
            val isVertical = (obj["is_vertical"] as? JsonPrimitive)?.content?.toBooleanStrictOrNull()
                ?: ((bottom - top) > (right - left) * 1.4f)

            bubbles += KuroTranslatedBubble(
                id = index + 1,
                originalText = original,
                translatedText = translated,
                left = left,
                top = top,
                right = right,
                bottom = bottom,
                isVertical = isVertical,
                isRtl = isRtl,
            )
        }
        return bubbles
    }

    internal fun extractJsonPayload(raw: String): String? {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return null

        val fencedStart = trimmed.indexOf("```")
        if (fencedStart >= 0) {
            val afterTick = trimmed.substring(fencedStart + 3)
            val newline = afterTick.indexOf('\n')
            val contentStart = if (newline >= 0) afterTick.substring(newline + 1) else afterTick
            val fencedEnd = contentStart.indexOf("```")
            val inside = (if (fencedEnd >= 0) contentStart.substring(0, fencedEnd) else contentStart).trim()
            if (inside.startsWith("{") || inside.startsWith("[")) {
                return inside
            }
        }

        val firstObj = trimmed.indexOf('{')
        val firstArr = trimmed.indexOf('[')
        val startIdx = when {
            firstObj >= 0 && firstArr >= 0 -> min(firstObj, firstArr)
            firstObj >= 0 -> firstObj
            firstArr >= 0 -> firstArr
            else -> return null
        }
        val openChar = trimmed[startIdx]
        val closeChar = if (openChar == '{') '}' else ']'
        val endIdx = trimmed.lastIndexOf(closeChar)
        if (endIdx <= startIdx) return null
        return trimmed.substring(startIdx, endIdx + 1)
    }

    private fun parseNormalizedRect(obj: JsonObject): List<Float>? {
        val boxArray = (obj["box_2d"] ?: obj["bbox"] ?: obj["box"]) as? JsonArray
        if (boxArray != null && boxArray.size >= 4) {
            val ymin = boxArray[0].jsonPrimitive.floatOrNull ?: return null
            val xmin = boxArray[1].jsonPrimitive.floatOrNull ?: return null
            val ymax = boxArray[2].jsonPrimitive.floatOrNull ?: return null
            val xmax = boxArray[3].jsonPrimitive.floatOrNull ?: return null
            return normalizeValues(left = xmin, top = ymin, right = xmax, bottom = ymax)
        }

        val l = obj.floatField("left") ?: obj.floatField("xmin") ?: return null
        val t = obj.floatField("top") ?: obj.floatField("ymin") ?: return null
        val r = obj.floatField("right") ?: obj.floatField("xmax") ?: return null
        val b = obj.floatField("bottom") ?: obj.floatField("ymax") ?: return null
        return normalizeValues(left = l, top = t, right = r, bottom = b)
    }

    private fun normalizeValues(left: Float, top: Float, right: Float, bottom: Float): List<Float> {
        val maxVal = max(max(left, top), max(right, bottom))
        val divisor = if (maxVal > 1.05f) 1000f else 1f
        val nl = (left / divisor).coerceIn(0f, 1f)
        val nt = (top / divisor).coerceIn(0f, 1f)
        val nr = (right / divisor).coerceIn(0f, 1f)
        val nb = (bottom / divisor).coerceIn(0f, 1f)
        return listOf(min(nl, nr), min(nt, nb), max(nl, nr), max(nt, nb))
    }

    private fun JsonObject.stringField(key: String): String? {
        val elem: JsonElement = this[key] ?: return null
        return (elem as? JsonPrimitive)?.content
    }

    private fun JsonObject.floatField(key: String): Float? {
        val elem: JsonElement = this[key] ?: return null
        return (elem as? JsonPrimitive)?.floatOrNull
    }
}

object KuroTranslationTiling {

    fun computeTileSlices(
        width: Int,
        height: Int,
        maxAspectBeforeTile: Float = 2.2f,
        overlapFraction: Float = 0.08f,
        maxTiles: Int = 8,
    ): List<KuroTileSlice> {
        if (width <= 0 || height <= 0) return emptyList()
        if (height <= width * maxAspectBeforeTile && height <= 2400) {
            return listOf(
                KuroTileSlice(
                    topPx = 0,
                    bottomPx = height,
                    yStartNorm = 0f,
                    yEndNorm = 1f,
                ),
            )
        }

        val targetTileHeight = (width * 1.6f).toInt().coerceIn(900, 2000)
        val overlapPx = (targetTileHeight * overlapFraction).toInt().coerceAtLeast(48)
        val step = (targetTileHeight - overlapPx).coerceAtLeast(400)
        val estimatedCount = ((height - overlapPx + step - 1) / step).coerceIn(1, maxTiles)

        if (estimatedCount <= 1) {
            return listOf(KuroTileSlice(0, height, 0f, 1f))
        }

        val adjustedStep = height.toFloat() / estimatedCount.toFloat()
        val halfOverlap = (adjustedStep * overlapFraction).coerceAtLeast(24f)

        return (0 until estimatedCount).map { idx ->
            val rawTop = if (idx == 0) 0f else idx * adjustedStep - halfOverlap
            val rawBottom = if (idx == estimatedCount - 1) height.toFloat() else (idx + 1) * adjustedStep + halfOverlap
            val topPx = rawTop.toInt().coerceIn(0, height - 1)
            val bottomPx = rawBottom.toInt().coerceIn(topPx + 1, height)
            KuroTileSlice(
                topPx = topPx,
                bottomPx = bottomPx,
                yStartNorm = topPx.toFloat() / height.toFloat(),
                yEndNorm = bottomPx.toFloat() / height.toFloat(),
            )
        }
    }

    fun remapTileBubble(bubble: KuroTranslatedBubble, slice: KuroTileSlice): KuroTranslatedBubble {
        val span = (slice.yEndNorm - slice.yStartNorm).coerceAtLeast(0.0001f)
        return bubble.copy(
            top = (slice.yStartNorm + bubble.top * span).coerceIn(0f, 1f),
            bottom = (slice.yStartNorm + bubble.bottom * span).coerceIn(0f, 1f),
        )
    }

    fun mergeTileBubbles(
        bubbles: List<KuroTranslatedBubble>,
        iouThreshold: Float = 0.45f,
    ): List<KuroTranslatedBubble> {
        if (bubbles.size <= 1) return bubbles.mapIndexed { idx, b -> b.copy(id = idx + 1) }

        val kept = mutableListOf<KuroTranslatedBubble>()
        for (candidate in bubbles) {
            val overlapIndex = kept.indexOfFirst { existing ->
                intersectionOverUnion(existing, candidate) >= iouThreshold ||
                    containmentRatio(existing, candidate) >= 0.72f
            }
            if (overlapIndex < 0) {
                kept += candidate
            } else {
                val existing = kept[overlapIndex]
                val candidateArea = candidate.width * candidate.height
                val existingArea = existing.width * existing.height
                if (candidate.translatedText.length > existing.translatedText.length ||
                    (candidate.translatedText.length == existing.translatedText.length && candidateArea > existingArea)
                ) {
                    kept[overlapIndex] = candidate
                }
            }
        }
        return kept
            .sortedWith(compareBy<KuroTranslatedBubble> { it.top }.thenByDescending { it.right })
            .mapIndexed { idx, b -> b.copy(id = idx + 1) }
    }

    private fun intersectionOverUnion(a: KuroTranslatedBubble, b: KuroTranslatedBubble): Float {
        val ix1 = max(a.left, b.left)
        val iy1 = max(a.top, b.top)
        val ix2 = min(a.right, b.right)
        val iy2 = min(a.bottom, b.bottom)
        val iw = (ix2 - ix1).coerceAtLeast(0f)
        val ih = (iy2 - iy1).coerceAtLeast(0f)
        val inter = iw * ih
        if (inter <= 0f) return 0f
        val union = a.width * a.height + b.width * b.height - inter
        return if (union <= 0f) 0f else inter / union
    }

    private fun containmentRatio(a: KuroTranslatedBubble, b: KuroTranslatedBubble): Float {
        val ix1 = max(a.left, b.left)
        val iy1 = max(a.top, b.top)
        val ix2 = min(a.right, b.right)
        val iy2 = min(a.bottom, b.bottom)
        val inter = (ix2 - ix1).coerceAtLeast(0f) * (iy2 - iy1).coerceAtLeast(0f)
        if (inter <= 0f) return 0f
        val smaller = min(a.width * a.height, b.width * b.height).coerceAtLeast(1e-6f)
        return inter / smaller
    }
}

object KuroOcrLineGrouper {

    fun groupLinesIntoBubbles(
        lines: List<KuroOcrLine>,
        imageWidth: Int,
        imageHeight: Int,
    ): List<KuroOcrLine> {
        if (lines.isEmpty() || imageWidth <= 0 || imageHeight <= 0) return emptyList()
        val normalized = lines.mapNotNull { line ->
            val clean = line.text.trim()
            if (clean.isEmpty()) return@mapNotNull null
            KuroOcrLine(
                text = clean,
                left = (line.left / imageWidth.toFloat()).coerceIn(0f, 1f),
                top = (line.top / imageHeight.toFloat()).coerceIn(0f, 1f),
                right = (line.right / imageWidth.toFloat()).coerceIn(0f, 1f),
                bottom = (line.bottom / imageHeight.toFloat()).coerceIn(0f, 1f),
            )
        }

        val clusters = mutableListOf<MutableList<KuroOcrLine>>()
        for (line in normalized) {
            val targetCluster = clusters.firstOrNull { cluster ->
                cluster.any { existing -> areAdjacent(existing, line) }
            }
            if (targetCluster != null) {
                targetCluster += line
            } else {
                clusters += mutableListOf(line)
            }
        }

        return clusters.map { cluster ->
            val sorted = cluster.sortedWith(compareBy<KuroOcrLine> { it.top }.thenBy { it.left })
            KuroOcrLine(
                text = sorted.joinToString(" ") { it.text },
                left = (sorted.minOf { it.left } - 0.01f).coerceIn(0f, 1f),
                top = (sorted.minOf { it.top } - 0.008f).coerceIn(0f, 1f),
                right = (sorted.maxOf { it.right } + 0.01f).coerceIn(0f, 1f),
                bottom = (sorted.maxOf { it.bottom } + 0.008f).coerceIn(0f, 1f),
            )
        }
    }

    private fun areAdjacent(a: KuroOcrLine, b: KuroOcrLine): Boolean {
        val horizontalGap = max(0f, max(a.left - b.right, b.left - a.right))
        val verticalGap = max(0f, max(a.top - b.bottom, b.top - a.bottom))
        return horizontalGap <= 0.045f && verticalGap <= 0.035f
    }
}
