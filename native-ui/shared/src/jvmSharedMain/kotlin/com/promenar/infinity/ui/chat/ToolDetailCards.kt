package com.promenar.infinity.ui.chat

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.promenar.infinity.resources.Res
import com.promenar.infinity.resources.tool_card_fields_arguments
import com.promenar.infinity.resources.tool_card_fields_collapse
import com.promenar.infinity.resources.tool_card_fields_expand
import com.promenar.infinity.resources.tool_card_fields_result
import com.promenar.infinity.resources.tool_card_job_log_empty
import com.promenar.infinity.resources.tool_card_job_log_truncated
import com.promenar.infinity.resources.tool_card_job_stop
import com.promenar.infinity.resources.tool_card_plan_all_done
import com.promenar.infinity.resources.tool_card_plan_current
import com.promenar.infinity.resources.tool_card_plan_just_done
import com.promenar.infinity.resources.tool_card_plan_position
import com.promenar.infinity.resources.tool_card_plan_state_current
import com.promenar.infinity.resources.tool_card_plan_state_done
import com.promenar.infinity.resources.tool_card_plan_state_todo
import com.promenar.infinity.resources.tool_card_run_elapsed
import com.promenar.infinity.resources.tool_card_run_exit_code
import com.promenar.infinity.resources.tool_card_run_started
import com.promenar.infinity.ui.common.InfinityDisclosureRow
import com.promenar.infinity.ui.common.InfinityPillButton
import com.promenar.infinity.ui.common.InfinityPillTone
import com.promenar.infinity.ui.theme.InfinityMonospace
import com.promenar.infinity.ui.theme.InfinityMotion
import com.promenar.infinity.ui.theme.InfinityShapeTokens
import com.promenar.infinity.ui.theme.InfinitySpacing
import com.promenar.infinity.ui.theme.InfinityTypography
import com.promenar.infinity.ui.theme.infinityDomainColors
import java.text.DateFormat
import java.util.Date
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource

/** 会话级计划回放结果：调用步骤 id（`消息id::步骤id`）→ 调用前后的计划树；由会话页按消息列表提供。 */
internal val LocalPlanCallSnapshots = compositionLocalOf<Map<String, PlanCallSnapshot>> { emptyMap() }

/** 跨端后台任务卡运行时桥接；Android 端默认回退到 `LocalAgentActivity`，桌面端由会话宿主注入。 */
internal interface BackgroundJobCardBridge {
    fun observeRunning(jobId: String): Flow<Boolean>
    suspend fun stop(jobId: String)
    val openLogAction: ((String) -> Unit)?
}

internal val LocalBackgroundJobCardBridge = compositionLocalOf<BackgroundJobCardBridge?> { null }

@Composable
internal expect fun currentBackgroundJobCardBridge(): BackgroundJobCardBridge?

private const val PLAN_CARD_TAG = "CHAT_TOOL_PLAN_CARD"
private const val COMMAND_OUTPUT_TAG = "CHAT_TOOL_RESULT"
private const val JOB_STOP_TAG = "CHAT_TOOL_JOB_STOP"
private const val FIELDS_ARGUMENTS_TAG = "CHAT_TOOL_FIELDS_ARGUMENTS"
private const val FIELDS_RESULT_TAG = "CHAT_TOOL_FIELDS_RESULT"

private val InnerShape = InfinityShapeTokens.Small
private val TagShape = InfinityShapeTokens.Small

@Composable
internal fun toolTextString(text: ToolText): String {
    val resolvedArgs = Array<Any>(text.args.size) { index ->
        val item = text.args[index]
        if (item is ToolText) toolTextString(item) else item
    }
    return stringResource(text.resource, *resolvedArgs)
}

/** 计划工具调用的清单模型；不是计划工具、调用失败或没有可知的计划时为 null。 */
@Composable
internal fun rememberPlanCardModel(invocation: ToolInvocationPresentation): PlanCardModel? {
    val name = invocation.name
    val key = invocation.call?.id
    if (name !in PLAN_CARD_TOOLS || key == null || invocation.failed) return null
    val snapshots = LocalPlanCallSnapshots.current
    return remember(invocation, snapshots) {
        val snapshot = snapshots[key]
            ?: standalonePlanSnapshot(key, name, invocation.call?.toolArgs, firstSuccessContent(invocation.results), failed = false)
        snapshot?.let(::planCardModel)
    }
}

