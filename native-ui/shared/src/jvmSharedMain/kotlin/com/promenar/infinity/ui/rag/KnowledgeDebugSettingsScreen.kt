package com.promenar.infinity.ui.rag

import com.promenar.infinity.ui.common.InfinityNoticeSource
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.promenar.infinity.data.rag.RagConfiguration
import com.promenar.infinity.resources.Res
import com.promenar.infinity.resources.common_btn_cancel
import com.promenar.infinity.resources.rag_advanced_edit_prompt
import com.promenar.infinity.resources.rag_advanced_extract_prompt_placeholder
import com.promenar.infinity.resources.rag_advanced_summary_template_title
import com.promenar.infinity.resources.rag_config_clear_all
import com.promenar.infinity.resources.rag_config_clear_message
import com.promenar.infinity.resources.rag_config_clear_vectors
import com.promenar.infinity.resources.rag_config_clear_with_kg
import com.promenar.infinity.resources.rag_config_summary_template_placeholder
import com.promenar.infinity.resources.settings_ia_advanced_collapsed_desc
import com.promenar.infinity.resources.settings_ia_advanced_footer
import com.promenar.infinity.resources.settings_ia_advanced_params
import com.promenar.infinity.resources.settings_ia_chunk_desc
import com.promenar.infinity.resources.settings_ia_chunk_notice_body
import com.promenar.infinity.resources.settings_ia_chunk_notice_title
import com.promenar.infinity.resources.settings_ia_chunk_overlap
import com.promenar.infinity.resources.settings_ia_chunk_size
import com.promenar.infinity.resources.settings_ia_debug_title
import com.promenar.infinity.resources.settings_ia_document_count
import com.promenar.infinity.resources.settings_ia_document_threshold
import com.promenar.infinity.resources.settings_ia_extraction_prompt
import com.promenar.infinity.resources.settings_ia_extraction_timeout
import com.promenar.infinity.resources.settings_ia_final_results
import com.promenar.infinity.resources.settings_ia_group_chunking
import com.promenar.infinity.resources.settings_ia_group_counts
import com.promenar.infinity.resources.settings_ia_group_graph_extraction
import com.promenar.infinity.resources.settings_ia_group_graph_retrieval
import com.promenar.infinity.resources.settings_ia_group_hybrid
import com.promenar.infinity.resources.settings_ia_group_rewrite
import com.promenar.infinity.resources.settings_ia_group_thresholds
import com.promenar.infinity.resources.settings_ia_index_section
import com.promenar.infinity.resources.settings_ia_keyword_weight
import com.promenar.infinity.resources.settings_ia_keyword_weight_desc
import com.promenar.infinity.resources.settings_ia_memory_chunk_size
import com.promenar.infinity.resources.settings_ia_memory_count
import com.promenar.infinity.resources.settings_ia_memory_threshold
import com.promenar.infinity.resources.settings_ia_prompt_custom
import com.promenar.infinity.resources.settings_ia_prompt_default
import com.promenar.infinity.resources.settings_ia_reindex_all
import com.promenar.infinity.resources.settings_ia_reindex_all_desc
import com.promenar.infinity.resources.settings_ia_reindex_empty
import com.promenar.infinity.resources.settings_ia_reindex_submitted
import com.promenar.infinity.resources.settings_ia_rerank_batch
import com.promenar.infinity.resources.settings_ia_rerank_candidates
import com.promenar.infinity.resources.settings_ia_rerank_no_model
import com.promenar.infinity.resources.settings_ia_retrieval_section
import com.promenar.infinity.resources.settings_ia_rewrite_variants
import com.promenar.infinity.resources.settings_ia_rewrite_variants_desc
import com.promenar.infinity.resources.settings_ia_summary_prompt
import com.promenar.infinity.resources.settings_ia_vector_chunks
import com.promenar.infinity.resources.settings_ia_vector_stats
import com.promenar.infinity.resources.settings_ia_vector_weight
import com.promenar.infinity.ui.common.InfinityConfirmDialog
import com.promenar.infinity.ui.common.InfinityNoticeSeverity
import com.promenar.infinity.ui.common.InfinityNumericSetting
import com.promenar.infinity.ui.common.InfinitySettingsExpandableRow
import com.promenar.infinity.ui.common.InfinitySettingsItem
import com.promenar.infinity.ui.common.InfinitySettingsPageLayout
import com.promenar.infinity.ui.common.InfinitySettingsSection
import com.promenar.infinity.ui.common.InfinitySettingsSubheader
import com.promenar.infinity.ui.common.InfinitySnackbar
import com.promenar.infinity.ui.common.InfinitySnackbarData
import com.promenar.infinity.ui.common.InfinityStripActionButton
import com.promenar.infinity.ui.common.InfinityValueRow
import com.promenar.infinity.ui.common.LocalInfinityHaptics
import com.promenar.infinity.ui.common.LocalInfinityNoticeController
import com.promenar.infinity.ui.common.SnackbarType
import com.promenar.infinity.ui.common.UnifiedPromptEditor
import com.promenar.infinity.ui.settings.ProviderSettingsViewModel
import com.promenar.infinity.ui.settings.rememberAppDisplayLocale
import com.promenar.infinity.ui.theme.InfinityShapeTokens
import com.promenar.infinity.ui.theme.InfinitySpacing
import com.promenar.infinity.ui.theme.infinityDomainColors
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.getPluralString
import org.jetbrains.compose.resources.getString
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/**
 * 调试与高级：分块改动后的重建提示（A2）、索引数据（向量统计、全部重新向量化 A4、清除向量），
 * 以及收起的高级参数（A1，七组原始检索参数，不记住展开状态）。
 */
