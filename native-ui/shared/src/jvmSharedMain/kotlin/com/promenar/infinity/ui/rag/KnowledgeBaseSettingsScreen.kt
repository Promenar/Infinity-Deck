package com.promenar.infinity.ui.rag

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.EventNote
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.rounded.AccountTree
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.JoinInner
import androidx.compose.material.icons.rounded.ScatterPlot
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.promenar.infinity.data.model.ModelInfo
import com.promenar.infinity.data.rag.RagConfiguration
import com.promenar.infinity.data.rag.RetrievalDepth
import com.promenar.infinity.resources.Res
import com.promenar.infinity.resources.kg_session_extraction_title
import com.promenar.infinity.resources.memory_state_title
import com.promenar.infinity.resources.settings_ia_depth_balanced
import com.promenar.infinity.resources.settings_ia_depth_candidates_seg
import com.promenar.infinity.resources.settings_ia_depth_comprehensive
import com.promenar.infinity.resources.settings_ia_depth_custom
import com.promenar.infinity.resources.settings_ia_depth_doc_seg
import com.promenar.infinity.resources.settings_ia_depth_final_seg
import com.promenar.infinity.resources.settings_ia_depth_label
import com.promenar.infinity.resources.settings_ia_depth_lean
import com.promenar.infinity.resources.settings_ia_depth_memory_seg
import com.promenar.infinity.resources.settings_ia_embedding_model
import com.promenar.infinity.resources.settings_ia_extraction_footer
import com.promenar.infinity.resources.settings_ia_extraction_section
import com.promenar.infinity.resources.settings_ia_hybrid_desc
import com.promenar.infinity.resources.settings_ia_hybrid_title
import com.promenar.infinity.resources.settings_ia_kb_settings_title
import com.promenar.infinity.resources.settings_ia_kg_model
import com.promenar.infinity.resources.settings_ia_model_unset
import com.promenar.infinity.resources.settings_ia_new_session_footer
import com.promenar.infinity.resources.settings_ia_new_session_section
import com.promenar.infinity.resources.settings_ia_rerank
import com.promenar.infinity.resources.settings_ia_rerank_model
import com.promenar.infinity.resources.settings_ia_rerank_no_model
import com.promenar.infinity.resources.settings_ia_retrieval_footer_custom
import com.promenar.infinity.resources.settings_ia_retrieval_section
import com.promenar.infinity.resources.settings_ia_rewrite_model
import com.promenar.infinity.resources.settings_ia_rewrite_title
import com.promenar.infinity.resources.settings_ia_section_models
import com.promenar.infinity.resources.settings_retrieval_depth_summary
import com.promenar.infinity.resources.sheet_settings_docs
import com.promenar.infinity.resources.sheet_settings_kg
import com.promenar.infinity.resources.sheet_settings_memory
import com.promenar.infinity.resources.ux2_rewrite_footnote
import com.promenar.infinity.ui.common.InfinityMetaLine
import com.promenar.infinity.ui.common.InfinitySegment
import com.promenar.infinity.ui.common.InfinitySegmentedControl
import com.promenar.infinity.ui.common.InfinitySettingsPageLayout
import com.promenar.infinity.ui.common.InfinitySettingsSection
import com.promenar.infinity.ui.common.InfinityValueRow
import com.promenar.infinity.ui.common.SettingsToggle
import com.promenar.infinity.ui.settings.ProviderSettingsViewModel
import com.promenar.infinity.ui.theme.InfinitySpacing
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/**
 * 知识库设置：新会话默认、检索深度档位、相关模型与每轮抽取同在一页（H2、K1–K5）。
 * 原始检索参数收在“调试与高级”的折叠区。
 */
