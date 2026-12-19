package com.promenar.infinity.navigation

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material.icons.rounded.TheaterComedy
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.backhandler.BackHandler
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import androidx.navigation.compose.currentBackStackEntryAsState
import com.promenar.infinity.InfinityApplication
import com.promenar.infinity.data.local.db.THEATER_SENTINEL_AGENT_ID
import com.promenar.infinity.data.local.db.THEATER_SESSION_MODE
import com.promenar.infinity.platform.LocalPlatformCapabilities
import com.promenar.infinity.ui.MainTabsState
import com.promenar.infinity.ui.chat.inspectorWords
import com.promenar.infinity.ui.common.InfinityIconButton
import com.promenar.infinity.ui.common.InfinityIconButtonSize
import com.promenar.infinity.ui.common.InfinityIconButtonVariant
import com.promenar.infinity.ui.common.InfinitySearchBar
import com.promenar.infinity.ui.common.LocalTouchQuickFind
import com.promenar.infinity.ui.common.QuickItem
import com.promenar.infinity.ui.common.QuickKind
import com.promenar.infinity.ui.common.TouchQuickFind
import com.promenar.infinity.ui.common.network.rememberAnimationsEnabled
import com.promenar.infinity.ui.common.nextCommandIndex
import com.promenar.infinity.ui.common.searchCommands
import com.promenar.infinity.ui.theme.InfinityMotion
import com.promenar.infinity.ui.theme.InfinityObsidianDialogContainer
import com.promenar.infinity.ui.theme.InfinityObsidianSolidContainer
import com.promenar.infinity.ui.theme.InfinityPureBlack
import com.promenar.infinity.ui.theme.InfinityPureWhite
import com.promenar.infinity.ui.theme.InfinitySpacing
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn

