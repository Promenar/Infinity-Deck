package com.promenar.infinity.ui.chat

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.promenar.infinity.data.manager.ProviderManager
import com.promenar.infinity.data.model.ModelInfo
import com.promenar.infinity.data.remote.protocol.ProtocolType
import com.promenar.infinity.data.skills.SkillStatus
import com.promenar.infinity.data.skills.SkillWorkspace
import com.promenar.infinity.data.workspace.SessionWorkspace
import com.promenar.infinity.desktop.DesktopAppGraph
import com.promenar.infinity.distribution.AppBuildInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

internal val LocalDesktopSessionSettingsGraph = staticCompositionLocalOf<DesktopAppGraph?> { null }

@Composable
internal actual fun rememberVisibleProviderModels(): List<ModelInfo> {
    val providerManager = LocalDesktopSessionSettingsGraph.current?.providerManager ?: return emptyList()
    val providerModels by providerManager.providerModels.collectAsStateWithLifecycle()
    val providers by providerManager.providers.collectAsStateWithLifecycle()
    return remember(providerModels, providers) {
        val localProviderIds = providers.filter { it.protocolType is ProtocolType.Local }.mapTo(mutableSetOf()) { it.id }
        filterLocalInferenceModels(
            models = providerModels,
            localProviderIds = localProviderIds,
            localInferenceAvailable = AppBuildInfo.localInferenceAvailable,
        )
    }
}

@Composable
internal actual fun rememberVisibleLocalModels(): List<ModelInfo> = emptyList()

@Composable
internal actual fun rememberSessionActiveLocalModel(): SessionSettingsActiveLocalModel? = null

@Composable
internal actual fun rememberSessionToolsHost(sessionId: String?): SessionToolsHostState {
    val graph = LocalDesktopSessionSettingsGraph.current
    var summary by remember(sessionId, graph) { mutableStateOf<SessionSkillsSummary?>(null) }
    LaunchedEffect(sessionId, graph) {
        val active = graph ?: return@LaunchedEffect
        val scanned = withContext(Dispatchers.IO) {
            runCatching {
                val resolved = sessionId?.let { active.resolveS2Workspace(it) }
                val workspace = (resolved as? SessionWorkspace.Directory)?.let {
                    SkillWorkspace(it.workspace.id, it.root)
                }
                val workspaceName = (resolved as? SessionWorkspace.Directory)?.workspace?.displayName
                val snapshot = active.skillCatalog.scan(workspace)
                sessionSkillsSummary(
                    loading = false,
                    hasSnapshot = true,
                    enabledUserSkills = snapshot.user.count { it.status == SkillStatus.ENABLED },
                    projectAvailable = workspace != null,
                    projectSkillsCount = snapshot.project.size,
                    workspaceName = workspaceName ?: workspace?.root?.name,
                )
            }.getOrNull()
        }
        summary = scanned
    }
    return SessionToolsHostState(
        skillsSummary = summary,
        mcpConnectionSettings = graph?.mcpConnectionSettings,
    )
}

@Composable
internal actual fun rememberSessionProviderManager(): ProviderManager? =
    LocalDesktopSessionSettingsGraph.current?.providerManager
