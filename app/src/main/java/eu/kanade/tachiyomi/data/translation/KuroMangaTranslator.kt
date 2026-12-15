package eu.kanade.tachiyomi.data.translation

import android.content.Context
import android.util.Base64
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import eu.kanade.domain.kuro.KuroSnippetResponseParser
import eu.kanade.domain.kuro.KuroSourceLanguage
import eu.kanade.domain.kuro.KuroTargetLanguage
import eu.kanade.domain.kuro.KuroTranslationCostEstimator
import eu.kanade.domain.kuro.KuroTranslationProvider
import eu.kanade.domain.kuro.KuroVocabItem
import eu.kanade.tachiyomi.network.NetworkHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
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

data class KuroSnippetApiResult(
    val originalText: String,
    val translatedText: String,
    val vocabulary: List<KuroVocabItem>,
    val isRtl: Boolean,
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
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(45, TimeUnit.SECONDS)
            .writeTimeout(30, TimeUnit.SECONDS)
            .callTimeout(60, TimeUnit.SECONDS)
            .build()
    }

    suspend fun translateSnippet(
        jpegBytes: ByteArray,
        provider: KuroTranslationProvider,
        apiKey: String,
        customBaseUrl: String,
        customModel: String,
        sourceLang: KuroSourceLanguage,
        targetLang: KuroTargetLanguage,
        includeVocab: Boolean,
        costSavingMode: Boolean,
    ): KuroSnippetApiResult = withContext(Dispatchers.IO) {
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
                jpegBytes = jpegBytes,
                apiKey = cleanKey,
                model = effectiveModel,
                sourceLang = sourceLang,
                targetLang = targetLang,
                includeVocab = includeVocab,
            )
            KuroTranslationProvider.OPENAI,
            KuroTranslationProvider.OPENROUTER,
            KuroTranslationProvider.CUSTOM_OPENAI,
            -> translateWithOpenAiCompatible(
                jpegBytes = jpegBytes,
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
                includeVocab = includeVocab,
                costSavingMode = costSavingMode,
            )
            KuroTranslationProvider.CLAUDE -> translateWithClaude(
                jpegBytes = jpegBytes,
                apiKey = cleanKey,
                model = effectiveModel,
                sourceLang = sourceLang,
                targetLang = targetLang,
                includeVocab = includeVocab,
            )
            KuroTranslationProvider.OCR_SPACE -> translateWithOcrSpace(
                jpegBytes = jpegBytes,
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
        jpegBytes: ByteArray,
        apiKey: String,
        model: String,
        sourceLang: KuroSourceLanguage,
        targetLang: KuroTargetLanguage,
        includeVocab: Boolean,
    ): KuroSnippetApiResult {
        val base64Image = Base64.encodeToString(jpegBytes, Base64.NO_WRAP)
        val prompt = buildSnippetPrompt(sourceLang, targetLang, includeVocab)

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
        return toApiResult(text, targetLang, inTokens, outTokens, model)
    }

    private fun translateWithOpenAiCompatible(
        jpegBytes: ByteArray,
        provider: KuroTranslationProvider,
        apiKey: String,
        baseUrl: String,
        model: String,
        sourceLang: KuroSourceLanguage,
        targetLang: KuroTargetLanguage,
        includeVocab: Boolean,
        costSavingMode: Boolean,
    ): KuroSnippetApiResult {
        val base64Image = Base64.encodeToString(jpegBytes, Base64.NO_WRAP)
        val prompt = buildSnippetPrompt(sourceLang, targetLang, includeVocab)
        val detail = if (costSavingMode) "low" else "auto"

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
        return toApiResult(text, targetLang, inTokens, outTokens, model)
    }

    private fun translateWithClaude(
        jpegBytes: ByteArray,
        apiKey: String,
        model: String,
        sourceLang: KuroSourceLanguage,
        targetLang: KuroTargetLanguage,
        includeVocab: Boolean,
    ): KuroSnippetApiResult {
        val base64Image = Base64.encodeToString(jpegBytes, Base64.NO_WRAP)
        val prompt = buildSnippetPrompt(sourceLang, targetLang, includeVocab)

        val payload = buildJsonObject {
            put("model", model)
            put("max_tokens", 1024)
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
        return toApiResult(text, targetLang, inTokens, outTokens, model)
    }

    private fun translateWithOcrSpace(
        jpegBytes: ByteArray,
        apiKey: String,
        sourceLang: KuroSourceLanguage,
        targetLang: KuroTargetLanguage,
        costSavingMode: Boolean,
    ): KuroSnippetApiResult {
        val base64Image = Base64.encodeToString(jpegBytes, Base64.NO_WRAP)
        val engine = if (costSavingMode) "1" else "2"
        val form = FormBody.Builder()
            .add("apikey", apiKey)
            .add("base64Image", "data:image/jpeg;base64,$base64Image")
            .add("language", sourceLang.ocrSpaceCode)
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

        val original = root["ParsedResults"]
            ?.jsonArray
            ?.mapNotNull { it.jsonObject["ParsedText"]?.jsonPrimitive?.content?.trim() }
            ?.filter { it.isNotEmpty() }
            ?.joinToString(" ")
            .orEmpty()

        if (original.isEmpty()) {
            throw IllegalStateException(context.stringResource(MR.strings.kuro_ai_no_text_detected))
        }

        val translated = translateViaMyMemory(
            text = original,
            sourceCode = if (sourceLang == KuroSourceLanguage.AUTO) "en" else sourceLang.code,
            targetCode = targetLang.code,
        )

        return KuroSnippetApiResult(
            originalText = original,
            translatedText = translated,
            vocabulary = emptyList(),
            isRtl = targetLang.isRtl || translated.any { it in '\u0600'..'\u06FF' },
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

    private fun toApiResult(
        rawText: String,
        targetLang: KuroTargetLanguage,
        inTokens: Int,
        outTokens: Int,
        model: String,
    ): KuroSnippetApiResult {
        val parsed = KuroSnippetResponseParser.parseSnippet(rawText, targetLang, json)
            ?: throw IllegalStateException(context.stringResource(MR.strings.kuro_ai_no_text_detected))
        return KuroSnippetApiResult(
            originalText = parsed.originalText,
            translatedText = parsed.translatedText,
            vocabulary = parsed.vocabulary,
            isRtl = parsed.isRtl,
            inputTokens = inTokens,
            outputTokens = outTokens,
            modelUsed = model,
        )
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

    private fun buildSnippetPrompt(
        sourceLang: KuroSourceLanguage,
        targetLang: KuroTargetLanguage,
        includeVocab: Boolean,
    ): String {
        val vocabInstruction = if (includeVocab) {
            """
            ,"vocab": [{"word": "key word or idiom", "meaning": "concise ${targetLang.promptLabel} meaning"}]
            """.trim()
        } else {
            ""
        }
        val extraRule = if (includeVocab) {
            "- Include 1 to 4 key or uncommon words/idioms from the text in \"vocab\". Omit easy filler words."
        } else {
            "- Keep JSON minimal without extra commentary."
        }
        return """
            Read the selected manga speech bubble/text (${sourceLang.promptLabel}) and translate it accurately
            into natural ${targetLang.promptLabel}.
            Return ONLY JSON with no extra commentary:
            {
              "original": "exact text in image",
              "translation": "natural ${targetLang.promptLabel} translation"$vocabInstruction
            }
            Rules:
            - Translate naturally matching manga dialogue tone.
            $extraRule
            - If no text is readable, return {"original": "", "translation": ""}.
        """.trimIndent()
    }

    companion object {
        private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()
    }
}
