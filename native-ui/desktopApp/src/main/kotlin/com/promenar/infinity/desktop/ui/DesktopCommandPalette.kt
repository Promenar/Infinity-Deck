package com.promenar.infinity.desktop.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.*
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.onPointerEvent
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.intl.Locale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.promenar.infinity.desktop.DesktopAppGraph
import com.promenar.infinity.desktop.shell.DesktopCommandPaletteSnapshot
import com.promenar.infinity.desktop.shell.rememberDesktopCommandPaletteSnapshot
import com.promenar.infinity.ui.theme.InfinityMotion
import com.promenar.infinity.resources.Res
import com.promenar.infinity.resources.desktop_theater
import com.promenar.infinity.resources.desktop_menu_new_chat
import com.promenar.infinity.resources.desktop_sync
import com.promenar.infinity.resources.desktop_chat
import com.promenar.infinity.resources.desktop_library
import com.promenar.infinity.resources.desktop_settings
import com.promenar.infinity.resources.desktop_recording
import com.promenar.infinity.resources.common_search_no_results
import com.promenar.infinity.ui.chat.DesktopPanelShortcut
import com.promenar.infinity.ui.common.BackdropSource
import com.promenar.infinity.ui.common.FrostedChromeBackdropLayer
import com.promenar.infinity.ui.common.FrostedChromeMaterial
import com.promenar.infinity.ui.common.QuickItem
import com.promenar.infinity.ui.common.QuickKind
import com.promenar.infinity.ui.common.infinityPointerHand
import com.promenar.infinity.ui.common.InfinityVerticalScrollbar
import com.promenar.infinity.ui.common.nextCommandIndex
import com.promenar.infinity.ui.common.searchCommands
import com.promenar.infinity.ui.common.selectedCommandIndex
import com.promenar.infinity.ui.theme.LocalDesktopReduceMotion
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource

/** 桌面端快速查找命令面板动效参数（顶部居中锚定，稳帧 1 帧后起播，杜绝首帧吞帧）。 */
internal object DesktopCommandPaletteMotion {
    const val ScrimEnterMillis = 190
    const val ScrimExitMillis = 130
    const val CardFadeEnterMillis = 180
    const val CardEnterMillis = 220
    const val CardExitMillis = 130
    const val EnterInitialScale = 0.94f
    const val ExitTargetScale = 0.965f
    const val EnterOffsetYDp = -16f
    const val ExitOffsetYDp = -8f
}

/**
 * 带丝滑进出场动画的命令面板宿主：
 * - 数据快照由外层保活传入，打开瞬间零 Room 冷查阻塞；
 * - 首次挂载透明稳帧 1 帧完成测量与毛玻璃挂接，再以顶部居中锚定（scale 0.94→1.0 + Y -16dp→0）丝滑展开；
 * - 关闭播完 130ms 轻收退场后再卸载；系统启用「减少动态效果」时瞬切零延迟。
 */
