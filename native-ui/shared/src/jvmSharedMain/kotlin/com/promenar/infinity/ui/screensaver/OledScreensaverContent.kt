package com.promenar.infinity.ui.screensaver

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.promenar.infinity.domain.generation.GenerationPhase
import com.promenar.infinity.platform.LocalPlatformCapabilities
import com.promenar.infinity.resources.Res
import com.promenar.infinity.resources.screensaver_a11y_wake
import com.promenar.infinity.resources.screensaver_a11y_wake_desktop
import com.promenar.infinity.resources.screensaver_desktop_move_to_handle
import com.promenar.infinity.resources.screensaver_extra_running_fmt
import com.promenar.infinity.resources.screensaver_pending_more_fmt
import com.promenar.infinity.resources.screensaver_phase_preparing
import com.promenar.infinity.resources.screensaver_phase_streaming
import com.promenar.infinity.resources.screensaver_phase_thinking
import com.promenar.infinity.resources.screensaver_phase_tools
import com.promenar.infinity.resources.screensaver_round_fmt
import com.promenar.infinity.resources.screensaver_steps_fmt
import com.promenar.infinity.resources.screensaver_subagent_running_fmt
import com.promenar.infinity.resources.screensaver_tap_to_handle
import com.promenar.infinity.resources.screensaver_waiting_approval
import com.promenar.infinity.ui.chat.LedMorphWordmark
import com.promenar.infinity.ui.common.InfinityMetaLine
import com.promenar.infinity.ui.common.motion.LocalMotionPaused
import com.promenar.infinity.ui.common.network.rememberAnimationsEnabled
import com.promenar.infinity.ui.sync.LocalWorkspaceVisible
import com.promenar.infinity.ui.theme.InfinityPureBlack
import com.promenar.infinity.ui.theme.InfinityTouchLockContent
import com.promenar.infinity.ui.theme.InfinityTouchLockWarning
import com.promenar.infinity.ui.theme.InfinityTypography
import com.promenar.infinity.ui.theme.OledScreensaverBrightness
import kotlinx.coroutines.delay
import org.jetbrains.compose.resources.stringResource

internal const val OLED_SCREENSAVER_TAG = "oled_screensaver_overlay"
private const val ScreensaverFrameIntervalNanos = 33_333_333L // ~30fps 无线底座控温节流

/**
 * 纯黑 OLED 待机屏保主体画面：
 * - 完整复用设置页同源品牌动画 [LedMorphWordmark]（星尘字标 ↔ 3D 莫比乌斯 ∞ 灯珠环）；
 * - 顶部可选星尘点阵时钟 [StardustLedClock] + 柔和日期；
 * - 底部固定垂直锚点承载智能体运行概要或柔和琥珀待确认提示，空闲态彻底隐藏；
 * - 叠加缓慢利萨茹像素微漂移防烧屏，任意触碰立即消费并退出。
 */
