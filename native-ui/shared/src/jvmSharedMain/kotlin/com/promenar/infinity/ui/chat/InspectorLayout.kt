package com.promenar.infinity.ui.chat

import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import com.promenar.infinity.data.model.Message
import com.promenar.infinity.ui.chat.components.AgentActivityState
import com.promenar.infinity.ui.chat.components.RunDetailTab

/** 桌面端仅替换布局，任务详情、审批入口、导航和工具宿主继续由共享会话持有。 */
internal interface InspectorLayout {
    @Composable
    fun BindPanelShortcuts(sessionId: String, entries: List<PanelHubEntry>, terminal: (() -> Unit)?)

    @Composable
    fun taskSections(
        sessionId: String?,
        messages: List<Message>,
        plan: TaskPanelUiState?,
        activity: AgentActivityState?,
        generating: Boolean,
        startedAt: Long?,
        openOutputs: () -> Unit,
        requestedTab: RunDetailTab?,
        consumeRequest: () -> Unit,
        onContinue: () -> Unit,
        onComplete: () -> Unit,
        onHidePlan: () -> Unit,
        onClearPlan: () -> Unit,
    ): InspectorTaskSections

    @Composable
    fun Header(page: ChatPage?, onCollapse: () -> Unit, status: (@Composable () -> Unit)?)

    @Composable
    fun Navigation(entries: List<PanelHubEntry>, page: ChatPage?, select: (PanelHubEntry) -> Unit, terminal: () -> Unit)
}

internal class InspectorTaskSections(
    val hasContent: Boolean,
    val status: @Composable () -> Unit,
    val pinned: @Composable () -> Unit,
    val tasks: @Composable () -> Unit,
)

internal val LocalInspectorLayout = staticCompositionLocalOf<InspectorLayout?> { null }
