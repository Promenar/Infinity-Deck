package com.promenar.infinity.ui.sync

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleStartEffect
import com.promenar.infinity.data.sync.realtime.DeviceId
import com.promenar.infinity.data.sync.realtime.RealtimeSyncStatus
import com.promenar.infinity.resources.*
import com.promenar.infinity.ui.common.motion.LocalMotionPaused
import com.promenar.infinity.ui.common.network.rememberAnimationsEnabled
import com.promenar.infinity.ui.theme.InfinityMotion
import com.promenar.infinity.ui.theme.InfinityStarCold
import com.promenar.infinity.ui.theme.StarlaneInk
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.stringResource

/**
 * 当前工作区是否处于前台可见态：
 * 桌面端后台保活多个主工作区时，非活跃层仅跳过布局放置仍留在组合树中；
 * 通过该 CompositionLocal 显式通知子组件暂停帧循环，切回前台后无损续接。
 */
val LocalWorkspaceVisible = compositionLocalOf { true }

internal const val SYNC_CONSTELLATION_AMBIENT_FRAME_MS = 33L
internal const val SYNC_CONSTELLATION_TRANSFER_FRAME_MS = 16L

@Composable
internal fun rememberSyncConstellationClock(
    motion: Boolean,
    visible: Boolean,
    started: Boolean,
    enabled: Boolean,
    transferring: Boolean,
): FloatState {
    val workspaceVisible = LocalWorkspaceVisible.current
    val motionPaused = LocalMotionPaused.current
    val running = motion && visible && started && enabled && workspaceVisible && !motionPaused
    val frameIntervalMs by rememberUpdatedState(
        if (transferring) SYNC_CONSTELLATION_TRANSFER_FRAME_MS else SYNC_CONSTELLATION_AMBIENT_FRAME_MS,
    )
    val clock = remember { mutableFloatStateOf(0f) }
    LaunchedEffect(running) {
        if (!running) return@LaunchedEffect
        var last = withFrameNanos { it }
        while (true) {
            // 帧间先挂起再按需向 FrameClock 申请下一帧，避免 120Hz 屏幕下每 VSync 空转提交空帧；
            // 存在实时传输脉冲时自动切至 16ms 保持暖色星流丝滑，空闲态以 33ms 维持低功耗呼吸。
            delay(frameIntervalMs)
            withFrameNanos { now ->
                val deltaNanos = (now - last).coerceIn(0L, 80_000_000L)
                if (deltaNanos > 0L) {
                    clock.floatValue = (clock.floatValue + deltaNanos * 1e-9f) % 600f
                }
                last = now
            }
        }
    }
    return clock
}

@Composable
private fun LinkActivity.label(): String = stringResource(when (this) {
    LinkActivity.Sending -> Res.string.sync_flow_sending
    LinkActivity.Receiving -> Res.string.sync_flow_receiving
    LinkActivity.Both -> Res.string.sync_flow_both
    LinkActivity.Online -> Res.string.sync_rt_peer_status_online
    LinkActivity.Offline -> Res.string.sync_rt_peer_status_offline
    LinkActivity.Paused -> Res.string.sync_rt_peer_status_paused
})

