package eu.kanade.tachiyomi.data.translation

import android.util.LruCache
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import eu.kanade.domain.kuro.KuroChapterTranslationProgress
import eu.kanade.domain.kuro.KuroPageTranslation
import eu.kanade.domain.kuro.KuroTranslatedBubble
import eu.kanade.domain.kuro.KuroTranslationCache
import eu.kanade.domain.kuro.KuroTranslationDisplayMode
import eu.kanade.domain.kuro.KuroTranslationPreferences
import eu.kanade.domain.kuro.KuroTranslationTiling
import eu.kanade.domain.kuro.KuroTranslationUsageStore
import eu.kanade.tachiyomi.source.model.Page
import eu.kanade.tachiyomi.ui.reader.KuroBlankPageDetector
import eu.kanade.tachiyomi.ui.reader.model.ReaderPage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import mihon.core.metro.AppCoroutineScope
import okio.Buffer
import java.io.ByteArrayInputStream
import java.io.InputStream

@Inject
@SingleIn(AppScope::class)
class KuroTranslationManager(
    @AppCoroutineScope private val appScope: CoroutineScope,
    private val preferences: KuroTranslationPreferences,
    private val cache: KuroTranslationCache,
    private val usageStore: KuroTranslationUsageStore,
    private val translator: KuroMangaTranslator,
    private val overlayRenderer: KuroTranslationOverlayRenderer,
) {

    private val renderedBitmapCache = object : LruCache<String, ByteArray>(RENDER_CACHE_MAX_BYTES) {
        override fun sizeOf(key: String, value: ByteArray): Int = value.size.coerceAtLeast(1)
    }

    private val _translatingPages = MutableStateFlow<Set<Pair<Long, Int>>>(emptySet())
    val translatingPages: StateFlow<Set<Pair<Long, Int>>> = _translatingPages.asStateFlow()

    private val _chapterProgress = MutableStateFlow<KuroChapterTranslationProgress?>(null)
    val chapterProgress: StateFlow<KuroChapterTranslationProgress?> = _chapterProgress.asStateFlow()

    private val _lastError = MutableStateFlow<String?>(null)
    val lastError: StateFlow<String?> = _lastError.asStateFlow()

    private val _pageUpdatedFlow = MutableSharedFlow<Pair<Long, Int>>(extraBufferCapacity = 64)
    val pageUpdatedFlow: SharedFlow<Pair<Long, Int>> = _pageUpdatedFlow.asSharedFlow()

    private val _globalRefreshFlow = MutableSharedFlow<Unit>(extraBufferCapacity = 8)
    val globalRefreshFlow: SharedFlow<Unit> = _globalRefreshFlow.asSharedFlow()

    private var chapterJob: Job? = null

    init {
        appScope.launch {
            val appearanceFlow = combine(
                preferences.translationEnabled.changes(),
                preferences.displayMode.changes(),
                preferences.bubbleFont.changes(),
                preferences.fontScalePercent.changes(),
                preferences.textColor.changes(),
            ) { a, b, c, d, e -> listOf(a, b, c, d, e) }

            val langAndBgFlow = combine(
                preferences.bubbleBgColor.changes(),
                preferences.bubbleOpacityPercent.changes(),
                preferences.sourceLanguage.changes(),
                preferences.targetLanguage.changes(),
            ) { a, b, c, d -> listOf(a, b, c, d) }

            combine(appearanceFlow, langAndBgFlow) { a, b -> a to b }
                .drop(1)
                .collectLatest {
                    delay(150)
                    renderedBitmapCache.evictAll()
                    _globalRefreshFlow.tryEmit(Unit)
                }
        }
    }

    fun getCachedTranslation(chapterId: Long, pageIndex: Int): KuroPageTranslation? {
        return cache.get(
            chapterId = chapterId,
            pageIndex = pageIndex,
            sourceLang = preferences.sourceLanguage.get().code,
            targetLang = preferences.targetLanguage.get().code,
        )
    }

    fun resolvePageBuffer(
        chapterId: Long,
        pageIndex: Int,
        originalBuffer: Buffer,
    ): Buffer {
        if (!preferences.translationEnabled.get()) return originalBuffer
        val displayMode = preferences.displayMode.get()
        if (displayMode == KuroTranslationDisplayMode.ORIGINAL) return originalBuffer

        val translation = getCachedTranslation(chapterId, pageIndex) ?: return originalBuffer
        if (translation.bubbles.isEmpty()) return originalBuffer

        val renderKey = buildRenderKey(translation, displayMode)
        val cachedJpeg = renderedBitmapCache.get(renderKey)
        if (cachedJpeg != null) {
            return Buffer().write(cachedJpeg)
        }

        val rawBytes = originalBuffer.peek().readByteArray()
        val rendered = overlayRenderer.renderToJpegBytes(
            rawBytes = rawBytes,
            translation = translation,
            style = preferences.currentRenderStyle(),
            displayMode = displayMode,
        ) ?: return originalBuffer

        renderedBitmapCache.put(renderKey, rendered)
        return Buffer().write(rendered)
    }

    fun resolvePageStream(
        chapterId: Long,
        pageIndex: Int,
        originalStream: InputStream,
    ): InputStream {
        if (!preferences.translationEnabled.get()) return originalStream
        val displayMode = preferences.displayMode.get()
        if (displayMode == KuroTranslationDisplayMode.ORIGINAL) return originalStream

        val translation = getCachedTranslation(chapterId, pageIndex) ?: return originalStream
        if (translation.bubbles.isEmpty()) return originalStream

        val renderKey = buildRenderKey(translation, displayMode)
        val cachedJpeg = renderedBitmapCache.get(renderKey)
        if (cachedJpeg != null) {
            originalStream.close()
            return ByteArrayInputStream(cachedJpeg)
        }

        val rawBytes = originalStream.use { it.readBytes() }
        val rendered = overlayRenderer.renderToJpegBytes(
            rawBytes = rawBytes,
            translation = translation,
            style = preferences.currentRenderStyle(),
            displayMode = displayMode,
        )
        return if (rendered != null) {
            renderedBitmapCache.put(renderKey, rendered)
            ByteArrayInputStream(rendered)
        } else {
            ByteArrayInputStream(rawBytes)
        }
    }

    suspend fun translatePage(
        chapterId: Long,
        pageIndex: Int,
        streamProvider: () -> InputStream,
        forceRetranslate: Boolean = false,
    ): Result<KuroPageTranslation> = withContext(Dispatchers.IO) {
        val pageKey = chapterId to pageIndex
        val sourceLang = preferences.sourceLanguage.get()
        val targetLang = preferences.targetLanguage.get()
        val costSaving = preferences.costSavingMode.get()

        if (!forceRetranslate) {
            val cached = cache.get(chapterId, pageIndex, sourceLang.code, targetLang.code)
            if (cached != null) {
                usageStore.recordCacheHit()
                ensureTranslationVisible()
                _pageUpdatedFlow.tryEmit(pageKey)
                return@withContext Result.success(cached)
            }
        } else {
            cache.remove(chapterId, pageIndex, sourceLang.code, targetLang.code)
        }

        _translatingPages.update { it + pageKey }
        _lastError.value = null

        return@withContext try {
            val rawBytes = streamProvider().use { it.readBytes() }
            if (rawBytes.isEmpty()) {
                error("Empty page image stream")
            }

            if (costSaving && KuroBlankPageDetector.isBlankImage(ByteArrayInputStream(rawBytes))) {
                usageStore.recordBlankSkip()
                val blankResult = KuroPageTranslation(
                    chapterId = chapterId,
                    pageIndex = pageIndex,
                    sourceLang = sourceLang.code,
                    targetLang = targetLang.code,
                    provider = preferences.provider.get().id,
                    model = "blank-skip",
                    createdAtMillis = System.currentTimeMillis(),
                    bubbles = emptyList(),
                )
                cache.put(blankResult)
                Result.success(blankResult)
            } else {
                val tiles = KuroTranslationImagePreparer.prepareTiles(rawBytes, costSavingMode = costSaving)
                if (tiles.isEmpty()) {
                    error("Failed to decode manga page image")
                }

                val provider = preferences.provider.get()
                val apiKey = preferences.apiKey.get()
                val customBaseUrl = preferences.customBaseUrl.get()
                val customModel = preferences.customModel.get()

                val collectedBubbles = mutableListOf<KuroTranslatedBubble>()
                var totalInTokens = 0
                var totalOutTokens = 0
                var lastModel = provider.defaultModel

                for (tile in tiles) {
                    val result = translator.translateTile(
                        tile = tile,
                        provider = provider,
                        apiKey = apiKey,
                        customBaseUrl = customBaseUrl,
                        customModel = customModel,
                        sourceLang = sourceLang,
                        targetLang = targetLang,
                        costSavingMode = costSaving,
                    )
                    totalInTokens += result.inputTokens
                    totalOutTokens += result.outputTokens
                    lastModel = result.modelUsed
                    result.bubbles.forEach { bubble ->
                        collectedBubbles += KuroTranslationTiling.remapTileBubble(bubble, tile.slice)
                    }
                }

                val merged = KuroTranslationTiling.mergeTileBubbles(collectedBubbles)
                val translation = KuroPageTranslation(
                    chapterId = chapterId,
                    pageIndex = pageIndex,
                    sourceLang = sourceLang.code,
                    targetLang = targetLang.code,
                    provider = provider.id,
                    model = lastModel,
                    createdAtMillis = System.currentTimeMillis(),
                    bubbles = merged,
                )

                usageStore.recordApiCall(
                    provider = provider,
                    model = lastModel,
                    inputTokens = totalInTokens,
                    outputTokens = totalOutTokens,
                )
                cache.put(translation)
                invalidateRenderedKeyPrefix(chapterId, pageIndex)
                ensureTranslationVisible()
                _pageUpdatedFlow.tryEmit(pageKey)
                Result.success(translation)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Throwable) {
            _lastError.value = e.message ?: "Translation failed"
            Result.failure(e)
        } finally {
            _translatingPages.update { it - pageKey }
        }
    }

    fun startChapterTranslation(
        chapterId: Long,
        pages: List<ReaderPage>,
        forceRetranslate: Boolean = false,
    ) {
        if (pages.isEmpty()) return
        chapterJob?.cancel()
        _lastError.value = null

        chapterJob = appScope.launch(Dispatchers.IO) {
            val total = pages.size
            var completed = 0
            var failed = 0

            _chapterProgress.value = KuroChapterTranslationProgress(
                chapterId = chapterId,
                completed = 0,
                total = total,
                failed = 0,
                currentPageNumber = pages.first().number,
                isRunning = true,
            )

            try {
                for (page in pages) {
                    _chapterProgress.value = KuroChapterTranslationProgress(
                        chapterId = chapterId,
                        completed = completed,
                        total = total,
                        failed = failed,
                        currentPageNumber = page.number,
                        isRunning = true,
                    )

                    val streamFn = ensurePageReadyAndGetStream(page)
                    if (streamFn == null) {
                        failed++
                        completed++
                        continue
                    }

                    val res = translatePage(
                        chapterId = chapterId,
                        pageIndex = page.index,
                        streamProvider = streamFn,
                        forceRetranslate = forceRetranslate,
                    )
                    if (res.isFailure) {
                        failed++
                        // Stop early on fatal auth errors so the user does not burn requests
                        val msg = res.exceptionOrNull()?.message.orEmpty()
                        if (msg.contains("API", ignoreCase = true) && failed >= 1) {
                            break
                        }
                    }
                    completed++
                }
            } finally {
                _chapterProgress.value = KuroChapterTranslationProgress(
                    chapterId = chapterId,
                    completed = completed,
                    total = total,
                    failed = failed,
                    currentPageNumber = completed,
                    isRunning = false,
                )
                delay(2_500)
                if (_chapterProgress.value?.isRunning == false) {
                    _chapterProgress.value = null
                }
            }
        }
    }

    fun cancelChapterTranslation() {
        chapterJob?.cancel()
        chapterJob = null
        _chapterProgress.value = null
    }

    fun clearCache() {
        cache.clearAll()
        renderedBitmapCache.evictAll()
        _globalRefreshFlow.tryEmit(Unit)
    }

    fun clearError() {
        _lastError.value = null
    }

    private suspend fun ensurePageReadyAndGetStream(page: ReaderPage): (() -> InputStream)? {
        if (page.status == Page.State.Ready && page.stream != null) {
            return page.stream
        }
        val loader = page.chapter.pageLoader ?: return null
        val loadJob = appScope.launch(Dispatchers.IO) {
            runCatching { loader.loadPage(page) }
        }
        val ready = withTimeoutOrNull(20_000L) {
            page.statusFlow.first { it is Page.State.Ready || it is Page.State.Error }
        }
        if (ready !is Page.State.Ready) {
            loadJob.cancel()
            return null
        }
        return page.stream
    }

    private fun ensureTranslationVisible() {
        if (!preferences.translationEnabled.get()) {
            preferences.translationEnabled.set(true)
        }
        if (preferences.displayMode.get() == KuroTranslationDisplayMode.ORIGINAL) {
            preferences.displayMode.set(KuroTranslationDisplayMode.OVERLAY)
        }
    }

    private fun invalidateRenderedKeyPrefix(chapterId: Long, pageIndex: Int) {
        val prefix = "${chapterId}_${pageIndex}_"
        renderedBitmapCache.snapshot().keys
            .filter { it.startsWith(prefix) }
            .forEach { renderedBitmapCache.remove(it) }
    }

    private fun buildRenderKey(
        translation: KuroPageTranslation,
        displayMode: KuroTranslationDisplayMode,
    ): String {
        val style = preferences.currentRenderStyle()
        return buildString {
            append(translation.chapterId)
            append('_')
            append(translation.pageIndex)
            append('_')
            append(translation.createdAtMillis)
            append('_')
            append(displayMode.name)
            append('_')
            append(style.font.name)
            append('_')
            append(style.fontScalePercent)
            append('_')
            append(style.textColor.name)
            append('_')
            append(style.bgColor.name)
            append('_')
            append(style.bgOpacityPercent)
        }
    }

    companion object {
        private const val RENDER_CACHE_MAX_BYTES = 6 * 1024 * 1024
    }
}
