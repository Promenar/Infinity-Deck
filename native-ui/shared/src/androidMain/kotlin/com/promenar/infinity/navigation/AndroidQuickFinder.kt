package com.promenar.infinity.navigation

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.key.*
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import androidx.navigation.compose.currentBackStackEntryAsState
import com.promenar.infinity.InfinityApplication
import com.promenar.infinity.data.local.db.THEATER_SENTINEL_AGENT_ID
import com.promenar.infinity.data.local.db.THEATER_SESSION_MODE
import com.promenar.infinity.platform.LocalPlatformCapabilities
import com.promenar.infinity.ui.AppTab
import com.promenar.infinity.ui.MainTabsState
import com.promenar.infinity.ui.chat.inspectorWords
import com.promenar.infinity.ui.common.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn

@Composable
internal fun AndroidQuickFinder(
    app: InfinityApplication,
    nav: NavHostController,
    tabs: MainTabsState,
    startDestination: String,
    content: androidx.navigation.NavGraphBuilder.() -> Unit,
) {
    val finder = remember(nav) { TouchQuickFind() }
    val entry by nav.currentBackStackEntryAsState()
    val route = entry?.destination?.route
    val available = route == NavDestinations.CHAT_HERO ||
        (route == NavDestinations.MAIN_TAB_SCAFFOLD && tabs.selectedTab == AppTab.CHAT)
    val canUseLinux = LocalPlatformCapabilities.current.supportsLocalLinuxRuntime
    val shortcuts = finder.current?.items.orEmpty() + if (finder.chat != null && canUseLinux) {
        listOf(QuickItem("terminal", inspectorWords("终端", "Terminal"), "Linux", QuickKind.Panel,
            "terminal shell 终端", Icons.Rounded.Terminal))
    } else emptyList()
    val activate: (QuickItem) -> Unit = { chosen ->
        finder.visible = false
        when (chosen.kind) {
            QuickKind.Chat -> if (chosen.id != finder.chat?.id) (finder.chat?.open ?: finder.directory)?.invoke(chosen.id)
            QuickKind.Room -> nav.navigate(NavDestinations.theaterRoom(chosen.id)) { launchSingleTop = true }
            QuickKind.Action -> finder.editAgent?.invoke(chosen.id)
                ?: nav.navigate(NavDestinations.agentEdit(chosen.id))
            QuickKind.Panel -> if (chosen.id == "terminal") {
                nav.navigate(NavDestinations.linuxTerminal(sessionId = finder.chat?.id))
            } else finder.current?.open?.invoke(chosen.id)
        }
    }
    LaunchedEffect(available) {
        if (!available) finder.visible = false
    }
    val rootFocus = remember { FocusRequester() }
    var hasFocus by remember { mutableStateOf(false) }
    LaunchedEffect(available, finder.visible) {
        if (available && !finder.visible && !hasFocus) rootFocus.requestFocus()
    }
    CompositionLocalProvider(LocalTouchQuickFind provides finder) {
        Box(Modifier.fillMaxSize().onPreviewKeyEvent { available && finder.onKey(it, shortcuts, activate) }
            .focusRequester(rootFocus).onFocusChanged { hasFocus = it.hasFocus }.focusable(enabled = available)) {
            InfinityPageNavHost(navController = nav, startDestination = startDestination, builder = content)
        }
    }
    if (available && finder.visible) {
        QuickFinderSheet(app, shortcuts, activate) { finder.visible = false }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun QuickFinderSheet(
    app: InfinityApplication,
    panels: List<QuickItem>,
    activate: (QuickItem) -> Unit,
    close: () -> Unit,
) {
    val agent = inspectorWords("助手", "Agent")
    val room = inspectorWords("剧场", "Theater")
    val untitled = inspectorWords("未命名会话", "Untitled chat")
    val flow = remember(app, agent, room, untitled) {
        combine(app.database.sessionDao().observeAll(), app.database.agentDao().observeAll(),
            app.database.storyRoomDao().observeTheaterSessions()) { sessions, agents, rooms ->
            val names = agents.associate { it.id to it.name }
            val chats = sessions.asSequence().filter {
                it.agentId != "__system__" && it.agentId != THEATER_SENTINEL_AGENT_ID && it.sessionMode != THEATER_SESSION_MODE
            }.sortedWith(compareByDescending<com.promenar.infinity.data.local.db.entity.SessionEntity> { it.isPinned }
                .thenByDescending { it.updatedAt }).map {
                QuickItem(it.id, it.title.ifBlank { untitled }, names[it.agentId].orEmpty().ifBlank { agent },
                    QuickKind.Chat, it.lastMessage.orEmpty(), Icons.Rounded.ChatBubbleOutline)
            }.toList()
            val cast = agents.filter { it.id != "__system__" && it.id != THEATER_SENTINEL_AGENT_ID }.map {
                QuickItem(it.id, it.name.ifBlank { agent }, agent, QuickKind.Action, icon = Icons.Rounded.Person)
            }
            val theater = rooms.map { QuickItem(it.id, it.title.ifBlank { room }, room, QuickKind.Room,
                icon = Icons.Rounded.Movie) }
            chats + theater + cast
        }.flowOn(Dispatchers.Default)
    }
    val catalog by flow.collectAsState(initial = emptyList())
    var query by remember { mutableStateOf("") }
    val results = remember(panels, catalog, query) {
        searchCommands(panels + catalog, query).let { matches ->
            if (query.isNotBlank()) matches else matches.filterNot { it.kind == QuickKind.Action } +
                matches.filter { it.kind == QuickKind.Action }.take(3)
        }
    }
    var cursor by remember(query) { mutableStateOf<String?>(null) }
    fun QuickItem.key() = "${kind.name}:$id"
    val index = if (results.isEmpty()) -1 else results.indexOfFirst { it.key() == cursor }.coerceAtLeast(0)
    val list = rememberLazyListState()
    val field = remember { FocusRequester() }
    val pick = { results.getOrNull(index)?.let(activate); Unit }
    InfinityModalSheet(onDismissRequest = close, height = InfinitySheetHeight.Content,
        centeredMaxWidth = 460.dp, contentDragsSheet = false) {
        LaunchedEffect(Unit) { field.requestFocus() }
        LaunchedEffect(query, index) {
            if (index >= 0) {
                val info = list.layoutInfo
                if (query.isBlank() && index == 0 || info.visibleItemsInfo.none {
                    it.index == index && it.offset >= info.viewportStartOffset && it.offset + it.size <= info.viewportEndOffset
                }) list.scrollToItem(index)
            }
        }
        Column(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp)
                .onPreviewKeyEvent { e ->
                    if (e.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                    when (e.key) {
                        Key.DirectionDown, Key.DirectionUp, Key.Tab -> {
                            val previous = e.key == Key.DirectionUp || (e.key == Key.Tab && e.isShiftPressed)
                            cursor = results.getOrNull(nextCommandIndex(index, if (previous) -1 else 1, results.size))?.key()
                        }
                        Key.Enter, Key.NumPadEnter -> pick()
                        Key.Escape -> close()
                        else -> return@onPreviewKeyEvent false
                    }
                    true
                },
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(inspectorWords("快速查找", "Quick find"), Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                InfinityIconButton(icon = Icons.Rounded.Close, contentDescription = inspectorWords("关闭", "Close"), onClick = close)
            }
            InfinitySearchBar(query, { query = it }, Modifier.fillMaxWidth(), onSearch = pick, onEscape = close,
                placeholder = inspectorWords("会话、助手、剧场或面板", "Chats, agents, rooms or panels"),
                fieldModifier = Modifier.focusRequester(field).testTag(com.promenar.infinity.ui.testing.UiTags.HUB_SEARCH))
            LazyColumn(Modifier.fillMaxWidth().heightIn(max = 420.dp).testTag("quick_results"), state = list,
                contentPadding = PaddingValues(vertical = 8.dp)) {
                if (results.isEmpty()) item { Text(inspectorWords("没有匹配项", "No matches"), Modifier.padding(16.dp)) }
                itemsIndexed(results, key = { _, item -> item.key() }) { position, item ->
                    val scheme = MaterialTheme.colorScheme
                    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
                        .background(if (position == index) scheme.primary.copy(alpha = .12f) else androidx.compose.ui.graphics.Color.Transparent)
                        .clickable(role = Role.Button) { activate(item) }.heightIn(min = 60.dp)
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Icon(item.icon ?: Icons.Rounded.Search, null, tint = scheme.primary)
                        Column(Modifier.weight(1f)) {
                            Text(item.title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(item.hint, style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant,
                                maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        Icon(Icons.Rounded.ChevronRight, null, tint = scheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}
