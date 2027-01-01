package com.promenar.infinity.navigation

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterExitState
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
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material.icons.rounded.TheaterComedy
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.backhandler.BackHandler
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import androidx.navigation.compose.currentBackStackEntryAsState
import com.promenar.infinity.ui.theme.LocalDeckSurfaces
import com.promenar.infinity.InfinityApplication
import com.promenar.infinity.data.local.db.THEATER_SENTINEL_AGENT_ID
import com.promenar.infinity.data.local.db.THEATER_SESSION_MODE
import com.promenar.infinity.platform.LocalPlatformCapabilities
import com.promenar.infinity.ui.MainTabsState
import com.promenar.infinity.ui.chat.inspectorWords
import com.promenar.infinity.ui.common.LocalTouchQuickFind
import com.promenar.infinity.ui.common.QuickFinderPanel
import com.promenar.infinity.ui.common.QuickItem
import com.promenar.infinity.ui.common.QuickKind
import com.promenar.infinity.ui.common.TouchQuickFind
import com.promenar.infinity.ui.common.motion.ProvideIsolatedOcclusionScope
import com.promenar.infinity.ui.common.motion.trackOpaqueOcclusion
import com.promenar.infinity.ui.common.network.rememberAnimationsEnabled
import com.promenar.infinity.ui.theme.InfinityMotion
import com.promenar.infinity.ui.theme.InfinityPureBlack
import com.promenar.infinity.ui.theme.InfinityPureWhite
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
 * - 窄屏（外接键盘 Ctrl+K）：顶部锚定的经纬查找卡，带 imePadding()，彻底摒弃底部上滑面板。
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
                        excerpt = it.lastMessage.orEmpty(),
                        updatedAt = it.updatedAt,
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
        val items = remember(catalog, panels) {
            catalog.filter { it.kind == QuickKind.Chat } + panels + catalog.filterNot { it.kind == QuickKind.Chat }
        }
        val scheme = MaterialTheme.colorScheme
        val dark = scheme.surface.luminance() < .5f
        Box(
            Modifier.fillMaxSize().background(InfinityPureBlack.copy(alpha = if (dark) .56f else .28f))
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = close),
        )
        BoxWithConstraints(
            Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().imePadding(),
            contentAlignment = Alignment.TopCenter,
        ) {
            val wide = maxWidth >= 600.dp
            val top = when {
                maxHeight < 400.dp -> 6.dp
                wide -> 48.dp
                else -> 54.dp
            }
            val side = if (wide) 24.dp else 12.dp
            val occlusionKey = remember { Any() }
            val cornerInsetPx = with(LocalDensity.current) { 18.dp.toPx() }
            val cardColor = when {
                !dark -> scheme.surfaceContainerLowest
                wide -> LocalDeckSurfaces.current.dialogContainer
                else -> LocalDeckSurfaces.current.solidContainer
            }
            val cardSettled by remember(transition, cardColor) {
                derivedStateOf {
                    cardColor.alpha >= 0.999f &&
                        !transition.isRunning &&
                        transition.currentState == EnterExitState.Visible &&
                        transition.targetState == EnterExitState.Visible
                }
            }
            Surface(
                modifier = Modifier.animateEnterExit(enter = cardEnter, exit = cardExit)
                    .padding(start = side, end = side, top = top, bottom = 10.dp)
                    .widthIn(max = 540.dp).fillMaxWidth().heightIn(max = 520.dp)
                    .trackOpaqueOcclusion(
                        key = occlusionKey,
                        active = cardSettled,
                        cornerInsetPx = cornerInsetPx,
                    )
                    .drawWithContent {
                        drawContent()
                        if (dark) drawLine(
                            InfinityPureWhite.copy(alpha = .16f),
                            Offset(18.dp.toPx(), .5.dp.toPx()), Offset(size.width - 18.dp.toPx(), .5.dp.toPx()),
                            strokeWidth = .75.dp.toPx(),
                        )
                    },
                shape = RoundedCornerShape(18.dp),
                color = cardColor,
                border = BorderStroke(1.dp, if (dark) InfinityPureWhite.copy(.14f) else scheme.outlineVariant.copy(.65f)),
                shadowElevation = 20.dp,
            ) {
                ProvideIsolatedOcclusionScope {
                    QuickFinderPanel(items, visible, desktop = false, onActivate = activate, close = close)
                }
            }
        }
    }
}