@Composable
internal fun DesktopCommandPaletteHost(
    open: Boolean,
    graph: DesktopAppGraph,
    snapshot: DesktopCommandPaletteSnapshot,
    session: String?,
    panels: List<DesktopPanelShortcut>,
    onOpenPanel: (String) -> Unit,
    glass: FrostedChromeMaterial,
    backdrop: BackdropSource?,
    onMountedChange: (Boolean) -> Unit,
    onDismiss: () -> Unit,
    onSelectWorkspace: (DesktopWorkspace) -> Unit,
    onCreateNewChat: () -> Unit,
    onSelectChatSession: (String) -> Unit,
    onSelectTheaterRoom: (String) -> Unit,
    onToggleDark: () -> Unit,
) {
    val reduced = LocalDesktopReduceMotion.current
    var mounted by remember { mutableStateOf(open) }
    val scrimAlpha = remember { Animatable(if (open) 1f else 0f) }
    val cardAlpha = remember { Animatable(if (open) 1f else 0f) }
    val cardScale = remember { Animatable(if (open) 1f else DesktopCommandPaletteMotion.EnterInitialScale) }
    val cardOffsetYDp = remember { Animatable(if (open) 0f else DesktopCommandPaletteMotion.EnterOffsetYDp) }

    LaunchedEffect(open, reduced) {
        if (open) {
            val fresh = !mounted
            mounted = true
            onMountedChange(true)
            if (reduced) {
                scrimAlpha.snapTo(1f)
                cardAlpha.snapTo(1f)
                cardScale.snapTo(1f)
                cardOffsetYDp.snapTo(0f)
            } else {
                if (fresh) {
                    scrimAlpha.snapTo(0f)
                    cardAlpha.snapTo(0f)
                    cardScale.snapTo(DesktopCommandPaletteMotion.EnterInitialScale)
                    cardOffsetYDp.snapTo(DesktopCommandPaletteMotion.EnterOffsetYDp)
                    // 稳住 1 帧让毛玻璃与内容树完成首次布局，再全帧率播完弹性入场。
                    withFrameNanos {}
                }
                coroutineScope {
                    launch {
                        scrimAlpha.animateTo(
                            1f,
                            tween(DesktopCommandPaletteMotion.ScrimEnterMillis, easing = LinearOutSlowInEasing),
                        )
                    }
                    launch {
                        cardAlpha.animateTo(
                            1f,
                            tween(DesktopCommandPaletteMotion.CardFadeEnterMillis, easing = LinearOutSlowInEasing),
                        )
                    }
                    launch {
                        cardScale.animateTo(
                            1f,
                            tween(DesktopCommandPaletteMotion.CardEnterMillis, easing = InfinityMotion.EmphasizedDecelerate),
                        )
                    }
                    launch {
                        cardOffsetYDp.animateTo(
                            0f,
                            tween(DesktopCommandPaletteMotion.CardEnterMillis, easing = InfinityMotion.EmphasizedDecelerate),
                        )
                    }
                }
            }
        } else if (mounted) {
            if (!reduced) {
                coroutineScope {
                    launch {
                        scrimAlpha.animateTo(
                            0f,
                            tween(DesktopCommandPaletteMotion.ScrimExitMillis, easing = FastOutLinearInEasing),
                        )
                    }
                    launch {
                        cardAlpha.animateTo(
                            0f,
                            tween(DesktopCommandPaletteMotion.CardExitMillis, easing = FastOutLinearInEasing),
                        )
                    }
                    launch {
                        cardScale.animateTo(
                            DesktopCommandPaletteMotion.ExitTargetScale,
                            tween(DesktopCommandPaletteMotion.CardExitMillis, easing = FastOutLinearInEasing),
                        )
                    }
                    launch {
                        cardOffsetYDp.animateTo(
                            DesktopCommandPaletteMotion.ExitOffsetYDp,
                            tween(DesktopCommandPaletteMotion.CardExitMillis, easing = FastOutLinearInEasing),
                        )
                    }
                }
            }
            mounted = false
            onMountedChange(false)
        }
    }

    if (!open && !mounted) return

    val density = LocalDensity.current.density
    DesktopCommandPaletteOverlay(
        graph = graph,
        snapshot = snapshot,
        active = open,
        session = session,
        panels = panels,
        onOpenPanel = onOpenPanel,
        glass = glass,
        backdrop = backdrop,
        scrimAlpha = scrimAlpha.value,
        modifier = Modifier.graphicsLayer {
            alpha = cardAlpha.value
            scaleX = cardScale.value
            scaleY = cardScale.value
            translationY = cardOffsetYDp.value * density
            transformOrigin = TransformOrigin(0.5f, 0f)
        },
        onDismiss = onDismiss,
        onSelectWorkspace = onSelectWorkspace,
        onCreateNewChat = onCreateNewChat,
        onSelectChatSession = onSelectChatSession,
        onSelectTheaterRoom = onSelectTheaterRoom,
        onToggleDark = onToggleDark,
    )
}

