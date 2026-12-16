package eu.kanade.tachiyomi.data.translation

import android.content.Context
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import eu.kanade.domain.kuro.KuroSnippetTranslation
import eu.kanade.domain.kuro.KuroTranslationCache
import eu.kanade.domain.kuro.KuroTranslationCostEstimator
import eu.kanade.domain.kuro.KuroTranslationPreferences
import eu.kanade.domain.kuro.KuroTranslationUsageStore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import mihon.core.metro.AppCoroutineScope
import tachiyomi.core.common.i18n.stringResource
import tachiyomi.i18n.MR

@Inject
@SingleIn(AppScope::class)
class KuroTranslationManager(
    private val context: Context,
    @AppCoroutineScope private val appScope: CoroutineScope,
    private val preferences: KuroTranslationPreferences,
    private val cache: KuroTranslationCache,
    private val usageStore: KuroTranslationUsageStore,
    private val translator: KuroMangaTranslator,
) {

    private val _isTranslating = MutableStateFlow(false)
    val isTranslating: StateFlow<Boolean> = _isTranslating.asStateFlow()

    private val _activeResult = MutableStateFlow<KuroSnippetTranslation?>(null)
    val activeResult: StateFlow<KuroSnippetTranslation?> = _activeResult.asStateFlow()

    private val _lastError = MutableStateFlow<String?>(null)
    val lastError: StateFlow<String?> = _lastError.asStateFlow()

    val history: StateFlow<List<KuroSnippetTranslation>> = cache.history

    @Volatile
    private var lastCapturedBytes: ByteArray? = null
    private var activeJob: Job? = null

    @Volatile
    private var requestCounter: Long = 0L

    fun translateRegion(
        jpegBytes: ByteArray,
        forceRefresh: Boolean = false,
    ) {
        if (jpegBytes.isEmpty()) return
        lastCapturedBytes = jpegBytes
        activeJob?.cancel()
        val requestId = ++requestCounter

        val sourceLang = preferences.sourceLanguage.get()
        val targetLang = preferences.targetLanguage.get()
        val imageHash = KuroTranslationCache.sha256Hex(jpegBytes)

        if (!forceRefresh) {
            val cached = cache.findByKey(imageHash, sourceLang.code, targetLang.code)
            if (cached != null) {
                usageStore.recordCacheHit()
                _lastError.value = null
                _isTranslating.value = false
                _activeResult.value = cached
                return
            }
        }

        _lastError.value = null
        _activeResult.value = null
        _isTranslating.value = true

        activeJob = appScope.launch(Dispatchers.IO) {
            try {
                if (forceRefresh) {
                    cache.removeByKey(imageHash, sourceLang.code, targetLang.code)
                }
                val provider = preferences.provider.get()
                val apiKey = preferences.apiKey.get()
                val customBaseUrl = preferences.customBaseUrl.get()
                val customModel = preferences.customModel.get()
                val costSaving = preferences.costSavingMode.get()
                val includeVocab = preferences.showVocabBreakdown.get()

                val effectiveModel = KuroTranslationCostEstimator.resolveEffectiveModel(
                    provider = provider,
                    customModel = customModel,
                    costSavingMode = costSaving,
                )

                val apiResult = translator.translateSnippet(
                    jpegBytes = jpegBytes,
                    provider = provider,
                    apiKey = apiKey,
                    customBaseUrl = customBaseUrl,
                    customModel = customModel,
                    sourceLang = sourceLang,
                    targetLang = targetLang,
                    includeVocab = includeVocab,
                    costSavingMode = costSaving,
                )

                val item = KuroSnippetTranslation(
                    id = "${imageHash}_${sourceLang.code}_${targetLang.code}",
                    originalText = apiResult.originalText,
                    translatedText = apiResult.translatedText,
                    vocabulary = apiResult.vocabulary,
                    sourceLang = sourceLang.code,
                    targetLang = targetLang.code,
                    provider = provider.id,
                    model = effectiveModel,
                    isRtl = apiResult.isRtl,
                    createdAtMillis = System.currentTimeMillis(),
                )

                usageStore.recordApiCall(
                    provider = provider,
                    model = effectiveModel,
                    inputTokens = apiResult.inputTokens,
                    outputTokens = apiResult.outputTokens,
                )
                cache.save(imageHash, item)
                if (requestId == requestCounter) {
                    _activeResult.value = item
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                if (requestId == requestCounter) {
                    _lastError.value = e.message
                        ?.takeIf { it.isNotBlank() }
                        ?: context.stringResource(MR.strings.kuro_ai_error_translation_failed)
                }
            } finally {
                if (requestId == requestCounter) {
                    _isTranslating.value = false
                }
            }
        }
    }

    fun retranslateLast() {
        val bytes = lastCapturedBytes ?: return
        translateRegion(bytes, forceRefresh = true)
    }

    fun canRetranslateLast(): Boolean = lastCapturedBytes != null

    fun cancelActiveTranslation() {
        requestCounter++
        activeJob?.cancel()
        activeJob = null
        _isTranslating.value = false
    }

    /** Releases the last captured snippet and transient UI state when the reader closes. */
    fun clearSession() {
        cancelActiveTranslation()
        lastCapturedBytes = null
        _activeResult.value = null
        _lastError.value = null
    }

    fun dismissResult() {
        cancelActiveTranslation()
        _activeResult.value = null
        _lastError.value = null
    }

    fun clearHistory() {
        cache.clearAll()
        _activeResult.value = null
    }

    fun clearError() {
        _lastError.value = null
    }
}
