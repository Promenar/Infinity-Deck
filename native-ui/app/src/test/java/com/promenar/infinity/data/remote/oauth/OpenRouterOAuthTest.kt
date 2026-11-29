package com.promenar.infinity.data.remote.oauth

import com.google.common.truth.Truth.assertThat
import com.sun.net.httpserver.HttpServer
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import okhttp3.OkHttpClient
import okhttp3.Request
import org.junit.jupiter.api.Test
import java.io.IOException
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.net.Socket
import java.net.URLDecoder
import java.nio.charset.StandardCharsets
import java.security.SecureRandom
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.atomic.AtomicInteger

class OpenRouterOAuthTest {

    @Test
    fun `PKCE S256 遵循 RFC 7636 向量且生成高熵 verifier 与 state`() {
        // RFC 7636 Appendix B 公开测试向量
        val rfcVerifier = "dBjftJeZ4CVP-mB92K27uhbUJU1p1r_wW1gFWFOEjXk"
        assertThat(OpenRouterOAuth.sha256Base64Url(rfcVerifier))
            .isEqualTo("E9Melhoa2OwvFrEMTJguCHaoeK1t8URWbuGJSstw-cM")

        val pair = OpenRouterOAuth.generatePkcePair(SecureRandom())
        assertThat(pair.codeVerifier.length).isAtLeast(43)
        assertThat(pair.codeChallenge).isEqualTo(OpenRouterOAuth.sha256Base64Url(pair.codeVerifier))
        assertThat(pair.state.length).isAtLeast(32)
        assertThat(pair.codeVerifier).doesNotContain("=")
        assertThat(pair.codeChallenge).doesNotContain("=")
    }

    @Test
    fun `构造授权地址正确编码回环回调地址与 PKCE 参数`() {
        val url = OpenRouterOAuth.buildAuthorizationUrl(
            callbackUrl = "http://127.0.0.1:45123/callback",
            codeChallenge = "abc_123-XYZ",
            state = "st_999",
        )
        assertThat(url).startsWith("https://openrouter.ai/auth?")
        assertThat(url).contains("code_challenge=abc_123-XYZ")
        assertThat(url).contains("code_challenge_method=S256")
        assertThat(url).contains("state=st_999")
        assertThat(URLDecoder.decode(url, "UTF-8")).contains("callback_url=http://127.0.0.1:45123/callback")
    }

    @Test
    fun `本机回环接收器验证 state 捕获授权码并拒绝伪造 state`() = runBlocking {
        OpenRouterLoopbackServer.bind().use { server ->
            val deferred = async(Dispatchers.IO) {
                server.awaitAuthorizationCode(expectedState = "expected-state", timeoutMillis = 5_000)
            }
            val client = OkHttpClient()
            client.newCall(
                Request.Builder().url("${server.callbackUrl}?code=or_auth_code_42&state=expected-state").build(),
            ).execute().use { resp ->
                assertThat(resp.code).isEqualTo(200)
                assertThat(resp.body?.string().orEmpty()).contains(OpenRouterOAuthDeepLinkBus.DONE_DEEP_LINK)
            }
            val result = deferred.await()
            assertThat(result).isEqualTo(OpenRouterCallbackResult.Authorized("or_auth_code_42"))
        }

        OpenRouterLoopbackServer.bind().use { server ->
            val deferred = async(Dispatchers.IO) {
                server.awaitAuthorizationCode(expectedState = "expected-state", timeoutMillis = 5_000)
            }
            val client = OkHttpClient()
            client.newCall(
                Request.Builder().url("${server.callbackUrl}?code=or_auth_code_42&state=wrong-state").build(),
            ).execute().use { resp ->
                assertThat(resp.code).isEqualTo(400)
            }
            assertThat(deferred.await()).isEqualTo(OpenRouterCallbackResult.StateMismatch)
        }
    }

    @Test
    fun `默认回环等待关闭 accept 超时并正常接收授权码`() = runBlocking {
        OpenRouterLoopbackServer.bind().use { server ->
            val deferred = awaitDefaultCallback(server)
            val request = Request.Builder().url("${server.callbackUrl}?code=test-code&state=test-state").build()
            OkHttpClient().newCall(request).execute().use { response ->
                assertThat(response.code).isEqualTo(200)
            }
            assertThat(deferred.await()).isEqualTo(OpenRouterCallbackResult.Authorized("test-code"))
        }
    }

    @Test
    fun `取消默认回环等待立即解除 accept 阻塞并释放监听端口`() = runBlocking {
        OpenRouterLoopbackServer.bind().use { server ->
            val port = server.port
            val deferred = awaitDefaultCallback(server)
            deferred.cancel()
            withTimeout(2_000) { deferred.join() }
            assertThat(deferred.isCancelled).isTrue()
            ServerSocket().use { it.bind(InetSocketAddress("127.0.0.1", port)) }
        }
    }

