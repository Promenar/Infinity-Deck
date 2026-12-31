package com.promenar.infinity.ui.chat

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import com.promenar.infinity.ui.common.network.rememberAnimationsEnabled
import com.promenar.infinity.ui.theme.rememberLastNonNull
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.HelpOutline
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.automirrored.rounded.Reply
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.AccountTree
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Done
import androidx.compose.material.icons.rounded.PauseCircle
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.UnfoldMore
import androidx.compose.material.icons.rounded.VerifiedUser
import com.promenar.infinity.ui.common.InfinityStatusKind
import com.promenar.infinity.ui.common.InfinityStatusStrip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.promenar.infinity.data.branch.SessionMessageProtocol
import com.promenar.infinity.data.branch.SessionMessageStore
import com.promenar.infinity.data.model.ExecutionStep
import com.promenar.infinity.data.model.Message
import com.promenar.infinity.domain.branch.BranchActivity
import com.promenar.infinity.domain.branch.BranchContextMode
import com.promenar.infinity.domain.branch.BranchControls
import com.promenar.infinity.domain.branch.BranchDecision
import com.promenar.infinity.domain.branch.BranchLimits
import com.promenar.infinity.domain.branch.BranchPlan
import com.promenar.infinity.domain.branch.BranchPlanAnswer
import com.promenar.infinity.domain.branch.BranchWorkMode
import com.promenar.infinity.domain.branch.PendingBranchPlan
import com.promenar.infinity.domain.branch.SessionMessageEntry
import com.promenar.infinity.domain.model.ExecutionMode
import com.promenar.infinity.domain.model.ExecutionModeCodec
import com.promenar.infinity.resources.Res
import com.promenar.infinity.resources.branch_activity_generating
import com.promenar.infinity.resources.branch_activity_idle
import com.promenar.infinity.resources.branch_activity_queued
import com.promenar.infinity.resources.branch_activity_round_done
import com.promenar.infinity.resources.branch_activity_waiting_approval
import com.promenar.infinity.resources.branch_activity_waiting_input
import com.promenar.infinity.resources.branch_auto_wake_paused
import com.promenar.infinity.resources.branch_context_fresh
import com.promenar.infinity.resources.branch_context_inherit
import com.promenar.infinity.resources.branch_decision_declined
import com.promenar.infinity.resources.branch_decision_here
import com.promenar.infinity.resources.branch_label
import com.promenar.infinity.resources.branch_mode_differs_looser
import com.promenar.infinity.resources.branch_mode_differs_stricter
import com.promenar.infinity.resources.branch_mode_full_access
import com.promenar.infinity.resources.branch_mode_same_as_parent
import com.promenar.infinity.resources.branch_mode_workspace
import com.promenar.infinity.resources.branch_open_cd
import com.promenar.infinity.resources.branch_option_toggle
import com.promenar.infinity.resources.branch_origin_from
import com.promenar.infinity.resources.branch_origin_parent_deleted
import com.promenar.infinity.resources.branch_plan_approval
import com.promenar.infinity.resources.branch_plan_collapse
import com.promenar.infinity.resources.branch_plan_communication
import com.promenar.infinity.resources.branch_plan_context
import com.promenar.infinity.resources.branch_plan_decline
import com.promenar.infinity.resources.branch_plan_dispatch
import com.promenar.infinity.resources.branch_plan_exclusions
import com.promenar.infinity.resources.branch_plan_expand
import com.promenar.infinity.resources.branch_plan_header
import com.promenar.infinity.resources.branch_plan_here
import com.promenar.infinity.resources.branch_plan_steps
import com.promenar.infinity.resources.branch_plan_work_mode
import com.promenar.infinity.resources.branch_work_shared
import com.promenar.infinity.resources.branch_work_worktree
import com.promenar.infinity.resources.branch_worktree_approve_note
import com.promenar.infinity.resources.branch_worktree_line
import com.promenar.infinity.resources.branch_worktree_reason
import com.promenar.infinity.resources.session_message_from_branch
import com.promenar.infinity.resources.session_message_from_parent
import com.promenar.infinity.resources.session_message_from_subagent
import com.promenar.infinity.resources.session_message_open_branch
import com.promenar.infinity.resources.session_message_open_parent
import com.promenar.infinity.resources.session_message_open_subagent
import com.promenar.infinity.resources.session_message_sent_to
import com.promenar.infinity.resources.session_message_source_line
import com.promenar.infinity.ui.common.InfinityCircularProgressIndicator
import com.promenar.infinity.ui.common.InfinityButton
import com.promenar.infinity.ui.common.InfinityButtonSize
import com.promenar.infinity.ui.common.InfinityButtonVariant
import com.promenar.infinity.ui.common.InfinityMetaSeparator
import com.promenar.infinity.ui.theme.InfinityMotion
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import com.promenar.infinity.ui.common.InfinityHapticEvent
import com.promenar.infinity.ui.common.InfinityPillButton
import com.promenar.infinity.ui.common.InfinityPillRow
import com.promenar.infinity.ui.common.InfinityPillTone
import com.promenar.infinity.ui.common.InfinityScrollingLine
import com.promenar.infinity.ui.common.LocalInfinityHaptics
import com.promenar.infinity.ui.theme.InfinityMonospace
import com.promenar.infinity.ui.theme.InfinityShapeTokens
import com.promenar.infinity.ui.theme.InfinitySpacing
import com.promenar.infinity.ui.theme.InfinityTypography
import com.promenar.infinity.ui.theme.infinityDomainColors
import com.promenar.infinity.ui.settings.rememberAppDisplayLocale
import java.text.DateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.flow.map
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import org.jetbrains.compose.resources.stringResource

