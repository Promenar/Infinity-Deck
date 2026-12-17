package com.promenar.infinity.ui.chat

import com.promenar.infinity.data.model.Message
import com.promenar.infinity.data.model.MessageRole
import com.promenar.infinity.data.subagent.SubagentLimits
import com.promenar.infinity.domain.jobs.BackgroundJob
import com.promenar.infinity.domain.jobs.BackgroundJobState
import com.promenar.infinity.ui.chat.components.BackgroundJobGroups
import com.promenar.infinity.ui.chat.components.RunDetailTab

internal enum class DeckBlock { Plan, Agents, Running, Finished, Schedules, Artifacts }

/** 会话命令只来自作业记录。消息仅为尚在本轮的子代理提供批次标识。 */
internal fun currentTurnAgentIds(messages: List<Message>): List<String> =
    messages.asReversed().asSequence()
        .takeWhile { it.role != MessageRole.USER }
        .filter { it.role == MessageRole.ASSISTANT }
        .flatMap { it.executionSteps.orEmpty().asReversed() }
        .filter { it.type == "tool_call" && inferredToolName(it) == SubagentLimits.TOOL_NAME }
        .map { it.id }.distinct().toList().asReversed()

internal fun taskPanelBlocks(
    plan: Boolean,
    agents: Boolean,
    jobs: BackgroundJobGroups,
    schedules: Boolean,
    artifacts: Boolean,
): List<DeckBlock> = buildList {
    if (plan) add(DeckBlock.Plan)
    if (agents) add(DeckBlock.Agents)
    if (jobs.running.isNotEmpty()) add(DeckBlock.Running)
    if (jobs.finished.isNotEmpty()) add(DeckBlock.Finished)
    if (schedules) add(DeckBlock.Schedules)
    if (artifacts) add(DeckBlock.Artifacts)
}

internal fun taskTarget(
    tab: RunDetailTab?,
    blocks: List<DeckBlock>,
    enabledSchedules: Boolean = false,
): DeckBlock? = when (tab) {
    RunDetailTab.PLAN -> DeckBlock.Plan.takeIf { it in blocks }
    RunDetailTab.BACKGROUND -> when {
        DeckBlock.Running in blocks -> DeckBlock.Running
        enabledSchedules && DeckBlock.Schedules in blocks -> DeckBlock.Schedules
        DeckBlock.Finished in blocks -> DeckBlock.Finished
        else -> DeckBlock.Schedules.takeIf { it in blocks }
    }
    else -> null
}

internal fun BackgroundJob.requiresAttention(): Boolean = when (state) {
    BackgroundJobState.EXITED -> exitCode != null && exitCode != 0
    BackgroundJobState.FAILED, BackgroundJobState.TIMED_OUT, BackgroundJobState.INTERRUPTED -> true
    else -> false
}

internal fun planPreviewRange(size: Int, current: Int, limit: Int): IntRange {
    val count = limit.coerceIn(0, size)
    val start = if (current < 0) size - count else (current - count / 2).coerceIn(0, size - count)
    return start until start + count
}

/** 只识别明确的标题分隔符。未分段的目标由单行排版省略，详情保留原文。 */
internal fun shortPlanTitle(goal: String): String {
    val line = goal.trim().lineSequence().first()
    val prefix = line.substringBefore('：').substringBefore(": ").trimEnd()
    return prefix.takeIf { it.length >= 3 } ?: line
}

/** 完成计数与预览都只计叶子，保留入选步骤的分组路径。 */
internal fun planPreviewSteps(steps: List<TaskPanelStep>, current: String?, limit: Int): List<TaskPanelStep> {
    val leaves = steps.filterNot { it.isGroup }
    if (leaves.size <= limit) return steps
    val range = planPreviewRange(leaves.size, leaves.indexOfFirst { it.id == current }, limit)
    val visible = mutableListOf<TaskPanelStep>()
    // 逆向扫描要先遇到入选的叶子，才能把更浅的分组认作祖先。
    var depth = 0
    var index = leaves.size
    for (step in steps.asReversed()) {
        if (step.isGroup) {
            if (step.depth >= depth) continue
        } else if (--index !in range) {
            continue
        }
        visible.add(step)
        depth = step.depth
    }
    return visible.asReversed()
}

internal fun DeckBlock.previewCount(fixed: Boolean, alone: Boolean): Int = when {
    this == DeckBlock.Plan -> 6
    fixed -> 2
    this == DeckBlock.Finished -> if (alone) 8 else 5
    else -> 3
}

internal fun DeckBlock.mobilePreviewCount(compactHeight: Boolean): Int = when (this) {
    DeckBlock.Plan -> if (compactHeight) 4 else 6
    DeckBlock.Artifacts -> 2
    else -> 3
}
