package com.promenar.infinity.ui.runtime

import androidx.compose.animation.*
import androidx.compose.animation.core.tween
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Insights
import com.promenar.infinity.resources.Res
import com.promenar.infinity.resources.runtime_inference_empty
import com.promenar.infinity.resources.runtime_inference_period_empty
import com.promenar.infinity.resources.runtime_inference_current
import com.promenar.infinity.resources.runtime_inference_quarter_hour
import com.promenar.infinity.resources.runtime_inference_hour
import com.promenar.infinity.resources.runtime_inference_today
import org.jetbrains.compose.resources.stringResource
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.promenar.infinity.data.inference.*
import com.promenar.infinity.domain.repository.CacheUsageAggregate
import com.promenar.infinity.ui.common.InfinitySegment
import com.promenar.infinity.ui.common.InfinitySegmentedControl
import com.promenar.infinity.ui.common.formatCacheHitRate
import com.promenar.infinity.ui.theme.InfinityMonospace
import kotlinx.coroutines.delay
import java.time.Instant
import java.time.ZoneId
import java.util.Locale

private fun Double?.percent() = this?.let { formatCacheHitRate(it, Locale.CHINA) } ?: "—"
internal fun Number?.digits() = this?.let { String.format(Locale.US, "%,d", it.toLong()) } ?: "—"
internal fun Long?.millis() = this?.let { "$it ms" } ?: "—"
private fun Double?.speed(unit: String) = this?.let { String.format(Locale.US, "%.1f %s", it, unit) } ?: "—"

@Composable
internal fun InferenceTokens(call: InferenceCall?) {
    InferenceNumbers("输入" to call?.input.digits(), "输出" to call?.output.digits(),
        (if (call?.local == true) "本地 KV" else "缓存命中") to call?.hitRate.percent())
}

@Composable
private fun InferenceNumbers(vararg fields: Pair<String,String>) {
    val c = MaterialTheme.colorScheme
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
        fields.forEachIndexed { i, (title, value) ->
            Column(Modifier.weight(1f), horizontalAlignment = when(i) {
                0 -> Alignment.Start
                fields.lastIndex -> Alignment.End
                else -> Alignment.CenterHorizontally
            }) {
                Text(title, color = c.onSurfaceVariant, fontSize = 12.sp, lineHeight = 17.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                val ink = when {
                    value == "—" -> c.onSurfaceVariant
                    i == fields.lastIndex && value.endsWith("%") -> c.primary
                    else -> c.onSurface
                }
                BasicText(
                    text = value,
                    style = MaterialTheme.typography.bodyMedium.copy(
                        color = ink,
                        fontSize = 17.sp,
                        lineHeight = 23.sp,
                        fontFeatureSettings = "tnum",
                        letterSpacing = 0.sp,
                        fontWeight = FontWeight.Medium,
                        fontFamily = InfinityMonospace,
                    ),
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis,
                    autoSize = TextAutoSize.StepBased(10.sp, 17.sp, .5.sp),
                )
            }
        }
    }
}

@Composable
private fun InferenceDetail(label: String, value: String, accent: Boolean = false) {
    val c = MaterialTheme.colorScheme
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, Modifier.weight(1f, fill = false), fontSize = 13.sp, color = c.onSurfaceVariant)
        Text(value, Modifier.weight(1.5f, fill = false), fontSize = 13.sp, color = if (accent) c.primary else c.onSurface,
            fontFamily = InfinityMonospace, fontWeight = FontWeight.Medium)
    }
}

@Composable
private fun CacheTicks(cache: CacheUsageAggregate) {
    val c = MaterialTheme.colorScheme
    val rate = cache.hitRate
    Canvas(Modifier.fillMaxWidth().padding(vertical = 8.dp).height(16.dp)) {
        val count = (size.width / 4.dp.toPx()).toInt().coerceIn(50, 125)
        val dx = size.width / count
        repeat(count) { i ->
            val x = (i + .5f) * dx
            val active = rate != null && (i + .5) / count <= rate
            drawLine(if (active) c.primary else c.outlineVariant, Offset(x, if (i % 5 == 0) 0f else size.height * .25f),
                Offset(x, size.height), dx * .54f)
        }
    }
}

