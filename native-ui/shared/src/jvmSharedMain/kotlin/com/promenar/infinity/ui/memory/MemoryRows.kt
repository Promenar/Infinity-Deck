package com.promenar.infinity.ui.memory

import com.promenar.infinity.ui.common.FloatingBatchMark
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.promenar.infinity.data.memory.LongTermMemoryKind
import com.promenar.infinity.data.memory.LongTermMemoryValidation
import com.promenar.infinity.ui.common.InfinityFilterChip
import com.promenar.infinity.ui.common.InfinityMetaLine
import com.promenar.infinity.ui.common.InfinityScrollingLine
import com.promenar.infinity.ui.common.InfinitySequenceHeader
import com.promenar.infinity.ui.common.infinityPointerHand
import com.promenar.infinity.ui.common.network.rememberAnimationsEnabled
import com.promenar.infinity.ui.theme.InfinityMonospace

@Composable
internal fun Summary(d: Desk, modifier: Modifier) {
    val colors = MaterialTheme.colorScheme
    val rows = remember(d.all,d.global,d.kind,d.query){
        if(d.perspective)d.all else d.all.filter{d.matchesBase(it)}
    }
    val figures = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum")
    Row(
        modifier.fillMaxWidth().padding(horizontal = 16.dp).heightIn(min = 48.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        // 会话只统计当前可见的记录，不展示管理端总量和筛选器。
        if (d.perspective) {
            Text(if(d.filtering)d.t("匹配 ${d.visible.size} 条","${d.visible.size} matches") else d.t("${rows.size} 条可见","${rows.size} visible"), color = colors.onSurface, style = figures)
            Spacer(Modifier.weight(1f))
            Text(if(d.mode==3)d.t("含正文 ${d.visible.count { d.exposed(it) }} 条","${d.visible.count { d.exposed(it) }} full") else d.t("仅标题","Title only"), style = figures, color = colors.onSurfaceVariant)
        } else {
            val limit = LongTermMemoryValidation.MAX_MEMORIES
            val fresh = rows.count { it.fresh }
            val paused = rows.count { it.paused }
            Row(
                Modifier.weight(1f).semantics { contentDescription = d.t("已用 ${d.total} 条，容量 $limit 条","${d.total} of $limit used") },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    d.total.toString(), color = if (d.total >= limit) colors.primary else colors.onSurface,
                    style = figures, fontSize = 18.sp, fontWeight = FontWeight.SemiBold,
                    fontFamily = InfinityMonospace, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis,
                )
                Text(
                    "/ $limit", color = colors.onSurfaceVariant, style = figures,
                    maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis,
                )
            }
            InfinityFilterChip(
                selected = d.recent, onClick = { d.toggleRecent() },
                enabled = !d.editing && !d.busy && !d.batch && (fresh > 0 || d.recent),
                label = { Text(d.t("未读 $fresh","New $fresh"), style = figures, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis) },
            )
            InfinityFilterChip(
                selected = d.onlyPaused, onClick = { d.togglePaused() },
                enabled = !d.editing && !d.busy && !d.batch && (paused > 0 || d.onlyPaused),
                label = { Text(d.t("停用 $paused","Off $paused"), style = figures, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis) },
            )
        }
    }
}

@Composable
internal fun Section(d: Desk, title: String, count: Int, kind: LongTermMemoryKind?, index: Int) {
    InfinitySequenceHeader(
        ordinal = index, title = title,
        modifier = Modifier.padding(start = 18.dp, end = 18.dp, top = if (index == 1) 4.dp else 16.dp),
        trailingHeader = d.t("$count 条","$count"),
        trailingHeaderColor = if (kind == null || d.batch) MaterialTheme.colorScheme.primary else kindInk(kind),
    )
}

