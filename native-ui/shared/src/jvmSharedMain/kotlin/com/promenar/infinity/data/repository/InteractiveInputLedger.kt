package com.promenar.infinity.data.repository

import com.promenar.infinity.data.local.db.InfinityDatabase
import com.promenar.infinity.data.local.db.entity.MessageEntity
import com.promenar.infinity.data.local.db.entity.SessionEntity
import com.promenar.infinity.data.local.db.entity.ToolExecutionLedgerEntity
import com.promenar.infinity.data.local.db.entity.ToolLedgerStatus
import com.promenar.infinity.data.model.*
import com.promenar.infinity.domain.ask.AskUserLimits
import com.promenar.infinity.domain.branch.BranchLimits
import com.promenar.infinity.domain.secret.SecretInputOutcome
import com.promenar.infinity.domain.secret.SecretIoLimits
import com.promenar.infinity.domain.tool.hasAsyncInteractiveWait
import com.promenar.infinity.ui.chat.manager.AskUserProtocol
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.*
import java.util.UUID

internal val interactiveToolNames = setOf(AskUserLimits.TOOL_NAME, SecretIoLimits.REQUEST_TOOL_NAME, BranchLimits.TOOL_NAME)
internal const val ASYNC_PAIR_PREFIX = "interaction_pending_"
internal const val SESSION_DELIVERY_MESSAGE_NAME = "session_message_delivery"
internal const val INTERACTIVE_OUTCOME_NAME = "interactive_outcome"
internal const val INTERACTIVE_OUTCOME_ACK_PREFIX = "interactive_ack_"

internal val ToolExecutionLedgerEntity.isAsyncInteraction: Boolean
    get() = resultMessageId?.startsWith(ASYNC_PAIR_PREFIX) == true

data class InteractiveInputSettlement(val result: Message, val continuation: AskUserResumption? = null)

/** 所有操作由调用方持有 Room 事务。配对消息 id 同时标识异步模式与唯一回传。 */
internal class InteractiveInputLedger(database: InfinityDatabase) {
    private val ledger = database.toolExecutionLedgerDao()
    private val messages = database.messageDao()
    private val sessions = database.sessionDao()

    suspend fun pending(session: SessionEntity, toolName: String): ToolExecutionLedgerEntity? {
        val entries = ledger.getWaitingInteractions(session.id)
        val blocking = entries.filterNot { it.isAsyncInteraction }.singleOrNull()
        if (session.loopStatus == "waiting_for_input" && session.approvalRequest == null && blocking?.toolName == toolName) {
            return blocking
        }
        return entries.singleOrNull { it.isAsyncInteraction && it.toolName == toolName }
    }

    suspend fun hasPendingAsyncConflict(sessionId: String, toolName: String): Boolean =
        ledger.getWaitingInteractions(sessionId).any { it.toolName == toolName }

    suspend fun persistCalls(assistant: MessageEntity, calls: List<ToolCall>, preserveExisting: Boolean) {
        val previous = assistant.toolCalls?.let { runCatching { json.decodeFromString<List<ToolCall>>(it) }.getOrNull() }.orEmpty()
        val retain = preserveExisting || previous.any { it.name in interactiveToolNames && hasAsyncInteractiveWait(it.arguments) }
        val merged = if (retain) {
            val incoming = calls.associateBy { it.id }
            val previousIds = previous.mapTo(hashSetOf()) { it.id }
            previous.map { incoming[it.id] ?: it } + calls.filterNot { it.id in previousIds }
        } else calls
        check(messages.updateQuestionToolCalls(assistant.sessionId, assistant.id, json.encodeToString(merged)) == 1)
    }

    fun pendingResult(assistant: MessageEntity, call: ToolCall, now: Long): Message {
        val id = "$ASYNC_PAIR_PREFIX${UUID.randomUUID()}"
        return pairedResult(assistant, call.id, call.name, buildJsonObject {
            put("status", "pending")
            put("mode", "async")
            put("interaction_id", id)
        }.toString(), now, id)
    }

