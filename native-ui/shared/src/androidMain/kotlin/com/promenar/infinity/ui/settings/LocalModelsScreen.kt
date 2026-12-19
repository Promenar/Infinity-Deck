package com.promenar.infinity.ui.settings

import android.app.Application
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Hub
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.VerticalAlignTop
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import com.promenar.infinity.R
import com.promenar.infinity.data.local.inference.LocalModelOverride
import com.promenar.infinity.data.local.inference.LocalModelRevision
import com.promenar.infinity.data.local.inference.ModelDownloader
import com.promenar.infinity.data.local.inference.RecordingModelPackage
import com.promenar.infinity.data.local.inference.SlotState
import com.promenar.infinity.data.local.inference.SlotType
import com.promenar.infinity.data.local.inference.StoredModel
import com.promenar.infinity.data.local.inference.buildLocalModelInfo
import com.promenar.infinity.data.model.catalog.LocalModelPurpose
import com.promenar.infinity.data.model.catalog.LocalModelRecommendation
import com.promenar.infinity.data.model.catalog.LocalModelTier
import com.promenar.infinity.data.remote.protocol.ProtocolType
import com.promenar.infinity.domain.generation.GenerationFailureCode
import com.promenar.infinity.navigation.InfinityPageStack
import com.promenar.infinity.resources.Res
import com.promenar.infinity.resources.local_model_editor_delete_file
import com.promenar.infinity.resources.local_model_editor_file_info
import com.promenar.infinity.resources.local_model_editor_pin_recording
import com.promenar.infinity.resources.local_model_editor_pin_recording_desc
import com.promenar.infinity.resources.local_model_editor_section_local
import com.promenar.infinity.resources.local_model_editor_test_failed
import com.promenar.infinity.resources.local_model_editor_test_ok
import com.promenar.infinity.resources.local_model_editor_testing
import com.promenar.infinity.ui.common.BettboxListGroup
import com.promenar.infinity.ui.common.InfinityBottomSheet
import com.promenar.infinity.ui.common.InfinityButton
import com.promenar.infinity.ui.common.InfinityButtonSize
import com.promenar.infinity.ui.common.InfinityButtonVariant
import com.promenar.infinity.ui.common.InfinityCircularProgressIndicator
import com.promenar.infinity.ui.common.InfinityFilterChip
import com.promenar.infinity.ui.common.InfinityGroupDivider
import com.promenar.infinity.ui.common.InfinityIconButton
import com.promenar.infinity.ui.common.InfinityLinearProgressIndicator
import com.promenar.infinity.ui.common.InfinityMetaLine
import com.promenar.infinity.ui.common.InfinityOptionItem
import com.promenar.infinity.ui.common.InfinityOptionSectionHeader
import com.promenar.infinity.ui.common.InfinityPillButton
import com.promenar.infinity.ui.common.InfinityPillTone
import com.promenar.infinity.ui.common.InfinityPopoverAnchor
import com.promenar.infinity.ui.common.InfinityPopoverSpec
import com.promenar.infinity.ui.common.InfinitySettingsGroup
import com.promenar.infinity.ui.common.InfinitySettingsItem
import com.promenar.infinity.ui.common.InfinitySettingsPageLayout
import com.promenar.infinity.ui.common.InfinitySettingsRowLayout
import com.promenar.infinity.ui.common.InfinitySettingsSection
import com.promenar.infinity.ui.common.InfinitySheetHeight
import com.promenar.infinity.ui.common.InfinitySwitch
import com.promenar.infinity.ui.common.ModelBrandResolver
import com.promenar.infinity.ui.common.ModelBrandTile
import com.promenar.infinity.ui.common.SettingsSectionHeader
import com.promenar.infinity.ui.common.SettingsToggle
import com.promenar.infinity.ui.common.bettboxListGroupItem
import com.promenar.infinity.ui.common.brandAccentColor
import com.promenar.infinity.ui.common.infinityPopoverAnchor
import com.promenar.infinity.ui.common.rememberInfinityPopoverAnchor
import com.promenar.infinity.ui.theme.InfinityMotion
import com.promenar.infinity.ui.theme.InfinitySpacing
import com.promenar.infinity.ui.theme.rememberLastNonNull
import java.io.File
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource as composeStringResource

private enum class LocalRecommendedFilter(@param:StringRes val labelRes: Int) {
    ALL(R.string.local_models_filter_all),
    CHAT(R.string.local_models_filter_chat),
    EMBEDDING(R.string.local_models_filter_embedding),
    RERANK(R.string.local_models_filter_rerank),
}

