package com.promenar.infinity.ui.runtime

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.*
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.promenar.infinity.ui.chat.DecisionFlowLayout
import com.promenar.infinity.ui.common.*
import com.promenar.infinity.ui.theme.InfinityMonospace
import com.promenar.infinity.ui.theme.infinityDomainColors
import kotlin.math.*

private val RuntimeKind.glyph get() = when (this) {
    RuntimeKind.MEDIA -> Icons.Rounded.Movie
    RuntimeKind.RECORDING -> Icons.Rounded.Mic
    RuntimeKind.WORKFLOW -> Icons.Rounded.AccountTree
    RuntimeKind.COPY -> Icons.Rounded.ContentCopy
    RuntimeKind.AGENT -> Icons.Rounded.SmartToy
    RuntimeKind.SCHEDULE -> Icons.Rounded.Schedule
    RuntimeKind.SYNC -> Icons.Rounded.Sync
    RuntimeKind.TRANSFER -> Icons.Rounded.SwapVert
    RuntimeKind.MODEL -> Icons.Rounded.Memory
    RuntimeKind.INDEX -> Icons.Rounded.Search
    RuntimeKind.PERMISSION -> Icons.Rounded.VerifiedUser
}

@Composable
private fun RuntimeActivity.statusTint(): Color = if (unknown) MaterialTheme.infinityDomainColors.warning else when (phase) {
    RuntimePhase.FAILED -> MaterialTheme.infinityDomainColors.ragError
    RuntimePhase.APPROVAL -> MaterialTheme.infinityDomainColors.warning
    RuntimePhase.CANCELLED, RuntimePhase.WAITING, RuntimePhase.PAUSED -> MaterialTheme.colorScheme.onSurfaceVariant
    RuntimePhase.DONE -> MaterialTheme.infinityDomainColors.success
    RuntimePhase.RUNNING -> MaterialTheme.colorScheme.primary
}


@Composable
internal fun RuntimeActivityList(
    data: RuntimeContent,
    state: RuntimePanelState,
    motion: Boolean,
    inlineHeader: Boolean,
    header: @Composable () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val filter = state.filter
    val jobs = data.jobs
    val history = if (filter == 3) data.history else emptyList()
    val source = state.source
    val lines = remember(jobs, history, filter, source) {
        when (filter) {
            1 -> jobs.filter { it.phase == RuntimePhase.WAITING || it.phase == RuntimePhase.PAUSED }
            2 -> jobs.filter { it.phase == RuntimePhase.RUNNING }
            3 -> (jobs.filter { it.ended || it.phase == RuntimePhase.FAILED } + history)
                .distinctBy { it.id }
            else -> jobs.filter { !it.ended && it.phase != RuntimePhase.FAILED }
        }.filter { source == null || it.kind == source }
    }
    val focus = state.focus
    val list = key(filter, source) { rememberLazyListState() }
    val tabs = remember {
        listOf("当前", "等待", "运行", "已结束").mapIndexed { i, text ->
            InfinitySegment(i, text, tag = "activity-filter-$i")
        }
    }
    val fill = LocalDensity.current.fontScale <= 1.15f
    val selector: @Composable () -> Unit = {
        key(if (motion) -1 else filter) {
            InfinitySegmentedControl(
                tabs, filter,
                onSelect = {
                    if (state.filter != it) {
                        state.focus = null
                        state.filter = it
                    }
                },
                fillWidth = fill,
                contentPadding = PaddingValues(horizontal = 16.dp),
            )
        }
    }

    LaunchedEffect(filter, focus, inlineHeader) {
        if (focus == null) return@LaunchedEffect
        val index = lines.indexOfFirst { it.id == focus }
        if (index < 0) return@LaunchedEffect
        // 保持已可见且有足够展开空间的行。来自仪表的跨区定位仅按真实活动标识进行。
        val layout = list.layoutInfo
        val row = layout.visibleItemsInfo.firstOrNull { it.key == "job:$focus" }
        if (row == null || row.offset < 0 || row.offset > layout.viewportEndOffset * .64f) {
            list.requestScrollToItem(index + if (inlineHeader) 1 else 0)
        }
    }

    Column(modifier.fillMaxSize().testTag("activity-panel")) {
        if (!inlineHeader) {
            selector()
            header()
        }
        LazyColumn(
            Modifier.fillMaxWidth().weight(1f), state = list,
            contentPadding = PaddingValues(top = if (inlineHeader) 0.dp else 10.dp, bottom = 12.dp),
        ) {
            if (inlineHeader) item("header") {
                Column {
                    selector()
                    header()
                    Spacer(Modifier.height(10.dp))
                }
            }
            if (lines.isEmpty()) item("empty") {
                Column(
                    if (inlineHeader) Modifier.fillMaxWidth().heightIn(min = 96.dp) else Modifier.fillParentMaxSize(),
                    verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Icon(
                        if (filter == 3) Icons.Rounded.History else Icons.Rounded.Schedule,
                        null, Modifier.size(32.dp), tint = colors.primary.copy(alpha = .65f),
                    )
                    Spacer(Modifier.height(12.dp))
                    Text(
                        listOf("暂无活动", "暂无等待中的活动", "暂无进行中的活动", "暂无历史记录")[filter],
                        color = colors.onSurfaceVariant, fontSize = 14.sp,
                    )
                }
            }
            items(lines, key = { "job:" + it.id }) { job ->
                Column(if (motion) Modifier.animateItem() else Modifier) {
                    ActivityRow(job, state, data.actions, motion)
                }
            }
        }
        Box(Modifier.padding(horizontal = 18.dp).fillMaxWidth().height(.5.dp).background(colors.outlineVariant.copy(alpha = .48f)))
        Row(
            Modifier.fillMaxWidth().heightIn(min = 58.dp).padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.CenterVertically,
        ) {
            InfinityButton(
                "进程实测", { state.page = RuntimePage.Process }, icon = Icons.Rounded.Memory,
                variant = InfinityButtonVariant.Subtle, size = InfinityButtonSize.Compact,
            )
            Spacer(Modifier.weight(1f))
            InfinityButton(
                "后台与定时", data.actions.manage, icon = Icons.Rounded.Tune, trailingIcon = Icons.Rounded.ChevronRight,
                variant = InfinityButtonVariant.Subtle, size = InfinityButtonSize.Compact,
            )
        }
    }
}