@Composable
fun KnowledgeDebugSettingsScreen(
    viewModel: RagViewModel,
    providerSettingsViewModel: ProviderSettingsViewModel,
    onNavigateBack: () -> Unit,
    onOpenVectorStats: () -> Unit = {},
) {
    val rerankModelId by providerSettingsViewModel.rerankModelId.collectAsState()
    KnowledgeDebugSettingsScreen(
        viewModel = viewModel,
        rerankAvailable = rerankModelId.isNotBlank(),
        onNavigateBack = onNavigateBack,
        onOpenVectorStats = onOpenVectorStats,
    )
}

/** 显式注入重排模型可用状态的跨端入口。 */
@Composable
fun KnowledgeDebugSettingsScreen(
    viewModel: RagViewModel,
    rerankAvailable: Boolean,
    onNavigateBack: () -> Unit,
    onOpenVectorStats: () -> Unit = {},
) {
    val config by viewModel.config.collectAsState()
    val indexed by viewModel.indexedChunkSettings.collectAsState()
    val vectorStats by viewModel.vectorStats.collectAsState()
    val globalNotice = LocalInfinityNoticeController.current
    val snackbarHost = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    Box(Modifier.fillMaxSize()) {
        KnowledgeDebugSettingsContent(
            state = KnowledgeDebugSettingsState(
                config = config,
                indexedChunkSettings = indexed,
                vectorCount = vectorStats?.total ?: 0,
                rerankAvailable = rerankAvailable,
            ),
            actions = KnowledgeDebugSettingsActions(
                onBack = onNavigateBack,
                onOpenVectorStats = onOpenVectorStats,
                onReindexAll = {
                    viewModel.reindexAllDocuments { submitted ->
                        scope.launch {
                            val message = if (submitted == 0) {
                                getString(Res.string.settings_ia_reindex_empty)
                            } else {
                                getPluralString(Res.plurals.settings_ia_reindex_submitted, submitted, submitted)
                            }
                            if (globalNotice != null) {
                                globalNotice.show(
                                    severity = if (submitted == 0) InfinityNoticeSeverity.INFO else InfinityNoticeSeverity.SUCCESS,
                                    message = message,
                                    source = InfinityNoticeSource.LIBRARY,
                                )
                            } else {
                                snackbarHost.showSnackbar(message)
                            }
                        }
                    }
                },
                onClearVectors = viewModel::clearAllVectors,
                onConfigChanged = { transform -> viewModel.updateConfig(transform) },
            ),
        )
        if (globalNotice == null) {
            SnackbarHost(
                hostState = snackbarHost,
                modifier = Modifier.align(Alignment.BottomCenter).navigationBarsPadding(),
            ) { data -> InfinitySnackbar(InfinitySnackbarData(data.visuals.message, SnackbarType.SUCCESS)) }
        }
    }
}