/** 当前会话的分支服务与跳转入口；预览与测试中为空，此时分支卡片只显示方案标题。 */
class BranchAccess(
    /** 当前会话：主会话里它是分支的父会话。 */
    val sessionId: String,
    val controls: BranchControls,
    val onOpenSession: (sessionId: String) -> Unit,
    /** 当前会话是分支时的主会话；主会话已删除时为空。 */
    val parentSessionId: String? = null,
    val parentTitle: String? = null,
    /** 当前会话是分支时的方案标题，显示在会话开头的方案入口上。 */
    val branchPlanTitle: String? = null,
)

val LocalBranchAccess = staticCompositionLocalOf<BranchAccess?> { null }

// ── 方案选项（纯函数，界面与测试共用）──

/** 方案卡片上三项可改取值的当前选择。 */
internal data class BranchPlanChoice(
    val workMode: BranchWorkMode,
    val contextMode: BranchContextMode,
    val approvalMode: ExecutionMode,
)

internal fun branchPlanInitialChoice(pending: PendingBranchPlan): BranchPlanChoice = BranchPlanChoice(
    // 方案没有给出 worktree 细节时无法新建，只能共用工作区。
    workMode = if (pending.plan.worktree == null) BranchWorkMode.SHARED else pending.plan.workMode,
    contextMode = pending.plan.contextMode,
    approvalMode = ExecutionModeCodec.parseOrWorkspace(pending.plan.approvalMode.ifBlank { pending.parentApprovalMode }),
)

/** 只有方案带了 worktree 细节时工作方式才能切换。 */
internal fun branchPlanCanToggleWorkMode(plan: BranchPlan): Boolean = plan.worktree != null

internal fun branchPlanAnswerOf(decision: BranchDecision, choice: BranchPlanChoice): BranchPlanAnswer = BranchPlanAnswer(
    decision = decision,
    workMode = choice.workMode,
    contextMode = choice.contextMode,
    approvalMode = ExecutionModeCodec.serialize(choice.approvalMode),
)

private fun BranchWorkMode.toggled() = if (this == BranchWorkMode.SHARED) BranchWorkMode.WORKTREE else BranchWorkMode.SHARED
private fun BranchContextMode.toggled() = if (this == BranchContextMode.FRESH) BranchContextMode.INHERIT else BranchContextMode.FRESH
private fun ExecutionMode.toggled() = if (this == ExecutionMode.WORKSPACE) ExecutionMode.FULL_ACCESS else ExecutionMode.WORKSPACE

// ── 已处理方案 ──

/** 回合中已处理的方案：取方案标题与用户的选择，派发时带分支会话 ID。 */
internal data class BranchPlanResolved(val title: String, val answer: BranchPlanAnswer)

private val branchJson = Json { ignoreUnknownKeys = true }

