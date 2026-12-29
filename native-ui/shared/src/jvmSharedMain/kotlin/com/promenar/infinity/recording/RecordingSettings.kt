package com.promenar.infinity.recording

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.promenar.infinity.distribution.AppBuildInfo
import com.promenar.infinity.navigation.InfinityPageStack
import com.promenar.infinity.platform.LocalPlatformCapabilities
import com.promenar.infinity.recording.contracts.RecordingArchivePolicy
import com.promenar.infinity.resources.Res
import com.promenar.infinity.resources.recording_archive_disabled
import com.promenar.infinity.resources.recording_archive_disabled_short
import com.promenar.infinity.resources.recording_archive_disabled_sub
import com.promenar.infinity.resources.recording_archive_estimate_disabled
import com.promenar.infinity.resources.recording_archive_estimate_keep
import com.promenar.infinity.resources.recording_archive_estimate_replace
import com.promenar.infinity.resources.recording_archive_keep_pcm
import com.promenar.infinity.resources.recording_archive_keep_pcm_short
import com.promenar.infinity.resources.recording_archive_keep_pcm_sub
import com.promenar.infinity.resources.recording_archive_policy_title
import com.promenar.infinity.resources.recording_archive_replace_pcm
import com.promenar.infinity.resources.recording_archive_replace_pcm_menu_sub
import com.promenar.infinity.resources.recording_archive_replace_pcm_short
import com.promenar.infinity.resources.recording_archive_section
import com.promenar.infinity.resources.recording_asr_section
import com.promenar.infinity.resources.recording_cloud_model_empty
import com.promenar.infinity.resources.recording_cloud_model_fallback_quick
import com.promenar.infinity.resources.recording_cloud_model_follow_current
import com.promenar.infinity.resources.recording_cloud_model_follow_quick
import com.promenar.infinity.resources.recording_cloud_model_manage_providers
import com.promenar.infinity.resources.recording_cloud_model_quick_unconfigured
import com.promenar.infinity.resources.recording_cloud_model_search_empty
import com.promenar.infinity.resources.recording_cloud_model_search_placeholder
import com.promenar.infinity.resources.recording_cloud_model_title
import com.promenar.infinity.resources.recording_hotword_count
import com.promenar.infinity.resources.recording_hotword_library
import com.promenar.infinity.resources.recording_local_model_auto
import com.promenar.infinity.resources.recording_local_model_auto_desc
import com.promenar.infinity.resources.recording_local_model_badge_imported
import com.promenar.infinity.resources.recording_local_model_badge_light
import com.promenar.infinity.resources.recording_local_model_badge_recommended
import com.promenar.infinity.resources.recording_local_model_manage
import com.promenar.infinity.resources.recording_local_model_manage_desc
import com.promenar.infinity.resources.recording_local_model_selector_title
import com.promenar.infinity.resources.recording_local_unavailable
import com.promenar.infinity.resources.recording_mode_auto
import com.promenar.infinity.resources.recording_mode_local
import com.promenar.infinity.resources.recording_mode_raw
import com.promenar.infinity.resources.recording_models
import com.promenar.infinity.resources.recording_not_configured
import com.promenar.infinity.resources.recording_settings
import com.promenar.infinity.resources.recording_setup_entry_subtitle
import com.promenar.infinity.resources.recording_setup_title
import com.promenar.infinity.resources.recording_speaker_count
import com.promenar.infinity.resources.recording_speaker_distinguish
import com.promenar.infinity.resources.recording_speaker_library
import com.promenar.infinity.resources.recording_speaker_recognition_settings
import com.promenar.infinity.ui.common.BettboxListGroup
import com.promenar.infinity.ui.common.InfinityBottomSheet
import com.promenar.infinity.ui.common.InfinityDropdownMenu
import com.promenar.infinity.ui.common.InfinityGroupDivider
import com.promenar.infinity.ui.common.InfinityMenuItem
import com.promenar.infinity.ui.common.InfinityMetaLine
import com.promenar.infinity.ui.common.InfinitySearchBar
import com.promenar.infinity.ui.common.InfinitySegment
import com.promenar.infinity.ui.common.InfinitySegmentedControl
import com.promenar.infinity.ui.common.InfinitySettingsItem
import com.promenar.infinity.ui.common.InfinitySettingsPageLayout
import com.promenar.infinity.ui.common.InfinitySettingsSection
import com.promenar.infinity.ui.common.InfinitySheetHeight
import com.promenar.infinity.ui.common.LocalInfinitySettingsPaneRoot
import com.promenar.infinity.ui.common.ModelSelectionFollowDefaultRow
import com.promenar.infinity.ui.common.ModelSelectionListItem
import com.promenar.infinity.ui.common.ModelSelectionUiModel
import com.promenar.infinity.ui.common.SettingsToggle
import com.promenar.infinity.ui.common.infinityMenuHost
import com.promenar.infinity.ui.theme.InfinitySpacing
import com.promenar.infinity.ui.theme.InfinityTypography
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/** 当前发行渠道可选的整理方式。 */
private val recordingModes get() = RecordingMode.entries
    .filter { it != RecordingMode.Local || AppBuildInfo.localInferenceAvailable }

