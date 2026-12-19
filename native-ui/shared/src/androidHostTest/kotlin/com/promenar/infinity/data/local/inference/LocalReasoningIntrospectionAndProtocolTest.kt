package com.promenar.infinity.data.local.inference

import com.promenar.infinity.data.model.params.LocalReasoningTemplateKind
import com.promenar.infinity.data.model.params.ReasoningEffort
import com.promenar.infinity.data.remote.protocol.LocalProtocol
import com.promenar.infinity.data.remote.protocol.LocalStreamTagParser
import com.promenar.infinity.data.remote.protocol.PromptRequest
import com.promenar.infinity.data.remote.protocol.ProtocolMessage
import com.promenar.infinity.data.remote.protocol.ProtocolToolCall
import com.promenar.infinity.data.remote.protocol.StreamChunk
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.asFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir

class LocalReasoningIntrospectionAndProtocolTest {
    @TempDir lateinit var temp: File

    private fun writeGguf(file: File, key: String, value: String) {
        val name = key.encodeToByteArray()
        val bytes = value.encodeToByteArray()
        val header = ByteBuffer.allocate(44 + name.size + bytes.size).order(ByteOrder.LITTLE_ENDIAN)
            .put("GGUF".encodeToByteArray()).putInt(3).putLong(0).putLong(1)
            .putLong(name.size.toLong()).put(name).putInt(8).putLong(bytes.size.toLong()).put(bytes)
        file.writeBytes(header.array())
    }

