package com.promenar.infinity.ui.runtime

import androidx.compose.animation.*
import androidx.compose.animation.core.tween
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.*
import com.promenar.infinity.ui.chat.DecisionFlowLayout
import com.promenar.infinity.ui.common.*
import com.promenar.infinity.ui.common.network.rememberAnimationsEnabled
import com.promenar.infinity.ui.theme.*

import androidx.compose.ui.input.pointer.*
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow

@Stable
internal class RuntimeRoute(
    start: RuntimePage = RuntimePage.Home,
    active: Boolean = true,
    count: Int? = null,
    val pageFlow: MutableStateFlow<RuntimePage> = MutableStateFlow(start),
    val settings: () -> Unit = {},
) {
    var start by mutableStateOf(start)
        internal set
    var active by mutableStateOf(active)
        internal set
    var count by mutableStateOf(count)
        internal set
    val track: (RuntimePage) -> Unit = { page -> pageFlow.value = page }
}

internal val LocalRuntimeRoute = compositionLocalOf { RuntimeRoute() }

@Composable
internal fun runtimeHistory() = LocalInfinityNoticeController.current?.history ?: appNoticeHistory

private val channels = listOf(RuntimePage.Network, RuntimePage.Devices, RuntimePage.Activities)
private val icons = listOf(Icons.Rounded.Language, Icons.Rounded.Devices, Icons.Rounded.GraphicEq)

@Composable
internal fun RuntimeDestinations(jobs: List<RuntimeActivity>, select: (RuntimePage) -> Unit) {
    val c = MaterialTheme.colorScheme
    val unknown = jobs.count { it.unknown }
    val count = LocalRuntimeRoute.current.count ?: jobs.count { it.phase == RuntimePhase.RUNNING }
    val summary = listOf(runtimeNetworkSummary(), runtimeDevicesSummary(), when {
        unknown > 0 -> "$unknown 待核实"
        else -> "$count 项运行"
    })
    Row(Modifier.fillMaxWidth().heightIn(min = 66.dp), verticalAlignment = Alignment.CenterVertically) {
        channels.forEachIndexed { index, page ->
            if (index > 0) Box(Modifier.width(.65.dp).height(22.dp).background(c.outlineVariant))
            val warn = (index == 2 && unknown > 0) || (index == 0 && summary[0] in listOf("请求超时","请求失败"))
            val ink = if (warn) MaterialTheme.infinityDomainColors.warning else c.primary
            Column(Modifier.weight(1f).clip(RoundedCornerShape(12.dp)).clickable { select(page) }
                .padding(vertical = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Icon(icons[index], null, Modifier.size(16.dp), ink)
                    Text(listOf("网络","设备","活动")[index], fontSize = 13.sp, color = c.onSurface, fontWeight = FontWeight.Medium)
                }
                Text(summary[index], fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    color = if (warn) ink else c.onSurfaceVariant)
            }
        }
    }
}

private val RuntimeKind.category: String get() = when(this) {
    RuntimeKind.AGENT -> "智能体"
    RuntimeKind.SCHEDULE -> "定时"
    RuntimeKind.TRANSFER -> "传输"
    RuntimeKind.INDEX -> "索引"
    RuntimeKind.MODEL -> "模型"
    RuntimeKind.SYNC -> "同步"
    RuntimeKind.COPY -> "复制"
    RuntimeKind.PERMISSION -> "系统"
    RuntimeKind.RECORDING -> "录音"
    RuntimeKind.WORKFLOW -> "工作流"
    RuntimeKind.MEDIA -> "媒体"
}

