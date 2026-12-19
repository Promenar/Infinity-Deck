package com.promenar.infinity.voice.llm

import com.google.common.truth.Truth.assertThat
import java.net.ConnectException
import java.net.SocketTimeoutException
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.Call
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody
import okhttp3.ResponseBody.Companion.toResponseBody
import okio.Buffer
import okio.BufferedSource
import okio.Pipe
import okio.buffer
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows

class VoiceTextClientsTest {
    private val json = Json { ignoreUnknownKeys = true }

    @Test
    fun `OpenAiCompatTextClient 支持高频 SSE 流式拼接、思考剥离与 reasoning_effort 注入`() = runTest {
        val capturedRequest = AtomicReference<Request>()
        val capturedBody = AtomicReference<String>()

        val sseFrames = buildString {
            // 1. reasoning_content 结构化思考字段应被剥离
            append("data: {\"choices\":[{\"delta\":{\"reasoning_content\":\"先暗中推理结构\"}}]}\n\n")
            // 2. delta.content 中跨分片切开的 <think>...</think> 应被实时剥离
            append("data: {\"choices\":[{\"delta\":{\"content\":\"<thi\"}}]}\n\n")
            append("data: {\"choices\":[{\"delta\":{\"content\":\"nk>隐藏思维链</th\"}}]}\n\n")
            append("data: {\"choices\":[{\"delta\":{\"content\":\"ink>\\n\"}}]}\n\n")
            // 3. 连续 150 个高频小分片验证无缓冲丢块
            repeat(150) { index ->
                append("data: {\"choices\":[{\"delta\":{\"content\":\"段$index·\"}}]}\n\n")
            }
            append("data: {\"choices\":[{\"delta\":{},\"finish_reason\":\"stop\"}]}\n\n")
            append("data: [DONE]\n\n")
        }

        val httpClient = mockHttpClient { chain ->
            val req = chain.request()
            capturedRequest.set(req)
            capturedBody.set(req.readUtf8Body())
            sseResponse(req, sseFrames)
        }

        val client = OpenAiCompatTextClient(
            baseUrl = "https://api.openai.com/v1",
            apiKey = "sk-test-openai-key-12345678",
            defaultModelId = "gpt-5.4",
            httpClient = httpClient,
        )

        var firstDeltaCount = 0
        val output = client.completeText(
            request = VoiceTextRequest(
                systemInstruction = "整理会议纪要",
                userPrompt = "讨论发版计划",
                maxTokens = 512,
                reasoningEffort = VoiceReasoningEffort.LOW,
            ),
            onFirstDelta = { firstDeltaCount += 1 },
        )

        val expectedBody = (0 until 150).joinToString("") { "段$it·" }
        assertThat(output).isEqualTo(expectedBody)
        assertThat(firstDeltaCount).isEqualTo(1)

        val req = capturedRequest.get()
        assertThat(req.url.toString()).isEqualTo("https://api.openai.com/v1/chat/completions")
        assertThat(req.header("Authorization")).isEqualTo("Bearer sk-test-openai-key-12345678")
        assertThat(req.header("Accept")).isEqualTo("text/event-stream")

        val payload = json.parseToJsonElement(capturedBody.get()).jsonObject
        assertThat(payload["model"]?.jsonPrimitive?.content).isEqualTo("gpt-5.4")
        assertThat(payload["stream"]?.jsonPrimitive?.content).isEqualTo("true")
        assertThat(payload["max_tokens"]?.jsonPrimitive?.intOrNull).isEqualTo(512)
        assertThat(payload["reasoning_effort"]?.jsonPrimitive?.content).isEqualTo("low")
        assertThat(payload["messages"]?.jsonArray).hasSize(2)
    }

