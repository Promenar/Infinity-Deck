package com.promenar.infinity.recording

import com.promenar.infinity.ui.theme.infinityDomainColors
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.promenar.infinity.navigation.InfinityPageStack
import com.promenar.infinity.recording.contracts.RecordingArchivePolicy
import com.promenar.infinity.recording.resources.Res
import com.promenar.infinity.recording.resources.recording_archive_badge_both
import com.promenar.infinity.recording.resources.recording_archive_badge_default
import com.promenar.infinity.recording.resources.recording_archive_badge_raw
import com.promenar.infinity.recording.resources.recording_archive_badge_saved
import com.promenar.infinity.recording.resources.recording_archive_disabled
import com.promenar.infinity.recording.resources.recording_archive_disabled_sub
import com.promenar.infinity.recording.resources.recording_archive_estimate_disabled
import com.promenar.infinity.recording.resources.recording_archive_estimate_keep
import com.promenar.infinity.recording.resources.recording_archive_estimate_replace
import com.promenar.infinity.recording.resources.recording_archive_keep_pcm
import com.promenar.infinity.recording.resources.recording_archive_keep_pcm_sub
import com.promenar.infinity.recording.resources.recording_archive_replace_pcm
import com.promenar.infinity.recording.resources.recording_archive_replace_pcm_sub
import com.promenar.infinity.recording.resources.recording_archive_section
import com.promenar.infinity.recording.resources.recording_archive_section_meta
import com.promenar.infinity.recording.resources.recording_asr_section
import com.promenar.infinity.recording.resources.recording_common_quick_model
import com.promenar.infinity.recording.resources.recording_hotword_count
import com.promenar.infinity.recording.resources.recording_hotword_library
import com.promenar.infinity.recording.resources.recording_local_model_auto
import com.promenar.infinity.recording.resources.recording_local_model_auto_desc
import com.promenar.infinity.recording.resources.recording_local_model_badge_imported
import com.promenar.infinity.recording.resources.recording_local_model_badge_light
import com.promenar.infinity.recording.resources.recording_local_model_badge_recommended
import com.promenar.infinity.recording.resources.recording_local_model_manage
import com.promenar.infinity.recording.resources.recording_local_model_manage_desc
import com.promenar.infinity.recording.resources.recording_local_model_selector_title
import com.promenar.infinity.recording.resources.recording_local_unavailable
import com.promenar.infinity.recording.resources.recording_mode_auto
import com.promenar.infinity.recording.resources.recording_mode_local
import com.promenar.infinity.recording.resources.recording_mode_raw
import com.promenar.infinity.recording.resources.recording_models
import com.promenar.infinity.recording.resources.recording_not_configured
import com.promenar.infinity.recording.resources.recording_settings
import com.promenar.infinity.recording.resources.recording_setup_entry_subtitle
import com.promenar.infinity.recording.resources.recording_setup_title
import com.promenar.infinity.recording.resources.recording_speaker_count
import com.promenar.infinity.recording.resources.recording_speaker_distinguish
import com.promenar.infinity.recording.resources.recording_speaker_library
import com.promenar.infinity.recording.resources.recording_speaker_recognition_settings
import com.promenar.infinity.recording.resources.recording_ui_revoke_cloud
import com.promenar.infinity.ui.common.InfinityGroupDivider
import com.promenar.infinity.ui.common.InfinityMetaLine
import com.promenar.infinity.ui.common.InfinityPillButton
import com.promenar.infinity.ui.common.InfinityPillTone
import com.promenar.infinity.ui.common.InfinitySegment
import com.promenar.infinity.ui.common.InfinitySegmentedControl
import com.promenar.infinity.ui.common.InfinitySettingsItem
import com.promenar.infinity.ui.common.InfinitySettingsPageLayout
import com.promenar.infinity.ui.common.InfinitySettingsSection
import com.promenar.infinity.ui.common.LocalInfinitySettingsPaneRoot
import com.promenar.infinity.ui.common.ProvideUniformRowHeight
import com.promenar.infinity.ui.common.SettingsToggle
import com.promenar.infinity.ui.common.network.rememberAnimationsEnabled
import com.promenar.infinity.ui.theme.InfinityMotion
import com.promenar.infinity.ui.theme.InfinityShapeTokens
import com.promenar.infinity.ui.theme.InfinitySpacing
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/** 当前发行渠道可选的整理方式。 */
private fun recordingModes(localInferenceAvailable: Boolean): List<RecordingMode> =
    RecordingMode.entries.filter { it != RecordingMode.Local || localInferenceAvailable }