/** 查看任务或已结束等待的任务卡模型；结果不是任务状态时为 null。 */
@Composable
internal fun rememberJobCardModel(invocation: ToolInvocationPresentation): JobCardModel? {
    if (!usesJobCard(invocation.name) || !invocation.complete || invocation.failed) return null
    return remember(invocation) { parseJobCard(firstSuccessContent(invocation.results)) }
}

/** 单个计划或任务调用的折叠行摘要；多工具或无法判断变化时为 null，沿用通用摘要。 */
@Composable
internal fun toolCardSummaryText(invocations: List<ToolInvocationPresentation>, jobLabels: Map<String, String>): String? {
    val invocation = invocations.singleOrNull() ?: return null
    if (invocation.name in PLAN_CARD_TOOLS) {
        val model = rememberPlanCardModel(invocation) ?: return null
        val summary = planSummaryText(model) ?: return null
        return toolTextString(summary)
    }
    val job = rememberJobCardModel(invocation) ?: return null
    val kind = if (invocation.name == "job_wait") CommandStepKind.WAIT else CommandStepKind.STATUS
    val jobId = job.jobId ?: commandStepLabel(invocation.name, invocation.call?.toolArgs, jobLabels)?.jobId
    return toolTextString(jobSummaryText(kind, jobId?.let(jobLabels::get), job.copy(jobId = jobId)))
}

// ─────────────────────────────────────────────────────────────────
//  计划卡
// ─────────────────────────────────────────────────────────────────

/** 计划清单与进度；调用参数与结果原文经工具卡底栏的“完整结果”查看。 */
@Composable
internal fun PlanToolCard(model: PlanCardModel) {
    // 计划卡作为工具卡正文嵌入，容器由 [ToolStepCard] 提供。
    Column(modifier = Modifier.fillMaxWidth().testTag(PLAN_CARD_TAG)) {
        for (row in model.rows) {
            if (row.isGroup) PlanGroupRow(row) else PlanStepRow(row)
        }
        HorizontalDivider(
            modifier = Modifier.padding(top = InfinitySpacing.XSmall),
            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f),
        )
        Text(
            text = if (model.allDone) stringResource(Res.string.tool_card_plan_all_done, model.total)
            else stringResource(Res.string.tool_card_plan_position, model.position, model.total),
            style = InfinityTypography.labelMedium.copy(fontFeatureSettings = "tnum"),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 6.dp),
        )
    }
}

@Composable
private fun PlanGroupRow(row: PlanCardRow) {
    Text(
        text = row.title,
        style = InfinityTypography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.padding(start = (row.depth * 16).dp, top = 6.dp, bottom = 2.dp),
    )
}

@Composable
private fun PlanStepRow(row: PlanCardRow) {
    val stateText = stringResource(
        when (row.state) {
            PlanRowState.DONE -> Res.string.tool_card_plan_state_done
            PlanRowState.CURRENT -> Res.string.tool_card_plan_state_current
            PlanRowState.TODO -> Res.string.tool_card_plan_state_todo
        },
    )
    Row(
        modifier = Modifier.fillMaxWidth().heightIn(min = 36.dp).padding(start = (row.depth * 16).dp)
            .semantics(mergeDescendants = true) { stateDescription = stateText },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        PlanStateMark(row.state)
        Spacer(Modifier.width(10.dp))
        Text(
            text = row.title,
            style = InfinityTypography.bodyMedium.copy(
                fontWeight = if (row.state == PlanRowState.CURRENT) FontWeight.SemiBold else null,
            ),
            color = if (row.state == PlanRowState.DONE) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
            maxLines = 3,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f).padding(vertical = 6.dp),
        )
        when {
            row.justCompleted -> StateTag(
                stringResource(Res.string.tool_card_plan_just_done),
                MaterialTheme.infinityDomainColors.successContainer,
                MaterialTheme.infinityDomainColors.onSuccessContainer,
            )
            row.state == PlanRowState.CURRENT -> StateTag(
                stringResource(Res.string.tool_card_plan_current),
                MaterialTheme.colorScheme.primaryContainer,
                MaterialTheme.colorScheme.onPrimaryContainer,
            )
        }
    }
}

