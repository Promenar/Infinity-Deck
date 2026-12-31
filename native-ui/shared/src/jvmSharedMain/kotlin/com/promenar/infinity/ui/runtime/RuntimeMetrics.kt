package com.promenar.infinity.ui.runtime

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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.promenar.infinity.ui.common.*
import com.promenar.infinity.ui.theme.InfinityMonospace
import com.promenar.infinity.ui.theme.infinityDomainColors

@Composable
internal fun RuntimeHeader(
    channel: RuntimeChannel?,
    channels: List<RuntimeChannel>,
    state: RuntimePanelState,
    motion: Boolean,
) {
    val enter = if (motion) 230 else 0
    val exit = if (motion) 200 else 0
    AnimatedVisibility(
        visible = !state.collapsed && channel != null,
        enter = expandVertically(tween(enter)) + fadeIn(tween(enter)),
        exit = shrinkVertically(tween(exit)) + fadeOut(tween(exit)),
    ) {
        val initial = remember { channel }
        val selected = channel ?: initial ?: return@AnimatedVisibility
        Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
            // 为退场对象保留最后一次读数，单次采样不触发整块淡入淡出。
            Crossfade(selected.meter.id, animationSpec = tween(if (motion) 190 else 0), label = "监测对象") { id ->
                val prior = remember(id) { arrayOf(selected.meter) }
                val meter = if (selected.meter.id == id) selected.meter else prior[0]
                SideEffect { prior[0] = meter }
                RuntimeTide(meter, motion)
            }
            ChannelSelector(channels, selected, state, motion)
            Spacer(Modifier.height(13.dp))
        }
    }
}

@Composable
private fun ChannelSelector(
    channels: List<RuntimeChannel>,
    channel: RuntimeChannel,
    state: RuntimePanelState,
    motion: Boolean,
) {
    val colors = MaterialTheme.colorScheme
    val ink = if (channel.meter.warning) MaterialTheme.infinityDomainColors.warning else colors.primary
    val shape = RoundedCornerShape(11.dp)
    val tint by animateColorAsState(ink, tween(if (motion) 200 else 0), label = "资源状态")
    var menu by remember { mutableStateOf(false) }
    val inspect: () -> Unit = {
        state.selection = channel.meter.id
        state.page = RuntimePage.Details
    }
    val launch: () -> Unit = {
        when {
            channels.size < 2 -> inspect()
            channels.size <= 7 -> menu = true
            else -> state.page = RuntimePage.Channels
        }
    }
    val interaction = remember { MutableInteractionSource() }
    Row(
        Modifier.fillMaxWidth().padding(top = 6.dp).heightIn(min = 50.dp).clip(shape)
            .background(colors.surfaceContainerHigh.copy(alpha = .52f))
            .padding(horizontal = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            Modifier.weight(1f).clip(shape).infinityMenuHost(menu)
                .clickable(interaction, LocalIndication.current, role = Role.Button,
                    onClickLabel = if (channels.size > 1) "切换监测对象" else "查看指标", onClick = launch)
                .padding(start = 6.dp, top = 7.dp, bottom = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Rounded.GraphicEq, null, Modifier.size(19.dp), tint)
            Spacer(Modifier.width(8.dp))
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(channel.section, Modifier.weight(1f, fill = false), fontSize = 13.sp, lineHeight = 17.sp,
                        color = colors.onSurface, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    if (channels.size > 1) {
                        Spacer(Modifier.width(8.dp))
                        Text("${channels.indexOfFirst { it.meter.id == channel.meter.id } + 1}/${channels.size}",
                            fontFamily = InfinityMonospace, color = tint, fontSize = 11.sp, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                        Icon(if (channels.size > 7) Icons.Rounded.ChevronRight else Icons.Rounded.ExpandMore,
                            "切换监测对象", Modifier.size(17.dp), tint)
                    }
                }
                Text(channel.summary, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    fontSize = 12.sp, lineHeight = 17.sp, color = colors.onSurfaceVariant)
            }
            InfinityDropdownMenu(menu, { menu = false }, minWidth = 216.dp) {
                channels.take(7).forEach { option ->
                    InfinityMenuItem(
                        text = {
                            val same = channels.count { it.section == option.section } > 1
                            InfinityMetaLine(listOf(option.section, if (same) option.meter.title else option.meter.state), maxLines = 2)
                        },
                        selected = option.meter.id == channel.meter.id,
                        onClick = { state.selection = option.meter.id; menu = false },
                    )
                }
            }
        }
        VerticalDivider(Modifier.height(22.dp), color = colors.outlineVariant)
        InfinityIconButton(Icons.Rounded.ChevronRight, "查看监测详情", inspect, size = InfinityIconButtonSize.Compact)
    }
}

