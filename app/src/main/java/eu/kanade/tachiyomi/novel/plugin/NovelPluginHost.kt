package eu.kanade.tachiyomi.novel.plugin

import android.content.SharedPreferences
import androidx.annotation.Keep
import androidx.core.content.edit
import kotlinx.coroutines.Job
import kotlinx.coroutines.job
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import logcat.LogPriority
import okhttp3.Call
import okhttp3.Callback
import okhttp3.Headers
import okhttp3.Headers.Companion.headersOf
import okhttp3.Interceptor
import okhttp3.MediaType
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import tachiyomi.core.common.util.system.logcat
import java.io.IOException
import java.net.HttpURLConnection.HTTP_CONFLICT
import java.nio.charset.Charset
import java.util.Base64
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.TimeUnit

/** The functions a plugin's code can call, named as in `novel-runtime`. */
@Keep
interface KuroNative {
    fun startRequest(request: String): Int
    fun nextResponse(waitMillis: Int): String?
    fun loadPage(request: String): String
    fun bodyText(requestId: Int, encoding: String): String
    fun bodyBytes(requestId: Int): String
    fun storageGet(key: String): String?
    fun storageSet(key: String, value: String?)
    fun storageKeys(): String
    fun sleep(millis: Int)
    fun log(message: String)
}

internal class NovelPluginHost(
    networkClient: OkHttpClient,
    private val webView: NovelPluginWebView,
    private val json: Json,
    private val storage: SharedPreferences,
    pluginId: String,
) : KuroNative {

    private class Body(val bytes: ByteArray, val contentType: MediaType?)

    /** What one call of the plugin has asked for. */
    private class Session {
        val requests: MutableSet<Call> = ConcurrentHashMap.newKeySet()
        val responses = LinkedBlockingQueue<HostResponse>()
        val bodies = ConcurrentHashMap<Int, Body>()
        var requestCount = 0

        @Volatile
        var page: Job? = null

        @Volatile
        var isCancelled = false

        fun cancel() {
            isCancelled = true
            requests.forEach(Call::cancel)
            page?.cancel()
        }
    }

    private val storagePrefix = "$pluginId/"
    private val client = networkClient.newBuilder()
        .apply { interceptors().add(0, ReturnWithCookie) }
        .build()
    private val noRedirectClient by lazy {
        client.newBuilder().followRedirects(false).followSslRedirects(false).build()
    }

    @Volatile
    private var session = Session()

    fun startCall() {
        // The plugin may not have waited for everything it asked for
        session.cancel()
        session = Session()
    }

    fun cancel() = session.cancel()

    override fun startRequest(request: String): Int {
        val current = session
        val requestId = ++current.requestCount
        val call = try {
            newCall(json.decodeFromString(request))
        } catch (e: IllegalArgumentException) {
            current.responses += HostResponse(requestId, failure = e.message ?: e.toString())
            return requestId
        }
        current.requests += call
        if (current.isCancelled) call.cancel()
        call.enqueue(
            object : Callback {
                override fun onResponse(call: Call, response: Response) {
                    current.responses += try {
                        response.use { it.keep(requestId, current) }
                    } catch (e: IOException) {
                        HostResponse(requestId, failure = e.message ?: e.toString())
                    }
                }

                override fun onFailure(call: Call, e: IOException) {
                    current.responses += HostResponse(requestId, failure = e.message ?: e.toString())
                }
            },
        )
        return requestId
    }

    /** Null when nothing came in time. Without a limit, a negative [waitMillis], there has to be a request left. */
    override fun nextResponse(waitMillis: Int): String? {
        val responses = session.responses
        val response = if (waitMillis < 0) {
            responses.take()
        } else {
            responses.poll(waitMillis.toLong(), TimeUnit.MILLISECONDS)
        }
        return response?.let { json.encodeToString(it) }
    }

    private fun newCall(request: HostRequest): Call {
        val httpRequest = Request.Builder()
            .url(request.url)
            .headers(request.httpHeaders())
            .method(request.method, request.httpBody())
            .build()
        return (if (request.followRedirects) client else noRedirectClient).newCall(httpRequest)
    }

    private fun Response.keep(requestId: Int, current: Session): HostResponse {
        current.bodies[requestId] = Body(body.bytes(), body.contentType())
        return HostResponse(
            requestId = requestId,
            status = code,
            statusText = message,
            url = request.url.toString(),
            headers = headers.toMap(),
        )
    }

    override fun loadPage(request: String): String {
        val current = session
        val page = try {
            runBlocking {
                current.page = coroutineContext.job
                if (current.isCancelled) throw IOException("Canceled")
                webView.load(json.decodeFromString(request))
            }
        } catch (e: IOException) {
            NovelPluginWebView.Page(failure = e.message ?: e.toString())
        }
        return json.encodeToString(page)
    }

    private fun HostRequest.httpHeaders(): Headers {
        val builder = DEFAULT_HEADERS.newBuilder()
        headers
            // OkHttp only unpacks a response when it chose the encoding itself
            .filterKeys { !it.equals("accept-encoding", ignoreCase = true) }
            .forEach { (name, value) -> builder.removeAll(name).addUnsafeNonAscii(name, value) }
        return builder.build()
    }

    private fun HostRequest.httpBody(): RequestBody? {
        if (method == "GET" || method == "HEAD") return null
        val contentType = headers.entries
            .find { it.key.equals("content-type", ignoreCase = true) }
            ?.value
            ?.toMediaTypeOrNull()
        return when {
            body?.form != null -> MultipartBody.Builder()
                .setType(MultipartBody.FORM)
                .apply { body.form.forEach { (name, value) -> addFormDataPart(name, value) } }
                .build()
            body?.base64 != null -> Base64.getDecoder().decode(body.base64).toRequestBody(contentType)
            else -> body?.text.orEmpty().toByteArray().toRequestBody(contentType)
        }
    }

    override fun bodyText(requestId: Int, encoding: String): String {
        val body = session.bodies.getValue(requestId)
        val charset = runCatching { Charset.forName(encoding) }.getOrNull()
            ?: body.contentType?.charset()
            ?: Charsets.UTF_8
        return body.bytes.toString(charset)
    }

    /** A character per byte, since the engine takes no arrays and is slow to decode the size of an ebook. */
    override fun bodyBytes(requestId: Int): String {
        val bytes = session.bodies.getValue(requestId).bytes
        // From U+0100, as JNI has its own way to write a zero
        return String(CharArray(bytes.size) { Char(0x100 + (bytes[it].toInt() and 0xFF)) })
    }

    override fun storageGet(key: String): String? = storage.getString(storagePrefix + key, null)

    override fun storageSet(key: String, value: String?) = storage.edit { putString(storagePrefix + key, value) }

    override fun storageKeys(): String {
        val keys = storage.all.keys.filter { it.startsWith(storagePrefix) }.map { it.removePrefix(storagePrefix) }
        return json.encodeToString(keys)
    }

    override fun sleep(millis: Int) {
        val end = System.nanoTime() + millis * 1_000_000L
        val current = session
        while (!current.isCancelled && System.nanoTime() < end) {
            Thread.sleep(minOf(SLEEP_STEP_MILLIS, millis.toLong()))
        }
    }

    override fun log(message: String) = logcat(LogPriority.DEBUG) { "Novel plugin $storagePrefix$message" }
}