private fun recordingModeLabel(mode: RecordingMode): StringResource = when (mode) {
    RecordingMode.Auto -> Res.string.recording_mode_auto
    RecordingMode.Local -> Res.string.recording_mode_local
    RecordingMode.Raw -> Res.string.recording_mode_raw
}

/** 单行设置项行尾紧贴下拉值胶囊（配 `⌄` 展开箭头），用于 2–7 项闭合单选枚举。 */
@Composable
internal fun RecordingDropdownValueChip(
    value: String,
    active: Boolean,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    Surface(
        shape = CircleShape,
        color = if (active) scheme.primary.copy(alpha = 0.14f) else scheme.surfaceContainerHigh,
        border = BorderStroke(
            0.75.dp,
            if (active) scheme.primary.copy(alpha = 0.50f) else scheme.outlineVariant.copy(alpha = 0.65f),
        ),
        modifier = modifier,
    ) {
        Row(
            modifier = Modifier.padding(start = 10.dp, end = 6.dp, top = 5.dp, bottom = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            Text(
                text = value,
                style = InfinityTypography.labelMedium.copy(fontWeight = FontWeight.Medium),
                color = if (active) scheme.primary else scheme.onSurface,
                maxLines = 1,
                softWrap = false,
            )
            Icon(
                imageVector = Icons.Rounded.ExpandMore,
                contentDescription = null,
                tint = if (active) scheme.primary else scheme.onSurfaceVariant,
                modifier = Modifier.size(16.dp),
            )
        }
    }
}

@Composable
internal fun RecordingModeOptions(selected: RecordingMode, onSelect: (RecordingMode) -> Unit) {
    InfinitySegmentedControl(
        segments = recordingModes.map { mode -> InfinitySegment(value = mode, label = stringResource(recordingModeLabel(mode))) },
        selected = selected,
        onSelect = onSelect,
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = InfinitySpacing.RowHorizontal),
    )
}

