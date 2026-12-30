package eu.kanade.tachiyomi.novel.plugin

import android.content.Context
import app.cash.quickjs.QuickJs
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import eu.kanade.tachiyomi.network.NetworkHelper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.InternalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.job
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import mihon.core.metro.AppCoroutineScope
import java.io.IOException
import java.util.concurrent.Executors
import kotlin.time.Duration.Companion.minutes

/** Makes the engines that run novel plugins, and keeps what they share. */
@Inject
@SingleIn(AppScope::class)
class NovelPluginRuntimeFactory(
    private val context: Context,
    private val networkHelper: NetworkHelper,
    private val baseJson: Json,
    @AppCoroutineScope private val scope: CoroutineScope,
) {
    private val storage by lazy { context.getSharedPreferences("novel_plugins", Context.MODE_PRIVATE) }

    private val webView = NovelPluginWebView(context, networkHelper::defaultUserAgentProvider)

    private val runtimeScript by lazy {
        context.assets.open("novel/runtime.js").use { it.readBytes().decodeToString() }
    }

    fun create(pluginId: String, code: suspend () -> String): NovelPluginRuntime {
        return NovelPluginRuntime(
            json = baseJson,
            scope = scope,
            code = code,
            createHost = { NovelPluginHost(networkHelper.client, webView, baseJson, storage, pluginId) },
            runtimeScript = ::runtimeScript,
        )
    }

    fun clearStorage(pluginId: String) {
        val editor = storage.edit()
        storage.all.keys.filter { it.startsWith("$pluginId/") }.forEach(editor::remove)
        editor.apply()
    }
}

/**
 * Runs one plugin, one call at a time. The engine is started by the first call and closed when it has been idle for
 * a while, since each takes a few megabytes.
 */
class NovelPluginRuntime internal constructor(
    private val json: Json,
    private val scope: CoroutineScope,
    private val code: suspend () -> String,
    private val createHost: () -> NovelPluginHost,
    private val runtimeScript: () -> String,
) {
    private val mutex = Mutex()
    private var engine: Engine? = null
    private var idleClose: Job? = null

    suspend fun describe(): NovelPluginDescription = withEngine { it.description }

    suspend fun call(method: String, args: JsonArray): JsonElement = withEngine { engine ->
        val result = json.decodeFromString<CallResult>(
            engine.run {
                evaluate("KuroRuntime.call(${method.toJsLiteral()}, ${args.toString().toJsLiteral()})") as String
            },
        )
        if (result.error != null) throw NovelPluginException(result.error.message)
        result.value
    }

    suspend fun close() = mutex.withLock { closeEngine() }

    /** For when the caller may be cancelled. */
    fun closeSoon() {
        scope.launch { close() }
    }

    private suspend fun <T> withEngine(block: suspend (Engine) -> T): T = mutex.withLock {
        idleClose?.cancel()
        try {
            block(engine ?: Engine.start(code(), createHost(), runtimeScript(), json).also { engine = it })
        } finally {
            idleClose = scope.launch {
                delay(IDLE_TIME)
                close()
            }
        }
    }

    private fun closeEngine() {
        engine?.close()
        engine = null
    }

    private class Engine private constructor(private val host: NovelPluginHost) {
        // An engine has to stay on the thread it was made on, and parsing a page nests deeper than the usual stack
        private val executor = Executors.newSingleThreadExecutor { Thread(null, it, "NovelPlugin", STACK_SIZE) }
        private val dispatcher = executor.asCoroutineDispatcher()

        private lateinit var quickJs: QuickJs
        lateinit var description: NovelPluginDescription
            private set

        @OptIn(InternalCoroutinesApi::class)
        suspend fun <T> run(block: QuickJs.() -> T): T {
            val cancellation = currentCoroutineContext().job
                .invokeOnCompletion(onCancelling = true) { if (it != null) host.cancel() }
            try {
                return withContext(dispatcher) {
                    host.startCall()
                    currentCoroutineContext().ensureActive()
                    quickJs.block()
                }
            } finally {
                cancellation.dispose()
            }
        }

        fun close() {
            executor.execute { if (::quickJs.isInitialized) quickJs.close() }
            executor.shutdown()
        }

        companion object {
            suspend fun start(code: String, host: NovelPluginHost, runtimeScript: String, json: Json): Engine {
                val engine = Engine(host)
                try {
                    withContext(engine.dispatcher) {
                        engine.quickJs = QuickJs.create()
                        engine.quickJs.set("KuroNative", KuroNative::class.java, host)
                        engine.quickJs.evaluate(runtimeScript, "runtime.js")
                        val description = engine.quickJs.evaluate("KuroRuntime.load(${code.toJsLiteral()})") as String
                        engine.description = json.decodeFromString(description)
                    }
                } catch (e: Throwable) {
                    engine.close()
                    throw e
                }
                return engine
            }
        }
    }

    private companion object {
        val IDLE_TIME = 2.minutes
        const val STACK_SIZE = 4L * 1024 * 1024
    }
}

class NovelPluginException(override val message: String) : IOException(message)

@Serializable
private data class CallResult(val value: JsonElement = JsonNull, val error: CallError? = null)

@Serializable
private data class CallError(val message: String)

private fun String.toJsLiteral(): String = Json.encodeToString(this)
