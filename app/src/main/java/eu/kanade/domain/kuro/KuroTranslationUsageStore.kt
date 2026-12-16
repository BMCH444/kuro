package eu.kanade.domain.kuro

import android.content.Context
import android.util.AtomicFile
import androidx.core.util.writeBytes
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.json.Json
import logcat.LogPriority
import mihon.core.metro.AppCoroutineScope
import tachiyomi.core.common.util.system.logcat
import java.io.File

@Inject
@SingleIn(AppScope::class)
class KuroTranslationUsageStore(
    private val context: Context,
    @AppCoroutineScope private val scope: CoroutineScope,
    private val json: Json,
) {

    private val mutex = Mutex()
    private val usageFile: File by lazy { File(context.filesDir, USAGE_FILE_NAME) }
    private var loaded = false

    private val _usage = MutableStateFlow(KuroTranslationUsage())
    val usage: StateFlow<KuroTranslationUsage> = _usage.asStateFlow()

    init {
        scope.launch(Dispatchers.IO) {
            ensureLoaded()
        }
    }

    private suspend fun ensureLoaded() {
        if (loaded) return
        mutex.withLock {
            if (loaded) return
            loaded = true
            _usage.value = readFromDisk()
        }
    }

    fun recordApiCall(
        provider: KuroTranslationProvider,
        model: String,
        inputTokens: Int,
        outputTokens: Int,
    ) {
        val addedCost = KuroTranslationCostEstimator.estimateCostUsd(
            provider = provider,
            model = model,
            inputTokens = inputTokens,
            outputTokens = outputTokens,
        )
        scope.launch(Dispatchers.IO) {
            ensureLoaded()
            mutex.withLock {
                val cur = _usage.value
                val next = cur.copy(
                    totalRequests = cur.totalRequests + 1L,
                    totalInputTokens = cur.totalInputTokens + inputTokens.coerceAtLeast(0),
                    totalOutputTokens = cur.totalOutputTokens + outputTokens.coerceAtLeast(0),
                    estimatedCostUsd = cur.estimatedCostUsd + addedCost,
                )
                _usage.value = next
                writeToDisk(next)
            }
        }
    }

    fun recordCacheHit() {
        scope.launch(Dispatchers.IO) {
            ensureLoaded()
            mutex.withLock {
                val cur = _usage.value
                val next = cur.copy(cacheHits = cur.cacheHits + 1L)
                _usage.value = next
                writeToDisk(next)
            }
        }
    }

    fun recordBlankSkip() {
        scope.launch(Dispatchers.IO) {
            ensureLoaded()
            mutex.withLock {
                val cur = _usage.value
                val next = cur.copy(skippedBlankPages = cur.skippedBlankPages + 1L)
                _usage.value = next
                writeToDisk(next)
            }
        }
    }

    fun reset() {
        scope.launch(Dispatchers.IO) {
            mutex.withLock {
                loaded = true
                val clean = KuroTranslationUsage()
                _usage.value = clean
                writeToDisk(clean)
            }
        }
    }

    private fun readFromDisk(): KuroTranslationUsage {
        return try {
            val raw = AtomicFile(usageFile).openRead().use { it.readBytes().toString(Charsets.UTF_8) }
            decode(json, raw)
        } catch (e: java.io.FileNotFoundException) {
            KuroTranslationUsage()
        } catch (e: Throwable) {
            logcat(LogPriority.ERROR, e) { "Failed to read Kuro translation usage" }
            KuroTranslationUsage()
        }
    }

    private fun writeToDisk(value: KuroTranslationUsage) {
        try {
            val atomic = AtomicFile(usageFile)
            atomic.writeBytes(encode(json, value).toByteArray(Charsets.UTF_8))
        } catch (e: Throwable) {
            logcat(LogPriority.ERROR, e) { "Failed to persist Kuro translation usage" }
        }
    }

    companion object {
        private const val USAGE_FILE_NAME = "kuro_translation_usage.json"

        fun encode(json: Json, value: KuroTranslationUsage): String {
            return json.encodeToString(value)
        }

        fun decode(json: Json, raw: String): KuroTranslationUsage {
            if (raw.isBlank()) return KuroTranslationUsage()
            return runCatching {
                json.decodeFromString<KuroTranslationUsage>(raw)
            }.getOrElse { KuroTranslationUsage() }
        }
    }
}