@Composable
fun LocalModelsScreen(
    onNavigateBack: () -> Unit,
    viewModel: LocalModelsViewModel = viewModel(
        // 折叠时设置页会在两个导航宿主之间迁移，下载与导入交给 Activity 持有。
        viewModelStoreOwner = LocalActivity.current as ViewModelStoreOwner,
        factory = LocalModelsViewModel.factory(LocalContext.current.applicationContext as Application),
    ),
) {
    val availableModels by viewModel.availableModels.collectAsState()
    val modelsLoaded by viewModel.modelsLoaded.collectAsState()
    val engineEnabled by viewModel.isEngineEnabled.collectAsState()
    val autoLoadOnStartup by viewModel.autoLoadOnStartup.collectAsState()
    val mainSlot by viewModel.mainSlot.collectAsState()
    val embeddingSlot by viewModel.embeddingSlot.collectAsState()
    val rerankSlot by viewModel.rerankSlot.collectAsState()
    val isImporting by viewModel.isImporting.collectAsState()
    val pinned by viewModel.pinnedRevision.collectAsState()
    val savedSlotPaths by viewModel.savedSlotPaths.collectAsState()
    val modelError by viewModel.modelError.collectAsState()
    val download by viewModel.downloadState.collectAsState()
    val overrides by viewModel.overrides.collectAsState()
    val preferredRecordingModel by viewModel.preferredRecordingModel.collectAsState()
    val recommendations by viewModel.recommendations.collectAsState()
    val downloadsState by viewModel.downloadsState.collectAsState()
    val isRefreshingCatalog by viewModel.isRefreshingCatalog.collectAsState()
    val testState by viewModel.testState.collectAsState()

    val ggufPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) viewModel.importModel(uri)
    }

    LocalModelsScreenContent(
        availableModels = availableModels,
        engineEnabled = engineEnabled,
        autoLoadOnStartup = autoLoadOnStartup,
        mainSlot = mainSlot,
        embeddingSlot = embeddingSlot,
        rerankSlot = rerankSlot,
        isImporting = isImporting,
        gpuAvailable = viewModel.gpuAvailable,
        onNavigateBack = onNavigateBack,
        onImport = { ggufPickerLauncher.launch(arrayOf("*/*")) },
        onInstall = viewModel::installRecordingModel,
        onCancelInstall = viewModel::cancelDownload,
        onTogglePin = viewModel::toggleRevision,
        pinned = pinned,
        modelError = modelError,
        downloadProgress = download?.takeIf { it.isDownloading && it.totalBytes > 0 }
            ?.let { (it.downloadedBytes * 100 / it.totalBytes).toInt() },
        onEngineEnabledChange = viewModel::setEngineEnabled,
        onAutoLoadOnStartupChange = viewModel::setAutoLoadOnStartup,
        onLoadModel = viewModel::loadModel,
        onUnloadModel = viewModel::unloadModel,
        onDeleteModel = viewModel::deleteModel,
        formatFileSize = viewModel::formatFileSize,
        savedSlotPaths = savedSlotPaths,
        modelsLoaded = modelsLoaded,
        overrides = overrides,
        preferredRecordingModel = preferredRecordingModel,
        recommendations = recommendations,
        downloadsState = downloadsState,
        isRefreshingCatalog = isRefreshingCatalog,
        testState = testState,
        onDownloadRecommendation = viewModel::downloadRecommendation,
        onCancelRecommendation = viewModel::cancelRecommendationDownload,
        onRefreshCatalog = viewModel::refreshCatalog,
        onSetModelEnabled = viewModel::setModelEnabled,
        onUpdateOverride = viewModel::updateModelOverride,
        onSetPreferredRecordingModel = viewModel::setPreferredRecordingModel,
        onTestModel = viewModel::testLocalModel,
        onCancelTestModel = viewModel::cancelTestLocalModel,
        onClearTestState = viewModel::clearTestState,
    )
}

