package com.promenar.infinity.ui.common.network

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.promenar.infinity.data.tailnet.TailnetPhase
import com.promenar.infinity.resources.Res
import com.promenar.infinity.resources.network_light_cd
import com.promenar.infinity.resources.network_lights_label
import com.promenar.infinity.resources.network_model_via_public_cd
import com.promenar.infinity.resources.network_model_via_tailnet_cd
import com.promenar.infinity.resources.network_public_connected_label
import com.promenar.infinity.resources.network_public_limited_label
import com.promenar.infinity.resources.network_public_name
import com.promenar.infinity.resources.network_public_offline_label
import com.promenar.infinity.resources.network_state_connected
import com.promenar.infinity.resources.network_state_connecting
import com.promenar.infinity.resources.network_state_failed
import com.promenar.infinity.resources.network_state_limited
import com.promenar.infinity.resources.network_state_needs_login
import com.promenar.infinity.resources.network_state_off
import com.promenar.infinity.resources.network_state_offline
import com.promenar.infinity.resources.network_tailscale_action_open
import com.promenar.infinity.resources.network_tailscale_action_retry
import com.promenar.infinity.resources.network_tailscale_connecting_label
import com.promenar.infinity.resources.network_tailscale_failed_label
import com.promenar.infinity.resources.network_tailscale_name
import com.promenar.infinity.resources.network_tailscale_needs_login_label
import com.promenar.infinity.resources.network_tailscale_off_label
import com.promenar.infinity.ui.common.ModelSelectionUiModel
import com.promenar.infinity.ui.common.motion.LocalMotionPaused
import com.promenar.infinity.ui.sync.LocalWorkspaceVisible
import com.promenar.infinity.ui.theme.InfinityMotion
import com.promenar.infinity.ui.theme.InfinityShapeTokens
import com.promenar.infinity.ui.theme.InfinitySpacing
import com.promenar.infinity.ui.theme.infinityDomainColors
import org.jetbrains.compose.resources.stringResource

/** 跨端公网连通状态表示，与 Android PublicNetworkStatus 一一对应。 */
enum class PublicNetworkLightStatus { CONNECTED, LIMITED, OFFLINE }

/** Tailscale 指示灯的状态；null 表示整盏灯不显示。 */
enum class TailscaleLightStatus { CONNECTED, CONNECTING, NEEDS_LOGIN, FAILED, OFF }

/**
 * 内置 Tailscale 开启时始终显示；未开启或安装包不含内置 Tailscale 时，只在有内网模型时显示“未开启”。
 * STOPPED 是开启后、子进程拉起前的短暂状态，与 STARTING 一样视为连接中。
 */
fun tailscaleLightStatus(phase: TailnetPhase, hasTailnetModels: Boolean): TailscaleLightStatus? = when (phase) {
    TailnetPhase.RUNNING -> TailscaleLightStatus.CONNECTED
    TailnetPhase.STARTING, TailnetPhase.STOPPED -> TailscaleLightStatus.CONNECTING
    TailnetPhase.NEEDS_LOGIN -> TailscaleLightStatus.NEEDS_LOGIN
    TailnetPhase.FAILED -> TailscaleLightStatus.FAILED
    TailnetPhase.DISABLED, TailnetPhase.UNAVAILABLE ->
        if (hasTailnetModels) TailscaleLightStatus.OFF else null
}

/** 点按 Tailscale 灯：失败时就地重试，其它状态前往 Tailscale 设置。 */
enum class TailscaleLightAction { OPEN_SETTINGS, RETRY }

fun TailscaleLightStatus.action(): TailscaleLightAction =
    if (this == TailscaleLightStatus.FAILED) TailscaleLightAction.RETRY else TailscaleLightAction.OPEN_SETTINGS