@Composable
internal fun DesktopCommandPaletteOverlay(
    graph: DesktopAppGraph,
    active: Boolean,
    session: String?,
    panels: List<DesktopPanelShortcut>,
    onOpenPanel: (String) -> Unit,
    glass: FrostedChromeMaterial,
    backdrop: BackdropSource?,
    onDismiss: () -> Unit,
    onSelectWorkspace: (DesktopWorkspace) -> Unit,
    onCreateNewChat: () -> Unit,
    onSelectChatSession: (String) -> Unit,
    onSelectTheaterRoom: (String) -> Unit,
    onToggleDark: () -> Unit,
    modifier: Modifier = Modifier,
    snapshot: DesktopCommandPaletteSnapshot = rememberDesktopCommandPaletteSnapshot(graph),
    scrimAlpha: Float = 1f,
) {
    val cn = Locale.current.language == "zh"
    val roomsLabel = stringResource(Res.string.desktop_theater)
    val panelLabel = if (cn) "当前会话" else "Current chat"
    val newChat = stringResource(Res.string.desktop_menu_new_chat)
    val sync = stringResource(Res.string.desktop_sync)
    val theme = if (cn) "切换外观模式（跟随系统 / 浅色 / 深色）" else "Cycle appearance (System / Light / Dark)"
    val workspaces = listOf(
        Triple(DesktopWorkspace.CHAT, stringResource(Res.string.desktop_chat), Icons.Rounded.ChatBubbleOutline),
        Triple(DesktopWorkspace.THEATER, roomsLabel, Icons.Rounded.TheaterComedy),
        Triple(DesktopWorkspace.LIBRARY, stringResource(Res.string.desktop_library), Icons.Rounded.FolderOpen),
        Triple(DesktopWorkspace.RECORDING, stringResource(Res.string.desktop_recording), Icons.Rounded.MicNone),
        Triple(DesktopWorkspace.SETTINGS, stringResource(Res.string.desktop_settings), Icons.Rounded.Settings),
        Triple(DesktopWorkspace.SYNC, sync, Icons.Rounded.Sync),
    )
    val all = remember(snapshot, panels, panelLabel, roomsLabel, newChat, theme, workspaces) {
        buildList {
            for (item in snapshot.sessions) {
                add(QuickItem("chat:${item.id}", item.title, item.agentName, QuickKind.Chat, "会话 chat"))
            }
            for (panel in panels) {
                add(QuickItem("panel:${panel.id}", panel.title, panelLabel, QuickKind.Panel, panel.alias, panel.icon))
            }
            for (room in snapshot.theaterRooms) {
                add(QuickItem("room:${room.id}", room.title, roomsLabel, QuickKind.Room, "剧场 theater"))
            }
            add(QuickItem("new", newChat, "⌘N", QuickKind.Action, "新建对话 new chat", Icons.Rounded.Add))
            for ((workspace, label, icon) in workspaces) {
                add(QuickItem("workspace:${workspace.name}", label, workspace.shortcut, QuickKind.Action,
                    "${workspace.name} ${workspace.label}", icon))
            }
            add(
                QuickItem(
                    "theme",
                    theme,
                    "⌘⇧D",
                    QuickKind.Action,
                    "外观 主题 跟随系统 深色 浅色 theme dark light system",
                    Icons.Rounded.BrightnessAuto,
                ),
            )
        }
    }
    val scheme = MaterialTheme.colorScheme
    val requester = remember { FocusRequester() }
    var query by remember { mutableStateOf(TextFieldValue()) }
    var picked by remember { mutableStateOf<String?>(null) }
    val matches = remember(all, query.text) { searchCommands(all, query.text) }
    val current = selectedCommandIndex(matches, picked)
    val list = rememberLazyListState()
    val reduced = LocalDesktopReduceMotion.current
    fun open(item: QuickItem) {
        if (!active) return
        val key = item.id.substringAfter(':')
        when (item.kind) {
            QuickKind.Chat -> onSelectChatSession(key)
            QuickKind.Room -> onSelectTheaterRoom(key)
            QuickKind.Panel -> onOpenPanel(key)
            QuickKind.Action -> when (item.id) {
                "new" -> onCreateNewChat()
                "theme" -> onToggleDark()
                else -> onSelectWorkspace(DesktopWorkspace.valueOf(key))
            }
        }
    }

    LaunchedEffect(active) {
        if (active) {
            query = TextFieldValue()
            picked = null
        }
    }
    LaunchedEffect(current, query.text, matches.firstOrNull()?.id) {
        if (current < 0) return@LaunchedEffect
        val layout = list.layoutInfo
        val row = layout.visibleItemsInfo.firstOrNull { it.index == current }
        when {
            current == 0 || row == null -> list.requestScrollToItem(current)
            row.offset < layout.viewportStartOffset -> list.scrollToItem(current)
            row.offset + row.size > layout.viewportEndOffset ->
                list.scrollToItem(current, (row.size - layout.viewportEndOffset).coerceAtMost(0))
        }
    }

    BoxWithConstraints(
        modifier = Modifier.fillMaxSize().background(scheme.scrim.copy(alpha = .44f * scrimAlpha.coerceIn(0f, 1f)))
            .clickable(interactionSource = null, indication = null, enabled = active, onClick = onDismiss)
            .onPreviewKeyEvent { event ->
                if (!active || event.type != KeyEventType.KeyDown || query.composition != null) return@onPreviewKeyEvent false
                when (event.key) {
                    Key.Tab, Key.DirectionDown, Key.DirectionUp -> {
                        val previous = event.key == Key.DirectionUp || (event.key == Key.Tab && event.isShiftPressed)
                        val index = nextCommandIndex(current, if (previous) -1 else 1, matches.size)
                        picked = matches.getOrNull(index)?.id
                        true
                    }
                    Key.Enter, Key.NumPadEnter -> {
                        matches.getOrNull(current)?.let { open(it) }
                        true
                    }
                    Key.Escape -> {
                        onDismiss()
                        true
                    }
                    else -> false
                }
            }.testTag("desktop_commands"),
        contentAlignment = Alignment.TopCenter,
    ) {
        val top = (maxHeight * .115f).coerceIn(12.dp, 100.dp)
        val shape = RoundedCornerShape(21.dp)
        Box(
            modifier.padding(top = top, start = 16.dp, end = 16.dp, bottom = 14.dp)
                .widthIn(max = 564.dp).fillMaxWidth().heightIn(max = 520.dp)
                .clip(shape).pointerInput(Unit) { detectTapGestures(onTap = { requester.requestFocus() }) }
                .border(1.dp, scheme.outlineVariant.copy(alpha = .72f), shape),
        ) {
            FrostedChromeBackdropLayer(source = backdrop, material = glass, modifier = Modifier.matchParentSize(), cornerRadius = 21.dp)
            Column(Modifier.fillMaxWidth().padding(horizontal = 8.dp)) {
                Row(Modifier.fillMaxWidth().height(58.dp).padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Icon(Icons.Rounded.Search, null, Modifier.size(20.dp), scheme.primary)
                    // 等宽度约束下的输入框完成组合再取焦点，保证打开后可直接键入。
                    LaunchedEffect(active) { if (active) requester.requestFocus() }
                    BasicTextField(
                        value = query,
                        onValueChange = {
                            if (it.text != query.text) picked = null
                            query = it
                        },
                        textStyle = MaterialTheme.typography.bodyLarge.copy(color = scheme.onSurface),
                        singleLine = true,
                        cursorBrush = SolidColor(scheme.primary),
                        modifier = Modifier.weight(1f).focusRequester(requester).testTag("desktop_command_input"),
                        decorationBox = { field ->
                            Box(contentAlignment = Alignment.CenterStart) {
                                if (query.text.isEmpty()) Text(
                                    if (cn) "查找会话、房间、面板或命令" else "Find chats, rooms, panels or commands",
                                    color = scheme.onSurfaceVariant, fontSize = 15.sp,
                                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                                )
                                field()
                            }
                        },
                    )
                    val close = if (cn) "关闭快速查找" else "Close quick open"
                    Box(Modifier.size(32.dp).clip(RoundedCornerShape(10.dp))
                        .background(scheme.onSurface.copy(alpha = .06f)).infinityPointerHand()
                        .clickable(enabled = active, role = Role.Button, onClickLabel = close, onClick = onDismiss),
                        contentAlignment = Alignment.Center) {
                        Icon(Icons.Rounded.Close, close, Modifier.size(16.dp), scheme.onSurfaceVariant)
                    }
                }
                DesktopHairline()
                Box(
                    Modifier.fillMaxWidth().weight(1f, fill = false)
                        .animateContentSize(animationSpec = if (reduced) snap() else tween(125)),
                ) {
                    if (matches.isEmpty()) {
                        Box(Modifier.fillMaxWidth().height(112.dp), contentAlignment = Alignment.Center) {
                            Text(stringResource(Res.string.common_search_no_results), color = scheme.onSurfaceVariant)
                        }
                    } else {
                        LazyColumn(Modifier.fillMaxWidth(), state = list, contentPadding = PaddingValues(vertical = 6.dp)) {
                            itemsIndexed(matches, key = { _, item -> item.id }) { index, item ->
                                val group = if (index > 0 && (matches[index - 1].kind == item.kind || query.text.isNotBlank())) null
                                else if (query.text.isNotBlank()) {
                                    if (cn) "搜索结果  ${matches.size}" else "Results  ${matches.size}"
                                } else when (item.kind) {
                                    QuickKind.Chat -> if (cn) "最近会话" else "Recent chats"
                                    QuickKind.Room -> if (cn) "剧场房间" else "Theater rooms"
                                    QuickKind.Panel -> if (cn) "当前会话的面板" else "Chat panels"
                                    QuickKind.Action -> if (cn) "工作区与命令" else "Workspaces and commands"
                                }
                                if (group != null) Text(group, color = scheme.onSurfaceVariant,
                                    modifier = Modifier.padding(start = 13.dp, top = 9.dp, bottom = 4.dp),
                                    fontSize = 12.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                QuickResult(
                                    item = item, showHint = query.text.isNotBlank() || item.kind != QuickKind.Panel,
                                    highlighted = index == current, isCurrent = item.id == "chat:$session",
                                    enabled = active, hover = { picked = item.id }, choose = { open(item) },
                                )
                            }
                        }
                        InfinityVerticalScrollbar(list)
                    }
                }
                DesktopHairline()
                Row(Modifier.fillMaxWidth().height(38.dp).padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(15.dp)) {
                    listOf(if (cn) "↑ ↓  选择" else "↑ ↓  Navigate", if (cn) "↵  打开" else "↵  Open",
                        if (cn) "Esc  关闭" else "Esc  Close").forEach {
                        Text(it, color = scheme.onSurfaceVariant, fontSize = 11.sp, maxLines = 1, softWrap = false)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalComposeUiApi::class)
@Composable
private fun QuickResult(
    item: QuickItem,
    showHint: Boolean,
    highlighted: Boolean,
    isCurrent: Boolean,
    enabled: Boolean,
    hover: () -> Unit,
    choose: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val bg by animateColorAsState(
        if (highlighted) scheme.primary.copy(alpha = .165f) else Color.Transparent,
        animationSpec = if (LocalDesktopReduceMotion.current) snap() else tween(90),
        label = "quick_open_result",
    )
    val tint = if (highlighted || isCurrent) scheme.primary else scheme.onSurfaceVariant
    Row(
        Modifier.fillMaxWidth().height(39.dp).clip(RoundedCornerShape(11.dp)).background(bg)
            .infinityPointerHand().onPointerEvent(PointerEventType.Move) { if (enabled) hover() }
            .clickable(enabled = enabled, role = Role.Button, onClick = choose)
            .semantics { selected = highlighted }
            .testTag("quick_result_${item.id}").padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        val icon = item.icon ?: if (item.kind == QuickKind.Chat) Icons.Rounded.ChatBubbleOutline else Icons.Rounded.TheaterComedy
        Icon(icon, null, Modifier.size(17.dp), tint)
        Text(item.title, Modifier.weight(1f), color = scheme.onSurface, fontSize = 14.sp,
            maxLines = 1, overflow = TextOverflow.Ellipsis)
        if (isCurrent) Icon(Icons.Rounded.Check, null, Modifier.size(14.dp), scheme.primary)
        if (showHint && item.hint.isNotBlank()) Text(item.hint,
            modifier = Modifier.widthIn(max = 128.dp), color = tint,
            fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}