internal data class KnowledgeDebugSettingsState(
    val config: RagConfiguration,
    val indexedChunkSettings: ChunkSettings? = null,
    val vectorCount: Int = 0,
    val rerankAvailable: Boolean = true,
    /** 仅供预览与测试直接展开高级参数；页面本身每次进入都是收起的。 */
    val initiallyExpanded: Boolean = false,
) {
    val chunkSettingsChanged: Boolean get() = chunkSettingsChanged(config, indexedChunkSettings)
}

internal data class KnowledgeDebugSettingsActions(
    val onBack: () -> Unit = {},
    val onOpenVectorStats: () -> Unit = {},
    val onReindexAll: () -> Unit = {},
    val onClearVectors: (withGraph: Boolean) -> Unit = {},
    val onConfigChanged: (RagConfiguration.() -> RagConfiguration) -> Unit = {},
)

@Composable
internal fun KnowledgeDebugSettingsContent(
    state: KnowledgeDebugSettingsState,
    actions: KnowledgeDebugSettingsActions = KnowledgeDebugSettingsActions(),
) {
    val config = state.config
    var showClearDialog by remember { mutableStateOf(false) }
    var expanded by remember { mutableStateOf(state.initiallyExpanded) }
    var showSummaryEditor by remember { mutableStateOf(false) }
    var showExtractionPromptEditor by remember { mutableStateOf(false) }

    InfinitySettingsPageLayout(
        title = stringResource(Res.string.settings_ia_debug_title),
        onBack = actions.onBack,
    ) { contentPadding ->
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(contentPadding)
                .testTag("kb_debug_content"),
            verticalArrangement = Arrangement.spacedBy(0.dp),
        ) {
            if (state.chunkSettingsChanged) {
                ChunkChangedNotice(vectorCount = state.vectorCount, onReindex = actions.onReindexAll)
            }

            InfinitySettingsSection(
                title = stringResource(Res.string.settings_ia_index_section),
                ordinal = 1,
            ) {
                InfinityValueRow(
                    title = stringResource(Res.string.settings_ia_vector_stats),
                    value = pluralStringResource(Res.plurals.settings_ia_vector_chunks, state.vectorCount, state.vectorCount),
                    icon = Icons.Rounded.Storage,
                    onClick = actions.onOpenVectorStats,
                    modifier = Modifier.testTag("kb_debug_vector_stats_row"),
                )
                InfinitySettingsItem(
                    icon = Icons.Rounded.Refresh,
                    title = stringResource(Res.string.settings_ia_reindex_all),
                    subtitle = stringResource(Res.string.settings_ia_reindex_all_desc),
                    onClick = actions.onReindexAll,
                    modifier = Modifier.testTag("kb_debug_reindex_row"),
                )
                InfinitySettingsItem(
                    icon = Icons.Rounded.Delete,
                    title = stringResource(Res.string.rag_config_clear_vectors),
                    titleColor = MaterialTheme.colorScheme.error,
                    onClick = { showClearDialog = true },
                    modifier = Modifier.testTag("rag_global_clear_action"),
                )
            }

            InfinitySettingsSection(
                title = stringResource(Res.string.settings_ia_retrieval_section),
                ordinal = 2,
                footer = stringResource(Res.string.settings_ia_advanced_footer),
            ) {
                InfinitySettingsExpandableRow(
                    title = stringResource(Res.string.settings_ia_advanced_params),
                    subtitle = if (expanded) null else stringResource(Res.string.settings_ia_advanced_collapsed_desc),
                    icon = Icons.Rounded.Tune,
                    expanded = expanded,
                    onExpandedChange = { expanded = it },
                    modifier = Modifier.testTag("kb_debug_advanced_row"),
                ) {
                    AdvancedParameterRows(
                        config = config,
                        rerankAvailable = state.rerankAvailable,
                        onConfigChanged = actions.onConfigChanged,
                        onEditSummaryPrompt = { showSummaryEditor = true },
                        onEditExtractionPrompt = { showExtractionPromptEditor = true },
                    )
                }
            }

            Spacer(modifier = Modifier.height(40.dp))
        }
    }

    if (showClearDialog) {
        ClearVectorsDialog(
            onDismiss = { showClearDialog = false },
            onConfirm = { withGraph ->
                actions.onClearVectors(withGraph)
                showClearDialog = false
            },
        )
    }

    UnifiedPromptEditor(
        show = showSummaryEditor,
        onDismiss = { showSummaryEditor = false },
        initialText = config.summaryTemplate,
        title = stringResource(Res.string.rag_advanced_summary_template_title),
        onSave = { text ->
            runCatching {
                actions.onConfigChanged { copy(summaryTemplate = text.ifBlank { RagConfiguration().summaryTemplate }) }
            }
        },
        placeholder = stringResource(Res.string.rag_config_summary_template_placeholder),
    )

    UnifiedPromptEditor(
        show = showExtractionPromptEditor,
        onDismiss = { showExtractionPromptEditor = false },
        initialText = config.kgExtractionPrompt ?: "",
        title = stringResource(Res.string.rag_advanced_edit_prompt),
        onSave = { text ->
            runCatching { actions.onConfigChanged { copy(kgExtractionPrompt = text.ifBlank { null }) } }
        },
        placeholder = stringResource(Res.string.rag_advanced_extract_prompt_placeholder),
    )
}