    suspend fun finishAsync(
        entry: ToolExecutionLedgerEntity,
        content: String,
        now: Long,
        cancelled: Boolean = false,
    ): Message? {
        val pair = requireNotNull(entry.resultMessageId).also { check(entry.isAsyncInteraction) }
        val status = if (cancelled) ToolLedgerStatus.CANCELLED else ToolLedgerStatus.SUCCEEDED
        if (ledger.decideTerminal(entry.sessionId, entry.assistantMessageId, entry.toolCallId,
                setOf(ToolLedgerStatus.WAITING_INPUT), status, pair, null, now) != 1) return null
        val outcome = Message(id = "interaction_outcome_$pair", role = MessageRole.SYSTEM, name = INTERACTIVE_OUTCOME_NAME,
            parentMessageId = entry.assistantMessageId, createdAt = now, content = buildJsonObject {
                put("interaction_id", pair)
                put("tool", entry.toolName)
                put("tool_call_id", entry.toolCallId)
                put("result", Json.parseToJsonElement(content))
            }.toString())
        messages.insert(outcome.toEntity(entry.sessionId))
        // 明确停止时保留回执，阻止该请求再次唤醒会话。
        if (cancelled) messages.insert(interactiveOutcomeAck(outcome, now).toEntity(entry.sessionId))
        else sessions.getById(entry.sessionId)?.let { session ->
            if (session.sessionAutoWakeCount != 0 || session.sessionAutoProcessingPaused) {
                sessions.updateRow(session.copy(sessionAutoWakeCount = 0, sessionAutoProcessingPaused = false))
            }
        }
        return outcome
    }

    suspend fun cancel(
        sessionId: String,
        now: Long,
        interruptionReason: String? = null,
        toolName: String? = null,
        includeAsync: Boolean = interruptionReason == null,
        assistantMessageId: String? = null,
        toolCallId: String? = null,
    ): List<Message> {
        fun matches(entry: ToolExecutionLedgerEntity) =
            (toolName == null || entry.toolName == toolName) &&
                (assistantMessageId == null || entry.assistantMessageId == assistantMessageId) &&
                (toolCallId == null || entry.toolCallId == toolCallId)

        val blocking = ledger.getInputForSession(sessionId).filter(::matches)
        val pendingAsync = if (includeAsync) ledger.getWaitingInteractions(sessionId)
            .filter { it.isAsyncInteraction && matches(it) } else emptyList()
        val results = mutableListOf<Message>()
        for (entry in blocking + pendingAsync) {
            if (entry.status == ToolLedgerStatus.INPUT_ANSWERED) {
                if (ledger.consumeInputResume(sessionId, entry.assistantMessageId, entry.toolCallId, now) == 1) {
                    entry.resultMessageId?.let { messages.updateStatus("ask_resume_$it", "cancelled") }
                }
                continue
            }
            val content = interruptionReason ?: when (entry.toolName) {
                SecretIoLimits.REQUEST_TOOL_NAME -> Json.encodeToString<SecretInputOutcome>(SecretInputOutcome.Cancelled)
                BranchLimits.TOOL_NAME -> if (entry.isAsyncInteraction) """{"status":"cancelled"}""" else "工作方案未处理，用户已停止本轮。"
                else -> AskUserProtocol.failure("ASK_USER_CANCELLED", "用户未回答并停止了本轮。", "本轮已停止，请勿继续执行。")
            }
            if (entry.isAsyncInteraction) {
                finishAsync(entry, content, now, cancelled = true)?.let { outcome ->
                    entry.resultMessageId?.let { messages.getById(it)?.toDomain()?.let(results::add) }
                    results += outcome
                }
                continue
            }
            val assistant = messages.getById(entry.assistantMessageId) ?: continue
            val result = pairedResult(assistant, entry.toolCallId, entry.toolName, content, now, "ask_cancel_${UUID.randomUUID()}")
            if (ledger.decideTerminal(sessionId, entry.assistantMessageId, entry.toolCallId,
                    setOf(ToolLedgerStatus.WAITING_INPUT), ToolLedgerStatus.CANCELLED, result.id, "用户未回答并停止了本轮", now) == 1) {
                messages.insert(result.toEntity(sessionId))
                results += result
            }
        }
        if (includeAsync && toolName == null && assistantMessageId == null && toolCallId == null) {
            for (outcome in messages.getUndeliveredInteractiveOutcomes(sessionId)) {
                messages.insert(interactiveOutcomeAck(outcome.toDomain(), now).toEntity(sessionId))
            }
        }
        if (blocking.isNotEmpty()) {
            val session = sessions.getById(sessionId)
            if (session?.approvalRequest == null && session?.loopStatus in setOf("waiting_for_input", "input_answered")) {
                sessions.updateToolApprovalState(sessionId, null, "paused", now)
            }
        }
        return results
    }

    private fun pairedResult(assistant: MessageEntity, toolCallId: String, name: String, content: String, now: Long, id: String) =
        Message(id = id, role = MessageRole.TOOL, name = name, toolCallId = toolCallId, parentMessageId = assistant.id,
            content = content, thoughtSignature = assistant.thoughtSignature, createdAt = now)
}


internal fun interactiveOutcomeAck(outcome: Message, now: Long = System.currentTimeMillis()) =
    Message(id = "$INTERACTIVE_OUTCOME_ACK_PREFIX${outcome.id}", role = MessageRole.SYSTEM,
        name = SESSION_DELIVERY_MESSAGE_NAME, content = outcome.id,
        parentMessageId = outcome.parentMessageId, createdAt = now)