/** 跨端模型选择器网络灯展示状态：两盏灯、接口在 tailnet 内的提供商与本机推理提供商。 */
data class NetworkLightsUiState(
    val public: PublicNetworkLightStatus,
    val tailscale: TailscaleLightStatus?,
    val tailnetProviderIds: Set<String> = emptySet(),
    val localProviderIds: Set<String> = emptySet(),
)

/** 模型行品牌图标右下角的小灯（跨端纯展示模型）。 */
sealed interface ModelNetworkLight {
    data class Public(val status: PublicNetworkLightStatus) : ModelNetworkLight
    data class Tailnet(val status: TailscaleLightStatus) : ModelNetworkLight
}

/** 经 Tailscale 内网访问的模型显示 Tailscale 灯，其它经网络访问的模型显示公网灯；本机推理模型不显示。 */
fun NetworkLightsUiState.lightFor(model: ModelSelectionUiModel): ModelNetworkLight? {
    if (model.providerId in localProviderIds) return null
    val tailnet = tailscale?.takeIf { model.providerId in tailnetProviderIds }
    return if (tailnet != null) ModelNetworkLight.Tailnet(tailnet) else ModelNetworkLight.Public(public)
}

/** 灯色只分三档：已连接为绿，连接中或受限为黄，未连接（离线、需登录、失败、未开启）为红。 */
enum class SignalTone { ON, PENDING, DOWN }

fun PublicNetworkLightStatus.tone(): SignalTone = when (this) {
    PublicNetworkLightStatus.CONNECTED -> SignalTone.ON
    PublicNetworkLightStatus.LIMITED -> SignalTone.PENDING
    PublicNetworkLightStatus.OFFLINE -> SignalTone.DOWN
}

fun TailscaleLightStatus.tone(): SignalTone = when (this) {
    TailscaleLightStatus.CONNECTED -> SignalTone.ON
    TailscaleLightStatus.CONNECTING -> SignalTone.PENDING
    TailscaleLightStatus.NEEDS_LOGIN, TailscaleLightStatus.FAILED, TailscaleLightStatus.OFF -> SignalTone.DOWN
}

private enum class LightShape { FILLED, HOLLOW, RING, DIAMOND }

private data class LightLook(val shape: LightShape, val tone: SignalTone)

@Composable
private fun SignalTone.color(): Color = when (this) {
    SignalTone.ON -> MaterialTheme.infinityDomainColors.signalOn
    SignalTone.PENDING -> MaterialTheme.infinityDomainColors.signalPending
    SignalTone.DOWN -> MaterialTheme.infinityDomainColors.signalDown
}

// 形状与颜色同时区分状态，色觉障碍时仍可分辨；红灯之间靠形状区分需登录、失败与未开启。
private fun PublicNetworkLightStatus.look(): LightLook = when (this) {
    PublicNetworkLightStatus.CONNECTED, PublicNetworkLightStatus.LIMITED -> LightLook(LightShape.FILLED, tone())
    PublicNetworkLightStatus.OFFLINE -> LightLook(LightShape.HOLLOW, tone())
}

private fun TailscaleLightStatus.look(): LightLook = when (this) {
    TailscaleLightStatus.CONNECTED, TailscaleLightStatus.NEEDS_LOGIN -> LightLook(LightShape.FILLED, tone())
    TailscaleLightStatus.CONNECTING -> LightLook(LightShape.RING, tone())
    TailscaleLightStatus.FAILED -> LightLook(LightShape.DIAMOND, tone())
    TailscaleLightStatus.OFF -> LightLook(LightShape.HOLLOW, tone())
}

@Composable
private fun PublicNetworkLightStatus.label(): String = stringResource(
    when (this) {
        PublicNetworkLightStatus.CONNECTED -> Res.string.network_public_connected_label
        PublicNetworkLightStatus.LIMITED -> Res.string.network_public_limited_label
        PublicNetworkLightStatus.OFFLINE -> Res.string.network_public_offline_label
    },
)

