package com.promenar.infinity.ui.hub

import com.promenar.infinity.ui.common.LocalInfinityNoticeController
import android.app.Application
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.viewmodel.compose.viewModel
import com.promenar.infinity.InfinityApplication
import com.promenar.infinity.data.manager.ProviderManager
import com.promenar.infinity.distribution.DistributionCapabilities
import com.promenar.infinity.startup.StartupIssue
import com.promenar.infinity.ui.chat.rememberMergedProviderModels
import com.promenar.infinity.ui.settings.SettingsViewModel
import com.promenar.infinity.ui.startup.StartupIssuesSheet
import com.promenar.infinity.ui.workspace.DeleteSessionFileSummary
import com.promenar.infinity.ui.workspace.removeBranchWorktree
import com.promenar.infinity.ui.workspace.worktreeBranchLoader
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Android 兼容入口：保留原有 4 参数签名，从 [InfinityApplication] 装配 ViewModel 与平台扩展能力。 */
@Composable
fun AgentHubScreen(
    onNavigateToChat: (String) -> Unit,
    onNavigateToAgentEdit: (String) -> Unit,
    onOpenLinuxEnvironment: () -> Unit = {},
    /** 内屏三列：点会话改为在右侧会话列选中；为 null 时打开整页会话。 */
    threePane: HubThreePaneHost? = null,
) {
    val context = LocalContext.current
    val application = context.applicationContext as Application
    val app = context.applicationContext as? InfinityApplication
    val viewModel: AgentHubViewModel = viewModel(factory = AgentHubViewModel.factory(application))
    val sessionListViewModel: SessionListViewModel = viewModel(factory = SessionListViewModel.factory(application))
    val settingsViewModel: SettingsViewModel = viewModel(factory = SettingsViewModel.factory(application))

    val persistedModels by settingsViewModel.providerModels.collectAsState()
    val allModels = rememberMergedProviderModels(persistedModels)
    val defaultModelId by ProviderManager.getInstance().summaryModelId.collectAsState()
    val activeGeneration = app?.generationCoordinator?.sessions?.collectAsState()?.value.orEmpty()
    val startupIssues = app?.startupIssues?.collectAsState()?.value.orEmpty()
    // 启动时的非阻断提示：Linux 不可用时列出受影响的 Linux 会话数；环境状态变化后重新统计。
    val linuxState = app?.linux?.runtime?.state?.collectAsState()?.value
    var linuxAffected by remember { mutableIntStateOf(0) }
    LaunchedEffect(app, linuxState) {
        linuxAffected = if (app == null || !DistributionCapabilities.linuxRuntimeAvailable) {
            0
        } else {
            runCatching {
                withContext(Dispatchers.IO) { app.sessionRunModes.startupCheck().affectedSessionCount }
            }.getOrDefault(0)
        }
    }

    val routeNotice = LocalInfinityNoticeController.current
    val removeBranchWorktreeAction: (suspend (String) -> Unit)? = if (app != null) {
        { sessionId -> removeBranchWorktree(context, app.branchControls, sessionId, routeNotice) }
    } else {
        null
    }
    val loadWorkspaceSummaryAction: (suspend (String) -> DeleteSessionFileSummary?)? = if (app != null) {
        { sessionId ->
            app.privateWorkspaceSummary(sessionId)?.let { summary ->
                DeleteSessionFileSummary(
                    fileCount = summary.fileCount,
                    totalBytes = summary.totalBytes,
                )
            }
        }
    } else {
        null
    }
    val loadWorktreeBranchAction: (suspend (String) -> String?)? = if (app != null) {
        worktreeBranchLoader(app)
    } else {
        null
    }
    val startupIssuesSheet: (@Composable (
        onDismiss: () -> Unit,
        diagnosisAgentId: (List<StartupIssue>) -> String?,
        onOpenSession: (String) -> Unit,
    ) -> Unit)? = if (app != null) {
        { onDismiss, diagnosisAgentId, onOpenSession ->
            StartupIssuesSheet(
                onDismiss = onDismiss,
                diagnosisAgentId = diagnosisAgentId,
                onOpenSession = onOpenSession,
            )
        }
    } else {
        null
    }

    AgentHubScreen(
        viewModel = viewModel,
        sessionListViewModel = sessionListViewModel,
        allModels = allModels,
        activeGeneration = activeGeneration,
        onNavigateToChat = onNavigateToChat,
        onNavigateToAgentEdit = onNavigateToAgentEdit,
        onOpenLinuxEnvironment = onOpenLinuxEnvironment,
        threePane = threePane,
        defaultModelId = defaultModelId,
        startupIssues = startupIssues,
        linuxAffectedCount = linuxAffected,
        onRemoveBranchWorktree = removeBranchWorktreeAction,
        loadWorkspaceSummary = loadWorkspaceSummaryAction,
        loadWorktreeBranch = loadWorktreeBranchAction,
        startupIssuesSheetSlot = startupIssuesSheet,
    )
}
