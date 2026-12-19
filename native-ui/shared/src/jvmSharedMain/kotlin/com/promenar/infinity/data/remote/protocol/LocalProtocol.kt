package com.promenar.infinity.data.remote.protocol

import com.promenar.infinity.data.local.inference.GenerateConfig
import com.promenar.infinity.data.local.inference.LocalChatTemplateReasoningDetector
import com.promenar.infinity.data.local.inference.LocalGenerationUsage
import com.promenar.infinity.data.local.inference.LocalPromptException
import com.promenar.infinity.data.local.inference.LocalInferenceEngine
import com.promenar.infinity.domain.generation.GenerationFailedException
import com.promenar.infinity.data.local.inference.LocalMultimodalImageCodec
import com.promenar.infinity.data.local.inference.decodeImageInputBytes
import com.promenar.infinity.data.model.params.LocalReasoningProfile
import com.promenar.infinity.data.model.params.LocalReasoningTemplateKind
import com.promenar.infinity.data.model.params.ModelReasoningConfig
import com.promenar.infinity.data.model.params.ReasoningEffort
import com.promenar.infinity.domain.generation.CompletionReason
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonObject

const val LOCAL_MTMD_MEDIA_MARKER = "<__media__>"

class LocalProtocol(
    private val engine: LocalInferenceEngineProtocolAdapter,
    private val modelName: String = "",
    private val assistantPrefix: String = "",
    private val localReasoning: LocalReasoningProfile? = null,
    private val modelReasoningConfig: ModelReasoningConfig? = null,
) : LlmProtocol {

    constructor(
        engine: LocalInferenceEngine,
        modelName: String = "",
        assistantPrefix: String = "",
        localReasoning: LocalReasoningProfile? = null,
        modelReasoningConfig: ModelReasoningConfig? = null,
    ) : this(EngineProtocolAdapter(engine), modelName, assistantPrefix, localReasoning, modelReasoningConfig)

    interface LocalInferenceEngineProtocolAdapter {
        suspend fun prepareModel(modelName: String) = Unit
        fun generate(prompt: String, config: GenerateConfig): Flow<String>
        fun supportsVision(modelName: String): Boolean = false
        fun generate(prompt: String, config: GenerateConfig, images: List<ByteArray>): Flow<String> =
            generate(prompt, config)
        fun generateWithUsage(
            prompt: String, config: GenerateConfig, images: List<ByteArray>,
            onUsage: (LocalGenerationUsage) -> Unit,
            modelName: String? = null,
        ): Flow<String> = generate(prompt, config, images)
    }

    private class EngineProtocolAdapter(
        private val engine: LocalInferenceEngine,
    ) : LocalInferenceEngineProtocolAdapter {
        override suspend fun prepareModel(modelName: String) {
            engine.ensureMainModelLoadedByName(modelName).getOrThrow()
        }

        override fun generate(prompt: String, config: GenerateConfig): Flow<String> =
            engine.generate(prompt, config)

        override fun supportsVision(modelName: String): Boolean =
            engine.mainSlot.value.let {
                it.isLoaded && it.supportsVision &&
                    (modelName.isBlank() || it.modelName.equals(modelName.substringAfter("::").trim(), ignoreCase = true))
            }

        override fun generate(prompt: String, config: GenerateConfig, images: List<ByteArray>): Flow<String> =
            engine.generate(prompt, config, images)

        override fun generateWithUsage(
            prompt: String, config: GenerateConfig, images: List<ByteArray>,
            onUsage: (LocalGenerationUsage) -> Unit,
            modelName: String?,
        ): Flow<String> = engine.generateWithUsage(prompt, config, images, onUsage, modelName)

        fun reasoningFor(model: String): LocalReasoningProfile? = engine.mainSlot.value
            .takeIf { it.isLoaded && (model.isBlank() || it.modelName.equals(model.substringAfter("::"), ignoreCase = true)) }
            ?.localReasoning
    }

    override val protocolType: ProtocolType = ProtocolType.Local

    private suspend fun formatPrompt(rawRequest: PromptRequest): LocalPrompt {
        val model = modelName.ifBlank { rawRequest.model }
        val detected = rawRequest.localReasoning ?: localReasoning ?: (engine as? EngineProtocolAdapter)?.reasoningFor(model)
        val adapted = rawRequest.adaptedTo(
            ProtocolType.Local, model, modelReasoningConfig = modelReasoningConfig, localReasoning = detected,
        )
        val request = adapted.request
        val activeTools = request.tools?.canonicalizedForRequest()
            ?.takeIf { request.toolChoice != ProtocolToolChoice.NONE && it.isNotEmpty() }
        val gemma4 = detected?.templateKind == LocalReasoningTemplateKind.GEMMA4_CHANNEL ||
            model.contains("gemma-4", ignoreCase = true) || model.contains("gemma4", ignoreCase = true)
        val detectedKind = detected?.templateKind ?: LocalChatTemplateReasoningDetector.detect(null, modelName = model).templateKind
        val template = if (gemma4) null else detectTemplate(model, detectedKind)
        val thinkingKind = when {
            gemma4 -> LocalReasoningTemplateKind.GEMMA4_CHANNEL
            detectedKind == LocalReasoningTemplateKind.THINK_TAG ||
                (template is ChatMLTemplate && adapted.reasoning != null) -> LocalReasoningTemplateKind.THINK_TAG
            else -> LocalReasoningTemplateKind.NONE
        }
        val thinkingEnabled = when {
            adapted.reasoningDisabled -> false
            adapted.effort != null -> adapted.effort != ReasoningEffort.NONE
            adapted.reasoning != null -> adapted.thinksByDefault
            else -> null
        }
        val supportsVision = engine.supportsVision(model)
        val imageBytes = mutableListOf<ByteArray>()
        // 临时占位符在模板完成后才转换为 mtmd 标记，避免正文、工具参数或前缀中的字面标记混入。
        val markerPrefix = "__mtmd_${UUID.randomUUID()}_"
        val messages = localMessagesWithToolMedia(request.messages, supportsVision).map { message ->
            val prepared = message.withLocalReasoningHistory(thinkingKind)
            if (!supportsVision || prepared.imageUrls.isNullOrEmpty()) prepared
            else {
                val decodedList = withContext(Dispatchers.IO) {
                    prepared.imageUrls.map { image ->
                        decodeImageInputBytes(image)?.let {
                            LocalMultimodalImageCodec.normalizeForMtmd(it, image.mimeType)
                        }
                    }
                }
                val placeholders = StringBuilder()
                var failed = 0
                for (bytes in decodedList) {
                    if (bytes == null) {
                        failed++
                    } else {
                        placeholders.append(markerPrefix).append(imageBytes.size).append("__\n")
                        imageBytes += bytes
                    }
                }
                val content = placeholders.append(prepared.content).apply {
                    if (failed > 0) append("\n（有 ").append(failed).append(" 张图片无法解码，未发送图片数据。）")
                }.toString()
                prepared.copy(content = content)
            }
        }
        val prompt = if (template == null) {
            formatGemma4(messages, activeTools, thinkingEnabled ?: adapted.thinksByDefault)
        } else {
            val text = if (template is MistralTemplate && supportsVision && messages.any { !it.imageUrls.isNullOrEmpty() }) {
                template.formatMultimodal(messages, activeTools)
            } else template.format(messages, activeTools)
            if (thinkingKind == LocalReasoningTemplateKind.THINK_TAG && template is ChatMLTemplate && thinkingEnabled == false) {
                text + "<think>\n</think>\n"
            } else text
        }
        val images = mutableListOf<ByteArray>()
        val text = (prompt + assistantPrefix).replace(LOCAL_MTMD_MEDIA_MARKER, "&lt;__media__&gt;")
        val markedPrompt = Regex(Regex.escape(markerPrefix) + "(\\d+)__").replace(text) { match ->
            images += imageBytes[match.groupValues[1].toInt()]
            LOCAL_MTMD_MEDIA_MARKER
        }
        check(images.size == imageBytes.size) { "本地聊天模板丢失了图片标记" }
        return LocalPrompt(markedPrompt, ProtocolParamAdapter.buildGenerateConfig(request), activeTools != null, images, model)
    }

    private data class LocalPrompt(
        val text: String,
        val config: GenerateConfig,
        val allowToolCalls: Boolean,
        val images: List<ByteArray>,
        val modelName: String,
    )

    private suspend fun generateWithUsage(
        prompt: LocalPrompt, consume: suspend (String) -> Unit,
    ): ProtocolUsage? {
        var usage: LocalGenerationUsage? = null
        try {
            engine.generateWithUsage(prompt.text, prompt.config, prompt.images, { usage = it }, prompt.modelName)
                .collect { consume(it) }
        } catch (error: LocalPromptException) {
            val failure = ProtocolContextLimit.localFailure(error)
            if (failure != null) throw GenerationFailedException(failure)
            throw error
        }
        return usage?.let { ProtocolUsage(input = it.promptTokens, output = it.completionTokens,
            total = it.promptTokens + it.completionTokens, inputReported = true,
            imageInputTokens = it.imageTokens, imageInputCount = it.imageCount) }
    }

    override suspend fun sendPrompt(request: PromptRequest): Flow<StreamChunk> = flow {
        engine.prepareModel(modelName.ifBlank { request.model })
        val prompt = formatPrompt(request)
        val parser = LocalStreamTagParser(allowToolCalls = prompt.allowToolCalls)

        val usage = generateWithUsage(prompt) { tokenText ->
            parser.feed(tokenText).forEach { emit(it) }
        }
        parser.finish().forEach { emit(it) }
        usage?.let { emit(StreamChunk.Usage(it)) }

        val toolIds = parser.completedToolCallIds
        if (toolIds.isNotEmpty()) {
            emit(StreamChunk.Completed(CompletionReason.TOOL_CALLS, toolIds))
        } else {
            emit(StreamChunk.Completed(CompletionReason.END_TURN))
        }
    }

    override suspend fun sendPromptSync(request: PromptRequest): PromptResponse {
        engine.prepareModel(modelName.ifBlank { request.model })
        val prompt = formatPrompt(request)
        val parser = LocalStreamTagParser(allowToolCalls = prompt.allowToolCalls)
        val content = StringBuilder()
        val reasoning = StringBuilder()
        val calls = mutableListOf<ProtocolToolCall>()

        fun consume(chunk: StreamChunk) {
            when (chunk) {
                is StreamChunk.TextDelta -> content.append(chunk.content)
                is StreamChunk.Thinking -> reasoning.append(chunk.content)
                is StreamChunk.ToolCallDelta -> calls += ProtocolToolCall(chunk.id, chunk.name, chunk.arguments)
                else -> Unit
            }
        }

        val usage = generateWithUsage(prompt) { tokenText ->
            parser.feed(tokenText).forEach(::consume)
        }
        parser.finish().forEach(::consume)

        return PromptResponse(
            content = content.toString(),
            reasoning = reasoning.toString().takeIf { it.isNotEmpty() },
            toolCalls = calls.takeIf { it.isNotEmpty() },
            usage = usage,
        )
    }

    override suspend fun listModels(): List<String> {
        return listOf(modelName.ifEmpty { "Local Model" })
    }

    override fun cancel() {
        // Kotlin Flow cancellation handles this automatically
    }

    private fun detectTemplate(name: String, kind: LocalReasoningTemplateKind?): PromptTemplate {
        val lower = name.lowercase()
        return when {
            kind == LocalReasoningTemplateKind.THINK_TAG -> ChatMLTemplate()
            "llama-3" in lower || "llama3" in lower -> Llama3Template()
            "qwen" in lower -> ChatMLTemplate()
            "mistral" in lower -> MistralTemplate()
            "gemma" in lower -> GemmaTemplate()
            else -> ChatMLTemplate()
        }
    }
}