/** 完成为实心勾，当前为主色圆环，待办为描边圆环。 */
@Composable
private fun PlanStateMark(state: PlanRowState) {
    val size = 18.dp
    when (state) {
        PlanRowState.DONE -> Box(
            modifier = Modifier.size(size).background(MaterialTheme.colorScheme.primary, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Rounded.Check, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(12.dp))
        }
        PlanRowState.CURRENT -> Box(Modifier.size(size).border(2.dp, MaterialTheme.colorScheme.primary, CircleShape))
        PlanRowState.TODO -> Box(Modifier.size(size).border(2.dp, MaterialTheme.colorScheme.outline, CircleShape))
    }
}

@Composable
private fun StateTag(text: String, container: Color, content: Color) {
    Text(
        text = text,
        style = InfinityTypography.labelSmall,
        color = content,
        maxLines = 1,
        softWrap = false,
        modifier = Modifier.padding(start = InfinitySpacing.Small).background(container, TagShape).padding(horizontal = 8.dp, vertical = 2.dp),
    )
}

// ─────────────────────────────────────────────────────────────────
//  后台任务卡
// ─────────────────────────────────────────────────────────────────

/** 命令与后台任务卡片的取值：状态进标题行，耗时、等待上限与退出码进底栏，输出放进限高滚动区。 */
internal data class CommandCardSpec(
    val tone: ToolStepTone,
    val status: String,
    val output: String?,
    val emptyText: String,
    val note: String? = null,
    val footerMeta: String? = null,
    val footerFailed: Boolean = false,
    val onOpenFull: (() -> Unit)? = null,
    /** 任务此刻仍在运行时的停止操作。 */
    val onStop: (() -> Unit)? = null,
)

/**
 * 后台任务卡：查看或等待任务时的状态、日志末尾与耗时。
 * [onOpenFull] 为命令输出页入口；没有时退回打开任务日志文件。[waitLimit] 是等待调用的最长等待说明，跟在耗时后。
 */
@Composable
internal fun rememberJobCardSpec(model: JobCardModel, onOpenFull: (() -> Unit)? = null, waitLimit: String? = null): CommandCardSpec {
    val bridge = currentBackgroundJobCardBridge()
    val jobId = model.jobId
    // 卡片显示调用当时的状态；停止按钮只在任务此刻仍在运行时出现。
    val liveRunning by remember(bridge, jobId) {
        if (bridge == null || jobId == null) flowOf(false)
        else bridge.observeRunning(jobId)
    }.collectAsState(initial = false)
    val scope = rememberCoroutineScope()
    val failure = jobStateIsFailure(model.state, model.exitCode)
    val openLog = model.logReference?.let { reference -> bridge?.openLogAction?.let { open -> { open(reference) } } }
    val elapsed = if (model.elapsedSeconds != null) stringResource(Res.string.tool_card_run_elapsed, jobElapsedClock(model.elapsedSeconds)) else null
    val started = remember(model.startedAtMillis) {
        model.startedAtMillis?.let { DateFormat.getTimeInstance(DateFormat.SHORT).format(Date(it)) }
    }
    val end = when {
        model.exitCode != null -> stringResource(Res.string.tool_card_run_exit_code, model.exitCode.toString())
        started != null -> stringResource(Res.string.tool_card_run_started, started)
        else -> null
    }
    return CommandCardSpec(
        tone = when {
            failure -> ToolStepTone.FAILED
            model.running -> ToolStepTone.RUNNING
            model.state == "exited" || model.state == "completed" -> ToolStepTone.SUCCESS
            else -> ToolStepTone.NEUTRAL
        },
        status = toolTextString(jobStateText(model.state, model.exitCode)),
        output = model.logLines.takeIf { it.isNotEmpty() }?.joinToString("\n"),
        emptyText = stringResource(Res.string.tool_card_job_log_empty),
        note = if (model.logTruncated && model.logLines.isNotEmpty()) stringResource(Res.string.tool_card_job_log_truncated) else null,
        footerMeta = listOfNotNull(elapsed, waitLimit, end).joinToString(" · ").ifEmpty { null }, // wrap-check: allow 单行页脚
        footerFailed = model.exitCode != null && model.exitCode != 0,
        onOpenFull = onOpenFull ?: openLog,
        onStop = if (liveRunning && jobId != null && bridge != null) {{ scope.launch { bridge.stop(jobId) } }} else null,
    )
}