private fun recordingModeLabel(mode: RecordingMode): StringResource = when (mode) {
    RecordingMode.Auto -> Res.string.recording_mode_auto
    RecordingMode.Local -> Res.string.recording_mode_local
    RecordingMode.Raw -> Res.string.recording_mode_raw
}

/** 录音页弹层里的整理方式：每项写明实际使用的模型，行文字与弹层标题左对齐。 */
@Composable
fun RecordingModeSheetContent(
    selected: RecordingMode,
    cloudLabel: String?,
    localLabel: String?,
    cloudAllowed: Boolean,
    onSelect: (RecordingMode) -> Unit,
    onRevoke: () -> Unit,
    localInferenceAvailable: Boolean = LocalRecordingUiHostConfig.current.localInferenceAvailable,
) {
    val unavailable = stringResource(Res.string.recording_not_configured)
    Column(verticalArrangement = Arrangement.spacedBy(InfinitySpacing.Small)) {
        ProvideUniformRowHeight {
            Column(Modifier.selectableGroup()) {
                recordingModes(localInferenceAvailable).forEach { mode ->
                    val chosen = mode == selected
                    InfinitySettingsItem(
                        title = stringResource(recordingModeLabel(mode)),
                        subtitle = when (mode) {
                            RecordingMode.Auto -> cloudLabel ?: unavailable
                            RecordingMode.Local -> localLabel ?: unavailable
                            RecordingMode.Raw -> null
                        },
                        onClick = { onSelect(mode) },
                        horizontalPadding = 0.dp,
                        role = Role.RadioButton,
                        selected = chosen,
                        trailingContent = {
                            if (chosen) {
                                Icon(
                                    Icons.Rounded.Check,
                                    contentDescription = null,
                                    modifier = Modifier.size(20.dp),
                                    tint = MaterialTheme.colorScheme.primary,
                                )
                            }
                        },
                    )
                }
            }
        }
        if (cloudAllowed) {
            InfinityPillButton(
                text = stringResource(Res.string.recording_ui_revoke_cloud),
                onClick = onRevoke,
                modifier = Modifier.fillMaxWidth(),
                tone = InfinityPillTone.DANGER,
            )
        }
    }
}

@Composable
fun RecordingModeOptions(
    selected: RecordingMode,
    localInferenceAvailable: Boolean = LocalRecordingUiHostConfig.current.localInferenceAvailable,
    onSelect: (RecordingMode) -> Unit,
) {
    InfinitySegmentedControl(
        segments = recordingModes(localInferenceAvailable).map { mode -> InfinitySegment(value = mode, label = stringResource(recordingModeLabel(mode))) },
        selected = selected,
        onSelect = onSelect,
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = InfinitySpacing.RowHorizontal),
    )
}

