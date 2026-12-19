package com.promenar.infinity.voice.llm

import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.jupiter.api.Test

class VoiceLlmLiteDesktopContractTest {

    @Test
    fun `桌面端 JVM 共享源集离线完成配置组装、SSE 思维链剥离与端侧模板构造`() = runTest {
        val store = VoiceByokStore(InMemoryVoiceKeyValuePort(), InMemoryVoiceSecretPort())
        store.selectPreset(VoiceByokPreset.DEEPSEEK, enabled = true)
        store.saveApiKey("sk-desktop-offline-key-123456")

        val target = requireNotNull(store.resolveActiveTarget())
        val ssePayload = buildString {
            append("data: {\"choices\":[{\"delta\":{\"content\":\"<think>桌面端思考</think>整理完成\"}}]}\n\n")
            append("data: {\"choices\":[{\"delta\":{},\"finish_reason\":\"stop\"}]}\n\n")
            append("data: [DONE]\n\n")
        }
        val mockHttp = OkHttpClient.Builder()
            .addInterceptor(
                Interceptor { chain ->
                    Response.Builder()
                        .request(chain.request())
                        .protocol(Protocol.HTTP_1_1)
                        .code(200)
                        .message("OK")
                        .header("Content-Type", "text/event-stream; charset=utf-8")
                        .body(ssePayload.toResponseBody("text/event-stream; charset=utf-8".toMediaType()))
                        .build()
                },
            )
            .build()

        val client = VoiceTextClients.create(target, httpClient = mockHttp)
        val result = client.completeText(VoiceTextRequest("整理", "会议记录"))
        assertThat(result).isEqualTo("整理完成")

        val localPrompt = LocalTextPromptFormatter.format(
            systemInstruction = "校对转写",
            userPrompt = "原始段落",
            modelName = "gemma-4-26b-a4b",
            enableThinking = false,
        )
        assertThat(localPrompt).endsWith("<|turn>model\n<|channel>thought\n<channel|>")
    }
}
