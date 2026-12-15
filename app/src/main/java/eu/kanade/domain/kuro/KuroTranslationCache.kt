package eu.kanade.domain.kuro

import android.content.Context
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import kotlinx.serialization.json.Json
import java.io.File
import java.util.concurrent.ConcurrentHashMap

@SingleIn(AppScope::class)
class KuroTranslationCache private constructor(
    private val cacheDirProvider: () -> File,
    private val json: Json,
    private val maxEntries: Int = MAX_CACHE_ENTRIES,
) {

    @Inject
    constructor(
        context: Context,
        json: Json,
    ) : this(
        cacheDirProvider = { File(context.filesDir, CACHE_DIR_NAME) },
        json = json,
        maxEntries = MAX_CACHE_ENTRIES,
    )

    constructor(
        cacheDir: File,
        json: Json = Json { ignoreUnknownKeys = true },
        maxEntries: Int = MAX_CACHE_ENTRIES,
    ) : this(
        cacheDirProvider = { cacheDir },
        json = json,
        maxEntries = maxEntries,
    )

    private val memoryCache = ConcurrentHashMap<String, KuroPageTranslation>()
    private val lock = Any()

    fun get(
        chapterId: Long,
        pageIndex: Int,
        sourceLang: String,
        targetLang: String,
    ): KuroPageTranslation? {
        val key = cacheKey(chapterId, pageIndex, sourceLang, targetLang)
        memoryCache[key]?.let { return it }

        val file = fileFor(key)
        if (!file.exists()) return null

        val parsed = runCatching {
            json.decodeFromString<KuroPageTranslation>(file.readText(Charsets.UTF_8))
        }.getOrNull() ?: return null

        memoryCache[key] = parsed
        return parsed
    }

    fun put(translation: KuroPageTranslation) {
        val key = cacheKey(
            chapterId = translation.chapterId,
            pageIndex = translation.pageIndex,
            sourceLang = translation.sourceLang,
            targetLang = translation.targetLang,
        )
        memoryCache[key] = translation
        synchronized(lock) {
            val dir = ensureDir()
            val target = File(dir, "$key.json")
            val temp = File(dir, "$key.json.tmp")
            runCatching {
                temp.writeText(json.encodeToString(translation), Charsets.UTF_8)
                if (target.exists()) {
                    target.delete()
                }
                if (!temp.renameTo(target)) {
                    target.writeText(temp.readText(Charsets.UTF_8), Charsets.UTF_8)
                    temp.delete()
                }
                trimOverflowLocked(dir)
            }.onFailure {
                temp.delete()
            }
        }
    }

    fun remove(
        chapterId: Long,
        pageIndex: Int,
        sourceLang: String,
        targetLang: String,
    ) {
        val key = cacheKey(chapterId, pageIndex, sourceLang, targetLang)
        memoryCache.remove(key)
        synchronized(lock) {
            fileFor(key).delete()
        }
    }

    fun clearAll() {
        memoryCache.clear()
        synchronized(lock) {
            val dir = cacheDirProvider()
            if (dir.exists()) {
                dir.listFiles()?.forEach { it.delete() }
            }
        }
    }

    fun cacheStats(): Pair<Int, Long> {
        synchronized(lock) {
            val dir = cacheDirProvider()
            if (!dir.exists()) return 0 to 0L
            val files = dir.listFiles { f -> f.isFile && f.name.endsWith(".json") }.orEmpty()
            val totalBytes = files.sumOf { it.length() }
            return files.size to totalBytes
        }
    }

    private fun trimOverflowLocked(dir: File) {
        val files = dir.listFiles { f -> f.isFile && f.name.endsWith(".json") } ?: return
        if (files.size <= maxEntries) return
        val toRemove = files.sortedBy { it.lastModified() }.take(files.size - maxEntries)
        for (old in toRemove) {
            val key = old.name.removeSuffix(".json")
            memoryCache.remove(key)
            old.delete()
        }
    }

    private fun fileFor(key: String): File = File(cacheDirProvider(), "$key.json")

    private fun ensureDir(): File = cacheDirProvider().apply { mkdirs() }

    private fun cacheKey(
        chapterId: Long,
        pageIndex: Int,
        sourceLang: String,
        targetLang: String,
    ): String {
        val cleanSource = sourceLang.replace(KEY_SANITIZER_REGEX, "_")
        val cleanTarget = targetLanguageSafe(targetLang)
        return "c${chapterId}_p${pageIndex}_${cleanSource}_$cleanTarget"
    }

    private fun targetLanguageSafe(targetLang: String): String {
        return targetLang.replace(KEY_SANITIZER_REGEX, "_")
    }

    companion object {
        private const val CACHE_DIR_NAME = "kuro_translation_cache"
        private const val MAX_CACHE_ENTRIES = 500
        private val KEY_SANITIZER_REGEX = Regex("[^a-zA-Z0-9_-]")
    }
}
