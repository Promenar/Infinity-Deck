package com.promenar.infinity.ui.chat.diff

import com.promenar.infinity.InfinityApplication
import com.promenar.infinity.data.agentconfig.AgentConfigService
import com.promenar.infinity.data.manager.ProviderManager
import com.promenar.infinity.data.model.Session
import com.promenar.infinity.domain.model.Agent
import com.promenar.infinity.ui.common.toModelSelectionUiModel
import kotlinx.coroutines.flow.first

/** Android 应用内数据源：Agent 与会话来自仓库，模型显示名来自提供商目录。 */
internal class AppAgentConfigPreviewSources(
    private val app: InfinityApplication,
) : AgentConfigPreviewSources {
    override suspend fun agent(id: String): Agent? = app.agentRepository.getById(id)
    override suspend fun session(id: String): Session? = app.sessionRepository.getConfigurationById(id)
    // 与 agents_read 的会话数一致，只计主会话。
    override suspend fun sessionCount(agentId: String): Int = app.sessionRepository.getAllConfigurations()
        .count { it.agentId == agentId && AgentConfigService.isMainSession(it) }

    override suspend fun modelLabel(modelId: String): String {
        val model = ProviderManager.getInstance().providerModels.value
            .firstOrNull { it.id == modelId } ?: return modelId
        val resolved = model.toModelSelectionUiModel()
        return "${resolved.displayName} (${resolved.providerName})"
    }

    override suspend fun mcpName(id: String): String =
        app.skillRepository.getAllMcpServers().first().firstOrNull { it.id == id }?.name ?: id

    override suspend fun workspaceName(id: String): String =
        app.database.workspaceDao().observeAll().first().firstOrNull { it.id == id }?.displayName ?: id
}