    @Test
    fun `取消回环等待也关闭正在等待请求的客户端套接字`() = runBlocking {
        OpenRouterLoopbackServer.bind().use { server ->
            Socket("127.0.0.1", server.port).use {
                val deferred = awaitDefaultCallback(server)
                val field = OpenRouterLoopbackServer::class.java.getDeclaredField("activeClient")
                    .apply { isAccessible = true }
                val accepted = withTimeout(2_000) {
                    var client = field.get(server) as Socket?
                    while (client == null) {
                        delay(1)
                        client = field.get(server) as Socket?
                    }
                    client
                }

                deferred.cancel()
                withTimeout(2_000) { deferred.join() }
                assertThat(deferred.isCancelled).isTrue()
                assertThat(accepted.isClosed).isTrue()
            }
        }
    }

    @Test
    fun `显式等待截止时间也限制已连接客户端的不完整请求`() = runBlocking {
        OpenRouterLoopbackServer.bind().use { server ->
            Socket("127.0.0.1", server.port).use { client ->
                client.getOutputStream().write("GET /callback HTTP/1.1\r\n".toByteArray())
                val deferred = async { server.awaitAuthorizationCode("test-state", timeoutMillis = 100) }
                assertThat(withTimeout(2_000) { deferred.await() }).isEqualTo(OpenRouterCallbackResult.TimedOut)
            }
        }
    }

    private suspend fun CoroutineScope.awaitDefaultCallback(
        server: OpenRouterLoopbackServer,
    ): Deferred<OpenRouterCallbackResult> {
        val socket = OpenRouterLoopbackServer::class.java.getDeclaredField("serverSocket")
            .apply { isAccessible = true }
            .get(server) as ServerSocket
        socket.soTimeout = 5_000
        val deferred = async { server.awaitAuthorizationCode("test-state") }
        withTimeout(2_000) {
            while (socket.soTimeout != 0) delay(1)
        }
        return deferred
    }

    @Test
    fun `授权码换取密钥支持成功解析与 403 或 400 分类`() = runBlocking {
        val responses = listOf(
            200 to """{"key":"sk-or-v1-testkey123456"}""",
            403 to """{"error":"region blocked"}""",
            400 to """{"error":"invalid_grant"}""",
        )
        val requestBodies = CopyOnWriteArrayList<String>()
        val callIndex = AtomicInteger(0)
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        server.createContext("/api/v1/auth/keys") { exchange ->
            val body = exchange.requestBody.bufferedReader(StandardCharsets.UTF_8).use { it.readText() }
            requestBodies.add(body)
            val (status, responseBody) = responses[callIndex.getAndIncrement()]
            val bytes = responseBody.toByteArray(StandardCharsets.UTF_8)
            exchange.responseHeaders.add("Content-Type", "application/json")
            exchange.sendResponseHeaders(status, bytes.size.toLong())
            exchange.responseBody.use { it.write(bytes) }
        }
        server.start()
        try {
            val url = "http://127.0.0.1:${server.address.port}/api/v1/auth/keys"

            val ok = OpenRouterOAuth.exchangeAuthorizationCode(
                code = "code_1",
                codeVerifier = "verifier_1",
                exchangeUrl = url,
                clientBuilder = { OkHttpClient.Builder() },
            )
            assertThat(ok).isEqualTo(OpenRouterExchangeResult.Success("sk-or-v1-testkey123456"))
            val reqBody = requestBodies.first()
            assertThat(reqBody).contains("\"code\":\"code_1\"")
            assertThat(reqBody).contains("\"code_verifier\":\"verifier_1\"")
            assertThat(reqBody).contains("\"code_challenge_method\":\"S256\"")

            val blocked = OpenRouterOAuth.exchangeAuthorizationCode(
                code = "code_2",
                codeVerifier = "verifier_2",
                exchangeUrl = url,
                clientBuilder = { OkHttpClient.Builder() },
            )
            assertThat(blocked).isEqualTo(OpenRouterExchangeResult.NetworkOrBlocked(403))

            val rejected = OpenRouterOAuth.exchangeAuthorizationCode(
                code = "code_3",
                codeVerifier = "verifier_3",
                exchangeUrl = url,
                clientBuilder = { OkHttpClient.Builder() },
            )
            assertThat(rejected).isEqualTo(OpenRouterExchangeResult.Rejected(400))
        } finally {
            server.stop(0)
        }
    }

    @Test
    fun `瞬态网络失败按退避重试直到成功`() = runBlocking {
        val delays = mutableListOf<Long>()
        val responses = ArrayDeque(
            listOf(
                OpenRouterExchangeResult.NetworkOrBlocked(),
                OpenRouterExchangeResult.NetworkOrBlocked(),
                OpenRouterExchangeResult.Success("synthetic-key"),
            ),
        )
        val result = OpenRouterOAuth.exchangeAuthorizationCodeWithRetry(
            code = "test-code",
            codeVerifier = "test-verifier",
            delayFn = { delays.add(it) },
            exchangeCall = { code, verifier ->
                assertThat(code).isEqualTo("test-code")
                assertThat(verifier).isEqualTo("test-verifier")
                responses.removeFirst()
            },
        )
        assertThat(result).isEqualTo(OpenRouterExchangeResult.Success("synthetic-key"))
        assertThat(delays).containsExactly(350L, 900L).inOrder()
    }