@Composable
internal fun LocalModelsScreenContent(
    availableModels: List<StoredModel> = emptyList(),
    engineEnabled: Boolean = false,
    autoLoadOnStartup: Boolean = false,
    mainSlot: SlotState = SlotState(),
    embeddingSlot: SlotState = SlotState(),
    rerankSlot: SlotState = SlotState(),
    isImporting: Boolean = false,
    gpuAvailable: Boolean = false,
    onNavigateBack: () -> Unit = {},
    onImport: () -> Unit = {},
    onEngineEnabledChange: (Boolean) -> Unit = {},
    onAutoLoadOnStartupChange: (Boolean) -> Unit = {},
    onLoadModel: (SlotType, String) -> Unit = { _, _ -> },
    onUnloadModel: (SlotType) -> Unit = {},
    onDeleteModel: (String) -> Unit = {},
    formatFileSize: (Long) -> String = { it.toString() },
    onInstall: (() -> Unit)? = null,
    onCancelInstall: () -> Unit = {},
    onTogglePin: ((String) -> Unit)? = null,
    pinned: LocalModelRevision? = null,
    modelError: Int? = null,
    downloadProgress: Int? = null,
    savedSlotPaths: Map<SlotType, String> = emptyMap(),
    modelsLoaded: Boolean = true,
    overrides: Map<String, LocalModelOverride> = emptyMap(),
    preferredRecordingModel: String? = null,
    recommendations: List<LocalModelRecommendation> = emptyList(),
    downloadsState: Map<String, ModelDownloader.DownloadState> = emptyMap(),
    isRefreshingCatalog: Boolean = false,
    testState: LocalModelTestState? = null,
    onDownloadRecommendation: ((LocalModelRecommendation) -> Unit)? = null,
    onCancelRecommendation: (String) -> Unit = {},
    onRefreshCatalog: (() -> Unit)? = null,
    onSetModelEnabled: ((String, Boolean) -> Unit)? = null,
    onUpdateOverride: ((LocalModelOverride) -> Unit)? = null,
    onSetPreferredRecordingModel: ((String?) -> Unit)? = null,
    onTestModel: ((StoredModel) -> Unit)? = null,
    onCancelTestModel: () -> Unit = {},
    onClearTestState: () -> Unit = {},
) {
    var openRole by rememberSaveable { mutableStateOf<SlotType?>(null) }
    var editingModelPath by rememberSaveable { mutableStateOf<String?>(null) }
    var selectedFilter by rememberSaveable { mutableStateOf(LocalRecommendedFilter.ALL) }
    val slotAnchors = mapOf(
        SlotType.MAIN to rememberInfinityPopoverAnchor(),
        SlotType.EMBEDDING to rememberInfinityPopoverAnchor(),
        SlotType.RERANK to rememberInfinityPopoverAnchor(),
    )
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val slots = mapOf(SlotType.MAIN to mainSlot, SlotType.EMBEDDING to embeddingSlot, SlotType.RERANK to rerankSlot)
    val modelByPath = remember(availableModels) { availableModels.associateBy(StoredModel::filePath) }
    val installedFileNames = remember(availableModels) {
        availableModels.mapTo(mutableSetOf()) { it.fileName.lowercase() }
    }
    val editingStoredModel = editingModelPath?.let(modelByPath::get)
    val useCatalogRecommendations = recommendations.isNotEmpty()
    val showLegacyDownload = !useCatalogRecommendations &&
        modelsLoaded &&
        onInstall != null &&
        availableModels.none { it.fileName == RecordingModelPackage.filename }
    val legacyDownloadRows = if (showLegacyDownload) 1 else 0
    val ownedRows = availableModels.size + legacyDownloadRows
    val filteredRecommendations = remember(recommendations, selectedFilter) {
        recommendations.filter { rec ->
            when (selectedFilter) {
                LocalRecommendedFilter.ALL -> true
                LocalRecommendedFilter.CHAT ->
                    LocalModelPurpose.CHAT in rec.purposes || LocalModelPurpose.RECORDING_ORGANIZE in rec.purposes
                LocalRecommendedFilter.EMBEDDING -> LocalModelPurpose.EMBEDDING in rec.purposes
                LocalRecommendedFilter.RERANK -> LocalModelPurpose.RERANK in rec.purposes
            }
        }
    }

    val pages = remember(editingStoredModel?.filePath) {
        listOfNotNull(editingStoredModel?.filePath)
    }

    InfinityPageStack(
        pages = pages,
        popped = if (pages.isNotEmpty()) emptyList() else null,
        onPop = {
            editingModelPath = null
            onClearTestState()
        },
        modifier = Modifier.fillMaxSize(),
    ) { stack ->
        val activeEditPath = stack.lastOrNull()
        val activeEditModel = activeEditPath?.let(modelByPath::get)
        if (activeEditModel != null) {
            val ov = overrides[activeEditModel.fileName]
            val activeSlot = slots.values.firstOrNull {
                it.isLoaded && (it.modelPath == activeEditModel.filePath || it.modelName == activeEditModel.fileName)
            }
            val modelInfo = remember(activeEditModel, ov, activeSlot, engineEnabled) {
                buildLocalModelInfo(
                    stored = activeEditModel,
                    override = ov,
                    loadedSlot = activeSlot,
                    localInferenceAvailable = true,
                    localModelsEnabled = true,
                ).copy(enabled = ov?.enabled ?: true)
            }
            val modelTest = testState?.takeIf { it.fileName == activeEditModel.fileName }
            val editorTestState = when {
                modelTest == null -> ModelTestState.Idle
                modelTest.running -> ModelTestState.Testing
                modelTest.success -> ModelTestState.Success(latencyMs = modelTest.latencyMs ?: 0L)
                else -> ModelTestState.Error(GenerationFailureCode.UNKNOWN)
            }
            val testStatusOverride = when {
                modelTest == null -> null
                modelTest.running -> composeStringResource(Res.string.local_model_editor_testing)
                modelTest.success -> composeStringResource(Res.string.local_model_editor_test_ok, modelTest.message)
                else -> composeStringResource(Res.string.local_model_editor_test_failed, modelTest.message)
            }
            val isChatOrReasoning = modelInfo.type in setOf("chat", "reasoning")
            val isPreferredRecording = preferredRecordingModel == activeEditModel.fileName
            val isPinnedRevision = pinned?.path == activeEditModel.filePath
            val fileInfoSegments = remember(activeEditModel, pinned, formatFileSize) {
                buildList {
                    activeEditModel.architecture.takeIf { it.isNotBlank() }?.let(::add)
                    activeEditModel.quantization.takeIf { it.isNotBlank() && it != "Unknown" }?.let(::add)
                    add(formatFileSize(activeEditModel.sizeBytes))
                    if (isPinnedRevision && pinned != null) {
                        val sha = pinned.sha256
                        if (sha.length > 10) add("SHA-256 ${sha.take(4)}…${sha.takeLast(4)}")
                    }
                }
            }

            ModelEditorScreen(
                model = modelInfo,
                testState = editorTestState,
                onClose = {
                    editingModelPath = null
                    onClearTestState()
                },
                onUpdate = { updated ->
                    onUpdateOverride?.invoke(
                        LocalModelOverride(
                            fileName = activeEditModel.fileName,
                            displayName = updated.name.takeIf(String::isNotBlank),
                            type = updated.type,
                            contextLength = updated.contextLength,
                            maxOutputTokens = updated.maxOutputTokens,
                            capabilities = updated.capabilities,
                            reasoningConfig = updated.reasoningConfig,
                            enabled = ov?.enabled ?: true,
                            catalogId = ov?.catalogId,
                        ),
                    )
                },
                onTest = { onTestModel?.invoke(activeEditModel) },
                onCancel = onCancelTestModel,
                onDelete = {
                    editingModelPath = null
                    onClearTestState()
                    onDeleteModel(activeEditModel.filePath)
                },
                onToggle = if (onSetModelEnabled != null) {
                    { onSetModelEnabled(activeEditModel.fileName, !(ov?.enabled ?: true)) }
                } else {
                    null
                },
                providerProtocolType = ProtocolType.Local,
                deleteButtonLabel = composeStringResource(Res.string.local_model_editor_delete_file),
                testStatusOverride = testStatusOverride,
                localSectionContent = {
                    InfinitySettingsSection(
                        title = composeStringResource(Res.string.local_model_editor_section_local),
                        typographicFooter = true,
                    ) {
                        InfinitySettingsItem(
                            title = composeStringResource(Res.string.local_model_editor_file_info),
                            subtitleSegments = fileInfoSegments,
                            icon = Icons.Rounded.Storage,
                            onClick = {},
                        )
                        if (isChatOrReasoning && onSetPreferredRecordingModel != null) {
                            InfinityGroupDivider()
                            SettingsToggle(
                                title = composeStringResource(Res.string.local_model_editor_pin_recording),
                                description = composeStringResource(Res.string.local_model_editor_pin_recording_desc),
                                icon = Icons.Rounded.PushPin,
                                checked = isPreferredRecording,
                                onCheckedChange = { checked ->
                                    onSetPreferredRecordingModel(if (checked) activeEditModel.fileName else null)
                                },
                            )
                        }
                        if (isPinnedRevision && onTogglePin != null) {
                            InfinityGroupDivider()
                            InfinitySettingsItem(
                                title = stringResource(R.string.local_models_unpin),
                                subtitle = pinned?.sha256?.take(12),
                                icon = Icons.Rounded.PushPin,
                                onClick = { onTogglePin(activeEditModel.filePath) },
                            )
                        }
                    }
                },
            )
        } else {
            val scheme = MaterialTheme.colorScheme
            InfinitySettingsPageLayout(
                title = stringResource(R.string.local_models_title),
                onBack = onNavigateBack,
            ) { padding ->
                LazyColumn(state = listState, modifier = Modifier.fillMaxWidth(), contentPadding = padding) {
                    // Section 1: 本地推理引擎
                    item(key = "engine") {
                        val topFooter = if (engineEnabled) {
                            stringResource(R.string.local_models_engine_on_demand_footer)
                        } else {
                            null
                        }
                        InfinitySettingsGroup(footer = topFooter) {
                            SettingsToggle(
                                title = stringResource(R.string.local_models_inference),
                                description = stringResource(
                                    if (gpuAvailable) R.string.local_models_backend_gpu else R.string.local_models_backend_cpu,
                                ),
                                icon = Icons.Rounded.Memory,
                                checked = engineEnabled,
                                onCheckedChange = onEngineEnabledChange,
                            )
                            HorizontalDivider()
                            SettingsToggle(
                                title = stringResource(R.string.local_models_auto_load_on_startup),
                                description = stringResource(
                                    if (autoLoadOnStartup) R.string.local_models_auto_load_on_startup_on
                                    else R.string.local_models_auto_load_on_startup_off,
                                ),
                                icon = Icons.Rounded.RestartAlt,
                                checked = autoLoadOnStartup,
                                enabled = engineEnabled,
                                descriptionMaxLines = 1,
                                onCheckedChange = onAutoLoadOnStartupChange,
                            )
                        }
                    }

                    // Section 2: 本机模型（点击进入统一 ModelEditorScreen，右侧开关开放至对话与剧场）
                    item(key = "owned_header") {
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .padding(start = InfinitySpacing.RowHorizontal, bottom = InfinitySpacing.SectionHeaderBottom),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            SettingsSectionHeader(
                                title = stringResource(R.string.local_models_section_installed),
                                modifier = Modifier.weight(1f),
                            )
                            InfinityButton(
                                onClick = onImport,
                                variant = InfinityButtonVariant.Surface,
                                size = InfinityButtonSize.Compact,
                                enabled = !isImporting,
                                modifier = Modifier.padding(end = InfinitySpacing.Small),
                            ) {
                                val contentColor = LocalContentColor.current
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(InfinitySpacing.XSmall),
                                ) {
                                    if (isImporting) {
                                        InfinityCircularProgressIndicator(
                                            modifier = Modifier.size(16.dp),
                                            strokeWidth = 2.dp,
                                            color = contentColor,
                                            trackColor = contentColor.copy(alpha = 0.28f),
                                        )
                                    } else {
                                        Icon(
                                            imageVector = Icons.Rounded.Add,
                                            contentDescription = null,
                                            tint = contentColor,
                                            modifier = Modifier.size(16.dp),
                                        )
                                    }
                                    Text(
                                        text = stringResource(
                                            if (isImporting) R.string.local_models_importing else R.string.local_models_import_short,
                                        ),
                                        style = MaterialTheme.typography.labelLarge.copy(fontSize = 13.sp),
                                        fontWeight = FontWeight.Medium,
                                        color = contentColor,
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }
                    }

                    if (showLegacyDownload) {
                        item(key = "download") {
                            Column(Modifier.bettboxListGroupItem(0, ownedRows.coerceAtLeast(1))) {
                                RecordingModelDownloadRow(downloadProgress, !isImporting, formatFileSize, onInstall ?: {}, onCancelInstall)
                            }
                        }
                    }

                    itemsIndexed(availableModels, key = { _, model -> model.id }) { index, model ->
                        val ov = overrides[model.fileName]
                        val activeSlot = slots.values.firstOrNull {
                            it.isLoaded && (it.modelPath == model.filePath || it.modelName == model.fileName)
                        }
                        val info = remember(model, ov, activeSlot) {
                            buildLocalModelInfo(
                                stored = model,
                                override = ov,
                                loadedSlot = activeSlot,
                                localInferenceAvailable = true,
                                localModelsEnabled = true,
                            )
                        }
                        val isEnabled = ov?.enabled ?: true
                        val isLoaded = engineEnabled && activeSlot?.isLoaded == true
                        val typeLabel = stringResource(localTypeLabelRes(info.type))
                        val subtitleSegments = buildList {
                            add(typeLabel)
                            add(formatFileSize(model.sizeBytes))
                            model.quantization.takeIf { it.isNotBlank() && it != "Unknown" }?.let(::add)
                            if (info.contextLength > 0) add(formatTokenShort(info.contextLength))
                        }
                        val brandKey = remember(info.name, model.architecture, ov?.catalogId) {
                            ModelBrandResolver.brandKey(ov?.catalogId ?: info.name, model.architecture)
                        }
                        val fallbackIcon = localTypeIcon(info.type)

                        Column(Modifier.bettboxListGroupItem(index + legacyDownloadRows, ownedRows)) {
                            if (showLegacyDownload || index > 0) HorizontalDivider()
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 66.dp)
                                    .then(
                                        if (onUpdateOverride != null) {
                                            Modifier.clickable(role = Role.Button) {
                                                onClearTestState()
                                                editingModelPath = model.filePath
                                            }
                                        } else {
                                            Modifier
                                        },
                                    )
                                    .padding(horizontal = 14.dp, vertical = 10.dp)
                                    .testTag("local_model_row_${model.fileName}"),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                ModelBrandTile(
                                    modelId = if (brandKey != null) info.name else null,
                                    brandOverride = brandKey,
                                    fallbackIcon = fallbackIcon,
                                    size = 38.dp,
                                    shape = RoundedCornerShape(11.dp),
                                    withHairlineBorder = true,
                                )
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(3.dp),
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        Text(
                                            text = info.name,
                                            style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                                            color = scheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f, fill = false),
                                        )
                                        if (isLoaded) {
                                            LocalSoftTag(
                                                text = stringResource(R.string.local_models_badge_loaded),
                                                container = scheme.primaryContainer.copy(alpha = 0.65f),
                                                content = scheme.primary,
                                            )
                                        }
                                    }
                                    InfinityMetaLine(
                                        segments = subtitleSegments,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = scheme.onSurfaceVariant,
                                        maxLines = 2,
                                    )
                                }
                                if (onSetModelEnabled != null) {
                                    InfinitySwitch(
                                        checked = isEnabled,
                                        onCheckedChange = { checked -> onSetModelEnabled(model.fileName, checked) },
                                    )
                                }
                            }
                        }
                    }

                    item(key = "library_footer") {
                        val lastError = rememberLastNonNull(modelError)
                        Column(Modifier.fillMaxWidth()) {
                            AnimatedVisibility(
                                visible = modelError != null,
                                enter = InfinityMotion.expandIn,
                                exit = InfinityMotion.shrinkOut,
                            ) {
                                lastError?.let { err ->
                                    Text(
                                        stringResource(err),
                                        Modifier
                                            .padding(horizontal = InfinitySpacing.RowHorizontal)
                                            .padding(top = InfinitySpacing.FooterTop),
                                        color = scheme.error,
                                        style = MaterialTheme.typography.bodySmall,
                                    )
                                }
                            }
                            AnimatedVisibility(
                                visible = modelsLoaded && modelError == null && availableModels.isEmpty() && (!showLegacyDownload || downloadProgress == null),
                                enter = InfinityMotion.expandIn,
                                exit = InfinityMotion.shrinkOut,
                            ) {
                                BettboxListGroup(modifier = Modifier.padding(top = 4.dp)) {
                                    InfinitySettingsRowLayout(
                                        title = stringResource(R.string.local_models_empty_library),
                                        icon = Icons.Rounded.FolderOpen,
                                        titleMaxLines = 3,
                                    )
                                }
                            }
                            if (availableModels.isNotEmpty() && onUpdateOverride != null) {
                                Text(
                                    text = stringResource(R.string.local_models_section_installed_footer),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = scheme.onSurfaceVariant,
                                    modifier = Modifier
                                        .padding(horizontal = InfinitySpacing.RowHorizontal)
                                        .padding(top = InfinitySpacing.FooterTop),
                                )
                            }
                            Spacer(Modifier.height(InfinitySpacing.SectionGap))
                        }
                    }

                    // Section 3: 推荐下载（热更新签名目录 + 全部 / 对话 / 向量 / 重排 筛选）
                    if (useCatalogRecommendations) {
                        item(key = "recommended_section") {
                            Column(Modifier.fillMaxWidth()) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(start = InfinitySpacing.RowHorizontal, end = InfinitySpacing.Small, bottom = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    SettingsSectionHeader(
                                        title = stringResource(R.string.local_models_section_recommended),
                                        modifier = Modifier.weight(1f),
                                    )
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                                    ) {
                                        Text(
                                            text = stringResource(R.string.local_models_catalog_badge),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = scheme.onSurfaceVariant,
                                            maxLines = 1,
                                            softWrap = false,
                                        )
                                        if (onRefreshCatalog != null) {
                                            if (isRefreshingCatalog) {
                                                InfinityCircularProgressIndicator(
                                                    modifier = Modifier
                                                        .padding(10.dp)
                                                        .size(16.dp),
                                                    strokeWidth = 2.dp,
                                                )
                                            } else {
                                                InfinityIconButton(
                                                    icon = Icons.Rounded.Refresh,
                                                    contentDescription = stringResource(R.string.local_models_refresh_catalog),
                                                    onClick = onRefreshCatalog,
                                                )
                                            }
                                        }
                                    }
                                }

                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState())
                                        .padding(horizontal = InfinitySpacing.RowHorizontal)
                                        .padding(bottom = 10.dp),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    LocalRecommendedFilter.entries.forEach { filter ->
                                        InfinityFilterChip(
                                            selected = selectedFilter == filter,
                                            onClick = { selectedFilter = filter },
                                            label = {
                                                Text(
                                                    text = stringResource(filter.labelRes),
                                                    maxLines = 1,
                                                    softWrap = false,
                                                )
                                            },
                                        )
                                    }
                                }

                                InfinitySettingsGroup(
                                    footer = stringResource(R.string.local_models_section_recommended_footer),
                                ) {
                                    filteredRecommendations.forEachIndexed { idx, rec ->
                                        if (idx > 0) HorizontalDivider()
                                        val isInstalled = rec.filename.lowercase() in installedFileNames
                                        val recDownload = downloadsState[rec.id]
                                        val isDownloading = recDownload?.isDownloading == true
                                        val progressFraction = if (isDownloading && recDownload.totalBytes > 0L) {
                                            (recDownload.downloadedBytes.toFloat() / recDownload.totalBytes.toFloat()).coerceIn(0f, 1f)
                                        } else {
                                            null
                                        }
                                        RecommendedLocalModelRow(
                                            recommendation = rec,
                                            installed = isInstalled,
                                            downloading = isDownloading,
                                            downloadedBytes = recDownload?.downloadedBytes ?: 0L,
                                            progress = progressFraction,
                                            actionEnabled = !isImporting,
                                            formatFileSize = formatFileSize,
                                            onDownload = { onDownloadRecommendation?.invoke(rec) },
                                            onCancel = { onCancelRecommendation(rec.id) },
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Section 4: 运行槽位（对话 / 向量 / 重排）
                    item(key = "slots") {
                        SettingsSectionHeader(
                            stringResource(R.string.local_models_section_slots),
                            modifier = Modifier.padding(
                                start = InfinitySpacing.RowHorizontal,
                                bottom = InfinitySpacing.SectionHeaderBottom,
                            ),
                        )
                        InfinitySettingsGroup(
                            footer = if (!engineEnabled) stringResource(R.string.local_models_engine_disabled) else null,
                        ) {
                            slots.entries.forEachIndexed { index, (role, state) ->
                                if (index > 0) HorizontalDivider()
                                val savedPath = savedSlotPaths[role]
                                val slotAnchor = slotAnchors.getValue(role)
                                val assignedStored = modelByPath[state.modelPath]
                                    ?: savedPath?.let(modelByPath::get)
                                val assignedModelName = assignedStored?.let { stored ->
                                    overrides[stored.fileName]?.displayName?.takeIf(String::isNotBlank)
                                        ?: stored.displayName()
                                } ?: state.modelName.takeIf(String::isNotBlank)?.substringBeforeLast('.')
                                    ?: savedPath?.let { path -> File(path).nameWithoutExtension }
                                val subtitle = assignedModelName ?: stringResource(role.unassignedDescription)
                                val status = when {
                                    engineEnabled && state.isLoading -> R.string.shared_loading
                                    engineEnabled && state.isLoaded -> R.string.local_models_loaded
                                    savedPath != null -> R.string.local_models_saved_status
                                    else -> R.string.local_models_unassigned
                                }
                                InfinitySettingsItem(
                                    title = stringResource(role.slotTitle),
                                    subtitle = subtitle,
                                    icon = role.icon,
                                    singleLineTitle = true,
                                    subtitleMaxLines = 1,
                                    modifier = Modifier.infinityPopoverAnchor(slotAnchor),
                                    onClick = { if (!slotAnchor.consumeRecentDismiss()) openRole = role },
                                    trailingContent = {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Text(
                                                stringResource(status),
                                                style = MaterialTheme.typography.labelMedium,
                                                color = if (engineEnabled && state.isLoaded && !state.isLoading)
                                                    scheme.primary else scheme.onSurfaceVariant,
                                                maxLines = 1,
                                                softWrap = false,
                                            )
                                            Icon(
                                                Icons.Rounded.ChevronRight,
                                                null,
                                                Modifier
                                                    .padding(start = 4.dp)
                                                    .size(16.dp),
                                                tint = scheme.onSurfaceVariant,
                                            )
                                        }
                                    },
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    openRole?.let { role ->
        val state = slots.getValue(role)
        val models = availableModels.filter { it.supportsAssignment(role, overrides[it.fileName]) }
        AssignmentSheet(
            role = role,
            state = state,
            models = models,
            overrides = overrides,
            pinned = pinned.takeIf { role == SlotType.MAIN },
            engineEnabled = engineEnabled,
            importEnabled = !isImporting,
            formatFileSize = formatFileSize,
            anchor = slotAnchors.getValue(role),
            onClose = { openRole = null },
            onEnable = { onEngineEnabledChange(true) },
            onLoad = { onLoadModel(role, it) },
            onUnload = { onUnloadModel(role); openRole = null },
            onImport = { openRole = null; onImport() },
            onShowLibrary = { openRole = null; scope.launch { listState.animateScrollToItem(1) } },
        )
    }
}

@Composable
private fun RecommendedLocalModelRow(
    recommendation: LocalModelRecommendation,
    installed: Boolean,
    downloading: Boolean,
    downloadedBytes: Long,
    progress: Float?,
    actionEnabled: Boolean,
    formatFileSize: (Long) -> String,
    onDownload: () -> Unit,
    onCancel: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val lastProgress = rememberLastNonNull(progress)
    val isChatFamily = LocalModelPurpose.CHAT in recommendation.purposes ||
        LocalModelPurpose.RECORDING_ORGANIZE in recommendation.purposes
    val tierBadge: Pair<String, Boolean>? = when {
        isChatFamily && recommendation.tier == LocalModelTier.BALANCED ->
            stringResource(R.string.local_models_badge_recommended) to true
        isChatFamily && recommendation.tier == LocalModelTier.LIGHT ->
            stringResource(R.string.local_models_badge_light) to false
        else -> null
    }
    val capabilitySegments = buildList {
        when (recommendation.defaults.type.lowercase()) {
            "reasoning" -> {
                add(stringResource(R.string.local_models_type_chat_label))
                add(stringResource(R.string.local_models_type_reasoning_label))
            }
            "embedding" -> add(stringResource(R.string.local_models_type_embedding_label))
            "rerank" -> add(stringResource(R.string.local_models_type_rerank_label))
            else -> add(stringResource(R.string.local_models_type_chat_label))
        }
        add(formatFileSize(recommendation.bytes))
        add(recommendation.quantization)
    }
    val subtitleSegments = if (downloading) {
        listOf(
            stringResource(
                R.string.local_models_downloading_progress,
                formatFileSize(downloadedBytes),
                formatFileSize(recommendation.bytes),
            ),
        )
    } else {
        capabilitySegments
    }
    val brandKey = remember(recommendation.id, recommendation.family, recommendation.displayName) {
        ModelBrandResolver.brandKey(recommendation.family ?: recommendation.displayName, recommendation.family.orEmpty())
    }
    val fallbackIcon = localTypeIcon(recommendation.defaults.type)

    Column(Modifier.fillMaxWidth().animateContentSize(InfinityMotion.contentSizeSpec())) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 66.dp)
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            ModelBrandTile(
                modelId = if (brandKey != null) recommendation.displayName else null,
                brandOverride = brandKey,
                fallbackIcon = fallbackIcon,
                size = 38.dp,
                shape = RoundedCornerShape(11.dp),
                withHairlineBorder = true,
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = recommendation.displayName,
                        style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                        color = scheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    tierBadge?.let { (badgeText, primary) ->
                        LocalSoftTag(
                            text = badgeText,
                            container = if (primary) scheme.primaryContainer.copy(alpha = 0.72f) else scheme.surfaceContainerHighest,
                            content = if (primary) scheme.primary else scheme.onSurfaceVariant,
                        )
                    }
                }
                InfinityMetaLine(
                    segments = subtitleSegments,
                    style = MaterialTheme.typography.bodySmall,
                    color = scheme.onSurfaceVariant,
                    maxLines = 2,
                )
            }
            when {
                installed -> LocalSoftTag(
                    text = stringResource(R.string.local_models_badge_installed),
                    container = scheme.surfaceContainerHighest,
                    content = scheme.onSurfaceVariant,
                )
                downloading -> InfinityPillButton(
                    text = stringResource(R.string.common_btn_cancel),
                    onClick = onCancel,
                    tone = InfinityPillTone.NEUTRAL,
                    compact = true,
                )
                else -> InfinityPillButton(
                    text = stringResource(R.string.local_models_download),
                    onClick = onDownload,
                    tone = InfinityPillTone.PRIMARY,
                    enabled = actionEnabled,
                    compact = true,
                )
            }
        }
        AnimatedVisibility(
            visible = progress != null,
            enter = InfinityMotion.expandIn,
            exit = InfinityMotion.shrinkOut,
        ) {
            lastProgress?.let { shown ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 14.dp, end = 14.dp, bottom = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    InfinityLinearProgressIndicator(
                        progress = { shown },
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        text = stringResource(R.string.local_models_progress, (shown * 100f).toInt().coerceIn(0, 100)),
                        style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                        color = scheme.primary,
                        maxLines = 1,
                        softWrap = false,
                    )
                }
            }
        }
    }
}