@Composable
fun KnowledgeBaseSettingsScreen(
    viewModel: RagViewModel,
    providerSettingsViewModel: ProviderSettingsViewModel,
    onNavigateBack: () -> Unit,
    onOpenDefaultModels: () -> Unit = {},
) {
    val models by providerSettingsViewModel.providerModels.collectAsState()
    val embeddingModelId by providerSettingsViewModel.embeddingModelId.collectAsState()
    val rerankModelId by providerSettingsViewModel.rerankModelId.collectAsState()
    KnowledgeBaseSettingsScreen(
        viewModel = viewModel,
        models = models,
        embeddingModelId = embeddingModelId,
        rerankModelId = rerankModelId,
        onNavigateBack = onNavigateBack,
        onOpenDefaultModels = onOpenDefaultModels,
    )
}

/** 显式注入模型列表与默认模型 ID 的跨端入口，供宿主按需直接装配。 */
@Composable
fun KnowledgeBaseSettingsScreen(
    viewModel: RagViewModel,
    models: List<ModelInfo>,
    embeddingModelId: String,
    rerankModelId: String,
    onNavigateBack: () -> Unit,
    onOpenDefaultModels: () -> Unit = {},
) {
    val config by viewModel.config.collectAsState()
    KnowledgeBaseSettingsContent(
        state = KnowledgeBaseSettingsState(
            config = config,
            models = models,
            embeddingModelId = embeddingModelId,
            rerankModelId = rerankModelId,
        ),
        actions = KnowledgeBaseSettingsActions(
            onBack = onNavigateBack,
            onConfigChanged = { transform -> viewModel.updateConfig(transform) },
            onDepthSelected = viewModel::applyRetrievalDepth,
            onOpenDefaultModels = onOpenDefaultModels,
        ),
    )
}

internal data class KnowledgeBaseSettingsState(
    val config: RagConfiguration,
    val models: List<ModelInfo> = emptyList(),
    val embeddingModelId: String = "",
    val rerankModelId: String = "",
) {
    val rerankAvailable: Boolean get() = rerankModelId.isNotBlank()
}

internal data class KnowledgeBaseSettingsActions(
    val onBack: () -> Unit = {},
    val onConfigChanged: (RagConfiguration.() -> RagConfiguration) -> Unit = {},
    val onDepthSelected: (RetrievalDepth) -> Unit = {},
    val onOpenDefaultModels: () -> Unit = {},
)