@Composable
internal fun ChannelPicker(channels: List<RuntimeChannel>, state: RuntimePanelState) {
    val colors = MaterialTheme.colorScheme
    var query by remember { mutableStateOf("") }
    val shown = remember(channels, query) {
        if (query.isBlank()) channels else channels.filter {
            listOf(it.section, it.summary, it.meter.title).any { text -> text.contains(query.trim(), ignoreCase = true) }
        }
    }
    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        InfinitySearchBar(query, { query = it }, placeholder = "搜索监测对象")
        LazyColumn(
            Modifier.fillMaxSize(), contentPadding = PaddingValues(vertical = 8.dp),
        ) {
            if (shown.isEmpty()) item {
                Text("未找到监测对象", Modifier.padding(12.dp), color = colors.onSurfaceVariant, fontSize = 14.sp)
            }
            items(shown, key = { it.meter.id }) { item ->
                val active = item.meter.id == (state.selection ?: channels.firstOrNull()?.meter?.id)
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
                        .background(if (active) colors.primary.copy(alpha = .08f) else androidx.compose.ui.graphics.Color.Transparent)
                        .clickable(role = Role.Button) {
                            state.selection = item.meter.id
                            state.page = RuntimePage.Activities
                        }.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        InfinityMetaLine(listOf(item.section, item.meter.title), color = colors.onSurface,
                            maxLines = 2, style = LocalTextStyle.current.copy(fontSize = 14.sp, fontWeight = FontWeight.SemiBold))
                        Text(item.summary, fontSize = 12.sp, color = colors.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    }
                    if (active) Icon(Icons.Rounded.Check, "已选择", Modifier.size(18.dp), tint = colors.primary)
                }
            }
        }
    }
}

@Composable
private fun Readout(channel: RuntimeChannel) {
    val colors = MaterialTheme.colorScheme
    channel.fields.forEachIndexed { i, (label, value) ->
        if (i != 0) HorizontalDivider(color = colors.outlineVariant.copy(alpha = .48f), thickness = .65.dp)
        Row(
            Modifier.fillMaxWidth().heightIn(min = 39.dp).padding(vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(label, color = colors.onSurfaceVariant, fontSize = 13.sp)
            Spacer(Modifier.width(12.dp))
            Box(Modifier.weight(1f), contentAlignment = Alignment.CenterEnd) {
                Text(value, color = colors.onSurface, fontSize = 13.sp, fontWeight = FontWeight.Medium)
            }
        }
    }
    if (channel.source.isNotBlank()) {
        Spacer(Modifier.height(10.dp))
        Text("数据来源", fontWeight = FontWeight.SemiBold, color = colors.primary, fontSize = 13.sp)
        Text(channel.source, Modifier.padding(vertical = 8.dp), color = colors.onSurfaceVariant, fontSize = 13.sp, lineHeight = 19.sp)
    }
}

@Composable
internal fun RuntimeDetails(
    channel: RuntimeChannel,
    data: RuntimeContent,
    state: RuntimePanelState,
    motion: Boolean,
) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(start = 19.dp, end = 19.dp, bottom = 16.dp)) {
        RuntimeTide(channel.meter, motion)
        Spacer(Modifier.height(8.dp))
        Readout(channel)
        val id = channel.jobId
        val isCurrent = id != null && data.jobs.any { it.id == id }
        val inHistory = id != null && !isCurrent && data.history.any { it.id == id }
        InfinityPillRow(Modifier.fillMaxWidth(), spacing = 8.dp) {
            if (channel.canUnload) {
                InfinityButton("卸载闲置模型", { data.actions.unload(channel.meter.id) },
                    size = InfinityButtonSize.Compact, variant = InfinityButtonVariant.Surface)
            }
            if (id != null && (isCurrent || inHistory)) {
                InfinityButton("查看活动", {
                    state.collapsed = true
                    state.filter = if (isCurrent) 0 else 3
                    state.focus = id
                    state.page = RuntimePage.Activities
                }, size = InfinityButtonSize.Compact)
            }
        }
    }
}

@Composable
internal fun ProcessReadout(process: RuntimeChannel?, state: RuntimePanelState, motion: Boolean) {
    val colors = MaterialTheme.colorScheme
    val last = remember { arrayOf(process) }
    if (process != null) SideEffect { last[0] = process }
    val channel = state.frozen ?: process ?: last[0]
    val frozen = state.frozen != null
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 19.dp)) {
        Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(when {
                frozen -> "已暂停采样"
                process != null -> "实时采样"
                else -> "等待采样"
            }, color = colors.primary, fontWeight = FontWeight.Medium, fontSize = 14.sp)
            Spacer(Modifier.weight(1f))
            InfinityButton(if (frozen) "继续" else "暂停", {
                state.frozen = if (frozen) null else channel
            }, enabled = channel != null, size = InfinityButtonSize.Compact, variant = InfinityButtonVariant.Surface)
        }
        if (channel != null) {
            RuntimeTide(channel.meter, motion, probe = true)
            Readout(channel)
        }
        Spacer(Modifier.height(16.dp))
    }
}
