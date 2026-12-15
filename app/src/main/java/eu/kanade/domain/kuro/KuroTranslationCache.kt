package eu.kanade.domain.kuro

import android.content.Context
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.json.Json
import java.io.File
import java.security.MessageDigest

@SingleIn(AppScope::class)
class KuroTranslationCache private constructor(
    private val storeFileProvider: () -> File,
    private val json: Json,
    private val maxEntries: Int = MAX_HISTORY_ENTRIES,
) {

    @Inject
    constructor(
        context: Context,
        json: Json,
    ) : this(
        storeFileProvider = { File(context.filesDir, HISTORY_FILE_NAME) },
        json = json,
        maxEntries = MAX_HISTORY_ENTRIES,
    )

    constructor(
        historyFile: File,
        json: Json = Json { ignoreUnknownKeys = true },
        maxEntries: Int = MAX_HISTORY_ENTRIES,
    ) : this(
        storeFileProvider = { historyFile },
        json = json,
        maxEntries = maxEntries,
    )

    private val lock = Any()
    private val _history = MutableStateFlow(loadFromDisk())
    val history: StateFlow<List<KuroSnippetTranslation>> = _history.asStateFlow()

    fun findByKey(
        imageHash: String,
        sourceLang: String,
        targetLang: String,
    ): KuroSnippetTranslation? {
        val lookupId = buildKey(imageHash, sourceLang, targetLang)
        return _history.value.firstOrNull { it.id == lookupId }
    }

    fun save(
        imageHash: String,
        item: KuroSnippetTranslation,
    ) {
        val keyId = buildKey(imageHash, item.sourceLang, item.targetLang)
        val keyedItem = item.copy(id = keyId)
        synchronized(lock) {
            val filtered = _history.value.filterNot { it.id == keyId }
            val updated = (listOf(keyedItem) + filtered).take(maxEntries)
            _history.value = updated
            writeToDiskLocked(updated)
        }
    }

    fun removeByKey(
        imageHash: String,
        sourceLang: String,
        targetLang: String,
    ) {
        val keyId = buildKey(imageHash, sourceLang, targetLang)
        synchronized(lock) {
            val updated = _history.value.filterNot { it.id == keyId }
            _history.value = updated
            writeToDiskLocked(updated)
        }
    }

    fun clearAll() {
        synchronized(lock) {
            _history.value = emptyList()
            storeFileProvider().delete()
        }
    }

    fun stats(): Pair<Int, Long> {
        val file = storeFileProvider()
        val bytes = if (file.exists()) file.length() else 0L
        return _history.value.size to bytes
    }

    private fun loadFromDisk(): List<KuroSnippetTranslation> {
        val file = storeFileProvider()
        if (!file.exists()) return emptyList()
        return runCatching {
            json.decodeFromString<List<KuroSnippetTranslation>>(file.readText(Charsets.UTF_8))
        }.getOrElse { emptyList() }
    }

    private fun writeToDiskLocked(list: List<KuroSnippetTranslation>) {
        val target = storeFileProvider()
        target.parentFile?.mkdirs()
        val temp = File(target.parentFile, "${target.name}.tmp")
        runCatching {
            temp.writeText(json.encodeToString(list), Charsets.UTF_8)
            if (target.exists()) {
                target.delete()
            }
            if (!temp.renameTo(target)) {
                target.writeText(temp.readText(Charsets.UTF_8), Charsets.UTF_8)
                temp.delete()
            }
        }.onFailure {
            temp.delete()
        }
    }

    private fun buildKey(imageHash: String, sourceLang: String, targetLang: String): String {
        return "${imageHash}_${sourceLang}_$targetLang"
    }

    companion object {
        private const val HISTORY_FILE_NAME = "kuro_snippet_history.json"
        private const val MAX_HISTORY_ENTRIES = 100

        fun sha256Hex(bytes: ByteArray): String {
            val digest = MessageDigest.getInstance("SHA-256").digest(bytes)
            return digest.joinToString("") { b -> "%02x".format(b) }.take(24)
        }
    }
}