@Composable
private fun LocalSoftTag(
    text: String,
    container: Color,
    content: Color,
) {
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = container,
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
            color = content,
            maxLines = 1,
            softWrap = false,
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
        )
    }
}

@Composable
private fun RecordingModelDownloadRow(
    progress: Int?,
    enabled: Boolean,
    formatFileSize: (Long) -> String,
    onInstall: () -> Unit,
    onCancel: () -> Unit,
) {
    val lastProgress = rememberLastNonNull(progress)
    Column(Modifier.animateContentSize(InfinityMotion.contentSizeSpec())) {
        InfinitySettingsRowLayout(
            title = RecordingModelPackage.displayName,
            icon = Icons.Rounded.Layers,
            singleLineTitle = true,
            subtitle = if (progress == null) stringResource(
                R.string.local_models_download_details,
                RecordingModelPackage.displayName,
                formatFileSize(RecordingModelPackage.bytes),
                RecordingModelPackage.quantization,
            ) else stringResource(R.string.local_models_downloading, RecordingModelPackage.displayName),
            subtitleMaxLines = 1,
            trailingContent = {
                AnimatedContent(
                    targetState = progress != null,
                    transitionSpec = { InfinityMotion.fadeThrough() },
                    label = "recording_model_download_action",
                ) { active ->
                    InfinityPillButton(
                        text = stringResource(if (!active) R.string.local_models_download else R.string.common_btn_cancel),
                        onClick = if (!active) onInstall else onCancel,
                        tone = if (!active) InfinityPillTone.PRIMARY else InfinityPillTone.NEUTRAL,
                        enabled = enabled || active,
                        compact = true,
                    )
                }
            },
        )
        AnimatedVisibility(
            visible = progress != null,
            enter = InfinityMotion.expandIn,
            exit = InfinityMotion.shrinkOut,
        ) {
            lastProgress?.let { shownProgress ->
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(
                            start = InfinitySpacing.RowHorizontal,
                            end = InfinitySpacing.RowHorizontal,
                            bottom = InfinitySpacing.Medium,
                        ),
                    horizontalArrangement = Arrangement.spacedBy(InfinitySpacing.Medium),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    InfinityLinearProgressIndicator(
                        progress = { shownProgress.coerceIn(0, 100) / 100f },
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        stringResource(R.string.local_models_progress, shownProgress),
                        style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                        softWrap = false,
                    )
                }
            }
        }
    }
}

