package com.promenar.infinity.ui.chat

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.promenar.infinity.data.local.inference.LocalSessionModelBridge
import com.promenar.infinity.data.local.inference.SlotState
import com.promenar.infinity.data.manager.ProviderManager
import com.promenar.infinity.data.model.ModelInfo
import com.promenar.infinity.data.remote.protocol.ProtocolType
import com.promenar.infinity.data.skills.SkillStatus
import com.promenar.infinity.data.skills.SkillWorkspace
import com.promenar.infinity.data.workspace.SessionWorkspace
import com.promenar.infinity.desktop.DesktopAppGraph
import com.promenar.infinity.distribution.AppBuildInfo
import com.promenar.infinity.ui.settings.DesktopLocalModelsViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext

internal val LocalDesktopSessionSettingsGraph = staticCompositionLocalOf<DesktopAppGraph?> { null }

@Composable
internal fun rememberDesktopLocalInferenceEnabled(graph: DesktopAppGraph?): Boolean {
    if (graph == null || !AppBuildInfo.localInferenceAvailable) return false
    val prefs = remember(graph) { graph.preferences.open("infinity_settings") }
    var enabled by remember(prefs) {
        mutableStateOf(prefs.getBoolean(DesktopLocalModelsViewModel.KEY_LOCAL_MODELS_ENABLED, false))
    }
    LaunchedEffect(prefs) {
        enabled = prefs.getBoolean(DesktopLocalModelsViewModel.KEY_LOCAL_MODELS_ENABLED, false)
        prefs.observeKeys().collect { key ->
            if (key == null || key == DesktopLocalModelsViewModel.KEY_LOCAL_MODELS_ENABLED) {
                enabled = prefs.getBoolean(DesktopLocalModelsViewModel.KEY_LOCAL_MODELS_ENABLED, false)
            }
        }
    }
    return enabled
}

@Composable
internal fun rememberDesktopActiveLocalModelInfo(graph: DesktopAppGraph?): ModelInfo? {
    if (graph == null || !AppBuildInfo.localInferenceAvailable) return null
    val localEnabled = rememberDesktopLocalInferenceEnabled(graph)
    val mainSlotFlow = remember(graph, localEnabled) {
        if (localEnabled) graph.localInferenceEngine.mainSlot else MutableStateFlow(SlotState())
    }
    val mainSlot by mainSlotFlow.collectAsStateWithLifecycle()
    return remember(mainSlot, localEnabled) {
        LocalSessionModelBridge.activeLocalModelInfo(
            slot = mainSlot,
            localInferenceAvailable = AppBuildInfo.localInferenceAvailable,
            localModelsEnabled = localEnabled,
        )
    }
}

@Composable
internal fun rememberDesktopVisibleLocalModels(graph: DesktopAppGraph?): List<ModelInfo> {
    if (graph == null || !AppBuildInfo.localInferenceAvailable) return emptyList()
    val localEnabled = rememberDesktopLocalInferenceEnabled(graph)
    val overrides by graph.localModelOverrideStore.overrides.collectAsStateWithLifecycle()
    val mainSlotFlow = remember(graph, localEnabled) {
        if (localEnabled) graph.localInferenceEngine.mainSlot else MutableStateFlow(SlotState())
    }
    val mainSlot by mainSlotFlow.collectAsStateWithLifecycle()
    val models by remember(graph, localEnabled, overrides, mainSlot) {
        flow {
            if (!localEnabled) {
                emit(emptyList())
                return@flow
            }
            while (currentCoroutineContext().isActive) {
                val stored = runCatching { graph.localModelStorage.listModelsSnapshot() }.getOrDefault(emptyList())
                emit(
                    LocalSessionModelBridge.visibleLocalModels(
                        storedModels = stored,
                        overrides = overrides,
                        slot = mainSlot,
                        localInferenceAvailable = AppBuildInfo.localInferenceAvailable,
                        localModelsEnabled = true,
                    ),
                )
                delay(1_500)
            }
        }.flowOn(Dispatchers.IO)
    }.collectAsStateWithLifecycle(initialValue = emptyList())
    return models
}

@Composable
internal actual fun rememberVisibleProviderModels(): List<ModelInfo> {
    val graph = LocalDesktopSessionSettingsGraph.current ?: return emptyList()
    val providerManager = graph.providerManager
    val providerModels by providerManager.providerModels.collectAsStateWithLifecycle()
    val providers by providerManager.providers.collectAsStateWithLifecycle()
    val visibleLocalModels = rememberDesktopVisibleLocalModels(graph)
    return remember(providerModels, providers, visibleLocalModels) {
        val localProviderIds = providers.filter { it.protocolType is ProtocolType.Local }.mapTo(mutableSetOf()) { it.id }
        LocalSessionModelBridge.mergeVisibleModels(
            persistedModels = providerModels,
            visibleLocalModels = visibleLocalModels,
            localProviderIds = localProviderIds,
            localInferenceAvailable = AppBuildInfo.localInferenceAvailable,
        )
    }
}

@Composable
internal actual fun rememberVisibleLocalModels(): List<ModelInfo> =
    rememberDesktopVisibleLocalModels(LocalDesktopSessionSettingsGraph.current)

@Composable
internal actual fun rememberSessionActiveLocalModel(): SessionSettingsActiveLocalModel? {
    val loaded = rememberDesktopActiveLocalModelInfo(LocalDesktopSessionSettingsGraph.current) ?: return null
    return remember(loaded) {
        SessionSettingsActiveLocalModel(
            model = loaded,
            providerId = LocalSessionModelBridge.LOCAL_RUNTIME_PROVIDER_ID,
            providerName = LocalSessionModelBridge.LOCAL_RUNTIME_PROVIDER_NAME,
        )
    }
}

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
