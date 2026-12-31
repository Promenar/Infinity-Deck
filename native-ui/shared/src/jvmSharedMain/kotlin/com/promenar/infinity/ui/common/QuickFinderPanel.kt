package com.promenar.infinity.ui.common

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.key.*
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.promenar.infinity.ui.chat.inspectorWords
import com.promenar.infinity.ui.settings.relativeTimeLabel
import com.promenar.infinity.ui.settings.rememberMinuteClock
import com.promenar.infinity.ui.theme.InfinityMonospace
import com.promenar.infinity.ui.theme.forInput

/** 两端共用经纬查找卡。宿主负责窗口、过渡、目录数据与实际路由。 */
@Composable
fun QuickFinderPanel(
    items: List<QuickItem>,
    active: Boolean,
    desktop: Boolean,
    onActivate: (QuickItem) -> Unit,
    close: () -> Unit,
    modifier: Modifier = Modifier,
    currentChat: String? = null,
    requester: FocusRequester = remember { FocusRequester() },
) {
    var field by remember { mutableStateOf(TextFieldValue()) }
    val query = field.text
    val results = remember(items, query, desktop) {
        val matches = groupedCommandMatches(items, query)
        if (desktop || query.isNotBlank()) matches else {
            var agents = 0
            matches.filter { it.kind != QuickKind.Action || ++agents <= 3 }
        }
    }
    val counts = remember(results) { results.groupingBy { it.kind }.eachCount() }
    var picked by remember(query) { mutableStateOf<Pair<QuickKind, String>?>(null) }
    var keyboard by remember(query) { mutableStateOf(false) }
    val index = if (results.isEmpty()) -1 else if (picked == null) 0 else
        results.indexOfFirst { it.kind == picked?.first && it.id == picked?.second }.coerceAtLeast(0)
    val list = rememberLazyListState()
    val c = MaterialTheme.colorScheme
    val duration = commandMotionMillis()
    val now = rememberMinuteClock()
    fun open() { if (active) results.getOrNull(index)?.let(onActivate) }
    LaunchedEffect(active) {
        if (active) {
            field = TextFieldValue()
            picked = null
        }
    }
    LaunchedEffect(query, results) { list.requestScrollToItem(0) }
    LaunchedEffect(index, keyboard, results) {
        if (keyboard && index >= 0) list.revealCommand(index)
    }
    BoxWithConstraints(
        modifier.fillMaxWidth().onPreviewKeyEvent { e ->
            if (!active || e.type != KeyEventType.KeyDown || field.composition != null) return@onPreviewKeyEvent false
            when (e.key) {
                Key.DirectionUp, Key.DirectionDown, Key.Tab -> {
                    val up = e.key == Key.DirectionUp || (e.key == Key.Tab && e.isShiftPressed)
                    val next = nextCommandIndex(index, if (up) -1 else 1, results.size)
                    picked = results.getOrNull(next)?.let { it.kind to it.id }
                    keyboard = true
                }
                Key.Enter, Key.NumPadEnter -> open()
                Key.Escape -> close()
                else -> return@onPreviewKeyEvent false
            }
            true
        },
    ) {
        val compact = maxWidth < 420.dp || LocalDensity.current.fontScale > 1.25f
        val footer = maxHeight > 268.dp && maxWidth >= 296.dp && LocalDensity.current.fontScale <= 1.25f
        val hint = when {
            compact -> inspectorWords("快速查找", "Quick find")
            desktop -> inspectorWords("查找会话、房间、面板或操作", "Find chats, rooms, panels or commands")
            else -> inspectorWords("查找会话、房间、智能体或面板", "Find chats, rooms, agents or panels")
        }
        Column(Modifier.fillMaxSize()) {
            Row(
                Modifier.fillMaxWidth().heightIn(min = 58.dp).padding(start = 20.dp, end = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Icon(Icons.Rounded.Search, null, Modifier.size(21.dp), c.primary)
                BasicTextField(
                    value = field,
                    onValueChange = { field = it },
                    enabled = active,
                    modifier = Modifier.weight(1f).focusRequester(requester)
                        .testTag(if (desktop) "desktop_command_input" else "quick_find_input")
                        .semantics { contentDescription = hint },
                    textStyle = MaterialTheme.typography.bodyLarge.copy(color = c.onSurface).forInput(),
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { open() }),
                    cursorBrush = SolidColor(c.primary),
                    decorationBox = { input ->
                        Box(Modifier.fillMaxWidth().heightIn(min = 42.dp), contentAlignment = Alignment.CenterStart) {
                            if (query.isEmpty()) Text(hint, color = c.onSurfaceVariant, fontSize = 15.sp,
                                maxLines = 1, overflow = TextOverflow.Ellipsis)
                            input()
                        }
                    },
                )
                // 测量阶段才会创建输入框，焦点请求必须与输入框在同一次子组合内。
                LaunchedEffect(active, requester) {
                    if (active) requester.requestFocus()
                }
                if (query.isNotBlank()) Text(results.size.toString(), fontFamily = InfinityMonospace,
                    style = MaterialTheme.typography.labelMedium, color = c.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                InfinityIconButton(Icons.Rounded.Close, inspectorWords("关闭快速查找", "Close quick find"), close,
                    enabled = active, size = InfinityIconButtonSize.Compact, variant = InfinityIconButtonVariant.Surface)
            }
            HorizontalDivider(Modifier.padding(horizontal = 17.dp), color = c.outlineVariant.copy(.5f))
            Box(Modifier.weight(1f).fillMaxWidth().testTag("quick_results")) {
                if (results.isEmpty()) {
                    Row(Modifier.align(Alignment.Center), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.SearchOff, null, Modifier.size(20.dp), c.onSurfaceVariant)
                        Spacer(Modifier.width(9.dp))
                        Text(inspectorWords("没有匹配的结果", "No results"), style = MaterialTheme.typography.bodyMedium,
                            color = c.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                } else {
                    LazyColumn(Modifier.fillMaxSize(), state = list,
                        contentPadding = PaddingValues(horizontal = 9.dp, vertical = 4.dp)) {
                        itemsIndexed(results, key = { _, item -> "${item.kind}:${item.id}" }) { i, item ->
                            if (results.getOrNull(i - 1)?.kind != item.kind) {
                                val group = when (item.kind) {
                                    QuickKind.Chat -> if (query.isBlank()) inspectorWords("最近会话", "Recent chats")
                                        else inspectorWords("会话", "Chats")
                                    QuickKind.Room -> inspectorWords("剧场房间", "Theater rooms")
                                    QuickKind.Panel -> inspectorWords("会话面板", "Chat panels")
                                    QuickKind.Action -> if (desktop) inspectorWords("快捷操作", "Quick actions")
                                        else inspectorWords("智能体", "Agents")
                                }
                                Row(Modifier.fillMaxWidth().heightIn(min = 30.dp).padding(horizontal = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically) {
                                    Text(group, color = c.primary, style = MaterialTheme.typography.labelMedium,
                                        modifier = Modifier.semantics { heading() }, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    HorizontalDivider(Modifier.weight(1f).padding(horizontal = 10.dp),
                                        color = c.outlineVariant.copy(.35f))
                                    Text(counts.getValue(item.kind).toString(), fontFamily = InfinityMonospace,
                                        color = c.onSurfaceVariant, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                            val chat = item.kind == QuickKind.Chat
                            val excerpt = remember(item, query) { commandExcerpt(item.excerpt, query) }
                            val stamp = if (chat && item.updatedAt > 0) relativeTimeLabel(item.updatedAt, now) else ""
                            val below = compact || chat
                            CommandCandidateRow(
                                title = item.title,
                                subtitle = if (below) excerpt.ifBlank { item.hint } else "",
                                trailing = if (below) stamp else item.hint,
                                icon = item.icon ?: if (chat) Icons.Rounded.ChatBubbleOutline else Icons.Rounded.TheaterComedy,
                                query = query, active = i == index, duration = duration, compact = compact,
                                current = chat && item.id == currentChat, enabled = active,
                                hover = { keyboard = false; picked = item.kind to item.id },
                                pick = { onActivate(item) },
                                modifier = Modifier.testTag("quick_result_${item.id}"),
                            )
                        }
                    }
                    InfinityVerticalScrollbar(list)
                }
            }
            if (footer) {
                HorizontalDivider(Modifier.padding(horizontal = 18.dp), color = c.outlineVariant.copy(.38f))
                Row(Modifier.height(39.dp).fillMaxWidth().padding(horizontal = 20.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(if (index < 0) "0" else "${index + 1} / ${results.size}", fontFamily = InfinityMonospace,
                        color = c.primary, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Spacer(Modifier.weight(1f))
                    Text(inspectorWords("↑↓ 选择   ↵ 打开   Esc 关闭", "↑↓ Select   ↵ Open   Esc Close"),
                        color = c.onSurfaceVariant, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}