@Composable
private fun ActivityRow(job: RuntimeActivity, state: RuntimePanelState, actions: RuntimeActions, motion: Boolean) {
    val c = MaterialTheme.colorScheme
    val ink = job.statusTint()
    val expanded = state.focus == job.id
    val glow by animateFloatAsState(if (expanded) 1f else 0f, tween(if (motion) 200 else 0))
    val pane = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 1.dp)
        .clip(RoundedCornerShape(13.dp))
        .drawWithCache { onDrawBehind { if (glow > 0) drawRect(ink.copy(alpha = glow * .06f)) } }
        .semantics { stateDescription = if (expanded) "已展开" else "已收起" }
        .testTag("activity-job-" + job.id)
        .clickable(onClickLabel = if (expanded) "收起记录" else "查看活动记录") {
            state.focus = if (expanded) null else job.id
        }
        .padding(horizontal = 8.dp, vertical = 10.dp)
    DecisionFlowLayout(job.kind.glyph, ink, pane) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (job.time.isNotEmpty()) {
                Text(job.time, fontSize = 11.sp, fontFamily = InfinityMonospace, color = c.onSurfaceVariant, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                Spacer(Modifier.width(10.dp))
            }
            Text(job.source, Modifier.weight(1f), fontSize = 12.sp, maxLines = if (expanded) Int.MAX_VALUE else 1,
                overflow = TextOverflow.Ellipsis, color = c.onSurfaceVariant)
            Spacer(Modifier.width(6.dp))
            ActivityStatus(job, ink, expanded, motion)
        }
        Spacer(Modifier.height(5.dp))
        Text(job.title, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, lineHeight = 21.sp, color = c.onSurface,
            maxLines = if (expanded) Int.MAX_VALUE else 1, overflow = TextOverflow.Ellipsis)
        if (job.detail.isNotBlank()) {
            Spacer(Modifier.height(3.dp))
            Text(job.detail, fontSize = 12.sp, lineHeight = 17.sp, color = c.onSurfaceVariant,
                maxLines = if (expanded) Int.MAX_VALUE else 1, overflow = TextOverflow.Ellipsis)
        }
        val amount = job.fraction?.takeIf { it.isFinite() && it in 0f..1f }
        if (!job.ended && (amount != null || job.measure.isNotBlank())) {
            Row(Modifier.fillMaxWidth().padding(top = 7.dp), verticalAlignment = Alignment.CenterVertically) {
                if (amount != null) {
                    ActivityScale(amount, ink, motion, Modifier.weight(1f))
                    if (job.measure.isNotBlank()) Spacer(Modifier.width(10.dp))
                }
                if (job.measure.isNotBlank()) Text(job.measure, color = c.onSurfaceVariant, fontFamily = InfinityMonospace,
                    fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        val duration = if (motion) 200 else 0
        AnimatedVisibility(
            visible = expanded && job.events.isNotEmpty(),
            enter = fadeIn(tween(duration)) + expandVertically(tween(duration), expandFrom = Alignment.Top),
            exit = fadeOut(tween(duration / 2)) + shrinkVertically(tween(duration), shrinkTowards = Alignment.Top),
        ) {
            Column(Modifier.fillMaxWidth().padding(top = 9.dp)) { ActivityEvents(job, ink) }
        }
        AnimatedVisibility(
            visible = (job.attention || expanded) && (job.action != null || job.locate != null || job.cancellable),
            enter = fadeIn(tween(duration)) + expandVertically(tween(duration)),
            exit = fadeOut(tween(duration / 2)) + shrinkVertically(tween(duration)),
        ) {
            InfinityPillRow(modifier = Modifier.fillMaxWidth().padding(top = 6.dp), spacing = 8.dp) {
                if (job.cancellable) InfinityPillButton("取消", { actions.cancel(job.id) }, compact = true, tone = InfinityPillTone.DANGER)
                job.locate?.let { text ->
                    InfinityPillButton(text, { actions.locate(job.id) }, compact = true, icon = Icons.Rounded.CenterFocusStrong)
                }
                job.action?.let { text ->
                    InfinityPillButton(text, { actions.act(job.id) }, compact = true, tone = InfinityPillTone.PRIMARY)
                }
            }
        }
    }
}

@Composable
private fun ActivityStatus(job: RuntimeActivity, ink: Color, expanded: Boolean, motion: Boolean) {
    val turn by animateFloatAsState(if (expanded) 180f else 0f, tween(if (motion) 180 else 0))
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(job.label, color = ink, fontSize = 12.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
        Spacer(Modifier.width(3.dp))
        Icon(Icons.Rounded.ExpandMore, null, Modifier.size(16.dp).graphicsLayer { rotationZ = turn },
            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = .72f))
    }
}

