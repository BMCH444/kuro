package eu.kanade.tachiyomi.novel.plugin

import android.content.Context
import android.webkit.RenderProcessGoneDetail
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import eu.kanade.tachiyomi.util.system.setDefaultSettings
import eu.kanade.tachiyomi.util.system.setUserAgent
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.IOException
import kotlin.coroutines.resume
import kotlin.time.Duration.Companion.milliseconds

/** Loads a page out of sight for the plugins that need what the site's own scripts put on it. */
internal class NovelPluginWebView(
    private val context: Context,
    private val userAgent: () -> String,
) {

    @Serializable
    data class Request(
        val url: String,
        val waitForSelector: String? = null,
        val timeoutMs: Long,
        val settleMs: Long,
    )

    @Serializable
    data class Page(val url: String = "", val title: String = "", val html: String = "", val failure: String? = null)

    suspend fun load(request: Request): Page = withContext(Dispatchers.Main) {
        val webView = WebView(context)
        try {
            webView.setDefaultSettings()
            webView.setUserAgent(userAgent())
            val loading = CompletableDeferred<Unit>()
            webView.webViewClient = LoadingClient(loading)
            webView.loadUrl(request.url)
            withTimeoutOrNull(request.timeoutMs.milliseconds) {
                webView.awaitContent(loading, request.waitForSelector)
                delay(request.settleMs.milliseconds)
                webView.readPage()
            } ?: throw IOException("${request.url} didn't show its page in time")
        } finally {
            webView.destroy()
        }
    }

    private suspend fun WebView.awaitContent(loading: CompletableDeferred<Unit>, selector: String?) {
        if (selector == null) return loading.await()
        val hasContent = "document.querySelector(${Json.encodeToString(selector)}) !== null"
        while (evaluate(hasContent) != "true") {
            if (loading.isCancelled) loading.await()
            delay(POLL_INTERVAL)
        }
    }

    private suspend fun WebView.readPage(): Page {
        val page = "({ url: location.href, title: document.title, html: document.documentElement.outerHTML })"
        return Json.decodeFromString(evaluate(page))
    }

    private suspend fun WebView.evaluate(script: String): String = suspendCancellableCoroutine { continuation ->
        evaluateJavascript(script) { continuation.resume(it) }
    }

    private class LoadingClient(private val loading: CompletableDeferred<Unit>) : WebViewClient() {

        override fun onPageFinished(view: WebView, url: String) {
            val _ = loading.complete(Unit)
        }

        override fun onReceivedError(view: WebView, request: WebResourceRequest, error: WebResourceError) {
            if (request.isForMainFrame) fail(error.description.toString())
        }

        override fun onReceivedHttpError(
            view: WebView,
            request: WebResourceRequest,
            errorResponse: WebResourceResponse,
        ) {
            // A browser check usually passes by itself and then shows the page
            val isBrowserCheck = errorResponse.responseHeaders?.get("cf-mitigated") == "challenge"
            if (request.isForMainFrame && !isBrowserCheck) fail("HTTP ${errorResponse.statusCode}")
        }

        override fun onRenderProcessGone(view: WebView, detail: RenderProcessGoneDetail): Boolean {
            fail("The page crashed")
            return true
        }

        private fun fail(message: String) {
            val _ = loading.completeExceptionally(IOException(message))
        }
    }

    private companion object {
        val POLL_INTERVAL = 200.milliseconds
    }
}
