package com.promenar.infinity.ui.settings

import android.app.Application
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.viewmodel.compose.viewModel
import com.promenar.infinity.InfinityApplication
import com.promenar.infinity.ui.skills.SkillCatalogViewModel

@Composable
internal actual fun rememberPlatformSkillImporter(viewModel: AgentSkillsViewModel): () -> Unit {
    val launcher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) viewModel.import(uri)
    }
    return remember(launcher) {
        {
            launcher.launch(
                arrayOf("application/zip", "text/markdown", "text/plain", "application/octet-stream"),
            )
        }
    }
}

/** Android NavGraph 入口薄壳：按当前 [section] 按需装配对应 ViewModel 后委托跨端 [SkillsScreenHost]。 */
@Composable
fun SkillsScreen(
    onNavigateBack: () -> Unit,
    section: AgentRuntimeSection = AgentRuntimeSection.SkillPacks,
    onOpenStore: (() -> Unit)? = null,
) {
    val context = LocalContext.current
    val application = context.applicationContext as Application
    val app = application as InfinityApplication

    when (section) {
        AgentRuntimeSection.SkillPacks -> {
            val storeUpdateCount by app.skillStore.updateCount.collectAsState()
            val agentSkillsViewModel: AgentSkillsViewModel = viewModel(factory = AgentSkillsViewModel.factory(application))
            val skillCatalogViewModel: SkillCatalogViewModel = viewModel(factory = SkillCatalogViewModel.factory(application))
            SkillsScreenHost(
                section = section,
                onNavigateBack = onNavigateBack,
                agentSkillsViewModel = agentSkillsViewModel,
                skillCatalogViewModel = skillCatalogViewModel,
                storeUpdateCount = storeUpdateCount,
                onOpenStore = onOpenStore,
            )
        }

        AgentRuntimeSection.Budget -> {
            val viewModel: SettingsViewModel = viewModel(factory = SettingsViewModel.factory(application))
            val loopLimit by viewModel.loopLimit.collectAsState()
            val tokenLimit by viewModel.taskTokenLimit.collectAsState()
            val repeatLimit by viewModel.toolLoopRepeatLimit.collectAsState()
            val retryLimit by viewModel.streamRetryLimit.collectAsState()
            SkillsScreenHost(
                section = section,
                onNavigateBack = onNavigateBack,
                budgetState = SkillsSettingsVisualState(
                    loopLimit = loopLimit,
                    tokenLimit = tokenLimit,
                    repeatLimit = repeatLimit,
                    retryLimit = retryLimit,
                ),
                onLoopLimitChange = viewModel::updateLoopLimit,
                onTokenLimitChange = viewModel::updateTaskTokenLimit,
                onRepeatLimitChange = viewModel::updateToolLoopRepeatLimit,
                onRetryLimitChange = viewModel::updateStreamRetryLimit,
                onResetConsent = viewModel::resetUnlimitedAutoConsent,
            )
        }

        AgentRuntimeSection.BuiltinTools -> {
            val viewModel: SettingsViewModel = viewModel(factory = SettingsViewModel.factory(application))
            val searchConfigViewModel: SearchConfigViewModel = viewModel(factory = SearchConfigViewModel.factory(application))
            val presetSkills by viewModel.skills.collectAsState()
            val builtinEntries = remember(presetSkills) { presetSkills.map { it.toBuiltinToolEntry() } }
            SkillsScreenHost(
                section = section,
                onNavigateBack = onNavigateBack,
                searchConfigViewModel = searchConfigViewModel,
                builtinTools = builtinEntries,
                onToggleTool = viewModel::toggleSkill,
            )
        }

        AgentRuntimeSection.Mcp -> {
            val viewModel: SettingsViewModel = viewModel(factory = SettingsViewModel.factory(application))
            val mcpServers by viewModel.mcpServers.collectAsState()
            val mcpConfigError by viewModel.mcpConfigError.collectAsState()
            val mcpEntries = remember(mcpServers) { mcpServers.map { it.toMcpServerEntry() } }
            SkillsScreenHost(
                section = section,
                onNavigateBack = onNavigateBack,
                mcpServers = mcpEntries,
                mcpConfigError = mcpConfigError?.toMcpServerConfigError(),
                onClearMcpConfigError = viewModel::clearMcpConfigError,
                onToggleMcpServer = viewModel::toggleMcpServer,
                onDeleteMcpServer = viewModel::deleteMcpServer,
                onSyncMcpServer = viewModel::syncMcpServer,
                onAddMcpServer = viewModel::addMcpServer,
            )
        }
    }
}

/** Android 兼容入口：保留单参数 [SearchConfigBottomSheet] 供无障碍测试与设置路由直接调用。 */
@Composable
internal fun SearchConfigBottomSheet(
    onDismiss: () -> Unit,
) {
    val application = LocalContext.current.applicationContext as Application
    val searchViewModel: SearchConfigViewModel = viewModel(
        factory = SearchConfigViewModel.factory(application),
    )
    SearchConfigBottomSheet(
        searchViewModel = searchViewModel,
        onDismiss = onDismiss,
    )
}
