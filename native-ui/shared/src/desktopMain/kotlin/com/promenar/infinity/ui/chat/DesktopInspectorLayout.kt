package com.promenar.infinity.ui.chat

import androidx.compose.runtime.Composable

/** 快捷键与跨平台导航共用同一组可用页和终端入口。 */
internal class DesktopInspectorLayout(private val shortcuts: DesktopPanelShortcuts? = null) : InspectorLayout() {
    @Composable
    override fun BindPanelShortcuts(sessionId: String, entries: List<PanelHubEntry>, terminal: (() -> Unit)?) {
        shortcuts?.Bind(sessionId, entries, terminal)
    }
}
