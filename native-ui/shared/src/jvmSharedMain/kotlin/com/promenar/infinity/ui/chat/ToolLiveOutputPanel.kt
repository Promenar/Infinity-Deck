package com.promenar.infinity.ui.chat

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.promenar.infinity.data.exec.ToolExecutionControls
import com.promenar.infinity.data.exec.ToolLiveOutputStore
import com.promenar.infinity.resources.Res
import com.promenar.infinity.resources.chat_tool_live_output_title
import com.promenar.infinity.resources.chat_tool_live_stop
import com.promenar.infinity.resources.chat_tool_live_stopping
import com.promenar.infinity.resources.chat_tool_live_unsupported
import com.promenar.infinity.resources.chat_tool_live_waiting
import com.promenar.infinity.resources.exec_steer_move_to_background
import com.promenar.infinity.ui.common.InfinityIconButton
import com.promenar.infinity.ui.common.InfinityIconButtonSize
import com.promenar.infinity.ui.common.InfinityIconButtonVariant
import com.promenar.infinity.ui.common.InfinityPillButton
import com.promenar.infinity.ui.common.InfinityPillTone
import com.promenar.infinity.ui.testing.UiTags
import com.promenar.infinity.ui.theme.InfinityMonospace
import com.promenar.infinity.ui.theme.InfinityMotion
import com.promenar.infinity.ui.theme.InfinityShapeTokens
import com.promenar.infinity.ui.theme.InfinityTypography
import com.promenar.infinity.ui.theme.rememberLastNonNull
import kotlinx.coroutines.flow.flowOf
import org.jetbrains.compose.resources.stringResource

/** 运行中命令的实时输出存储；预览与测试中为空，此时不显示终端区。 */
val LocalToolLiveOutput = staticCompositionLocalOf<ToolLiveOutputStore?> { null }

/**
 * 按工具调用步骤 id 读取实时输出；命令结束后存储移除该项，终端区随之消失。
 * 宿主已有自己的停止控件时传 [showStop] = false，避免同一任务出现两个停止按钮。
 */
@Composable
internal fun RunningToolLiveOutput(
    stepId: String,
    showStop: Boolean = true,
    modifier: Modifier = Modifier.padding(bottom = 8.dp),
) {
    val store = LocalToolLiveOutput.current ?: return
    val initial = remember(store, stepId) { store.snapshot(stepId) }
    val snapshot by remember(store, stepId) { store.observe(stepId) }.collectAsState(initial = initial)
    val sessionId = currentAgentSessionId()
    val control by remember(sessionId, stepId) {
        if (sessionId == null) flowOf(null)
        else ToolExecutionControls.observeStep(sessionId, stepId)
    }.collectAsState(initial = null)
    // 只有支持后台接管的前台命令才给出“转入后台”；命令继续运行，结果改由后台任务承接。
    val moveToBackground = control?.takeIf {
        it.kind == ToolExecutionControls.Kind.FOREGROUND && it.canMoveToBackground
    }?.let { state -> { ToolExecutionControls.moveToBackground(state.sessionId, state.toolCallId); Unit } }
    val currentSnapshot = snapshot
    if (currentSnapshot != null) {
        ToolLiveOutputPanel(
            snapshot = currentSnapshot,
            onStop = { store.requestStop(stepId) },
            showStop = showStop,
            onMoveToBackground = moveToBackground,
            modifier = modifier,
        )
    }
}

/** 运行中工具的实时输出快照与控制回调；供工具调用卡内嵌展示，不另起割裂双卡。 */
internal data class RunningToolLiveState(
    val snapshot: ToolLiveOutputStore.Snapshot,
    val onStop: () -> Unit,
    val onMoveToBackground: (() -> Unit)?,
)

@Composable
internal fun rememberRunningToolLiveState(stepId: String?): RunningToolLiveState? {
    val store = LocalToolLiveOutput.current ?: return null
    val key = stepId ?: return null
    val initial = remember(store, key) { store.snapshot(key) }
    val snapshot by remember(store, key) { store.observe(key) }.collectAsState(initial = initial)
    val sessionId = currentAgentSessionId()
    val control by remember(sessionId, key) {
        if (sessionId == null) flowOf(null)
        else ToolExecutionControls.observeStep(sessionId, key)
    }.collectAsState(initial = null)
    val moveToBackground = control?.takeIf {
        it.kind == ToolExecutionControls.Kind.FOREGROUND && it.canMoveToBackground
    }?.let { state -> { ToolExecutionControls.moveToBackground(state.sessionId, state.toolCallId); Unit } }
    return snapshot?.let { RunningToolLiveState(it, onStop = { store.requestStop(key) }, onMoveToBackground = moveToBackground) }
}