private const val THINK_OPEN = "<think>"
private const val THINK_CLOSE = "</think>"
private const val GEMMA_THINK_OPEN = "<|channel>thought"
private const val GEMMA_THINK_CLOSE = "<channel|>"
private const val GEMMA_THINK_SWITCH = "<|think|>"
private val thoughtTags = mapOf(
    THINK_OPEN to THINK_CLOSE,
    GEMMA_THINK_OPEN to GEMMA_THINK_CLOSE,
    "<|thought|>" to "<|/thought|>",
)

private fun ProtocolMessage.withLocalReasoningHistory(kind: LocalReasoningTemplateKind): ProtocolMessage {
    if (role != "assistant") return this
    val hasThinkBlock = thoughtTags.keys.any { it in content }
    if (toolCalls.isNullOrEmpty()) {
        if (!hasThinkBlock) return this
        val parser = LocalStreamTagParser(allowToolCalls = false)
        val text = (parser.feed(content) + parser.finish())
            .filterIsInstance<StreamChunk.TextDelta>().joinToString("") { it.content }
        return copy(content = text, reasoning = null)
    }
    val priorThought = reasoning?.takeIf { it.isNotBlank() && !hasThinkBlock } ?: return this
    return when (kind) {
        LocalReasoningTemplateKind.GEMMA4_CHANNEL -> copy(content = "$GEMMA_THINK_OPEN\n$priorThought\n$GEMMA_THINK_CLOSE$content")
        LocalReasoningTemplateKind.THINK_TAG -> copy(content = "$THINK_OPEN$priorThought$THINK_CLOSE$content")
        LocalReasoningTemplateKind.NONE -> this
    }
}

