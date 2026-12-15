package com.promenar.infinity.audit

import com.promenar.infinity.data.remote.protocol.AnthropicProtocol
import com.promenar.infinity.data.remote.protocol.GeminiProtocol
import com.promenar.infinity.data.remote.protocol.GenericOpenAICompatProtocol
import com.promenar.infinity.data.remote.protocol.LlmProtocol
import com.promenar.infinity.data.remote.protocol.OpenAIProtocol
import com.promenar.infinity.data.remote.protocol.OpenAIResponsesProtocol
import com.promenar.infinity.data.remote.protocol.PromptRequest
import com.promenar.infinity.data.remote.protocol.ProtocolMessage
import com.promenar.infinity.data.remote.protocol.StreamChunk
import com.promenar.infinity.domain.generation.CompletionReason
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * AUD-05。jvmSharedMain 下的 data/remote/protocol/OpenAIProtocol.kt、
 * GenericOpenAICompatProtocol.kt、OpenAIResponsesProtocol.kt、AnthropicProtocol.kt 和 GeminiContent.kt。
 * 同一事件内的多个数据字段应按原始顺序用换行拼接，再解析 JSON 并产出正常终态。
 */
class MultilineSseAuditTest {
    @Test
    fun openAiDispatchesOneEventForConsecutiveDataFields() = runBlocking {
        assertComplete(OPENAI_STREAM) { OpenAIProtocol(BASE_URL, "test-key", MODEL, httpClient = it) }
    }

    @Test
    fun openAiCompatibleDispatchesOneEventForConsecutiveDataFields() = runBlocking {
        assertComplete(OPENAI_STREAM) { GenericOpenAICompatProtocol(BASE_URL, "test-key", MODEL, httpClient = it) }
    }

    @Test
    fun responsesDispatchesOneEventForConsecutiveDataFields() = runBlocking {
        val body = """
            event: response.output_text.delta
            data: {"type":"response.output_text.delta",
            data: "delta":"完整正文"}

            event: response.completed
            data: {"type":"response.completed","response":{"status":"completed","output":[{"type":"message"}]}}
        """.trimIndent() + "\n\n"
        assertComplete(body) { OpenAIResponsesProtocol(BASE_URL, "test-key", MODEL, httpClient = it) }
    }

    @Test
    fun anthropicRetainsAllDataFieldsOfOneNamedEvent() = runBlocking {
        val body = """
            event: message_start
            data: {"type":"message_start","message":{"id":"msg_fixture","type":"message","role":"assistant","content":[],"model":"test-model","stop_reason":null,"usage":{"input_tokens":1,"output_tokens":0}}}

            event: content_block_start
            data: {"type":"content_block_start","index":0,"content_block":{"type":"text","text":""}}

            event: content_block_delta
            data: {"type":"content_block_delta","index":0,
            data: "delta":{"type":"text_delta","text":"完整正文"}}

            event: content_block_stop
            data: {"type":"content_block_stop","index":0}

            event: message_delta
            data: {"type":"message_delta","delta":{"stop_reason":"end_turn"}}

            event: message_stop
            data: {"type":"message_stop"}
        """.trimIndent() + "\n\n"
        assertComplete(body) { AnthropicProtocol(BASE_URL, "test-key", MODEL, httpClient = it) }
    }

    @Test
    fun geminiSharedParserConcatenatesDataFieldsBeforeDecoding() = runBlocking {
        val body = """
            data: {"candidates":[{"content":{"role":"model","parts":[{"text":"完整正文"}]},
            data: "finishReason":"STOP"}]}
        """.trimIndent() + "\n\n"
        assertComplete(body, model = "gemini-3-flash-preview") {
            GeminiProtocol("https://generativelanguage.googleapis.com", "test-key", httpClient = it)
        }
    }

    private suspend fun assertComplete(body: String, model: String = MODEL, protocol: (HttpClient) -> LlmProtocol) {
        val client = HttpClient(MockEngine {
            respond(body, HttpStatusCode.OK, headersOf(HttpHeaders.ContentType, "text/event-stream"))
        })
        try {
            val chunks = protocol(client).sendPrompt(PromptRequest(
                messages = listOf(ProtocolMessage(role = "user", content = "生成一条回复")),
                model = model,
            )).toList()
            assertTrue(chunks.filterIsInstance<StreamChunk.Error>().isEmpty())
            assertEquals("完整正文", chunks.filterIsInstance<StreamChunk.TextDelta>().joinToString("") { it.content })
            assertEquals(listOf(CompletionReason.END_TURN), chunks.filterIsInstance<StreamChunk.Completed>().map { it.reason })
        } finally {
            client.close()
        }
    }

    private companion object {
        const val BASE_URL = "https://example.invalid/v1"
        const val MODEL = "test-model"
        val OPENAI_STREAM = """
            data: {"choices":[{"delta":{"content":"完整正文"},
            data: "finish_reason":"stop"}]}

            data: [DONE]
        """.trimIndent() + "\n\n"
    }
}
