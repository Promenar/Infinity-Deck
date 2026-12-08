package com.promenar.infinity.data.story.orchestration

import com.promenar.infinity.data.model.TokenUsage
import com.promenar.infinity.data.generation.ApproximateTokenEstimator
import com.promenar.infinity.data.remote.protocol.ProtocolMessage
import com.promenar.infinity.data.remote.protocol.ProtocolToolCall
import com.promenar.infinity.data.remote.protocol.ProtocolUsage
import com.promenar.infinity.data.remote.protocol.ReasoningReplay
import com.promenar.infinity.data.story.context.estimateStoryTools
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

internal data class StoryGeneratedStep(
    val text: String,
    val thinking: String?,
    val modelId: String?,
    val tokensJson: String?,
)

internal class StoryStepGeneration(private val gateway: StoryLlmGateway, private val bridge: StoryToolBridge) {
    suspend fun generate(
        request: StoryLlmRequest,
        context: StoryToolContext?,
        pending: StoryToolBuffer,
        requireFresh: suspend () -> Unit,
        onStreaming: () -> Unit,
        onText: (String) -> Unit,
        onTools: () -> Unit,
    ): StoryGeneratedStep {
        val messages = request.messages.toMutableList()
        var modelId = request.modelId?.takeIf(String::isNotBlank)
        var input = 0L
        var output = 0L
        var total = 0L
        var hasUsage = false
        val configuredOutput = request.maxOutputTokens ?: request.samplingJson?.let { sampling ->
            Json.parseToJsonElement(sampling).jsonObject["maxTokens"]?.jsonPrimitive?.intOrNull?.takeIf { it > 0 }
        }
        val outputText = StringBuilder()
        for (round in 0..MAX_TOOL_ROUNDS) {
            currentCoroutineContext().ensureActive()
            onStreaming()
            val text = StringBuilder()
            val thinking = StringBuilder()
            val calls = linkedMapOf<String, ProtocolToolCall>()
            var replay: ReasoningReplay? = null
            var completed = false
            var usage: ProtocolUsage? = null
            val outbound = request.copy(modelId = modelId, messages = messages.toList(), beforeDispatch = requireFresh)
            val window = gateway.modelContextLength(modelId)?.takeIf { it > 0 }
            if (window != null) {
                val reservedOutput = configuredOutput ?: (window / 4).coerceIn(1, 4_096)
                val used = outbound.messages.sumOf { ApproximateTokenEstimator.estimate(it).toLong() } +
                    estimateStoryTools(outbound.tools) + reservedOutput
                if (used > window) throw StoryModelFailure("当前上下文已超过模型窗口，请先压缩前情")
            }
            requireFresh()
            gateway.stream(outbound).collect { event ->
                currentCoroutineContext().ensureActive()
                check(!completed) { "剧场模型返回了重复终态" }
                when (event) {
                    is StoryLlmEvent.ModelResolved -> {
                        check(modelId == null || modelId == event.modelId) { "步骤生成期间的模型身份已变化" }
                        modelId = event.modelId
                    }
                    is StoryLlmEvent.TextDelta -> {
                        check(outputText.length + event.text.length <= MAX_STEP_CHARS) { "剧场发言过长" }
                        text.append(event.text)
                        outputText.append(event.text)
                        onText(outputText.toString())
                    }
                    is StoryLlmEvent.ThinkingDelta -> thinking.append(event.text.take((MAX_STEP_CHARS - thinking.length).coerceAtLeast(0)))
                    is StoryLlmEvent.Tokens -> usage = event.usage
                    is StoryLlmEvent.ReasoningState -> replay = event.state
                    is StoryLlmEvent.ToolCall -> {
                        val call = event.call
                        check(call.id.isNotBlank() && call.id.length <= 256 && call.arguments.length <= STORY_MAX_TOOL_ARGUMENTS &&
                            calls.size < STORY_MAX_TOOLS_PER_ROUND && call.id !in calls) { "剧场工具调用超限或标识无效" }
                        calls[call.id] = call
                    }
                    is StoryLlmEvent.Error -> throw StoryModelFailure(event.message)
                    StoryLlmEvent.Completed -> completed = true
                }
            }
            check(completed) { "剧场模型流缺少完成事件" }
            usage?.let {
                hasUsage = true
                input += it.input
                output += it.output
                total += it.total
            }
            val reasoning = thinking.toString().takeIf(String::isNotBlank)
            if (calls.isEmpty()) {
                val tokens = if (hasUsage) Json.encodeToString(TokenUsage(
                    input.coerceIn(0, Int.MAX_VALUE.toLong()).toInt(),
                    output.coerceIn(0, Int.MAX_VALUE.toLong()).toInt(),
                    total.coerceIn(0, Int.MAX_VALUE.toLong()).toInt(),
                )) else null
                return StoryGeneratedStep(outputText.toString(), reasoning, modelId, tokens)
            }
            check(round < MAX_TOOL_ROUNDS) { "剧场工具轮次超限" }
            requireFresh()
            onTools()
            messages += ProtocolMessage("assistant", text.toString(), reasoning = reasoning,
                toolCalls = calls.values.toList(), reasoningReplay = replay)
            for (call in calls.values) {
                currentCoroutineContext().ensureActive()
                checkNotNull(context) { "当前剧场阶段未开放工具" }
                val result = bridge.execute(context, pending, call, "$round:${call.id}")
                messages += ProtocolMessage("tool", result.body, name = call.name, toolCallId = call.id)
            }
        }
        error("剧场工具轮次超限")
    }

    private companion object {
        const val MAX_TOOL_ROUNDS = 6
        const val MAX_STEP_CHARS = 64_000
    }
}
