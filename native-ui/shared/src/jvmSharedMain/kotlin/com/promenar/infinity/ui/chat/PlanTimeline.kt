package com.promenar.infinity.ui.chat

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.promenar.infinity.resources.Res
import com.promenar.infinity.resources.chat_task_clear_completed
import com.promenar.infinity.resources.chat_task_step_doing
import com.promenar.infinity.resources.chat_task_step_done
import com.promenar.infinity.resources.chat_task_step_dropped
import com.promenar.infinity.resources.chat_task_step_todo
import com.promenar.infinity.ui.chat.components.TaskStatusDot
import com.promenar.infinity.ui.chat.components.runPlanCurrentStepId
import com.promenar.infinity.ui.common.InfinityButton
import com.promenar.infinity.ui.common.InfinityButtonSize
import com.promenar.infinity.ui.common.InfinityButtonVariant
import com.promenar.infinity.ui.common.InfinityDropdownMenu
import com.promenar.infinity.ui.common.infinityPointerHand
import com.promenar.infinity.ui.common.network.rememberAnimationsEnabled
import com.promenar.infinity.ui.testing.UiTags
import com.promenar.infinity.ui.theme.InfinityMotion
import org.jetbrains.compose.resources.stringResource

internal class PlanViewState(folded: Boolean) {
    var folded by mutableStateOf(folded)
    var showAll by mutableStateOf(false)
}

@Composable
internal fun PlanGoalButton(plan: TaskPanelUiState, generating: Boolean, onCollapse: () -> Unit, onClear: () -> Unit) {
    var open by remember(plan.planId) { mutableStateOf(false) }
    val colors = MaterialTheme.colorScheme
    Box {
        TaskIconButton(Icons.Outlined.Info, inspectorWords("查看完整计划目标", "Show plan goal"),
            { open = !open }, "desktop_plan_info", active = open, modifier = Modifier.size(32.dp))
        InfinityDropdownMenu(
            expanded = open, onDismissRequest = { open = false },
            maxWidth = 368.dp, alignToAnchorEnd = true,
        ) {
            Column(Modifier.widthIn(max = 352.dp).padding(horizontal = 10.dp, vertical = 5.dp)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(inspectorWords("计划目标", "Plan goal"), Modifier.weight(1f),
                        fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = colors.onSurface)
                    TaskIconButton(Icons.Rounded.Close, inspectorWords("关闭详情", "Close details"), { open = false }, "desktop_plan_info_close", modifier = Modifier.size(32.dp))
                }
                Text(plan.title.ifBlank { inspectorWords("任务计划", "Plan") },
                    Modifier.padding(vertical = 6.dp).testTag("desktop_plan_goal"),
                    color = colors.onSurfaceVariant, fontSize = if (touchTasks()) 14.sp else 13.sp, lineHeight = 21.sp)
                if (!plan.isCompleted || !generating) {
                    InfinityButton(
                        text = if (plan.isCompleted) stringResource(Res.string.chat_task_clear_completed)
                            else inspectorWords("收起计划", "Collapse plan"),
                        onClick = {
                            open = false
                            if (plan.isCompleted) onClear() else onCollapse()
                        },
                        size = if (touchTasks()) InfinityButtonSize.Standard else InfinityButtonSize.Compact, variant = InfinityButtonVariant.Subtle,
                        modifier = Modifier.padding(top = 5.dp).heightIn(min = if (touchTasks()) 48.dp else 32.dp).testTag(UiTags.CHAT_TASK_CLOSE),
                    )
                }
            }
        }
    }
}

@Composable
internal fun PlanTimeline(plan: TaskPanelUiState, limit: Int, generating: Boolean) {
    val current = runPlanCurrentStepId(plan)
    val rows = remember(plan.steps, current, limit) { planPreviewSteps(plan.steps, current, limit) }
    BoxWithConstraints(Modifier.fillMaxWidth().testTag("desktop_plan_steps")) {
        val narrow = maxWidth < 340.dp && (!touchTasks() || maxWidth < 280.dp)
        Column(Modifier.fillMaxWidth().padding(top = 1.dp, bottom = 6.dp)) {
            rows.forEachIndexed { index, step ->
                key(plan.planId, step.id) {
                    if (step.isGroup) {
                        Text(step.title, Modifier.padding(start = 5.dp + 12.dp * step.depth.coerceAtMost(5), top = 6.dp, bottom = 4.dp),
                            fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)
                    } else {
                        fun connects(i: Int) = rows.getOrNull(i)?.let { !it.isGroup && it.depth == step.depth } == true
                        PlanTimelineStep(step, current == step.id, generating, plan.shouldPulse, narrow,
                            before = connects(index - 1), after = connects(index + 1))
                    }
                }
            }
        }
    }
}

