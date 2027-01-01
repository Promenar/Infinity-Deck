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

@Composable
internal fun RuntimeNotices(state: RuntimePanelState, modifier: Modifier = Modifier, compact: Boolean = false) {
    val log = runtimeHistory()
    val c = MaterialTheme.colorScheme
    val motion = !LocalDesktopReduceMotion.current && rememberAnimationsEnabled()
    val duration = if (motion) 180 else 0
    val rows = log.rows
    val sources = remember(rows) { rows.map { it.source }.distinct().sorted() }
    var chosen by remember(log) { mutableStateOf<String?>(null) }
    var expanded by remember(log) { mutableStateOf<Long?>(null) }
    var menu by remember { mutableStateOf(false) }
    var confirming by remember(log) { mutableStateOf(false) }
    val source = chosen?.takeIf { it in sources }
    LaunchedEffect(chosen, source) {
        if (source == null && chosen != null) chosen = null
    }
    val visible = remember(rows, source) { if (source == null) rows else rows.filter { it.source == source } }
    val small = InfinityIconButtonSize.Compact
    Column(modifier.fillMaxSize()) {
        AnimatedContent(confirming, transitionSpec = {
            fadeIn(tween(duration)) togetherWith fadeOut(tween(duration / 2))
        }, label = "清空确认") { ask ->
            Row(Modifier.fillMaxWidth().heightIn(min = 52.dp).padding(horizontal = 14.dp),
                verticalAlignment = Alignment.CenterVertically) {
                if (ask) {
                    Text("清空全部通知？", Modifier.weight(1f), fontSize = 14.sp, color = c.onSurface)
                    InfinityButton("取消", { confirming = false }, size = InfinityButtonSize.Compact)
                    Spacer(Modifier.width(6.dp))
                    InfinityButton("清空", {
                        log.clear()
                        chosen = null
                        expanded = null
                        confirming = false
                    }, variant = InfinityButtonVariant.Destructive, size = InfinityButtonSize.Compact)
                } else {
                    if (compact) {
                        Text("通知历史", Modifier.padding(start = 4.dp), fontSize = 15.sp,
                            color = c.onSurface, fontWeight = FontWeight.SemiBold)
                        Text("  ${rows.size}", Modifier.weight(1f), fontFamily = InfinityMonospace,
                            color = c.onSurfaceVariant, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    } else {
                        Box(Modifier.widthIn(max = 130.dp).infinityMenuHost(menu)) {
                            InfinityButton(source ?: "全部来源", { menu = true },
                                size = InfinityButtonSize.Compact, trailingIcon = Icons.Rounded.ExpandMore,
                                enabled = rows.isNotEmpty())
                            InfinityDropdownMenu(menu, { menu = false }, alignToAnchorEnd = true) {
                                (listOf<String?>(null) + sources).forEach { option ->
                                    InfinityMenuItem(text = { Text(option ?: "全部来源", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                        selected = option == source, onClick = {
                                            chosen = option
                                            menu = false
                                            expanded = null
                                        })
                                }
                            }
                        }
                        Text("  ${visible.size} 条", Modifier.weight(1f), fontSize = 12.sp,
                            maxLines = 1, overflow = TextOverflow.Ellipsis, color = c.onSurfaceVariant)
                    }
                    InfinityIconButton(Icons.Rounded.DoneAll, "全部已读", { log.readAll() },
                        size = small, enabled = rows.any { !it.read })
                    if (compact) InfinityIconButton(Icons.Rounded.ChevronRight, "查看全部通知",
                        { state.page = RuntimePage.History }, size = small)
                    else InfinityIconButton(Icons.Rounded.DeleteOutline, "清空全部通知",
                        { confirming = true }, size = small, enabled = rows.isNotEmpty())
                }
            }
        }
        key(source, log) {
            val scroll=rememberLazyListState()
            val first=visible.firstOrNull()?.id
            val prev=remember{arrayOf(first)}
            SideEffect {
                if(prev[0]!=first && !scroll.canScrollBackward && !scroll.isScrollInProgress && expanded==null){
                    scroll.requestScrollToItem(0)
                }
                prev[0]=first
            }
            LazyColumn(Modifier.fillMaxSize().testTag("runtime-history"),state=scroll,
                contentPadding = PaddingValues(start = 10.dp, end = 10.dp, bottom = 14.dp)) {
                if (visible.isEmpty()) item("empty") {
                    Column(Modifier.fillParentMaxSize().then(if (motion) Modifier.animateItem() else Modifier),
                        verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(Icons.Rounded.NotificationsNone, null, Modifier.size(27.dp), c.outline)
                        Text("暂无通知", Modifier.padding(top = 9.dp), fontSize = 14.sp, color = c.onSurfaceVariant)
                    }
                }
                items(visible, key = { it.id }) { msg ->
                    NoticeRow(state, msg, expanded == msg.id, duration, if (motion) Modifier.animateItem() else Modifier) {
                        if (!msg.read) log.read(msg.id)
                        expanded = if (expanded == msg.id) null else msg.id
                    }
                }
                if (!compact && visible.isNotEmpty()) item("retention") {
                    Box(Modifier.fillMaxWidth().padding(vertical = 16.dp), contentAlignment = Alignment.Center) {
                        Text("本次启动以来，最多保留 7 天、500 条", fontSize = 12.sp, color = c.onSurfaceVariant)
                    }
                }
            }
        }
    }
}

@Composable
private fun NoticeRow(state: RuntimePanelState, msg: InfinityNoticeRecord, expanded: Boolean, duration: Int, modifier: Modifier, toggle: () -> Unit) {
    val c = MaterialTheme.colorScheme
    val log = runtimeHistory()
    val important = msg.important && !msg.recovered
    val tint by animateColorAsState(when {
        msg.read -> c.onSurfaceVariant
        important -> c.error
        else -> c.primary
    }, tween(duration), label = "通知状态")
    val glow by animateColorAsState(tint.copy(if (expanded) .065f else 0f), tween(duration), label = "当前通知")
    val page = when (msg.source) {
        "网络" -> RuntimePage.Network
        "同步" -> RuntimePage.Devices
        "模型" -> RuntimePage.Inference
        "媒体", "录音", "传输", "命令" -> RuntimePage.Activities
        else -> null
    }
    val icon = when (msg.source) {
        "录音" -> Icons.Rounded.Mic
        "资料", "文件", "文档" -> Icons.Rounded.FolderOpen
        "网络" -> Icons.Rounded.Language
        "同步" -> Icons.Rounded.Devices
        "模型" -> Icons.Rounded.Memory
        "媒体" -> Icons.Rounded.Movie
        else -> Icons.Rounded.GraphicEq
    }
    val status = when {
        msg.recovered -> "已恢复"
        msg.read -> "已读"
        important -> "重要未读"
        else -> "未读"
    }
    DecisionFlowLayout(icon, tint, modifier.fillMaxWidth().clip(RoundedCornerShape(13.dp))
        .background(glow).semantics { stateDescription = if (expanded) "已展开" else "已收起" }
        .clickable(onClickLabel = if (expanded) "收起通知" else "展开通知", onClick = toggle)
        .padding(horizontal = 8.dp, vertical = 10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(log.time(msg), fontSize = 11.sp, fontFamily = InfinityMonospace, color = c.onSurfaceVariant,
                maxLines = 1, overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.width(9.dp))
            Text(msg.source, Modifier.weight(1f), fontSize = 12.sp, color = c.onSurfaceVariant,
                maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (msg.count > 1) Text("×${msg.count}  ", fontFamily = InfinityMonospace, fontSize = 11.sp, color = tint)
            Text(status, fontSize = 11.sp, color = tint, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Text(msg.text, Modifier.padding(top = 4.dp), fontSize = 15.sp, lineHeight = 21.sp,
            fontWeight = if (msg.read) FontWeight.Normal else FontWeight.SemiBold,
            color = c.onSurface, maxLines = if (expanded) Int.MAX_VALUE else 1, overflow = TextOverflow.Ellipsis)
        androidx.compose.animation.AnimatedVisibility(expanded,
            enter = expandVertically(tween(duration)) + fadeIn(tween(duration)),
            exit = shrinkVertically(tween(duration)) + fadeOut(tween(duration / 2))) {
            Column(Modifier.fillMaxWidth()) {
                if (msg.source.length > 4) Text(msg.source, Modifier.padding(top = 4.dp),
                    fontSize = 12.sp, color = c.onSurfaceVariant)
                Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (page != null) InfinityButton(page.title, {
                        log.read(msg.id)
                        if (page == RuntimePage.Activities) {
                            state.source = null
                            state.filter = if (msg.important) 3 else 0
                            state.focus = null
                        }
                        state.fromHistory = true
                        state.page = page
                    }, modifier = Modifier.weight(1f, fill = false), size = InfinityButtonSize.Compact,
                        trailingIcon = Icons.Rounded.ChevronRight)
                    Spacer(Modifier.weight(1f))
                    InfinityIconButton(Icons.Rounded.Done, "标为已读", { log.read(msg.id) },
                        enabled = !msg.read, size = InfinityIconButtonSize.Compact)
                    InfinityIconButton(Icons.Rounded.DeleteOutline, "删除通知", { log.delete(msg.id) },
                        size = InfinityIconButtonSize.Compact)
                }
            }
        }
    }
}