@Composable
private fun PublicNetworkLightStatus.stateText(): String = stringResource(
    when (this) {
        PublicNetworkLightStatus.CONNECTED -> Res.string.network_state_connected
        PublicNetworkLightStatus.LIMITED -> Res.string.network_state_limited
        PublicNetworkLightStatus.OFFLINE -> Res.string.network_state_offline
    },
)

@Composable
private fun TailscaleLightStatus.label(): String = stringResource(
    when (this) {
        TailscaleLightStatus.CONNECTED -> Res.string.network_tailscale_name
        TailscaleLightStatus.CONNECTING -> Res.string.network_tailscale_connecting_label
        TailscaleLightStatus.NEEDS_LOGIN -> Res.string.network_tailscale_needs_login_label
        TailscaleLightStatus.FAILED -> Res.string.network_tailscale_failed_label
        TailscaleLightStatus.OFF -> Res.string.network_tailscale_off_label
    },
)

@Composable
internal fun TailscaleLightStatus.stateText(): String = stringResource(
    when (this) {
        TailscaleLightStatus.CONNECTED -> Res.string.network_state_connected
        TailscaleLightStatus.CONNECTING -> Res.string.network_state_connecting
        TailscaleLightStatus.NEEDS_LOGIN -> Res.string.network_state_needs_login
        TailscaleLightStatus.FAILED -> Res.string.network_state_failed
        TailscaleLightStatus.OFF -> Res.string.network_state_off
    },
)

/** 单盏灯：颜色与形状同时区分状态，颜色变化 300ms 淡入淡出；实心与菱形的灯带一圈柔光，像点亮的指示灯。 */
@Composable
private fun NetworkLightDot(look: LightLook, size: Dp = 8.dp, modifier: Modifier = Modifier) {
    val color by animateColorAsState(look.tone.color(), tween(InfinityMotion.DurationMedium), label = "lightColor")
    val spinning = look.shape == LightShape.RING &&
        rememberAnimationsEnabled() &&
        !LocalInspectionMode.current &&
        LocalWorkspaceVisible.current &&
        !LocalMotionPaused.current
    val rotationState = if (spinning) {
        val transition = rememberInfiniteTransition(label = "lightSpin")
        transition.animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(tween(1_000, easing = LinearEasing), RepeatMode.Restart),
            label = "lightRotation",
        )
    } else {
        null
    }
    Canvas(modifier.size(size).graphicsLayer { rotationZ = rotationState?.value ?: 0f }) {
        val stroke = 1.5.dp.toPx()
        val radius = this.size.minDimension / 2f
        if (look.shape == LightShape.FILLED || look.shape == LightShape.DIAMOND) {
            val glowRadius = radius * GLOW_SCALE
            drawCircle(
                brush = Brush.radialGradient(
                    0f to color.copy(alpha = 0.7f),
                    1f to color.copy(alpha = 0f),
                    center = center,
                    radius = glowRadius,
                ),
                radius = glowRadius,
            )
        }
        when (look.shape) {
            LightShape.FILLED -> drawCircle(color, radius)
            LightShape.HOLLOW -> drawCircle(color, radius - stroke / 2f, style = Stroke(stroke))
            LightShape.RING -> {
                val inset = stroke / 2f
                // 静止时保留半圈，旋转时为四分之三圈。
                drawArc(
                    color = color,
                    startAngle = -90f,
                    sweepAngle = if (spinning) 270f else 180f,
                    useCenter = false,
                    topLeft = Offset(inset, inset),
                    size = Size(this.size.width - stroke, this.size.height - stroke),
                    style = Stroke(stroke),
                )
            }
            LightShape.DIAMOND -> {
                val path = Path().apply {
                    moveTo(center.x, 0f)
                    lineTo(this@Canvas.size.width, center.y)
                    lineTo(center.x, this@Canvas.size.height)
                    lineTo(0f, center.y)
                    close()
                }
                drawPath(path, color)
            }
        }
    }
}