/** 从 `session_branch` 调用的参数与成功结果还原已处理方案；无法解析时返回 null，回退为普通工具行。 */
internal fun branchPlanResolved(invocation: ToolInvocationPresentation): BranchPlanResolved? {
    if (invocation.name != BranchLimits.TOOL_NAME || invocation.failed || !invocation.complete) return null
    // 只取标题：模型可能省略审批模式等字段，不按完整方案解码。
    val title = invocation.call?.toolArgs
        ?.let { runCatching { branchJson.parseToJsonElement(it) as? JsonObject }.getOrNull() }
        ?.get("title")?.let { (it as? JsonPrimitive)?.content }
        ?.takeIf(String::isNotBlank)
        ?: return null
    val answer = invocation.results.firstNotNullOfOrNull { result -> result.content?.let(::branchPlanAnswerOf) } ?: return null
    return BranchPlanResolved(title, answer)
}

/** 分支会话持久化的方案 JSON 中的标题。 */
internal fun branchPlanTitleOf(planJson: String): String? = runCatching {
    ((branchJson.parseToJsonElement(planJson) as? JsonObject)?.get("title") as? JsonPrimitive)?.content?.takeIf(String::isNotBlank)
}.getOrNull()

/** 工具结果为 `{"status", "answer", "plan", "message"}`，也兼容直接是 [BranchPlanAnswer] 的结果。 */
internal fun branchPlanAnswerOf(result: String): BranchPlanAnswer? = runCatching {
    val root = branchJson.parseToJsonElement(result) as? JsonObject ?: return null
    branchJson.decodeFromJsonElement(BranchPlanAnswer.serializer(), root["answer"] as? JsonObject ?: root)
}.getOrNull()

/** 已成功的 `session_send` 由会话记录里的“已发给「…」”呈现，不再重复为工具行；失败与进行中的照常显示。 */
internal fun sessionSendHiddenSteps(steps: List<ExecutionStep>): Set<String> =
    toolInvocations(steps)
        .filter { it.name == SESSION_SEND_TOOL && it.complete && !it.failed }
        .flatMapTo(mutableSetOf()) { invocation -> invocation.steps.map { it.id } }

private const val SESSION_SEND_TOOL = "session_send"

/** 一组工具步骤中的方案：[resolved] 渲染为分支卡片或选择摘要，[hidden] 是不再显示为工具行的步骤 ID。 */
internal data class BranchPlanSteps(val resolved: List<BranchPlanResolved>, val hidden: Set<String>)

internal fun branchPlanSteps(steps: List<ExecutionStep>): BranchPlanSteps {
    val invocations = toolInvocations(steps).filter { it.name == BranchLimits.TOOL_NAME }
    if (invocations.isEmpty()) return BranchPlanSteps(emptyList(), emptySet())
    val resolved = mutableListOf<BranchPlanResolved>()
    val hidden = mutableSetOf<String>()
    invocations.forEach { invocation ->
        val parsed = branchPlanResolved(invocation)
        // 参数不合法等失败保留为工具行；已处理与待处理的不再重复成工具行。
        if (parsed != null || !invocation.complete) invocation.steps.mapTo(hidden) { it.id }
        parsed?.let(resolved::add)
    }
    return BranchPlanSteps(resolved, hidden)
}

// ── 待处理方案卡 ──

