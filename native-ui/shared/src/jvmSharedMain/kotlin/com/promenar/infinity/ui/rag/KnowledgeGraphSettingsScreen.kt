package com.promenar.infinity.ui.rag

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountTree
import androidx.compose.material.icons.rounded.Hub
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.promenar.infinity.data.model.ModelInfo
import com.promenar.infinity.data.rag.RagConfiguration
import com.promenar.infinity.resources.Res
import com.promenar.infinity.resources.rag_advanced_view_graph
import com.promenar.infinity.resources.settings_ia_debug_title
import com.promenar.infinity.resources.settings_ia_kg_budget_footer
import com.promenar.infinity.resources.settings_ia_kg_budget_section
import com.promenar.infinity.resources.settings_ia_kg_entities
import com.promenar.infinity.resources.settings_ia_kg_extraction_model
import com.promenar.infinity.resources.settings_ia_kg_more
import com.promenar.infinity.resources.settings_ia_kg_title
import com.promenar.infinity.resources.settings_ia_kg_window_footer
import com.promenar.infinity.resources.settings_ia_kg_window_section
import com.promenar.infinity.resources.settings_section_general
import com.promenar.infinity.ui.common.InfinitySettingsItem
import com.promenar.infinity.ui.common.InfinitySettingsPageLayout
import com.promenar.infinity.ui.common.InfinitySettingsSection
import com.promenar.infinity.ui.common.InfinityValueRow
import com.promenar.infinity.ui.settings.ProviderSettingsViewModel
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/**
 * 知识图谱：查看图谱、抽取模型（与知识库设置 › 模型同一设置，G1）与单个文档的抽取预算。
 * 抽取超时与提示词在“调试与高级”中调整。
 */
@Composable
fun KnowledgeGraphSettingsScreen(
    viewModel: RagViewModel,
    providerSettingsViewModel: ProviderSettingsViewModel,
    onNavigateBack: () -> Unit,
    onNavigateToGraph: () -> Unit = {},
    onNavigateToDebug: () -> Unit = {},
) {
    val models by providerSettingsViewModel.providerModels.collectAsState()
    KnowledgeGraphSettingsScreen(
        viewModel = viewModel,
        models = models,
        onNavigateBack = onNavigateBack,
        onNavigateToGraph = onNavigateToGraph,
        onNavigateToDebug = onNavigateToDebug,
    )
}

/** 显式注入模型列表的跨端入口。 */
@Composable
fun KnowledgeGraphSettingsScreen(
    viewModel: RagViewModel,
    models: List<ModelInfo>,
    onNavigateBack: () -> Unit,
    onNavigateToGraph: () -> Unit = {},
    onNavigateToDebug: () -> Unit = {},
) {
    val config by viewModel.config.collectAsState()
    val stats by viewModel.stats.collectAsState()
    KnowledgeGraphSettingsContent(
        state = KnowledgeGraphSettingsState(config = config, models = models, entityCount = stats.graphEntityCount),
        actions = KnowledgeGraphSettingsActions(
            onBack = onNavigateBack,
            onNavigateToGraph = onNavigateToGraph,
            onNavigateToDebug = onNavigateToDebug,
            onConfigChanged = { transform -> viewModel.updateConfig(transform) },
        ),
    )
}

internal data class KnowledgeGraphSettingsState(
    val config: RagConfiguration,
    val models: List<ModelInfo> = emptyList(),
    val entityCount: Int = 0,
)

internal data class KnowledgeGraphSettingsActions(
    val onBack: () -> Unit = {},
    val onNavigateToGraph: () -> Unit = {},
    val onNavigateToDebug: () -> Unit = {},
    val onConfigChanged: (RagConfiguration.() -> RagConfiguration) -> Unit = {},
)

@Composable
internal fun KnowledgeGraphSettingsContent(
    state: KnowledgeGraphSettingsState,
    actions: KnowledgeGraphSettingsActions = KnowledgeGraphSettingsActions(),
) {
    val config = state.config
    InfinitySettingsPageLayout(
        title = stringResource(Res.string.settings_ia_kg_title),
        onBack = actions.onBack,
    ) { contentPadding ->
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(contentPadding)
                .testTag("kg_settings_content"),
            verticalArrangement = Arrangement.spacedBy(0.dp),
        ) {
            InfinitySettingsSection(
                title = stringResource(Res.string.settings_section_general),
                ordinal = 1,
            ) {
                InfinityValueRow(
                    title = stringResource(Res.string.rag_advanced_view_graph),
                    value = pluralStringResource(Res.plurals.settings_ia_kg_entities, state.entityCount, state.entityCount),
                    icon = Icons.Rounded.Hub,
                    onClick = actions.onNavigateToGraph,
                    modifier = Modifier.testTag("rag_advanced_graph_row"),
                )
                KnowledgeModelRow(
                    title = stringResource(Res.string.settings_ia_kg_extraction_model),
                    modelId = config.kgExtractionModel,
                    models = state.models,
                    icon = Icons.Rounded.AccountTree,
                    onSelect = { id -> actions.onConfigChanged { copy(kgExtractionModel = id) } },
                    testTagPrefix = "rag_advanced_model",
                )
            }

            InfinitySettingsSection(
                title = stringResource(Res.string.settings_ia_kg_window_section),
                ordinal = 2,
                footer = stringResource(Res.string.settings_ia_kg_window_footer),
            ) {
                KgWindowRows(config, actions.onConfigChanged)
            }

            InfinitySettingsSection(
                title = stringResource(Res.string.settings_ia_kg_budget_section),
                ordinal = 3,
                footer = stringResource(Res.string.settings_ia_kg_budget_footer),
            ) {
                KgBudgetRows(config, actions.onConfigChanged)
            }

            InfinitySettingsSection(
                title = stringResource(Res.string.settings_ia_debug_title),
                ordinal = 4,
            ) {
                InfinitySettingsItem(
                    icon = Icons.Rounded.Tune,
                    title = stringResource(Res.string.settings_ia_kg_more),
                    onClick = actions.onNavigateToDebug,
                    showChevron = true,
                    modifier = Modifier.testTag("kg_settings_debug_row"),
                )
            }

            Spacer(modifier = Modifier.height(40.dp))
        }
    }
}