@Composable
internal fun KnowledgeBaseSettingsContent(
    state: KnowledgeBaseSettingsState,
    actions: KnowledgeBaseSettingsActions = KnowledgeBaseSettingsActions(),
) {
    val config = state.config
    InfinitySettingsPageLayout(
        title = stringResource(Res.string.settings_ia_kb_settings_title),
        onBack = actions.onBack,
    ) { contentPadding ->
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(contentPadding)
                .testTag("kb_settings_content"),
            verticalArrangement = Arrangement.spacedBy(0.dp),
        ) {
            InfinitySettingsSection(
                title = stringResource(Res.string.settings_ia_new_session_section),
                footer = stringResource(Res.string.settings_ia_new_session_footer),
            ) {
                SettingsToggle(
                    title = stringResource(Res.string.sheet_settings_memory),
                    icon = Icons.Rounded.History,
                    checked = config.enableMemory,
                    onCheckedChange = { value -> actions.onConfigChanged { copy(enableMemory = value) } },
                    modifier = Modifier.testTag("kb_default_memory"),
                )
                SettingsToggle(
                    title = stringResource(Res.string.sheet_settings_docs),
                    icon = Icons.Rounded.Description,
                    checked = config.enableDocs,
                    onCheckedChange = { value -> actions.onConfigChanged { copy(enableDocs = value) } },
                    modifier = Modifier.testTag("kb_default_docs"),
                )
                SettingsToggle(
                    title = stringResource(Res.string.settings_ia_rerank),
                    description = if (state.rerankAvailable) null else stringResource(Res.string.settings_ia_rerank_no_model),
                    icon = Icons.AutoMirrored.Rounded.Sort,
                    checked = state.rerankAvailable && config.enableRerank,
                    enabled = state.rerankAvailable,
                    onCheckedChange = { value -> actions.onConfigChanged { copy(enableRerank = value) } },
                    modifier = Modifier.testTag("kb_default_rerank"),
                )
                SettingsToggle(
                    title = stringResource(Res.string.sheet_settings_kg),
                    icon = Icons.Rounded.AccountTree,
                    checked = config.enableKnowledgeGraph,
                    onCheckedChange = { value -> actions.onConfigChanged { copy(enableKnowledgeGraph = value) } },
                    modifier = Modifier.testTag("kb_default_kg"),
                )
            }

            val custom = selectedRetrievalDepthChoice(config) == RetrievalDepthChoice.Custom
            InfinitySettingsSection(
                title = stringResource(Res.string.settings_ia_retrieval_section),
                footer = if (custom) stringResource(Res.string.settings_ia_retrieval_footer_custom) else null,
            ) {
                RetrievalDepthControl(config, actions.onDepthSelected)
                SettingsToggle(
                    title = stringResource(Res.string.settings_ia_hybrid_title),
                    description = stringResource(Res.string.settings_ia_hybrid_desc),
                    icon = Icons.Rounded.JoinInner,
                    checked = config.enableHybridSearch,
                    onCheckedChange = { value -> actions.onConfigChanged { copy(enableHybridSearch = value) } },
                    modifier = Modifier.testTag("kb_hybrid_toggle"),
                    switchModifier = Modifier.testTag("kb_hybrid_switch"),
                )
                SettingsToggle(
                    title = stringResource(Res.string.settings_ia_rewrite_title),
                    description = stringResource(Res.string.ux2_rewrite_footnote),
                    icon = Icons.Rounded.EditNote,
                    checked = config.enableQueryRewrite,
                    onCheckedChange = { value -> actions.onConfigChanged { copy(enableQueryRewrite = value) } },
                    modifier = Modifier.testTag("kb_rewrite_toggle"),
                    switchModifier = Modifier.testTag("kb_rewrite_switch"),
                )
            }

            InfinitySettingsSection(
                title = stringResource(Res.string.settings_ia_section_models),
            ) {
                val unset = stringResource(Res.string.settings_ia_model_unset)
                InfinityValueRow(
                    title = stringResource(Res.string.settings_ia_embedding_model),
                    value = knowledgeModelLabel(state.embeddingModelId, state.models) ?: unset,
                    icon = Icons.Rounded.ScatterPlot,
                    onClick = actions.onOpenDefaultModels,
                    modifier = Modifier.testTag("kb_embedding_model_row"),
                )
                InfinityValueRow(
                    title = stringResource(Res.string.settings_ia_rerank_model),
                    value = knowledgeModelLabel(state.rerankModelId, state.models) ?: unset,
                    icon = Icons.AutoMirrored.Rounded.Sort,
                    onClick = actions.onOpenDefaultModels,
                    modifier = Modifier.testTag("kb_rerank_model_row"),
                )
                KnowledgeModelRow(
                    title = stringResource(Res.string.settings_ia_kg_model),
                    modelId = config.kgExtractionModel,
                    models = state.models,
                    icon = Icons.Rounded.AccountTree,
                    onSelect = { id -> actions.onConfigChanged { copy(kgExtractionModel = id) } },
                    testTagPrefix = "kb_kg_model",
                )
                KnowledgeModelRow(
                    title = stringResource(Res.string.settings_ia_rewrite_model),
                    modelId = config.queryRewriteModel,
                    models = state.models,
                    icon = Icons.Rounded.EditNote,
                    enabled = config.enableQueryRewrite,
                    onSelect = { id -> actions.onConfigChanged { copy(queryRewriteModel = id) } },
                    testTagPrefix = "kb_rewrite_model",
                )
            }

            InfinitySettingsSection(
                title = stringResource(Res.string.settings_ia_extraction_section),
                footer = stringResource(Res.string.settings_ia_extraction_footer),
            ) {
                SettingsToggle(
                    title = stringResource(Res.string.memory_state_title),
                    icon = Icons.AutoMirrored.Rounded.EventNote,
                    checked = config.memoryStateExtractionEnabled,
                    onCheckedChange = { value -> actions.onConfigChanged { copy(memoryStateExtractionEnabled = value) } },
                    modifier = Modifier.testTag("memory_state_toggle"),
                    switchModifier = Modifier.testTag("memory_state_switch"),
                )
                SettingsToggle(
                    title = stringResource(Res.string.kg_session_extraction_title),
                    icon = Icons.Rounded.Share,
                    checked = config.kgSessionExtractionEnabled,
                    onCheckedChange = { value -> actions.onConfigChanged { copy(kgSessionExtractionEnabled = value) } },
                    modifier = Modifier.testTag("kg_session_extraction_toggle"),
                    switchModifier = Modifier.testTag("kg_session_extraction_switch"),
                )
            }

            Spacer(modifier = Modifier.height(40.dp))
        }
    }
}