@Composable
private fun PlanTimelineStep(
    step: TaskPanelStep,
    current: Boolean,
    generating: Boolean,
    pulse: Boolean,
    narrow: Boolean,
    before: Boolean,
    after: Boolean,
) {
    val colors = MaterialTheme.colorScheme
    val touch = touchTasks()
    val animate = rememberAnimationsEnabled()
    val dropped = step.status == TaskPanelStepStatus.DROPPED
    val done = step.status == TaskPanelStepStatus.DONE
    val status = stringResource(when (step.status) {
        TaskPanelStepStatus.TODO -> Res.string.chat_task_step_todo
        TaskPanelStepStatus.DOING -> Res.string.chat_task_step_doing
        TaskPanelStepStatus.DONE -> Res.string.chat_task_step_done
        TaskPanelStepStatus.DROPPED -> Res.string.chat_task_step_dropped
    })
    var expanded by remember(step.title) { mutableStateOf(false) }
    var truncated by remember(step.title) { mutableStateOf(false) }
    val expand = expanded || truncated
    val indent = 5.dp + 12.dp * (step.depth - 1).coerceIn(0, 5)
    val label = if (generating) inspectorWords("进行中", "Active") else inspectorWords("待继续", "Paused")
    Row(
        Modifier.fillMaxWidth().testTag("desktop_plan_step_${step.id}")
            .then(if (animate) Modifier.animateContentSize(InfinityMotion.contentSizeSpec()) else Modifier)
            .then(if (expand) Modifier.infinityPointerHand().clickable(
                role = Role.Button,
                onClickLabel = if (expanded) inspectorWords("收起步骤", "Collapse step") else inspectorWords("展开步骤", "Expand step"),
            ) { expanded = !expanded } else Modifier)
            .semantics(mergeDescendants = true) { stateDescription = if (current) label else status }
            .heightIn(min = if (touch && expand) 48.dp else 0.dp)
            .padding(start = indent, end = 8.dp)
            .drawWithContent {
                // 连线在每行内分段绘制，避免尺寸动画裁掉跨行的部分。
                val x = 8.5.dp.toPx()
                val color = colors.primary.copy(alpha = .23f)
                if (before) drawLine(color, Offset(x, 0f), Offset(x, (if (touch) 13.dp else 7.dp).toPx()), 1.dp.toPx())
                if (after) drawLine(color, Offset(x, (if (touch) 31.dp else 25.dp).toPx()), Offset(x, size.height), 1.dp.toPx())
                drawContent()
            }
            .padding(vertical = if (touch) 12.dp else 6.dp),
        horizontalArrangement = Arrangement.spacedBy(11.dp),
    ) {
        Box(Modifier.width(17.dp).height(20.dp), contentAlignment = Alignment.Center) {
            when {
                done -> Icon(Icons.Rounded.Check, null, Modifier.size(16.dp), tint = colors.primary)
                dropped -> Icon(Icons.Rounded.Remove, null, Modifier.size(15.dp), tint = colors.outline)
                current -> {
                    val glow = remember(colors.primary) {
                        Brush.radialGradient(listOf(colors.primary.copy(alpha = .46f), Color.Transparent))
                    }
                    Box(Modifier.size(17.dp).drawWithContent {
                        drawCircle(glow)
                        if (!pulse || !animate) drawCircle(colors.primary, radius = 4.dp.toPx())
                        drawContent()
                    }, contentAlignment = Alignment.Center) {
                        if (pulse && animate) TaskStatusDot(pulsing = true, color = colors.primary)
                    }
                }
                else -> Icon(Icons.Rounded.RadioButtonUnchecked, null, Modifier.size(14.dp), tint = colors.outline)
            }
        }
        Text(step.title, Modifier.weight(1f), fontSize = if (narrow && !touch) 13.sp else 14.sp, lineHeight = 20.sp,
            fontWeight = if (current) FontWeight.Medium else FontWeight.Normal,
            textDecoration = if (dropped) TextDecoration.LineThrough else TextDecoration.None,
            color = when {
                current -> colors.onSurface
                done || dropped -> colors.onSurfaceVariant.copy(alpha = .82f)
                else -> colors.onSurfaceVariant
            },
            maxLines = if (expanded) Int.MAX_VALUE else 3, overflow = TextOverflow.Ellipsis,
            onTextLayout = { if (!expanded) truncated = it.hasVisualOverflow })
        if (current && !narrow) {
            Text(label, color = colors.primary, fontSize = if (touch) 12.sp else 11.sp, lineHeight = 20.sp, maxLines = 1, softWrap = false)
        }
        if (expand) {
            Icon(if (expanded) Icons.Rounded.KeyboardArrowUp else Icons.Rounded.KeyboardArrowDown,
                null, Modifier.size(16.dp), tint = colors.onSurfaceVariant)
        }
    }
}