private fun formatGemma4(
    messages: List<ProtocolMessage>,
    tools: List<ProtocolTool>?,
    thinkingEnabled: Boolean,
): String {
    val prepared = appendToolInstructionToMessages(messages, tools)
    val first = prepared.firstOrNull()?.takeIf { it.role == "system" || it.role == "developer" }
    return buildString {
        append("<bos>")
        if (first != null || thinkingEnabled) {
            append("<|turn>system\n")
            if (thinkingEnabled) append(GEMMA_THINK_SWITCH).append('\n')
            first?.let {
                val body = it.textWithTurnContext().trimStart()
                append(body.removePrefix(GEMMA_THINK_SWITCH).trimStart())
            }
            append("<turn|>\n")
        }
        for (msg in if (first != null) prepared.drop(1) else prepared) {
            val role = when (msg.role) {
                "assistant" -> "model"
                "tool" -> "user"
                else -> msg.role
            }
            val body = when (msg.role) {
                "assistant" -> msg.renderLocalAssistantBody()
                "tool" -> renderLocalToolResponseBody(msg)
                else -> msg.textWithTurnContext()
            }
            append("<|turn>").append(role).append('\n').append(body).append("<turn|>\n")
        }
        append("<|turn>model\n")
        if (!thinkingEnabled) append(GEMMA_THINK_OPEN).append('\n').append(GEMMA_THINK_CLOSE)
    }
}

