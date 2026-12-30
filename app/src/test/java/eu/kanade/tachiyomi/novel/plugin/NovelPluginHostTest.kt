package eu.kanade.tachiyomi.novel.plugin

import io.kotest.matchers.shouldBe
import io.mockk.mockk
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.Headers
import okhttp3.Headers.Companion.headersOf
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import okio.Buffer
import org.junit.jupiter.api.Test

class NovelPluginHostTest {

    private val sent = mutableListOf<Request>()

    @Test
    fun `a request looks like a browser's and the plugin's own headers win`() {
        val host = hostAnswering(200 to headersOf())

        host.request(
            """{"url":"https://example.org/","method":"GET",
                "headers":{"accept":"application/json","Referer":"https://example.org/رواية"}}""",
        )

        val headers = sent.single().headers
        headers.values("Accept") shouldBe listOf("application/json")
        headers["Accept-Language"] shouldBe "*"
        headers["Sec-Fetch-Mode"] shouldBe "cors"
        headers["Referer"] shouldBe "https://example.org/رواية"
    }

    @Test
    fun `a site that only wants its cookie back is asked again`() {
        val host = hostAnswering(409 to headersOf("Set-Cookie", "seen=1"), 200 to headersOf())

        host.status() shouldBe 200
        sent.size shouldBe 2
    }

    @Test
    fun `other refusals are given to the plugin`() {
        hostAnswering(409 to headersOf()).status() shouldBe 409
        hostAnswering(403 to headersOf("Set-Cookie", "seen=1")).status() shouldBe 403
        sent.size shouldBe 2
    }

    @Test
    fun `a file's bytes reach a site as they are`() {
        val host = hostAnswering(200 to headersOf())

        host.request("""{"url":"https://example.org/","method":"POST","body":{"base64":"AAX/"}}""")

        val sentBody = Buffer().also { sent.single().body!!.writeTo(it) }
        sentBody.readByteArray() shouldBe byteArrayOf(0, 5, -1)
    }

    @Test
    fun `an answer's bytes reach the plugin as they are`() {
        val bytes = ByteArray(256) { it.toByte() }
        val host = hostAnswering(200 to headersOf(), body = bytes)

        val requestId = host.request("""{"url":"https://example.org/","method":"GET"}""").getValue("requestId")

        val chars = host.bodyBytes(requestId.jsonPrimitive.int)
        ByteArray(chars.length) { chars[it].code.toByte() } shouldBe bytes
    }

    @Test
    fun `an address that can't be asked is a failure of the request`() {
        val answer = hostAnswering().request("""{"url":"example","method":"GET"}""")

        (answer.getValue("failure") is JsonNull) shouldBe false
    }

    @Test
    fun `nothing is waited for longer than asked`() {
        hostAnswering().nextResponse(1) shouldBe null
    }

    @Test
    fun `requests of a cancelled call fail`() {
        val host = hostAnswering(200 to headersOf())
        host.startCall()
        host.cancel()

        val answer = host.request("""{"url":"https://example.org/","method":"GET"}""")

        answer.getValue("failure").jsonPrimitive.content shouldBe "Canceled"
    }

    private fun NovelPluginHost.status(): Int =
        request("""{"url":"https://example.org/","method":"GET"}""").getValue("status").jsonPrimitive.int

    private fun NovelPluginHost.request(request: String): JsonObject {
        startRequest(request)
        return Json.parseToJsonElement(nextResponse(-1)!!).jsonObject
    }

    private fun hostAnswering(
        vararg answers: Pair<Int, Headers>,
        body: ByteArray = byteArrayOf(),
    ): NovelPluginHost {
        val remaining = answers.toMutableList()
        val client = OkHttpClient.Builder()
            .addInterceptor { chain ->
                sent += chain.request()
                val (code, headers) = remaining.removeAt(0)
                Response.Builder()
                    .request(chain.request())
                    .protocol(Protocol.HTTP_1_1)
                    .code(code)
                    .message("")
                    .headers(headers)
                    .body(body.toResponseBody())
                    .build()
            }
            .build()
        return NovelPluginHost(
            client,
            webView = mockk(),
            json = Json { encodeDefaults = true },
            storage = mockk(),
            pluginId = "test",
        )
    }
}
