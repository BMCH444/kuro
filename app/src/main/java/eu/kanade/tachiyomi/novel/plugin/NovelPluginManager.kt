package eu.kanade.tachiyomi.novel.plugin

import android.content.Context
import android.util.AtomicFile
import androidx.core.util.writeText
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import eu.kanade.domain.source.service.SourcePreferences
import eu.kanade.tachiyomi.network.GET
import eu.kanade.tachiyomi.network.NetworkHelper
import eu.kanade.tachiyomi.network.awaitSuccess
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import logcat.LogPriority
import mihon.core.metro.AppCoroutineScope
import tachiyomi.core.common.util.system.logcat
import java.io.File
import java.io.FileNotFoundException
import java.io.IOException
import kotlin.time.Duration.Companion.hours
import kotlin.time.TimeMark
import kotlin.time.TimeSource

/** Finds, installs and updates novel plugins, which are single JavaScript files listed by a repository. */
@Inject
@SingleIn(AppScope::class)
class NovelPluginManager(
    private val context: Context,
    private val networkHelper: NetworkHelper,
    private val runtimeFactory: NovelPluginRuntimeFactory,
    private val preferences: SourcePreferences,
    private val json: Json,
    @AppCoroutineScope private val scope: CoroutineScope,
) {
    private val directory by lazy { File(context.filesDir, "novel_plugins").apply { mkdirs() } }
    private val installedFile by lazy { AtomicFile(File(directory, "installed.json")) }
    private val writeMutex = Mutex()

    @Volatile
    private var lastRefresh: TimeMark? = null

    private val _available = MutableStateFlow<List<NovelPlugin>>(emptyList())
    val available: StateFlow<List<NovelPlugin>> = _available.asStateFlow()

    /** Null until the installed plugins have been read. */
    private val _sources = MutableStateFlow<List<NovelPluginSource>?>(null)
    val sources: Flow<List<NovelPluginSource>> = _sources.filterNotNull()

    init {
        scope.launch(Dispatchers.IO) {
            writeMutex.withLock { _sources.value = readInstalled().map(::createSource) }
        }
    }

    /**
     * Reads the plugin lists of the repositories, and updates the installed plugins that have a newer version: sites
     * change often, and an old plugin just stops finding anything.
     *
     * @return the repositories that couldn't be read.
     */
    suspend fun refresh(): List<String> = withContext(Dispatchers.IO) {
        val repositories = preferences.novelRepositories.get().sorted()
        val lists = coroutineScope {
            repositories.map { url -> async { url to runCatchingIO { fetchRepository(url) } } }.awaitAll()
        }
        val plugins = lists
            .flatMap { (_, result) -> result.getOrNull().orEmpty() }
            .groupBy { it.id }
            .map { (_, sameId) -> sameId.reduce { best, next -> best.newerOf(next) } }
        _available.value = plugins
        installMissingAndNewer(plugins)
        if (lists.any { (_, result) -> result.isSuccess }) lastRefresh = TimeSource.Monotonic.markNow()
        lists.filter { (_, result) -> result.isFailure }.map { (url, _) -> url }
    }

    private suspend fun installMissingAndNewer(plugins: List<NovelPlugin>) {
        val installedVersions = sources.first().associate { it.plugin.id to it.plugin.version }
        val wanted = preferences.novelPlugins.get()
        plugins
            .filter { plugin ->
                val installedVersion = installedVersions[plugin.id]
                if (installedVersion == null) plugin.id in wanted else isNewerVersion(plugin.version, installedVersion)
            }
            .forEach { plugin ->
                runCatchingIO { install(plugin) }
                    .onFailure { logcat(LogPriority.ERROR, it) { "Couldn't update ${plugin.name}" } }
            }
    }

    suspend fun refreshIfStale() {
        val isFresh = lastRefresh?.let { it.elapsedNow() < REFRESH_INTERVAL } ?: false
        if (!isFresh) {
            val _ = refresh()
        }
    }

    suspend fun addRepository(url: String) = withContext(Dispatchers.IO) {
        val _ = fetchRepository(url)
        preferences.novelRepositories.set(preferences.novelRepositories.get() + url)
    }

    fun removeRepository(url: String) {
        preferences.novelRepositories.set(preferences.novelRepositories.get() - url)
    }

    private suspend fun fetchRepository(url: String): List<NovelPlugin> {
        val body = networkHelper.client.newCall(GET(url)).awaitSuccess().use { it.body.string() }
        return try {
            json.decodeFromString<List<NovelPlugin>>(body)
        } catch (e: IllegalArgumentException) {
            throw IOException("Not a list of novel plugins", e)
        }
    }

    suspend fun install(plugin: NovelPlugin) = withContext(Dispatchers.IO) {
        val code = networkHelper.client.newCall(GET(plugin.url)).awaitSuccess().use { it.body.string() }
        val runtime = runtimeFactory.create(plugin.id) { code }
        val description = try {
            runtime.describe()
        } finally {
            runtime.closeSoon()
        }
        writeMutex.withLock {
            AtomicFile(codeFile(plugin)).writeText(code)
            val others = _sources.value.orEmpty().filterNot { it.id == plugin.sourceId }
            replaceSources(others + createSource(InstalledNovelPlugin(plugin, description)))
            preferences.novelPlugins.set(preferences.novelPlugins.get() + plugin.id)
        }
    }

    suspend fun uninstall(sourceId: Long) = withContext(Dispatchers.IO) {
        writeMutex.withLock {
            val removed = _sources.value.orEmpty().find { it.id == sourceId } ?: return@withLock
            replaceSources(_sources.value.orEmpty() - removed)
            preferences.novelPlugins.set(preferences.novelPlugins.get() - removed.plugin.id)
            AtomicFile(codeFile(removed.plugin)).delete()
            runtimeFactory.clearStorage(removed.plugin.id)
        }
    }

    private suspend fun replaceSources(sources: List<NovelPluginSource>) {
        val replaced = _sources.value.orEmpty() - sources.toSet()
        installedFile.writeText(json.encodeToString(sources.map { it.installed }))
        _sources.value = sources
        replaced.forEach { it.close() }
    }

    private fun readInstalled(): List<InstalledNovelPlugin> {
        return try {
            json.decodeFromString(installedFile.readFully().decodeToString())
        } catch (_: FileNotFoundException) {
            emptyList()
        } catch (e: IllegalArgumentException) {
            logcat(LogPriority.ERROR, e) { "The list of novel plugins is corrupt" }
            emptyList()
        }
    }

    private fun createSource(installed: InstalledNovelPlugin): NovelPluginSource {
        val plugin = installed.plugin
        return NovelPluginSource(installed) {
            runtimeFactory.create(plugin.id) {
                withContext(Dispatchers.IO) { AtomicFile(codeFile(plugin)).readFully().decodeToString() }
            }
        }
    }

    fun iconUrl(sourceId: Long): String? = _sources.value?.find { it.id == sourceId }?.plugin?.iconUrl

    // Plugin ids are written by the repository, so they aren't used as a file name
    private fun codeFile(plugin: NovelPlugin) = File(directory, "${plugin.sourceId}.js")

    private inline fun <T> runCatchingIO(block: () -> T): Result<T> {
        return try {
            Result.success(block())
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun NovelPlugin.newerOf(other: NovelPlugin): NovelPlugin {
        return if (isNewerVersion(other.version, version)) other else this
    }

    companion object {
        private val REFRESH_INTERVAL = 12.hours

        const val LNREADER_REPOSITORY =
            "https://raw.githubusercontent.com/LNReader/lnreader-plugins/plugins/v3.0.0/.dist/plugins.min.json"
    }
}
