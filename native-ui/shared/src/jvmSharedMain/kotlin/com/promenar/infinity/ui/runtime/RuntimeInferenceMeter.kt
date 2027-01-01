package com.promenar.infinity.ui.runtime

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.Crossfade
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.material.icons.rounded.Insights
import androidx.compose.material3.Icon
import com.promenar.infinity.resources.Res
import com.promenar.infinity.resources.runtime_inference_empty
import com.promenar.infinity.resources.runtime_inference_action
import org.jetbrains.compose.resources.stringResource
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.promenar.infinity.data.inference.*
import com.promenar.infinity.ui.common.*
import com.promenar.infinity.ui.theme.InfinityMonospace
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

internal class RuntimeInferenceState(val preview: InferenceSnapshot? = null) {
    var pinned by mutableStateOf<Long?>(null)
    var period by mutableIntStateOf(0)
}

@Composable
internal fun RuntimeInferenceState.observeInference(active: Boolean): InferenceSnapshot {
    val snapshot by produceState(remember(this) { preview ?: inferenceLedger.snapshot() }, this, active) {
        if (!active || preview != null) return@produceState
        inferenceLedger.changes.collectLatest {
            do {
                val next = inferenceLedger.snapshot()
                value = next
                if (next.active.isEmpty()) break
                delay(1000)
            } while (true)
        }
    }
    val id = pinned
    if (id != null && snapshot.selected(id)?.id != id) SideEffect { pinned = null }
    return snapshot
}

internal val InferenceCall.unit get() = if (local) "t/s" else "字/秒"
internal val InferenceCall.statusLabel get() = when (status) {
    InferenceStatus.LIVE -> if (firstMs == null) "等待首字" else "生成中"
    InferenceStatus.TIMEOUT -> "请求超时"
    InferenceStatus.CANCELLED -> "已取消"
    InferenceStatus.FAILED -> "失败"
    InferenceStatus.DONE -> "已结束"
}

private val clock = DateTimeFormatter.ofPattern("HH:mm:ss")
internal fun InferenceCall.stamp(): String = clock.format(Instant.ofEpochMilli(startedAt).atZone(ZoneId.systemDefault()))

@Composable
internal fun RuntimeInferenceMeter(
    state: RuntimeInferenceState,
    motion: Boolean,
    onStats: () -> Unit,
    short: Boolean = false,
    mini: Boolean = false,
    active: Boolean = true,
) {
    val snapshot = state.observeInference(active)
    val duration = if (motion && active) 175 else 0
    val stats = stringResource(Res.string.runtime_inference_action)
    // 按有无记录切换容器。采样更新和新请求仍由原仪表自行过渡。
    AnimatedContent(
        targetState = snapshot,
        contentKey = { it.active.isEmpty() && it.history.isEmpty() },
        transitionSpec = { fadeIn(tween(duration)) togetherWith fadeOut(tween(duration)) },
        label = "推理记录",
    ) { shown ->
        val call = shown.selected(state.pinned)
        when {
            call == null -> Row(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Rounded.Insights, null, Modifier.size(20.dp), tint = MaterialTheme.colorScheme.primary)
                Text(stringResource(Res.string.runtime_inference_empty), Modifier.weight(1f).padding(start = 10.dp), fontSize = 14.sp)
                InfinityButton(stats, onStats, size = InfinityButtonSize.Compact, variant = InfinityButtonVariant.Subtle)
            }
            mini -> CompactInferenceMeter(call, stats, onStats)
            else -> InferenceChart(shown, state, motion && active, onStats, short)
        }
    }
}

