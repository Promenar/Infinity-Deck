package com.promenar.infinity.data.remote

import com.google.common.truth.Truth.assertThat
import com.promenar.infinity.data.inference.currentInference
import com.promenar.infinity.data.inference.inferenceLedger
import com.promenar.infinity.data.remote.protocol.ProtocolUsage
import kotlinx.coroutines.flow.flow
import com.promenar.infinity.data.remote.middleware.StreamTextParams
import com.promenar.infinity.data.remote.protocol.LlmProtocol
import com.promenar.infinity.data.remote.protocol.PromptRequest
import com.promenar.infinity.data.remote.protocol.PromptResponse
import com.promenar.infinity.data.remote.protocol.ProtocolMessage
import com.promenar.infinity.data.remote.protocol.OpenAIResponsesProtocol
import com.promenar.infinity.data.remote.protocol.ProtocolType
import com.promenar.infinity.data.remote.protocol.StreamChunk
import com.promenar.infinity.domain.generation.CompletionReason
import com.promenar.infinity.domain.generation.GenerationFailureCode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runTest
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import org.junit.Test

class UnifiedLlmClientTerminalContractTest {
    @Test
    fun `选路首字用量和超时归于同一请求且上下文及时解绑`() = runTest {
        var requestId = -1L
        val stream = flow {
            val attempt = checkNotNull(currentInference.get())
            requestId = attempt.id
            attempt.route("系统网络")
            emit(StreamChunk.ToolCallDelta("id", "tool", "", 0))
            emit(StreamChunk.Thinking("思考"))
            emit(StreamChunk.Usage(ProtocolUsage(120, 3, cacheReadInput = 20)))
            emit(StreamChunk.Usage(ProtocolUsage(120, 7, cacheReadInput = 90)))
            emit(StreamChunk.Error(GenerationFailureCode.TIMEOUT))
        }
        client(stream).sendStream(params(), StreamConfig()).toList()
        val result = inferenceLedger.snapshot().history.single { it.id == requestId }
        assertThat(result.timeout).isTrue()
        assertThat(result.firstMs).isNotNull()
        assertThat(result.route).isEqualTo("系统网络")
        assertThat(result.input).isEqualTo(120)
        assertThat(result.output).isEqualTo(7)
        assertThat(result.validRead).isEqualTo(90)
        assertThat(currentInference.get()).isNull()
    }

    @Test
    fun `Responses 完整 added 参数无 delta 仍补发工具调用并通过 Unified terminal 校验`() = runBlocking {
        val protocol = OpenAIResponsesProtocol(
            baseUrl = "https://api.openai.com",
            apiKey = "key",
            model = "model",
            httpClient = HttpClient(MockEngine {
                respond(
                    """
                        data: {"type":"response.output_item.added","output_index":0,"item":{"id":"item","type":"function_call","call_id":"call","name":"search","arguments":"{\"q\":\"x\"}"}}

                        data: {"type":"response.output_item.done","output_index":0,"item":{"id":"item","type":"function_call","call_id":"call","name":"search","arguments":"{\"q\":\"x\"}"}}

                        data: {"type":"response.completed","response":{"status":"completed","output":[{"id":"item","type":"function_call","call_id":"call","name":"search","arguments":"{\"q\":\"x\"}"}]}}

                    """.trimIndent(),
                    HttpStatusCode.OK,
                    headersOf(HttpHeaders.ContentType, "text/event-stream"),
                )
            }),
        )
        val client = UnifiedLlmClient(
            providerConfigResolver = {
                UnifiedProviderConfig(ProtocolType.OpenAI_Responses, "https://api.openai.com", "key", "model")
            },
            protocolFactory = { protocol },
        )

        val chunks = client.sendStream(params(), StreamConfig()).toList()

        val call = chunks.filterIsInstance<StreamChunk.ToolCallDelta>().single()
        assertThat(call.id).isEqualTo("call")
        assertThat(call.name).isEqualTo("search")
        assertThat(call.arguments).isEqualTo("{\"q\":\"x\"}")
        assertThat(chunks.filterIsInstance<StreamChunk.Completed>().single().completedToolCallIds)
            .containsExactly("call")
        assertThat(chunks.filterIsInstance<StreamChunk.Error>()).isEmpty()
    }

    @Test
    fun `EOF 无 terminal 转换为单一可重试 NETWORK Error`() = runTest {
        val chunks = client(flowOf(StreamChunk.TextDelta("partial")))
            .sendStream(params(), StreamConfig()).toList()

        assertThat(chunks.filterIsInstance<StreamChunk.Completed>()).isEmpty()
        val error = chunks.filterIsInstance<StreamChunk.Error>().single()
        assertThat(error.code).isEqualTo(GenerationFailureCode.NETWORK)
        assertThat(error.retryable).isTrue()
    }

    @Test
    fun `重复 Completed 失败关闭且不泄漏先到的成功 terminal`() = runTest {
        val completed = StreamChunk.Completed(CompletionReason.END_TURN)
        val chunks = client(flowOf(completed, completed)).sendStream(params(), StreamConfig()).toList()

        assertThat(chunks.filterIsInstance<StreamChunk.Completed>()).isEmpty()
        assertThat(chunks.filterIsInstance<StreamChunk.Error>()).hasSize(1)
    }

    @Test
    fun `Error 后的 Completed 被丢弃并保持单 terminal`() = runTest {
        val failure = StreamChunk.Error(GenerationFailureCode.SERVER, retryable = true)
        val chunks = client(flowOf(failure, StreamChunk.Completed(CompletionReason.END_TURN)))
            .sendStream(params(), StreamConfig()).toList()

        assertThat(chunks.filterIsInstance<StreamChunk.Error>()).containsExactly(failure)
        assertThat(chunks.filterIsInstance<StreamChunk.Completed>()).isEmpty()
    }

    private fun client(flow: Flow<StreamChunk>) = UnifiedLlmClient(
        providerConfigResolver = {
            UnifiedProviderConfig(ProtocolType.OpenAI_ChatCompletions, "https://api.openai.com", "key", "model")
        },
        protocolFactory = { FakeProtocol(flow) },
    )

    private fun params() = StreamTextParams(
        messages = listOf(ProtocolMessage("user", "hello")),
        model = "model",
    )

    private class FakeProtocol(private val flow: Flow<StreamChunk>) : LlmProtocol {
        override val protocolType = ProtocolType.OpenAI_ChatCompletions
        override suspend fun sendPrompt(request: PromptRequest) = flow
        override suspend fun sendPromptSync(request: PromptRequest) = PromptResponse("")
        override fun cancel() = Unit
    }
}