    @Test
    fun `服务端明确拒绝或阻断时不重试`() = runBlocking {
        for (response in listOf(
            OpenRouterExchangeResult.Rejected(400),
            OpenRouterExchangeResult.NetworkOrBlocked(403),
            OpenRouterExchangeResult.InvalidResponse,
        )) {
            var calls = 0
            val result = OpenRouterOAuth.exchangeAuthorizationCodeWithRetry(
                code = "test-code",
                codeVerifier = "test-verifier",
                delayFn = { error("服务端已返回结果，不应退避") },
                exchangeCall = { _, _ -> response.also { calls++ } },
            )
            assertThat(result).isEqualTo(response)
            assertThat(calls).isEqualTo(1)
        }
    }

    @Test
    fun `换票服务返回可恢复的 503 时实际只收到一次 POST`() = runBlocking {
        val calls = AtomicInteger()
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        server.createContext("/") { exchange ->
            exchange.use {
                calls.incrementAndGet()
                exchange.requestBody.readAllBytes()
                exchange.responseHeaders.add("Retry-After", "0")
                exchange.sendResponseHeaders(503, -1)
            }
        }
        server.start()
        try {
            val result = OpenRouterOAuth.exchangeAuthorizationCodeWithRetry(
                code = "test-code",
                codeVerifier = "test-verifier",
                exchangeUrl = "http://127.0.0.1:${server.address.port}/",
                clientBuilder = { OkHttpClient.Builder() },
                delayFn = { error("明确收到 HTTP 状态后不应退避") },
            )
            assertThat(result).isEqualTo(OpenRouterExchangeResult.NetworkOrBlocked(503))
            assertThat(calls.get()).isEqualTo(1)
        } finally {
            server.stop(0)
        }
    }

    @Test
    fun `换票请求发出后响应读取失败时不自动重放授权码`() = runBlocking {
        val calls = AtomicInteger()
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        server.createContext("/") { exchange ->
            exchange.use {
                calls.incrementAndGet()
                exchange.requestBody.readAllBytes()
                exchange.sendResponseHeaders(200, -1)
            }
        }
        server.start()
        try {
            val result = OpenRouterOAuth.exchangeAuthorizationCodeWithRetry(
                code = "test-code",
                codeVerifier = "test-verifier",
                exchangeUrl = "http://127.0.0.1:${server.address.port}/",
                clientBuilder = {
                    OkHttpClient.Builder().addInterceptor { chain ->
                        chain.proceed(chain.request()).close()
                        throw IOException("模拟授权码送达后的连接中断")
                    }
                },
                delayFn = { error("请求送达后不应退避") },
            )
            assertThat(result).isEqualTo(OpenRouterExchangeResult.InvalidResponse)
            assertThat(calls.get()).isEqualTo(1)
        } finally {
            server.stop(0)
        }
    }

    @Test
    fun `换票取消异常原样传播且不重试`() = runBlocking {
        val cancelled = CancellationException("测试取消")
        val result = runCatching {
            OpenRouterOAuth.exchangeAuthorizationCodeWithRetry(
                code = "test-code",
                codeVerifier = "test-verifier",
                delayFn = { error("取消后不应退避") },
                exchangeCall = { _, _ -> throw cancelled },
            )
        }
        assertThat(result.exceptionOrNull()).isSameInstanceAs(cancelled)
    }

    @Test
    fun `剪贴板密钥识别器仅放行合法密钥形态并脱敏展示`() {
        assertThat(ApiKeyClipboardDetector.detectCandidate("sk-7a9f1234567890abcdef3e21"))
            .isEqualTo("sk-7a9f1234567890abcdef3e21")
        assertThat(ApiKeyClipboardDetector.detectCandidate("  ms-9a8b7c6d5e4f3a2b1c0d9e8f  "))
            .isEqualTo("ms-9a8b7c6d5e4f3a2b1c0d9e8f")
        assertThat(ApiKeyClipboardDetector.detectCandidate("AIzaSyD1234567890abcdefghijk"))
            .isEqualTo("AIzaSyD1234567890abcdefghijk")
        assertThat(ApiKeyClipboardDetector.detectCandidate("0123456789abcdef0123456789abcdef.AbCdEf1234567890"))
            .isEqualTo("0123456789abcdef0123456789abcdef.AbCdEf1234567890")

        // 普通文本、短串与含空白文本不得误判
        assertThat(ApiKeyClipboardDetector.detectCandidate("hello world this is normal text")).isNull()
        assertThat(ApiKeyClipboardDetector.detectCandidate("sk-short")).isNull()
        assertThat(ApiKeyClipboardDetector.detectCandidate("sk-12345678901234567890 with space")).isNull()

        assertThat(ApiKeyClipboardDetector.maskSecret("sk-7a9f1234567890abcdef3e21"))
            .isEqualTo("sk-7a9f••••••••3e21")
    }
}