@Composable
private fun ActivityEvents(job: RuntimeActivity, ink: Color) {
    val c = MaterialTheme.colorScheme
    val events = job.events
    events.forEachIndexed { i, event ->
        val last = i == events.lastIndex
        Row(Modifier.fillMaxWidth().drawWithCache {
            val x = 4.dp.toPx()
            val y = 12.dp.toPx()
            val r = (if (last) 2.5.dp else 1.6.dp).toPx()
            val wire = c.outline.copy(alpha = .36f)
            val stroke = .8.dp.toPx()
            onDrawBehind {
                if (i > 0) drawLine(wire, Offset(x, 0f), Offset(x, y-r), stroke)
                if (!last) drawLine(wire, Offset(x, y+r), Offset(x, size.height), stroke)
                drawCircle(if (last) ink else c.outline, r, Offset(x, y))
            }
        }.padding(start = 15.dp, top = 3.dp, bottom = 3.dp)) {
            Text(event, fontSize = 12.sp, lineHeight = 18.sp, color = if (last) c.onSurface else c.onSurfaceVariant)
        }
    }
}

@Composable
private fun ActivityScale(fraction: Float, ink: Color, motion: Boolean, modifier: Modifier) {
    val value by animateFloatAsState(fraction.coerceIn(0f, 1f), tween(if (motion) 300 else 0))
    val dim = MaterialTheme.colorScheme.onSurface.copy(alpha = .135f)
    Canvas(modifier.height(14.dp).progressSemantics(fraction.coerceIn(0f, 1f))) {
        val p = value
        val y = center.y
        val steps = max(1, (size.width / 17.dp.toPx()).toInt()) * 5
        for (i in 0..steps) {
            val x = i * size.width / steps
            val h = (if (i % 5 == 0) 5.dp else 2.6.dp).toPx()
            drawLine(if (i < steps * p || p >= 1f) ink else dim, Offset(x, y-h), Offset(x, y+h),
                1.25.dp.toPx(), StrokeCap.Round)
        }
    }
}
