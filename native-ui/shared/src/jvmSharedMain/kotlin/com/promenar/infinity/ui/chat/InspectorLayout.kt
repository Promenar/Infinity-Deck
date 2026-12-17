package com.promenar.infinity.ui.chat

import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf

/** 桌面端仅替换布局，任务详情、审批入口、导航和工具宿主继续由共享会话持有。 */
internal abstract class InspectorLayout : WorkbenchTaskPanels() {
    @Composable
    abstract fun BindPanelShortcuts(sessionId: String, entries: List<PanelHubEntry>, terminal: (() -> Unit)?)

    @Composable
    abstract fun Header(page: ChatPage?, onCollapse: () -> Unit, status: (@Composable () -> Unit)?)

    @Composable
    abstract fun Navigation(entries: List<PanelHubEntry>, page: ChatPage?, select: (PanelHubEntry) -> Unit, terminal: () -> Unit)
}

internal class InspectorTaskSections(
    val hasContent: Boolean,
    val status: @Composable () -> Unit,
    val pinned: @Composable () -> Unit,
    val tasks: @Composable () -> Unit,
)

internal val LocalInspectorLayout = staticCompositionLocalOf<InspectorLayout?> { null }
