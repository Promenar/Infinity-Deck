@file:OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)

package com.promenar.infinity.ui.runtime

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.backhandler.BackHandler
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.*
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.promenar.infinity.platform.LocalPlatformCapabilities
import com.promenar.infinity.data.inference.InferenceSnapshot
import com.promenar.infinity.resources.Res
import com.promenar.infinity.resources.runtime_inference_title
import org.jetbrains.compose.resources.stringResource
import com.promenar.infinity.ui.common.*
import com.promenar.infinity.ui.common.network.rememberAnimationsEnabled
import com.promenar.infinity.ui.theme.LocalDesktopReduceMotion
import com.promenar.infinity.ui.theme.infinityDomainColors
import kotlinx.coroutines.launch

/** 仅在预览宿主中读取，截图不订阅实际推理账本。 */
internal val LocalRuntimeInferencePreview = staticCompositionLocalOf { InferenceSnapshot() }

enum class RuntimePage(val title: String) {
    Home("运行中心"), Network("网络监测"), Devices("设备同步"), Inference("推理统计"), History("通知历史"),
    Activities("运行活动"), Details("监测详情"), Process("进程实测"), Channels("监测对象"),
}

@Stable
internal class RuntimePanelState {
    var page by mutableStateOf(RuntimePage.Home)
    var fromHistory by mutableStateOf(false)
    fun openTask(task: RuntimeActivity) {
        source = null
        filter = if (task.ended || task.phase == RuntimePhase.FAILED) 3 else 0
        focus = task.id
        page = RuntimePage.Activities
    }
    var source by mutableStateOf<RuntimeKind?>(null)
    var collapsed by mutableStateOf(false)
    var filter by mutableIntStateOf(0)
    var focus by mutableStateOf<String?>(null)
    var selection by mutableStateOf<String?>(null)
    var frozen by mutableStateOf<RuntimeChannel?>(null)
}

internal data class RuntimeActions(
    val manage: () -> Unit,
    val act: (String) -> Unit,
    val locate: (String) -> Unit,
    val unload: (String) -> Unit,
    val cancel: (String) -> Unit,
)

internal data class RuntimeContent(
    val channels: List<RuntimeChannel>,
    val jobs: List<RuntimeActivity>,
    val history: List<RuntimeActivity>,
    val process: RuntimeChannel?,
    val actions: RuntimeActions,
)

/**
 * 置于根布局最上层。入口关闭后宿主可立即停采并释放订阅，退场只读最后一次显示的快照。
 * 仅在进程页实际展开且未暂停时通知宿主采样。
 */
