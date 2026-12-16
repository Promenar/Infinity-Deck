package com.promenar.infinity.ui.chat

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.graphics.vector.ImageVector

data class DesktopPanelShortcut(val id: String, val title: String, val icon: ImageVector, val alias: String)

/** 只注册当前窗口内仍在组合的会话。切页动画期间按会话和宿主身份清理，旧页面不能移除新绑定。 */
class DesktopPanelShortcuts {
    private data class Binding(val panels: List<DesktopPanelShortcut>, val invoke: (String) -> Unit)
    private val bindings = mutableStateMapOf<String, Binding>()

    fun panelsFor(session: String?): List<DesktopPanelShortcut> = bindings[session]?.panels.orEmpty()

    fun open(session: String?, id: String): Boolean {
        val handler = bindings[session] ?: return false
        if (handler.panels.none { it.id == id }) return false
        handler.invoke(id)
        return true
    }

    internal fun register(session: String, panels: List<DesktopPanelShortcut>, invoke: (String) -> Unit): () -> Unit {
        val handler = Binding(panels, invoke)
        bindings[session] = handler
        return { if (bindings[session] === handler) bindings.remove(session) }
    }
}

@Composable
internal fun DesktopPanelShortcuts.Bind(
    sessionId: String,
    entries: List<PanelHubEntry>,
    openTerminal: (() -> Unit)?,
) {
    val active = rememberUpdatedState(entries)
    val terminal = rememberUpdatedState(openTerminal)
    val panels = entries.filter { it.available }.sortedBy { it.page.ordinal }.map {
        val alias = when (it.page) {
            ChatPage.Run -> "任务 tasks plan"
            ChatPage.Explorer -> "文件 files explorer"
            ChatPage.Canvas -> "产物 画布 artifacts canvas"
            ChatPage.Production -> "制作 视频 production video"
            ChatPage.State -> "状态 state"
            ChatPage.Git -> "Git 版本控制"
            ChatPage.Browser -> "浏览器 browser"
        }
        DesktopPanelShortcut(it.page.token, it.page.inspectorTabLabel(), it.page.hubIcon, alias)
    } + if (openTerminal != null) {
        listOf(DesktopPanelShortcut("terminal", inspectorTerminalTabLabel(), InspectorTerminalIcon, "终端 terminal shell"))
    } else emptyList()
    DisposableEffect(this, sessionId, panels) {
        val unregister = register(sessionId, panels) { id ->
            if (id == "terminal") terminal.value?.invoke()
            else active.value.firstOrNull { it.available && it.page.token == id }?.onOpen?.invoke()
        }
        onDispose { unregister() }
    }
}