/** 页顶警示条：当前分块参数与已建索引不同（A2），采用低饱和警示微染 + 0.75dp 发丝线规范。 */
@Composable
private fun ChunkChangedNotice(vectorCount: Int, onReindex: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val domain = MaterialTheme.infinityDomainColors
    val dark = domain.isDark
    val accent = domain.warning
    val fill = accent.copy(alpha = if (dark) 0.11f else 0.07f)
    val border = accent.copy(alpha = if (dark) 0.28f else 0.24f)
    val locale = rememberAppDisplayLocale()
    val formattedCount = remember(vectorCount, locale) { String.format(locale, "%,d", vectorCount) }
    val fontScale = LocalDensity.current.fontScale
    val reindexAction: @Composable (Modifier) -> Unit = { actionModifier ->
        InfinityStripActionButton(
            text = stringResource(Res.string.settings_ia_reindex_all),
            onClick = onReindex,
            emphasized = true,
            accentOverride = accent,
            modifier = actionModifier.testTag("kb_debug_chunk_notice_reindex"),
        )
    }
    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
        // 页面外侧左右各有 16dp 边距，容器宽度 < 368dp 等价于 400dp 屏幕断点。
        val stackAction = fontScale >= 1.3f && maxWidth < 368.dp
        val stripModifier = Modifier
            .fillMaxWidth()
            .padding(bottom = InfinitySpacing.SectionGap)
            .background(fill, InfinityShapeTokens.Medium)
            .border(0.75.dp, border, InfinityShapeTokens.Medium)
            .semantics { liveRegion = LiveRegionMode.Polite }
            .padding(horizontal = 12.dp, vertical = 10.dp)
            .testTag("kb_debug_chunk_notice")
        if (stackAction) {
            Column(
                modifier = stripModifier,
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        Icons.Rounded.WarningAmber,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.padding(top = 2.dp).size(17.dp),
                    )
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = stringResource(Res.string.settings_ia_chunk_notice_title),
                            style = MaterialTheme.typography.titleSmall,
                            color = scheme.onSurface,
                        )
                        Text(
                            text = stringResource(Res.string.settings_ia_chunk_notice_body, formattedCount),
                            style = MaterialTheme.typography.bodySmall,
                            color = scheme.onSurfaceVariant,
                        )
                    }
                }
                reindexAction(Modifier.align(Alignment.End))
            }
        } else {
            Row(
                modifier = stripModifier,
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    Icons.Rounded.WarningAmber,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(17.dp),
                )
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = stringResource(Res.string.settings_ia_chunk_notice_title),
                        style = MaterialTheme.typography.titleSmall,
                        color = scheme.onSurface,
                    )
                    Text(
                        text = stringResource(Res.string.settings_ia_chunk_notice_body, formattedCount),
                        style = MaterialTheme.typography.bodySmall,
                        color = scheme.onSurfaceVariant,
                    )
                }
                reindexAction(Modifier)
            }
        }
    }
}

