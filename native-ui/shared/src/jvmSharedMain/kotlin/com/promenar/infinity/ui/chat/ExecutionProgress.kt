package com.promenar.infinity.ui.chat

import androidx.compose.animation.*
import androidx.compose.animation.core.tween
import androidx.compose.runtime.*
import com.promenar.infinity.data.exec.BatchItem
import com.promenar.infinity.data.exec.BatchSnapshot
import com.promenar.infinity.data.exec.ToolBatchKind
import com.promenar.infinity.data.model.Message
import com.promenar.infinity.data.model.MessageRole
import com.promenar.infinity.resources.*
import com.promenar.infinity.ui.common.network.rememberAnimationsEnabled
import com.promenar.infinity.ui.theme.rememberLastNonNull
import kotlinx.serialization.json.*
import org.jetbrains.compose.resources.stringResource

internal data class ScaleSource(val messageId: String, val stepId: String)
internal data class ExecutingBatch(val panel: TaskPanelUiState, val failedIds: Set<String>)

/** 只接受这一轮的真实关联。进度数字始终来自仓库，不从参数、工具文本或耗时 猜测。 */
internal fun turnOwnsPlan(messages: List<Message>, plan: TaskPanelUiState): Boolean {
    if (plan.totalCount < 2 || plan.planId.isBlank()) return false
    // 工具的 taskStepId 只是会话当时的焦点。新一轮可能已经换题，仅认本轮计划工具成功回执。
    for (message in messages.asReversed()) {
        if (message.role != MessageRole.ASSISTANT) continue
        for (step in message.executionSteps.orEmpty().asReversed()) {
            if (step.type == "tool_result") {
                if (step.toolName == "drop_plan") return false
                if (step.toolName in PLAN_CARD_TOOLS) {
                    val obj = step.content?.let { runCatching { Json.parseToJsonElement(it) as? JsonObject }.getOrNull() } ?: return false
                    val state = if (step.toolName == "update_plan") obj["currentPlan"] as? JsonObject else obj
                    return (state?.get("planId") as? JsonPrimitive)?.contentOrNull == plan.planId
                }
            }
        }
    }
    return false
}

internal fun runningBatchSource(messages: List<Message>): ScaleSource? {
    for (message in messages.asReversed()) {
        if (message.role != MessageRole.ASSISTANT) continue
        val steps = message.executionSteps.orEmpty()
        val call = steps.lastOrNull { it.type == "tool_call" } ?: continue
        if (call.id.isBlank() || call.toolCallId.isNullOrBlank() || steps.any {
            it.toolCallId == call.toolCallId && (it.type == "tool_result" || it.type == "error")
        }) return null
        return ScaleSource(message.id, call.id)
    }
    return null
}

internal fun BatchSnapshot.toScale(key: String, title: String, itemTitle: (Int) -> String): ExecutingBatch {
    val failed = mutableSetOf<String>()
    val steps = items.mapIndexed { index, item ->
        val id = index.toString()
        val state = when (item) {
            BatchItem.PENDING -> TaskPanelStepStatus.TODO
            BatchItem.ACTIVE -> TaskPanelStepStatus.DOING
            BatchItem.DONE -> TaskPanelStepStatus.DONE
            BatchItem.SKIPPED -> TaskPanelStepStatus.DROPPED
            BatchItem.FAILED -> { failed.add(id); TaskPanelStepStatus.TODO }
        }
        TaskPanelStep(id, itemTitle(index + 1), state, 0, false)
    }
    val current = steps.firstOrNull { it.status == TaskPanelStepStatus.DOING }
    val pending = items.count { it == BatchItem.PENDING || it == BatchItem.ACTIVE }
    return ExecutingBatch(
        TaskPanelUiState(
            planId = key, title = title, currentStepId = current?.id.orEmpty(), currentStepTitle = current?.title.orEmpty(),
            doneCount = items.count { it == BatchItem.DONE }, totalCount = steps.size, pendingCount = pending,
            capsuleMode = TaskCapsuleMode.GENERATING, shouldPulse = current != null, steps = steps,
            isCompleted = pending == 0,
        ), failed,
    )
}

@Composable
internal fun ExecutionProgress(sessionId: String, group: PipelineGroup, panel: TaskPanelUiState?, active: Boolean) {
    val motion = rememberAnimationsEnabled()
    val duration = if (motion) 165 else 0
    val steps = group.messages.map { it.id to it.executionSteps }
    val plan = remember(steps, panel) { panel?.takeIf { turnOwnsPlan(group.messages, it) } }
    AnimatedVisibility(plan != null, enter = expandVertically(tween(duration)) + fadeIn(tween(duration)),
        exit = shrinkVertically(tween(duration)) + fadeOut(tween(duration))) {
        val last = rememberLastNonNull(plan)
        (plan ?: last)?.let { TaskProgressScale(it, active) }
    }
    val store = LocalToolLiveOutput.current ?: return
    val source = remember(steps) { runningBatchSource(group.messages) }
    val snapshot = source?.let { id ->
        key(sessionId, store, id) {
            remember(sessionId, store, id) { store.observeBatch(id.stepId, sessionId, id.messageId) }
                .collectAsState(initial = null).value
        }
    }
    val batch = if (snapshot == null || source == null) null else {
        val title = stringResource(when (snapshot.kind) {
            ToolBatchKind.SEARCH -> Res.string.task_scale_search
            ToolBatchKind.MEDIA -> Res.string.task_scale_media
            ToolBatchKind.SAVE_IMAGES -> Res.string.task_scale_save
        })
        val template = stringResource(Res.string.task_scale_entry)
        val labels = remember(template, snapshot.items.size) {
            List(snapshot.items.size) { template.replace("%1\$d", (it + 1).toString()) }
        }
        remember(source, snapshot, title, labels) { snapshot.toScale(source.stepId, title) { labels[it - 1] } }
    }
    AnimatedVisibility(batch != null, enter = expandVertically(tween(duration)) + fadeIn(tween(duration)),
        exit = shrinkVertically(tween(duration)) + fadeOut(tween(duration))) {
        val last = rememberLastNonNull(batch)
        (batch ?: last)?.let { TaskProgressScale(it.panel, active = true, batch = true, failedIds = it.failedIds) }
    }
}
