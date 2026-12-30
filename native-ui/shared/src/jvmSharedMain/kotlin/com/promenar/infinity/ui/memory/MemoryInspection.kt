package com.promenar.infinity.ui.memory

import androidx.compose.animation.*
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.promenar.infinity.data.memory.LongTermMemoryKind
import com.promenar.infinity.ui.common.*
import com.promenar.infinity.ui.common.network.rememberAnimationsEnabled
import com.promenar.infinity.ui.theme.forReading
import com.promenar.infinity.ui.theme.forInput
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

private val traceClock = DateTimeFormatter.ofPattern("yyyy.MM.dd   HH:mm")

private fun traceStamp(millis: Long) = traceClock.format(Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()))

private enum class DetailPage { Read, Draft, Chat }

@Composable
internal fun Inspect(d: Desk, e: Entry?, modifier: Modifier) {
    val motion = rememberAnimationsEnabled()
    val inset = when (d.form) { 2 -> 32.dp; 1 -> 24.dp; else -> 18.dp }
    val allowed = e != null && d.exposed(e)
    val page = when {
        !d.perspective && d.editing -> DetailPage.Draft
        !d.perspective && d.trace && e != null -> DetailPage.Chat
        else -> DetailPage.Read
    }
    // 切换身份时同步销毁旧正文与草稿。返回详情时保留原文所在的滚动位置。
    key(e?.m?.id, d.view, d.mode, allowed) {
        val reading = rememberScrollState()
        Crossfade(page, modifier = modifier, animationSpec = tween(if (motion) 180 else 0),
            label = "记忆详情切换") { target ->
            when (target) {
                DetailPage.Draft -> MemoryDraft(d, inset, motion)
                DetailPage.Chat -> if (e != null) TraceConversation(d, e, inset)
                DetailPage.Read -> if (e != null) {
                    val accent = kindInk(e.m.kind)
                    val colors = MaterialTheme.colorScheme
                    Column(Modifier.fillMaxSize()) {
                        DetailBar(d, e, inset)
                        Column(
                            Modifier.fillMaxWidth().weight(1f).verticalScroll(reading)
                                .padding(horizontal = inset).padding(top = 24.dp, bottom = 56.dp),
                        ) {
                            Row(Modifier.fillMaxWidth().heightIn(min = 28.dp),
                                verticalAlignment = Alignment.CenterVertically) {
                                DetailIndex("01", accent)
                                Text(d.kindName(e.m.kind), style = MaterialTheme.typography.titleSmall, color = accent)
                                Spacer(Modifier.width(12.dp))
                                Row(Modifier.weight(1f), horizontalArrangement = Arrangement.End,
                                    verticalAlignment = Alignment.CenterVertically) {
                                    if (!d.perspective) {
                                        Icon(if (e.m.ownerSessionId == null) Icons.Rounded.Public else Icons.Rounded.Lock,
                                            null, Modifier.size(15.dp), colors.onSurfaceVariant)
                                        Spacer(Modifier.width(6.dp))
                                    }
                                    InfinityHeaderTitle(if (d.perspective) d.describe(e) else d.ownerName(e.m.ownerSessionId),
                                        style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant,
                                        alignEnd = true, heading = false)
                                }
                            }
                            Spacer(Modifier.height(14.dp))
                            SelectionContainer {
                                Column(Modifier.fillMaxWidth()) {
                                    Text(e.m.title, style = MaterialTheme.typography.headlineLarge.forReading(),
                                        color = colors.onSurface)
                                    if (allowed) {
                                        Spacer(Modifier.height(16.dp))
                                        Text(e.m.content, style = MaterialTheme.typography.bodyLarge.forReading()
                                            .copy(lineHeight = 28.sp), color = colors.onSurface.copy(alpha = .9f))
                                    }
                                }
                            }
                            if (d.perspective && !allowed) {
                                Spacer(Modifier.height(22.dp))
                                if (d.mode == 3) {
                                    Text(d.t("本轮正文额度已用完", "Body limit reached for this turn"),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = colors.onSurfaceVariant)
                                } else {
                                    var open by remember { mutableStateOf(false) }
                                    InfinityButton(if (open) d.t("收起正文", "Collapse") else d.t("按需读取", "Read on demand"),
                                        { open = !open }, size = InfinityButtonSize.Compact,
                                        variant = InfinityButtonVariant.AccentSurface,
                                        trailingIcon = if (open) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore)
                                    androidx.compose.animation.AnimatedVisibility(open,
                                        enter = fadeIn(tween(if(motion) 170 else 0)) + expandVertically(tween(if(motion) 190 else 0)),
                                        exit = fadeOut(tween(if(motion) 130 else 0)) + shrinkVertically(tween(if(motion) 180 else 0))) {
                                        val excerpt = d.fetchBody(e.m.id) ?: d.t("正文不可用", "Body unavailable")
                                        Text(excerpt, Modifier.padding(top=18.dp),
                                            style = MaterialTheme.typography.bodyLarge.forReading().copy(lineHeight = 28.sp),
                                            color = colors.onSurface)
                                    }
                                }
                            }
                            if (!d.perspective) {
                                Spacer(Modifier.height(36.dp))
                                SourceTrail(d, e, accent)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DetailIndex(number: String, accent: Color) {
    Text(number, style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum",
        letterSpacing = 1.sp), color = accent)
    Spacer(Modifier.padding(horizontal = 10.dp).size(1.dp, 12.dp).background(accent.copy(alpha = .44f)))
}

@Composable
private fun DetailRule() {
    Spacer(Modifier.fillMaxWidth().height(.5.dp)
        .background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = .46f)))
}

@Composable
private fun DetailBar(d: Desk, e: Entry, inset: Dp) {
    val palette = MaterialTheme.colorScheme
    val phone = d.stacked
    Row(Modifier.fillMaxWidth().heightIn(min = 64.dp)
        .padding(start = if (phone) 4.dp else inset, end = inset - 10.dp),
        verticalAlignment = Alignment.CenterVertically) {
        if (phone) InfinityIconButton(Icons.AutoMirrored.Rounded.ArrowBack, d.t("返回列表", "Back to list"), { if (!d.trace && !d.editing && !d.busy) d.back() }, enabled = !d.busy)
        InfinityHeaderTitle(
            when {
                d.perspective -> d.sessionTitle
                e.paused -> d.t("已停用", "Disabled")
                else -> d.t("记忆详情", "Memory details")
            }, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium, color = palette.onSurface,
        )
        if (d.perspective || d.batch) {
            Icon(Icons.Rounded.Visibility, null, Modifier.size(16.dp), palette.onSurfaceVariant)
            Text(d.t("只读", "Read only"), Modifier.padding(start = 6.dp, end = 10.dp), style = MaterialTheme.typography.labelLarge,
                color = palette.onSurfaceVariant)
        } else {
            fun current() = !d.busy && !d.trace && !d.editing && !d.batch && !d.perspective && d.selected == e
            InfinityIconButton(Icons.Rounded.Edit, d.t("编辑记忆", "Edit memory"), { if (current()) d.edit() }, enabled = !d.busy)
            var open by remember { mutableStateOf(false) }
            Box(Modifier.infinityMenuHost(open)) {
                InfinityIconButton(Icons.Rounded.MoreVert, d.t("更多操作", "More actions"), { if (current()) open = true }, enabled = !d.busy)
                InfinityDropdownMenu(expanded = open, onDismissRequest = { open = false }, alignToAnchorEnd = true) {
                    if (e.fresh) InfinityMenuItem(text = { Text(d.t("标为已读", "Mark as read")) },
                        leadingIcon = { Icon(Icons.Rounded.DoneAll, null) },
                        onClick = { open = false; if (current()) d.markRead() })
                    InfinityMenuItem(text = { Text(if (e.paused) d.t("启用记忆", "Enable memory") else d.t("停用记忆", "Disable memory")) },
                        leadingIcon = { Icon(if (e.paused) Icons.Rounded.PlayArrow else Icons.Rounded.Pause, null) },
                        onClick = { open = false; if (current()) d.toggleActive() })
                    InfinityMenuItem(text = { Text(d.t("更改归属", "Change scope")) },
                        leadingIcon = { Icon(Icons.Rounded.SwapHoriz, null) },
                        onClick = { open = false; if (current()) d.askMove() })
                    InfinityMenuItem(text = { Text(d.t("删除记忆", "Delete memory")) }, destructive = true,
                        leadingIcon = { Icon(Icons.Rounded.DeleteOutline, null) },
                        onClick = { open = false; if (current()) d.requestDelete() })
                }
            }
        }
    }
    DetailRule()
}

@Composable
private fun SourceTrail(d: Desk, e: Entry, accent: Color) {
    val palette = MaterialTheme.colorScheme
    val manual = e.m.sourceAgentId == null && e.m.sourceSessionId == null && e.m.sourceMessageId == null
    val canTrace = !e.m.sourceSessionId.isNullOrBlank() && !e.m.sourceMessageId.isNullOrBlank()
    val quote = e.quote?.takeIf { it.isNotBlank() && !manual }
    val changed = e.m.updatedAt != e.m.createdAt
    Spacer(Modifier.fillMaxWidth().height(.65.dp).background(Brush.horizontalGradient(
        listOf(accent.copy(alpha = .46f), palette.outlineVariant.copy(alpha = .35f), Color.Transparent))))
    Row(Modifier.fillMaxWidth().padding(top = 14.dp, bottom = 8.dp).heightIn(min = 48.dp),
        verticalAlignment = Alignment.CenterVertically) {
        DetailIndex("02", accent)
        InfinityHeaderTitle(d.t("记忆来源", "Source"), Modifier.weight(1f), style = MaterialTheme.typography.titleMedium,
            color = palette.onSurface, fontWeight = FontWeight.SemiBold)
        if (canTrace && !d.batch) {
            InfinityButton(d.t("查看会话", "View chat"), {
                if (!d.busy && d.selected == e && !d.perspective && !d.editing && !d.trace && !d.batch) d.openTrace()
            }, variant = InfinityButtonVariant.Subtle, size = InfinityButtonSize.Compact,
                icon = Icons.Rounded.FormatQuote, enabled = !d.busy)
        }
    }
    if (changed) TrailMoment(d.t("更新", "Updated"), e.m.updatedAt, accent, true)
    TrailMoment(if (manual) d.t("手动添加", "Added manually") else d.t("记录", "Recorded"), e.m.createdAt, accent, false)
    if (!manual) {
        Column(Modifier.fillMaxWidth().padding(start = 28.dp, top = 6.dp)) {
            InfinityScrollingLine(Modifier.fillMaxWidth()) {
                InfinityMetaLine(listOfNotNull(e.session ?: d.t("来源会话不可用", "Source chat unavailable"), e.agent),
                    style = MaterialTheme.typography.titleSmall, color = palette.onSurface, maxLines = 1)
            }
            Spacer(Modifier.height(12.dp))
            if (quote != null) {
                InfinityOpticalVeilContainer(accent, Modifier.fillMaxWidth(),
                    contentPadding = PaddingValues(start = 14.dp, end = 4.dp, top = 10.dp, bottom = 10.dp)) {
                    SelectionContainer {
                        Text(quote, style = MaterialTheme.typography.bodyMedium.forReading().copy(lineHeight = 24.sp),
                            color = palette.onSurface)
                    }
                }
            } else if (!e.session.isNullOrBlank() && (!canTrace || d.loadingTrace)) {
                Text(if (d.loadingTrace) d.t("正在读取原消息…", "Loading message…")
                    else d.t("原消息不可用", "Message unavailable"),
                    style = MaterialTheme.typography.bodySmall, color = palette.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun TrailMoment(label: String, millis: Long, accent: Color, next: Boolean) {
    val ink = MaterialTheme.colorScheme.onSurfaceVariant
    Row(Modifier.fillMaxWidth().heightIn(min = 40.dp).drawWithContent {
        val point = Offset(8.dp.toPx(), size.height / 2f)
        val halo = 10.dp.toPx()
        if (next) {
            drawLine(accent.copy(alpha = .36f), point + Offset(0f, halo * .6f),
                point + Offset(0f, size.height - halo * .6f), .75.dp.toPx())
        }
        drawCircle(Brush.radialGradient(listOf(accent.copy(alpha = .26f), accent.copy(alpha = 0f)),
            center = point, radius = halo), halo, point)
        drawCircle(accent.copy(alpha = .42f), 5.dp.toPx(), point, style = Stroke(.7.dp.toPx()))
        drawCircle(accent, 2.25.dp.toPx(), point)
        drawContent()
    }.padding(start = 28.dp), verticalAlignment = Alignment.CenterVertically) {
        InfinityHeaderTitle(label, Modifier.weight(1f), style = MaterialTheme.typography.titleSmall, color = ink, heading = false)
        Spacer(Modifier.width(8.dp))
        Text(traceStamp(millis), style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
            color = ink)
    }
}

@Composable
private fun TraceConversation(d: Desk, e: Entry, inset: Dp) {
    val accent = kindInk(e.m.kind)
    val colors = MaterialTheme.colorScheme
    val type = MaterialTheme.typography
    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().heightIn(min = 64.dp)
            .padding(start = if (d.stacked) 4.dp else inset - 12.dp, end = inset),
            verticalAlignment = Alignment.CenterVertically) {
            InfinityIconButton(Icons.AutoMirrored.Rounded.ArrowBack, d.t("返回记忆详情", "Back to memory"), { if (d.trace) d.back() })
            InfinityHeaderTitle(e.session ?: d.t("来源会话", "Source chat"), Modifier.weight(1f),
                style = type.titleMedium, color = colors.onSurface)
            Text(d.t("会话片段", "Excerpt"), style = type.labelMedium, color = colors.onSurfaceVariant)
        }
        DetailRule()
        Column(Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState())
            .padding(horizontal = inset).padding(top = 24.dp, bottom = 48.dp)) {
            val turns = e.turns.filter { it.text.isNotBlank() }
            val original = e.quote?.takeIf { it.isNotBlank() }
            Crossfade(d.loadingTrace, animationSpec = tween(if (rememberAnimationsEnabled()) 150 else 0),
                label = "原消息读取") { loading ->
                when {
                    loading -> Text(d.t("正在读取原消息…", "Loading message…"),
                        style = type.bodyMedium, color = colors.onSurfaceVariant)
                    turns.any { it.original } -> Column {
                        turns.forEachIndexed { index, turn ->
                            if (index > 0) Spacer(Modifier.height(22.dp))
                            val author = when (turn.author) {
                                "你" -> d.t("你", "You")
                                "智能体" -> d.t("智能体", "Agent")
                                else -> turn.author
                            }
                            if (turn.original) OriginalMessage(d, author, turn.text, accent)
                            else TraceReply(author, turn.text)
                        }
                    }
                    original != null -> OriginalMessage(d, "", original, accent)
                    else -> Text(d.t("原消息不可用", "Message unavailable"),
                        style = type.bodyMedium, color = colors.onSurfaceVariant)
                }
            }
        }
    }
}

@Composable
private fun OriginalMessage(d: Desk, author: String, quote: String, accent: Color) {
    val type = MaterialTheme.typography
    InfinityOpticalVeilContainer(accent, Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(start = 16.dp, end = 4.dp, top = 14.dp, bottom = 14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            InfinityHeaderTitle(author, Modifier.weight(1f), style = type.titleSmall, color = accent, heading = false)
            Icon(Icons.Rounded.FormatQuote, null, Modifier.size(16.dp), accent)
            Text(d.t("原消息", "Original"), Modifier.padding(start = 4.dp), style = type.labelMedium, color = accent)
        }
        Spacer(Modifier.height(8.dp))
        SelectionContainer {
            Text(quote, style = type.bodyLarge.forReading().copy(lineHeight = 28.sp),
                color = MaterialTheme.colorScheme.onSurface)
        }
    }
}

@Composable
private fun TraceReply(agent: String, message: String) {
    val colors = MaterialTheme.colorScheme
    InfinityHeaderTitle(agent, Modifier.fillMaxWidth(), style = MaterialTheme.typography.titleSmall,
        color = colors.onSurfaceVariant, heading = false)
    Spacer(Modifier.height(6.dp))
    SelectionContainer {
        Text(message, style = MaterialTheme.typography.bodyLarge.forReading().copy(lineHeight = 27.sp),
            color = colors.onSurface.copy(alpha = .84f))
    }
}

@Composable
private fun MemoryDraft(d: Desk, inset: Dp, motion: Boolean) {
    val kind = d.draftKind
    val title = d.draftTitle
    val body = d.draftBody
    val adding = remember { d.adding }
    var error by remember { mutableStateOf<String?>(null) }
    var kindMenu by remember { mutableStateOf(false) }
    var choosingOwner by remember { mutableStateOf(false) }
    fun clearError() {
        error = null
        d.error = null
    }
    val palette = MaterialTheme.colorScheme
    val titleSize = title.trim().length
    val bodySize = body.trim().length
    val valid = titleSize in 1..80 && bodySize in 1..2000 && (adding || d.dirty) &&
        !d.busy && !choosingOwner && (!adding || d.draftOwner in d.owners)
    Column(Modifier.fillMaxSize().imePadding()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = inset).heightIn(min = 64.dp),
            verticalAlignment = Alignment.CenterVertically) {
            InfinityHeaderTitle(if (adding) d.t("新增记忆", "New memory") else d.t("编辑记忆", "Edit memory"), Modifier.weight(1f),
                style = MaterialTheme.typography.titleMedium, color = palette.onSurface)
            InfinityButton(d.t("取消", "Cancel"), { if (d.editing && !d.busy) d.back() }, enabled = !d.busy,
                variant = InfinityButtonVariant.Subtle, size = InfinityButtonSize.Compact)
            Spacer(Modifier.width(8.dp))
            InfinityButton(d.t("保存", "Save"), { if (d.editing && !d.busy) error = d.save() },
                variant = InfinityButtonVariant.Primary, size = InfinityButtonSize.Compact, enabled = valid)
        }
        DetailRule()
        Column(Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState())
            .padding(horizontal = inset).padding(top = 8.dp, bottom = 40.dp)) {
            Row(Modifier.fillMaxWidth().heightIn(min = 56.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(d.t("类型", "Type"), Modifier.weight(1f), style = MaterialTheme.typography.titleSmall, color = palette.onSurface)
                Box(Modifier.infinityMenuHost(kindMenu)) {
                    InfinityButton(d.kindName(kind), { kindMenu = true }, enabled = !d.busy, variant = InfinityButtonVariant.AccentSurface,
                        accentOverride = kindInk(kind), trailingIcon = Icons.Rounded.ExpandMore)
                    InfinityDropdownMenu(expanded = kindMenu, onDismissRequest = { kindMenu = false }, alignToAnchorEnd = true) {
                        LongTermMemoryKind.entries.forEach { k ->
                            InfinityMenuItem(text = { Text(d.kindName(k)) }, selected = kind == k, onClick = {
                                d.draftKind = k
                                kindMenu = false
                                clearError()
                            })
                        }
                    }
                }
            }
            if (adding) {
                ScopePicker(d, d.t("归属", "Scope"), d.owners, d.draftOwner, choosingOwner,
                    onExpand = { choosingOwner = it },
                    onSelect = { d.draftOwner = it; clearError() })
            } else {
                Row(Modifier.fillMaxWidth().heightIn(min = 56.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(d.t("归属", "Scope"), style = MaterialTheme.typography.titleSmall, color = palette.onSurface)
                    Spacer(Modifier.width(12.dp))
                    InfinityHeaderTitle(d.ownerName(d.draftOwner), Modifier.weight(1f), alignEnd = true, heading = false,
                        style = MaterialTheme.typography.bodyMedium, color = palette.onSurfaceVariant)
                }
            }
            DraftLabel(d.t("标题", "Title"), titleSize, 80)
            InfinityTextField(value = title, onValueChange = { d.draftTitle = it; clearError() }, enabled = !d.busy,
                modifier = Modifier.fillMaxWidth().semantics { contentDescription = d.t("记忆标题", "Memory title") },
                textStyle = MaterialTheme.typography.titleMedium.forInput(), singleLine = true, isError = titleSize > 80)
            Spacer(Modifier.height(12.dp))
            DraftLabel(d.t("正文", "Body"), bodySize, 2000)
            InfinityTextField(value = body, onValueChange = { d.draftBody = it; clearError() }, enabled = !d.busy,
                modifier = Modifier.fillMaxWidth().semantics { contentDescription = d.t("记忆正文", "Memory body") },
                textStyle = MaterialTheme.typography.bodyLarge.forInput().copy(lineHeight = 26.sp),
                minLines = 6, maxLines = 14, isError = bodySize > 2000)
        }
        Box(Modifier.fillMaxWidth().heightIn(min = 44.dp).padding(horizontal = inset),
            contentAlignment = Alignment.CenterStart) {
            Crossfade(error ?: d.error, animationSpec = tween(if (motion) 150 else 0), label = "校验结果") { issue ->
                Text(issue.orEmpty(), style = MaterialTheme.typography.bodySmall, color = palette.error)
            }
        }
    }
}

@Composable
private fun DraftLabel(name: String, count: Int, limit: Int) {
    val palette = MaterialTheme.colorScheme
    Row(Modifier.fillMaxWidth().heightIn(min = 44.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(name, Modifier.weight(1f), style = MaterialTheme.typography.titleSmall, color = palette.onSurface)
        Text("$count / $limit", style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
            color = if (count <= limit) palette.onSurfaceVariant else palette.error)
    }
}
