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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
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
import com.promenar.infinity.distribution.AppBuildInfo
import com.promenar.infinity.navigation.InfinityPageStack
import com.promenar.infinity.recording.contracts.RecordingArchivePolicy
import com.promenar.infinity.resources.Res
import com.promenar.infinity.resources.recording_archive_badge_both
import com.promenar.infinity.resources.recording_archive_badge_default
import com.promenar.infinity.resources.recording_archive_badge_raw
import com.promenar.infinity.resources.recording_archive_badge_saved
import com.promenar.infinity.resources.recording_archive_disabled
import com.promenar.infinity.resources.recording_archive_disabled_sub
import com.promenar.infinity.resources.recording_archive_estimate_disabled
import com.promenar.infinity.resources.recording_archive_estimate_keep
import com.promenar.infinity.resources.recording_archive_estimate_replace
import com.promenar.infinity.resources.recording_archive_footer
import com.promenar.infinity.resources.recording_archive_keep_pcm
import com.promenar.infinity.resources.recording_archive_keep_pcm_sub
import com.promenar.infinity.resources.recording_archive_replace_pcm
import com.promenar.infinity.resources.recording_archive_replace_pcm_sub
import com.promenar.infinity.resources.recording_archive_section
import com.promenar.infinity.resources.recording_archive_section_meta
import com.promenar.infinity.resources.recording_asr_section
import com.promenar.infinity.resources.recording_hotword_count
import com.promenar.infinity.resources.recording_hotword_library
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
import com.promenar.infinity.resources.recording_ui_revoke_cloud
import com.promenar.infinity.resources.settings_local_models
import com.promenar.infinity.resources.settings_model_summary
import com.promenar.infinity.ui.common.InfinityGroupDivider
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
private val recordingModes get() = RecordingMode.entries
    .filter { it != RecordingMode.Local || AppBuildInfo.localInferenceAvailable }

private fun recordingModeLabel(mode: RecordingMode): StringResource = when (mode) {
    RecordingMode.Auto -> Res.string.recording_mode_auto
    RecordingMode.Local -> Res.string.recording_mode_local
    RecordingMode.Raw -> Res.string.recording_mode_raw
}

/** 录音页弹层里的整理方式：每项写明实际使用的模型，行文字与弹层标题左对齐。 */
@Composable
internal fun RecordingModeSheetContent(
    selected: RecordingMode,
    cloudLabel: String?,
    localLabel: String?,
    cloudAllowed: Boolean,
    onSelect: (RecordingMode) -> Unit,
    onRevoke: () -> Unit,
) {
    val unavailable = stringResource(Res.string.recording_not_configured)
    Column(verticalArrangement = Arrangement.spacedBy(InfinitySpacing.Small)) {
        ProvideUniformRowHeight {
            Column(Modifier.selectableGroup()) {
                recordingModes.forEach { mode ->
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
    shortcutsSection: (@Composable () -> Unit)? = null,
) {
    val state by controller.state.collectAsStateWithLifecycle()
    var showHotwords by rememberSaveable { mutableStateOf(false) }
    var showVoice by rememberSaveable { mutableStateOf(false) }
    var showSetup by rememberSaveable { mutableStateOf(false) }
    val subpage = when {
        showSetup -> "setup"
        showVoice -> "voice"
        showHotwords -> "hotwords"
        else -> null
    }
    InfinityPageStack(
        pages = listOfNotNull(subpage),
        popped = subpage?.let { emptyList() },
        onPop = { showSetup = false; showVoice = false; showHotwords = false },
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
                        InfinitySettingsSection(title = stringResource(Res.string.recording_models)) {
                            InfinitySettingsItem(
                                title = stringResource(Res.string.settings_model_summary),
                                subtitle = state.cloudLabel ?: stringResource(Res.string.recording_not_configured),
                                onClick = onQuickModels,
                            )
                            InfinitySettingsItem(
                                title = stringResource(Res.string.settings_local_models),
                                subtitle = if (!localInferenceAvailable) stringResource(Res.string.recording_local_unavailable)
                                    else state.localLabel ?: stringResource(Res.string.recording_not_configured),
                                onClick = onLocalModels,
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

/** 音频归档策略设置分区：提供三档单选及 8 小时体积预估对比，切换无高度跳变。 */
@Composable
internal fun RecordingArchivePolicySection(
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
        footer = stringResource(Res.string.recording_archive_footer),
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
        if (selected) {
            Icon(
                imageVector = Icons.Rounded.Check,
                contentDescription = null,
                tint = scheme.onPrimary,
                modifier = Modifier.size(13.dp),
            )
        }
    }
}