@Composable
internal fun AndroidQuickFinder(
    app: InfinityApplication,
    nav: NavHostController,
    @Suppress("UNUSED_PARAMETER") tabs: MainTabsState,
    startDestination: String,
    content: androidx.navigation.NavGraphBuilder.() -> Unit,
) {
    val finder = remember(nav) { TouchQuickFind() }
    val entry by nav.currentBackStackEntryAsState()
    val route = entry?.destination?.route
    // 全局快速查找覆盖所有主工作区（对话/剧场/资料/设置）与会话详情页，供宽屏顶栏入口及外接键盘 Ctrl+K 触发。
    val available = route == NavDestinations.CHAT_HERO || route == NavDestinations.MAIN_TAB_SCAFFOLD
    val canUseLinux = LocalPlatformCapabilities.current.supportsLocalLinuxRuntime
    val shortcuts = finder.current?.items.orEmpty() + if (finder.chat != null && canUseLinux) {
        listOf(
            QuickItem(
                "terminal",
                inspectorWords("终端", "Terminal"),
                "Linux",
                QuickKind.Panel,
                "terminal shell 终端",
                Icons.Rounded.Terminal,
            ),
        )
    } else {
        emptyList()
    }
    val activate: (QuickItem) -> Unit = { chosen ->
        finder.visible = false
        when (chosen.kind) {
            QuickKind.Chat -> if (chosen.id != finder.chat?.id) {
                val open = finder.chat?.open ?: finder.directory
                if (open != null) {
                    open(chosen.id)
                } else {
                    nav.navigate(NavDestinations.chatHero(chosen.id)) { launchSingleTop = true }
                }
            }
            QuickKind.Room -> nav.navigate(NavDestinations.theaterRoom(chosen.id)) { launchSingleTop = true }
            QuickKind.Action -> finder.editAgent?.invoke(chosen.id)
                ?: nav.navigate(NavDestinations.agentEdit(chosen.id))
            QuickKind.Panel -> if (chosen.id == "terminal") {
                nav.navigate(NavDestinations.linuxTerminal(sessionId = finder.chat?.id))
            } else {
                finder.current?.open?.invoke(chosen.id)
            }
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
        Box(
            Modifier
                .fillMaxSize()
                .onPreviewKeyEvent { available && finder.onKey(it, shortcuts, activate) }
                .focusRequester(rootFocus)
                .onFocusChanged { hasFocus = it.hasFocus }
                .focusable(enabled = available),
        ) {
            InfinityPageNavHost(navController = nav, startDestination = startDestination, builder = content)
            QuickFinderOverlayHost(
                visible = available && finder.visible,
                app = app,
                panels = shortcuts,
                activate = activate,
                close = { finder.visible = false },
            )
        }
    }
}

/**
 * 全局快速查找顶部浮层：
 * - 宽屏（折叠屏内屏/平板，>= 600dp）：顶部居中黑曜石命令浮窗（对齐桌面端 ⌘K）；
 * - 窄屏（外接键盘 Ctrl+K）：紧贴状态栏的顶部锚定搜索视图，带 imePadding()，彻底摒弃底部上滑面板。
 */
@OptIn(ExperimentalComposeUiApi::class)
@Composable
private fun QuickFinderOverlayHost(
    visible: Boolean,
    app: InfinityApplication,
    panels: List<QuickItem>,
    activate: (QuickItem) -> Unit,
    close: () -> Unit,
) {
    val animationsEnabled = rememberAnimationsEnabled()
    val scrimEnter = if (animationsEnabled) fadeIn(tween(180)) else EnterTransition.None
    val scrimExit = if (animationsEnabled) fadeOut(tween(130)) else ExitTransition.None
    val cardEnter = if (animationsEnabled) {
        fadeIn(tween(200)) +
            slideInVertically(tween(220, easing = InfinityMotion.EmphasizedDecelerate)) { -28 } +
            scaleIn(
                initialScale = 0.96f,
                transformOrigin = TransformOrigin(0.5f, 0f),
                animationSpec = tween(220, easing = InfinityMotion.EmphasizedDecelerate),
            )
    } else {
        EnterTransition.None
    }
    val cardExit = if (animationsEnabled) {
        fadeOut(tween(130)) +
            slideOutVertically(tween(130, easing = InfinityMotion.Standard)) { -16 } +
            scaleOut(
                targetScale = 0.975f,
                transformOrigin = TransformOrigin(0.5f, 0f),
                animationSpec = tween(130, easing = InfinityMotion.Standard),
            )
    } else {
        ExitTransition.None
    }

    AnimatedVisibility(visible = visible, enter = scrimEnter, exit = scrimExit) {
        BackHandler(enabled = visible, onBack = close)
        val agent = inspectorWords("助手", "Agent")
        val room = inspectorWords("剧场", "Theater")
        val untitled = inspectorWords("未命名会话", "Untitled chat")
        val flow = remember(app, agent, room, untitled) {
            combine(
                app.database.sessionDao().observeAll(),
                app.database.agentDao().observeAll(),
                app.database.storyRoomDao().observeTheaterSessions(),
            ) { sessions, agents, rooms ->
                val names = agents.associate { it.id to it.name }
                val chats = sessions.asSequence().filter {
                    it.agentId != "__system__" && it.agentId != THEATER_SENTINEL_AGENT_ID && it.sessionMode != THEATER_SESSION_MODE
                }.sortedWith(
                    compareByDescending<com.promenar.infinity.data.local.db.entity.SessionEntity> { it.isPinned }
                        .thenByDescending { it.updatedAt },
                ).map {
                    QuickItem(
                        it.id,
                        it.title.ifBlank { untitled },
                        names[it.agentId].orEmpty().ifBlank { agent },
                        QuickKind.Chat,
                        it.lastMessage.orEmpty(),
                        Icons.Rounded.ChatBubbleOutline,
                    )
                }.toList()
                val cast = agents.filter { it.id != "__system__" && it.id != THEATER_SENTINEL_AGENT_ID }.map {
                    QuickItem(it.id, it.name.ifBlank { agent }, agent, QuickKind.Action, icon = Icons.Rounded.Person)
                }
                val theater = rooms.map {
                    QuickItem(it.id, it.title.ifBlank { room }, room, QuickKind.Room, icon = Icons.Rounded.TheaterComedy)
                }
                chats + theater + cast
            }.flowOn(Dispatchers.Default)
        }
        val catalog by flow.collectAsState(initial = emptyList())
        var query by remember { mutableStateOf("") }
        val results = remember(panels, catalog, query) {
            searchCommands(panels + catalog, query).let { matches ->
                if (query.isNotBlank()) matches else {
                    matches.filterNot { it.kind == QuickKind.Action } +
                        matches.filter { it.kind == QuickKind.Action }.take(3)
                }
            }
        }
        var cursor by remember(query) { mutableStateOf<String?>(null) }
        fun QuickItem.key() = "${kind.name}:$id"
        val index = if (results.isEmpty()) -1 else results.indexOfFirst { it.key() == cursor }.coerceAtLeast(0)
        val list = rememberLazyListState()
        val field = remember { FocusRequester() }
        val pick = { results.getOrNull(index)?.let(activate); Unit }
        val scheme = MaterialTheme.colorScheme
        val dark = scheme.surface.luminance() < 0.5f

        LaunchedEffect(Unit) { field.requestFocus() }
        LaunchedEffect(query, index) {
            if (index >= 0) {
                val info = list.layoutInfo
                if (query.isBlank() && index == 0 || info.visibleItemsInfo.none {
                    it.index == index && it.offset >= info.viewportStartOffset && it.offset + it.size <= info.viewportEndOffset
                }) {
                    list.scrollToItem(index)
                }
            }
        }

        val keyModifier = Modifier.onPreviewKeyEvent { e ->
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
        }

        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val wide = maxWidth >= 600.dp
            if (wide) {
                // 宽屏折叠屏/平板：轻压暗遮罩 + 顶部居中黑曜石悬浮命令卡
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(InfinityPureBlack.copy(alpha = if (dark) 0.56f else 0.28f))
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = close,
                        ),
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .statusBarsPadding()
                        .imePadding()
                        .padding(top = 48.dp, start = 24.dp, end = 24.dp, bottom = 24.dp),
                    contentAlignment = Alignment.TopCenter,
                ) {
                    val cardColor = if (dark) InfinityObsidianDialogContainer else scheme.surfaceContainerLowest
                    val cardBorder = if (dark) InfinityPureWhite.copy(alpha = 0.14f) else scheme.outlineVariant.copy(alpha = 0.65f)
                    val topGlint = if (dark) InfinityPureWhite.copy(alpha = 0.16f) else Color.Transparent
                    Surface(
                        modifier = Modifier
                            .animateEnterExit(enter = cardEnter, exit = cardExit)
                            .widthIn(max = 540.dp)
                            .fillMaxWidth()
                            .then(keyModifier)
                            .drawWithContent {
                                drawContent()
                                if (topGlint.alpha > 0f) {
                                    drawLine(
                                        color = topGlint,
                                        start = Offset(18.dp.toPx(), 0.5.dp.toPx()),
                                        end = Offset(size.width - 18.dp.toPx(), 0.5.dp.toPx()),
                                        strokeWidth = 0.75.dp.toPx(),
                                    )
                                }
                            },
                        shape = RoundedCornerShape(18.dp),
                        color = cardColor,
                        border = BorderStroke(1.dp, cardBorder),
                        shadowElevation = 20.dp,
                    ) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                InfinitySearchBar(
                                    value = query,
                                    onValueChange = { query = it },
                                    placeholder = inspectorWords("查找会话、剧场、助手或面板", "Search chats, rooms, agents or panels"),
                                    borderless = true,
                                    onSearch = pick,
                                    onEscape = close,
                                    modifier = Modifier.weight(1f),
                                    fieldModifier = Modifier.focusRequester(field).testTag("quick_find_input"),
                                )
                                InfinityIconButton(
                                    icon = Icons.Rounded.Close,
                                    contentDescription = inspectorWords("关闭", "Close"),
                                    onClick = close,
                                    variant = InfinityIconButtonVariant.Ghost,
                                    size = InfinityIconButtonSize.Standard,
                                    tint = scheme.onSurfaceVariant,
                                    modifier = Modifier.size(40.dp),
                                )
                            }
                            HorizontalDivider(
                                thickness = 0.5.dp,
                                color = if (dark) InfinityPureWhite.copy(alpha = 0.08f) else scheme.outlineVariant.copy(alpha = 0.45f),
                            )
                            QuickFinderResultsList(
                                results = results,
                                selectedIndex = index,
                                listState = list,
                                dark = dark,
                                onActivate = activate,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(max = 420.dp)
                                    .testTag("quick_results"),
                            )
                        }
                    }
                }
            } else {
                // 窄屏外接键盘 Ctrl+K：顶部锚定全幅黑曜石搜索视图（零上滑面板、零拖拽把手）
                val panelBg = if (dark) InfinityObsidianSolidContainer else scheme.background
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .animateEnterExit(enter = cardEnter, exit = cardExit)
                        .background(panelBg)
                        .statusBarsPadding()
                        .navigationBarsPadding()
                        .imePadding()
                        .then(keyModifier),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 64.dp)
                            .padding(start = 4.dp, end = InfinitySpacing.ScreenHorizontal),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        InfinityIconButton(
                            icon = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = inspectorWords("关闭", "Close"),
                            onClick = close,
                            variant = InfinityIconButtonVariant.Ghost,
                            size = InfinityIconButtonSize.Standard,
                            tint = scheme.onSurfaceVariant,
                            modifier = Modifier.size(InfinitySpacing.MinimumTouchTarget),
                        )
                        InfinitySearchBar(
                            value = query,
                            onValueChange = { query = it },
                            placeholder = inspectorWords("搜索会话、剧场、助手或面板", "Search chats, rooms, agents or panels"),
                            borderless = true,
                            onSearch = pick,
                            onEscape = close,
                            modifier = Modifier.weight(1f),
                            fieldModifier = Modifier.focusRequester(field).testTag("quick_find_input"),
                        )
                    }
                    HorizontalDivider(
                        thickness = 0.5.dp,
                        color = if (dark) InfinityPureWhite.copy(alpha = 0.08f) else scheme.outlineVariant.copy(alpha = 0.45f),
                    )
                    QuickFinderResultsList(
                        results = results,
                        selectedIndex = index,
                        listState = list,
                        dark = dark,
                        onActivate = activate,
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .testTag("quick_results"),
                    )
                }
            }
        }
    }
}

