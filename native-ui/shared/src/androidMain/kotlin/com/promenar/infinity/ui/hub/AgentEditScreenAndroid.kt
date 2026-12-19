package com.promenar.infinity.ui.hub

import android.app.Application
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.promenar.infinity.InfinityApplication
import com.promenar.infinity.data.rag.KgCollectionSummary
import com.promenar.infinity.data.rag.loadLibraryCollections
import com.promenar.infinity.data.remote.mcp.McpEndpointPolicy
import com.promenar.infinity.ui.chat.rememberMergedProviderModels
import com.promenar.infinity.ui.chat.sessionSkillsSummary
import com.promenar.infinity.ui.settings.SettingsViewModel
import com.promenar.infinity.ui.skills.SkillCatalogViewModel

/** Android 兼容入口：保留原有 4 参数签名，装配本地技能目录、知识库合集与 MCP 连接策略。 */
@Composable
fun AgentEditScreen(
    agentId: String,
    onNavigateBack: () -> Unit,
    onNavigateToSkills: () -> Unit = {},
    onNavigateToKnowledgeSettings: () -> Unit = {},
) {
    val context = LocalContext.current
    val application = context.applicationContext as Application
    val app = context.applicationContext as? InfinityApplication
    val viewModel: AgentEditViewModel = viewModel(factory = AgentEditViewModel.factory(application))
    val settingsViewModel: SettingsViewModel = viewModel(factory = SettingsViewModel.factory(application))
    val providers by settingsViewModel.providers.collectAsState()
    val persistedModels by settingsViewModel.providerModels.collectAsState()
    val allModels = rememberMergedProviderModels(persistedModels)

    val libraryCollections by produceState(emptyList<KgCollectionSummary>(), app) {
        if (app == null) return@produceState
        value = runCatching { loadLibraryCollections(app.database) }.getOrDefault(emptyList())
    }
    val mcpSettings = app?.mcpConnectionSettings
    val mcpConnectionRevision = mcpSettings?.revision?.collectAsStateWithLifecycle()?.value

    // 技能摘要只扫描用户级技能：智能体没有会话工作区，项目技能随新会话的工作区决定。
    val skillCatalog: SkillCatalogViewModel = viewModel(factory = SkillCatalogViewModel.factory(application))
    val skillsState by skillCatalog.state.collectAsState()
    LaunchedEffect(skillCatalog) { skillCatalog.bind(null) }
    val enabledUserSkills = sessionSkillsSummary(skillsState)?.enabledUserSkills

    AgentEditScreen(
        agentId = agentId,
        viewModel = viewModel,
        providers = providers,
        allModels = allModels,
        onNavigateBack = onNavigateBack,
        onNavigateToSkills = onNavigateToSkills,
        onNavigateToKnowledgeSettings = onNavigateToKnowledgeSettings,
        libraryCollections = libraryCollections,
        mcpConnectionRevision = mcpConnectionRevision,
        isMcpServerAllowed = { server ->
            server.enabled && (mcpSettings?.isAllowed(server.id, server.type, server.url)
                ?: McpEndpointPolicy.isAllowed(server.type, server.url))
        },
        enabledUserSkills = enabledUserSkills,
    )
}
