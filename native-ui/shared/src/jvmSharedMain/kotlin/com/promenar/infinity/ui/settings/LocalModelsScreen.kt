package com.promenar.infinity.ui.settings

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material.icons.rounded.AllInclusive
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.FileUpload
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Hub
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.TimerOff
import androidx.compose.material.icons.rounded.VerticalAlignTop
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.promenar.infinity.data.local.inference.BackendType
import com.promenar.infinity.data.local.inference.LocalHardwareSnapshot
import com.promenar.infinity.data.local.inference.LocalIdleUnloadTimeout
import com.promenar.infinity.data.local.inference.LocalModelOverride
import com.promenar.infinity.data.local.inference.LocalModelRevision
import com.promenar.infinity.data.local.inference.ModelDownloader
import com.promenar.infinity.data.local.inference.RecordingModelPackage
import com.promenar.infinity.data.local.inference.SlotState
import com.promenar.infinity.data.local.inference.SlotType
import com.promenar.infinity.data.local.inference.StoredModel
import com.promenar.infinity.data.local.inference.buildLocalModelInfo
import com.promenar.infinity.data.model.catalog.LocalModelBadge
import com.promenar.infinity.data.model.catalog.LocalModelPlatform
import com.promenar.infinity.data.model.catalog.LocalModelPurpose
import com.promenar.infinity.data.model.catalog.LocalModelRecommendation
import com.promenar.infinity.data.model.catalog.LocalModelTier
import com.promenar.infinity.data.model.catalog.findRecommendationByFilename
import com.promenar.infinity.data.model.catalog.orderedRecommendationsForPlatform
import com.promenar.infinity.data.remote.protocol.ProtocolType
import com.promenar.infinity.domain.generation.GenerationFailureCode
import com.promenar.infinity.navigation.InfinityPageStack
import com.promenar.infinity.resources.Res
import com.promenar.infinity.resources.common_btn_cancel
import com.promenar.infinity.resources.local_model_editor_delete_file
import com.promenar.infinity.resources.local_model_editor_file_info
import com.promenar.infinity.resources.local_model_editor_pin_recording
import com.promenar.infinity.resources.local_model_editor_pin_recording_desc
import com.promenar.infinity.resources.local_model_editor_section_local
import com.promenar.infinity.resources.local_model_editor_test_failed
import com.promenar.infinity.resources.local_model_editor_test_ok
import com.promenar.infinity.resources.local_model_editor_testing
import com.promenar.infinity.resources.local_models_add_vision
import com.promenar.infinity.resources.local_models_auto_load_on_startup
import com.promenar.infinity.resources.local_models_auto_load_on_startup_off
import com.promenar.infinity.resources.local_models_auto_load_on_startup_on
import com.promenar.infinity.resources.local_models_available_models
import com.promenar.infinity.resources.local_models_backend_cpu
import com.promenar.infinity.resources.local_models_backend_gpu
import com.promenar.infinity.resources.local_models_backend_metal_detail
import com.promenar.infinity.resources.local_models_badge_flagship
import com.promenar.infinity.resources.local_models_badge_installed
import com.promenar.infinity.resources.local_models_badge_light
import com.promenar.infinity.resources.local_models_badge_loaded
import com.promenar.infinity.resources.local_models_badge_metal_loaded
import com.promenar.infinity.resources.local_models_badge_moe
import com.promenar.infinity.resources.local_models_badge_recommended
import com.promenar.infinity.resources.local_models_badge_uncensored
import com.promenar.infinity.resources.local_models_badge_vision
import com.promenar.infinity.resources.local_models_catalog_badge
import com.promenar.infinity.resources.local_models_download
import com.promenar.infinity.resources.local_models_download_details
import com.promenar.infinity.resources.local_models_downloading
import com.promenar.infinity.resources.local_models_downloading_progress
import com.promenar.infinity.resources.local_models_downloading_stage_main
import com.promenar.infinity.resources.local_models_downloading_stage_vision
import com.promenar.infinity.resources.local_models_downloading_vision_only
import com.promenar.infinity.resources.local_models_empty_library
import com.promenar.infinity.resources.local_models_enable_engine
import com.promenar.infinity.resources.local_models_engine_disabled
import com.promenar.infinity.resources.local_models_filter_all
import com.promenar.infinity.resources.local_models_filter_chat
import com.promenar.infinity.resources.local_models_filter_embedding
import com.promenar.infinity.resources.local_models_filter_rerank
import com.promenar.infinity.resources.local_models_idle_unload_15m
import com.promenar.infinity.resources.local_models_idle_unload_30m
import com.promenar.infinity.resources.local_models_idle_unload_5m
import com.promenar.infinity.resources.local_models_idle_unload_60m
import com.promenar.infinity.resources.local_models_idle_unload_never
import com.promenar.infinity.resources.local_models_idle_unload_never_short
import com.promenar.infinity.resources.local_models_idle_unload_recommended
import com.promenar.infinity.resources.local_models_idle_unload_subtitle_resident
import com.promenar.infinity.resources.local_models_idle_unload_subtitle_timed
import com.promenar.infinity.resources.local_models_idle_unload_title
import com.promenar.infinity.resources.local_models_import
import com.promenar.infinity.resources.local_models_import_gguf
import com.promenar.infinity.resources.local_models_import_short
import com.promenar.infinity.resources.local_models_importing
import com.promenar.infinity.resources.local_models_inference
import com.promenar.infinity.resources.local_models_load_failed
import com.promenar.infinity.resources.local_models_loaded
import com.promenar.infinity.resources.local_models_locked
import com.promenar.infinity.resources.local_models_no_compatible
import com.promenar.infinity.resources.local_models_progress
import com.promenar.infinity.resources.local_models_projector_download_with_size
import com.promenar.infinity.resources.local_models_projector_hint_manual_only
import com.promenar.infinity.resources.local_models_projector_hint_with_rec
import com.promenar.infinity.resources.local_models_projector_import
import com.promenar.infinity.resources.local_models_projector_replace
import com.promenar.infinity.resources.local_models_projector_status_missing
import com.promenar.infinity.resources.local_models_projector_status_ready
import com.promenar.infinity.resources.local_models_projector_title
import com.promenar.infinity.resources.local_models_projector_unbind_only
import com.promenar.infinity.resources.local_models_projector_unbind_remove
import com.promenar.infinity.resources.local_models_ram_hint
import com.promenar.infinity.resources.local_models_ram_min_segment
import com.promenar.infinity.resources.local_models_recording_pinned
import com.promenar.infinity.resources.local_models_refresh_catalog
import com.promenar.infinity.resources.local_models_saved_status
import com.promenar.infinity.resources.local_models_section_installed
import com.promenar.infinity.resources.local_models_section_recommended
import com.promenar.infinity.resources.local_models_section_slots
import com.promenar.infinity.resources.local_models_shard_count
import com.promenar.infinity.resources.local_models_show_library
import com.promenar.infinity.resources.local_models_slot_actions
import com.promenar.infinity.resources.local_models_slot_chat_title
import com.promenar.infinity.resources.local_models_slot_chat_unassigned
import com.promenar.infinity.resources.local_models_slot_embedding_title
import com.promenar.infinity.resources.local_models_slot_embedding_unassigned
import com.promenar.infinity.resources.local_models_slot_rerank_title
import com.promenar.infinity.resources.local_models_slot_rerank_unassigned
import com.promenar.infinity.resources.local_models_title
import com.promenar.infinity.resources.local_models_type_chat_label
import com.promenar.infinity.resources.local_models_type_embedding_label
import com.promenar.infinity.resources.local_models_type_reasoning_label
import com.promenar.infinity.resources.local_models_type_rerank_label
import com.promenar.infinity.resources.local_models_unassigned
import com.promenar.infinity.resources.local_models_unload
import com.promenar.infinity.resources.local_models_unpin
import com.promenar.infinity.resources.local_models_vision_size_segment
import com.promenar.infinity.resources.shared_loading
import com.promenar.infinity.ui.common.BettboxListGroup
import com.promenar.infinity.ui.common.InfinityBottomSheet
import com.promenar.infinity.ui.common.InfinityButton
import com.promenar.infinity.ui.common.InfinityButtonGroup
import com.promenar.infinity.ui.common.InfinityButtonSize
import com.promenar.infinity.ui.common.InfinityButtonVariant
import com.promenar.infinity.ui.common.InfinityCircularProgressIndicator
import com.promenar.infinity.ui.common.InfinityDropdownMenu
import com.promenar.infinity.ui.common.InfinityFilterChip
import com.promenar.infinity.ui.common.InfinityGroupDivider
import com.promenar.infinity.ui.common.InfinityIconButton
import com.promenar.infinity.ui.common.InfinityLinearProgressIndicator
import com.promenar.infinity.ui.common.InfinityMenuDivider
import com.promenar.infinity.ui.common.InfinityMenuItem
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
import com.promenar.infinity.ui.common.infinityMenuHost
import com.promenar.infinity.ui.common.infinityPopoverAnchor
import com.promenar.infinity.ui.common.rememberInfinityPopoverAnchor
import com.promenar.infinity.ui.theme.InfinityMonospace
import com.promenar.infinity.ui.theme.InfinityMotion
import com.promenar.infinity.ui.theme.InfinitySpacing
import com.promenar.infinity.ui.theme.infinityDomainColors
import com.promenar.infinity.ui.theme.rememberLastNonNull
import java.io.File
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