/** 嵌入在 [ToolStepCard] 内部的实时终端输出区：与命令本身共属一张卡，视觉统一为黑曜石内凹终端。 */
@Composable
internal fun EmbeddedToolLiveOutput(
    snapshot: ToolLiveOutputStore.Snapshot,
    modifier: Modifier = Modifier,
) {
    val tail = remember(snapshot.text) { liveOutputTail(snapshot.text) }
    val shape = InfinityShapeTokens.Chip
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(chatCardWellColor(), shape)
            .border(0.5.dp, chatCardBorderColor(darkAlpha = 0.35f, lightAlpha = 0.45f), shape)
            .padding(horizontal = 10.dp, vertical = 8.dp)
            .testTag("CHAT_TOOL_LIVE_OUTPUT"),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(
            text = stringResource(Res.string.chat_tool_live_output_title),
            style = InfinityTypography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        val message = when {
            snapshot.unsupported -> stringResource(Res.string.chat_tool_live_unsupported)
            tail.isEmpty() -> stringResource(Res.string.chat_tool_live_waiting)
            else -> null
        }
        if (message != null) {
            Text(message, style = InfinityTypography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        } else {
            Text(
                text = tail,
                style = InfinityTypography.bodySmall.copy(fontFamily = InfinityMonospace, fontSize = 12.sp, lineHeight = 18.sp),
                color = MaterialTheme.colorScheme.onSurface,
                softWrap = false,
                maxLines = LIVE_OUTPUT_LINES,
                overflow = TextOverflow.Clip,
            )
        }
    }
}

/** 嵌入在 [ToolStepCard] 底栏的实时命令控制动作：转入后台 + 停止（带明确胶囊边界）。 */
@Composable
internal fun RowScope.EmbeddedToolLiveActions(
    state: RunningToolLiveState,
    showStop: Boolean = true,
) {
    val snapshot = state.snapshot
    val heldMoveToBg = rememberLastNonNull(state.onMoveToBackground?.takeIf { !snapshot.stopRequested }, key = "embedded-live-move-bg")
    AnimatedVisibility(
        visible = state.onMoveToBackground != null && !snapshot.stopRequested && heldMoveToBg != null,
        enter = expandHorizontally(tween(InfinityMotion.DurationShort)) + fadeIn(tween(InfinityMotion.DurationShort)),
        exit = shrinkHorizontally(tween(InfinityMotion.DurationShort)) + fadeOut(tween(InfinityMotion.DurationShort)),
    ) {
        if (heldMoveToBg != null) {
            InfinityPillButton(
                text = stringResource(Res.string.exec_steer_move_to_background),
                onClick = heldMoveToBg,
                compact = true,
                modifier = Modifier.testTag(UiTags.CHAT_TOOL_MOVE_TO_BACKGROUND),
            )
        }
    }
    if (showStop && snapshot.stoppable) {
        AnimatedContent(
            targetState = snapshot.stopRequested,
            transitionSpec = { InfinityMotion.fadeThrough() },
            label = "embedded_tool_live_stop_state",
        ) { stopRequestedNow ->
            if (stopRequestedNow) {
                Text(
                    text = stringResource(Res.string.chat_tool_live_stopping),
                    style = InfinityTypography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier.padding(horizontal = 6.dp),
                )
            } else {
                InfinityPillButton(
                    text = stringResource(Res.string.chat_tool_live_stop),
                    onClick = state.onStop,
                    tone = InfinityPillTone.DANGER,
                    icon = Icons.Rounded.Stop,
                    compact = true,
                    modifier = Modifier.testTag("CHAT_TOOL_LIVE_STOP"),
                )
            }
        }
    }
}

@Composable
internal fun ToolLiveOutputPanel(
    snapshot: ToolLiveOutputStore.Snapshot,
    onStop: () -> Unit,
    modifier: Modifier = Modifier,
    showStop: Boolean = true,
    onMoveToBackground: (() -> Unit)? = null,
) {
    val tail = remember(snapshot.text) { liveOutputTail(snapshot.text) }
    val shape = InfinityShapeTokens.Chip
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(chatCardWellColor(), shape)
            .border(0.5.dp, chatCardBorderColor(darkAlpha = 0.35f, lightAlpha = 0.45f), shape)
            .padding(start = 10.dp, end = 4.dp, bottom = 10.dp)
            .testTag("CHAT_TOOL_LIVE_OUTPUT"),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        // 固定 48dp 最小行高，避免无停止/转入后台切换时顶栏在 36dp 与 48dp 间跳高。
        Row(modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = stringResource(Res.string.chat_tool_live_output_title),
                style = InfinityTypography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            val heldMoveToBg = rememberLastNonNull(onMoveToBackground?.takeIf { !snapshot.stopRequested }, key = "live-output-move-bg")
            AnimatedVisibility(
                visible = onMoveToBackground != null && !snapshot.stopRequested && heldMoveToBg != null,
                enter = expandHorizontally(tween(InfinityMotion.DurationShort)) + fadeIn(tween(InfinityMotion.DurationShort)),
                exit = shrinkHorizontally(tween(InfinityMotion.DurationShort)) + fadeOut(tween(InfinityMotion.DurationShort)),
            ) {
                if (heldMoveToBg != null) {
                    InfinityPillButton(
                        text = stringResource(Res.string.exec_steer_move_to_background),
                        onClick = heldMoveToBg,
                        compact = true,
                        modifier = Modifier.testTag(UiTags.CHAT_TOOL_MOVE_TO_BACKGROUND),
                    )
                }
            }
            if (showStop && snapshot.stoppable) {
                AnimatedContent(
                    targetState = snapshot.stopRequested,
                    transitionSpec = { InfinityMotion.fadeThrough() },
                    label = "tool_live_stop_state",
                ) { stopRequestedNow ->
                    if (stopRequestedNow) {
                        Text(
                            text = stringResource(Res.string.chat_tool_live_stopping),
                            style = InfinityTypography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            softWrap = false,
                            modifier = Modifier.heightIn(min = 48.dp).wrapContentHeight().padding(horizontal = 8.dp),
                        )
                    } else {
                        InfinityIconButton(
                            onClick = onStop,
                            variant = InfinityIconButtonVariant.Ghost,
                            size = InfinityIconButtonSize.Standard,
                            contentDescription = stringResource(Res.string.chat_tool_live_stop),
                            modifier = Modifier.testTag("CHAT_TOOL_LIVE_STOP"),
                        ) {
                            Icon(
                                Icons.Rounded.Stop,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.error,
                            )
                        }
                    }
                }
            }
        }
        val message = when {
            snapshot.unsupported -> stringResource(Res.string.chat_tool_live_unsupported)
            tail.isEmpty() -> stringResource(Res.string.chat_tool_live_waiting)
            else -> null
        }
        if (message != null) {
            Text(message, style = InfinityTypography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(end = 6.dp))
        } else {
            Text(
                text = tail,
                style = InfinityTypography.bodySmall.copy(fontFamily = InfinityMonospace, fontSize = 12.sp, lineHeight = 18.sp),
                color = MaterialTheme.colorScheme.onSurface,
                softWrap = false,
                maxLines = LIVE_OUTPUT_LINES,
                overflow = TextOverflow.Clip,
                modifier = Modifier.padding(end = 6.dp),
            )
        }
    }
}

internal const val LIVE_OUTPUT_LINES = 12

/**
 * 终端区显示的尾部行：按换行切分，回车覆盖的进度行只留最后一次刷新，去掉 ANSI 控制序列与末尾空行。
 */
internal fun liveOutputTail(text: String, maxLines: Int = LIVE_OUTPUT_LINES): String {
    if (text.isEmpty()) return ""
    val lines = text.replace(ANSI_ESCAPE, "").split('\n')
        .map { line -> line.trimEnd('\r').substringAfterLast('\r') }
        .dropLastWhile(String::isBlank)
    return lines.takeLast(maxLines).joinToString("\n")
}

private val ANSI_ESCAPE = Regex("\u001B\\[[0-?]*[ -/]*[@-~]")
