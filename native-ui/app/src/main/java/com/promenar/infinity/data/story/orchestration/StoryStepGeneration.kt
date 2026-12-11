package com.promenar.infinity.data.story.orchestration

import com.promenar.infinity.data.local.db.entity.MessageEntity
import com.promenar.infinity.data.model.TokenUsage
import com.promenar.infinity.data.generation.ApproximateTokenEstimator
import com.promenar.infinity.data.remote.protocol.ProtocolMessage
import com.promenar.infinity.data.remote.protocol.ProtocolToolCall
import com.promenar.infinity.data.remote.protocol.ProtocolUsage
import com.promenar.infinity.data.remote.protocol.ReasoningReplay
import com.promenar.infinity.data.story.context.estimateStoryTools
import com.promenar.infinity.domain.generation.GenerationFailureCode
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

internal const val STORY_HOST_REQUEST_LIMIT = 6
internal const val STORY_HOST_REPAIR_LIMIT = 2
internal const val STORY_SPEECH_REQUEST_LIMIT = 7

internal enum class StoryGenerationPolicy {
    SPEECH, HOST_PLANNING, HOST_SETTLEMENT, WORLD_SETTLEMENT;

    val boundedHost: Boolean get() = this != SPEECH
    val settlement: Boolean get() = this == HOST_SETTLEMENT || this == WORLD_SETTLEMENT

    companion object {
        fun forContext(context: StoryToolContext?): StoryGenerationPolicy = when {
            context?.worldSettlement != null -> WORLD_SETTLEMENT
            context?.hostStage == StoryHostStage.PLANNING -> HOST_PLANNING
            context?.hostStage == StoryHostStage.SETTLEMENT -> HOST_SETTLEMENT
            else -> SPEECH
        }
    }
}

internal data class StoryGeneratedStep(
    val text: String,
    val thinking: String?,
    val modelId: String?,
    val tokensJson: String?,
    val hostEnd: StoryHostEnd? = null,
)