/**
 * 流式标签状态机：实时识别端侧模型输出的思考块与
 * `<tool_call>...</tool_call>` 工具调用块，兼容任意 Token 拆分边界，遇到格式无效的 JSON 时降级为普通正文。
 */
internal class LocalStreamTagParser(
    private val allowToolCalls: Boolean,
) {
    private enum class Mode { TEXT, THINK, TOOL_CALL }

    private var mode = Mode.TEXT
    private var thinkClose = THINK_CLOSE
    private val openingTags = if (allowToolCalls) thoughtTags.keys.toList() + TAG_TOOL_OPEN else thoughtTags.keys.toList()
    private val pending = StringBuilder()
    private val toolBuffer = StringBuilder()
    private var toolIndex = 0
    private val emittedIds = mutableListOf<String>()
    private var trimLeadingNewline = false

    val completedToolCallIds: List<String> get() = emittedIds.toList()

    fun feed(delta: String): List<StreamChunk> {
        if (delta.isEmpty()) return emptyList()
        pending.append(delta)
        val out = mutableListOf<StreamChunk>()
        drain(final = false, out = out)
        return out
    }

    fun finish(): List<StreamChunk> {
        val out = mutableListOf<StreamChunk>()
        drain(final = true, out = out)
        return out
    }

    private fun drain(final: Boolean, out: MutableList<StreamChunk>) {
        while (pending.isNotEmpty()) {
            if (trimLeadingNewline) {
                trimLeadingNewline = false
                if (pending[0] == '\n') {
                    pending.deleteCharAt(0)
                    continue
                }
            }
            when (mode) {
                Mode.TEXT -> {
                    val hit = pending.findAnyOf(openingTags)
                    if (hit != null) {
                        val (idx, tag) = hit
                        if (idx > 0) {
                            out += StreamChunk.TextDelta(content = pending.substring(0, idx))
                        }
                        pending.delete(0, idx + tag.length)
                        if (tag == TAG_TOOL_OPEN) {
                            mode = Mode.TOOL_CALL
                            toolBuffer.clear()
                        } else {
                            mode = Mode.THINK
                            thinkClose = thoughtTags.getValue(tag)
                            trimLeadingNewline = tag == GEMMA_THINK_OPEN
                        }
                        continue
                    }
                    if (final) {
                        out += StreamChunk.TextDelta(content = pending.toString())
                        pending.clear()
                        return
                    }
                    val holdLen = longestSuffixMatchingTagPrefix(pending, openingTags)
                    val safeLen = pending.length - holdLen
                    if (safeLen > 0) {
                        out += StreamChunk.TextDelta(content = pending.substring(0, safeLen))
                        pending.delete(0, safeLen)
                    }
                    return
                }

                Mode.THINK -> {
                    val closeIdx = pending.indexOf(thinkClose)
                    if (closeIdx >= 0) {
                        if (closeIdx > 0) {
                            out += StreamChunk.Thinking(content = pending.substring(0, closeIdx))
                        }
                        pending.delete(0, closeIdx + thinkClose.length)
                        mode = Mode.TEXT
                        trimLeadingNewline = true
                        continue
                    }
                    if (final) {
                        out += StreamChunk.Thinking(content = pending.toString())
                        pending.clear()
                        return
                    }
                    val holdLen = longestSuffixMatchingTagPrefix(pending, listOf(thinkClose))
                    val safeLen = pending.length - holdLen
                    if (safeLen > 0) {
                        out += StreamChunk.Thinking(content = pending.substring(0, safeLen))
                        pending.delete(0, safeLen)
                    }
                    return
                }

                Mode.TOOL_CALL -> {
                    val closeIdx = pending.indexOf(TAG_TOOL_CLOSE)
                    if (closeIdx >= 0) {
                        toolBuffer.append(pending.substring(0, closeIdx))
                        pending.delete(0, closeIdx + TAG_TOOL_CLOSE.length)
                        val body = toolBuffer.toString()
                        toolBuffer.clear()
                        emitParsedToolCallOrText(body, out)
                        mode = Mode.TEXT
                        trimLeadingNewline = true
                        continue
                    }
                    if (final) {
                        toolBuffer.append(pending)
                        pending.clear()
                        val body = toolBuffer.toString()
                        toolBuffer.clear()
                        emitParsedToolCallOrText(body, out, unfinished = true)
                        mode = Mode.TEXT
                        return
                    }
                    val holdLen = longestSuffixMatchingTagPrefix(pending, listOf(TAG_TOOL_CLOSE))
                    val safeLen = pending.length - holdLen
                    if (safeLen > 0) {
                        toolBuffer.append(pending, 0, safeLen)
                        pending.delete(0, safeLen)
                    }
                    return
                }
            }
        }
    }

    private fun emitParsedToolCallOrText(
        rawBody: String,
        out: MutableList<StreamChunk>,
        unfinished: Boolean = false,
    ) {
        val parsed = parseLocalToolCallJson(rawBody)
        if (parsed != null) {
            val id = "local_call_${++toolIndex}"
            emittedIds += id
            out += StreamChunk.ToolCallDelta(
                id = id,
                name = parsed.first,
                arguments = parsed.second,
                index = toolIndex - 1,
            )
        } else {
            val fallbackText = if (unfinished) "$TAG_TOOL_OPEN$rawBody" else "$TAG_TOOL_OPEN$rawBody$TAG_TOOL_CLOSE"
            out += StreamChunk.TextDelta(content = fallbackText)
        }
    }

    private fun longestSuffixMatchingTagPrefix(text: CharSequence, tags: List<String>): Int {
        val maxCheck = minOf(text.length, tags.maxOf { it.length - 1 })
        for (len in maxCheck downTo 1) {
            val start = text.length - len
            if (tags.any { tag -> tag.length > len && regionMatches(text, start, tag, len) }) {
                return len
            }
        }
        return 0
    }

    private fun regionMatches(a: CharSequence, aStart: Int, b: String, len: Int): Boolean {
        for (i in 0 until len) {
            if (a[aStart + i] != b[i]) return false
        }
        return true
    }

    companion object {
        private const val TAG_TOOL_OPEN = "<tool_call>"
        private const val TAG_TOOL_CLOSE = "</tool_call>"

        internal fun parseLocalToolCallJson(raw: String): Pair<String, String>? {
            val trimmed = raw.trim()
            if (trimmed.isEmpty()) return null
            val root = runCatching { Json.parseToJsonElement(trimmed) as? JsonObject }.getOrNull() ?: return null
            val name = (root["name"] as? JsonPrimitive)?.takeIf { it.isString }?.content?.trim()
                ?.takeIf { it.isNotEmpty() } ?: return null
            val argsElement = root["arguments"]
            val argsJson = when (argsElement) {
                null -> "{}"
                is JsonObject -> argsElement.toString()
                is JsonPrimitive -> if (argsElement.isString) {
                    val inner = runCatching { Json.parseToJsonElement(argsElement.content) as? JsonObject }.getOrNull()
                        ?: return null
                    inner.toString()
                } else return null
                else -> return null
            }
            return name to argsJson
        }
    }
}