/**
 * 模型选择器搜索框下方的“网络”行：公网灯始终显示，Tailscale 灯按 [NetworkLightsUiState.tailscale] 出现。
 * Tailscale 灯是 48dp 高的可点区域：失败时点按重试，其它状态点按前往设置；
 * 所在页面无法跳转设置（[onOpenTailscaleSettings] 为 null）时，除失败外只显示状态。
 */
@Composable
fun NetworkLightsRow(
    state: NetworkLightsUiState,
    onOpenTailscaleSettings: (() -> Unit)?,
    modifier: Modifier = Modifier,
    onRetryTailscale: () -> Unit = rememberPlatformTailscaleRetry(),
) {
    Row(
        modifier = modifier.heightIn(min = InfinitySpacing.MinimumTouchTarget).testTag(NETWORK_LIGHTS_TAG),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(
            text = stringResource(Res.string.network_lights_label),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(end = 4.dp).clearAndSetSemantics {},
        )
        val publicDescription = stringResource(
            Res.string.network_light_cd,
            stringResource(Res.string.network_public_name),
            state.public.stateText(),
        )
        LightChip(
            look = state.public.look(),
            label = state.public.label(),
            modifier = Modifier
                .testTag(NETWORK_LIGHT_PUBLIC_TAG)
                .clearAndSetSemantics { contentDescription = publicDescription },
        )
        state.tailscale?.let { status ->
            val action = status.action()
            val description = stringResource(
                Res.string.network_light_cd,
                stringResource(Res.string.network_tailscale_name),
                status.stateText(),
            )
            val actionLabel = stringResource(
                if (action == TailscaleLightAction.RETRY) Res.string.network_tailscale_action_retry
                else Res.string.network_tailscale_action_open,
            )
            val onClick: (() -> Unit)? = when (action) {
                TailscaleLightAction.RETRY -> onRetryTailscale
                TailscaleLightAction.OPEN_SETTINGS -> onOpenTailscaleSettings
            }
            LightChip(
                look = status.look(),
                label = status.label(),
                modifier = Modifier
                    .testTag(NETWORK_LIGHT_TAILSCALE_TAG)
                    .heightIn(min = InfinitySpacing.MinimumTouchTarget)
                    .clip(InfinityShapeTokens.Small)
                    .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
                    .clearAndSetSemantics {
                        contentDescription = description
                        if (onClick != null) {
                            role = Role.Button
                            onClick(label = actionLabel) { onClick(); true }
                        }
                    },
            )
        }
    }
}

@Composable
private fun LightChip(look: LightLook, label: String, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier.padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        NetworkLightDot(look)
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** 模型行品牌图标右下角的小灯，与“网络”行对应的灯同色同形；外圈用 [ringColor] 与图标分开。 */
@Composable
fun ModelNetworkLightBadge(light: ModelNetworkLight, ringColor: Color, modifier: Modifier = Modifier) {
    val (look, description) = when (light) {
        is ModelNetworkLight.Public ->
            light.status.look() to stringResource(Res.string.network_model_via_public_cd, light.status.stateText())
        is ModelNetworkLight.Tailnet ->
            light.status.look() to stringResource(Res.string.network_model_via_tailnet_cd, light.status.stateText())
    }
    Box(
        modifier = modifier.size(12.dp).semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.size(12.dp)) { drawCircle(ringColor) }
        NetworkLightDot(look, size = 8.dp)
    }
}

private const val GLOW_SCALE = 2.1f

const val NETWORK_LIGHTS_TAG = "network_lights"
const val NETWORK_LIGHT_PUBLIC_TAG = "network_light_public"
const val NETWORK_LIGHT_TAILSCALE_TAG = "network_light_tailscale"

/** 跨端读取当前平台的网络指示灯实时状态。 */
@Composable
expect fun rememberPlatformNetworkLightsUiState(): NetworkLightsUiState

/** 跨端获取重新拉起内置 Tailscale 的操作回调。 */
@Composable
expect fun rememberPlatformTailscaleRetry(): () -> Unit