@Composable
private fun CompactInferenceMeter(call: InferenceCall, stats: String, onStats: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Column(Modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(colors.primary.copy(.06f))
            .clickable(role = Role.Button, onClickLabel = stats, onClick = onStats).padding(10.dp),
            verticalAlignment = Alignment.CenterVertically) {
            Text(call.model, Modifier.weight(1f), color = colors.onSurface,
                fontWeight = FontWeight.Medium, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            val value = when {
                call.failed || call.status == InferenceStatus.CANCELLED -> call.statusLabel
                !call.live -> "上次 · " + call.firstMs.millis()
                call.trace.lastOrNull() == null -> call.statusLabel
                else -> decimal(call.trace.last()) + " " + call.unit
            }
            Text(value, fontFamily = InfinityMonospace, color = if (call.failed) colors.error else colors.primary,
                fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        InferenceTokens(call)
    }
}

@Composable
private fun InferencePicker(
    snapshot: InferenceSnapshot,
    state: RuntimeInferenceState,
    onStats: (() -> Unit)?,
) {
    val c = MaterialTheme.colorScheme
    var menu by remember { mutableStateOf(false) }
    val selected = snapshot.selected(state.pinned) ?: return
    Row(Modifier.fillMaxWidth().heightIn(min = 42.dp), horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.weight(1f, fill = false).infinityMenuHost(menu)) {
            val auto = state.pinned == null
            InfinityButton(if (auto) "自动跟随" else "锁定查看", { menu = true },
                icon = if (auto) Icons.Rounded.GraphicEq else Icons.Rounded.Lock,
                trailingIcon = Icons.Rounded.ExpandMore,
                variant = InfinityButtonVariant.AccentSurface, size = InfinityButtonSize.Compact)
            InfinityDropdownMenu(menu, { menu = false }, minWidth = 208.dp) {
                InfinityMenuItem(text = { Text("自动跟随") }, selected = auto,
                    onClick = { state.pinned = null; menu = false })
                // 固定菜单打开时的选项顺序，避免并发完成恰好改变触摸目标。
                val options = remember(menu) {
                    val live = (snapshot.active + listOfNotNull(selected)).distinctBy { it.id }
                    live + snapshot.history.asSequence().filterNot { it.id == selected.id }
                        .take((6 - live.size).coerceAtLeast(0)).toList()
                }
                var query by remember(menu) { mutableStateOf("") }
                if (options.size > 6) {
                    InfinitySearchBar(query, { query = it }, Modifier.width(216.dp), placeholder = "搜索调用")
                }
                options.filter { query.isBlank() || it.model.contains(query.trim(), ignoreCase = true) ||
                    it.id.toString() == query.trim().removePrefix("#") }.forEach { option ->
                    val call = snapshot.selected(option.id)?.takeIf { it.id == option.id }
                    InfinityMenuItem(
                        text = {
                            Column {
                                Text(option.model, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                InfinityMetaLine(listOf(option.stamp(), call?.statusLabel ?: "已过期", "#" + option.id),
                                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp), color = c.onSurfaceVariant, maxLines = 1)
                            }
                        }, enabled = call != null, selected = state.pinned == option.id,
                        onClick = { state.pinned = option.id; menu = false },
                    )
                }
            }
        }
        if (onStats != null) {
            InfinityButton(stringResource(Res.string.runtime_inference_action), onStats, trailingIcon = Icons.Rounded.ChevronRight,
                size = InfinityButtonSize.Compact, variant = InfinityButtonVariant.Subtle)
        } else {
            Text(when {
                !selected.live -> if (state.pinned == null) "最近一次" else "已结束"
                else -> "${snapshot.active.size} 路生成"
            }, color = c.onSurfaceVariant, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
internal fun InferenceChart(
    snapshot: InferenceSnapshot,
    state: RuntimeInferenceState,
    motion: Boolean,
    onStats: (() -> Unit)? = null,
    short: Boolean = false,
) {
    val call = snapshot.selected(state.pinned) ?: return
    val meter = remember(call) {
        RuntimeMeter(
            id = "inference:${call.id}",
            title = call.model,
            label = when {
                !call.live -> "末次速率"
                call.local -> "解码速率"
                else -> "出字速率"
            },
            value = decimal(call.trace.lastOrNull()),
            unit = call.unit,
            state = (if (call.local) "本地" else "云端") + " " + call.statusLabel,
            trace = call.trace, live = call.live, warning = call.failed,
            notes = listOf("首字耗时" to call.firstMs.millis(),
                "输入 / 输出" to (call.input.digits() + " / " + call.output.digits())),
        )
    }
    val height = when {
        short -> 149
        onStats != null -> 166
        else -> 156
    }
    val extra = 114 * (LocalDensity.current.fontScale - 1f).coerceAtLeast(0f)
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
        InferencePicker(snapshot, state, onStats)
        Box(Modifier.fillMaxWidth().height((height + extra).dp)) {
            Crossfade(meter.id, animationSpec = tween(if (motion) 190 else 0), label = "切换请求") { key ->
                val last = remember(key) { arrayOf(meter) }
                val view = if (key == meter.id) meter else last[0]
                SideEffect { last[0] = view }
                RuntimeTide(view, motion && view.live, probe = true, recorded = !view.live)
            }
        }
        if (onStats != null) InferenceTokens(call)
        Spacer(Modifier.height(7.dp))
    }
}
