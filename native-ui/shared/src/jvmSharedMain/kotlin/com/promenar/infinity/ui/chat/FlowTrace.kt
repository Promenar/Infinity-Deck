package com.promenar.infinity.ui.chat

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import com.promenar.infinity.ui.common.InfinityMetaLine
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.promenar.infinity.data.model.ExecutionStep
import com.promenar.infinity.domain.ask.AskUserLimits
import com.promenar.infinity.domain.branch.BranchLimits
import com.promenar.infinity.domain.secret.SecretIoLimits
import com.promenar.infinity.resources.Res
import com.promenar.infinity.resources.common_state_collapsed
import com.promenar.infinity.resources.common_state_expanded
import com.promenar.infinity.resources.turn_collapse_cd_collapse
import com.promenar.infinity.resources.turn_collapse_cd_expand
import com.promenar.infinity.ui.common.InfinityButtonSurface
import com.promenar.infinity.ui.common.InfinityButtonVariant
import com.promenar.infinity.ui.common.network.rememberAnimationsEnabled
import org.jetbrains.compose.resources.stringResource

/** 只表示本轮连续的执行记录，正文、独立交互卡以及明确不同的计划项均截断连线。 */
internal data class FlowTracePosition(val incoming: Boolean, val outgoing: Boolean)

private val detachedTools = setOf(
    AskUserLimits.TOOL_NAME, BranchLimits.TOOL_NAME, SecretIoLimits.REQUEST_TOOL_NAME,
    SecretIoLimits.SHOW_TOOL_NAME, "session_send",
)

private fun PipelineStep?.onFlowTrace(): Boolean = when (this) {
    is PipelineStep.Thinking -> true
    is PipelineStep.ToolExec -> steps.isNotEmpty() && steps.none { it.toolName in detachedTools }
    else -> false
}

internal fun flowTracePosition(steps: List<PipelineStep>, index: Int): FlowTracePosition {
    val visible = steps.getOrNull(index).onFlowTrace()
    return FlowTracePosition(
        visible && steps.getOrNull(index - 1).onFlowTrace(),
        visible && steps.getOrNull(index + 1).onFlowTrace(),
    )
}

internal fun flowTraceConnected(left: List<ExecutionStep>, right: List<ExecutionStep>): Boolean {
    val previous = left.lastOrNull { !it.taskStepId.isNullOrBlank() }?.taskStepId
    val next = right.firstOrNull { !it.taskStepId.isNullOrBlank() }?.taskStepId
    return previous == null || next == null || previous == next
}

/** 沿用工具调用与回执的原配对规则。并行未结束调用和编辑批次保留原汇总的生命周期。 */
internal fun flowTraceGroups(steps: List<ExecutionStep>, recent: Int): List<List<ExecutionStep>> {
    if (steps.size < 2) return listOf(steps)
    val calls = toolInvocations(steps)
    if (calls.size < 2 || calls.subList(0, calls.lastIndex).any { !it.complete } ||
        calls.any { toolSummaryAction(it.name) == ToolSummaryAction.FILE_EDIT }
    ) return listOf(steps)
    val split = if (calls.size <= recent + 1) 0 else calls.size - recent
    return buildList {
        if (split > 0) add(calls.subList(0, split).flatMap { it.steps })
        calls.subList(split, calls.size).forEach { add(it.steps) }
    }
}

@Composable
internal fun FlowTraceTools(
    steps: List<ExecutionStep>,
    position: FlowTracePosition,
    executing: Boolean,
    turnActive: Boolean,
    fontSize: Int,
    commandOutputTarget: (String) -> Pair<String, String>?,
    live: LiveStep?,
    fileBatch: LiveFileEditBatchState?,
) {
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val recent = if (maxWidth < 500.dp) 3 else 4
        val rows = remember(steps, recent, fileBatch != null) {
            if (fileBatch != null) listOf(steps) else flowTraceGroups(steps, recent)
        }
        Column {
            rows.forEachIndexed { i, group ->
                key(group.firstOrNull()?.id) {
                    val incoming = if (i == 0) position.incoming else flowTraceConnected(rows[i - 1], group)
                    val outgoing = if (i == rows.lastIndex) position.outgoing else flowTraceConnected(group, rows[i + 1])
                    InlineToolRow(
                        steps = group,
                        isExecuting = executing && i == rows.lastIndex,
                        fontSize = fontSize,
                        turnActive = turnActive,
                        commandOutputTarget = commandOutputTarget,
                        live = live?.takeIf { current -> group.any { it.id == current.targetId } },
                        liveFileEditBatch = fileBatch,
                        trace = FlowTracePosition(incoming, outgoing),
                    )
                }
            }
        }
    }
}