@Composable
private fun MemoryExcerpt(text: String, term: String, accent: Color, modifier: Modifier) {
    val excerpt = remember(text, term, accent) {
        val line = text.replace('\n', ' ').replace('\r', ' ')
        val hit = if (term.isBlank()) -1 else line.indexOf(term, ignoreCase = true)
        var start = (hit - 5).coerceAtLeast(0)
        if (start > 0 && line[start].isLowSurrogate()) start--
        buildAnnotatedString {
            if (start > 0) append("…")
            val prefix = length
            append(line.substring(start))
            if (hit >= 0) {
                val at = prefix + hit - start
                addStyle(SpanStyle(color = accent, fontWeight = FontWeight.SemiBold), at, at + term.length)
            }
        }
    }
    Text(
        excerpt, modifier, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis,
    )
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun Record(d: Desk, e: Entry, first: Boolean, last: Boolean) {
    val colors = MaterialTheme.colorScheme
    val agentView = d.perspective
    val batching = !agentView && d.batch
    val checked = batching && e.m.id in d.checked
    val current = if (batching) checked else !d.adding && (d.form > 0 || d.focus != null) && d.selected?.m?.id == e.m.id
    val paused = !agentView && e.paused
    val fresh = !agentView && e.fresh
    val ink = colors.primary
    val muted = colors.onSurfaceVariant
    val duration = if (rememberAnimationsEnabled()) 165 else 0
    val focus by animateFloatAsState(if (current) 1f else 0f, tween(duration), label = "列表焦点")
    val scale = LocalDensity.current.fontScale.coerceAtLeast(1f)
    val term = d.query.trim()
    val preview = !agentView && (d.form == 0 || term.isNotBlank())
    val height = 66.dp + 42.dp * (scale - 1f) + if (preview) 26.dp * scale else 0.dp
    val meta = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum")
    val margin = 18.dp
    Column(
        Modifier.fillMaxWidth().height(height)
            .drawWithContent {
                val amount = focus
                if (amount > 0f && batching) {
                    drawRoundRect(
                        ink.copy(.115f * amount), Offset(6.dp.toPx(), 2.dp.toPx()),
                        Size((size.width - 12.dp.toPx()).coerceAtLeast(0f), (size.height - 4.dp.toPx()).coerceAtLeast(0f)),
                        CornerRadius(12.dp.toPx()),
                    )
                } else if (amount > 0f) {
                    drawRect(
                        Brush.horizontalGradient(
                            listOf(ink.copy(.125f * amount), ink.copy(.055f * amount), ink.copy(.02f * amount)),
                        ),
                    )
                    drawRoundRect(
                        ink.copy(amount), Offset(5.dp.toPx(), center.y - 14.dp.toPx()),
                        Size(2.dp.toPx(), 28.dp.toPx()), CornerRadius(1.dp.toPx()),
                    )
                }
                if (!last) {
                    drawLine(
                        colors.onSurface.copy(.09f), Offset(margin.toPx(), size.height - .5f),
                        Offset(size.width - margin.toPx(), size.height - .5f), 1f,
                    )
                }
                drawContent()
            }
            .infinityPointerHand(!d.editing)
            .semantics {
                if (batching) toggleableState = ToggleableState(checked) else selected = current
            }
            .combinedClickable(
                enabled = !d.editing && !d.busy,
                role = if (batching) Role.Checkbox else Role.Button,
                onClickLabel = if (batching) (if (checked) d.t("取消选择","Deselect") else d.t("选择记忆","Select memory")) else d.t("查看记忆","View memory"),
                onClick = { d.pick(e) },
                onLongClickLabel = if (agentView || batching) null else d.t("进入多选","Select multiple"),
                onLongClick = if (agentView || batching) null else ({ d.begin(e) }),
            )
            .padding(horizontal = margin),
        verticalArrangement = Arrangement.spacedBy(3.dp, Alignment.CenterVertically),
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            InfinityScrollingLine(Modifier.weight(1f), fadeWidth = 18.dp) {
                Text(
                    e.m.title, color = lerp(if (paused) muted else colors.onSurface, ink, .28f * focus),
                    style = MaterialTheme.typography.titleMedium, fontSize = 16.sp, fontWeight = FontWeight.Medium,
                    maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis,
                )
            }
            if (!agentView) {
                Crossfade(
                    targetState = batching, animationSpec = tween(duration),
                    modifier = Modifier.padding(start = 10.dp), label = "行尾多选",
                ) { selecting ->
                    if (selecting) {
                        FloatingBatchMark(checked)
                    } else {
                        Text(
                            d.age(e), color = muted, style = meta,
                            maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
        if (preview) MemoryExcerpt(e.m.content, term, ink, Modifier.fillMaxWidth())
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            if (agentView) {
                val exposed = d.exposed(e)
                Text(d.describe(e), color = if (exposed) ink else muted, style = meta)
                if (exposed) MemoryExcerpt(e.m.content, term, ink, Modifier.weight(1f).padding(start = 10.dp))
            } else {
                val manual = e.agent == null && e.m.sourceAgentId == null
                val labels = listOfNotNull(
                    if(e.m.ownerSessionId==null)d.t("全局","Global") else if(e.m.sourceSessionId==e.m.ownerSessionId)d.t("隔离","Isolated") else d.t("隔离 · ","Isolated · ")+d.ownerName(e.m.ownerSessionId),
                    if(d.order==0)d.sourceLabel(e) else null,
                    if(manual)null else e.agent,
                )
                InfinityScrollingLine(Modifier.weight(1f), fadeWidth = 14.dp) {
                    InfinityMetaLine(segments = labels, style = meta, color = muted, maxLines = 1)
                }
                if (fresh || paused) {
                    InfinityMetaLine(
                        segments = listOfNotNull(d.t("未读","New").takeIf { fresh }, d.t("已停用","Paused").takeIf { paused }),
                        modifier = Modifier.padding(start = 8.dp), style = meta.copy(fontWeight = FontWeight.Medium),
                        color = if (paused) muted else ink, maxLines = 1,
                    )
                }
            }
        }
    }
}