/** 检索深度：三段点选即套用；自定义段只在原始值不匹配档位时出现，显示选中且不可点（K1）。下方一行列出四个原始值。 */
@Composable
private fun RetrievalDepthControl(config: RagConfiguration, onSelect: (RetrievalDepth) -> Unit) {
    val segments = retrievalDepthChoices(config).map { choice ->
        when (choice) {
            is RetrievalDepthChoice.Level -> InfinitySegment<RetrievalDepthChoice>(
                value = choice,
                label = stringResource(choice.depth.labelResource),
                tag = "kb_depth_${choice.depth.name.lowercase()}",
            )
            RetrievalDepthChoice.Custom -> InfinitySegment<RetrievalDepthChoice>(
                value = choice,
                label = stringResource(Res.string.settings_ia_depth_custom),
                tag = "kb_depth_custom",
                clickable = false,
            )
        }
    }
    Column(Modifier.fillMaxWidth().padding(top = InfinitySpacing.Small)) {
        Text(
            text = stringResource(Res.string.settings_ia_depth_label),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(horizontal = InfinitySpacing.RowHorizontal),
        )
        val selectedChoice = selectedRetrievalDepthChoice(config)
        InfinitySegmentedControl(
            segments = segments,
            selected = selectedChoice,
            onSelect = { choice -> (choice as? RetrievalDepthChoice.Level)?.let { onSelect(it.depth) } },
            fillWidth = true,
            contentPadding = PaddingValues(horizontal = 12.dp),
            modifier = Modifier.testTag("kb_depth_control"),
        )
        val depthStyle = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum")
        val depthModifier = Modifier
            .padding(horizontal = InfinitySpacing.RowHorizontal)
            .padding(bottom = InfinitySpacing.Medium)
            .testTag("kb_depth_values")
        if (selectedChoice == RetrievalDepthChoice.Custom) {
            InfinityMetaLine(
                segments = listOf(
                    stringResource(Res.string.settings_ia_depth_memory_seg, config.memoryLimit),
                    stringResource(Res.string.settings_ia_depth_doc_seg, config.docLimit),
                    stringResource(Res.string.settings_ia_depth_candidates_seg, config.rerankTopK),
                    stringResource(Res.string.settings_ia_depth_final_seg, config.rerankFinalK),
                ),
                style = depthStyle,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = depthModifier,
            )
        } else {
            Text(
                text = stringResource(
                    Res.string.settings_retrieval_depth_summary,
                    config.memoryLimit,
                    config.docLimit,
                ),
                style = depthStyle,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = depthModifier,
            )
        }
    }
}

internal val RetrievalDepth.labelResource: StringResource
    get() = when (this) {
        RetrievalDepth.LEAN -> Res.string.settings_ia_depth_lean
        RetrievalDepth.BALANCED -> Res.string.settings_ia_depth_balanced
        RetrievalDepth.COMPREHENSIVE -> Res.string.settings_ia_depth_comprehensive
    }