@Composable
private fun ColumnScope.AdvancedParameterRows(
    config: RagConfiguration,
    rerankAvailable: Boolean,
    onConfigChanged: (RagConfiguration.() -> RagConfiguration) -> Unit,
    onEditSummaryPrompt: () -> Unit,
    onEditExtractionPrompt: () -> Unit,
) {
    InfinitySettingsSubheader(stringResource(Res.string.settings_ia_group_chunking))
    InfinityNumericSetting(
        title = stringResource(Res.string.settings_ia_chunk_size),
        value = config.docChunkSize,
        spec = RetrievalSettingSpecs.globalChunkSize,
        onValueChange = { value -> onConfigChanged { copy(docChunkSize = value.toInt()) } },
        description = stringResource(Res.string.settings_ia_chunk_desc),
        modifier = Modifier.testTag("kb_debug_chunk_size"),
    )
    InfinityNumericSetting(
        title = stringResource(Res.string.settings_ia_chunk_overlap),
        value = config.chunkOverlap,
        spec = RetrievalSettingSpecs.globalChunkOverlap,
        onValueChange = { value -> onConfigChanged { copy(chunkOverlap = value.toInt()) } },
    )
    InfinityNumericSetting(
        title = stringResource(Res.string.settings_ia_memory_chunk_size),
        value = config.memoryChunkSize,
        spec = RetrievalSettingSpecs.globalMemoryChunkSize,
        onValueChange = { value -> onConfigChanged { copy(memoryChunkSize = value.toInt()) } },
    )
    InfinityValueRow(
        title = stringResource(Res.string.settings_ia_summary_prompt),
        value = stringResource(
            if (config.summaryTemplate == RagConfiguration().summaryTemplate) Res.string.settings_ia_prompt_default
            else Res.string.settings_ia_prompt_custom,
        ),
        onClick = onEditSummaryPrompt,
    )

    InfinitySettingsSubheader(stringResource(Res.string.settings_ia_group_counts))
    InfinityNumericSetting(
        title = stringResource(Res.string.settings_ia_memory_count),
        value = config.memoryLimit,
        spec = RetrievalSettingSpecs.globalMemoryLimit,
        onValueChange = { value -> onConfigChanged { copy(memoryLimit = value.toInt()) } },
    )
    InfinityNumericSetting(
        title = stringResource(Res.string.settings_ia_document_count),
        value = config.docLimit,
        spec = RetrievalSettingSpecs.globalDocLimit,
        onValueChange = { value -> onConfigChanged { copy(docLimit = value.toInt()) } },
    )
    InfinityNumericSetting(
        title = stringResource(Res.string.settings_ia_rerank_candidates),
        value = config.rerankTopK,
        spec = RetrievalSettingSpecs.globalRerankTopK,
        onValueChange = { value -> onConfigChanged { copy(rerankTopK = value.toInt()) } },
    )
    RetrievalStepperSetting(
        title = stringResource(Res.string.settings_ia_final_results),
        value = config.rerankFinalK,
        range = 1..20,
        onValueChange = { value -> onConfigChanged { copy(rerankFinalK = value) } },
    )
    InfinityNumericSetting(
        title = stringResource(Res.string.settings_ia_rerank_batch),
        value = config.rerankMaxPerCall,
        spec = RetrievalSettingSpecs.rerankMaxPerCall,
        onValueChange = { value -> onConfigChanged { copy(rerankMaxPerCall = value.toInt()) } },
        enabled = rerankAvailable,
        subtitle = if (rerankAvailable) null else stringResource(Res.string.settings_ia_rerank_no_model),
    )

    InfinitySettingsSubheader(stringResource(Res.string.settings_ia_group_thresholds))
    InfinityNumericSetting(
        title = stringResource(Res.string.settings_ia_memory_threshold),
        value = config.memoryThreshold,
        spec = RetrievalSettingSpecs.globalMemoryThreshold,
        onValueChange = { value -> onConfigChanged { copy(memoryThreshold = value.toFloat()) } },
    )
    InfinityNumericSetting(
        title = stringResource(Res.string.settings_ia_document_threshold),
        value = config.docThreshold,
        spec = RetrievalSettingSpecs.globalDocThreshold,
        onValueChange = { value -> onConfigChanged { copy(docThreshold = value.toFloat()) } },
    )

    InfinitySettingsSubheader(stringResource(Res.string.settings_ia_group_hybrid))
    InfinityNumericSetting(
        title = stringResource(Res.string.settings_ia_vector_weight),
        value = config.hybridAlpha.toString().toDouble() * 100.0,
        spec = RetrievalSettingSpecs.globalVectorWeight,
        onValueChange = { value -> onConfigChanged { copy(hybridAlpha = (value / 100).toFloat()) } },
        enabled = config.enableHybridSearch,
        modifier = Modifier.testTag("kb_debug_vector_weight"),
    )
    InfinityNumericSetting(
        title = stringResource(Res.string.settings_ia_keyword_weight),
        value = config.hybridBM25Boost,
        spec = RetrievalSettingSpecs.globalBm25Boost,
        onValueChange = { value -> onConfigChanged { copy(hybridBM25Boost = value.toFloat()) } },
        enabled = config.enableHybridSearch,
        description = stringResource(Res.string.settings_ia_keyword_weight_desc),
    )

    InfinitySettingsSubheader(stringResource(Res.string.settings_ia_group_rewrite))
    RetrievalStrategySetting(
        strategy = config.queryRewriteStrategy,
        onValueChange = { value -> onConfigChanged { copy(queryRewriteStrategy = value) } },
        enabled = config.enableQueryRewrite,
    )
    RetrievalStepperSetting(
        title = stringResource(Res.string.settings_ia_rewrite_variants),
        value = config.queryRewriteCount,
        range = 2..5,
        onValueChange = { value -> onConfigChanged { copy(queryRewriteCount = value) } },
        enabled = rewriteVariantsEnabled(config),
        modifier = Modifier.testTag("kb_debug_rewrite_variants"),
        description = stringResource(Res.string.settings_ia_rewrite_variants_desc),
    )

    InfinitySettingsSubheader(stringResource(Res.string.settings_ia_group_graph_retrieval))
    KgRetrievalRows(config, onConfigChanged)

    InfinitySettingsSubheader(stringResource(Res.string.settings_ia_group_graph_extraction))
    InfinityNumericSetting(
        title = stringResource(Res.string.settings_ia_extraction_timeout),
        value = config.kgExtractionTimeoutSeconds,
        spec = RetrievalSettingSpecs.extractionTimeout,
        onValueChange = { value -> onConfigChanged { copy(kgExtractionTimeoutSeconds = value.toInt()) } },
    )
    InfinityValueRow(
        title = stringResource(Res.string.settings_ia_extraction_prompt),
        value = stringResource(
            if (config.kgExtractionPrompt.isNullOrBlank()) Res.string.settings_ia_prompt_default else Res.string.settings_ia_prompt_custom,
        ),
        onClick = onEditExtractionPrompt,
    )
}

