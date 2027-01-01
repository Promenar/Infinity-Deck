package com.promenar.infinity.ui.memory

import androidx.compose.animation.*
import androidx.compose.animation.core.tween
import androidx.compose.foundation.*
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.promenar.infinity.ui.common.*
import com.promenar.infinity.ui.common.network.rememberAnimationsEnabled

@Composable
internal fun BatchTop(d: Desk) {
    val count = d.checked.size
    Row(Modifier.fillMaxWidth().padding(8.dp).floatingBatchSurface().heightIn(min = 48.dp).padding(horizontal = 6.dp),
        verticalAlignment = Alignment.CenterVertically) {
        InfinityIconButton(Icons.Rounded.Close, d.t("退出多选", "Exit selection"), { d.end() }, enabled = !d.busy)
        InfinityHeaderTitle(d.t("已选 $count 条", "$count selected"), Modifier.weight(1f),
            style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
        InfinityButton(if (count == d.visible.size) d.t("取消全选", "Deselect all") else d.t("全选", "Select all"),
            { d.checkAll() }, size = InfinityButtonSize.Compact, variant = InfinityButtonVariant.Surface,
            enabled = !d.busy && d.visible.isNotEmpty())
    }
}

@Composable
internal fun BatchActions(d: Desk) {
    val active = !d.busy && d.chosen.isNotEmpty() && d.batch
    Row(Modifier.fillMaxWidth().padding(8.dp).floatingBatchSurface().padding(8.dp, 4.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        InfinityIconButton(Icons.Rounded.DoneAll, d.t("标为已读", "Mark as read"), { d.markRead() },
            enabled = active && d.chosen.any { it.fresh }, variant = InfinityIconButtonVariant.Surface)
        InfinityButton(if (d.willPause || d.checked.isEmpty()) d.t("停用", "Disable") else d.t("启用", "Enable"),
            { d.toggleActive() }, modifier = Modifier.weight(1f), enabled = active,
            variant = InfinityButtonVariant.AccentSurface)
        InfinityButton(d.t("删除", "Delete"), { d.requestDelete() }, modifier = Modifier.weight(1f),
            enabled = active, variant = InfinityButtonVariant.DestructiveSurface)
    }
}

@Composable
internal fun Selection(d: Desk) {
    val c = MaterialTheme.colorScheme
    val count = d.checked.size
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(24.dp)) {
        item {
            Text(d.t("批量管理", "Manage memories"), style = MaterialTheme.typography.titleLarge, color = c.onSurface)
            Spacer(Modifier.height(28.dp))
            Text(if (count == 0) d.t("请选择左侧记忆", "Select memories on the left")
                else d.t("已选 $count 条", "$count selected"), style = MaterialTheme.typography.headlineMedium, color = c.primary)
            Spacer(Modifier.height(16.dp))
        }
        d.chosen.groupBy { it.m.ownerSessionId }.forEach { (id, group) ->
            item {
                val paused = group.count { it.paused }
                val active = group.size - paused
                HorizontalDivider(color = c.outlineVariant.copy(alpha = .55f))
                Row(Modifier.fillMaxWidth().padding(vertical = 18.dp)) {
                    InfinityHeaderTitle(d.ownerName(id), Modifier.weight(1f), style = MaterialTheme.typography.titleSmall,
                        color = c.onSurface, heading = false)
                    Text(d.t("${group.size} 条", group.size.toString()), style = MaterialTheme.typography.titleSmall, color = c.primary)
                }
                InfinityMetaLine(listOf(d.t("启用 $active", "$active enabled"), d.t("停用 $paused", "$paused disabled")),
                    style = MaterialTheme.typography.bodyMedium, color = c.onSurfaceVariant)
                Spacer(Modifier.height(24.dp))
            }
        }
    }
}

// 在当前表单内选择，保存或确认移动时才提交。只展示上层允许的目标。
@Composable
internal fun ScopePicker(
    d: Desk,
    label: String,
    options: List<String?>,
    selected: String?,
    expanded: Boolean,
    onExpand: (Boolean) -> Unit,
    onSelect: (String?) -> Unit,
) {
    val c = MaterialTheme.colorScheme
    val focus = LocalFocusManager.current
    val duration = if (rememberAnimationsEnabled()) 170 else 0
    Row(Modifier.fillMaxWidth().heightIn(min = 56.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = MaterialTheme.typography.titleSmall, color = c.onSurface)
        Spacer(Modifier.width(12.dp))
        Box(Modifier.weight(1f), contentAlignment = Alignment.CenterEnd) {
            InfinityButton(onClick = { focus.clearFocus(); onExpand(!expanded) },
                enabled = !d.busy && (expanded || options.isNotEmpty()),
                size = if (d.moving) InfinityButtonSize.Compact else InfinityButtonSize.Standard,
                variant = if (d.moving) InfinityButtonVariant.AccentSurface else InfinityButtonVariant.Subtle) {
                Text(if (selected in options) d.ownerName(selected) else d.t("选择归属", "Select scope"),
                    modifier = Modifier.weight(1f, fill = false), maxLines = 1, overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.labelLarge)
                Spacer(Modifier.width(6.dp))
                Icon(if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore, null, Modifier.size(16.dp))
            }
        }
    }
    AnimatedVisibility(expanded, enter = fadeIn(tween(duration)) + expandVertically(tween(duration)),
        exit = fadeOut(tween(duration)) + shrinkVertically(tween(duration))) {
        var term by remember { mutableStateOf("") }
        val query = term.trim()
        val matches = if (query.isEmpty()) options else options.filter { d.ownerName(it).contains(query, true) }
        val hint = d.t("搜索归属", "Search scopes")
        Column(Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
            InfinityTextField(value = term, onValueChange = { term = it },
                modifier = Modifier.fillMaxWidth().semantics { contentDescription = hint },
                enabled = !d.busy, singleLine = true, compact = true,
                leadingIcon = { Icon(Icons.Rounded.Search, null) }, placeholder = { Text(hint) })
            Spacer(Modifier.height(6.dp))
            key(query) {
                LazyColumn(Modifier.fillMaxWidth().heightIn(max = 196.dp)) {
                    if (matches.isEmpty()) item {
                        Text(d.t("无匹配归属", "No matching scope"), Modifier.padding(vertical = 12.dp),
                            style = MaterialTheme.typography.bodyMedium, color = c.onSurfaceVariant)
                    }
                    items(matches, key = { it?.let { id -> "session:$id" } ?: "global" }) { id ->
                        InfinityMenuItem(
                            text = { Text(d.ownerName(id), maxLines = 2, overflow = TextOverflow.Ellipsis) },
                            leadingIcon = { Icon(if (id == null) Icons.Rounded.Public else Icons.Rounded.Lock, null) },
                            selected = id == selected, enabled = !d.busy && expanded,
                            onClick = {
                                if (!d.busy && id in d.owners) {
                                    focus.clearFocus()
                                    onSelect(id)
                                    onExpand(false)
                                }
                            },
                        )
                    }
                }
            }
        }
    }
}

private enum class Decision { Move, Delete, Discard }

@Composable
internal fun Review(d: Desk) {
    val c = MaterialTheme.colorScheme
    val mode = when {
        d.moving -> Decision.Move
        d.confirmDelete -> Decision.Delete
        d.discard -> Decision.Discard
        else -> null
    }
    val duration = if (rememberAnimationsEnabled()) 170 else 0
    val focus = LocalFocusManager.current
    AnimatedVisibility(mode != null, enter = fadeIn(tween(duration)), exit = fadeOut(tween(duration))) {
        val decision = remember { mode } ?: return@AnimatedVisibility
        val records = remember { d.chosen }
        val move = decision == Decision.Move
        val delete = decision == Decision.Delete
        val e = records.singleOrNull()
        val options = if (move) d.owners.filter { it != e?.m?.ownerSessionId } else emptyList()
        val count = records.size
        val global = records.count { it.m.ownerSessionId == null }
        val stale = (move && e == null) || ((move || delete) &&
            (records.isEmpty() || records.map { it.m } != d.chosen.map { it.m }))
        val shape = RoundedCornerShape(24.dp)
        var choosing by remember { mutableStateOf(false) }
        val blocked = when {
            stale -> d.t("记忆已变化，请重新选择", "Memories changed. Select again.")
            move && options.isEmpty() -> d.t("暂无可移动的归属", "No other scope available")
            move && d.destination == "" -> d.t("选择后可查看谁能使用这条记忆。", "Choose a scope to preview access.")
            move && d.destination !in options -> d.t("请选择可用归属", "Select an available scope")
            move && d.conflict != null -> d.t("目标已有同名记忆，请修改标题或更换目标。",
                "A memory with this title already exists there. Change the title or scope.")
            else -> null
        }
        fun cancel() {
            if (mode == decision && !d.busy) {
                focus.clearFocus()
                d.back()
            }
        }
        LaunchedEffect(Unit) { focus.clearFocus() }
        Box(Modifier.fillMaxSize().background(c.scrim.copy(alpha = .34f))
            .clickable(remember { MutableInteractionSource() }, indication = null) { cancel() }
            .imePadding().padding(18.dp), contentAlignment = Alignment.Center) {
            Column(Modifier.widthIn(max = 420.dp).fillMaxWidth().shadow(8.dp, shape)
                .background(c.surfaceContainerLow, shape).border(.7.dp, c.outlineVariant, shape)
                .clickable(remember { MutableInteractionSource() }, indication = null) {}
                .verticalScroll(rememberScrollState()).padding(20.dp)) {
                Text(when (decision) {
                    Decision.Move -> d.t("更改归属", "Change scope")
                    Decision.Delete -> d.t("删除 $count 条记忆？", if (count == 1) "Delete memory?" else "Delete $count memories?")
                    Decision.Discard -> d.t("放弃本次编辑？", "Discard changes?")
                }, style = MaterialTheme.typography.titleLarge, color = c.onSurface)
                Spacer(Modifier.height(16.dp))
                if (move && e != null) {
                    Text(e.m.title, maxLines = 2, overflow = TextOverflow.Ellipsis,
                        style = MaterialTheme.typography.titleMedium, color = c.primary)
                    Spacer(Modifier.height(16.dp))
                    InfinityMetaLine(listOf(d.t("当前", "Current"), d.ownerName(e.m.ownerSessionId)),
                        style = MaterialTheme.typography.bodyMedium, color = c.onSurfaceVariant)
                    ScopePicker(d, d.t("移至", "Move to"), options, d.destination, choosing,
                        onExpand = { choosing = it },
                        onSelect = { d.destination = it; d.error = null })
                }
                val impact = blocked ?: when (decision) {
                    Decision.Move -> {
                        val destination = d.ownerName(d.destination)
                        val visibility = if (d.destination == null)
                            d.t("允许使用全局记忆的会话可见，原隔离会话不可见。",
                                "Visible to chats using global memory. The original private chat loses access. ")
                        else d.t("仅「$destination」可见，原范围将无法读取。",
                            "Only “$destination” will have access. ")
                        visibility + (if (e?.paused == true || !d.enabled)
                            d.t("启用后生效。", "Applies once enabled. ") else "") +
                            d.t("来源记录保留。", "Source retained.")
                    }
                    Decision.Delete -> d.t("全局 $global 条，隔离 ${count - global} 条。原对话会保留。",
                        "$global global, ${count - global} private. Original chats are kept.")
                    Decision.Discard -> d.t("未保存的内容将丢失。", "Unsaved changes will be lost.")
                }
                Text(impact, style = MaterialTheme.typography.bodyMedium,
                    color = if (blocked != null && !(move && d.destination == "" && !stale && options.isNotEmpty())) c.error else c.onSurfaceVariant)
                if (delete) {
                    Spacer(Modifier.height(12.dp))
                    records.take(3).forEach {
                        Text(it.m.title, Modifier.padding(vertical = 3.dp), maxLines = 1, overflow = TextOverflow.Ellipsis,
                            style = MaterialTheme.typography.bodyMedium, color = c.onSurface)
                    }
                    if (count > 3) Text(d.t("另有 ${count - 3} 条", "And ${count - 3} more"),
                        style = MaterialTheme.typography.labelMedium, color = c.onSurfaceVariant)
                }
                Crossfade(if (move || delete) d.error else null, animationSpec = tween(duration), label = "操作反馈") { issue ->
                    if (issue != null) Text(issue, Modifier.padding(top = 8.dp),
                        style = MaterialTheme.typography.bodySmall, color = c.error)
                }
                Row(Modifier.fillMaxWidth().padding(top = 22.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.End)) {
                    InfinityButton(d.t("取消", "Cancel"), { cancel() }, size = InfinityButtonSize.Compact,
                        enabled = !d.busy, variant = InfinityButtonVariant.Surface)
                    InfinityButton(when (decision) {
                        Decision.Move -> d.t("确认移动", "Move")
                        Decision.Delete -> d.t("删除", "Delete")
                        Decision.Discard -> d.t("放弃", "Discard")
                    }, {
                        if (!d.busy && mode == decision && blocked == null && !choosing &&
                            (!move || (d.destination in d.owners && d.destination != e?.m?.ownerSessionId)) &&
                            (decision == Decision.Discard || records.map { it.m } == d.chosen.map { it.m })) {
                            when (decision) {
                                Decision.Move -> d.applyMove()
                                Decision.Delete -> d.confirmRemoval()
                                Decision.Discard -> d.abandon()
                            }
                        }
                    }, enabled = !d.busy && mode == decision && blocked == null && !choosing,
                        variant = if (move) InfinityButtonVariant.Primary else InfinityButtonVariant.Destructive,
                        size = InfinityButtonSize.Compact)
                }
            }
        }
    }
}