internal fun renderLocalToolsSystemInstruction(tools: List<ProtocolTool>): String {
    if (tools.isEmpty()) return ""
    val toolJsonLines = tools.joinToString("\n") { tool ->
        val paramsElement = runCatching { Json.parseToJsonElement(tool.function.parameters) }.getOrNull()
        buildJsonObject {
            put("type", "function")
            putJsonObject("function") {
                put("name", tool.function.name)
                put("description", tool.function.description)
                if (paramsElement != null) put("parameters", paramsElement)
            }
        }.toString()
    }
    return buildString {
        append("# Tools\n\n")
        append("You may call one or more functions to assist with the user query.\n")
        append("You are provided with function signatures within <tools></tools> XML tags:\n")
        append("<tools>\n")
        append(toolJsonLines)
        append("\n</tools>\n\n")
        append("For each function call, return a json object with function name and arguments within <tool_call></tool_call> XML tags:\n")
        append("<tool_call>\n")
        append("{\"name\": \"<function-name>\", \"arguments\": <args-json-object>}\n")
        append("</tool_call>")
    }
}

internal fun ProtocolMessage.renderLocalAssistantBody(): String {
    val calls = toolCalls.orEmpty()
    val base = textWithTurnContext()
    if (calls.isEmpty()) return base
    return buildString {
        if (base.isNotEmpty()) append(base)
        for (call in calls) {
            if (isNotEmpty()) append('\n')
            val args = runCatching { Json.parseToJsonElement(call.arguments) as? JsonObject }.getOrNull()
            val payload = buildJsonObject {
                put("name", call.name)
                put("arguments", args ?: buildJsonObject {})
            }.toString()
            append("<tool_call>\n").append(payload).append("\n</tool_call>")
        }
    }
}