    @Test
    fun `AnthropicTextClient 支持 content_block_delta 流式拼接并剥离 thinking_delta`() = runTest {
        val capturedRequest = AtomicReference<Request>()
        val capturedBody = AtomicReference<String>()

        val anthropicSse = """
            event: message_start
            data: {"type":"message_start","message":{"id":"msg_01","type":"message","role":"assistant"}}

            event: content_block_start
            data: {"type":"content_block_start","index":0,"content_block":{"type":"thinking","thinking":""}}

            event: content_block_delta
            data: {"type":"content_block_delta","index":0,"delta":{"type":"thinking_delta","thinking":"先分析录音上下文"}}

            event: content_block_delta
            data: {"type":"content_block_delta","index":0,"delta":{"type":"signature_delta","signature":"sig_abc"}}

            event: content_block_stop
            data: {"type":"content_block_stop","index":0}

            event: content_block_start
            data: {"type":"content_block_start","index":1,"content_block":{"type":"text","text":""}}

            event: ping
            data: {"type":"ping"}

            event: content_block_delta
            data: {"type":"content_block_delta","index":1,"delta":{"type":"text_delta","text":"1. 确认架构拆分；\n"}}

            event: content_block_delta
            data: {"type":"content_block_delta","index":1,"delta":{"type":"text_delta","text":"2. 完成模块单测。"}}

            event: content_block_stop
            data: {"type":"content_block_stop","index":1}

            event: message_delta
            data: {"type":"message_delta","delta":{"stop_reason":"end_turn"}}

            event: message_stop
            data: {"type":"message_stop"}

        """.trimIndent() + "\n\n"

        val httpClient = mockHttpClient { chain ->
            val req = chain.request()
            capturedRequest.set(req)
            capturedBody.set(req.readUtf8Body())
            sseResponse(req, anthropicSse)
        }

        val client = AnthropicTextClient(
            baseUrl = "https://api.anthropic.com",
            apiKey = "sk-ant-secret-key-99999999",
            defaultModelId = "claude-haiku-4-5",
            httpClient = httpClient,
        )

        val chunks = client.streamText(
            VoiceTextRequest(
                systemInstruction = "提炼会议要点",
                userPrompt = "架构拆分与模块单测",
                maxTokens = 512,
                reasoningEffort = VoiceReasoningEffort.LOW,
            ),
        ).toList()

        val text = chunks.filterIsInstance<VoiceTextChunk.Delta>().joinToString("") { it.text }
        assertThat(text).isEqualTo("1. 确认架构拆分；\n2. 完成模块单测。")
        assertThat(chunks.last()).isEqualTo(VoiceTextChunk.Completed("end_turn"))

        val req = capturedRequest.get()
        assertThat(req.url.toString()).isEqualTo("https://api.anthropic.com/v1/messages")
        assertThat(req.header("x-api-key")).isEqualTo("sk-ant-secret-key-99999999")
        assertThat(req.header("anthropic-version")).isEqualTo("2023-06-01")

        val payload = json.parseToJsonElement(capturedBody.get()).jsonObject
        assertThat(payload["system"]?.jsonPrimitive?.content).isEqualTo("提炼会议要点")
        val thinking = payload["thinking"]?.jsonObject
        assertThat(thinking?.get("type")?.jsonPrimitive?.content).isEqualTo("enabled")
        assertThat(thinking?.get("budget_tokens")?.jsonPrimitive?.intOrNull).isEqualTo(1024)
        // max_tokens 512 <= budget_tokens 1024 时自动抬升为 1536 满足 Anthropic 约束
        assertThat(payload["max_tokens"]?.jsonPrimitive?.intOrNull).isEqualTo(1536)
    }

    @Test
    fun `GeminiTextClient 支持 streamGenerateContent SSE、thinkingConfig 与 thought 分片剥离`() = runTest {
        val capturedRequest = AtomicReference<Request>()
        val capturedBody = AtomicReference<String>()

        val geminiSse = buildString {
            append("data: {\"candidates\":[{\"content\":{\"role\":\"model\",\"parts\":[{\"thought\":true,\"text\":\"内部思考步骤\"}]}}]}\n\n")
            append("data: {\"candidates\":[{\"content\":{\"role\":\"model\",\"parts\":[{\"text\":\"ACTION: 周五前发布测试包\"}]}}]}\n\n")
            append("data: {\"candidates\":[{\"content\":{\"role\":\"model\",\"parts\":[{\"text\":\"（负责人：研发组）\"}]},\"finishReason\":\"STOP\"}]}\n\n")
        }

        val httpClient = mockHttpClient { chain ->
            val req = chain.request()
            capturedRequest.set(req)
            capturedBody.set(req.readUtf8Body())
            sseResponse(req, geminiSse)
        }

        val client = GeminiTextClient(
            baseUrl = "https://generativelanguage.googleapis.com",
            apiKey = "AIzaSyMockGeminiSecretKey12345",
            defaultModelId = "models/gemini-3.8-flash",
            httpClient = httpClient,
        )

        val chunks = client.streamText(
            VoiceTextRequest(
                systemInstruction = "提取行动项",
                userPrompt = "周五前由研发组发布测试包",
                maxTokens = 384,
                reasoningEffort = VoiceReasoningEffort.LOW,
            ),
        ).toList()

        val text = chunks.filterIsInstance<VoiceTextChunk.Delta>().joinToString("") { it.text }
        assertThat(text).isEqualTo("ACTION: 周五前发布测试包（负责人：研发组）")
        assertThat(chunks.last()).isEqualTo(VoiceTextChunk.Completed("STOP"))

        val req = capturedRequest.get()
        assertThat(req.url.toString())
            .isEqualTo("https://generativelanguage.googleapis.com/v1beta/models/gemini-3.8-flash:streamGenerateContent?alt=sse")
        assertThat(req.url.queryParameterNames).doesNotContain("key")
        assertThat(req.header("x-goog-api-key")).isEqualTo("AIzaSyMockGeminiSecretKey12345")

        val payload = json.parseToJsonElement(capturedBody.get()).jsonObject
        val genConfig = payload["generationConfig"]!!.jsonObject
        assertThat(genConfig["maxOutputTokens"]?.jsonPrimitive?.intOrNull).isEqualTo(384)
        assertThat(genConfig["thinkingConfig"]?.jsonObject?.get("thinkingLevel")?.jsonPrimitive?.content)
            .isEqualTo("low")
    }