@Composable
internal fun SyncConstellation(status: RealtimeSyncStatus) {
    val peers = remember(status) { status.constellation() }
    val enabled = status.enabled && !status.activeLanSummary.isNullOrBlank()
    val inspecting = LocalInspectionMode.current
    val motion = rememberAnimationsEnabled() && !inspecting
    var visible by remember { mutableStateOf(false) }
    var started by remember { mutableStateOf(false) }
    if (!inspecting) LifecycleStartEffect(Unit) {
        started = true
        onStopOrDispose { started = false }
    }
    val transferring = remember(peers) { peers.any { it.activity.send || it.activity.receive } }
    val clock = rememberSyncConstellationClock(
        motion = motion,
        visible = visible,
        started = started,
        enabled = enabled,
        transferring = transferring,
    )
    val shell = RoundedCornerShape(14.dp)
    BoxWithConstraints(
        Modifier.fillMaxWidth().clip(shell).background(StarlaneInk.space)
            .border(.75.dp, StarlaneInk.idle.copy(alpha = .15f), shell)
            .onGloballyPositioned { visible = !it.boundsInWindow().isEmpty }
            .testTag("sync_constellation"),
    ) {
        val perPage = if (maxWidth < 294.dp) 2 else 3
        val pages = maxOf(1, (peers.size + perPage - 1) / perPage)
        val identities = peers.map { it.id }
        var page by remember(identities, perPage) { mutableIntStateOf(0) }
        var focus by remember(identities, page, perPage) { mutableStateOf<DeviceId?>(null) }
        val height = (maxWidth * .56f).coerceIn(216.dp, 304.dp)
        val density = LocalDensity.current
        val local = stringResource(Res.string.sync_flow_local)
        val area = maxWidth
        val hostComputer = status.localPlatform.isSyncComputer()
        Column {
            Crossfade(
                targetState = identities.drop(page * perPage).take(perPage),
                animationSpec = if (motion) tween(InfinityMotion.DurationShort) else snap(),
                label = "starlane_peers",
            ) { keys ->
                val renderer = remember { StarlaneRenderer() }
                val group = keys.mapNotNull { key -> peers.find { it.id == key } }
                val devices = listOf(hostComputer) + group.map { it.desktop }
                val poses = remember(area, height, density, devices) {
                    with(density) { constellationLayout(area.toPx(), height.toPx(), devices) }
                }
                val weights = poses.indices.map { i ->
                    animateFloatAsState(
                        targetValue = if (i == 0 || focus == null || group[i - 1].id == focus) 1f else .18f,
                        animationSpec = if (motion) tween(InfinityMotion.DurationShort) else snap(),
                        label = "starlane_focus",
                    )
                }
                val connections = group.map { peer ->
                    animateFloatAsState(
                        targetValue = if (peer.activity.connected) 1f else 0f,
                        animationSpec = if (motion) tween(InfinityMotion.DurationShort) else snap(),
                        label = "starlane_connection",
                    )
                }
                var presentedFrame by remember(renderer) { mutableStateOf<ImageBitmap?>(null) }
                var canvasSize by remember(area, height, density) {
                    mutableStateOf(
                        with(density) { IntSize(area.toPx().roundToInt(), height.toPx().roundToInt()) },
                    )
                }
                val latestPoses by rememberUpdatedState(poses)
                val latestGroup by rememberUpdatedState(group)
                val latestEnabled by rememberUpdatedState(enabled)
                val latestMotion by rememberUpdatedState(motion)
                val latestDensity by rememberUpdatedState(density.density)
                val latestWeights by rememberUpdatedState(weights)
                val latestConnections by rememberUpdatedState(connections)
                if (!inspecting) {
                    LaunchedEffect(renderer) {
                        // 首帧 DeviceMesh/64-bin 笔刷查找表构建与每帧 ~11,000+ 粒子软光栅全部放到后台双缓冲执行，
                        // 自动合并积压帧；UI 线程 Canvas 仅执行单次 drawImage，消除进页 SlowUI 尖峰。
                        snapshotFlow {
                            val w = canvasSize.width
                            val h = canvasSize.height
                            if (w <= 0 || h <= 0) {
                                null
                            } else {
                                StarlaneFrameSpec(
                                    widthPx = w.toFloat(),
                                    heightPx = h.toFloat(),
                                    density = latestDensity,
                                    poses = latestPoses,
                                    peers = latestGroup,
                                    enabled = latestEnabled,
                                    weights = latestWeights.map { it.value },
                                    connections = latestConnections.map { it.value },
                                    time = clock.floatValue,
                                    motion = latestMotion,
                                )
                            }
                        }
                            .filterNotNull()
                            .distinctUntilChanged()
                            .conflate()
                            .collect { spec ->
                                val frame = withContext(Dispatchers.Default) {
                                    renderer.renderOffscreen(spec)
                                }
                                if (frame != null) {
                                    presentedFrame = frame
                                    // 等待至少一帧 UI 渲染提交后再允许后台写回交替缓冲，避免快速连帧引发 SkBitmap 读写竞争。
                                    withFrameNanos { }
                                }
                            }
                    }
                }
                Box(Modifier.fillMaxWidth().height(height)) {
                    Canvas(
                        Modifier
                            .fillMaxSize()
                            .graphicsLayer()
                            .onSizeChanged { if (it != canvasSize) canvasSize = it },
                    ) {
                        if (inspecting) {
                            // 静态预览与截图基线维持同步渲染，确保像素 100% 一致。
                            renderer.draw(
                                this, poses, group, enabled, weights.map { it.value },
                                connections.map { it.value }, clock.floatValue, motion,
                            )
                        } else {
                            // 首帧后台光栅完成前自然透出容器纯黑深空底色，完成后仅做一次离屏位图贴图。
                            presentedFrame?.let { frame ->
                                val dstW = size.width.roundToInt()
                                val dstH = size.height.roundToInt()
                                if (frame.width == dstW && frame.height == dstH) {
                                    drawImage(frame)
                                } else if (dstW > 0 && dstH > 0) {
                                    drawImage(image = frame, dstSize = IntSize(dstW, dstH))
                                }
                            }
                        }
                    }
                    for ((i, pose) in poses.withIndex()) {
                        val remote = group.getOrNull(i - 1)
                        val title = remote?.name ?: local
                        val active = remote != null && focus == remote.id
                        val interaction = remember { MutableInteractionSource() }
                        val focused by interaction.collectIsFocusedAsState()
                        val pressed by interaction.collectIsPressedAsState()
                        val hovered by interaction.collectIsHoveredAsState()
                        val color = StarlaneInk.devices[i]
                        val emphasis by animateFloatAsState(
                            when {
                                active || pressed -> 1f
                                focused || hovered -> .58f
                                else -> 0f
                            },
                            animationSpec = if (motion) tween(InfinityMotion.DurationShort) else snap(),
                            label = "starlane_device",
                        )
                        val online = remote?.activity?.connected ?: enabled
                        val linkState = remote?.activity?.label()
                        val x = with(density) { pose.x.toDp() }
                        val y = with(density) { pose.y.toDp() }
                        val scale = with(density) { pose.scale.toDp() }
                        val half = minOf(x - 3.dp, area - x - 3.dp, if (poses.size >= 4) area * .144f else area * .223f, 84.dp)
                        val top = maxOf(0.dp, y - scale * .82f)
                        val bottom = minOf(height, y + scale * (if (pose.desktop) .97f else .87f) + 27.dp)
                        Box(
                            Modifier.absoluteOffset(x - half, top).size(half * 2, bottom - top)
                                .clip(RoundedCornerShape(12.dp))
                                .semantics {
                                    contentDescription = remote?.name ?: status.localDeviceName
                                    if (linkState != null) stateDescription = linkState
                                    selected = active
                                }
                                .clickable(interactionSource = interaction, indication = null, role = Role.Button) {
                                    focus = if (active) null else remote?.id
                                }
                                .testTag("sync_device_$i"),
                            contentAlignment = Alignment.BottomCenter,
                        ) {
                            Text(
                                title,
                                modifier = Modifier.clip(CircleShape).background(StarlaneInk.panel)
                                    .background(color.copy(alpha = emphasis * .15f))
                                    .border(1.dp, color.copy(alpha = .08f + .87f * emphasis), CircleShape)
                                    .padding(horizontal = 7.dp, vertical = 3.dp),
                                style = MaterialTheme.typography.labelSmall,
                                maxLines = 1, overflow = TextOverflow.Ellipsis,
                                color = if (online || active) InfinityStarCold else StarlaneInk.idle,
                            )
                        }
                    }
                }
            }
            val target = peers.find { it.id == focus }
            val linked = peers.count { it.activity.connected }
            val summary = when {
                target != null -> target.activity.label()
                peers.any { it.activity.send } && peers.any { it.activity.receive } -> LinkActivity.Both.label()
                peers.any { it.activity.send } -> LinkActivity.Sending.label()
                peers.any { it.activity.receive } -> LinkActivity.Receiving.label()
                else -> stringResource(Res.string.sync_flow_links, linked, peers.size)
            }
            Row(
                Modifier.padding(horizontal = 12.dp).fillMaxWidth().heightIn(min = 36.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                val name = target?.name ?: status.localDeviceName
                val detail = if (peers.isEmpty()) stringResource(Res.string.sync_flow_idle) else summary
                if (pages > 1 && area < 370.dp * density.fontScale) {
                    Column(Modifier.weight(1f).padding(vertical = 5.dp)) {
                        DeviceCaption(name)
                        ActivityCaption(detail)
                    }
                } else {
                    DeviceCaption(name, Modifier.weight(1f))
                    ActivityCaption(detail)
                }
                if (pages > 1) {
                    for (next in listOf(false, true)) {
                        val step = if (next) 1 else -1
                        val canTurn = page + step in 0 until pages
                        Icon(
                            if (next) Icons.AutoMirrored.Rounded.KeyboardArrowRight else Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                            contentDescription = stringResource(if (next) Res.string.sync_flow_next else Res.string.sync_flow_previous),
                            tint = if (canTurn) InfinityStarCold else StarlaneInk.idle.copy(alpha = .42f),
                            modifier = Modifier.size(40.dp).clip(CircleShape).background(StarlaneInk.panel)
                                .clickable(enabled = canTurn, role = Role.Button) { page = nextConstellationPage(page, step, pages) }.padding(7.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DeviceCaption(name: String, modifier: Modifier = Modifier) {
    Text(name, modifier, style = MaterialTheme.typography.labelMedium, color = InfinityStarCold,
        maxLines = 1, overflow = TextOverflow.Ellipsis)
}

@Composable
private fun ActivityCaption(label: String) {
    Text(label, style = MaterialTheme.typography.labelSmall, color = StarlaneInk.idle,
        maxLines = 1, overflow = TextOverflow.Ellipsis)
}