@Composable
fun OledScreensaverContent(
    timeText: String,
    dateText: String,
    showClock: Boolean,
    brightness: OledScreensaverBrightness,
    status: OledScreensaverStatus,
    onWake: () -> Unit,
    modifier: Modifier = Modifier,
    fadeAlpha: Float = 1f,
) {
    val inspection = LocalInspectionMode.current
    val isDesktop = LocalPlatformCapabilities.current.isDesktop
    val animationsEnabled = rememberAnimationsEnabled() && !inspection
    val wakeLabel = stringResource(
        if (isDesktop) Res.string.screensaver_a11y_wake_desktop else Res.string.screensaver_a11y_wake,
    )
    val driftSeconds = remember { mutableFloatStateOf(0f) }
    val driftActive = animationsEnabled && LocalWorkspaceVisible.current && !LocalMotionPaused.current

    LaunchedEffect(driftActive) {
        if (!driftActive) {
            driftSeconds.floatValue = 0f
            return@LaunchedEffect
        }
        while (true) {
            delay(250L)
            driftSeconds.floatValue += 0.25f
        }
    }

    val contentAlpha = (brightness.contentAlpha() * fadeAlpha.coerceIn(0f, 1f)).coerceIn(0f, 1f)

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(InfinityPureBlack)
            .testTag(OLED_SCREENSAVER_TAG)
            .semantics {
                role = Role.Button
                contentDescription = wakeLabel
                onClick(label = wakeLabel) {
                    onWake()
                    true
                }
            }
            .pointerInput(onWake) {
                awaitPointerEventScope {
                    while (true) {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                        val pressed = event.changes.any { it.pressed && !it.previousPressed }
                        event.changes.forEach { it.consume() }
                        if (pressed) {
                            onWake()
                        }
                    }
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        val wide = maxWidth >= 600.dp
        val aspectRatio = maxWidth.value / maxHeight.value.coerceAtLeast(1f)
        val ultrawide = isDesktop && wide && aspectRatio >= 2.2f
        val maxRadiusX = when {
            isDesktop && wide -> 24f
            wide -> 12f
            else -> 9f
        }
        val maxRadiusY = if (isDesktop) 14f else 12f
        val stageMaxWidth = if (isDesktop) 680.dp else 560.dp
        // 超宽 OLED 显示器在空闲无状态态收紧时钟与字标间距并居中落点，避免上方偏挤、底部留出幽灵空位。
        val ultrawideIdleCentered = ultrawide && status is OledScreensaverStatus.Idle

        Column(
            modifier = Modifier
                .widthIn(max = stageMaxWidth)
                .fillMaxSize()
                .graphicsLayer {
                    if (driftActive) {
                        val (driftXdp, driftYdp) = oledBurnInDriftOffsetDp(
                            elapsedSeconds = driftSeconds.floatValue,
                            maxRadiusX = maxRadiusX,
                            maxRadiusY = maxRadiusY,
                        )
                        translationX = driftXdp.dp.toPx()
                        translationY = driftYdp.dp.toPx()
                    } else {
                        translationX = 0f
                        translationY = 0f
                    }
                    alpha = contentAlpha
                },
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(
                Modifier.weight(
                    when {
                        ultrawideIdleCentered -> 0.25f
                        wide -> 0.16f
                        else -> 0.17f
                    },
                ),
            )

            if (showClock) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    StardustLedClock(
                        timeText = timeText,
                        wide = wide,
                        minFrameIntervalNanos = ScreensaverFrameIntervalNanos,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(
                                when {
                                    ultrawide -> 74.dp
                                    wide -> 78.dp
                                    else -> 70.dp
                                },
                            ),
                    )
                    Text(
                        text = dateText,
                        style = InfinityTypography.labelMedium.copy(
                            letterSpacing = 1.2.sp,
                            fontFeatureSettings = "tnum",
                        ),
                        color = InfinityTouchLockContent.copy(alpha = 0.24f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (ultrawideIdleCentered) {
                    Spacer(Modifier.height(10.dp))
                } else {
                    Spacer(Modifier.weight(if (wide) 0.06f else 0.08f))
                }
            } else {
                Spacer(Modifier.weight(0.14f))
            }

            // 100% 同源设置页品牌星尘字标 ↔ 3D 莫比乌斯 ∞ 环动画（启用 OLED 暗谷保底与强化前后景立体层级）
            LedMorphWordmark(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(
                        when {
                            ultrawide -> 176.dp
                            wide -> 210.dp
                            else -> 220.dp
                        },
                    ),
                centerFraction = 0.5f,
                minWordBase = 0.36f,
                minRingBase = 0.48f,
                ringDepthPower = true,
                minFrameIntervalNanos = ScreensaverFrameIntervalNanos,
            )

            if (!ultrawideIdleCentered) {
                // 固定高度底部状态区：空闲态彻底纯黑留白，任务启停与待确认切换严格锁死垂直锚点零跳动
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(if (wide) 92.dp else 104.dp)
                        .padding(horizontal = if (wide) 48.dp else 28.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    AnimatedContent(
                        targetState = status,
                        transitionSpec = {
                            fadeIn(tween(360)) togetherWith fadeOut(tween(260))
                        },
                        label = "oled_screensaver_status",
                    ) { current ->
                        when (current) {
                            OledScreensaverStatus.Idle -> Spacer(Modifier.fillMaxSize())
                            is OledScreensaverStatus.Running -> ScreensaverRunningSummary(current, wide)
                            is OledScreensaverStatus.PendingApproval -> ScreensaverPendingApprovalHint(current, wide, isDesktop)
                        }
                    }
                }
            }

            Spacer(
                Modifier.weight(
                    when {
                        ultrawideIdleCentered -> 0.27f
                        wide -> 0.18f
                        else -> 0.25f
                    },
                ),
            )
        }
    }
}

@Composable
private fun ScreensaverRunningSummary(
    state: OledScreensaverStatus.Running,
    wide: Boolean,
) {
    val primary = MaterialTheme.colorScheme.primary
    val metaSegments = buildList {
        if (state.agentName.isNotBlank()) add(state.agentName)
        if (state.round > 0) add(stringResource(Res.string.screensaver_round_fmt, state.round))
        if (state.totalSteps > 0) add(stringResource(Res.string.screensaver_steps_fmt, state.completedSteps, state.totalSteps))
        if (state.agentName.isBlank() && state.extraRunningCount > 0) {
            add(stringResource(Res.string.screensaver_subagent_running_fmt, state.extraRunningCount))
        } else if (state.extraRunningCount > 0) {
            add(stringResource(Res.string.screensaver_extra_running_fmt, state.extraRunningCount))
        }
    }
    val stepLine = state.currentStepTitle?.takeIf(String::isNotBlank) ?: when (state.phase) {
        GenerationPhase.THINKING -> stringResource(Res.string.screensaver_phase_thinking)
        GenerationPhase.STREAMING -> stringResource(Res.string.screensaver_phase_streaming)
        GenerationPhase.EXECUTING_TOOLS -> stringResource(Res.string.screensaver_phase_tools)
        GenerationPhase.PREPARING, GenerationPhase.BUILDING_CONTEXT, GenerationPhase.CONNECTING, GenerationPhase.QUEUED ->
            stringResource(Res.string.screensaver_phase_preparing)
        else -> null
    }

    Column(
        modifier = Modifier.widthIn(max = if (wide) 420.dp else 304.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (metaSegments.isNotEmpty()) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(7.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(primary.copy(alpha = 0.44f)),
                )
                InfinityMetaLine(
                    segments = metaSegments,
                    style = InfinityTypography.labelMedium.copy(fontFeatureSettings = "tnum"),
                    color = InfinityTouchLockContent.copy(alpha = 0.28f),
                    maxLines = 1,
                )
            }
        }
        if (!stepLine.isNullOrBlank()) {
            Text(
                text = stepLine,
                style = InfinityTypography.bodyMedium.copy(fontWeight = FontWeight.Normal),
                color = InfinityTouchLockContent.copy(alpha = 0.34f),
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        state.progress?.let { fraction ->
            Canvas(
                modifier = Modifier
                    .padding(top = 4.dp)
                    .width(124.dp)
                    .height(2.dp),
            ) {
                val r = CornerRadius(size.height / 2f, size.height / 2f)
                drawRoundRect(
                    color = InfinityTouchLockContent.copy(alpha = 0.14f),
                    size = size,
                    cornerRadius = r,
                )
                drawRoundRect(
                    color = primary.copy(alpha = 0.42f),
                    size = Size(size.width * fraction.coerceIn(0f, 1f), size.height),
                    cornerRadius = r,
                )
            }
        }
    }
}

@Composable
private fun ScreensaverPendingApprovalHint(
    state: OledScreensaverStatus.PendingApproval,
    wide: Boolean,
    isDesktop: Boolean,
) {
    val headerSegments = buildList {
        add(stringResource(Res.string.screensaver_waiting_approval))
        add(
            stringResource(
                if (isDesktop) Res.string.screensaver_desktop_move_to_handle else Res.string.screensaver_tap_to_handle,
            ),
        )
        if (state.pendingCount > 1) {
            add(stringResource(Res.string.screensaver_pending_more_fmt, state.pendingCount))
        }
    }
    Column(
        modifier = Modifier.widthIn(max = if (wide) 420.dp else 304.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(14.dp)
                    .background(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                InfinityTouchLockWarning.copy(alpha = 0.28f),
                                Color.Transparent,
                            ),
                        ),
                        shape = CircleShape,
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(InfinityTouchLockWarning.copy(alpha = 0.62f)),
                )
            }
            InfinityMetaLine(
                segments = headerSegments,
                style = InfinityTypography.labelMedium,
                color = InfinityTouchLockWarning.copy(alpha = 0.56f),
                maxLines = 1,
            )
        }
        if (state.sourceName.isNotBlank()) {
            Text(
                text = state.sourceName,
                style = InfinityTypography.labelMedium,
                color = InfinityTouchLockContent.copy(alpha = 0.28f),
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (state.detail.isNotBlank()) {
            Text(
                text = state.detail,
                style = InfinityTypography.bodyMedium,
                color = InfinityTouchLockContent.copy(alpha = 0.34f),
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