    @Test
    fun `错误分类准确识别 401 鉴权失败、429 Retry-After 限流、500 服务端错误与超时并脱敏密钥`() = runTest {
        val leakedApiKey = "sk-sensitive-key-must-be-redacted-12345"

        // 1. 401 Unauthorized + 服务端回显了密钥 -> 归类为 UNAUTHORIZED（不可重试）且脱敏
        val client401 = OpenAiCompatTextClient(
            baseUrl = "https://api.deepseek.com/v1",
            apiKey = leakedApiKey,
            defaultModelId = "deepseek-chat",
            httpClient = mockHttpClient { chain ->
                jsonErrorResponse(
                    request = chain.request(),
                    code = 401,
                    body = """{"error":{"message":"Incorrect API key provided: $leakedApiKey","type":"invalid_request_error","code":"invalid_api_key"}}""",
                )
            },
        )
        val err401 = client401.streamText(VoiceTextRequest("", "测试")).singleError()
        assertThat(err401.code).isEqualTo(VoiceErrorCode.UNAUTHORIZED)
        assertThat(err401.retryable).isFalse()
        assertThat(err401.httpStatus).isEqualTo(401)
        assertThat(err401.message).doesNotContain(leakedApiKey)
        assertThat(err401.message).contains("[REDACTED]")

        // 2. 429 Rate Limit + Retry-After: 25 -> RATE_LIMITED（可重试，携带 25s）
        val client429 = AnthropicTextClient(
            apiKey = "sk-ant-rate-limit-key",
            httpClient = mockHttpClient { chain ->
                jsonErrorResponse(
                    request = chain.request(),
                    code = 429,
                    body = """{"type":"error","error":{"type":"rate_limit_error","message":"Rate limit exceeded"}}""",
                    headers = mapOf("Retry-After" to "25"),
                )
            },
        )
        val err429 = client429.streamText(VoiceTextRequest("", "测试")).singleError()
        assertThat(err429.code).isEqualTo(VoiceErrorCode.RATE_LIMITED)
        assertThat(err429.retryable).isTrue()
        assertThat(err429.retryAfterSeconds).isEqualTo(25)
        assertThat(err429.httpStatus).isEqualTo(429)

        // 3. 500 Server Error -> SERVER_ERROR（可重试）
        val client500 = GeminiTextClient(
            apiKey = "AIzaSyGemini500TestKey12345",
            httpClient = mockHttpClient { chain ->
                jsonErrorResponse(
                    request = chain.request(),
                    code = 500,
                    body = """{"error":{"code":500,"message":"Internal error encountered.","status":"INTERNAL"}}""",
                )
            },
        )
        val err500 = client500.streamText(VoiceTextRequest("", "测试")).singleError()
        assertThat(err500.code).isEqualTo(VoiceErrorCode.SERVER_ERROR)
        assertThat(err500.retryable).isTrue()
        assertThat(err500.httpStatus).isEqualTo(500)

        // 4. SocketTimeoutException -> TIMEOUT（可重试）
        val clientTimeout = OpenAiCompatTextClient(
            baseUrl = "https://api.deepseek.com/v1",
            apiKey = "sk-timeout-key",
            defaultModelId = "deepseek-chat",
            httpClient = mockHttpClient { throw SocketTimeoutException("Read timed out") },
        )
        val errTimeout = clientTimeout.streamText(VoiceTextRequest("", "测试")).singleError()
        assertThat(errTimeout.code).isEqualTo(VoiceErrorCode.TIMEOUT)
        assertThat(errTimeout.retryable).isTrue()

        // 5. ConnectException -> NETWORK_ERROR（可重试）
        val clientNetErr = OpenAiCompatTextClient(
            baseUrl = "https://api.deepseek.com/v1",
            apiKey = "sk-net-key",
            defaultModelId = "deepseek-chat",
            httpClient = mockHttpClient { throw ConnectException("Connection refused") },
        )
        val errNet = clientNetErr.streamText(VoiceTextRequest("", "测试")).singleError()
        assertThat(errNet.code).isEqualTo(VoiceErrorCode.NETWORK_ERROR)
        assertThat(errNet.retryable).isTrue()

        // 6. completeText 遇到错误时抛出带结构化信息的 VoiceTextException
        val thrown = assertThrows<VoiceTextException> {
            client429.completeText(VoiceTextRequest("", "测试"))
        }
        assertThat(thrown.error.code).isEqualTo(VoiceErrorCode.RATE_LIMITED)
        assertThat(thrown.error.retryAfterSeconds).isEqualTo(25)
    }