@Composable
private fun AssignmentSheet(
    role: SlotType,
    state: SlotState,
    models: List<StoredModel>,
    overrides: Map<String, LocalModelOverride>,
    pinned: LocalModelRevision?,
    engineEnabled: Boolean,
    importEnabled: Boolean,
    formatFileSize: (Long) -> String,
    anchor: InfinityPopoverAnchor? = null,
    onClose: () -> Unit,
    onEnable: () -> Unit,
    onLoad: (String) -> Unit,
    onUnload: () -> Unit,
    onImport: () -> Unit,
    onShowLibrary: () -> Unit,
) {
    InfinityBottomSheet(
        show = true,
        onDismiss = onClose,
        title = stringResource(role.slotTitle),
        height = InfinitySheetHeight.Content,
        scrollContent = true,
        dragGesturesEnabled = false,
        popover = anchor?.let { InfinityPopoverSpec(it, width = 360.dp) },
    ) {
        val sheetPhase = when {
            !engineEnabled -> 0
            state.isLoading -> 1
            else -> 2
        }
        AnimatedContent(
            targetState = sheetPhase,
            transitionSpec = { InfinityMotion.fadeThrough() },
            label = "local_model_assignment_phase",
        ) { phase ->
            Column(Modifier.animateContentSize(InfinityMotion.contentSizeSpec())) {
                if (phase == 0) {
                    SheetHint(stringResource(R.string.local_models_engine_disabled))
                    InfinityOptionItem(
                        icon = Icons.Rounded.Memory,
                        title = stringResource(R.string.local_models_enable_engine),
                        onClick = onEnable,
                        role = Role.Button,
                    )
                } else if (phase == 1) {
                    InfinityLinearProgressIndicator(progress = { state.loadProgress }, modifier = Modifier.fillMaxWidth())
                    SheetHint(stringResource(R.string.shared_loading))
                } else {
                    if (state.error != null) SheetHint(stringResource(R.string.local_models_load_failed), error = true)
                    val options = models.filter { pinned == null || pinned.path == it.filePath }
                    if (options.isNotEmpty()) {
                        InfinityOptionSectionHeader(stringResource(R.string.local_models_available_models))
                        val pinnedLabel = stringResource(R.string.local_models_recording_pinned)
                        options.forEach { model ->
                            val isLoaded = state.isLoaded && model.filePath == state.modelPath
                            val label = overrides[model.fileName]?.displayName?.takeIf(String::isNotBlank)
                                ?: model.displayName()
                            val brand = ModelBrandResolver.brandKey(label, model.architecture)
                            val subtitleSegments = buildList {
                                addAll(model.specs(formatFileSize))
                                if (pinned?.path == model.filePath) add(pinnedLabel)
                            }
                            InfinityOptionItem(
                                icon = Icons.Rounded.Layers,
                                title = label,
                                subtitleSegments = subtitleSegments,
                                accentColor = brandAccentColor(brand),
                                selected = isLoaded,
                                onClick = {
                                    if (!isLoaded) onLoad(model.filePath)
                                    onClose()
                                },
                            )
                        }
                    }
                    if (state.isLoaded) {
                        InfinityOptionSectionHeader(stringResource(R.string.local_models_slot_actions))
                        InfinityOptionItem(
                            icon = Icons.Rounded.VerticalAlignTop,
                            title = stringResource(R.string.local_models_unload),
                            onClick = onUnload,
                            role = Role.Button,
                        )
                    }
                    if (options.isEmpty() && !state.isLoaded) {
                        SheetHint(
                            stringResource(
                                if (pinned == null) R.string.local_models_no_compatible else R.string.local_models_locked,
                            ),
                        )
                        val seeModelLibrary = role == SlotType.MAIN
                        InfinityOptionItem(
                            icon = if (seeModelLibrary) Icons.Rounded.Layers else Icons.Rounded.Add,
                            title = stringResource(
                                if (seeModelLibrary) R.string.local_models_show_library else R.string.local_models_import,
                            ),
                            onClick = if (seeModelLibrary) onShowLibrary else onImport,
                            enabled = seeModelLibrary || importEnabled,
                            role = Role.Button,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SheetHint(text: String, error: Boolean = false) {
    Text(
        text,
        Modifier.padding(vertical = InfinitySpacing.Small),
        style = MaterialTheme.typography.bodyMedium,
        color = if (error) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

private fun StoredModel.displayName(): String =
    modelName.takeIf(String::isNotBlank) ?: fileName.substringBeforeLast('.')

private fun StoredModel.specs(formatSize: (Long) -> String) = listOf(formatSize(sizeBytes), quantization, format)

@StringRes
private fun localTypeLabelRes(type: String): Int = when (type.lowercase()) {
    "reasoning" -> R.string.local_models_type_reasoning_label
    "embedding" -> R.string.local_models_type_embedding_label
    "rerank" -> R.string.local_models_type_rerank_label
    else -> R.string.local_models_type_chat_label
}

private fun localTypeIcon(type: String): ImageVector = when (type.lowercase()) {
    "embedding" -> Icons.Rounded.Hub
    "rerank" -> Icons.AutoMirrored.Rounded.Sort
    else -> Icons.Rounded.Memory
}

@get:StringRes
private val SlotType.slotTitle: Int get() = when (this) {
    SlotType.MAIN -> R.string.local_models_slot_chat_title
    SlotType.EMBEDDING -> R.string.local_models_slot_embedding_title
    SlotType.RERANK -> R.string.local_models_slot_rerank_title
}

@get:StringRes
private val SlotType.unassignedDescription: Int get() = when (this) {
    SlotType.MAIN -> R.string.local_models_slot_chat_unassigned
    SlotType.EMBEDDING -> R.string.local_models_slot_embedding_unassigned
    SlotType.RERANK -> R.string.local_models_slot_rerank_unassigned
}

private val SlotType.icon: ImageVector get() = when (this) {
    SlotType.MAIN -> Icons.Rounded.AutoAwesome
    SlotType.EMBEDDING -> Icons.Rounded.Hub
    SlotType.RERANK -> Icons.AutoMirrored.Rounded.Sort
}
