package eu.kanade.tachiyomi.novel.plugin

import android.content.SharedPreferences
import androidx.annotation.Keep
import androidx.core.content.edit
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import logcat.LogPriority
import okhttp3.Call
import okhttp3.Headers.Companion.toHeaders
import okhttp3.MediaType
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import tachiyomi.core.common.util.system.logcat
import java.io.IOException
import java.nio.charset.Charset
import java.util.Base64

/** The functions a plugin's code can call, named as in `novel-runtime`. */
@Keep
interface KuroNative {
    fun fetch(request: String): String
    fun bodyText(bodyId: Int, encoding: String): String
    fun bodyBase64(bodyId: Int): String
    fun storageGet(key: String): String?
    fun storageSet(key: String, value: String?)
    fun storageKeys(): String
    fun sleep(millis: Int)
    fun log(message: String)
}

internal class NovelPluginHost(
    private val client: OkHttpClient,
    private val json: Json,
    private val storage: SharedPreferences,
    pluginId: String,
) : KuroNative {

    private class Body(val bytes: ByteArray, val contentType: MediaType?)

    private val storagePrefix = "$pluginId/"
    private val bodies = mutableMapOf<Int, Body>()
    private val noRedirectClient by lazy {
        client.newBuilder().followRedirects(false).followSslRedirects(false).build()
    }

    @Volatile
    private var isCancelled = false

    @Volatile
    private var currentCall: Call? = null

    fun startCall() {
        isCancelled = false
        bodies.clear()
    }

    fun cancel() {
        isCancelled = true
        currentCall?.cancel()
    }

    override fun fetch(request: String): String {
        val response = try {
            execute(json.decodeFromString<HostRequest>(request))
        } catch (e: IOException) {
            HostResponse(failure = e.message ?: e.toString())
        } catch (e: IllegalArgumentException) {
            HostResponse(failure = e.message ?: e.toString())
        }
        return json.encodeToString(response)
    }

    private fun execute(request: HostRequest): HostResponse {
        if (isCancelled) throw IOException("Canceled")
        // OkHttp only unpacks a response when it chose the encoding itself
        val headers = request.headers.filterKeys { !it.equals("accept-encoding", ignoreCase = true) }
        val httpRequest = Request.Builder()
            .url(request.url)
            .headers(headers.toHeaders())
            .method(request.method, request.httpBody())
            .build()
        val call = (if (request.followRedirects) client else noRedirectClient).newCall(httpRequest)
        currentCall = call
        call.execute().use { response ->
            val bodyId = bodies.size + 1
            bodies[bodyId] = Body(response.body.bytes(), response.body.contentType())
            return HostResponse(
                status = response.code,
                statusText = response.message,
                url = response.request.url.toString(),
                headers = response.headers.toMap(),
                bodyId = bodyId,
            )
        }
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
            else -> body?.text.orEmpty().toByteArray().toRequestBody(contentType)
        }
    }

    override fun bodyText(bodyId: Int, encoding: String): String {
        val body = bodies.getValue(bodyId)
        val charset = runCatching { Charset.forName(encoding) }.getOrNull()
            ?: body.contentType?.charset()
            ?: Charsets.UTF_8
        return body.bytes.toString(charset)
    }

    override fun bodyBase64(bodyId: Int): String = Base64.getEncoder().encodeToString(bodies.getValue(bodyId).bytes)

    override fun storageGet(key: String): String? = storage.getString(storagePrefix + key, null)

    override fun storageSet(key: String, value: String?) = storage.edit { putString(storagePrefix + key, value) }

    override fun storageKeys(): String {
        val keys = storage.all.keys.filter { it.startsWith(storagePrefix) }.map { it.removePrefix(storagePrefix) }
        return json.encodeToString(keys)
    }

    override fun sleep(millis: Int) {
        val end = System.nanoTime() + millis * 1_000_000L
        while (!isCancelled && System.nanoTime() < end) {
            Thread.sleep(minOf(SLEEP_STEP_MILLIS, millis.toLong()))
        }
    }

    override fun log(message: String) = logcat(LogPriority.DEBUG) { "Novel plugin $storagePrefix$message" }
}

private const val SLEEP_STEP_MILLIS = 50L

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
    val form: List<List<String>>? = null,
)

@Serializable
private data class HostResponse(
    val failure: String? = null,
    val status: Int = 0,
    val statusText: String = "",
    val url: String = "",
    val headers: Map<String, String> = emptyMap(),
    val bodyId: Int = 0,
)