    @Test
    fun `三大协议探活测试覆盖模型列表解析、Gemini 嵌入模型过滤与 401 或 429 失败分类`() = runTest {
        // 1. OpenAI Compat /models 探活（兼容智谱无版本号 /api/paas 自动补 /v4/models）
        val zhipuProbeUrl = AtomicReference<String>()
        val zhipuClient = OpenAiCompatTextClient(
            baseUrl = "https://open.bigmodel.cn/api/paas",
            apiKey = "zhipu-key-123",
            defaultModelId = "glm-5.3-flash",
            httpClient = mockHttpClient { chain ->
                zhipuProbeUrl.set(chain.request().url.toString())
                jsonOkResponse(
                    chain.request(),
                    """{"object":"list","data":[{"id":"glm-5.3-flash"},{"id":"glm-5.1"}]}""",
                )
            },
        )
        val zhipuProbe = zhipuClient.probe()
        assertThat(zhipuProbeUrl.get()).isEqualTo("https://open.bigmodel.cn/api/paas/v4/models")
        assertThat(zhipuProbe).isInstanceOf(VoiceProbeResult.Success::class.java)
        assertThat((zhipuProbe as VoiceProbeResult.Success).models)
            .containsExactly("glm-5.3-flash", "glm-5.1")
            .inOrder()

        // 2. Anthropic /v1/models?limit=100 探活
        val anthropicProbeUrl = AtomicReference<String>()
        val anthropicClient = AnthropicTextClient(
            baseUrl = "https://api.anthropic.com",
            apiKey = "sk-ant-probe",
            httpClient = mockHttpClient { chain ->
                anthropicProbeUrl.set(chain.request().url.toString())
                jsonOkResponse(
                    chain.request(),
                    """{"data":[{"id":"claude-haiku-5-5","type":"model"},{"id":"claude-sonnet-5-5","type":"model"}]}""",
                )
            },
        )
        assertThat(anthropicClient.listModels())
            .containsExactly("claude-haiku-5-5", "claude-sonnet-5-5")
            .inOrder()
        assertThat(anthropicProbeUrl.get()).isEqualTo("https://api.anthropic.com/v1/models?limit=100")

        // 3. Gemini /v1beta/models?pageSize=100 探活：剥离 models/ 前缀并剔除纯嵌入模型
        val geminiClient = GeminiTextClient(
            baseUrl = "https://generativelanguage.googleapis.com",
            apiKey = "AIzaSyGeminiProbe12345",
            httpClient = mockHttpClient { chain ->
                jsonOkResponse(
                    chain.request(),
                    """
                    {
                      "models": [
                        {
                          "name": "models/gemini-3.8-flash",
                          "supportedGenerationMethods": ["generateContent", "streamGenerateContent"]
                        },
                        {
                          "name": "models/text-embedding-004",
                          "supportedGenerationMethods": ["embedContent"]
                        }
                      ]
                    }
                    """.trimIndent(),
                )
            },
        )
        val geminiProbe = geminiClient.probe() as VoiceProbeResult.Success
        assertThat(geminiProbe.models).containsExactly("gemini-3.8-flash")

        // 4. 探活遇到 429 Retry-After 返回结构化 Failure
        val throttledClient = OpenAiCompatTextClient(
            baseUrl = "https://api.deepseek.com/v1",
            apiKey = "sk-throttled",
            defaultModelId = "deepseek-chat",
            httpClient = mockHttpClient { chain ->
                jsonErrorResponse(
                    request = chain.request(),
                    code = 429,
                    body = """{"error":{"message":"Too many requests","type":"rate_limit_error"}}""",
                    headers = mapOf("Retry-After" to "9"),
                )
            },
        )
        val failedProbe = throttledClient.probe()
        assertThat(failedProbe).isInstanceOf(VoiceProbeResult.Failure::class.java)
        val failure = failedProbe as VoiceProbeResult.Failure
        assertThat(failure.code).isEqualTo(VoiceErrorCode.RATE_LIMITED)
        assertThat(failure.httpStatus).isEqualTo(429)
        assertThat(failure.retryAfterSeconds).isEqualTo(9)
    }