internal fun renderLocalToolResponseBody(msg: ProtocolMessage): String =
    "<tool_response>\n${msg.textWithTurnContext()}\n</tool_response>"

private fun appendToolInstructionToMessages(
    messages: List<ProtocolMessage>,
    tools: List<ProtocolTool>?,
): List<ProtocolMessage> {
    if (tools.isNullOrEmpty()) return messages
    val instruction = renderLocalToolsSystemInstruction(tools)
    val firstSystem = messages.indexOfFirst { it.role == "system" }
    return if (firstSystem >= 0) {
        messages.mapIndexed { index, msg ->
            if (index == firstSystem) {
                val merged = if (msg.content.isBlank()) instruction else "${msg.content}\n\n$instruction"
                msg.copy(content = merged)
            } else msg
        }
    } else {
        listOf(ProtocolMessage(role = "system", content = instruction)) + messages
    }
}

sealed class PromptTemplate {
    abstract fun format(messages: List<ProtocolMessage>, tools: List<ProtocolTool>?): String
}

class ChatMLTemplate : PromptTemplate() {
    override fun format(messages: List<ProtocolMessage>, tools: List<ProtocolTool>?): String {
        val prepared = appendToolInstructionToMessages(messages, tools)
        val sb = StringBuilder()
        for (msg in prepared) {
            when (msg.role) {
                "assistant" -> sb.append("<|im_start|>assistant\n${msg.renderLocalAssistantBody()}<|im_end|>\n")
                "tool" -> sb.append("<|im_start|>user\n${renderLocalToolResponseBody(msg)}<|im_end|>\n")
                else -> sb.append("<|im_start|>${msg.role}\n${msg.textWithTurnContext()}<|im_end|>\n")
            }
        }
        sb.append("<|im_start|>assistant\n")
        return sb.toString()
    }
}