/** 清除向量：默认只清向量，可勾选同时清除知识图谱数据。 */
@Composable
private fun ClearVectorsDialog(onDismiss: () -> Unit, onConfirm: (withGraph: Boolean) -> Unit) {
    var clearWithGraph by remember { mutableStateOf(false) }
    val haptics = LocalInfinityHaptics.current
    InfinityConfirmDialog(
        modifier = Modifier.testTag("rag_global_clear_dialog"),
        onDismissRequest = onDismiss,
        title = stringResource(Res.string.rag_config_clear_vectors),
        message = stringResource(Res.string.rag_config_clear_message),
        confirmText = stringResource(Res.string.rag_config_clear_all),
        cancelText = stringResource(Res.string.common_btn_cancel),
        onConfirm = { onConfirm(clearWithGraph) },
        onCancel = onDismiss,
        isDestructive = true,
        confirmButtonModifier = Modifier.testTag("rag_global_clear_confirm"),
        content = {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = InfinitySpacing.MinimumTouchTarget)
                    .toggleable(
                        value = clearWithGraph,
                        onValueChange = {
                            haptics.toggle(it)
                            clearWithGraph = it
                        },
                        role = Role.Checkbox,
                    )
                    .testTag("rag_global_clear_graph_toggle"),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Checkbox(
                    checked = clearWithGraph,
                    onCheckedChange = null,
                    modifier = Modifier.testTag("rag_global_clear_graph_checkbox"),
                )
                Spacer(modifier = Modifier.width(InfinitySpacing.Small))
                Text(
                    text = stringResource(Res.string.rag_config_clear_with_kg),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f),
                )
            }
        },
    )
}