@Composable
fun RuntimeCenter(
    open: Boolean,
    compact: Boolean,
    channels: List<RuntimeChannel>,
    jobs: List<RuntimeActivity>,
    history: List<RuntimeActivity>,
    onDismiss: () -> Unit,
    onManage: () -> Unit,
    onAction: (String) -> Unit,
    onLocate: (String) -> Unit,
    onUnload: (String) -> Unit,
    process: RuntimeChannel? = null,
    onProcessVisible: (Boolean) -> Unit = {},
    modifier: Modifier = Modifier,
    mergedRail: Boolean = false,
    fromHeader: Boolean = false,
    onCancel: (String) -> Unit = {},
    initialPage: RuntimePage? = null,
) {
    val preview = LocalInspectionMode.current
    val visibility = remember { MutableTransitionState(preview && open) }
    visibility.targetState = open
    if (!open && visibility.isIdle && !visibility.currentState) return
    val route = LocalRuntimeRoute.current
    val state = remember { RuntimePanelState().apply { page = initialPage ?: route.start } }
    val data = RuntimeContent(
        channels, jobs, history, process, RuntimeActions(onManage, onAction, onLocate, onUnload, onCancel),
    )
    val snapshot = remember { arrayOf(data) }
    if (open) SideEffect { snapshot[0] = data }
    val displayed = if (open) data else snapshot[0]
    val notify by rememberUpdatedState(onProcessVisible)
    if (open && !preview && state.page == RuntimePage.Process && state.frozen == null) {
        DisposableEffect(Unit) {
            notify(true)
            onDispose { notify(false) }
        }
    }
    val dismiss by rememberUpdatedState(onDismiss)
    val back: () -> Unit = {
        when (state.page) {
            RuntimePage.Home -> dismiss()
            RuntimePage.Process, RuntimePage.Channels -> state.page = RuntimePage.Activities
            RuntimePage.Details -> state.page = RuntimePage.Channels
            else -> {
                state.page = if (state.fromHistory) RuntimePage.History else RuntimePage.Home
                state.fromHistory = false
            }
        }
    }
    if (!preview) BackHandler(enabled = open, onBack = back)
    val focus = remember { FocusRequester() }
    val desktop = LocalPlatformCapabilities.current.isDesktop
    val motion = route.active && !preview && rememberAnimationsEnabled() && !LocalDesktopReduceMotion.current
    val ms = if (motion) 285 else 0
    val colors = MaterialTheme.colorScheme
    val dark = MaterialTheme.infinityDomainColors.isDark
    val backdrop = remember { MutableInteractionSource() }
    val lift = if (!compact) 12 else if (fromHeader) -29 else 29
    val origin = if (compact) TransformOrigin(.92f, if (fromHeader) 0f else 1f) else TransformOrigin(0f, 1f)
    val edge = if (compact) 8.dp else 14.dp
    val drop = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    val handle = Modifier.pointerInput(open, ms) {
        if (!open) return@pointerInput
        val limit = 65.dp.toPx()
        fun reset() {
            scope.launch { drop.animateTo(0f, tween(ms)) }
        }
        detectVerticalDragGestures(
            onVerticalDrag = { change, dy ->
                change.consume()
                scope.launch { drop.snapTo((drop.value + dy).coerceAtLeast(0f)) }
            },
            onDragEnd = { if (drop.value > limit) dismiss() else reset() },
            onDragCancel = { reset() },
        )
    }

    // 裁切层只做一次整体入退场。关闭时拦截剩余触摸，避免落到会话发送区。
    androidx.compose.animation.AnimatedVisibility(
        visibleState = visibility,
        modifier = modifier.fillMaxSize(),
        enter = EnterTransition.None, exit = ExitTransition.None,
        label = "运行中心",
    ) {
        val shade = Modifier.animateEnterExit(enter = fadeIn(tween(ms)), exit = fadeOut(tween(ms)))
        val liftPanel = Modifier.animateEnterExit(
            enter = fadeIn(tween(ms * 2 / 3)) + scaleIn(tween(ms), .96f, origin) +
                slideInVertically(tween(ms)) { it * lift / 350 },
            exit = fadeOut(tween(ms * 2 / 3)) + scaleOut(tween(ms * 2 / 3), .962f, origin) +
                slideOutVertically(tween(ms * 2 / 3)) { it * lift / 470 },
        )
        Box(
            Modifier.fillMaxSize()
                .onPreviewKeyEvent {
                    if (it.type == KeyEventType.KeyDown && it.key == Key.Escape) {
                        if (open) back()
                        true
                    } else false
                }.focusRequester(focus).focusable(),
        ) {
            LaunchedEffect(open) {
                if (open && desktop && !preview) focus.requestFocus()
                if (open) drop.snapTo(0f)
            }
            Box(
                shade.fillMaxSize().background(colors.scrim.copy(alpha = if (compact) .28f else .09f))
                    .clickable(backdrop, null, onClickLabel = "关闭运行中心") { if (open) dismiss() },
            )
            BoxWithConstraints(
                Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing),
            ) {
                val inset = when {
                    compact -> 0.dp
                    mergedRail -> 48.dp
                    else -> 83.dp
                }
                val maxPanelWidth = if (desktop) 460.dp else 404.dp
                val width = if (compact) maxWidth - edge * 2 else minOf(maxPanelWidth, maxWidth - edge - inset)
                val free = if (maxHeight < 620.dp) edge * 2 else if (compact) 94.dp else 72.dp
                val height = (maxHeight - free).coerceAtMost(if (compact) 770.dp else 786.dp)
                Surface(
                    modifier = Modifier.align(if (compact) Alignment.BottomCenter else Alignment.BottomStart)
                        .padding(start = inset, bottom = edge).then(liftPanel)
                        .size(width.coerceAtLeast(0.dp), height.coerceAtLeast(0.dp))
                        .graphicsLayer { translationY = drop.value }
                        .semantics { paneTitle = "运行中心" }
                        .testTag("runtime-center"),
                    color = if (dark) colors.surfaceContainerLow else colors.surface,
                    shape = RoundedCornerShape(if (compact) 24.dp else 20.dp),
                    border = BorderStroke(.7.dp, colors.outlineVariant.copy(alpha = .74f)),
                    shadowElevation = 10.dp,
                ) {
                    Column(
                        Modifier.fillMaxSize().background(
                            Brush.verticalGradient(
                                listOf(colors.primary.copy(alpha = .025f), Color.Transparent),
                                endY = with(LocalDensity.current) { 238.dp.toPx() },
                            ),
                        ),
                    ) {
                        if (compact) Box(
                            Modifier.fillMaxWidth().height(17.dp).then(handle),
                            contentAlignment = Alignment.BottomCenter,
                        ) {
                            Box(Modifier.size(34.dp, 4.dp).background(colors.onSurface.copy(alpha = .17f), RoundedCornerShape(50)))
                        }
                        RuntimeBody(displayed, state, motion, back, onDismiss, route.active && open)
                    }
                }
            }
            if (!open) Box(Modifier.fillMaxSize().clickable(backdrop, null) {})
        }
    }
}