/** 任务卡底栏的停止按钮。 */
@Composable
internal fun JobStopButton(onStop: () -> Unit) {
    InfinityPillButton(
        text = stringResource(Res.string.tool_card_job_stop),
        onClick = onStop,
        tone = InfinityPillTone.DANGER,
        compact = true,
        modifier = Modifier.testTag(JOB_STOP_TAG),
    )
}

internal const val JOB_CARD_TAG = "CHAT_TOOL_JOB_CARD"
internal const val COMMAND_STATUS_TAG = "CHAT_TOOL_COMMAND_STATUS"

/** 命令输出：限高的内嵌滚动区，打开时停在末尾；[note] 为“仅日志末尾”等补充说明。 */
@Composable
internal fun CommandOutputBox(output: String?, emptyText: String, note: String? = null) {
    // 输出在卡内限高滚动，滚到边界后交还会话列表；默认停在末尾，结果通常在最后几行。
    val scroll = rememberScrollState()
    LaunchedEffect(output) {
        val bottom = snapshotFlow { scroll.maxValue }.first { it in 1 until Int.MAX_VALUE }
        scroll.scrollTo(bottom)
    }
    Box(
        Modifier.fillMaxWidth().heightIn(max = CommandOutputMaxHeight).clip(InnerShape)
            .background(chatCardWellColor(), InnerShape)
            .border(0.5.dp, chatCardBorderColor(darkAlpha = 0.35f, lightAlpha = 0.45f), InnerShape)
            .verticalScroll(scroll)
            .padding(horizontal = 10.dp, vertical = InfinitySpacing.Small),
    ) {
        Text(
            text = output ?: emptyText,
            style = InfinityTypography.bodySmall.copy(fontFamily = if (output != null) InfinityMonospace else null, fontSize = 12.sp, lineHeight = 18.sp),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.testTag(COMMAND_OUTPUT_TAG),
        )
    }
    if (note != null) {
        Text(note, style = ToolStepMetaStyle, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

private val CommandOutputMaxHeight = 200.dp

// ─────────────────────────────────────────────────────────────────
//  通用字段化展示
// ─────────────────────────────────────────────────────────────────

/** 参数或结果的字段列表；[arguments] 决定标题与测试标签。 */
@Composable
internal fun ToolFieldList(rows: List<ToolFieldRow>, arguments: Boolean) {
    Column(
        modifier = Modifier.fillMaxWidth()
            .background(chatCardWellColor(), InnerShape)
            .border(0.5.dp, chatCardBorderColor(darkAlpha = 0.35f, lightAlpha = 0.45f), InnerShape)
            .padding(horizontal = 10.dp, vertical = 6.dp)
            .testTag(if (arguments) FIELDS_ARGUMENTS_TAG else FIELDS_RESULT_TAG),
    ) {
        Text(
            stringResource(if (arguments) Res.string.tool_card_fields_arguments else Res.string.tool_card_fields_result),
            style = InfinityTypography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(bottom = 2.dp),
        )
        for (row in rows) {
            ToolFieldRowView(row)
        }
    }
}

@Composable
private fun ToolFieldRowView(row: ToolFieldRow) {
    var expanded by rememberSaveable(row) { mutableStateOf(false) }
    Row(modifier = Modifier.fillMaxWidth().padding(start = (row.depth * 12).dp, top = 3.dp, bottom = 3.dp)) {
        Text(
            text = row.key,
            style = InfinityTypography.labelSmall.copy(fontFamily = InfinityMonospace, fontSize = 12.sp, lineHeight = 18.sp),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.fillMaxWidth(0.34f),
        )
        Spacer(Modifier.width(InfinitySpacing.Small))
        if (!row.isHeader) {
            val valueStyle = InfinityTypography.bodySmall.copy(lineHeight = 18.sp)
            if (row.isLong) {
                // 长值下方用折叠行切换展开，点按区域不小于 48dp。
                Column(modifier = Modifier.weight(1f).animateContentSize(InfinityMotion.contentSizeSpec())) {
                    Text(
                        text = row.value,
                        style = valueStyle,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = if (expanded) Int.MAX_VALUE else 3,
                        overflow = TextOverflow.Ellipsis,
                    )
                    InfinityDisclosureRow(
                        text = stringResource(if (expanded) Res.string.tool_card_fields_collapse else Res.string.tool_card_fields_expand),
                        expanded = expanded,
                        onClick = { expanded = !expanded },
                    )
                }
            } else {
                Text(
                    text = row.value,
                    style = valueStyle,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}