class Llama3Template : PromptTemplate() {
    override fun format(messages: List<ProtocolMessage>, tools: List<ProtocolTool>?): String {
        val prepared = appendToolInstructionToMessages(messages, tools)
        val sb = StringBuilder("<|begin_of_text|>")
        for (msg in prepared) {
            val role = if (msg.role == "tool") "user" else msg.role
            val body = when (msg.role) {
                "assistant" -> msg.renderLocalAssistantBody()
                "tool" -> renderLocalToolResponseBody(msg)
                else -> msg.textWithTurnContext()
            }
            sb.append("<|start_header_id|>$role<|end_header_id|>\n\n")
            sb.append("$body<|eot_id|>")
        }
        sb.append("<|start_header_id|>assistant<|end_header_id|>\n\n")
        return sb.toString()
    }
}

class MistralTemplate : PromptTemplate() {
    /** 多模态请求完整保留带图片的历史轮次及其关联工具结果。 */
    internal fun formatMultimodal(messages: List<ProtocolMessage>, tools: List<ProtocolTool>?): String = buildString {
        append("<s>")
        var inInstruction = false
        for (message in appendToolInstructionToMessages(messages, tools)) {
            if (message.role == "assistant") {
                if (inInstruction) append(" [/INST]")
                append(' ').append(message.renderLocalAssistantBody()).append("</s>")
                inInstruction = false
            } else {
                if (!inInstruction) append("[INST] ") else append("\n\n")
                val body = if (message.role == "tool") renderLocalToolResponseBody(message) else message.textWithTurnContext()
                append(body)
                inInstruction = true
            }
        }
        if (inInstruction) append(" [/INST]")
    }

    override fun format(messages: List<ProtocolMessage>, tools: List<ProtocolTool>?): String {
        val prepared = appendToolInstructionToMessages(messages, tools)
        val sb = StringBuilder("<s>")
        val systemMsg = prepared.find { it.role == "system" }
        val userMsgs = prepared.filter { it.role == "user" || it.role == "tool" }

        if (systemMsg != null) {
            sb.append("[INST] ${systemMsg.content}\n\n")
        } else {
            sb.append("[INST] ")
        }

        val lastUser = userMsgs.lastOrNull()
        if (lastUser != null) {
            val body = if (lastUser.role == "tool") renderLocalToolResponseBody(lastUser) else lastUser.textWithTurnContext()
            sb.append("$body [/INST]")
        }

        return sb.toString()
    }
}

class GemmaTemplate : PromptTemplate() {
    override fun format(messages: List<ProtocolMessage>, tools: List<ProtocolTool>?): String {
        val prepared = appendToolInstructionToMessages(messages, tools)
        val sb = StringBuilder("<bos>")
        for (msg in prepared) {
            val role = when (msg.role) {
                "assistant" -> "model"
                "tool" -> "user"
                else -> msg.role
            }
            val body = when (msg.role) {
                "assistant" -> msg.renderLocalAssistantBody()
                "tool" -> renderLocalToolResponseBody(msg)
                else -> msg.textWithTurnContext()
            }
            sb.append("<start_of_turn>$role\n$body<end_of_turn>\n")
        }
        sb.append("<start_of_turn>model\n")
        return sb.toString()
    }
}