@Composable
internal fun RuntimeSourceFilter(data: RuntimeContent, state: RuntimePanelState) {
    val c = MaterialTheme.colorScheme
    var menu by remember { mutableStateOf(false) }
    val kinds = remember(data.jobs, data.history) { (data.jobs + data.history).map { it.kind }.distinct().sortedBy { it.ordinal } }
    val source = state.source
    LaunchedEffect(kinds, source) { if (source != null && source !in kinds) state.source = null }
    val list = data.jobs.filter { source == null || it.kind == source }
    val running = list.count { it.phase == RuntimePhase.RUNNING }
    val waiting = list.count { it.phase == RuntimePhase.PAUSED || it.phase == RuntimePhase.WAITING }
    val ended = data.history.count { source == null || it.kind == source } + list.count { it.phase == RuntimePhase.FAILED }
    Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 10.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.infinityMenuHost(menu)) {
            InfinityButton(source?.category ?: "全部来源", { menu = true }, size = InfinityButtonSize.Compact,
                trailingIcon = Icons.Rounded.ExpandMore)
            InfinityDropdownMenu(menu, { menu = false }) {
                (listOf<RuntimeKind?>(null) + kinds).forEach { option ->
                    InfinityMenuItem(text = { Text(option?.category ?: "全部来源") }, selected = option == source,
                        onClick = { state.source = option; menu = false; state.focus = null })
                }
            }
        }
        Spacer(Modifier.weight(1f))
        InfinityMetaLine(when (state.filter) {
            0 -> listOf("$running 运行","$waiting 等待")
            1 -> listOf("$waiting 项")
            2 -> listOf("$running 项")
            else -> listOf("$ended 项")
        }, style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp), color = c.onSurfaceVariant, maxLines = 1)
    }
}

internal fun Modifier.runtimeHover(hover: ((Boolean) -> Unit)?): Modifier =
    if (hover == null) this else pointerInput(hover) {
        try {
            awaitPointerEventScope {
                while (true) {
                    when (awaitPointerEvent(PointerEventPass.Initial).type) {
                        PointerEventType.Enter -> hover(true)
                        PointerEventType.Exit -> hover(false)
                    }
                }
            }
        } finally { hover(false) }
    }

@Composable
internal fun BoxScope.RuntimePeek(visible: Boolean, jobs: List<RuntimeActivity>, over: (Boolean) -> Unit,
    open: (RuntimePage) -> Unit) {
    val c = MaterialTheme.colorScheme
    val motion = !LocalDesktopReduceMotion.current && rememberAnimationsEnabled()
    val ms = if (motion) 135 else 0
    androidx.compose.animation.AnimatedVisibility(visible, Modifier.align(Alignment.BottomStart).padding(start = 63.dp, bottom = 44.dp),
        enter = fadeIn(tween(ms)) + scaleIn(tween(ms),.97f,TransformOrigin(0f,1f)), exit = fadeOut(tween(ms))) {
        Box(Modifier.runtimeHover(over).padding(start = 17.dp)) {
            Surface(Modifier.width(332.dp), shape = RoundedCornerShape(19.dp), color = c.surface,
                shadowElevation = 11.dp, border = BorderStroke(.7.dp,c.outlineVariant)) {
                Column(Modifier.background(Brush.verticalGradient(listOf(c.primary.copy(.067f),Color.Transparent)))
                    .verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 11.dp)) {
                    Row(Modifier.fillMaxWidth(),verticalAlignment = Alignment.CenterVertically) {
                        Text("运行中心", fontSize = 15.sp,color = c.onSurface,fontWeight = FontWeight.Bold)
                        Spacer(Modifier.weight(1f))
                        Text("${LocalRuntimeRoute.current.count ?: 0} 项运行",fontSize = 12.sp,color = c.onSurfaceVariant)
                        InfinityIconButton(Icons.Rounded.OpenInFull, "展开运行中心", { open(RuntimePage.Home) },
                            size = InfinityIconButtonSize.Compact)
                    }
                    RuntimeInferenceMeter(remember { RuntimeInferenceState() }, motion,
                        { open(RuntimePage.Inference) }, mini = true, active = visible)
                    RuntimeDestinations(jobs, open)
                    runtimeHistory().rows.take(3).forEach { msg ->
                        Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).clickable { open(RuntimePage.History) }
                            .padding(vertical = 7.dp),verticalAlignment = Alignment.CenterVertically) {
                            Text(msg.source,color = c.primary,fontSize = 11.sp)
                            Text(msg.text,Modifier.weight(1f).padding(start=8.dp),fontSize=13.sp,color=c.onSurface,
                                maxLines=1,overflow=TextOverflow.Ellipsis)
                        }
                    }
                }
            }
        }
    }
}
