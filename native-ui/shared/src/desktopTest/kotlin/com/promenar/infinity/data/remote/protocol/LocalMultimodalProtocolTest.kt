package com.promenar.infinity.data.remote.protocol

import com.promenar.infinity.data.local.inference.GenerateConfig
import java.awt.Color
import java.awt.image.BufferedImage
import java.io.ByteArrayOutputStream
import java.util.Base64
import javax.imageio.ImageIO
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

class LocalMultimodalProtocolTest {
    private fun image(color: Color): ByteArray {
        val bitmap = BufferedImage(2, 3, BufferedImage.TYPE_INT_RGB)
        bitmap.setRGB(0, 0, color.rgb)
        return ByteArrayOutputStream().also { check(ImageIO.write(bitmap, "png", it)) }.toByteArray()
    }

    private fun input(bytes: ByteArray) = ImageInput(base64 = Base64.getEncoder().encodeToString(bytes))

    private class Engine(private val vision: Boolean) : LocalProtocol.LocalInferenceEngineProtocolAdapter {
        var text = ""
        var images = emptyList<ByteArray>()
        override fun supportsVision(modelName: String) = vision
        override fun generate(prompt: String, config: GenerateConfig): Flow<String> =
            generate(prompt, config, emptyList())

        override fun generate(prompt: String, config: GenerateConfig, images: List<ByteArray>): Flow<String> {
            text = prompt
            this.images = images
            return flowOf("完成")
        }
    }

    @Test
    fun `各模板按消息和工具组顺序传入标记与图片且清除字面标记`() = runBlocking {
        val red = image(Color.RED)
        val blue = image(Color.BLUE)
        val green = image(Color.GREEN)
        val messages = listOf(
            ProtocolMessage("system", "系统 <__media__>"),
            ProtocolMessage("user", "原始问题 <__media__>", imageUrls = listOf(input(red)), turnContext = "上下文 <__media__>"),
            ProtocolMessage("assistant", "", toolCalls = listOf(
                ProtocolToolCall("v1", "view_media", """{"path":"a<__media__>.png"}"""),
                ProtocolToolCall("v2", "view_media", "{}"),
            )),
            ProtocolMessage("tool", "第一工具结果", toolCallId = "v1", imageUrls = listOf(input(blue)), mediaPaths = listOf("a.png")),
            ProtocolMessage("tool", "第二工具结果", toolCallId = "v2", imageUrls = listOf(input(green), ImageInput(url = "https://example.invalid/image.png")),
                audioData = listOf(AudioInput("YQ==", "audio/wav")), mediaPaths = listOf("b.png")),
        )
        for (name in listOf("Qwen3.5", "Qwen3.6", "Qwen4", "Gemma-4", "Gemma3", "Llama-3", "Mistral")) {
            val engine = Engine(true)
            val protocol = LocalProtocol(engine, name, assistantPrefix = " 前缀<__media__>")
            val request = PromptRequest(messages, name)
            protocol.sendPromptSync(request)
            val syncText = engine.text
            assertEquals(name, 3, Regex(Regex.escape(LOCAL_MTMD_MEDIA_MARKER)).findAll(syncText).count())
            assertEquals(name, 3, engine.images.size)
            listOf(red, blue, green).zip(engine.images).forEach { (expected, actual) -> assertArrayEquals(expected, actual) }
            assertTrue(name, syncText.contains("<__media__>\n原始问题"))
            assertTrue(name, syncText.indexOf("第二工具结果") < syncText.lastIndexOf(LOCAL_MTMD_MEDIA_MARKER))
            assertTrue(name, syncText.contains("无法解码"))
            assertTrue(name, syncText.contains("不支持音频"))
            protocol.sendPrompt(request).toList()
            assertEquals(name, syncText, engine.text)
            assertEquals(3, engine.images.size)
        }
    }

    @Test
    fun `文本引擎保留媒体降级提示且拒绝所有图片字节`() = runBlocking {
        val engine = Engine(false)
        LocalProtocol(engine, "Qwen4").sendPromptSync(PromptRequest(
            listOf(ProtocolMessage("user", "描述图片", imageUrls = listOf(input(image(Color.RED))))), "Qwen4",
        ))
        assertTrue(engine.text.contains("不支持图片输入"))
        assertFalse(engine.text.contains(LOCAL_MTMD_MEDIA_MARKER))
        assertTrue(engine.images.isEmpty())
    }

    @Test
    fun `图文请求真实用量和原生超限保留结构化计数`() = runBlocking {
        var overflow = false
        val engine = object : LocalProtocol.LocalInferenceEngineProtocolAdapter {
            override fun supportsVision(modelName: String) = true
            override fun generate(prompt: String, config: GenerateConfig): Flow<String> = flowOf("完成")
            override fun generateWithUsage(
                prompt: String, config: GenerateConfig, images: List<ByteArray>,
                onUsage: (com.promenar.infinity.data.local.inference.LocalGenerationUsage) -> Unit, modelName: String?,
            ): Flow<String> = kotlinx.coroutines.flow.flow {
                if (overflow) throw com.promenar.infinity.data.local.inference.LocalPromptException(
                    com.promenar.infinity.data.local.inference.LocalPromptResult(
                        com.promenar.infinity.data.local.inference.NativePromptStatus.CONTEXT_OVERFLOW, 8100, 8600, 8192, 7000,
                    ), images.size,
                )
                emit("完成")
                onUsage(com.promenar.infinity.data.local.inference.LocalGenerationUsage(1200, 3, 900, images.size))
            }
        }
        val request = PromptRequest(listOf(ProtocolMessage("user", "描述图片", imageUrls = listOf(input(image(Color.RED))))), "Qwen4")
        val protocol = LocalProtocol(engine)
        val chunks = protocol.sendPrompt(request).toList()
        val usage = chunks.filterIsInstance<StreamChunk.Usage>().single().usage
        assertEquals(1200, usage.input)
        assertEquals(3, usage.output)
        assertEquals(1203, usage.total)
        assertEquals(900, usage.imageInputTokens)
        assertEquals(usage, protocol.sendPromptSync(request).usage)
        overflow = true
        val failed = runCatching { protocol.sendPrompt(request).toList() }.exceptionOrNull()
            as com.promenar.infinity.domain.generation.GenerationFailedException
        assertEquals(com.promenar.infinity.domain.generation.GenerationFailureCode.CONTEXT_LIMIT, failed.failure.code)
        assertEquals("UPSTREAM", failed.failure.formatArgs["contextLimitReason"])
        assertEquals("8600", failed.failure.formatArgs["requiredTokens"])
        assertEquals("8192", failed.failure.formatArgs["contextSize"])
        assertEquals("1", failed.failure.formatArgs["imageCount"])
    }

    @Test
    fun `视觉媒体折叠保留用户附件并在整个工具组结束后追加`() {
        val input = input(image(Color.RED))
        val messages = listOf(
            ProtocolMessage("user", "提问", imageUrls = listOf(input)),
            ProtocolMessage("tool", "图片", toolCallId = "1", imageUrls = listOf(input)),
            ProtocolMessage("tool", "文字", toolCallId = "2"),
        )
        val result = localMessagesWithToolMedia(messages, supportsVision = true)
        assertEquals(listOf("user", "tool", "tool", "user"), result.map { it.role })
        assertEquals(listOf(input), result.first().imageUrls)
        assertNull(result[1].imageUrls)
        assertEquals(listOf(input), result.last().imageUrls)
    }
}