    @Test
    fun `GGUF 只对聊天模板放宽 UTF8 字节上限`() {
        val template = "{% if enable_thinking %}<|think|>{% endif %}" + "测".repeat(30_000)
        val file = temp.resolve("alias.gguf")
        writeGguf(file, "tokenizer.chat_template", template)
        assertEquals(template, GgufParser.parse(file.path).chatTemplate)
        writeGguf(file, "general.name", template)
        assertThrows(IllegalArgumentException::class.java) { GgufParser.parse(file.path) }
        val maxTemplate = "x".repeat(262_144)
        writeGguf(file, "tokenizer.chat_template", maxTemplate)
        assertEquals(maxTemplate.length, GgufParser.parse(file.path).chatTemplate?.length)
        writeGguf(file, "tokenizer.chat_template", "x".repeat(262_145))
        assertThrows(IllegalArgumentException::class.java) { GgufParser.parse(file.path) }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun `已加载的改名模型从槽位传递模板 构造器可直接消费`() = runTest {
        val file = temp.resolve("alias.gguf")
        val template = "{% if enable_thinking | default(false) %}<|think|>{% endif %}"
        writeGguf(file, "tokenizer.chat_template", template)
        val prompts = mutableListOf<String>()
        val backend = object : InferenceBackend {
            override val backendType = BackendType.LLAMA_CPU
            override val isLoaded = true
            override suspend fun loadModel(path: String, config: LoadConfig) = Result.success(Unit)
            override fun generate(prompt: String, config: GenerateConfig): Flow<String> {
                prompts += prompt
                return flowOf("正文")
            }
            override suspend fun embed(text: String) = Result.success(floatArrayOf())
            override fun release() = Unit
        }
        val engine = LocalInferenceEngine(backend, backend, backend, StandardTestDispatcher(testScheduler))
        try {
            engine.loadModel(SlotType.MAIN, file.path).getOrThrow()
            val slot = engine.mainSlot.value
            assertEquals(template, slot.chatTemplate)
            assertEquals(LocalReasoningTemplateKind.GEMMA4_CHANNEL, slot.localReasoning?.templateKind)
            val model = LocalSessionModelBridge.activeLocalModelInfo(slot, localInferenceAvailable = true)
            assertEquals(slot.localReasoning, model?.localReasoning)
            val protocol = LocalProtocol(engine, file.name)
            val prompt = PromptRequest(listOf(ProtocolMessage("user", "继续")), file.name)
            protocol.sendPromptSync(prompt.copy(reasoningEffort = ReasoningEffort.HIGH))
            assertTrue(prompts.single().contains("<|turn>system\n<|think|>\n"))

            val malformed = temp.resolve("qwen4-renamed.gguf").also { it.writeText("损坏的头") }
            engine.loadModel(SlotType.MAIN, malformed.path).getOrThrow()
            assertNull(engine.mainSlot.value.chatTemplate)
            assertEquals(LocalReasoningTemplateKind.THINK_TAG, engine.mainSlot.value.localReasoning?.templateKind)
        } finally {
            engine.release()
            advanceUntilIdle()
        }
    }

    @Test
    fun `自省区分开关默认态固定思考和普通模板`() {
        fun detect(template: String? = null, arch: String = "", name: String = "") =
            LocalChatTemplateReasoningDetector.detect(template, arch, name)
        val gemma = detect("{%- if enable_thinking | default(false) -%}<|think|>{%- endif -%}", "gemma4")
        assertEquals(LocalReasoningTemplateKind.GEMMA4_CHANNEL, gemma.templateKind)
        assertTrue(gemma.support!!.canDisable)
        assertFalse(gemma.thinksByDefault)
        val qwen3 = detect("{%- if enable_thinking is not defined -%}{% set enable_thinking = true %}{%- endif -%}{{ '<think>' }}", "qwen3")
        assertEquals(LocalReasoningTemplateKind.THINK_TAG, qwen3.templateKind)
        assertTrue(qwen3.thinksByDefault)
        val qwen4 = detect("{% if enable_thinking %}{{ '<think>' }}{% endif %}", "qwen4")
        assertFalse(qwen4.thinksByDefault)
        assertTrue(detect("{{ enable_thinking | default ( true ) }}<think>", "qwen4").thinksByDefault)
        assertTrue(detect("{{ true if enable_thinking is not defined else enable_thinking }}<think>").thinksByDefault)
        val fixed = detect("{% if add_generation_prompt %}{{ '<think>\\n' }}{% endif %}", name = "deepseek-r1")
        assertNull(fixed.support)
        assertTrue(fixed.thinksByDefault)
        assertTrue(detect(name = "qwq").thinksByDefault)
        assertFalse(detect("{{ user }}", "llama", "llama-3").thinksByDefault)
        assertNull(detect(null, "qwen4", "qwen4-30b-instruct").support)
        assertEquals(LocalReasoningTemplateKind.GEMMA4_CHANNEL, detect(arch = "gemma4").templateKind)
    }

    @Test
    fun `Qwen3_5 显式启用思考的模板默认关闭`() {
        val template = """
            {%- if add_generation_prompt -%}
                {{ '<|im_start|>assistant\n' }}
                {%- if enable_thinking is defined and enable_thinking is true -%}
                    {{ '<think>\n' }}
                {%- endif -%}
            {%- endif -%}
        """.trimIndent()
        val profile = LocalChatTemplateReasoningDetector.detect(template, "qwen3_5", "Qwen3.5")
        assertEquals(LocalReasoningTemplateKind.THINK_TAG, profile.templateKind)
        assertFalse(profile.thinksByDefault)
        val support = requireNotNull(profile.support)
        assertTrue(support.canDisable)
        assertEquals(ReasoningEffort.NONE, support.defaultEffort)
    }

    @Test
    fun `Gemma 使用系统思考开关并把分片思考单独返回`() = runTest {
        val seen = mutableListOf<String>()
        val protocol = protocol("renamed", seen, "<|channel>thought\n先分析<channel|>\n正文", "gemma4")
        val request = PromptRequest(listOf(ProtocolMessage("user", "继续")), "renamed", reasoningEffort = ReasoningEffort.HIGH)
        val chunks = protocol.sendPrompt(request).toList()
        assertTrue(seen.single().startsWith("<bos><|turn>system\n<|think|>\n"))
        assertEquals("先分析", chunks.filterIsInstance<StreamChunk.Thinking>().joinToString("") { it.content })
        assertEquals("正文", chunks.filterIsInstance<StreamChunk.TextDelta>().joinToString("") { it.content })
        protocol.sendPromptSync(request.copy(reasoningEffort = ReasoningEffort.NONE))
        assertFalse("<|think|>" in seen.last())
        assertTrue(seen.last().endsWith("<|turn>model\n<|channel>thought\n<channel|>"))
        protocol.sendPromptSync(request.copy(messages = listOf(ProtocolMessage("system", "<|think|>\n指令"))))
        assertEquals(1, Regex(Regex.escape("<|think|>")).findAll(seen.last()).count())
    }

    @Test
    fun `Qwen 关闭时补空头 历史剥离普通思考并保留工具轮`() = runTest {
        val seen = mutableListOf<String>()
        val protocol = protocol("qwen4-30b", seen, "正文", "qwen4")
        val messages = listOf(
            ProtocolMessage("assistant", "<think>普通思考</think>答复<|channel>thought另一段<channel|>", reasoning = "历史字段"),
            ProtocolMessage("assistant", "<think>工具推理</think>调用", toolCalls = listOf(ProtocolToolCall("1", "lookup", "{}"))),
            ProtocolMessage("assistant", "再次调用", reasoning = "工具思考字段", toolCalls = listOf(ProtocolToolCall("2", "lookup", "{}"))),
            ProtocolMessage("user", "继续"),
        )
        val request = PromptRequest(messages, "qwen4-30b", reasoningEffort = ReasoningEffort.NONE)
        assertEquals("正文", protocol.sendPromptSync(request).content)
        assertTrue(seen.single().endsWith("<|im_start|>assistant\n<think>\n</think>\n"))
        assertFalse("普通思考" in seen.single() || "历史字段" in seen.single() || "另一段" in seen.single())
        assertTrue("<think>工具推理</think>" in seen.single())
        assertTrue("<think>工具思考字段</think>" in seen.single())
        protocol.sendPromptSync(request.copy(reasoningEffort = ReasoningEffort.HIGH))
        assertTrue(seen.last().endsWith("<|im_start|>assistant\n"))
    }

    @Test
    fun `所有思考标签的每个字符边界均可切分`() {
        val tagged = "开头<think>甲</think>\n<|channel>thought乙<channel|>\n<|thought|>丙<|/thought|>\n结束"
        for (split in 0..tagged.length) {
            val parser = LocalStreamTagParser(allowToolCalls = true)
            val chunks = parser.feed(tagged.take(split)) + parser.feed(tagged.drop(split)) + parser.finish()
            assertEquals("甲乙丙", chunks.filterIsInstance<StreamChunk.Thinking>().joinToString("") { it.content }, "split=$split")
            assertEquals("开头结束", chunks.filterIsInstance<StreamChunk.TextDelta>().joinToString("") { it.content }, "split=$split")
        }
    }

    private fun protocol(name: String, prompts: MutableList<String>, output: String, arch: String): LocalProtocol =
        LocalProtocol(object : LocalProtocol.LocalInferenceEngineProtocolAdapter {
            override fun generate(prompt: String, config: GenerateConfig) =
                output.map(Char::toString).asFlow().also { prompts += prompt }
        }, name, localReasoning = LocalChatTemplateReasoningDetector.detect(null, arch, name))
}