@Composable
internal fun FlowTraceGlyph(icon: ImageVector) {
    Icon(
        icon, null, modifier = Modifier.padding(end = 8.dp).size(16.dp),
        tint = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

/** 动画只在真实步骤接棒时绘制一次；节点随同一行详情展开，连线始终贯穿详情高度。 */
@Composable
internal fun Modifier.flowTrace(
    position: FlowTracePosition?,
    live: Boolean,
    expanded: Boolean = false,
    failed: Boolean = false,
): Modifier {
    if (position == null) return this
    val colors = MaterialTheme.colorScheme
    val motion = rememberAnimationsEnabled() && !LocalInspectionMode.current
    val active = live || expanded
    val tone by animateColorAsState(
        when {
            failed -> colors.error
            active -> colors.primary
            else -> lerp(colors.onSurfaceVariant, colors.primary, .20f)
        },
        tween(if (motion) 180 else 0),
    )
    val progress = if (live && motion && position.incoming) {
        val pulse = remember { Animatable(0f) }
        LaunchedEffect(pulse) { pulse.animateTo(1f, tween(340)) }
        pulse
    } else null
    return drawWithCache {
        val x = if (layoutDirection == LayoutDirection.Ltr) 13.dp.toPx() else size.width - 13.dp.toPx()
        val y = minOf(size.height, CompactStepRowHeight.toPx()) / 2
        val radius = (if (active) 5.dp else 3.3.dp).toPx()
        val center = Offset(x, y)
        val pen = 1.dp.toPx()
        val stroke = Stroke(pen)
        onDrawBehind {
            if (size.height <= 0f) return@onDrawBehind
            val wire = tone.copy(alpha = if (active) .42f else .26f)
            if (position.incoming) {
                drawLine(wire, Offset(x, 0f), Offset(x, y - radius), pen)
                val phase = progress?.value ?: 1f
                if (phase < 1f) {
                    val dot = Offset(x, phase * (y - radius))
                    drawCircle(tone.copy(.14f), 4.dp.toPx(), dot)
                    drawCircle(tone, 1.5.dp.toPx(), dot)
                }
            }
            if (position.outgoing) drawLine(wire, Offset(x, y + radius), Offset(x, size.height), pen)
            if (active) {
                drawCircle(tone.copy(.09f), 9.dp.toPx(), center)
                drawCircle(tone, radius, center, style = stroke)
                drawCircle(tone, 2.dp.toPx(), center)
            } else drawCircle(tone.copy(.65f), radius, center)
        }
    }.padding(start = 30.dp)
}

@Composable
internal fun FlowTraceSummary(summary: TurnProcessSummary, expanded: Boolean, onToggle: () -> Unit) {
    val label = turnProcessSummarySegments(summary).map { it.toString() }
    val state = stringResource(if (expanded) Res.string.common_state_expanded else Res.string.common_state_collapsed)
    val action = stringResource(if (expanded) Res.string.turn_collapse_cd_collapse else Res.string.turn_collapse_cd_expand)
    val angle by animateFloatAsState(if (expanded) 180f else 0f, tween(if (rememberAnimationsEnabled()) 180 else 0))
    InfinityButtonSurface(
        onClick = onToggle,
        variant = InfinityButtonVariant.Subtle,
        modifier = Modifier.padding(vertical = 3.dp).testTag(TURN_PROCESS_TOGGLE_TAG).semantics {
            stateDescription = state
            onClick(label = action, action = null)
        },
        minHeight = 30.dp,
        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
    ) { ink ->
        Icon(Icons.Rounded.Timeline, null, Modifier.size(15.dp), tint = ink)
        Spacer(Modifier.width(6.dp))
        InfinityMetaLine(
            label, Modifier.weight(1f, fill = false), style = MaterialTheme.typography.labelMedium, color = ink,
            maxLines = 1,
        )
        Spacer(Modifier.width(6.dp))
        Icon(Icons.Rounded.ExpandMore, null, Modifier.size(17.dp).rotate(angle), tint = ink)
    }
}