private const val SLEEP_STEP_MILLIS = 50L

/** A site can answer a first visit with 409 and a cookie, and only show the page to who comes back with it. */
private object ReturnWithCookie : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val response = chain.proceed(chain.request())
        val wantsCookieBack = response.code == HTTP_CONFLICT && response.headers("Set-Cookie").isNotEmpty()
        if (!wantsCookieBack) return response
        response.close()
        return chain.proceed(chain.request())
    }
}

/** What LNReader adds to a plugin's requests. Some sites take a browser that doesn't send them for a bot. */
private val DEFAULT_HEADERS = headersOf(
    "Accept",
    "*/*",
    "Accept-Language",
    "*",
    "Sec-Fetch-Mode",
    "cors",
    "Cache-Control",
    "max-age=0",
)

@Serializable
private data class HostRequest(
    val url: String,
    val method: String,
    val headers: Map<String, String> = emptyMap(),
    val followRedirects: Boolean = true,
    val body: HostRequestBody? = null,
)

@Serializable
private data class HostRequestBody(
    val text: String? = null,
    val base64: String? = null,
    val form: List<List<String>>? = null,
)

@Serializable
private data class HostResponse(
    val requestId: Int,
    val failure: String? = null,
    val status: Int = 0,
    val statusText: String = "",
    val url: String = "",
    val headers: Map<String, String> = emptyMap(),
)