@Composable
internal fun RecordingSettingsScreen(
    controller: RecordingController,
    onBack: () -> Unit,
    onQuickModels: () -> Unit,
    onLocalModels: () -> Unit,
    localInferenceAvailable: Boolean = AppBuildInfo.localInferenceAvailable,
    shortcutsSection: (@Composable (ordinal: Int) -> Unit)? = null,
) {
    val state by controller.state.collectAsStateWithLifecycle()
    LaunchedEffect(controller, localInferenceAvailable) {
        controller.refreshCloudModelState()
        if (localInferenceAvailable) controller.refreshLocalModelOptions()
    }
    var showHotwords by rememberSaveable { mutableStateOf(false) }
    var showVoice by rememberSaveable { mutableStateOf(false) }
    var showSetup by rememberSaveable { mutableStateOf(false) }
    var showLocalModelPicker by rememberSaveable { mutableStateOf(false) }
    var showCloudModelPicker by rememberSaveable { mutableStateOf(false) }
    val subpage = when {
        showSetup -> "setup"
        showVoice -> "voice"
        showHotwords -> "hotwords"
        showLocalModelPicker -> "local_model"
        else -> null
    }
    InfinityPageStack(
        pages = listOfNotNull(subpage),
        popped = subpage?.let { emptyList() },
        onPop = { showSetup = false; showVoice = false; showHotwords = false; showLocalModelPicker = false },
        modifier = Modifier.fillMaxSize(),
    ) { stack ->
        when (stack.lastOrNull()) {
            "setup" -> RecordingSetupPage(
                controller = controller,
                onFinish = { showSetup = false },
                firstRun = false,
                supportsLocalInference = localInferenceAvailable,
            )
            "voice" -> CompositionLocalProvider(LocalInfinitySettingsPaneRoot provides false) {
                RecordingVoiceLibrary(controller, onBack = { showVoice = false })
            }
            "hotwords" -> CompositionLocalProvider(LocalInfinitySettingsPaneRoot provides false) {
                RecordingHotwordLibrary(controller, onBack = { showHotwords = false })
            }
            "local_model" -> CompositionLocalProvider(LocalInfinitySettingsPaneRoot provides false) {
                RecordingLocalModelPickerScreen(
                    options = state.localModelOptions,
                    selectedFileName = state.preferredLocalModelFileName,
                    onSelect = { fileName -> controller.setPreferredLocalModel(fileName) },
                    onOpenLocalModels = onLocalModels,
                    onBack = { showLocalModelPicker = false },
                )
            }
            else -> InfinitySettingsPageLayout(title = stringResource(Res.string.recording_settings), onBack = onBack) { padding ->
                LazyColumn(contentPadding = padding) {
                    item {
                        val notConfigured = stringResource(Res.string.recording_not_configured)
                        val followQuick = stringResource(Res.string.recording_cloud_model_follow_quick)
                        val fallbackQuick = stringResource(Res.string.recording_cloud_model_fallback_quick)
                        val effectiveCloudName = state.cloudEffectiveModelName ?: state.cloudLabel
                        val quickDisplayName = state.quickCloudModelLabel ?: effectiveCloudName
                        val cloudSubtitleSegments = when {
                            state.cloudFollowingQuickModel -> listOf(
                                followQuick,
                                quickDisplayName ?: notConfigured,
                            )
                            state.cloudFellBackToQuickModel -> if (quickDisplayName != null) {
                                listOf(fallbackQuick, quickDisplayName)
                            } else {
                                listOf(notConfigured)
                            }
                            else -> listOf(effectiveCloudName ?: notConfigured)
                        }
                        val selectedOption = remember(state.localModelOptions, state.preferredLocalModelFileName) {
                            state.preferredLocalModelFileName?.let { preferred ->
                                state.localModelOptions.firstOrNull { it.fileName.equals(preferred, ignoreCase = true) }
                            }
                        }
                        val localSubtitleSegments = when {
                            !localInferenceAvailable -> listOf(stringResource(Res.string.recording_local_unavailable))
                            selectedOption != null -> listOf(selectedOption.displayName)
                            state.localLabel != null || state.localModelOptions.isNotEmpty() -> listOf(
                                stringResource(Res.string.recording_local_model_auto),
                                stringResource(Res.string.recording_local_model_auto_desc),
                            )
                            else -> listOf(notConfigured)
                        }
                        InfinitySettingsSection(
                            title = stringResource(Res.string.recording_models),
                            ordinal = 1,
                        ) {
                            InfinitySettingsItem(
                                title = stringResource(Res.string.recording_cloud_model_title),
                                subtitleSegments = cloudSubtitleSegments,
                                showChevron = true,
                                onClick = {
                                    controller.refreshCloudModelState()
                                    showCloudModelPicker = true
                                },
                                modifier = Modifier.testTag("recording_cloud_model_row"),
                            )
                            InfinityGroupDivider()
                            InfinitySettingsItem(
                                title = stringResource(Res.string.recording_local_model_selector_title),
                                subtitleSegments = localSubtitleSegments,
                                showChevron = localInferenceAvailable,
                                onClick = {
                                    controller.refreshLocalModelOptions()
                                    showLocalModelPicker = true
                                },
                                enabled = localInferenceAvailable,
                                modifier = Modifier.testTag("recording_local_model_row"),
                            )
                        }
                    }
                    item {
                        RecordingArchivePolicySection(
                            ordinal = 2,
                            policy = state.archivePolicy,
                            onSelect = controller::setArchivePolicy,
                        )
                    }
                    item {
                        InfinitySettingsSection(
                            title = stringResource(Res.string.recording_asr_section),
                            ordinal = 3,
                        ) {
                            InfinitySettingsItem(
                                title = stringResource(Res.string.recording_setup_title),
                                subtitle = stringResource(Res.string.recording_setup_entry_subtitle),
                                showChevron = true,
                                onClick = { showSetup = true },
                            )
                            InfinityGroupDivider()
                            RecordingModelDownloads(controller, state)
                        }
                    }
                    item {
                        InfinitySettingsSection(
                            title = stringResource(Res.string.recording_speaker_recognition_settings),
                            ordinal = 4,
                        ) {
                            RecordingModelSettings(controller, onHotwords = { showHotwords = true }, onVoice = { showVoice = true })
                        }
                    }
                    if (shortcutsSection != null) {
                        item {
                            shortcutsSection(5)
                        }
                    }
                }
            }
        }
    }

    RecordingCloudModelPickerSheet(
        show = showCloudModelPicker && subpage == null,
        selectedModelId = if (state.cloudFollowingQuickModel) null else state.preferredCloudModelId,
        quickModelLabel = state.quickCloudModelLabel,
        availableModels = state.availableCloudModels,
        onSelect = { modelId -> controller.setPreferredCloudModel(modelId) },
        onOpenDefaultModels = {
            showCloudModelPicker = false
            onQuickModels()
        },
        onDismiss = { showCloudModelPicker = false },
    )
}