@Composable
private fun ColumnScope.RuntimeBody(
    data: RuntimeContent,
    state: RuntimePanelState,
    motion: Boolean,
    back: () -> Unit,
    dismiss: () -> Unit,
    active: Boolean,
) {
    val current = data.channels.firstOrNull { it.meter.id == state.selection }
    val channel = current ?: data.channels.firstOrNull()
    val page = state.page
    val history = runtimeHistory()
    val route = LocalRuntimeRoute.current
    val preview = if (LocalInspectionMode.current) LocalRuntimeInferencePreview.current else null
    val inference = remember(preview) { RuntimeInferenceState(preview) }
    SideEffect { if (active) route.track(page) }
    LaunchedEffect(history, active) { if (active) history.prune() }
    // 选中对象在采样间消失时退出该详情，不能悄悄把另一资源显示在原有详情中。
    LaunchedEffect(state.selection, current?.meter?.id) {
        if (current == null && state.selection != null) {
            state.selection = null
            if (state.page == RuntimePage.Details) state.page = RuntimePage.Activities
        }
    }
    Row(
        Modifier.fillMaxWidth().heightIn(min = 53.dp).padding(start = if (page == RuntimePage.Home) 20.dp else 5.dp, end = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (page != RuntimePage.Home) InfinityBackButton(onClick = back)
        val title = if (page == RuntimePage.Inference) stringResource(Res.string.runtime_inference_title) else page.title
        Text(title, Modifier.weight(1f), fontSize = 19.sp, fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
        if (page == RuntimePage.Home) {
            Box(Modifier.size(36.dp), contentAlignment = Alignment.Center) {
                InfinityIconButton(Icons.Rounded.NotificationsNone, "通知历史", { state.page = RuntimePage.History },
                    size = InfinityIconButtonSize.Compact)
                if (history.unread > 0) Box(Modifier.align(Alignment.TopEnd).padding(top = 6.dp, end = 6.dp)
                    .size(6.dp).background(MaterialTheme.colorScheme.error, RoundedCornerShape(50)))
            }
        }
        if (page == RuntimePage.Activities && channel != null) InfinityIconButton(
            Icons.Rounded.Tune, "监测对象", { state.page = RuntimePage.Channels }, size = InfinityIconButtonSize.Compact)
        InfinityIconButton(Icons.Rounded.Close, "关闭运行中心", dismiss)
    }
    val holder = rememberSaveableStateHolder()
    AnimatedContent(
        page, Modifier.fillMaxWidth().weight(1f),
        transitionSpec = {
            val sign = if (targetState == RuntimePage.Home || initialState in listOf(RuntimePage.Process, RuntimePage.Details)) -1 else 1
            val ms = if (motion) 220 else 0
            fadeIn(tween(ms)) + slideInHorizontally(tween(ms)) { sign * it / 10 } togetherWith
                fadeOut(tween(ms * 2 / 3)) + slideOutHorizontally(tween(ms * 2 / 3)) { -sign * it / 14 }
        },
        label = "运行中心层级",
    ) { shown ->
        holder.SaveableStateProvider(shown.name) {
            when (shown) {
                RuntimePage.Home -> BoxWithConstraints(Modifier.fillMaxSize()) {
                    val short = maxHeight < 500.dp
                    Column(Modifier.fillMaxSize()) {
                        RuntimeInferenceMeter(inference, motion, { state.page = RuntimePage.Inference },
                            short = short, mini = this@BoxWithConstraints.maxHeight < 330.dp, active = active && shown == page)
                        RuntimeNotices(state, Modifier.weight(1f), compact = true)
                        Box(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surfaceContainerLow).padding(horizontal = 14.dp)) {
                            RuntimeDestinations(data.jobs) { state.page = it }
                        }
                    }
                }
                RuntimePage.History -> RuntimeNotices(state)
                RuntimePage.Network -> RuntimeNetworkPage(active && shown == page)
                RuntimePage.Devices -> RuntimeDevicesPage(active && shown == page, route.settings)
                RuntimePage.Inference -> RuntimeInferenceDetails(inference, motion, active && shown == page)
                RuntimePage.Process -> ProcessReadout(data.process, state, motion)
                RuntimePage.Details -> {
                    val previous = remember { current }
                    (current ?: previous)?.let { RuntimeDetails(it, data, state, motion) }
                }
                RuntimePage.Channels -> ChannelPicker(data.channels, state)
                RuntimePage.Activities -> BoxWithConstraints(Modifier.fillMaxSize()) {
                    // 极短窗口或大字号时让仪表、筛选和活动共用同一滚动容器。
                    val inline = maxHeight < 490.dp + 126.dp * (LocalDensity.current.fontScale - 1f).coerceAtLeast(0f)
                    RuntimeActivityList(data, state, motion, inline, header = {
                        RuntimeSourceFilter(data, state)
                    })
                }
            }
        }
    }
}
