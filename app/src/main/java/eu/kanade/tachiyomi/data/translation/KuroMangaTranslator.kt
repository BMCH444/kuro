package eu.kanade.tachiyomi.data.translation

import android.content.Context
import android.util.Base64
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import eu.kanade.domain.kuro.KuroOcrLine
import eu.kanade.domain.kuro.KuroOcrLineGrouper
import eu.kanade.domain.kuro.KuroSourceLanguage
import eu.kanade.domain.kuro.KuroTargetLanguage
import eu.kanade.domain.kuro.KuroTranslatedBubble
import eu.kanade.domain.kuro.KuroTranslationCostEstimator
import eu.kanade.domain.kuro.KuroTranslationProvider
import eu.kanade.domain.kuro.KuroTranslationResponseParser
import eu.kanade.tachiyomi.network.NetworkHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.floatOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import okhttp3.FormBody
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import tachiyomi.core.common.i18n.stringResource
import tachiyomi.i18n.MR
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

data class KuroTileTranslationResult(
    val bubbles: List<KuroTranslatedBubble>,
    val inputTokens: Int,
    val outputTokens: Int,
    val modelUsed: String,
)

@Inject
@SingleIn(AppScope::class)
class KuroMangaTranslator(
    private val context: Context,
    private val networkHelper: NetworkHelper,
    private val json: Json,
) {

    private val aiHttpClient: OkHttpClient by lazy {
        networkHelper.client.newBuilder()
            .connectTimeout(30, TimeUnit.SECONDS)
            .readTimeout(90, TimeUnit.SECONDS)
            .writeTimeout(60, TimeUnit.SECONDS)
            .callTimeout(120, TimeUnit.SECONDS)
            .build()
    }

    suspend fun translateTile(
        tile: PreparedTranslationTile,
        provider: KuroTranslationProvider,
        apiKey: String,
        customBaseUrl: String,
        customModel: String,
        sourceLang: KuroSourceLanguage,
        targetLang: KuroTargetLanguage,
        costSavingMode: Boolean,
    ): KuroTileTranslationResult = withContext(Dispatchers.IO) {
        val cleanKey = apiKey.trim()
        if (provider.requiresApiKey && cleanKey.isEmpty()) {
            throw IllegalStateException(context.stringResource(MR.strings.kuro_ai_error_missing_key))
        }

        val effectiveModel = KuroTranslationCostEstimator.resolveEffectiveModel(
            provider = provider,
            customModel = customModel,
            costSavingMode = costSavingMode,
        )

        when (provider) {
            KuroTranslationProvider.GEMINI -> translateWithGemini(
                tile = tile,
                apiKey = cleanKey,
                model = effectiveModel,
                sourceLang = sourceLang,
                targetLang = targetLang,
            )
            KuroTranslationProvider.OPENAI,
            KuroTranslationProvider.OPENROUTER,
            KuroTranslationProvider.CUSTOM_OPENAI,
            -> translateWithOpenAiCompatible(
                tile = tile,
                provider = provider,
                apiKey = cleanKey,
                baseUrl = if (provider == KuroTranslationProvider.CUSTOM_OPENAI) {
                    customBaseUrl.trim().ifEmpty { provider.defaultBaseUrl }
                } else {
                    provider.defaultBaseUrl
                },
                model = effectiveModel,
                sourceLang = sourceLang,
                targetLang = targetLang,
                costSavingMode = costSavingMode,
            )
            KuroTranslationProvider.CLAUDE -> translateWithClaude(
                tile = tile,
                apiKey = cleanKey,
                model = effectiveModel,
                sourceLang = sourceLang,
                targetLang = targetLang,
            )
            KuroTranslationProvider.OCR_SPACE -> translateWithOcrSpacePipeline(
                tile = tile,
                apiKey = cleanKey,
                sourceLang = sourceLang,
                targetLang = targetLang,
                costSavingMode = costSavingMode,
            )
        }
    }

    suspend fun testConnection(
        provider: KuroTranslationProvider,
        apiKey: String,
        customBaseUrl: String,
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val cleanKey = apiKey.trim()
            if (provider.requiresApiKey && cleanKey.isEmpty()) {
                error(context.stringResource(MR.strings.kuro_ai_error_missing_key))
            }

            when (provider) {
                KuroTranslationProvider.GEMINI -> {
                    val req = Request.Builder()
                        .url("${provider.defaultBaseUrl}/models?pageSize=1")
                        .header("x-goog-api-key", cleanKey)
                        .get()
                        .build()
                    executeForStatus(req)
                }
                KuroTranslationProvider.OPENAI,
                KuroTranslationProvider.OPENROUTER,
                KuroTranslationProvider.CUSTOM_OPENAI,
                -> {
                    val base = if (provider == KuroTranslationProvider.CUSTOM_OPENAI) {
                        customBaseUrl.trim().trimEnd('/').ifEmpty { provider.defaultBaseUrl }
                    } else {
                        provider.defaultBaseUrl
                    }
                    val reqBuilder = Request.Builder()
                        .url("$base/models")
                        .get()
                    if (cleanKey.isNotEmpty()) {
                        reqBuilder.header("Authorization", "Bearer $cleanKey")
                    }
                    executeForStatus(reqBuilder.build())
                }
                KuroTranslationProvider.CLAUDE -> {
                    val req = Request.Builder()
                        .url("${provider.defaultBaseUrl}/models")
                        .header("x-api-key", cleanKey)
                        .header("anthropic-version", "2023-06-01")
                        .get()
                        .build()
                    executeForStatus(req)
                }
                KuroTranslationProvider.OCR_SPACE -> {
                    val body = FormBody.Builder()
                        .add("apikey", cleanKey)
                        .add("url", "https://example.com/nonexistent.png")
                        .build()
                    val req = Request.Builder()
                        .url(provider.defaultBaseUrl)
                        .post(body)
                        .build()
                    aiHttpClient.newCall(req).execute().use { resp ->
                        if (resp.code == 401 || resp.code == 403) {
                            error(context.stringResource(MR.strings.kuro_ai_error_invalid_key))
                        }
                        if (!resp.isSuccessful && resp.code != 400) {
                            error("HTTP ${resp.code}")
                        }
                    }
                }
            }
            context.stringResource(MR.strings.kuro_ai_test_success)
        }
    }

    private fun executeForStatus(request: Request) {
        aiHttpClient.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                val errBody = response.body.string()
                throw buildHttpException(response.code, errBody)
            }
        }
    }

    private fun translateWithGemini(
        tile: PreparedTranslationTile,
        apiKey: String,
        model: String,
        sourceLang: KuroSourceLanguage,
        targetLang: KuroTargetLanguage,
    ): KuroTileTranslationResult {
        val base64Image = Base64.encodeToString(tile.jpegBytes, Base64.NO_WRAP)
        val prompt = buildVisionPrompt(sourceLang, targetLang)

        val payload = buildJsonObject {
            put(
                "contents",
                buildJsonArray {
                    add(
                        buildJsonObject {
                            put(
                                "parts",
                                buildJsonArray {
                                    add(buildJsonObject { put("text", prompt) })
                                    add(
                                        buildJsonObject {
                                            put(
                                                "inline_data",
                                                buildJsonObject {
                                                    put("mime_type", "image/jpeg")
                                                    put("data", base64Image)
                                                },
                                            )
                                        },
                                    )
                                },
                            )
                        },
                    )
                },
            )
            put(
                "generationConfig",
                buildJsonObject {
                    put("temperature", 0.15)
                    put("responseMimeType", "application/json")
                },
            )
        }

        val url = "${KuroTranslationProvider.GEMINI.defaultBaseUrl}/models/$model:generateContent"
        val request = Request.Builder()
            .url(url)
            .header("x-goog-api-key", apiKey)
            .post(payload.toString().toRequestBody(JSON_MEDIA_TYPE))
            .build()

        val bodyText = executeJsonCall(request)
        val root = json.parseToJsonElement(bodyText).jsonObject
        val text = root["candidates"]
            ?.jsonArray
            ?.firstOrNull()
            ?.jsonObject
            ?.get("content")
            ?.jsonObject
            ?.get("parts")
            ?.jsonArray
            ?.joinToString("\n") { part -> part.jsonObject["text"]?.jsonPrimitive?.content.orEmpty() }
            .orEmpty()

        val usage = root["usageMetadata"]?.jsonObject
        val inTokens = usage?.get("promptTokenCount")?.jsonPrimitive?.intOrNull ?: 0
        val outTokens = usage?.get("candidatesTokenCount")?.jsonPrimitive?.intOrNull ?: 0
        val parsed = KuroTranslationResponseParser.parseBubbles(text, targetLang, json)
        return KuroTileTranslationResult(
            bubbles = parsed,
            inputTokens = inTokens,
            outputTokens = outTokens,
            modelUsed = model,
        )
    }

    private fun translateWithOpenAiCompatible(
        tile: PreparedTranslationTile,
        provider: KuroTranslationProvider,
        apiKey: String,
        baseUrl: String,
        model: String,
        sourceLang: KuroSourceLanguage,
        targetLang: KuroTargetLanguage,
        costSavingMode: Boolean,
    ): KuroTileTranslationResult {
        val base64Image = Base64.encodeToString(tile.jpegBytes, Base64.NO_WRAP)
        val prompt = buildVisionPrompt(sourceLang, targetLang)
        val detail = if (costSavingMode) "low" else "high"

        val payload = buildJsonObject {
            put("model", model)
            put("temperature", 0.15)
            put(
                "messages",
                buildJsonArray {
                    add(
                        buildJsonObject {
                            put("role", "user")
                            put(
                                "content",
                                buildJsonArray {
                                    add(
                                        buildJsonObject {
                                            put("type", "text")
                                            put("text", prompt)
                                        },
                                    )
                                    add(
                                        buildJsonObject {
                                            put("type", "image_url")
                                            put(
                                                "image_url",
                                                buildJsonObject {
                                                    put("url", "data:image/jpeg;base64,$base64Image")
                                                    put("detail", detail)
                                                },
                                            )
                                        },
                                    )
                                },
                            )
                        },
                    )
                },
            )
        }

        val cleanBase = baseUrl.trimEnd('/')
        val endpoint = if (cleanBase.endsWith("/chat/completions")) cleanBase else "$cleanBase/chat/completions"
        val reqBuilder = Request.Builder()
            .url(endpoint)
            .post(payload.toString().toRequestBody(JSON_MEDIA_TYPE))
        if (apiKey.isNotEmpty()) {
            reqBuilder.header("Authorization", "Bearer $apiKey")
        }
        if (provider == KuroTranslationProvider.OPENROUTER) {
            reqBuilder.header("X-Title", "Kuro Manga Reader")
        }

        val bodyText = executeJsonCall(reqBuilder.build())
        val root = json.parseToJsonElement(bodyText).jsonObject
        val contentElem = root["choices"]
            ?.jsonArray
            ?.firstOrNull()
            ?.jsonObject
            ?.get("message")
            ?.jsonObject
            ?.get("content")
        val text = when (contentElem) {
            is JsonArray -> contentElem.mapNotNull { item ->
                (item as? JsonObject)?.get("text")?.jsonPrimitive?.content
            }.joinToString("\n")
            else -> runCatching { contentElem?.jsonPrimitive?.content }.getOrNull().orEmpty()
        }

        val usage = root["usage"]?.jsonObject
        val inTokens = usage?.get("prompt_tokens")?.jsonPrimitive?.intOrNull ?: 0
        val outTokens = usage?.get("completion_tokens")?.jsonPrimitive?.intOrNull ?: 0
        val parsed = KuroTranslationResponseParser.parseBubbles(text, targetLang, json)
        return KuroTileTranslationResult(
            bubbles = parsed,
            inputTokens = inTokens,
            outputTokens = outTokens,
            modelUsed = model,
        )
    }

    private fun translateWithClaude(
        tile: PreparedTranslationTile,
        apiKey: String,
        model: String,
        sourceLang: KuroSourceLanguage,
        targetLang: KuroTargetLanguage,
    ): KuroTileTranslationResult {
        val base64Image = Base64.encodeToString(tile.jpegBytes, Base64.NO_WRAP)
        val prompt = buildVisionPrompt(sourceLang, targetLang)

        val payload = buildJsonObject {
            put("model", model)
            put("max_tokens", 2048)
            put(
                "messages",
                buildJsonArray {
                    add(
                        buildJsonObject {
                            put("role", "user")
                            put(
                                "content",
                                buildJsonArray {
                                    add(
                                        buildJsonObject {
                                            put("type", "image")
                                            put(
                                                "source",
                                                buildJsonObject {
                                                    put("type", "base64")
                                                    put("media_type", "image/jpeg")
                                                    put("data", base64Image)
                                                },
                                            )
                                        },
                                    )
                                    add(
                                        buildJsonObject {
                                            put("type", "text")
                                            put("text", prompt)
                                        },
                                    )
                                },
                            )
                        },
                    )
                },
            )
        }

        val request = Request.Builder()
            .url("${KuroTranslationProvider.CLAUDE.defaultBaseUrl}/messages")
            .header("x-api-key", apiKey)
            .header("anthropic-version", "2023-06-01")
            .post(payload.toString().toRequestBody(JSON_MEDIA_TYPE))
            .build()

        val bodyText = executeJsonCall(request)
        val root = json.parseToJsonElement(bodyText).jsonObject
        val text = root["content"]
            ?.jsonArray
            ?.mapNotNull { block ->
                val obj = block as? JsonObject
                if (obj?.get("type")?.jsonPrimitive?.content == "text") {
                    obj["text"]?.jsonPrimitive?.content
                } else {
                    null
                }
            }
            ?.joinToString("\n")
            .orEmpty()

        val usage = root["usage"]?.jsonObject
        val inTokens = usage?.get("input_tokens")?.jsonPrimitive?.intOrNull ?: 0
        val outTokens = usage?.get("output_tokens")?.jsonPrimitive?.intOrNull ?: 0
        val parsed = KuroTranslationResponseParser.parseBubbles(text, targetLang, json)
        return KuroTileTranslationResult(
            bubbles = parsed,
            inputTokens = inTokens,
            outputTokens = outTokens,
            modelUsed = model,
        )
    }

    private fun translateWithOcrSpacePipeline(
        tile: PreparedTranslationTile,
        apiKey: String,
        sourceLang: KuroSourceLanguage,
        targetLang: KuroTargetLanguage,
        costSavingMode: Boolean,
    ): KuroTileTranslationResult {
        val base64Image = Base64.encodeToString(tile.jpegBytes, Base64.NO_WRAP)
        val engine = if (costSavingMode) "1" else "2"
        val form = FormBody.Builder()
            .add("apikey", apiKey)
            .add("base64Image", "data:image/jpeg;base64,$base64Image")
            .add("language", sourceLang.ocrSpaceCode)
            .add("isOverlayRequired", "true")
            .add("OCREngine", engine)
            .build()

        val ocrRequest = Request.Builder()
            .url(KuroTranslationProvider.OCR_SPACE.defaultBaseUrl)
            .post(form)
            .build()

        val bodyText = executeJsonCall(ocrRequest)
        val root = json.parseToJsonElement(bodyText).jsonObject
        val isError = root["IsErroredOnProcessing"]?.jsonPrimitive?.content?.toBooleanStrictOrNull() ?: false
        if (isError) {
            val errMsg = root["ErrorMessage"]?.jsonArray?.firstOrNull()?.jsonPrimitive?.content
                ?: "OCR processing failed"
            throw IllegalStateException(errMsg)
        }

        val lines = mutableListOf<KuroOcrLine>()
        val parsedResults = root["ParsedResults"] as? JsonArray
        parsedResults?.forEach { resultElem ->
            val overlay = resultElem.jsonObject["TextOverlay"]?.jsonObject ?: return@forEach
            val lineArray = overlay["Lines"] as? JsonArray ?: return@forEach
            lineArray.forEach { lineElem ->
                val lineObj = lineElem.jsonObject
                val text = lineObj["LineText"]?.jsonPrimitive?.content?.trim().orEmpty()
                if (text.isEmpty()) return@forEach
                val words = lineObj["Words"] as? JsonArray
                if (words == null || words.isEmpty()) return@forEach
                var minX = Float.MAX_VALUE
                var minY = Float.MAX_VALUE
                var maxX = 0f
                var maxY = 0f
                words.forEach { wordElem ->
                    val wObj = wordElem.jsonObject
                    val l = wObj["Left"]?.jsonPrimitive?.floatOrNull ?: 0f
                    val t = wObj["Top"]?.jsonPrimitive?.floatOrNull ?: 0f
                    val w = wObj["Width"]?.jsonPrimitive?.floatOrNull ?: 0f
                    val h = wObj["Height"]?.jsonPrimitive?.floatOrNull ?: 0f
                    if (l < minX) minX = l
                    if (t < minY) minY = t
                    if (l + w > maxX) maxX = l + w
                    if (t + h > maxY) maxY = t + h
                }
                if (maxX > minX && maxY > minY) {
                    lines += KuroOcrLine(
                        text = text,
                        left = minX,
                        top = minY,
                        right = maxX,
                        bottom = maxY,
                    )
                }
            }
        }

        val grouped = KuroOcrLineGrouper.groupLinesIntoBubbles(lines, tile.width, tile.height)
        val translatedBubbles = grouped.mapIndexed { idx, group ->
            val translated = translateViaMyMemory(
                text = group.text,
                sourceCode = if (sourceLang == KuroSourceLanguage.AUTO) "ja" else sourceLang.code,
                targetCode = targetLang.code,
            )
            KuroTranslatedBubble(
                id = idx + 1,
                originalText = group.text,
                translatedText = translated,
                left = group.left,
                top = group.top,
                right = group.right,
                bottom = group.bottom,
                isVertical = false,
                isRtl = targetLang.isRtl || translated.any { it in '\u0600'..'\u06FF' },
            )
        }

        return KuroTileTranslationResult(
            bubbles = translatedBubbles,
            inputTokens = 0,
            outputTokens = 0,
            modelUsed = "ocr-engine-$engine",
        )
    }

    private fun translateViaMyMemory(
        text: String,
        sourceCode: String,
        targetCode: String,
    ): String {
        if (sourceCode == targetCode) return text
        val q = URLEncoder.encode(text, "UTF-8")
        val langPair = URLEncoder.encode("$sourceCode|$targetCode", "UTF-8")
        val req = Request.Builder()
            .url("https://api.mymemory.translated.net/get?q=$q&langpair=$langPair")
            .get()
            .build()
        return runCatching {
            val raw = executeJsonCall(req)
            val root = json.parseToJsonElement(raw).jsonObject
            root["responseData"]?.jsonObject?.get("translatedText")?.jsonPrimitive?.content?.trim()
                ?.takeIf { it.isNotEmpty() } ?: text
        }.getOrDefault(text)
    }

    private fun executeJsonCall(request: Request): String {
        aiHttpClient.newCall(request).execute().use { response ->
            val bodyText = response.body.string()
            if (!response.isSuccessful) {
                throw buildHttpException(response.code, bodyText)
            }
            return bodyText
        }
    }

    private fun buildHttpException(statusCode: Int, responseBody: String): IllegalStateException {
        val message = when (statusCode) {
            401, 403 -> context.stringResource(MR.strings.kuro_ai_error_invalid_key)
            429 -> context.stringResource(MR.strings.kuro_ai_error_rate_limit)
            else -> {
                val detail = extractProviderErrorMessage(responseBody)
                if (detail.isNullOrBlank()) "HTTP $statusCode" else "HTTP $statusCode: $detail"
            }
        }
        return IllegalStateException(message)
    }

    private fun extractProviderErrorMessage(raw: String): String? {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return null
        val root = runCatching { json.parseToJsonElement(trimmed) as? JsonObject }.getOrNull()
            ?: return trimmed.take(160)
        val errObj = root["error"] as? JsonObject
        val msg = errObj?.get("message")?.jsonPrimitive?.content
            ?: root["message"]?.jsonPrimitive?.content
            ?: trimmed.take(160)
        return msg.take(160)
    }

    private fun buildVisionPrompt(
        sourceLang: KuroSourceLanguage,
        targetLang: KuroTargetLanguage,
    ): String {
        return """
            You are a professional manga OCR and ${targetLang.promptLabel} localization assistant.
            Task: Detect EVERY speech bubble, caption box, and readable text region in this manga image
            (${sourceLang.promptLabel}), read it accurately, and translate it into ${targetLang.promptLabel}.
            Return ONLY valid JSON with this exact schema and no extra commentary:
            {
              "bubbles": [
                {
                  "original_text": "original source text",
                  "translated_text": "natural ${targetLang.promptLabel} translation",
                  "box_2d": [ymin, xmin, ymax, xmax]
                }
              ]
            }
            Rules:
            - "box_2d" MUST use integer coordinates 0..1000 relative to this image: [top, left, bottom, right].
            - Cover the full interior of each speech bubble/text box cleanly so translated text fits inside.
            - Ignore watermarks, page numbers, and tiny unreadable background sound effects unless meaningful.
            - Keep each translation concise enough to fit inside its speech bubble.
            - If no readable text exists, return {"bubbles": []}.
        """.trimIndent()
    }

    companion object {
        private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()
    }
}