/**
 * 待处理的工作方案卡：工作方式、上下文、审批模式三项轻点切换，完整方案可展开；
 * [onResolve] 交回用户的选择与三项最终取值。
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun BranchPlanCard(
    pending: PendingBranchPlan,
    onResolve: (BranchPlanAnswer) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    initiallyExpanded: Boolean = false,
    isAsync: Boolean = false,
    agentRunning: Boolean = false,
) {
    val haptics = LocalInfinityHaptics.current
    val plan = pending.plan
    val initial = remember(pending.toolCallId) { branchPlanInitialChoice(pending) }
    var workMode by rememberSaveable(pending.toolCallId) { mutableStateOf(initial.workMode) }
    var contextMode by rememberSaveable(pending.toolCallId) { mutableStateOf(initial.contextMode) }
    var approvalMode by rememberSaveable(pending.toolCallId) { mutableStateOf(initial.approvalMode) }
    var expanded by rememberSaveable(pending.toolCallId) { mutableStateOf(initiallyExpanded) }
    val parentMode = ExecutionModeCodec.parseOrWorkspace(pending.parentApprovalMode)
    val choice = BranchPlanChoice(workMode, contextMode, approvalMode)
    val accent = MaterialTheme.colorScheme.primary
    val animate = rememberAnimationsEnabled()
    val enter = if (animate) InfinityMotion.expandIn else EnterTransition.None
    val exit = if (animate) InfinityMotion.shrinkOut else ExitTransition.None
    val workLabel = stringResource(
        if (workMode == BranchWorkMode.WORKTREE) Res.string.branch_work_worktree else Res.string.branch_work_shared,
    )
    val contextLabel = stringResource(
        if (contextMode == BranchContextMode.INHERIT) Res.string.branch_context_inherit else Res.string.branch_context_fresh,
    )
    val modeName = stringResource(
        if (approvalMode == ExecutionMode.FULL_ACCESS) Res.string.branch_mode_full_access else Res.string.branch_mode_workspace,
    )
    val approvalLabel = if (approvalMode == parentMode) stringResource(Res.string.branch_mode_same_as_parent, modeName) else modeName
    DecisionFlowLayout(
        icon = Icons.Rounded.AccountTree,
        accent = accent,
        modifier = modifier.padding(vertical = 8.dp).testTag("CHAT_BRANCH_PLAN_CARD"),
    ) {
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
            itemVerticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                stringResource(Res.string.branch_plan_header),
                style = MaterialTheme.typography.labelMedium,
                color = accent,
                modifier = Modifier.semantics { heading() },
            )
            if (isAsync) InteractiveAsyncBadge(agentRunning = agentRunning)
        }
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            itemVerticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                plan.title,
                modifier = Modifier.padding(end = 8.dp),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
            )
            InfinityButton(
                text = stringResource(if (expanded) Res.string.branch_plan_collapse else Res.string.branch_plan_expand),
                onClick = { expanded = !expanded },
                variant = InfinityButtonVariant.Subtle,
                size = InfinityButtonSize.Compact,
                trailingIcon = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                modifier = Modifier.testTag("CHAT_BRANCH_PLAN_EXPAND"),
            )
        }
        Text(plan.goal, style = MaterialTheme.typography.bodyMedium)
        DecisionDetail(Modifier.padding(top = 10.dp)) {
            // 收起时保留实际选项、工作区去向和权限差异，展开后就地调整方案。
            Column(Modifier.fillMaxWidth()) {
                AnimatedVisibility(!expanded, enter = enter, exit = exit) {
                    Text(
                        listOf(workLabel, contextLabel, approvalLabel).joinToString(" $InfinityMetaSeparator "),
                        style = InfinityTypography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                AnimatedVisibility(expanded, enter = enter, exit = exit) {
                    Column(Modifier.fillMaxWidth()) {
                        if (plan.steps.isNotEmpty() || plan.exclusions.isNotBlank() || plan.communication.isNotBlank()) {
                            BranchPlanDetails(plan)
                            DetailRule(Modifier.padding(top = 8.dp))
                        }
                        BranchOptionRow(
                            label = stringResource(Res.string.branch_plan_work_mode),
                            value = workLabel,
                            enabled = enabled && branchPlanCanToggleWorkMode(plan),
                            tag = "CHAT_BRANCH_OPTION_WORK",
                            onToggle = { workMode = workMode.toggled() },
                        )
                        DetailRule()
                        BranchOptionRow(
                            label = stringResource(Res.string.branch_plan_context),
                            value = contextLabel,
                            enabled = enabled,
                            tag = "CHAT_BRANCH_OPTION_CONTEXT",
                            onToggle = { contextMode = contextMode.toggled() },
                        )
                        DetailRule()
                        BranchOptionRow(
                            label = stringResource(Res.string.branch_plan_approval),
                            value = approvalLabel,
                            enabled = enabled,
                            tag = "CHAT_BRANCH_OPTION_APPROVAL",
                            onToggle = { approvalMode = approvalMode.toggled() },
                        )
                    }
                }
                val worktree = plan.worktree
                if (worktree != null) {
                    AnimatedVisibility(
                        visible = workMode == BranchWorkMode.WORKTREE,
                        enter = enter,
                        exit = exit,
                    ) {
                        Column(Modifier.fillMaxWidth().padding(top = 8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            InfinityScrollingLine(Modifier.fillMaxWidth()) {
                                Text(
                                    worktree.branch,
                                    style = InfinityTypography.bodySmall.copy(fontFamily = InfinityMonospace, fontWeight = FontWeight.Medium),
                                    color = accent,
                                    maxLines = 1,
                                    softWrap = false,
                                )
                            }
                            Text(
                                stringResource(Res.string.branch_worktree_line, worktree.base, worktree.directory),
                                style = InfinityTypography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                if (worktree.reason.isBlank()) {
                                    stringResource(Res.string.branch_worktree_approve_note)
                                } else {
                                    stringResource(Res.string.branch_worktree_reason, worktree.reason, stringResource(Res.string.branch_worktree_approve_note))
                                },
                                style = InfinityTypography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
                val warningMode = rememberLastNonNull(approvalMode.takeIf { it != parentMode }, pending.toolCallId)
                AnimatedVisibility(approvalMode != parentMode, enter = enter, exit = exit) {
                    Text(
                        stringResource(
                            if (warningMode == ExecutionMode.WORKSPACE) Res.string.branch_mode_differs_stricter else Res.string.branch_mode_differs_looser,
                        ),
                        style = InfinityTypography.bodySmall,
                        color = MaterialTheme.infinityDomainColors.warning,
                        modifier = Modifier.padding(top = 8.dp).testTag("CHAT_BRANCH_MODE_WARNING"),
                    )
                }
            }
        }
        InfinityPillRow(
            modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
            spacing = 8.dp,
        ) {
            InfinityPillButton(
                text = stringResource(Res.string.branch_plan_decline),
                onClick = { onResolve(branchPlanAnswerOf(BranchDecision.DECLINE, choice)) },
                compact = true,
                enabled = enabled,
                modifier = Modifier.testTag("CHAT_BRANCH_DECLINE"),
            )
            InfinityPillButton(
                text = stringResource(Res.string.branch_plan_here),
                onClick = { onResolve(branchPlanAnswerOf(BranchDecision.HERE, choice)) },
                compact = true,
                enabled = enabled,
                modifier = Modifier.testTag("CHAT_BRANCH_HERE"),
            )
            InfinityPillButton(
                text = stringResource(Res.string.branch_plan_dispatch),
                onClick = {
                    haptics.perform(InfinityHapticEvent.CONFIRM)
                    onResolve(branchPlanAnswerOf(BranchDecision.DISPATCH, choice))
                },
                tone = if (approvalMode == ExecutionMode.FULL_ACCESS) InfinityPillTone.DESTRUCTIVE else InfinityPillTone.PRIMARY,
                compact = true,
                enabled = enabled,
                modifier = Modifier.testTag("CHAT_BRANCH_DISPATCH"),
            )
        }
    }
}

/** 方案卡片上的一行可切换选项：左侧名称，右侧当前取值与切换箭头。 */
@Composable
private fun BranchOptionRow(label: String, value: String, enabled: Boolean, tag: String, onToggle: () -> Unit) {
    val haptics = LocalInfinityHaptics.current
    val toggleLabel = stringResource(Res.string.branch_option_toggle)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = InfinitySpacing.RowSingleLineHeight)
            .then(
                if (enabled) {
                    Modifier.clickable(onClickLabel = toggleLabel, role = Role.Button) {
                        haptics.perform(InfinityHapticEvent.SELECTION)
                        onToggle()
                    }
                } else {
                    Modifier
                },
            )
            .semantics(mergeDescendants = true) {}
            .testTag(tag),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            softWrap = false,
            modifier = Modifier.padding(end = 12.dp),
        )
        // 右侧取值单行展示，超出时停靠末尾并左缘渐隐横滑，保证同卡三行选项严格等高。
        Box(
            modifier = Modifier.weight(1f),
            contentAlignment = Alignment.CenterEnd,
        ) {
            InfinityScrollingLine(alignEnd = true) {
                Text(
                    value,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    softWrap = false,
                )
            }
        }
        // 不可切换时仍占位，三行取值保持右对齐。
        Box(Modifier.padding(start = 6.dp).size(18.dp), contentAlignment = Alignment.Center) {
            if (enabled) Icon(Icons.Rounded.UnfoldMore, contentDescription = null, modifier = Modifier.size(18.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun BranchPlanDetails(plan: BranchPlan) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("CHAT_BRANCH_PLAN_DETAILS"),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        if (plan.steps.isNotEmpty()) {
            Text(stringResource(Res.string.branch_plan_steps), style = InfinityTypography.labelMedium)
            plan.steps.forEachIndexed { index, step ->
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Top) {
                    Text(
                        (index + 1).toString().padStart(2, '0'),
                        style = InfinityTypography.bodySmall.copy(fontFamily = InfinityMonospace),
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Text(step, style = InfinityTypography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        if (plan.exclusions.isNotBlank()) BranchDetailSection(stringResource(Res.string.branch_plan_exclusions), plan.exclusions)
        if (plan.communication.isNotBlank()) BranchDetailSection(stringResource(Res.string.branch_plan_communication), plan.communication)
    }
}

@Composable
private fun BranchDetailSection(title: String, body: String) {
    Column {
        Text(title, style = InfinityTypography.bodySmall.copy(fontWeight = FontWeight.Medium), color = MaterialTheme.colorScheme.onSurface)
        Text(body.trim(), style = InfinityTypography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

// ── 已处理方案与分支卡片 ──

/** 已处理方案：派发的显示分支卡片，在此执行与不需要的显示一行摘要。 */
@Composable
internal fun BranchPlanResolvedView(resolved: BranchPlanResolved, modifier: Modifier = Modifier) {
    val branchId = resolved.answer.branchSessionId
    if (resolved.answer.decision == BranchDecision.DISPATCH && branchId != null) {
        val access = LocalBranchAccess.current
        BranchCard(
            sessionId = branchId,
            fallbackTitle = resolved.title,
            modifier = modifier,
            onOpen = access?.let { { it.onOpenSession(branchId) } },
        )
        return
    }
    val here = resolved.answer.decision == BranchDecision.HERE
    Row(
        modifier = modifier.fillMaxWidth().padding(vertical = 4.dp).testTag("CHAT_BRANCH_DECISION"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Icon(
            if (here) Icons.Rounded.Done else Icons.Rounded.Close,
            contentDescription = null,
            modifier = Modifier.size(16.dp),
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            stringResource(if (here) Res.string.branch_decision_here else Res.string.branch_decision_declined, resolved.title),
            style = InfinityTypography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** 主会话里的分支卡片：读取分支实时状态；分支服务不可用或分支已删除时只显示方案标题。 */
@Composable
internal fun BranchCard(sessionId: String, fallbackTitle: String, modifier: Modifier = Modifier, onOpen: (() -> Unit)? = null) {
    val access = LocalBranchAccess.current
    val summary = if (access != null) {
        val flow = remember(access.sessionId, sessionId) {
            access.controls.observeBranches(access.sessionId).map { branches ->
                branches.firstOrNull { branch -> branch.sessionId == sessionId }
            }
        }
        flow.collectAsState(initial = null).value
    } else {
        null
    }
    BranchCardContent(
        title = summary?.title ?: fallbackTitle,
        activity = summary?.activity,
        completedRounds = summary?.completedRounds ?: 0,
        worktreeBranch = summary?.worktreeBranch,
        modifier = modifier,
        onOpen = onOpen,
    )
}

@Composable
internal fun BranchCardContent(
    title: String,
    activity: BranchActivity?,
    completedRounds: Int,
    worktreeBranch: String?,
    modifier: Modifier = Modifier,
    onOpen: (() -> Unit)? = null,
) {
    val openLabel = stringResource(Res.string.branch_open_cd)
    val cardShape = InfinityShapeTokens.Field
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
            .clip(cardShape)
            .background(chatCardContainerColor(), cardShape)
            .border(0.5.dp, chatCardBorderColor(), cardShape)
            .then(if (onOpen != null) Modifier.clickable(onClickLabel = openLabel, role = Role.Button, onClick = onOpen) else Modifier)
            .heightIn(min = InfinitySpacing.MinimumTouchTarget)
            .padding(start = 12.dp, end = 4.dp, top = 10.dp, bottom = 10.dp)
            .testTag("CHAT_BRANCH_CARD"),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            BranchActivityIcon(activity)
            Spacer(Modifier.width(8.dp))
            Text(
                stringResource(Res.string.branch_label),
                style = InfinityTypography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
                maxLines = 1,
                softWrap = false,
            )
            Spacer(Modifier.width(6.dp))
            Text(
                title,
                style = InfinityTypography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            if (worktreeBranch != null) {
                BranchWorktreeTag(worktreeBranch, Modifier.padding(start = 6.dp))
            }
            if (onOpen != null) Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
            else Spacer(Modifier.width(8.dp))
        }
        val status = branchActivityText(activity, completedRounds)
        if (status != null) {
            Text(
                status,
                style = InfinityTypography.labelSmall,
                color = if (activity == BranchActivity.WAITING_INPUT || activity == BranchActivity.WAITING_APPROVAL) {
                    MaterialTheme.infinityDomainColors.warning
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(start = 24.dp, end = 8.dp),
            )
        }
    }
}

/** worktree 分支名标签，用于分支卡片、首页分组与会话顶栏。 */
@Composable
internal fun BranchWorktreeTag(branch: String, modifier: Modifier = Modifier) {
    Text(
        branch,
        style = InfinityTypography.labelSmall.copy(fontFamily = InfinityMonospace),
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 1,
        overflow = TextOverflow.MiddleEllipsis,
        modifier = modifier
            .widthIn(max = 160.dp)
            .background(MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.6f), RoundedCornerShape(6.dp))
            .padding(horizontal = 6.dp, vertical = 1.dp),
    )
}

@Composable
private fun BranchActivityIcon(activity: BranchActivity?) {
    Box(Modifier.size(16.dp), contentAlignment = Alignment.Center) {
        when (activity) {
            BranchActivity.GENERATING -> InfinityCircularProgressIndicator(
                modifier = Modifier.size(14.dp),
                strokeWidth = 2.dp,
                color = MaterialTheme.colorScheme.primary,
            )
            BranchActivity.QUEUED -> Icon(Icons.Rounded.Schedule, null, Modifier.size(16.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
            BranchActivity.WAITING_INPUT -> Icon(Icons.AutoMirrored.Rounded.HelpOutline, null, Modifier.size(16.dp), tint = MaterialTheme.infinityDomainColors.warning)
            BranchActivity.WAITING_APPROVAL -> Icon(Icons.Rounded.VerifiedUser, null, Modifier.size(16.dp), tint = MaterialTheme.infinityDomainColors.warning)
            BranchActivity.ROUND_DONE -> Icon(Icons.Rounded.CheckCircle, null, Modifier.size(16.dp), tint = MaterialTheme.colorScheme.primary)
            BranchActivity.IDLE, null -> Icon(Icons.Rounded.AccountTree, null, Modifier.size(16.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
internal fun branchActivityText(activity: BranchActivity?, completedRounds: Int): String? = when (activity) {
    BranchActivity.GENERATING -> stringResource(Res.string.branch_activity_generating)
    BranchActivity.QUEUED -> stringResource(Res.string.branch_activity_queued)
    BranchActivity.WAITING_INPUT -> stringResource(Res.string.branch_activity_waiting_input)
    BranchActivity.WAITING_APPROVAL -> stringResource(Res.string.branch_activity_waiting_approval)
    BranchActivity.IDLE -> stringResource(Res.string.branch_activity_idle)
    BranchActivity.ROUND_DONE -> stringResource(Res.string.branch_activity_round_done, completedRounds.coerceAtLeast(1))
    null -> null
}

// ── 会话间消息 ──

/** 会话记录中的会话间消息：收到的显示来源分隔线与正文卡片，发出的显示“已发给「…」”。 */
@Composable
internal fun SessionMessageRow(entry: SessionMessageEntry, modifier: Modifier = Modifier, onOpenPeer: (() -> Unit)? = null) {
    if (entry.direction == SessionMessageEntry.Direction.SENT) {
        Row(
            modifier = modifier
                .fillMaxWidth()
                .padding(vertical = 4.dp)
                .background(MaterialTheme.colorScheme.surfaceContainer, InfinityShapeTokens.Medium)
                .semantics(mergeDescendants = true) {}
                .padding(horizontal = 10.dp, vertical = 8.dp)
                .testTag("CHAT_SESSION_MESSAGE_SENT"),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                Icons.AutoMirrored.Rounded.Send,
                contentDescription = null,
                modifier = Modifier.padding(top = 2.dp).size(16.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Column(Modifier.weight(1f)) {
                Text(
                    stringResource(Res.string.session_message_sent_to, entry.peerTitle),
                    style = InfinityTypography.bodySmall.copy(fontWeight = FontWeight.Medium),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(entry.text.trim(), style = InfinityTypography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        return
    }
    val source = when (entry.peerRelation) {
        SessionMessageEntry.PeerRelation.PARENT -> stringResource(Res.string.session_message_from_parent)
        SessionMessageEntry.PeerRelation.BRANCH -> stringResource(Res.string.session_message_from_branch, entry.peerTitle)
        SessionMessageEntry.PeerRelation.SUBAGENT -> stringResource(Res.string.session_message_from_subagent, entry.peerTitle)
    }
    val locale = rememberAppDisplayLocale()
    val time = remember(entry.at, locale) { DateFormat.getTimeInstance(DateFormat.SHORT, locale).format(Date(entry.at)) }
    Column(
        modifier = modifier.fillMaxWidth().padding(vertical = 4.dp).testTag("CHAT_SESSION_MESSAGE_RECEIVED"),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            HorizontalDivider(Modifier.weight(1f), color = MaterialTheme.colorScheme.outlineVariant)
            Text(
                stringResource(Res.string.session_message_source_line, time, source),
                style = InfinityTypography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(4f, fill = false),
            )
            HorizontalDivider(Modifier.weight(1f), color = MaterialTheme.colorScheme.outlineVariant)
        }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surfaceContainer, InfinityShapeTokens.Field)
                .padding(start = 12.dp, end = 12.dp, top = 10.dp, bottom = if (onOpenPeer != null) 2.dp else 10.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(Icons.AutoMirrored.Rounded.Reply, contentDescription = null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.primary)
                Text(source, style = InfinityTypography.labelMedium, color = MaterialTheme.colorScheme.primary, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Text(entry.text.trim(), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
            if (onOpenPeer != null) {
                InfinityPillButton(
                    text = stringResource(
                        when (entry.peerRelation) {
                            SessionMessageEntry.PeerRelation.PARENT -> Res.string.session_message_open_parent
                            SessionMessageEntry.PeerRelation.BRANCH -> Res.string.session_message_open_branch
                            SessionMessageEntry.PeerRelation.SUBAGENT -> Res.string.session_message_open_subagent
                        },
                    ),
                    onClick = onOpenPeer,
                    icon = Icons.AutoMirrored.Rounded.OpenInNew,
                    compact = true,
                    modifier = Modifier.testTag("CHAT_SESSION_MESSAGE_OPEN"),
                )
            }
        }
    }
}

/** 会话记录条目：发送副本、发给子代理的记录、收到的会话消息，以及自动处理暂停标记。 */
@Composable
internal fun SessionRecordRows(message: Message, modifier: Modifier = Modifier) {
    if (message.name == SessionMessageStore.PAUSED_MESSAGE_NAME) {
        BranchAutoWakePausedNotice(modifier)
        return
    }
    val access = LocalBranchAccess.current
    val entries = remember(message.id, message.content) { SessionMessageProtocol.entries(message) }
    Column(modifier.fillMaxWidth()) {
        entries.forEach { entry ->
            // 子代理没有独立会话页，只有主会话与分支可以跳转。
            val open = access?.takeIf { entry.peerRelation != SessionMessageEntry.PeerRelation.SUBAGENT }
                ?.let { target -> { target.onOpenSession(entry.peerId) } }
            SessionMessageRow(entry, onOpenPeer = open)
        }
    }
}

/** 连续被会话消息唤醒达到上限后的提示：之后的消息只写入，等用户回来继续。 */
@Composable
internal fun BranchAutoWakePausedNotice(modifier: Modifier = Modifier) {
    InfinityStatusStrip(
        kind = InfinityStatusKind.Warning,
        message = stringResource(Res.string.branch_auto_wake_paused, BranchLimits.MAX_AUTO_WAKES),
        modifier = modifier
            .padding(vertical = 4.dp)
            .semantics(mergeDescendants = true) {}
            .testTag("CHAT_BRANCH_WAKE_PAUSED"),
    )
}

/** 分支会话开头的方案入口：“由「主会话」派发 · 工作方案”，点开回到主会话。 */
@Composable
internal fun BranchOriginCard(parentTitle: String?, goal: String, modifier: Modifier = Modifier, onOpenParent: (() -> Unit)? = null) {
    val openLabel = stringResource(Res.string.session_message_open_parent)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
            .clip(InfinityShapeTokens.Field)
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .then(if (onOpenParent != null) Modifier.clickable(onClickLabel = openLabel, role = Role.Button, onClick = onOpenParent) else Modifier)
            .heightIn(min = InfinitySpacing.MinimumTouchTarget)
            .padding(start = 12.dp, end = 4.dp, top = 10.dp, bottom = 10.dp)
            .testTag("CHAT_BRANCH_ORIGIN"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Icon(Icons.Rounded.AccountTree, contentDescription = null, modifier = Modifier.size(18.dp), tint = MaterialTheme.colorScheme.primary)
        Column(Modifier.weight(1f)) {
            Text(
                if (parentTitle == null) {
                    stringResource(Res.string.branch_origin_parent_deleted)
                } else {
                    stringResource(Res.string.branch_origin_from, parentTitle)
                },
                style = InfinityTypography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(goal, style = InfinityTypography.bodyMedium, color = MaterialTheme.colorScheme.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        if (onOpenParent != null) Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