@Composable
fun RecordingSettingsScreen(
    controller: RecordingController,
    onBack: () -> Unit,
    onQuickModels: () -> Unit,
    onLocalModels: () -> Unit,
    localInferenceAvailable: Boolean = LocalRecordingUiHostConfig.current.localInferenceAvailable,
    shortcutsSection: (@Composable () -> Unit)? = null,
) {
    val state by controller.state.collectAsStateWithLifecycle()
    LaunchedEffect(controller, localInferenceAvailable) {
        if (localInferenceAvailable) controller.refreshLocalModelOptions()
    }
    var showHotwords by rememberSaveable { mutableStateOf(false) }
    var showVoice by rememberSaveable { mutableStateOf(false) }
    var showSetup by rememberSaveable { mutableStateOf(false) }
    var showLocalModelPicker by rememberSaveable { mutableStateOf(false) }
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
                        RecordingArchivePolicySection(
                            policy = state.archivePolicy,
                            onSelect = controller::setArchivePolicy,
                        )
                    }
                    item {
                        InfinitySettingsSection(
                            title = stringResource(Res.string.recording_asr_section),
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
                        InfinitySettingsSection(title = stringResource(Res.string.recording_speaker_recognition_settings)) {
                            RecordingModelSettings(controller, onHotwords = { showHotwords = true }, onVoice = { showVoice = true })
                        }
                    }
                    item {
                        val selectedOption = remember(state.localModelOptions, state.preferredLocalModelFileName) {
                            state.preferredLocalModelFileName?.let { preferred ->
                                state.localModelOptions.firstOrNull { it.fileName.equals(preferred, ignoreCase = true) }
                            }
                        }
                        val localSubtitle = when {
                            !localInferenceAvailable -> stringResource(Res.string.recording_local_unavailable)
                            selectedOption != null -> selectedOption.displayName
                            state.localLabel != null -> stringResource(Res.string.recording_local_model_auto)
                            state.localModelOptions.isNotEmpty() -> stringResource(Res.string.recording_local_model_auto)
                            else -> stringResource(Res.string.recording_not_configured)
                        }
                        InfinitySettingsSection(title = stringResource(Res.string.recording_models)) {
                            InfinitySettingsItem(
                                title = stringResource(Res.string.recording_common_quick_model),
                                subtitle = state.cloudLabel ?: stringResource(Res.string.recording_not_configured),
                                showChevron = true,
                                onClick = onQuickModels,
                            )
                            InfinityGroupDivider()
                            InfinitySettingsItem(
                                title = stringResource(Res.string.recording_local_model_selector_title),
                                subtitle = localSubtitle,
                                showChevron = localInferenceAvailable,
                                onClick = {
                                    controller.refreshLocalModelOptions()
                                    showLocalModelPicker = true
                                },
                                enabled = localInferenceAvailable,
                            )
                        }
                    }
                    if (shortcutsSection != null) {
                        item {
                            shortcutsSection()
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun RecordingModelSettings(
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
    InfinitySettingsItem(
        title = stringResource(Res.string.recording_speaker_library),
        subtitle = pluralStringResource(Res.plurals.recording_speaker_count, people.size, people.size),
        onClick = onVoice,
        showChevron = true,
    )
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
fun RecordingModelDownloads(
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

/** 音频归档策略设置分区：提供三档单选及 8 小时体积预估对比，切换无高度跳变。 */
@Composable
fun RecordingArchivePolicySection(
    policy: RecordingArchivePolicy,
    onSelect: (RecordingArchivePolicy) -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val domain = MaterialTheme.infinityDomainColors
    val animationsEnabled = rememberAnimationsEnabled()
    val defaultBadge = stringResource(Res.string.recording_archive_badge_default)
    InfinitySettingsSection(
        title = stringResource(Res.string.recording_archive_section),
        trailingHeader = stringResource(Res.string.recording_archive_section_meta),
    ) {
        Column(Modifier.selectableGroup()) {
            val options = listOf(
                Triple(
                    RecordingArchivePolicy.KEEP_PCM,
                    Res.string.recording_archive_keep_pcm,
                    Res.string.recording_archive_keep_pcm_sub,
                ),
                Triple(
                    RecordingArchivePolicy.REPLACE_PCM_AFTER_VERIFICATION,
                    Res.string.recording_archive_replace_pcm,
                    Res.string.recording_archive_replace_pcm_sub,
                ),
                Triple(
                    RecordingArchivePolicy.DISABLED,
                    Res.string.recording_archive_disabled,
                    Res.string.recording_archive_disabled_sub,
                ),
            )
            options.forEachIndexed { index, (option, titleRes, subtitleRes) ->
                val selected = policy == option
                InfinitySettingsItem(
                    title = stringResource(titleRes),
                    subtitle = stringResource(subtitleRes),
                    onClick = { onSelect(option) },
                    role = Role.RadioButton,
                    selected = selected,
                    trailingContent = {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            if (option == RecordingArchivePolicy.KEEP_PCM) {
                                Surface(
                                    shape = InfinityShapeTokens.Capsule,
                                    color = scheme.primary.copy(alpha = 0.12f),
                                    border = BorderStroke(0.75.dp, scheme.primary.copy(alpha = 0.30f)),
                                ) {
                                    Text(
                                        text = defaultBadge,
                                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                                        fontWeight = FontWeight.Medium,
                                        color = scheme.primary,
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Clip,
                                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                                    )
                                }
                            }
                            RecordingArchiveRadioMark(selected = selected)
                        }
                    },
                )
                if (index < options.lastIndex) {
                    InfinityGroupDivider()
                }
            }
        }
        InfinityGroupDivider()
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = InfinitySpacing.RowHorizontal, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(InfinitySpacing.Small),
        ) {
            AnimatedContent(
                targetState = policy,
                transitionSpec = {
                    if (animationsEnabled) {
                        fadeIn(tween(InfinityMotion.DurationShort)) togetherWith fadeOut(tween(InfinityMotion.DurationShort))
                    } else {
                        EnterTransition.None togetherWith ExitTransition.None
                    }
                },
                modifier = Modifier.weight(1f),
                label = "recording_archive_estimate",
            ) { current ->
                val estimateRes = when (current) {
                    RecordingArchivePolicy.KEEP_PCM -> Res.string.recording_archive_estimate_keep
                    RecordingArchivePolicy.REPLACE_PCM_AFTER_VERIFICATION -> Res.string.recording_archive_estimate_replace
                    RecordingArchivePolicy.DISABLED -> Res.string.recording_archive_estimate_disabled
                }
                Text(
                    text = stringResource(estimateRes),
                    style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                    color = scheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            val (badgeRes, badgeColor, badgeBg, badgeBorder) = when (policy) {
                RecordingArchivePolicy.KEEP_PCM -> QuadStyle(
                    Res.string.recording_archive_badge_both,
                    domain.success,
                    domain.success.copy(alpha = 0.12f),
                    domain.success.copy(alpha = 0.30f),
                )
                RecordingArchivePolicy.REPLACE_PCM_AFTER_VERIFICATION -> QuadStyle(
                    Res.string.recording_archive_badge_saved,
                    domain.success,
                    domain.success.copy(alpha = 0.14f),
                    domain.success.copy(alpha = 0.34f),
                )
                RecordingArchivePolicy.DISABLED -> QuadStyle(
                    Res.string.recording_archive_badge_raw,
                    scheme.onSurfaceVariant,
                    scheme.surfaceContainerHigh,
                    scheme.outlineVariant,
                )
            }
            Surface(
                shape = InfinityShapeTokens.Capsule,
                color = badgeBg,
                border = BorderStroke(0.75.dp, badgeBorder),
            ) {
                Text(
                    text = stringResource(badgeRes),
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 11.sp,
                        fontFeatureSettings = "tnum",
                    ),
                    fontWeight = FontWeight.Medium,
                    color = badgeColor,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Clip,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                )
            }
        }
    }
}

private data class QuadStyle(
    val labelRes: StringResource,
    val content: Color,
    val container: Color,
    val border: Color,
)

@Composable
private fun RecordingArchiveRadioMark(selected: Boolean) {
    val scheme = MaterialTheme.colorScheme
    Box(
        modifier = Modifier
            .size(20.dp)
            .clip(CircleShape)
            .background(if (selected) scheme.primary else Color.Transparent)
            .border(
                width = 1.5.dp,
                color = if (selected) scheme.primary else scheme.outline,
                shape = CircleShape,
            ),
        contentAlignment = Alignment.Center,
    ) {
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