    @Test
    fun `收集协程取消时立即取消底层 OkHttp Call 并关闭响应流`() = runBlocking {
        val pipe = Pipe(8192L)
        val capturedCall = AtomicReference<Call>()
        val bodyClosed = AtomicBoolean(false)
        val bodyCloseLatch = CountDownLatch(1)

        val streamingClient = mockHttpClient { chain ->
            capturedCall.set(chain.call())
            val source = pipe.source.buffer()
            val body = object : ResponseBody() {
                override fun contentType() = "text/event-stream; charset=utf-8".toMediaType()
                override fun contentLength(): Long = -1L
                override fun source(): BufferedSource = source
                override fun close() {
                    if (bodyClosed.compareAndSet(false, true)) {
                        pipe.cancel()
                        bodyCloseLatch.countDown()
                    }
                }
            }
            Response.Builder()
                .request(chain.request())
                .protocol(Protocol.HTTP_1_1)
                .code(200)
                .message("OK")
                .header("Content-Type", "text/event-stream")
                .body(body)
                .build()
        }

        val writerJob = launch(Dispatchers.IO) {
            pipe.sink.buffer().apply {
                writeUtf8("data: {\"choices\":[{\"delta\":{\"content\":\"首段正文\"}}]}\n\n")
                flush()
            }
        }

        val client = VoiceTextClients.create(
            config = VoiceByokConfig(
                preset = VoiceByokPreset.DEEPSEEK,
                enabled = true,
            ),
            apiKey = "sk-cancel-test-key",
            httpClient = streamingClient,
        )

        // 仅消费首个 Delta，first() 返回时自动取消流收集协程
        val firstChunk = client.streamText(VoiceTextRequest("校对", "原文")).first()
        writerJob.join()

        assertThat(firstChunk).isEqualTo(VoiceTextChunk.Delta("首段正文"))
        assertThat(bodyCloseLatch.await(3, TimeUnit.SECONDS)).isTrue()
        assertThat(capturedCall.get()?.isCanceled()).isTrue()
        assertThat(bodyClosed.get()).isTrue()
    }

    private fun mockHttpClient(handler: (Interceptor.Chain) -> Response): OkHttpClient =
        OkHttpClient.Builder()
            .addInterceptor(Interceptor { chain -> handler(chain) })
            .build()

    private fun sseResponse(request: Request, ssePayload: String): Response =
        Response.Builder()
            .request(request)
            .protocol(Protocol.HTTP_1_1)
            .code(200)
            .message("OK")
            .header("Content-Type", "text/event-stream; charset=utf-8")
            .body(ssePayload.toResponseBody("text/event-stream; charset=utf-8".toMediaType()))
            .build()

    private fun jsonOkResponse(request: Request, jsonPayload: String): Response =
        Response.Builder()
            .request(request)
            .protocol(Protocol.HTTP_1_1)
            .code(200)
            .message("OK")
            .header("Content-Type", "application/json; charset=utf-8")
            .body(jsonPayload.toResponseBody("application/json; charset=utf-8".toMediaType()))
            .build()

    private fun jsonErrorResponse(
        request: Request,
        code: Int,
        body: String,
        headers: Map<String, String> = emptyMap(),
    ): Response = Response.Builder()
        .request(request)
        .protocol(Protocol.HTTP_1_1)
        .code(code)
        .message("HTTP $code")
        .header("Content-Type", "application/json; charset=utf-8")
        .apply { headers.forEach { (k, v) -> header(k, v) } }
        .body(body.toResponseBody("application/json; charset=utf-8".toMediaType()))
        .build()

    private fun Request.readUtf8Body(): String {
        val reqBody = body ?: return ""
        val buffer = Buffer()
        reqBody.writeTo(buffer)
        return buffer.readUtf8()
    }

    private suspend fun kotlinx.coroutines.flow.Flow<VoiceTextChunk>.singleError(): VoiceTextChunk.Error {
        val items = toList()
        assertThat(items).hasSize(1)
        assertThat(items.single()).isInstanceOf(VoiceTextChunk.Error::class.java)
        return items.single() as VoiceTextChunk.Error
    }
}