@Composable
private fun InferenceSummary(s: InferenceTotals) {
    val c = MaterialTheme.colorScheme
    Column(Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
        InferenceNumbers("调用" to s.calls.digits(), "输入" to s.input.digits(), "输出" to s.output.digits())
        InferenceDetail("用量覆盖", "${s.known} / ${s.calls}")
        InferenceDetail("失败", s.failed.toString())
        InferenceDetail("平均首字", s.first.millis())
        if (s.device > 0) InferenceDetail("本地平均速率", s.deviceRate.speed("t/s"))
        if (s.cloud > 0) InferenceDetail("云端平均速率", s.cloudRate.speed("字/秒"))
        HorizontalDivider(Modifier.padding(vertical = 9.dp), color = c.outlineVariant.copy(alpha = .48f))
        if (s.cloud > 0) {
            InferenceDetail("云端缓存命中", s.cache.hitRate.percent(), s.cache.hitRate != null)
            CacheTicks(s.cache)
            InferenceNumbers("读取" to s.cache.cacheReadTokens.takeIf { s.cache.reportedRequests > 0 }.digits(),
                "写入" to s.write.digits(), "读取覆盖" to "${s.cache.reportedRequests}/${s.cloud}")
            InferenceDetail("已报告输入", s.cache.reportedInputTokens.takeIf { s.cache.reportedRequests > 0 }.digits())
        }
        if (s.device > 0) InferenceDetail("本地 KV 复用", "未报告")
    }
}

@Composable
private fun InferenceRow(call: InferenceCall, expanded: Boolean, duration: Int, toggle: () -> Unit) {
    val c = MaterialTheme.colorScheme
    val stamp = remember(call.startedAt) { call.stamp() }
    val angle by androidx.compose.animation.core.animateFloatAsState(if (expanded) 180f else 0f,
        tween(duration), label = "调用详情")
    Column(Modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
            .background(if (expanded) c.primary.copy(alpha = .08f) else c.surfaceContainerLow)
            .clickable(role = Role.Button, onClickLabel = if (expanded) "收起记录" else "查看记录", onClick = toggle)
            .padding(horizontal = 10.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(call.model, color = c.onSurface, fontWeight = FontWeight.Medium, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                com.promenar.infinity.ui.common.InfinityMetaLine(listOf(if (call.local) "本地" else "云端", stamp),
                    color = c.onSurfaceVariant, style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp), maxLines = 1)
            }
            Text(call.statusLabel, color = if (call.failed) c.error else c.onSurfaceVariant, fontSize = 12.sp)
            Icon(Icons.Rounded.ExpandMore, null, Modifier.padding(start = 6.dp).size(18.dp).rotate(angle),
                tint = c.onSurfaceVariant)
        }
        androidx.compose.animation.AnimatedVisibility(expanded,
            enter = expandVertically(tween(duration)) + fadeIn(tween(duration)),
            exit = shrinkVertically(tween(duration)) + fadeOut(tween(duration))) {
            Column(Modifier.padding(horizontal = 10.dp, vertical = 7.dp)) {
                InferenceDetail("输入 / 输出", "${call.input.digits()} / ${call.output.digits()}")
                InferenceDetail("首字耗时", call.firstMs.millis())
                InferenceDetail("平均速率", call.average.speed(call.unit))
                if (call.local) InferenceDetail("本地 KV 复用", "未报告")
                else {
                    InferenceDetail("缓存命中", call.hitRate.percent())
                    InferenceDetail("读取 / 写入", "${call.validRead.digits()} / ${call.validWrite.digits()}")
                }
            }
        }
    }
}

