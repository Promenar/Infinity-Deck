package com.promenar.infinity.ui.runtime

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.promenar.infinity.data.inference.InferenceCall
import com.promenar.infinity.data.inference.InferenceStatus
import com.promenar.infinity.data.inference.inferenceLedger
import com.promenar.infinity.ui.common.InfinityButton
import com.promenar.infinity.ui.common.InfinityButtonSize
import com.promenar.infinity.ui.common.InfinityButtonVariant
import com.promenar.infinity.ui.common.network.rememberAnimationsEnabled
import com.promenar.infinity.ui.theme.InfinityMonospace
import com.promenar.infinity.ui.theme.infinityDomainColors
import kotlinx.coroutines.*

@Composable
internal expect fun runtimePlatformNetwork(active: Boolean): RuntimeNetworkState

@Composable
private fun recentNetworkRequest(): InferenceCall? {
    val change by inferenceLedger.changes.collectAsState()
    return remember(change) { inferenceLedger.latestCloud() }
}

@Composable
internal fun runtimeNetworkSummary(): String {
    val request = recentNetworkRequest() ?: return "未观测"
    return when {
        request.timeout -> "请求超时"
        request.failed -> "请求失败"
        request.status == InferenceStatus.CANCELLED -> "已取消"
        request.firstMs != null -> "首字 ${request.firstMs} ms"
        request.live -> "等待首字"
        else -> "未测得首字"
    }
}

@Composable
internal fun RuntimeNetworkPage(active: Boolean = true) {
    val request = recentNetworkRequest()
    val state = runtimePlatformNetwork(active)
    val c = MaterialTheme.colorScheme
    val warning = MaterialTheme.infinityDomainColors.warning
    LazyColumn(Modifier.fillMaxSize().testTag("runtime-network"),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 36.dp)) {
        item {
            val status = when (request?.status) {
                InferenceStatus.TIMEOUT -> "请求超时"
                InferenceStatus.FAILED -> "请求失败"
                InferenceStatus.CANCELLED -> "已取消"
                InferenceStatus.DONE -> "已结束"
                InferenceStatus.LIVE -> "进行中"
                null -> ""
            }
            NetworkHeading("最近模型请求", status, if (request?.failed == true) warning else c.onSurfaceVariant)
            Row(Modifier.fillMaxWidth().padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(when {
                    request == null -> "暂无请求记录"
                    request.live && request.firstMs == null -> "等待首字"
                    else -> "首字耗时"
                }, Modifier.weight(1f), color = c.onSurfaceVariant, fontSize = 13.sp, lineHeight = 19.sp)
                val first = request?.firstMs
                Text(first?.toString() ?: "—", Modifier.alignByBaseline(), fontFamily = InfinityMonospace,
                    color = if (first == null) c.onSurfaceVariant else c.onSurface, fontSize = 28.sp,
                    lineHeight = 35.sp, fontWeight = FontWeight.Medium)
                if (first != null) Text("ms", Modifier.padding(start = 5.dp).alignByBaseline(),
                    fontFamily = InfinityMonospace, fontSize = 12.sp, color = c.onSurfaceVariant)
            }
            request?.route?.let { NetworkPath(it, request.failed) }
            Spacer(Modifier.height(17.dp))
            state.facts.forEach { (label, value) ->
                NetworkDivider()
                Row(Modifier.fillMaxWidth().heightIn(min = 41.dp).padding(vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    Text(label, Modifier.weight(1f), color = c.onSurfaceVariant, fontSize = 13.sp)
                    Text(value, color = c.onSurface, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                }
            }
        }
        state.services.forEach { service ->
            item(key = service.name) {
                NetworkDivider()
                Spacer(Modifier.height(14.dp))
                NetworkHeading(service.name, service.status, when {
                    service.warning -> warning
                    service.running -> c.primary
                    else -> c.onSurfaceVariant
                })
                Spacer(Modifier.height(if (service.targets.isEmpty()) 14.dp else 6.dp))
            }
            items(service.targets, key = { it.key }) { target -> NetworkProbe(target, active) }
        }
    }
}

@Composable
private fun NetworkHeading(title: String, status: String, tint: Color) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(title, Modifier.weight(1f), fontWeight = FontWeight.SemiBold,
            fontSize = 15.sp, lineHeight = 21.sp, color = MaterialTheme.colorScheme.onSurface)
        Spacer(Modifier.width(6.dp))
        Text(status, fontSize = 12.sp, lineHeight = 18.sp, color = tint)
    }
}