/** 录音独立云端整理模型选择器：首行跟随快速模型，其余列出全部已启用非本地云端对话模型。 */
@Composable
internal fun RecordingCloudModelPickerSheet(
    show: Boolean,
    selectedModelId: String?,
    quickModelLabel: String?,
    availableModels: List<ModelSelectionUiModel>,
    onSelect: (String?) -> Unit,
    onOpenDefaultModels: () -> Unit,
    onDismiss: () -> Unit,
) {
    var searchQuery by remember { mutableStateOf("") }
    LaunchedEffect(show) {
        if (!show) searchQuery = ""
    }
    val trimmedQuery = searchQuery.trim()
    val filteredModels = remember(availableModels, trimmedQuery) {
        if (trimmedQuery.isBlank()) availableModels
        else availableModels.filter { model ->
            model.displayName.contains(trimmedQuery, ignoreCase = true) ||
                model.remoteModelId.contains(trimmedQuery, ignoreCase = true) ||
                model.providerName.contains(trimmedQuery, ignoreCase = true)
        }
    }
    val showFollowRow = trimmedQuery.isBlank()
    val followSelected = selectedModelId.isNullOrBlank()
    val isDesktop = LocalPlatformCapabilities.current.isDesktop
    val cardShape = if (isDesktop) RoundedCornerShape(14.dp) else RoundedCornerShape(20.dp)

    InfinityBottomSheet(
        show = show,
        onDismiss = onDismiss,
        title = stringResource(Res.string.recording_cloud_model_title),
        height = InfinitySheetHeight.Large,
        scrollContent = false,
        dragGesturesEnabled = false,
        centeredMaxWidth = 460.dp,
    ) {
        val scheme = MaterialTheme.colorScheme
        Column(
            modifier = Modifier
                .fillMaxSize()
                .testTag("recording_cloud_model_picker_sheet"),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            InfinitySearchBar(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = stringResource(Res.string.recording_cloud_model_search_placeholder),
                modifier = Modifier.fillMaxWidth(),
            )
            Surface(
                shape = cardShape,
                color = scheme.surfaceContainerLow,
                border = BorderStroke(0.5.dp, scheme.outlineVariant.copy(alpha = 0.55f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false),
            ) {
                LazyColumn(
                    modifier = Modifier.fillMaxWidth(),
                    contentPadding = PaddingValues(vertical = 4.dp),
                ) {
                    if (showFollowRow) {
                        item(key = "__follow_quick_model__") {
                            val followSubtitle = if (!quickModelLabel.isNullOrBlank()) {
                                stringResource(Res.string.recording_cloud_model_follow_current, quickModelLabel)
                            } else {
                                stringResource(Res.string.recording_cloud_model_quick_unconfigured)
                            }
                            ModelSelectionFollowDefaultRow(
                                title = stringResource(Res.string.recording_cloud_model_follow_quick),
                                subtitle = followSubtitle,
                                selected = followSelected,
                                onClick = {
                                    onSelect(null)
                                    onDismiss()
                                },
                                groupIndex = null,
                                modifier = Modifier
                                    .padding(horizontal = 4.dp, vertical = 2.dp)
                                    .testTag("recording_cloud_model_follow_quick"),
                            )
                        }
                    }
                    itemsIndexed(filteredModels, key = { _, model -> model.selectionId }) { index, model ->
                        val isSelected = !followSelected && selectedModelId == model.selectionId
                        val prevSelected = if (index == 0) {
                            showFollowRow && followSelected
                        } else {
                            !followSelected && selectedModelId == filteredModels[index - 1].selectionId
                        }
                        Column(modifier = Modifier.fillMaxWidth()) {
                            if ((showFollowRow || index > 0) && !isSelected && !prevSelected) {
                                InfinityGroupDivider(startInset = 68.dp)
                            }
                            ModelSelectionListItem(
                                model = model,
                                selected = isSelected,
                                onClick = {
                                    onSelect(model.selectionId)
                                    onDismiss()
                                },
                                groupIndex = null,
                                modifier = Modifier
                                    .padding(horizontal = 4.dp, vertical = 2.dp)
                                    .testTag("recording_cloud_model_item_${model.selectionId}"),
                            )
                        }
                    }
                    if (filteredModels.isEmpty()) {
                        item(key = "__empty_cloud_models__") {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                if (showFollowRow && !followSelected) {
                                    InfinityGroupDivider(startInset = 16.dp)
                                }
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp, vertical = 20.dp),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Cloud,
                                        contentDescription = null,
                                        tint = scheme.onSurfaceVariant.copy(alpha = 0.65f),
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Text(
                                        text = stringResource(
                                            if (showFollowRow) Res.string.recording_cloud_model_empty
                                            else Res.string.recording_cloud_model_search_empty,
                                        ),
                                        style = InfinityTypography.bodySmall,
                                        color = scheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }
                    }
                }
            }
            BettboxListGroup {
                InfinitySettingsItem(
                    title = stringResource(Res.string.recording_cloud_model_manage_providers),
                    showChevron = true,
                    onClick = onOpenDefaultModels,
                    modifier = Modifier.testTag("recording_cloud_model_manage_providers"),
                )
            }
        }
    }
}

@Composable
internal fun RecordingModelSettings(
    controller: RecordingController,
    onHotwords: () -> Unit,
    onVoice: () -> Unit,
    session: RecordingSession? = null,
) {
    val hotwords by controller.hotwords.collectAsStateWithLifecycle()
    val people by controller.voicePeople.collectAsStateWithLifecycle()
    var defaultSpeakers by remember { mutableStateOf(controller.store.distinguishSpeakers) }
    InfinitySettingsItem(
        title = stringResource(Res.string.recording_hotword_library),
        subtitle = stringResource(Res.string.recording_hotword_count, hotwords.count { it.enabled }, hotwords.size),
        onClick = onHotwords,
        showChevron = true,
    )
    InfinityGroupDivider()
    InfinitySettingsItem(
        title = stringResource(Res.string.recording_speaker_library),
        subtitle = pluralStringResource(Res.plurals.recording_speaker_count, people.size, people.size),
        onClick = onVoice,
        showChevron = true,
    )
    InfinityGroupDivider()
    SettingsToggle(
        title = stringResource(Res.string.recording_speaker_distinguish),
        checked = session?.distinguishSpeakers ?: defaultSpeakers,
        onCheckedChange = {
            if (session == null) defaultSpeakers = it
            controller.distinguishSpeakers(session?.id, it)
        },
    )
}

@Composable
internal fun RecordingModelDownloads(
    controller: RecordingController,
    screenState: RecordingScreenState? = null,
) {
    val asr by controller.asrModel.collectAsStateWithLifecycle()
    val refine by controller.refineModel.collectAsStateWithLifecycle()
    val speakerModel by controller.speakerModel.collectAsStateWithLifecycle()
    val state = screenState ?: controller.state.collectAsStateWithLifecycle().value
    RecordingAsrControls(asr, controller::downloadAsrModel, controller::cancelAsrModelDownload)
    InfinityGroupDivider()
    RecordingRefineControls(
        state = refine,
        capability = state.refineCapability,
        onDownload = controller::downloadRefineModel,
        onCancel = controller::cancelRefineModelDownload,
    )
    InfinityGroupDivider()
    RecordingRefineStrategyControls(
        selectedMode = state.refineMode,
        capability = state.refineCapability,
        refineInstalled = refine == RecordingAsrModelState.Installed,
        runtimeDegraded = state.refineRuntimeDegraded,
        onSelectMode = controller::setRefineMode,
    )
    InfinityGroupDivider()
    RecordingAsrControls(speakerModel, controller::downloadSpeakerModel, controller::cancelSpeakerModel, speaker = true)
}

/** 音频归档策略设置分区：单行紧贴下拉选单 + 8 小时动态容量预估，零平铺单选、零冗余说明。 */
@Composable
internal fun RecordingArchivePolicySection(
    policy: RecordingArchivePolicy,
    ordinal: Int? = null,
    onSelect: (RecordingArchivePolicy) -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    var menuExpanded by remember { mutableStateOf(false) }
    val estimateRes = when (policy) {
        RecordingArchivePolicy.KEEP_PCM -> Res.string.recording_archive_estimate_keep
        RecordingArchivePolicy.REPLACE_PCM_AFTER_VERIFICATION -> Res.string.recording_archive_estimate_replace
        RecordingArchivePolicy.DISABLED -> Res.string.recording_archive_estimate_disabled
    }
    val currentShortLabel = stringResource(
        when (policy) {
            RecordingArchivePolicy.KEEP_PCM -> Res.string.recording_archive_keep_pcm_short
            RecordingArchivePolicy.REPLACE_PCM_AFTER_VERIFICATION -> Res.string.recording_archive_replace_pcm_short
            RecordingArchivePolicy.DISABLED -> Res.string.recording_archive_disabled_short
        },
    )
    val options = listOf(
        Triple(
            RecordingArchivePolicy.KEEP_PCM,
            Res.string.recording_archive_keep_pcm,
            Res.string.recording_archive_keep_pcm_sub,
        ),
        Triple(
            RecordingArchivePolicy.REPLACE_PCM_AFTER_VERIFICATION,
            Res.string.recording_archive_replace_pcm,
            Res.string.recording_archive_replace_pcm_menu_sub,
        ),
        Triple(
            RecordingArchivePolicy.DISABLED,
            Res.string.recording_archive_disabled,
            Res.string.recording_archive_disabled_sub,
        ),
    )
    InfinitySettingsSection(
        title = stringResource(Res.string.recording_archive_section),
        ordinal = ordinal,
    ) {
        InfinitySettingsItem(
            title = stringResource(Res.string.recording_archive_policy_title),
            subtitle = stringResource(estimateRes),
            onClick = { menuExpanded = true },
            modifier = Modifier
                .semantics { stateDescription = currentShortLabel }
                .infinityMenuHost(active = menuExpanded)
                .testTag("recording_archive_policy_picker"),
            trailingContent = {
                Box {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Text(
                            text = currentShortLabel,
                            style = InfinityTypography.bodyMedium,
                            color = if (menuExpanded) scheme.primary else scheme.onSurfaceVariant,
                            maxLines = 1,
                            softWrap = false,
                        )
                        Icon(
                            imageVector = Icons.Rounded.ExpandMore,
                            contentDescription = null,
                            tint = if (menuExpanded) scheme.primary else scheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                    InfinityDropdownMenu(
                        expanded = menuExpanded,
                        onDismissRequest = { menuExpanded = false },
                        alignToAnchorEnd = true,
                        minWidth = 248.dp,
                    ) {
                        options.forEach { (option, titleRes, subtitleRes) ->
                            val selected = policy == option
                            InfinityMenuItem(
                                text = {
                                    Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                                        Text(
                                            text = stringResource(titleRes),
                                            color = if (selected) scheme.primary else scheme.onSurface,
                                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Text(
                                            text = stringResource(subtitleRes),
                                            style = InfinityTypography.labelSmall.copy(fontSize = 11.sp),
                                            color = scheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                },
                                selected = selected,
                                onClick = {
                                    onSelect(option)
                                    menuExpanded = false
                                },
                                modifier = Modifier.testTag("recording_archive_policy_${option.name.lowercase()}"),
                            )
                        }
                    }
                }
            },
        )
    }
}

/** 端侧录音整理模型开放选择页：自动列出本机全部已下载与已导入的对话/推理模型，支持自由选用或跳转本地模型库。 */
@Composable
private fun RecordingLocalModelPickerScreen(
    options: List<RecordingLocalModelOption>,
    selectedFileName: String?,
    onSelect: (String?) -> Unit,
    onOpenLocalModels: () -> Unit,
    onBack: () -> Unit,
) {
    InfinitySettingsPageLayout(
        title = stringResource(Res.string.recording_local_model_selector_title),
        onBack = onBack,
    ) { padding ->
        LazyColumn(contentPadding = padding) {
            item(key = "local_model_options") {
                InfinitySettingsSection(
                    title = stringResource(Res.string.recording_local_model_selector_title),
                    typographicFooter = true,
                ) {
                    Column(Modifier.selectableGroup()) {
                        RecordingLocalModelChoiceRow(
                            title = stringResource(Res.string.recording_local_model_auto),
                            subtitleSegments = listOf(stringResource(Res.string.recording_local_model_auto_desc)),
                            badge = null,
                            selected = selectedFileName == null,
                            onClick = { onSelect(null) },
                        )
                        options.forEach { option ->
                            InfinityGroupDivider()
                            val selected = selectedFileName != null &&
                                option.fileName.equals(selectedFileName, ignoreCase = true)
                            val badgeText = when (option.badge) {
                                RecordingLocalModelBadge.RECOMMENDED -> stringResource(Res.string.recording_local_model_badge_recommended)
                                RecordingLocalModelBadge.LIGHT -> stringResource(Res.string.recording_local_model_badge_light)
                                RecordingLocalModelBadge.IMPORTED -> stringResource(Res.string.recording_local_model_badge_imported)
                                null -> null
                            }
                            RecordingLocalModelChoiceRow(
                                title = option.displayName,
                                subtitleSegments = option.subtitleSegments,
                                badge = badgeText,
                                selected = selected,
                                onClick = { onSelect(option.fileName) },
                            )
                        }
                        InfinityGroupDivider()
                        InfinitySettingsItem(
                            title = stringResource(Res.string.recording_local_model_manage),
                            subtitle = stringResource(Res.string.recording_local_model_manage_desc),
                            showChevron = true,
                            onClick = onOpenLocalModels,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun RecordingLocalModelChoiceRow(
    title: String,
    subtitleSegments: List<String>,
    badge: String?,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 58.dp)
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyLarge.copy(
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                    ),
                    color = scheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                if (badge != null) {
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = if (selected) scheme.primaryContainer.copy(alpha = 0.72f) else scheme.surfaceContainerHighest,
                    ) {
                        Text(
                            text = badge,
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                            color = if (selected) scheme.primary else scheme.onSurfaceVariant,
                            maxLines = 1,
                            softWrap = false,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                        )
                    }
                }
            }
            InfinityMetaLine(
                segments = subtitleSegments,
                style = MaterialTheme.typography.bodySmall,
                color = scheme.onSurfaceVariant,
                maxLines = 1,
            )
        }
        if (selected) {
            Icon(
                imageVector = Icons.Rounded.Check,
                contentDescription = null,
                tint = scheme.primary,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}
