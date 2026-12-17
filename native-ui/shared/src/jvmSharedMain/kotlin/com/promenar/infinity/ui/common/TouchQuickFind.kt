package com.promenar.infinity.ui.common

import androidx.compose.runtime.*
import androidx.compose.ui.input.key.*

/** 暂不可用的面板保留其键位，后续面板不能前移。 */
internal fun shortcutPanel(index: Int): String? =
    listOf("run", "explorer", "git", "canvas", "state", "production", "terminal").getOrNull(index)

/** 当前导航树的快速查找。退出页面会撤销自己的绑定，旧页面不能清掉新绑定。 */
internal class TouchQuickFind {
    class Chat(val id: String, val open: (String) -> Unit)
    class Panels(val session: String, val items: List<QuickItem>, val open: (String) -> Unit)
    var visible by mutableStateOf(false)
    var chat by mutableStateOf<Chat?>(null)
    var panels by mutableStateOf<Panels?>(null)
    var directory by mutableStateOf<((String) -> Unit)?>(null)
    var editAgent by mutableStateOf<((String) -> Unit)?>(null)
    val current: Panels? get() = panels?.takeIf { it.session == chat?.id }

    @Composable fun BindChat(sessionId: String, open: (String) -> Unit) {
        val action by rememberUpdatedState(open)
        DisposableEffect(this, sessionId) {
            val next = Chat(sessionId) { action(it) }
            chat = next
            onDispose { if (chat === next) chat = null }
        }
    }

    @Composable fun BindPanels(sessionId: String, items: List<QuickItem>, open: (String) -> Unit) {
        val action by rememberUpdatedState(open)
        DisposableEffect(this, sessionId, items) {
            val next = Panels(sessionId, items) { action(it) }
            panels = next
            onDispose { if (panels === next) panels = null }
        }
    }

    @Composable fun BindDirectory(open: (String) -> Unit, edit: (String) -> Unit) {
        val action by rememberUpdatedState(open)
        val modify by rememberUpdatedState(edit)
        DisposableEffect(this) {
            val next: (String) -> Unit = { action(it) }
            directory = next
            editAgent = { modify(it) }
            onDispose {
                if (directory === next) { directory = null; editAgent = null }
            }
        }
    }

    fun onKey(event: KeyEvent, shortcuts: List<QuickItem>, activate: (QuickItem) -> Unit): Boolean {
        if (event.type != KeyEventType.KeyDown || visible || (chat == null && directory == null)) return false
        if ((event.isCtrlPressed || event.isMetaPressed) && event.key == Key.K) {
            visible = true
            return true
        }
        if (!event.isAltPressed) return false
        val keys = listOf(Key.One, Key.Two, Key.Three, Key.Four, Key.Five, Key.Six, Key.Seven)
        val token = shortcutPanel(keys.indexOf(event.key)) ?: return false
        val item = shortcuts.firstOrNull { it.id == token } ?: return false
        activate(item)
        return true
    }
}

internal val LocalTouchQuickFind = staticCompositionLocalOf<TouchQuickFind?> { null }