@Composable
private fun NetworkDivider() {
    HorizontalDivider(thickness = .65.dp, color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = .48f))
}

// 三点只表示本次请求的选路关系。超时不归因于某一跳，也不推算各段耗时。
@Composable
private fun NetworkPath(path: String, timeout: Boolean) {
    val c = MaterialTheme.colorScheme
    val ink = if (timeout) MaterialTheme.infinityDomainColors.warning else c.primary
    val route = listOf("本机", path, "模型服务")
    val narrow = LocalDensity.current.fontScale > 1.25f
    Column(Modifier.fillMaxWidth().clearAndSetSemantics {
        contentDescription = "本机经 ${path} 请求模型服务"
    }) {
        Canvas(Modifier.fillMaxWidth().height(40.dp)) {
            val u = 1.dp.toPx()
            val y = center.y
            val dx = size.width / 3f
            val dash = if (timeout) PathEffect.dashPathEffect(floatArrayOf(3*u, 3*u)) else null
            for (i in 0..1) {
                val start = Offset((.5f + i) * dx + (if (i == 0) 7 else 12) * u, y)
                val end = Offset((1.5f + i) * dx - (if (i == 0) 12 else 7) * u, y)
                drawLine(ink.copy(alpha = .55f), start, end, u, pathEffect = dash)
            }
            for (i in 0..2) {
                val p = Offset((i + .5f) * dx, y)
                val r = (if (i == 1) 16 else 10) * u
                drawCircle(Brush.radialGradient(listOf(ink.copy(alpha = .26f), Color.Transparent), p, r), r, p)
                if (i == 1) {
                    drawArc(ink.copy(alpha = .45f), 10f, 160f, false, p - Offset(9*u, 9*u),
                        Size(18*u, 18*u), style = Stroke(.8f*u))
                    drawArc(ink.copy(alpha = .45f), 190f, 160f, false, p - Offset(9*u, 9*u),
                        Size(18*u, 18*u), style = Stroke(.8f*u))
                }
                drawCircle(ink.copy(alpha = .78f), (if (i == 1) 5.5f else 4f)*u, p, style = Stroke(u))
                if (!timeout || i == 0) drawCircle(ink, if (i == 1) 3*u else 1.7f*u, p)
            }
        }
        Row(Modifier.fillMaxWidth()) {
            route.forEachIndexed { i, text ->
                Text(text, Modifier.weight(1f), textAlign = TextAlign.Center, fontSize = if (narrow) 11.sp else 12.sp,
                    lineHeight = 17.sp, color = if (i == 1) c.onSurface else c.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun NetworkProbe(target: RuntimeNetworkTarget, active: Boolean) {
    var checking by remember(target.key) { mutableStateOf(false) }
    var result by remember(target.key) { mutableStateOf<String?>(null) }
    val c = MaterialTheme.colorScheme
    val warning = MaterialTheme.infinityDomainColors.warning
    val duration = if (rememberAnimationsEnabled()) 155 else 0
    LaunchedEffect(active, target.key, checking) {
        if (!checking) return@LaunchedEffect
        try {
            if (!active) return@LaunchedEffect
            if (!target.gate.begin()) {
                result = "请稍后再试"
                return@LaunchedEffect
            }
            try {
                result = withTimeoutOrNull(8_000L) { withContext(Dispatchers.IO) { target.probe() } }
                    ?: "${target.action}超时"
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                result = "${target.action}失败"
            } finally {
                target.gate.release()
            }
        } finally {
            checking = false
        }
    }
    Row(Modifier.fillMaxWidth().padding(bottom = 12.dp).heightIn(min = 48.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(target.name, fontSize = 13.sp, lineHeight = 19.sp, color = c.onSurface,
                maxLines = 1, overflow = TextOverflow.Ellipsis)
            val label = if (checking) "正在${target.action}" else result ?: "尚未${target.action}"
            Crossfade(label, Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                animationSpec = tween(duration), label = "探测回执") { value ->
                Text(value, fontSize = 12.sp, lineHeight = 18.sp,
                    color = if (value.endsWith("超时") || value.endsWith("失败")) warning else c.onSurfaceVariant)
            }
        }
        Spacer(Modifier.width(8.dp))
        InfinityButton(
            text = if (result == null) target.action else "重新${target.action}",
            onClick = { checking = true },
            modifier = Modifier.semantics { contentDescription = "${target.name}，${target.action}" },
            variant = InfinityButtonVariant.Surface, size = InfinityButtonSize.Compact, enabled = active && !checking,
        )
    }
}