@Composable
private fun QuickFinderResultsList(
    results: List<QuickItem>,
    selectedIndex: Int,
    listState: androidx.compose.foundation.lazy.LazyListState,
    dark: Boolean,
    onActivate: (QuickItem) -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    LazyColumn(
        modifier = modifier,
        state = listState,
        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
    ) {
        if (results.isEmpty()) {
            item(key = "quick_empty") {
                Text(
                    text = inspectorWords("没有匹配项", "No matches"),
                    style = MaterialTheme.typography.bodyMedium,
                    color = scheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 16.dp),
                )
            }
        }
        itemsIndexed(results, key = { _, item -> "${item.kind.name}:${item.id}" }) { position, item ->
            val showHeader = position == 0 || results[position - 1].kind != item.kind
            if (showHeader) {
                val sectionTitle = when (item.kind) {
                    QuickKind.Panel -> inspectorWords("当前会话面板", "Chat panels")
                    QuickKind.Chat -> inspectorWords("最近会话", "Recent chats")
                    QuickKind.Room -> inspectorWords("剧场", "Theater")
                    QuickKind.Action -> inspectorWords("助手", "Agents")
                }
                Text(
                    text = sectionTitle,
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium),
                    color = scheme.primary,
                    maxLines = 1,
                    modifier = Modifier.padding(
                        start = 12.dp,
                        top = if (position == 0) 6.dp else 12.dp,
                        bottom = 4.dp,
                    ),
                )
            }
            val selected = position == selectedIndex
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(
                        if (selected) scheme.primary.copy(alpha = if (dark) 0.16f else 0.12f) else Color.Transparent,
                    )
                    .clickable(role = Role.Button) { onActivate(item) }
                    .padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Icon(
                    imageVector = item.icon ?: Icons.Rounded.Search,
                    contentDescription = null,
                    tint = if (selected) scheme.primary else scheme.onSurfaceVariant,
                    modifier = Modifier.size(19.dp),
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = item.title,
                        style = MaterialTheme.typography.titleSmall,
                        color = scheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.height(1.dp))
                    Text(
                        text = item.hint,
                        style = MaterialTheme.typography.bodySmall,
                        color = scheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Icon(
                    imageVector = Icons.Rounded.ChevronRight,
                    contentDescription = null,
                    tint = scheme.onSurfaceVariant.copy(alpha = 0.72f),
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}
