package com.promenar.infinity.data.repository

import com.promenar.infinity.data.branch.BranchPlanProtocol
import com.promenar.infinity.data.branch.SessionBranchTool
import com.promenar.infinity.data.local.db.InfinityDatabase
import com.promenar.infinity.data.local.db.entity.SessionEntity
import com.promenar.infinity.data.local.db.entity.ToolExecutionLedgerEntity
import com.promenar.infinity.data.local.db.entity.ToolLedgerStatus
import com.promenar.infinity.data.local.db.executeBoundSql
import com.promenar.infinity.data.local.db.runInDatabaseTransaction
import com.promenar.infinity.data.local.db.withReadSql
import com.promenar.infinity.data.model.LoopStatus
import com.promenar.infinity.data.model.ToolCall
import com.promenar.infinity.data.model.json
import com.promenar.infinity.domain.ask.AskUserLimits
import com.promenar.infinity.domain.branch.BranchLimits
import com.promenar.infinity.domain.secret.SecretIoLimits
import com.promenar.infinity.domain.tool.ToolArgumentsValidation
import com.promenar.infinity.domain.tool.ToolArgumentsValidator
import com.promenar.infinity.ui.chat.manager.AskUserDecode
import com.promenar.infinity.ui.chat.manager.AskUserProtocol
import com.promenar.infinity.ui.chat.manager.AskUserTool
import com.promenar.infinity.ui.chat.manager.registry.toProtocolTool
import com.promenar.infinity.ui.chat.manager.skills.RequestSecretSkill
import com.promenar.infinity.ui.chat.manager.skills.SecretRequestProtocol
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** 用已落盘的工具调用修复历史孤儿会话，整个过程只在本地数据库内执行。 */
internal class InteractiveInputReconciler(
    private val database: InfinityDatabase,
    private val clock: () -> Long = System::currentTimeMillis,
) {
    private val sessions = database.sessionDao()
    private val ledger = database.toolExecutionLedgerDao()

    suspend fun reconcile() = withContext(Dispatchers.IO) {
        database.runInDatabaseTransaction { reconcileInTransaction() }
    }

    /** 分层恢复时只校准刚替换的会话，避免改动未选层。 */
    suspend fun reconcileInTransaction(sessionIds: Set<String>? = null, preferredResultMessageId: String? = null) {
        if (sessionIds?.isEmpty() == true) return
        if (sessionIds == null) {
            settleCompletedInputs(null, preferredResultMessageId)
        } else {
            for (id in sessionIds) settleCompletedInputs(id, preferredResultMessageId)
        }
        val orphanIds = database.withReadSql(
            """SELECT s.id FROM sessions s
               WHERE s.loop_status = 'waiting_for_input' AND s.approval_request IS NULL
                 AND NOT EXISTS (
                     SELECT 1 FROM tool_execution_ledger l
                     WHERE l.session_id = s.id AND l.status = 'WAITING_INPUT'
                       AND (l.result_message_id IS NULL OR substr(l.result_message_id, 1, ${ASYNC_PAIR_PREFIX.length}) != ?)
                 )""",
            arrayOf(ASYNC_PAIR_PREFIX),
        ) { rows ->
            buildList {
                while (rows.step()) {
                    val id = rows.getString(0)
                    if (sessionIds == null || id in sessionIds) add(id)
                }
            }
        }
        for (id in orphanIds) {
            val session = checkNotNull(sessions.getById(id))
            val recovered = recoverBlockingInput(session)
            if (recovered == null) {
                sessions.updateToolApprovalState(id, null, LoopStatus.PAUSED.toSerializedName(), clock())
            } else {
                check(ledger.insert(recovered) != -1L)
            }
        }
    }

    private suspend fun settleCompletedInputs(sessionId: String?, preferredResultMessageId: String?) {
        val realResults = """FROM messages m
            WHERE m.session_id = tool_execution_ledger.session_id
              AND m.tool_call_id = tool_execution_ledger.tool_call_id AND m.role = 'tool' AND m.is_archived = 0
              AND substr(m.id, 1, ${ASYNC_PAIR_PREFIX.length}) != ?"""
        val sessionFilter = if (sessionId == null) "" else "AND session_id = ?"
        // 本机已落盘且尚可恢复的助手续跑仍需保留 INPUT_ANSWERED。
        database.executeBoundSql(
            """UPDATE tool_execution_ledger SET status = 'SUCCEEDED', (result_message_id, updated_at) = (
                   SELECT m.id, max(tool_execution_ledger.updated_at, m.created_at) $realResults
                   ORDER BY (m.id = ?) DESC, m.created_at DESC, m.rowid DESC LIMIT 1
               )
               WHERE status IN ('WAITING_INPUT', 'INPUT_ANSWERED') $sessionFilter
                 AND NOT (status = 'INPUT_ANSWERED' AND EXISTS (
                     SELECT 1 FROM messages a WHERE a.session_id = tool_execution_ledger.session_id
                       AND a.id = ? || tool_execution_ledger.result_message_id AND a.role = 'assistant' AND a.is_archived = 0
                       AND (a.status IS NULL OR a.status NOT IN ('success', 'error', 'cancelled', 'paused'))
                 ))
                 AND EXISTS (SELECT 1 $realResults)""",
            buildList {
                add(ASYNC_PAIR_PREFIX)
                add(preferredResultMessageId)
                if (sessionId != null) add(sessionId)
                add(AskUserLedgerRepository.RESUME_PREFIX)
                add(ASYNC_PAIR_PREFIX)
            }.toTypedArray(),
        )
    }

    private suspend fun recoverBlockingInput(session: SessionEntity): ToolExecutionLedgerEntity? {
        val assistants = database.withReadSql(
            """SELECT id, role, tool_calls, status, created_at FROM messages
               WHERE session_id = ? AND is_archived = 0 AND role IN ('user', 'assistant')
               ORDER BY created_at DESC, rowid DESC""",
            arrayOf(session.id),
        ) { rows ->
            buildList {
                // 新一轮用户消息之前的未配对记录可能已被放弃。
                while (rows.step() && rows.getString(1) == "assistant") {
                    val calls = rows.getNullableString(2) ?: continue
                    add(AssistantCalls(rows.getString(0), calls, rows.getNullableString(3), rows.getLong(4)))
                }
            }
        }
        val activeTools = ledger.getWaitingInteractions(session.id).mapTo(hashSetOf()) { it.toolName }
        for (assistant in assistants) {
            if (assistant.status in setOf("cancelled", "error")) return null
            val calls = runCatching { json.decodeFromString<List<ToolCall>>(assistant.calls) }.getOrNull() ?: return null
            val ledgerCalls = ledger.getForAssistant(session.id, assistant.id).mapTo(hashSetOf()) { it.toolCallId }
            val pairedCalls = database.withReadSql(
                """SELECT tool_call_id FROM messages
                   WHERE session_id = ? AND role = 'tool' AND tool_call_id IS NOT NULL
                     AND (parent_message_id = ? OR parent_message_id IS NULL)""",
                arrayOf(session.id, assistant.id),
            ) { rows ->
                buildSet { while (rows.step()) add(rows.getString(0)) }
            }
            // 异步挂起回执也是已配对的工具结果，旧包的回执不会被当成阻塞请求重开。
            val unresolved = calls.filter { it.id !in pairedCalls && it.id !in ledgerCalls }
            if (unresolved.isEmpty()) continue
            val callCounts = calls.groupingBy { it.id }.eachCount()
            for (toolName in interactiveToolNames) {
                if (toolName in activeTools) continue
                for (call in unresolved) {
                    if (call.name != toolName || call.id.isBlank() || callCounts[call.id] != 1) continue
                    val identity = blockingIdentity(call, session) ?: continue
                    return ToolExecutionLedgerEntity(
                        sessionId = session.id,
                        assistantMessageId = assistant.id,
                        toolCallId = call.id,
                        toolName = identity.toolName,
                        runtimeToolId = identity.runtimeToolId,
                        argumentsDigest = identity.argumentsDigest,
                        definitionDigest = identity.definitionDigest,
                        requiresApproval = identity.requiresApproval,
                        status = ToolLedgerStatus.WAITING_INPUT,
                        // 保密输入沿用历史消息时间，避免校准重新开启过期窗口。
                        createdAt = assistant.createdAt,
                        updatedAt = clock(),
                    )
                }
            }
            // 最近的未配对批次已经确定，不能从更早的批次恢复一张不同的卡。
            return null
        }
        return null
    }

    private fun blockingIdentity(call: ToolCall, session: SessionEntity): ToolInvocationIdentity? {
        val tool = when (call.name) {
            AskUserLimits.TOOL_NAME -> {
                val request = (AskUserProtocol.decode(call.arguments) as? AskUserDecode.Valid)?.request
                if (request?.wait != true) return null
                AskUserTool().toProtocolTool()
            }
            SecretIoLimits.REQUEST_TOOL_NAME -> {
                val request = runCatching { SecretRequestProtocol.decode(call.arguments) }.getOrNull()
                if (request?.wait != true) return null
                RequestSecretSkill().toProtocolTool()
            }
            BranchLimits.TOOL_NAME -> {
                if (session.parentSessionId != null || session.branchPlanJson != null || session.parentSessionDeleted) return null
                val plan = BranchPlanProtocol.decode(call.arguments, session.executionMode).getOrNull()
                if (plan?.wait != true) return null
                val arguments = ToolArgumentsValidator().validate(call.arguments) as? ToolArgumentsValidation.Valid ?: return null
                // 分支账本按原仓储规则对工具参数定义的原文取摘要。
                return ToolInvocationIdentity(call.name, call.name, arguments.sha256,
                    sha256Hex(SessionBranchTool().parametersSchema), requiresApproval = false)
            }
            else -> return null
        }
        return (ToolInvocationIdentityFactory.fromPreparedToolCall(call, tool, requiresApproval = false)
            as? ToolInvocationIdentityResolution.Valid)?.identity
    }

    private data class AssistantCalls(val id: String, val calls: String, val status: String?, val createdAt: Long)
}