internal class StoryStepGeneration(
    private val gateway: StoryLlmGateway,
    private val bridge: StoryToolBridge,
    private val retryDelay: suspend (Long) -> Unit = { delay(it) },
) {
    suspend fun generate(
        request: StoryLlmRequest,
        context: StoryToolContext?,
        pending: StoryToolBuffer,
        requireFresh: suspend () -> Unit,
        onStreaming: () -> Unit,
        onText: (String) -> Unit,
        onTools: () -> Unit,
        speechSpeakerName: String?,
        publicGuard: StoryWorldSettlement? = null,
        stageTrace: StoryHostTrace,
        publicPlanningInputs: List<MessageEntity> = emptyList(),
        onRetry: (attempt: Int, maxAttempts: Int, failureCode: String) -> Unit = { _, _, _ -> },
    ): StoryGeneratedStep {
        val policy = StoryGenerationPolicy.forContext(context)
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
        // 保留原始输出供防泄露检查。续轮只在完整正文边界识别新一段发言的前缀。
        val speech = speechSpeakerName?.let { StringBuilder() }
        var repairs = 0
        var repairPending = false
        var noProgress = 0
        var retryingEmptySpeech = false
        var retriedMissingSettlementTool = false
        var publicInteractionRepairRound: Int? = null
        var blockedSettlement = false
        var acceptedWorldEffects = false
        var transportRetries = 0
        var toolEffectsPossible = false
        val requestLimit = if (policy.boundedHost) STORY_HOST_REQUEST_LIMIT else STORY_SPEECH_REQUEST_LIMIT
        val readQueries = mutableSetOf<Pair<String, JsonElement>>()
        val settlementToolNames = if (policy == StoryGenerationPolicy.WORLD_SETTLEMENT) {
            "已开放的状态工具（state_define、state_update 或 state_remove），必要时调用 set_actor_presence"
        } else "submit_host_settlement，或在无需旁白提示时在同一个响应中调用所需的单项结算工具"
        val settlementCorrection = "本次结算纠偏严禁输出正文，必须直接调用$settlementToolNames。"

        fun canRepair(round: Int) = round < requestLimit && repairs < STORY_HOST_REPAIR_LIMIT

        suspend fun rejectSettlementEcho(round: Int, calls: Collection<ProtocolToolCall>) {
            if (!canRepair(round)) throw StoryPrivateEchoBlocked("主持人未生成可公开的结算动作")
            requireFresh()
            blockedSettlement = true
            repairPending = true
            // 只回传固定回执与协议占位调用，避免把被拦截的参数、正文、思考或调用标识再次送出。
            val approvedNames = request.tools.map { it.function.name }
            val safeName = calls.firstOrNull { it.name in approvedNames }?.name ?: approvedNames.first()
            val safeCall = ProtocolToolCall("settlement-rejected-$round", safeName, "{}")
            val receipt = bridge.privateSettlementRejection(settlementCorrection)
            messages += ProtocolMessage("assistant", "", toolCalls = listOf(safeCall))
            messages += ProtocolMessage("tool", receipt.body, name = safeName, toolCallId = safeCall.id)
        }

        fun finish(reasoning: String?, end: StoryHostEnd? = null): StoryGeneratedStep {
            val tokens = if (hasUsage) Json.encodeToString(TokenUsage(
                input.coerceIn(0, Int.MAX_VALUE.toLong()).toInt(),
                output.coerceIn(0, Int.MAX_VALUE.toLong()).toInt(),
                total.coerceIn(0, Int.MAX_VALUE.toLong()).toInt(),
            )) else null
            return if (end == null) StoryGeneratedStep((speech ?: outputText).toString(), reasoning, modelId, tokens)
            else StoryGeneratedStep("", null, modelId, tokens, end)
        }
        for (round in 1..requestLimit + 1) {
            currentCoroutineContext().ensureActive()
            val text = StringBuilder()
            val startsSpeech = speech != null && canStartNewStorySpeech(speech)
            fun roundSpeech(streaming: Boolean): String {
                val draft = text.toString()
                return if (startsSpeech) stripStorySpeechPrefixes(draft, speechSpeakerName, streaming) else draft
            }
            val thinking = StringBuilder()
            val calls = linkedMapOf<String, ProtocolToolCall>()
            var replay: ReasoningReplay? = null
            var completed = false
            var usage: ProtocolUsage? = null
            val closingSpeech = retryingEmptySpeech ||
                (policy == StoryGenerationPolicy.SPEECH && request.tools.isNotEmpty() &&
                    (round == requestLimit || noProgress >= MAX_NO_PROGRESS))
            val outboundMessages = if (closingSpeech) messages.mapIndexed { index, message ->
                if (index == 0 && message.role == "system") {
                    val instruction = if (retryingEmptySpeech) {
                        "上一轮未输出有效发言正文。请直接输出本次发言正文，不要留空，也不要只输出频道标签、署名或状态卡。"
                    } else "工具阶段已结束，请直接输出当前发言正文。"
                    message.copy(content = message.content + "\n" + instruction)
                } else message
            } else messages.toList()
            val outbound = request.copy(modelId = modelId, messages = outboundMessages,
                tools = if (closingSpeech) emptyList() else request.tools, beforeDispatch = requireFresh)
            val window = gateway.modelContextLength(modelId)?.takeIf { it > 0 }
            if (window != null) {
                val reservedOutput = configuredOutput ?: (window / 4).coerceIn(1, 4_096)
                val used = outbound.messages.sumOf { ApproximateTokenEstimator.estimate(it).toLong() } +
                    estimateStoryTools(outbound.tools) + reservedOutput
                if (used > window) {
                    stageTrace.failureAt(StoryHostFailure.CONTEXT_WINDOW)
                    throw StoryModelFailure("当前上下文已超过模型窗口，请先压缩前情")
                }
            }
            if (repairPending) repairs++
            val outputBeforeAttempt = outputText.length
            val modelBeforeAttempt = modelId
            while (true) {
                requireFresh()
                currentCoroutineContext().ensureActive()
                onStreaming()
                stageTrace.request(round, repairs)
                val started = System.nanoTime()
                var validCompletion = false
                var retry: StoryRetry? = null
                try {
                    gateway.stream(outbound).collect { event ->
                        currentCoroutineContext().ensureActive()
                        streamCheck(!completed) { "剧场模型返回了重复终态" }
                        when (event) {
                            is StoryLlmEvent.ModelResolved -> {
                                streamCheck(modelId == null || modelId == event.modelId) { "步骤生成期间的模型身份已变化" }
                                modelId = event.modelId
                            }
                            is StoryLlmEvent.TextDelta -> {
                                val usedChars = if (policy.boundedHost) text.length else outputText.length
                                streamCheck(event.text.length <= MAX_STEP_CHARS - usedChars) { "剧场发言过长" }
                                text.append(event.text)
                                if (!policy.boundedHost) {
                                    outputText.append(event.text)
                                    onText(if (speech == null) outputText.toString() else
                                        speech.toString() + roundSpeech(streaming = true))
                                }
                            }
                            is StoryLlmEvent.ThinkingDelta -> thinking.append(event.text.take((MAX_STEP_CHARS - thinking.length).coerceAtLeast(0)))
                            is StoryLlmEvent.Tokens -> usage = event.usage
                            is StoryLlmEvent.ReasoningState -> replay = event.state
                            is StoryLlmEvent.ToolCall -> {
                                val call = event.call
                                streamCheck(call.id.isNotBlank() && call.id.length <= 256 && call.arguments.length <= STORY_MAX_TOOL_ARGUMENTS &&
                                    calls.size < STORY_MAX_TOOLS_PER_ROUND && call.id !in calls) { "剧场工具调用超限或标识无效" }
                                calls[call.id] = call
                            }
                            is StoryLlmEvent.Error -> {
                                if (event.protocolViolation) stageTrace.failureAt(StoryHostFailure.STREAM_PROTOCOL)
                                throw StoryTransportFailure(event)
                            }
                            StoryLlmEvent.Completed -> completed = true
                        }
                    }
                    streamCheck(completed) { "剧场模型流缺少完成事件" }
                    validCompletion = true
                } catch (failure: StoryStreamContractFailure) {
                    stageTrace.failureAt(StoryHostFailure.STREAM_PROTOCOL)
                    retry = storyRetry(policy, event = null, toolEffectsPossible, transportRetries) ?: throw failure
                } catch (failure: StoryTransportFailure) {
                    retry = storyRetry(policy, failure.event, toolEffectsPossible, transportRetries) ?: throw failure
                } finally {
                    stageTrace.round(System.nanoTime() - started, calls.size, validCompletion, outbound.tools.isEmpty())
                    if (!validCompletion) calls.values.forEach { stageTrace.skipTool(it.name, StoryToolCode.STREAM_INCOMPLETE) }
                }
                val next = retry ?: break
                currentCoroutineContext().ensureActive()
                requireFresh()
                // 仅回滚本次请求，之前已确认的串流与工具回执仍属于同一步。
                text.clear()
                thinking.clear()
                calls.clear()
                outputText.setLength(outputBeforeAttempt)
                modelId = modelBeforeAttempt
                replay = null
                completed = false
                usage = null
                onText((speech ?: outputText).toString())
                transportRetries++
                onRetry(transportRetries, next.maxRetries, next.code)
                stageTrace.retry(transportRetries, next.code, next.delayMs)
                retryDelay(next.delayMs)
            }
            usage?.let {
                hasUsage = true
                input += it.input
                output += it.output
                total += it.total
            }
            val reasoning = thinking.toString().takeIf(String::isNotBlank)
            if (publicGuard != null) {
                val draft = if (policy.boundedHost) text.toString() else outputText.toString()
                val blocked = publicGuard.repeatsPrivateText(draft) ||
                    (policy != StoryGenerationPolicy.WORLD_SETTLEMENT && publicGuard.repeatsPrivateText(reasoning.orEmpty())) ||
                    calls.values.any { call ->
                        publicGuard.repeatsPrivateText(call.name) || publicGuard.repeatsPrivateText(call.id) ||
                            publicGuard.repeatsPrivateText(call.arguments) ||
                            runCatching { Json.parseToJsonElement(call.arguments) }.getOrNull()?.exposesPrivateText(publicGuard) == true
                    }
                if (blocked) {
                    if (!policy.settlement) throw StoryPrivateEchoBlocked("剧场模型未生成可公开的内容")
                    val receipt = bridge.privateSettlementRejection(settlementCorrection)
                    calls.values.forEach { call ->
                        val name = call.name.takeUnless(publicGuard::repeatsPrivateText).orEmpty()
                        stageTrace.tool(name, receipt)
                    }
                    rejectSettlementEcho(round, calls.values)
                    continue
                }
            }
            if (calls.isEmpty()) {
                if (blockedSettlement) throw StoryPrivateEchoBlocked("主持人未重新提交可公开的结算动作")
                if (policy.settlement && !acceptedWorldEffects && !retriedMissingSettlementTool && canRepair(round)) {
                    requireFresh()
                    retriedMissingSettlementTool = true
                    repairPending = true
                    val instruction = messages.first()
                    messages[0] = instruction.copy(content = instruction.content + "\n上一轮缺少结算工具调用。$settlementCorrection")
                    continue
                }
                if (policy == StoryGenerationPolicy.WORLD_SETTLEMENT && acceptedWorldEffects) {
                    outputText.append(text)
                    return finish(null)
                }
                speech?.append(roundSpeech(streaming = false))
                if (policy == StoryGenerationPolicy.SPEECH && speechSpeakerName != null && speech != null &&
                    !retryingEmptySpeech && pending.dice.isEmpty() && pending.board == pending.initialBoard &&
                    pending.presenceChanges.isEmpty() && pending.quickChoices.isEmpty() && pending.expressionMood == null &&
                    cleanStorySpeech(speech.toString(), speechSpeakerName).cleanedText.isBlank()
                ) {
                    requireFresh()
                    retryingEmptySpeech = true
                    speech.clear()
                    outputText.clear()
                    onText("")
                    continue
                }
                return finish(reasoning, StoryHostEnd.NO_TOOLS.takeIf { policy.boundedHost })
            }
            val confirmedCalls = calls.values.toList()
            if (!policy.boundedHost && (closingSpeech || round == requestLimit)) {
                confirmedCalls.forEach { stageTrace.skipTool(it.name, StoryToolCode.TOOL_ROUND_LIMIT) }
                throw StoryToolRoundLimit()
            }
            try {
                requireFresh()
            } catch (failure: Exception) {
                confirmedCalls.forEach { stageTrace.skipTool(it.name, StoryToolCode.FRESHNESS_CHECK_FAILED) }
                throw failure
            }
            if (outbound.tools.isEmpty() || context == null) {
                confirmedCalls.forEach { stageTrace.skipTool(it.name, StoryToolCode.TOOL_NOT_AVAILABLE) }
                stageTrace.failureAt(StoryHostFailure.STREAM_PROTOCOL)
                throw StoryStreamContractFailure("当前剧场阶段未开放工具")
            }
            onTools()
            toolEffectsPossible = toolEffectsPossible || confirmedCalls.any { it.name !in readTools }
            val previousDice = pending.dice.size
            val previousPresence = pending.presenceChanges.associateBy { it.participantId }
            val previousBoard = pending.board
            val previousExpression = pending.expressionMood
            stageTrace.failureAt(StoryHostFailure.TOOL_EXECUTION_FAILED)
            val receipts = if (policy.boundedHost) {
                val allowPartial = policy == StoryGenerationPolicy.HOST_SETTLEMENT &&
                    (!canRepair(round) || noProgress + 1 >= MAX_NO_PROGRESS)
                val results = bridge.executeHostRound(context, pending, confirmedCalls, round - 1, allowPartial)
                val submittedPlan = results.indexOfFirst { it.terminal }
                val interaction = if (policy == StoryGenerationPolicy.HOST_PLANNING && submittedPlan >= 0 &&
                    publicInteractionRepairRound == null && canRepair(round) && pending.skipsAllCharacters()
                ) {
                    detectPublicStoryInteraction(publicPlanningInputs, pending.effectiveCast(context.cast))
                } else null
                val reviewed = if (interaction == null) results else {
                    publicInteractionRepairRound = round + 1
                    pending.plan = emptyList()
                    results.mapIndexed { index, receipt ->
                        if (index == submittedPlan) bridge.correctPublicInteraction(interaction) else receipt
                    }
                }
                confirmedCalls.zip(reviewed).forEach { (call, receipt) -> stageTrace.tool(call.name, receipt) }
                reviewed
            } else confirmedCalls.map { call ->
                currentCoroutineContext().ensureActive()
                bridge.execute(context, pending, call, "${round - 1}:${call.id}").also { stageTrace.tool(call.name, it) }
            }
            if (pending.unsafeSettlementOutput || receipts.any { it.code == StoryToolCode.PRIVATE_WORLD_TEXT }) {
                if (!policy.settlement) throw StoryPrivateEchoBlocked("剧场模型未生成可公开的工具动作")
                pending.unsafeSettlementOutput = false
                rejectSettlementEcho(round, confirmedCalls)
                continue
            }
            if (policy.boundedHost) {
                if (receipts.any { it.terminal }) {
                    if (policy != StoryGenerationPolicy.WORLD_SETTLEMENT) {
                        return finish(null, if (policy == StoryGenerationPolicy.HOST_PLANNING) {
                            StoryHostEnd.PLAN_ACCEPTED
                        } else StoryHostEnd.SETTLEMENT_ACCEPTED)
                    }
                    acceptedWorldEffects = true
                    blockedSettlement = false
                    // 最后一个请求已提交有效状态时，保留工具效果并省略可选的后果正文。
                    if (round == requestLimit) return finish(null)
                }
                if (round == publicInteractionRepairRound) return finish(null, StoryHostEnd.REPAIR_LIMIT)
                repairPending = receipts.any { it.outcome == StoryToolOutcome.REJECTED }
                if (blockedSettlement && !canRepair(round)) throw StoryPrivateEchoBlocked("主持人未重新提交可公开的结算动作")
                if (repairPending && repairs >= STORY_HOST_REPAIR_LIMIT) return finish(null, StoryHostEnd.REPAIR_LIMIT)
                val progressed = pending.dice.size != previousDice ||
                    pending.presenceChanges.associateBy { it.participantId } != previousPresence ||
                    (policy == StoryGenerationPolicy.WORLD_SETTLEMENT && receipts.any { it.terminal })
                noProgress = if (progressed) 0 else noProgress + 1
                if (noProgress >= MAX_NO_PROGRESS && publicInteractionRepairRound != round + 1) {
                    if (blockedSettlement) throw StoryPrivateEchoBlocked("主持人未重新提交可公开的结算动作")
                    return finish(null, StoryHostEnd.NO_PROGRESS)
                }
                if (round == requestLimit) return finish(null, StoryHostEnd.ROUND_LIMIT)
            } else if (policy == StoryGenerationPolicy.SPEECH) {
                val learned = readQueries.addAll(confirmedCalls.zip(receipts).mapNotNull { (call, receipt) ->
                    if (receipt.ok && call.name in readTools) call.name to Json.parseToJsonElement(call.arguments)
                    else null
                })
                val progressed = pending.dice.size != previousDice || pending.board != previousBoard ||
                    pending.expressionMood != previousExpression || learned
                noProgress = if (progressed) 0 else noProgress + 1
            }
            val replayText = roundSpeech(streaming = true)
            speech?.append(roundSpeech(streaming = false))
            messages += ProtocolMessage("assistant", replayText, reasoning = reasoning,
                toolCalls = confirmedCalls, reasoningReplay = replay)
            confirmedCalls.zip(receipts).forEach { (call, result) ->
                messages += ProtocolMessage("tool", result.body, name = call.name, toolCallId = call.id)
            }
        }
        throw StoryToolRoundLimit()
    }

    private companion object {
        const val MAX_NO_PROGRESS = 2
        const val MAX_STEP_CHARS = 64_000
        val readTools = setOf("state_get", "get_actor_presence")
    }
}


private data class StoryRetry(val maxRetries: Int, val code: String, val delayMs: Long)

private fun storyRetry(
    policy: StoryGenerationPolicy, event: StoryLlmEvent.Error?, toolEffectsPossible: Boolean, retries: Int,
): StoryRetry? {
    val code = event?.failureCode
    val regular = when (code) {
        GenerationFailureCode.NETWORK, GenerationFailureCode.TIMEOUT, GenerationFailureCode.RATE_LIMIT -> true
        GenerationFailureCode.SERVER, GenerationFailureCode.UNKNOWN -> event?.retryable == true
        else -> false
    }
    val contract = event == null || event.protocolViolation && code == null
    val max = when {
        regular -> 2
        policy.boundedHost && !toolEffectsPossible && (code == GenerationFailureCode.SERVER || contract) -> 1
        else -> return null
    }
    if (retries >= max) return null
    val retryAfter = event?.retryAfterSeconds?.takeIf { code == GenerationFailureCode.RATE_LIMIT && it > 0 }
    return StoryRetry(max, code?.name ?: "STREAM_PROTOCOL", retryAfter?.let { minOf(it * 1_000L, 15_000L) }
        ?: (1_000L shl retries))
}