@Composable
private fun EmptyInferencePeriod(current: Boolean) {
    Column(
        Modifier.fillMaxWidth().padding(top = 44.dp, bottom = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(Icons.Rounded.Insights, null, Modifier.size(32.dp), tint = MaterialTheme.colorScheme.primary)
        Spacer(Modifier.height(12.dp))
        Text(
            stringResource(if (current) Res.string.runtime_inference_empty else Res.string.runtime_inference_period_empty),
            style = MaterialTheme.typography.titleSmall,
        )
    }
}

/** 仅在下一次有记录移出统计区间时唤醒，空闲时没有逐秒刷新。 */
@Composable
private fun rememberWindow(snapshot: InferenceSnapshot, period: Int, active: Boolean): LongRange {
    if (period == 0) return LongRange.EMPTY
    val newest = snapshot.active.firstOrNull()?.id
    var now by remember(snapshot.history, newest, period, active) { mutableLongStateOf(System.currentTimeMillis()) }
    val zone = ZoneId.systemDefault()
    val range = remember(now, period, zone) { inferenceWindow(period, now, zone) }
    LaunchedEffect(range, newest, snapshot.history, active) {
        if (!active) return@LaunchedEffect
        val oldest = (snapshot.active.asSequence() + snapshot.history.asSequence())
            .map { it.startedAt }.filter { it in range }.minOrNull() ?: return@LaunchedEffect
        val expires = if (period == 3) {
            Instant.ofEpochMilli(now).atZone(zone).toLocalDate().plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
        } else oldest + (range.last - range.first) + 1
        delay((expires - System.currentTimeMillis()).coerceAtLeast(1))
        now = System.currentTimeMillis()
    }
    return range
}

@Composable
internal fun RuntimeInferenceDetails(state: RuntimeInferenceState, motion: Boolean, active: Boolean = true) {
    val snapshot = state.observeInference(active)
    val duration = if (motion && active) 175 else 0
    val c = MaterialTheme.colorScheme
    val period = state.period.coerceIn(0, 3)
    val fontScale = LocalDensity.current.fontScale
    val periods = listOf(
        InfinitySegment(0, stringResource(Res.string.runtime_inference_current)),
        InfinitySegment(1, stringResource(Res.string.runtime_inference_quarter_hour)),
        InfinitySegment(2, stringResource(Res.string.runtime_inference_hour)),
        InfinitySegment(3, stringResource(Res.string.runtime_inference_today)),
    )
    @Composable fun header() {
        Column(Modifier.fillMaxWidth().animateContentSize(tween(duration))) {
            if (snapshot.selected(state.pinned) != null) {
                InferenceChart(snapshot, state, motion && active)
            } else {
                Spacer(Modifier.height(12.dp))
            }
        }
        InfinitySegmentedControl(periods, period, onSelect = { state.period = it },
            fillWidth = true, compact = true, contentPadding = PaddingValues(horizontal = 16.dp))
    }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val scrollHeader = maxHeight < (355 * fontScale).dp
        Column(Modifier.fillMaxSize()) {
            if (!scrollHeader) header()
            Crossfade(period, Modifier.weight(1f), animationSpec = tween(duration), label = "统计时段") { index ->
                val selected = if (index == 0) snapshot.selected(state.pinned) else null
                val range = rememberWindow(snapshot, index, active)
                val history = remember(snapshot.history, range) {
                    if (index == 0) emptyList() else snapshot.history.filter { it.startedAt in range }
                }
                val saved = remember(history) { InferenceTotals(history) }
                val batch = remember(snapshot.active, selected, range) {
                    if (index == 0) listOfNotNull(selected) else snapshot.active.filter { it.startedAt in range }
                }
                val totals = remember(batch, saved) { InferenceTotals(batch, saved) }
                var expanded by remember(index, selected?.id) { mutableStateOf<Long?>(null) }
                LazyColumn(Modifier.fillMaxSize().testTag("runtime.inference.records"),
                    contentPadding = PaddingValues(bottom = 24.dp)) {
                    if (scrollHeader) item("header") { header() }
                    item("totals") {
                        Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
                            if (totals.calls == 0) {
                                EmptyInferencePeriod(current = index == 0)
                            } else {
                                InferenceSummary(totals)
                                HorizontalDivider(color = c.outlineVariant.copy(alpha = .48f))
                                Row(Modifier.fillMaxWidth().padding(vertical = 11.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Text("调用记录", Modifier.weight(1f), fontSize = 14.sp,
                                        fontWeight = FontWeight.Medium, color = c.onSurface)
                                    if (index != 0) {
                                        Text(if (snapshot.truncated) "最近 ${snapshot.history.size} 条及在途" else "本次启动以来",
                                            fontSize = 12.sp, color = c.onSurfaceVariant)
                                    }
                                }
                            }
                        }
                    }
                    for (group in listOf(batch, history)) {
                        items(group, key = { it.id }) { call ->
                            Column(Modifier.padding(horizontal = 16.dp)) {
                                InferenceRow(call, expanded == call.id, duration) {
                                    expanded = if (expanded == call.id) null else call.id
                                }
                                Spacer(Modifier.height(5.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}
