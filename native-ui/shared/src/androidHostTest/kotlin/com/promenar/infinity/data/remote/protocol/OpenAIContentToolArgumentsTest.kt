package com.promenar.infinity.data.remote.protocol

import com.google.common.truth.Truth.assertThat
import com.promenar.infinity.domain.generation.CompletionReason
import com.promenar.infinity.domain.generation.GenerationFailureCode
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.JsonPrimitive
import org.junit.Test

/** 只模拟 HTTP 响应，两种协议均通过正式请求、分片累积和终态校验。 */
class OpenAIContentToolArgumentsTest {
    private val request = PromptRequest(
        messages = listOf(ProtocolMessage("user", "读取项目说明")),
        model = "test-model",
        tools = listOf(ProtocolTool(function = ProtocolToolFunction("read_file", "读取文件", """{"type":"object"}"""))),
    )
    private val arguments = """{"path":"README.md"}"""

    @Test fun `自然语言和非法JSON正文均不参与合法工具参数的拼接和校验`() = runBlocking<Unit> {
        for (content in listOf("我先读取项目说明。", """{"path":错误内容""")) {
            forEachProtocol(stream(content, arguments)) { protocol ->
                val chunks = protocol.sendPrompt(request).toList()
                assertThat(chunks.filterIsInstance<StreamChunk.Error>()).isEmpty()
                assertThat(chunks.filterIsInstance<StreamChunk.TextDelta>().joinToString("") { it.content }).isEqualTo(content)
                val calls = chunks.filterIsInstance<StreamChunk.ToolCallDelta>()
                assertThat(calls.map { it.arguments }).containsExactly(arguments.take(1), arguments.drop(1)).inOrder()
                assertThat(calls.map { it.id to it.name }.distinct()).containsExactly("call_1" to "read_file")
                assertThat(chunks.last()).isEqualTo(StreamChunk.Completed(CompletionReason.TOOL_CALLS, listOf("call_1")))
            }
            forEachProtocol(sync(content, arguments), streaming = false) { protocol ->
                val response = protocol.sendPromptSync(request.copy(stream = false))
                assertThat(response.content).isEqualTo(content)
                assertThat(response.toolCalls).containsExactly(ProtocolToolCall("call_1", "read_file", arguments))
            }
        }
    }

    @Test fun `正文即使是合法对象也不能补全截断参数或替代非对象参数`() = runBlocking<Unit> {
        for (invalid in listOf("""{"path":""", "[]")) {
            forEachProtocol(stream(arguments, invalid)) { protocol ->
                val chunks = protocol.sendPrompt(request).toList()
                assertThat(chunks.filterIsInstance<StreamChunk.TextDelta>().joinToString("") { it.content }).isEqualTo(arguments)
                assertThat(chunks.filterIsInstance<StreamChunk.ToolCallDelta>().joinToString("") { it.arguments }).isEqualTo(invalid)
                assertThat(chunks.filterIsInstance<StreamChunk.Completed>()).isEmpty()
                val failure = chunks.filterIsInstance<StreamChunk.Error>().single()
                assertThat(failure.code).isEqualTo(GenerationFailureCode.SERVER)
                assertThat(failure.retryable).isFalse()
                assertThat(failure.technical).isEqualTo("TOOL_CALLS terminal contained incomplete calls")
            }
            forEachProtocol(sync(arguments, invalid), streaming = false) { protocol ->
                val failure = runCatching { protocol.sendPromptSync(request.copy(stream = false)) }.exceptionOrNull()
                assertThat(failure).isInstanceOf(IllegalStateException::class.java)
                assertThat(failure?.message).contains("inconsistent or incomplete tool calls")
            }
        }
    }

    @Test fun `外层事件损坏在分片解析时终止且后续有效调用不再产生分片`() = runBlocking<Unit> {
        forEachProtocol("data: {broken\n\n" + stream("读取说明", arguments)) { protocol ->
            val chunks = protocol.sendPrompt(request).toList()
            assertThat(chunks.filterIsInstance<StreamChunk.ToolCallDelta>()).isEmpty()
            assertThat(chunks.filterIsInstance<StreamChunk.Completed>()).isEmpty()
            assertThat(chunks.filterIsInstance<StreamChunk.Error>().single().technical).contains("Malformed OpenAI")
        }
    }

    private fun call(fragment: String) =
        """{"index":0,"id":"call_1","type":"function","function":{"name":"read_file","arguments":${JsonPrimitive(fragment)}}}"""

    private fun stream(content: String, args: String) = """
        data: {"choices":[{"delta":{"content":${JsonPrimitive(content)},"tool_calls":[${call(args.take(1))}]},"finish_reason":null}]}

        data: {"choices":[{"delta":{"tool_calls":[{"index":0,"function":{"arguments":${JsonPrimitive(args.drop(1))}}}]},"finish_reason":"tool_calls"}]}

        data: [DONE]
    """.trimIndent() + "\n\n"

    private fun sync(content: String, args: String) =
        """{"choices":[{"message":{"role":"assistant","content":${JsonPrimitive(content)},"tool_calls":[${call(args)}]},"finish_reason":"tool_calls"}]}"""

    private suspend fun forEachProtocol(body: String, streaming: Boolean = true, verify: suspend (LlmProtocol) -> Unit) {
        val type = if (streaming) "text/event-stream" else "application/json"
        val client = HttpClient(MockEngine {
            respond(body, HttpStatusCode.OK, headersOf(HttpHeaders.ContentType, type))
        })
        try {
            verify(GenericOpenAICompatProtocol("https://compat.example/v1", "", request.model, httpClient = client))
            verify(OpenAIProtocol("https://api.openai.com", "", request.model, httpClient = client))
        } finally {
            client.close()
        }
    }
}
