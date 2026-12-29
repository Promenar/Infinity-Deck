package com.promenar.infinity.ui.chat

import com.promenar.infinity.data.model.Message
import com.promenar.infinity.data.model.MessageRole
import com.promenar.infinity.data.subagent.SubagentBatch
import com.promenar.infinity.data.subagent.SubagentEvent
import com.promenar.infinity.data.subagent.SubagentLimits
import com.promenar.infinity.data.subagent.SubagentRun
import com.promenar.infinity.data.subagent.SubagentStatus

private inline fun Message.forEachBatchStep(accept: (String) -> Unit) {
    if (role != MessageRole.ASSISTANT) return
    for (step in executionSteps.orEmpty()) {
        if (step.type != "tool_call" || step.id.isBlank()) continue
        val name = step.toolName?.takeIf(String::isNotBlank)
            ?: toolCalls?.firstOrNull { it.id == step.toolCallId }?.name
        if (name == SubagentLimits.TOOL_NAME) accept(step.id)
    }
}

/** 仅订阅助手明确派发的批次，不扫描会话以外的归档。 */
internal fun executionBatchSteps(messages: List<Message>): List<String> {
    val ids = linkedSetOf<String>()
    for (message in messages) {
        if (message.isExecutionMessage()) message.forEachBatchStep { ids += it }
    }
    return ids.toList()
}

internal fun projectSubagentExecutions(
    messages: List<Message>,
    batches: List<SubagentBatch>,
    activeKeys: Set<String>,
): List<ExecutionRecord> {
    if (batches.isEmpty()) return emptyList()
    val turns = ExecutionTurns()
    val anchors = mutableMapOf<String, ExecutionAnchor?>()
    for (message in messages) {
        if (!message.isExecutionMessage()) continue
        val anchor = turns.accept(message)
        message.forEachBatchStep { id ->
            // 损坏的历史记录可能重复使用同一步骤编号，无法确认归属时保留运行但不提供定位。
            anchors[id] = if (id in anchors && anchors[id] != anchor) null else anchor
        }
    }
    return buildList {
        for (batch in batches.distinctBy { it.stepId }) {
            if (batch.stepId !in anchors) continue
            for (run in batch.runs.distinctBy { it.index }) {
                add(run.toExecutionRecord(batch, anchors[batch.stepId], activeKeys))
            }
        }
    }.sortedByDescending { it.start }
}

/** 事件没有稳定调用标识，且正文可能截断。只投影运行本身，不从相邻事件猜测工具配对或输出。 */
private fun SubagentRun.toExecutionRecord(
    batch: SubagentBatch,
    anchor: ExecutionAnchor?,
    activeKeys: Set<String>,
): ExecutionRecord {
    val executionStatus = when (status) {
        SubagentStatus.QUEUED -> ExecutionStatus.QUEUED
        SubagentStatus.RUNNING, SubagentStatus.WRAPPING_UP -> ExecutionStatus.RUNNING
        SubagentStatus.WAITING_APPROVAL -> ExecutionStatus.WAITING
        SubagentStatus.COMPLETED -> ExecutionStatus.DONE
        SubagentStatus.FAILED -> ExecutionStatus.FAILED
        SubagentStatus.INTERRUPTED -> ExecutionStatus.INTERRUPTED
        SubagentStatus.STOPPED -> ExecutionStatus.STOPPED
        SubagentStatus.CANCELLED -> ExecutionStatus.CANCELLED
    }
    val label = executionText(description)?.lineSequence()?.firstOrNull()?.take(60)
        ?.takeIf(String::isNotBlank) ?: executionText(id) ?: SubagentLimits.TOOL_NAME
    val toolName = currentTool?.takeIf {
        (executionStatus == ExecutionStatus.RUNNING || executionStatus == ExecutionStatus.WAITING) &&
            !isPrivateExecution(it, null) && (liveOutputKey == null || liveOutputKey in activeKeys)
    }?.let(::executionText)
    return ExecutionRecord(
        id = "subagent:${batch.stepId.length}:${batch.stepId}:$index",
        title = label, command = toolName ?: SubagentLimits.TOOL_NAME, agent = label,
        status = executionStatus, start = startedAt,
        duration = endedAt?.minus(startedAt)?.takeIf { !status.isActive && it >= 0 },
        turn = anchor?.number, userMessageId = anchor?.userMessageId, timed = anchor?.timed == true,
        tool = true, background = batch.wait == null &&
            (status.isActive || events.any { it.kind == SubagentEvent.Kind.DETACH }),
    )
}