internal data class LocalModelTestState(
    val fileName: String,
    val running: Boolean = false,
    val success: Boolean = false,
    val latencyMs: Long? = null,
    val message: String = "",
)

private enum class LocalRecommendedFilter(val labelRes: StringResource) {
    ALL(Res.string.local_models_filter_all),
    CHAT(Res.string.local_models_filter_chat),
    EMBEDDING(Res.string.local_models_filter_embedding),
    RERANK(Res.string.local_models_filter_rerank),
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
    modelErrorMessage: String? = null,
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
    hardwareProfile: LocalHardwareSnapshot? = null,
    isDesktopSurface: Boolean = false,
    projectorDownloadsState: Map<String, ModelDownloader.DownloadState> = emptyMap(),
    onDownloadProjector: ((LocalModelRecommendation) -> Unit)? = null,
    onCancelProjector: (String) -> Unit = {},
    onImportProjector: ((StoredModel) -> Unit)? = null,
    onRemoveProjector: ((StoredModel) -> Unit)? = null,
    idleUnloadTimeout: LocalIdleUnloadTimeout = LocalIdleUnloadTimeout.defaultFor(isDesktopSurface),
    onIdleUnloadTimeoutChange: (LocalIdleUnloadTimeout) -> Unit = {},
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
    val installedByFileName = remember(availableModels) {
        availableModels.associateBy { it.fileName.lowercase() }
    }
    val installedFileNames = installedByFileName.keys
    val editingStoredModel = editingModelPath?.let(modelByPath::get)
    val platformRecommendations = remember(recommendations, isDesktopSurface) {
        orderedRecommendationsForPlatform(
            recommendations = recommendations,
            platform = if (isDesktopSurface) LocalModelPlatform.DESKTOP else LocalModelPlatform.ANDROID,
        )
    }
    val useCatalogRecommendations = platformRecommendations.isNotEmpty()
    val showLegacyDownload = !useCatalogRecommendations &&
        modelsLoaded &&
        onInstall != null &&
        availableModels.none { it.fileName == RecordingModelPackage.filename }
    val legacyDownloadRows = if (showLegacyDownload) 1 else 0
    val ownedRows = availableModels.size + legacyDownloadRows
    val filteredRecommendations = remember(platformRecommendations, selectedFilter) {
        platformRecommendations.filter { rec ->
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
                modelTest.running -> stringResource(Res.string.local_model_editor_testing)
                modelTest.success -> stringResource(Res.string.local_model_editor_test_ok, modelTest.message)
                else -> stringResource(Res.string.local_model_editor_test_failed, modelTest.message)
            }
            val isChatOrReasoning = modelInfo.type in setOf("chat", "reasoning")
            val isPreferredRecording = preferredRecordingModel == activeEditModel.fileName
            val pinnedSha = pinned?.takeIf { it.path == activeEditModel.filePath }?.sha256
            val isPinnedRevision = pinnedSha != null
            val shardLabel = if (activeEditModel.shardCount > 1) {
                stringResource(Res.string.local_models_shard_count, activeEditModel.shardCount)
            } else {
                null
            }
            val fileInfoSegments = remember(activeEditModel, pinnedSha, formatFileSize, shardLabel) {
                buildList {
                    activeEditModel.architecture.takeIf { it.isNotBlank() }?.let(::add)
                    activeEditModel.quantization.takeIf { it.isNotBlank() && it != "Unknown" }?.let(::add)
                    add(formatFileSize(activeEditModel.sizeBytes))
                    shardLabel?.let(::add)
                    if (pinnedSha != null && pinnedSha.length > 10) {
                        add("SHA-256 ${pinnedSha.take(4)}…${pinnedSha.takeLast(4)}")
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
                            mmprojFileName = ov?.mmprojFileName,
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
                deleteButtonLabel = stringResource(Res.string.local_model_editor_delete_file),
                testStatusOverride = testStatusOverride,
                localSectionContent = {
                    InfinitySettingsSection(
                        title = stringResource(Res.string.local_model_editor_section_local),
                        typographicFooter = true,
                    ) {
                        InfinitySettingsItem(
                            title = stringResource(Res.string.local_model_editor_file_info),
                            subtitleSegments = fileInfoSegments,
                            icon = Icons.Rounded.Storage,
                            onClick = {},
                        )
                        if (isChatOrReasoning && (activeEditModel.hasVisionProjector || onImportProjector != null || onDownloadProjector != null)) {
                            val matchedRec = remember(recommendations, activeEditModel.fileName) {
                                findRecommendationByFilename(recommendations, activeEditModel.fileName)
                            }
                            val recommendedMmproj = matchedRec?.mmproj
                            val projectorDownload = recommendedMmproj?.let { spec ->
                                projectorDownloadsState[spec.filename]
                                    ?: projectorDownloadsState.entries.firstOrNull { (key, _) ->
                                        key.equals(spec.filename, ignoreCase = true)
                                    }?.value
                            }
                            val projectorSharedOnDisk = remember(availableModels, activeEditModel) {
                                val boundName = activeEditModel.mmprojFileName ?: return@remember false
                                availableModels.any { other ->
                                    other.fileName != activeEditModel.fileName &&
                                        other.mmprojFileName.equals(boundName, ignoreCase = true)
                                }
                            }
                            InfinityGroupDivider()
                            LocalVisionProjectorSettingsRow(
                                model = activeEditModel,
                                matchedRecommendation = matchedRec,
                                projectorDownload = projectorDownload,
                                sharedOnDisk = projectorSharedOnDisk,
                                actionEnabled = !isImporting,
                                isDesktopSurface = isDesktopSurface,
                                formatFileSize = formatFileSize,
                                onDownloadRecommended = matchedRec?.takeIf { it.mmproj != null && onDownloadProjector != null }?.let { rec ->
                                    { onDownloadProjector?.invoke(rec) }
                                },
                                onCancelDownload = recommendedMmproj?.let { spec ->
                                    { onCancelProjector(spec.filename) }
                                },
                                onImportProjector = onImportProjector?.let { callback ->
                                    { callback(activeEditModel) }
                                },
                                onRemoveProjector = onRemoveProjector?.let { callback ->
                                    { callback(activeEditModel) }
                                },
                            )
                        }
                        if (isChatOrReasoning && onSetPreferredRecordingModel != null) {
                            InfinityGroupDivider()
                            SettingsToggle(
                                title = stringResource(Res.string.local_model_editor_pin_recording),
                                description = stringResource(Res.string.local_model_editor_pin_recording_desc),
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
                                title = stringResource(Res.string.local_models_unpin),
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
            val hardwareRamGb = hardwareProfile?.totalRamGb ?: 0
            val engineDescription = when {
                isDesktopSurface && hardwareProfile != null && hardwareProfile.supportsGpuOffload && hardwareProfile.totalRamGb > 0 ->
                    stringResource(
                        Res.string.local_models_backend_metal_detail,
                        hardwareProfile.chipName ?: "Apple Silicon",
                        hardwareProfile.totalRamGb,
                    )
                gpuAvailable -> stringResource(Res.string.local_models_backend_gpu)
                else -> stringResource(Res.string.local_models_backend_cpu)
            }
            InfinitySettingsPageLayout(
                title = stringResource(Res.string.local_models_title),
                onBack = onNavigateBack,
            ) { padding ->
                LazyColumn(state = listState, modifier = Modifier.fillMaxWidth(), contentPadding = padding) {
                    // Section 1: 本地推理引擎
                    item(key = "engine") {
                        var idleMenuOpen by remember { mutableStateOf(false) }
                        LaunchedEffect(engineEnabled) {
                            if (!engineEnabled) idleMenuOpen = false
                        }
                        val recommendedIdleOption = LocalIdleUnloadTimeout.defaultFor(isDesktopSurface)
                        val idleValueText = when (idleUnloadTimeout) {
                            LocalIdleUnloadTimeout.MINUTES_5 -> stringResource(Res.string.local_models_idle_unload_5m)
                            LocalIdleUnloadTimeout.MINUTES_15 -> stringResource(Res.string.local_models_idle_unload_15m)
                            LocalIdleUnloadTimeout.MINUTES_30 -> stringResource(Res.string.local_models_idle_unload_30m)
                            LocalIdleUnloadTimeout.MINUTES_60 -> stringResource(Res.string.local_models_idle_unload_60m)
                            LocalIdleUnloadTimeout.NEVER -> stringResource(Res.string.local_models_idle_unload_never_short)
                        }
                        val idleSubtitle = stringResource(
                            if (idleUnloadTimeout == LocalIdleUnloadTimeout.NEVER) {
                                Res.string.local_models_idle_unload_subtitle_resident
                            } else {
                                Res.string.local_models_idle_unload_subtitle_timed
                            },
                        )
                        InfinitySettingsGroup {
                            SettingsToggle(
                                title = stringResource(Res.string.local_models_inference),
                                description = engineDescription,
                                icon = Icons.Rounded.Memory,
                                checked = engineEnabled,
                                onCheckedChange = onEngineEnabledChange,
                            )
                            HorizontalDivider()
                            SettingsToggle(
                                title = stringResource(Res.string.local_models_auto_load_on_startup),
                                description = stringResource(
                                    if (autoLoadOnStartup) Res.string.local_models_auto_load_on_startup_on
                                    else Res.string.local_models_auto_load_on_startup_off,
                                ),
                                icon = Icons.Rounded.RestartAlt,
                                checked = autoLoadOnStartup,
                                enabled = engineEnabled,
                                descriptionMaxLines = 1,
                                onCheckedChange = onAutoLoadOnStartupChange,
                            )
                            HorizontalDivider()
                            // 空闲自动卸载使用行尾紧贴下拉选单，点选即生效关闭。
                            InfinitySettingsItem(
                                icon = Icons.Rounded.TimerOff,
                                title = stringResource(Res.string.local_models_idle_unload_title),
                                subtitle = idleSubtitle,
                                enabled = engineEnabled,
                                onClick = { idleMenuOpen = true },
                                modifier = Modifier
                                    .semantics { stateDescription = idleValueText }
                                    .infinityMenuHost(active = idleMenuOpen)
                                    .testTag("local_models_idle_unload_picker"),
                                trailingContent = {
                                    Box {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(2.dp),
                                        ) {
                                            Text(
                                                text = idleValueText,
                                                style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
                                                color = scheme.onSurfaceVariant,
                                                maxLines = 1,
                                                softWrap = false,
                                            )
                                            Icon(
                                                imageVector = Icons.Rounded.ExpandMore,
                                                contentDescription = null,
                                                modifier = Modifier.size(18.dp),
                                                tint = scheme.onSurfaceVariant,
                                            )
                                        }
                                        InfinityDropdownMenu(
                                            expanded = idleMenuOpen,
                                            onDismissRequest = { idleMenuOpen = false },
                                            alignToAnchorEnd = true,
                                        ) {
                                            LocalIdleUnloadTimeout.entries.forEach { option ->
                                                if (option == LocalIdleUnloadTimeout.NEVER) {
                                                    InfinityMenuDivider()
                                                }
                                                val baseLabel = stringResource(
                                                    when (option) {
                                                        LocalIdleUnloadTimeout.MINUTES_5 -> Res.string.local_models_idle_unload_5m
                                                        LocalIdleUnloadTimeout.MINUTES_15 -> Res.string.local_models_idle_unload_15m
                                                        LocalIdleUnloadTimeout.MINUTES_30 -> Res.string.local_models_idle_unload_30m
                                                        LocalIdleUnloadTimeout.MINUTES_60 -> Res.string.local_models_idle_unload_60m
                                                        LocalIdleUnloadTimeout.NEVER -> Res.string.local_models_idle_unload_never
                                                    },
                                                )
                                                val optionLabel = if (option == recommendedIdleOption) {
                                                    stringResource(Res.string.local_models_idle_unload_recommended, baseLabel)
                                                } else {
                                                    baseLabel
                                                }
                                                InfinityMenuItem(
                                                    leadingIcon = {
                                                        Icon(
                                                            imageVector = if (option == LocalIdleUnloadTimeout.NEVER) {
                                                                Icons.Rounded.AllInclusive
                                                            } else {
                                                                Icons.Rounded.Schedule
                                                            },
                                                            contentDescription = null,
                                                            modifier = Modifier.size(18.dp),
                                                        )
                                                    },
                                                    text = {
                                                        Text(
                                                            text = optionLabel,
                                                            maxLines = 1,
                                                            softWrap = false,
                                                        )
                                                    },
                                                    selected = idleUnloadTimeout == option,
                                                    onClick = {
                                                        onIdleUnloadTimeoutChange(option)
                                                        idleMenuOpen = false
                                                    },
                                                    modifier = Modifier.testTag("local_models_idle_unload_${option.minutes}"),
                                                )
                                            }
                                        }
                                    }
                                },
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
                                title = stringResource(Res.string.local_models_section_installed),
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
                                            when {
                                                isImporting -> Res.string.local_models_importing
                                                isDesktopSurface -> Res.string.local_models_import_gguf
                                                else -> Res.string.local_models_import_short
                                            },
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
                        val shardText = if (model.shardCount > 1) {
                            stringResource(Res.string.local_models_shard_count, model.shardCount)
                        } else {
                            null
                        }
                        val subtitleSegments = buildList {
                            add(typeLabel)
                            add(formatFileSize(model.sizeBytes))
                            model.quantization.takeIf { it.isNotBlank() && it != "Unknown" }?.let(::add)
                            if (info.contextLength > 0) add(formatTokenShort(info.contextLength))
                            shardText?.let(::add)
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
                                            val loadedRes = if (isDesktopSurface && activeSlot?.backendType == BackendType.LLAMA_METAL) {
                                                Res.string.local_models_badge_metal_loaded
                                            } else {
                                                Res.string.local_models_badge_loaded
                                            }
                                            LocalSoftTag(
                                                text = stringResource(loadedRes),
                                                container = scheme.primaryContainer.copy(alpha = 0.65f),
                                                content = scheme.primary,
                                            )
                                        }
                                        if (info.capabilities.any { it.equals("vision", ignoreCase = true) }) {
                                            LocalSoftTag(
                                                text = stringResource(Res.string.local_models_badge_vision),
                                                container = scheme.secondaryContainer.copy(alpha = 0.72f),
                                                content = scheme.onSecondaryContainer,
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
                        val lastError = rememberLastNonNull(modelErrorMessage)
                        Column(Modifier.fillMaxWidth()) {
                            AnimatedVisibility(
                                visible = modelErrorMessage != null,
                                enter = InfinityMotion.expandIn,
                                exit = InfinityMotion.shrinkOut,
                            ) {
                                lastError?.let { err ->
                                    Text(
                                        err,
                                        Modifier
                                            .padding(horizontal = InfinitySpacing.RowHorizontal)
                                            .padding(top = InfinitySpacing.FooterTop),
                                        color = scheme.error,
                                        style = MaterialTheme.typography.bodySmall,
                                    )
                                }
                            }
                            AnimatedVisibility(
                                visible = modelsLoaded && modelErrorMessage == null && availableModels.isEmpty() && (!showLegacyDownload || downloadProgress == null),
                                enter = InfinityMotion.expandIn,
                                exit = InfinityMotion.shrinkOut,
                            ) {
                                BettboxListGroup(modifier = Modifier.padding(top = 4.dp)) {
                                    InfinitySettingsRowLayout(
                                        title = stringResource(Res.string.local_models_empty_library),
                                        icon = Icons.Rounded.FolderOpen,
                                        titleMaxLines = 3,
                                    )
                                }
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
                                        title = stringResource(Res.string.local_models_section_recommended),
                                        modifier = Modifier.weight(1f),
                                    )
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                                    ) {
                                        Text(
                                            text = stringResource(Res.string.local_models_catalog_badge),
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
                                                    contentDescription = stringResource(Res.string.local_models_refresh_catalog),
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

                                InfinitySettingsGroup {
                                    filteredRecommendations.forEachIndexed { idx, rec ->
                                        if (idx > 0) HorizontalDivider()
                                        val installedModel = installedByFileName[rec.filename.lowercase()]
                                        val isInstalled = installedModel != null
                                        val projectorInstalled = installedModel?.hasVisionProjector == true
                                        val recDownload = downloadsState[rec.id]
                                        val projectorDownload = rec.mmproj?.let { spec ->
                                            projectorDownloadsState[spec.filename]
                                                ?: projectorDownloadsState.entries.firstOrNull { (key, _) ->
                                                    key.equals(spec.filename, ignoreCase = true)
                                                }?.value
                                        }
                                        val isDownloading = recDownload?.isDownloading == true
                                        val isProjectorDownloading = !isDownloading && projectorDownload?.isDownloading == true
                                        val activeDownload = when {
                                            isDownloading -> recDownload
                                            isProjectorDownloading -> projectorDownload
                                            else -> null
                                        }
                                        val progressFraction = if (activeDownload != null && activeDownload.totalBytes > 0L) {
                                            (activeDownload.downloadedBytes.toFloat() / activeDownload.totalBytes.toFloat()).coerceIn(0f, 1f)
                                        } else {
                                            null
                                        }
                                        RecommendedLocalModelRow(
                                            recommendation = rec,
                                            installed = isInstalled,
                                            projectorInstalled = projectorInstalled,
                                            downloading = isDownloading,
                                            projectorDownloading = isProjectorDownloading,
                                            downloadedBytes = activeDownload?.downloadedBytes ?: 0L,
                                            totalDownloadBytes = activeDownload?.totalBytes ?: rec.bytes,
                                            progress = progressFraction,
                                            actionEnabled = !isImporting,
                                            formatFileSize = formatFileSize,
                                            hardwareRamGb = hardwareRamGb,
                                            isDesktopSurface = isDesktopSurface,
                                            onDownload = { onDownloadRecommendation?.invoke(rec) },
                                            onDownloadProjector = { onDownloadProjector?.invoke(rec) },
                                            onCancel = {
                                                if (isDownloading) {
                                                    onCancelRecommendation(rec.id)
                                                } else {
                                                    rec.mmproj?.filename?.let(onCancelProjector)
                                                }
                                            },
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Section 4: 运行槽位（对话 / 向量 / 重排）
                    item(key = "slots") {
                        SettingsSectionHeader(
                            stringResource(Res.string.local_models_section_slots),
                            modifier = Modifier.padding(
                                start = InfinitySpacing.RowHorizontal,
                                bottom = InfinitySpacing.SectionHeaderBottom,
                            ),
                        )
                        InfinitySettingsGroup(
                            footer = if (!engineEnabled) stringResource(Res.string.local_models_engine_disabled) else null,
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
                                    engineEnabled && state.isLoading -> Res.string.shared_loading
                                    engineEnabled && state.isLoaded && isDesktopSurface && state.backendType == BackendType.LLAMA_METAL ->
                                        Res.string.local_models_badge_metal_loaded
                                    engineEnabled && state.isLoaded -> Res.string.local_models_loaded
                                    savedPath != null -> Res.string.local_models_saved_status
                                    else -> Res.string.local_models_unassigned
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
    projectorInstalled: Boolean,
    downloading: Boolean,
    projectorDownloading: Boolean,
    downloadedBytes: Long,
    totalDownloadBytes: Long,
    progress: Float?,
    actionEnabled: Boolean,
    formatFileSize: (Long) -> String,
    hardwareRamGb: Int,
    isDesktopSurface: Boolean,
    onDownload: () -> Unit,
    onDownloadProjector: () -> Unit,
    onCancel: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val domainColors = MaterialTheme.infinityDomainColors
    val lastProgress = rememberLastNonNull(progress)
    val isChatFamily = LocalModelPurpose.CHAT in recommendation.purposes ||
        LocalModelPurpose.RECORDING_ORGANIZE in recommendation.purposes
    val tierBadge: Pair<String, Boolean>? = when (recommendation.badge) {
        LocalModelBadge.RECOMMENDED -> stringResource(Res.string.local_models_badge_recommended) to true
        LocalModelBadge.LIGHT -> stringResource(Res.string.local_models_badge_light) to false
        LocalModelBadge.MOE -> stringResource(Res.string.local_models_badge_moe) to false
        LocalModelBadge.FLAGSHIP -> stringResource(Res.string.local_models_badge_flagship) to true
        LocalModelBadge.UNCENSORED -> stringResource(Res.string.local_models_badge_uncensored) to false
        null -> when {
            isChatFamily && recommendation.tier == LocalModelTier.BALANCED ->
                stringResource(Res.string.local_models_badge_recommended) to true
            isChatFamily && recommendation.tier == LocalModelTier.LIGHT ->
                stringResource(Res.string.local_models_badge_light) to false
            else -> null
        }
    }
    val ramTight = isDesktopSurface && hardwareRamGb > 0 && recommendation.minRamGb > hardwareRamGb
    val warnContainer = domainColors.warningContainer.copy(alpha = 0.72f)
    val warnContent = domainColors.warning
    val mmproj = recommendation.mmproj

    val capabilitySegments = buildList {
        when (recommendation.defaults.type.lowercase()) {
            "reasoning" -> {
                add(stringResource(Res.string.local_models_type_chat_label))
                add(stringResource(Res.string.local_models_type_reasoning_label))
            }
            "embedding" -> add(stringResource(Res.string.local_models_type_embedding_label))
            "rerank" -> add(stringResource(Res.string.local_models_type_rerank_label))
            else -> add(stringResource(Res.string.local_models_type_chat_label))
        }
        if (mmproj != null) {
            add(stringResource(Res.string.local_models_badge_vision))
        }
        add(formatFileSize(recommendation.bytes))
        if (mmproj != null) {
            add(stringResource(Res.string.local_models_vision_size_segment, formatFileSize(mmproj.bytes)))
        }
        add(recommendation.quantization)
        if (isDesktopSurface && isChatFamily && recommendation.minRamGb > 0) {
            add(stringResource(Res.string.local_models_ram_min_segment, recommendation.minRamGb))
        }
    }
    val subtitleSegments = when {
        downloading && mmproj != null && totalDownloadBytes > recommendation.bytes -> {
            if (downloadedBytes < recommendation.bytes) {
                listOf(
                    stringResource(
                        Res.string.local_models_downloading_stage_main,
                        formatFileSize(downloadedBytes),
                        formatFileSize(recommendation.bytes),
                    ),
                )
            } else {
                val visionDone = (downloadedBytes - recommendation.bytes).coerceIn(0L, mmproj.bytes)
                listOf(
                    stringResource(
                        Res.string.local_models_downloading_stage_vision,
                        formatFileSize(visionDone),
                        formatFileSize(mmproj.bytes),
                    ),
                )
            }
        }
        downloading -> listOf(
            stringResource(
                Res.string.local_models_downloading_progress,
                formatFileSize(downloadedBytes),
                formatFileSize(recommendation.bytes),
            ),
        )
        projectorDownloading && mmproj != null -> listOf(
            stringResource(
                Res.string.local_models_downloading_vision_only,
                formatFileSize(downloadedBytes),
                formatFileSize(mmproj.bytes),
            ),
        )
        else -> capabilitySegments
    }
    val isAnyDownloading = downloading || projectorDownloading
    val needsProjector = installed && mmproj != null && !projectorInstalled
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
                    if (ramTight) {
                        LocalSoftTag(
                            text = stringResource(Res.string.local_models_ram_hint, recommendation.minRamGb),
                            container = warnContainer,
                            content = warnContent,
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
                isAnyDownloading -> InfinityPillButton(
                    text = stringResource(Res.string.common_btn_cancel),
                    onClick = onCancel,
                    tone = InfinityPillTone.NEUTRAL,
                    compact = true,
                )
                needsProjector -> InfinityPillButton(
                    text = stringResource(Res.string.local_models_add_vision),
                    onClick = onDownloadProjector,
                    tone = InfinityPillTone.PRIMARY,
                    enabled = actionEnabled,
                    compact = true,
                )
                installed -> LocalSoftTag(
                    text = stringResource(Res.string.local_models_badge_installed),
                    container = scheme.surfaceContainerHighest,
                    content = scheme.onSurfaceVariant,
                )
                else -> InfinityPillButton(
                    text = stringResource(Res.string.local_models_download),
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
                        text = stringResource(Res.string.local_models_progress, (shown * 100f).toInt().coerceIn(0, 100)),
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
private fun LocalVisionProjectorSettingsRow(
    model: StoredModel,
    matchedRecommendation: LocalModelRecommendation?,
    projectorDownload: ModelDownloader.DownloadState?,
    sharedOnDisk: Boolean,
    actionEnabled: Boolean,
    isDesktopSurface: Boolean,
    formatFileSize: (Long) -> String,
    onDownloadRecommended: (() -> Unit)?,
    onCancelDownload: (() -> Unit)?,
    onImportProjector: (() -> Unit)?,
    onRemoveProjector: (() -> Unit)?,
) {
    val scheme = MaterialTheme.colorScheme
    val domain = MaterialTheme.infinityDomainColors
    val recommendedMmproj = matchedRecommendation?.mmproj
    val isDownloading = projectorDownload?.isDownloading == true
    val isReady = model.hasVisionProjector && !isDownloading
    val progress = if (isDownloading && projectorDownload != null && projectorDownload.totalBytes > 0L) {
        (projectorDownload.downloadedBytes.toFloat() / projectorDownload.totalBytes.toFloat()).coerceIn(0f, 1f)
    } else {
        null
    }
    val actionIndent = if (isDesktopSurface) 38.dp else 0.dp

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .animateContentSize(InfinityMotion.contentSizeSpec())
            .padding(horizontal = 16.dp, vertical = 12.dp)
            .testTag("local_model_projector_section_${model.fileName}"),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.Visibility,
                contentDescription = null,
                tint = when {
                    isReady -> domain.success
                    isDownloading -> scheme.primary
                    else -> scheme.onSurfaceVariant
                },
                modifier = Modifier
                    .padding(top = 2.dp)
                    .size(22.dp),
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
                        text = stringResource(Res.string.local_models_projector_title),
                        style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                        color = scheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    when {
                        isReady -> LocalSoftTag(
                            text = stringResource(Res.string.local_models_projector_status_ready),
                            container = domain.successContainer.copy(alpha = 0.72f),
                            content = domain.success,
                        )
                        isDownloading && progress != null -> LocalSoftTag(
                            text = stringResource(Res.string.local_models_progress, (progress * 100f).toInt().coerceIn(0, 100)),
                            container = scheme.primaryContainer.copy(alpha = 0.72f),
                            content = scheme.primary,
                        )
                        else -> LocalSoftTag(
                            text = stringResource(Res.string.local_models_projector_status_missing),
                            container = scheme.surfaceContainerHighest,
                            content = scheme.onSurfaceVariant,
                        )
                    }
                }
                when {
                    isReady -> {
                        val infoSegments = listOfNotNull(
                            model.mmprojFileName?.takeIf(String::isNotBlank),
                            model.mmprojSizeBytes.takeIf { it > 0L }?.let(formatFileSize),
                        )
                        InfinityMetaLine(
                            segments = infoSegments,
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontFamily = InfinityMonospace,
                                fontSize = 11.5.sp,
                            ),
                            color = scheme.onSurfaceVariant,
                            maxLines = 2,
                        )
                    }
                    isDownloading && projectorDownload != null -> {
                        val total = projectorDownload.totalBytes.takeIf { it > 0L } ?: recommendedMmproj?.bytes ?: 0L
                        Text(
                            text = stringResource(
                                Res.string.local_models_downloading_vision_only,
                                formatFileSize(projectorDownload.downloadedBytes),
                                formatFileSize(total),
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = scheme.onSurfaceVariant,
                            maxLines = 2,
                        )
                    }
                    else -> {
                        val hintText = if (recommendedMmproj != null) {
                            stringResource(
                                Res.string.local_models_projector_hint_with_rec,
                                formatFileSize(recommendedMmproj.bytes),
                            )
                        } else {
                            stringResource(Res.string.local_models_projector_hint_manual_only)
                        }
                        Text(
                            text = hintText,
                            style = MaterialTheme.typography.bodySmall,
                            color = scheme.onSurfaceVariant,
                            maxLines = 3,
                        )
                    }
                }
            }
            if (isDownloading && onCancelDownload != null) {
                InfinityPillButton(
                    text = stringResource(Res.string.common_btn_cancel),
                    onClick = onCancelDownload,
                    tone = InfinityPillTone.NEUTRAL,
                    compact = true,
                )
            }
        }

        when {
            isDownloading && progress != null -> {
                InfinityLinearProgressIndicator(
                    progress = { progress },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = actionIndent)
                        .height(5.dp),
                )
            }
            isReady -> {
                InfinityButtonGroup(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = actionIndent),
                    spacing = InfinitySpacing.Small,
                ) {
                    if (onImportProjector != null) {
                        InfinityButton(
                            onClick = onImportProjector,
                            variant = InfinityButtonVariant.Surface,
                            size = InfinityButtonSize.Compact,
                            enabled = actionEnabled,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.SwapHoriz,
                                    contentDescription = null,
                                    tint = LocalContentColor.current,
                                    modifier = Modifier.size(15.dp),
                                )
                                Text(
                                    text = stringResource(Res.string.local_models_projector_replace),
                                    style = MaterialTheme.typography.labelLarge.copy(fontSize = 13.sp),
                                    maxLines = 1,
                                    softWrap = false,
                                )
                            }
                        }
                    }
                    if (onRemoveProjector != null) {
                        InfinityButton(
                            onClick = onRemoveProjector,
                            variant = InfinityButtonVariant.DestructiveSurface,
                            size = InfinityButtonSize.Compact,
                            enabled = actionEnabled,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.DeleteOutline,
                                    contentDescription = null,
                                    tint = LocalContentColor.current,
                                    modifier = Modifier.size(15.dp),
                                )
                                Text(
                                    text = stringResource(
                                        if (sharedOnDisk) Res.string.local_models_projector_unbind_only
                                        else Res.string.local_models_projector_unbind_remove,
                                    ),
                                    style = MaterialTheme.typography.labelLarge.copy(fontSize = 13.sp),
                                    maxLines = 1,
                                    softWrap = false,
                                )
                            }
                        }
                    }
                }
            }
            else -> {
                InfinityButtonGroup(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = actionIndent),
                    spacing = InfinitySpacing.Small,
                ) {
                    if (recommendedMmproj != null && onDownloadRecommended != null) {
                        InfinityButton(
                            onClick = onDownloadRecommended,
                            variant = InfinityButtonVariant.Primary,
                            size = InfinityButtonSize.Compact,
                            enabled = actionEnabled,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Download,
                                    contentDescription = null,
                                    tint = LocalContentColor.current,
                                    modifier = Modifier.size(15.dp),
                                )
                                Text(
                                    text = if (isDesktopSurface) {
                                        stringResource(
                                            Res.string.local_models_projector_download_with_size,
                                            formatFileSize(recommendedMmproj.bytes),
                                        )
                                    } else {
                                        stringResource(Res.string.local_models_add_vision)
                                    },
                                    style = MaterialTheme.typography.labelLarge.copy(fontSize = 13.sp),
                                    maxLines = 1,
                                    softWrap = false,
                                )
                            }
                        }
                    }
                    if (onImportProjector != null) {
                        InfinityButton(
                            onClick = onImportProjector,
                            variant = InfinityButtonVariant.Surface,
                            size = InfinityButtonSize.Compact,
                            enabled = actionEnabled,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.FileUpload,
                                    contentDescription = null,
                                    tint = LocalContentColor.current,
                                    modifier = Modifier.size(15.dp),
                                )
                                Text(
                                    text = stringResource(Res.string.local_models_projector_import),
                                    style = MaterialTheme.typography.labelLarge.copy(fontSize = 13.sp),
                                    maxLines = 1,
                                    softWrap = false,
                                )
                            }
                        }
                    }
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
                Res.string.local_models_download_details,
                RecordingModelPackage.displayName,
                formatFileSize(RecordingModelPackage.bytes),
                RecordingModelPackage.quantization,
            ) else stringResource(Res.string.local_models_downloading, RecordingModelPackage.displayName),
            subtitleMaxLines = 1,
            trailingContent = {
                AnimatedContent(
                    targetState = progress != null,
                    transitionSpec = { InfinityMotion.fadeThrough() },
                    label = "recording_model_download_action",
                ) { active ->
                    InfinityPillButton(
                        text = stringResource(if (!active) Res.string.local_models_download else Res.string.common_btn_cancel),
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
                        stringResource(Res.string.local_models_progress, shownProgress),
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
                    SheetHint(stringResource(Res.string.local_models_engine_disabled))
                    InfinityOptionItem(
                        icon = Icons.Rounded.Memory,
                        title = stringResource(Res.string.local_models_enable_engine),
                        onClick = onEnable,
                        role = Role.Button,
                    )
                } else if (phase == 1) {
                    InfinityLinearProgressIndicator(progress = { state.loadProgress }, modifier = Modifier.fillMaxWidth())
                    SheetHint(stringResource(Res.string.shared_loading))
                } else {
                    if (state.error != null) SheetHint(stringResource(Res.string.local_models_load_failed), error = true)
                    val options = models.filter { pinned == null || pinned.path == it.filePath }
                    if (options.isNotEmpty()) {
                        InfinityOptionSectionHeader(stringResource(Res.string.local_models_available_models))
                        val pinnedLabel = stringResource(Res.string.local_models_recording_pinned)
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
                        InfinityOptionSectionHeader(stringResource(Res.string.local_models_slot_actions))
                        InfinityOptionItem(
                            icon = Icons.Rounded.VerticalAlignTop,
                            title = stringResource(Res.string.local_models_unload),
                            onClick = onUnload,
                            role = Role.Button,
                        )
                    }
                    if (options.isEmpty() && !state.isLoaded) {
                        SheetHint(
                            stringResource(
                                if (pinned == null) Res.string.local_models_no_compatible else Res.string.local_models_locked,
                            ),
                        )
                        val seeModelLibrary = role == SlotType.MAIN
                        InfinityOptionItem(
                            icon = if (seeModelLibrary) Icons.Rounded.Layers else Icons.Rounded.Add,
                            title = stringResource(
                                if (seeModelLibrary) Res.string.local_models_show_library else Res.string.local_models_import,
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

private fun localTypeLabelRes(type: String): StringResource = when (type.lowercase()) {
    "reasoning" -> Res.string.local_models_type_reasoning_label
    "embedding" -> Res.string.local_models_type_embedding_label
    "rerank" -> Res.string.local_models_type_rerank_label
    else -> Res.string.local_models_type_chat_label
}

private fun localTypeIcon(type: String): ImageVector = when (type.lowercase()) {
    "embedding" -> Icons.Rounded.Hub
    "rerank" -> Icons.AutoMirrored.Rounded.Sort
    else -> Icons.Rounded.Memory
}

private val SlotType.slotTitle: StringResource get() = when (this) {
    SlotType.MAIN -> Res.string.local_models_slot_chat_title
    SlotType.EMBEDDING -> Res.string.local_models_slot_embedding_title
    SlotType.RERANK -> Res.string.local_models_slot_rerank_title
}

private val SlotType.unassignedDescription: StringResource get() = when (this) {
    SlotType.MAIN -> Res.string.local_models_slot_chat_unassigned
    SlotType.EMBEDDING -> Res.string.local_models_slot_embedding_unassigned
    SlotType.RERANK -> Res.string.local_models_slot_rerank_unassigned
}

private val SlotType.icon: ImageVector get() = when (this) {
    SlotType.MAIN -> Icons.Rounded.AutoAwesome
    SlotType.EMBEDDING -> Icons.Rounded.Hub
    SlotType.RERANK -> Icons.AutoMirrored.Rounded.Sort
}
