package com.promenar.infinity.voice.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material.icons.rounded.VideoFile
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.promenar.infinity.recording.RecordingMode
import com.promenar.infinity.recording.formatRecordingShortFileSize
import com.promenar.infinity.recording.recordingTimestamp
import com.promenar.infinity.ui.common.BettboxListGroup
import com.promenar.infinity.ui.common.InfinityBottomSheet
import com.promenar.infinity.ui.common.InfinityButton
import com.promenar.infinity.ui.common.InfinityButtonSize
import com.promenar.infinity.ui.common.InfinityButtonVariant
import com.promenar.infinity.ui.common.InfinityGroupDivider
import com.promenar.infinity.ui.common.InfinityMetaLine
import com.promenar.infinity.ui.common.InfinityScrollingLine
import com.promenar.infinity.ui.common.InfinitySheetHeight
import com.promenar.infinity.ui.common.ProvideUniformRowHeight
import com.promenar.infinity.ui.common.SettingsToggle
import com.promenar.infinity.ui.theme.InfinityShapeTokens
import com.promenar.infinity.ui.theme.InfinityTypography
import com.promenar.infinity.voice.importing.ExternalImportOptions
import com.promenar.infinity.voice.mediaimport.ExternalAudioMetadata
import com.promenar.infinity.voice.resources.Res
import com.promenar.infinity.voice.resources.voice_common_cancel
import com.promenar.infinity.voice.resources.voice_import_pick_file
import com.promenar.infinity.voice.resources.voice_import_pick_hint
import com.promenar.infinity.voice.resources.voice_import_repick_file
import com.promenar.infinity.voice.resources.voice_import_sheet_title
import com.promenar.infinity.voice.resources.voice_import_start_only
import com.promenar.infinity.voice.resources.voice_import_start_with_asr
import com.promenar.infinity.voice.resources.voice_import_toggle_recognize_desc
import com.promenar.infinity.voice.resources.voice_import_toggle_recognize_title
import com.promenar.infinity.voice.resources.voice_import_toggle_speakers_desc
import com.promenar.infinity.voice.resources.voice_import_toggle_speakers_title
import com.promenar.infinity.voice.resources.voice_import_unsupported_notice
import com.promenar.infinity.voice.runtime.VoiceRuntimeGraph
import java.io.File
import org.jetbrains.compose.resources.stringResource

/**
 * P0-4 外部音视频导入确认弹层：
 * - 支持系统选择器（`MP3 / M4A / WAV / AAC / FLAC / MP4 / MOV`）与外部分享/拖放直传文件；
 * - 提供「导入后自动离线转写」「自动区分说话人」两个 [SettingsToggle]（零散落脚注）；
 * - 确认后启动 [VoiceRuntimeGraph.importPipeline] 异步流式转码与离线识别。
 */
@Composable
internal fun VoiceImportSheet(
    request: VoiceImportSheetRequest?,
    runtime: VoiceRuntimeGraph,
    platformHost: VoicePlatformHost,
    onUpdateCandidate: (File, String?) -> Unit,
    onStartImport: (File, ExternalImportOptions) -> Unit,
    onDismiss: () -> Unit,
) {
    val visible = request != null
    if (!visible || request == null) return

    val scheme = MaterialTheme.colorScheme
    var autoRecognize by rememberSaveable { mutableStateOf(true) }
    var distinguishSpeakers by rememberSaveable {
        mutableStateOf(runtime.store.distinguishSpeakers)
    }

    val currentFile = request.file
    val validation = remember(currentFile?.absolutePath, request.displayName) {
        currentFile?.let { file ->
            validateVoiceImportCandidate(
                file = file,
                displayName = request.displayName,
                requirePhysicalFile = true,
            )
        }
    }

    var probedMetadata by remember(currentFile?.absolutePath) {
        mutableStateOf<ExternalAudioMetadata?>(null)
    }

    LaunchedEffect(currentFile?.absolutePath, validation) {
        val valid = validation as? VoiceImportValidationResult.Valid ?: run {
            probedMetadata = null
            return@LaunchedEffect
        }
        probedMetadata = runtime.importPipeline.probeSource(valid.file).getOrNull()
    }

    val launchPicker: () -> Unit = {
        platformHost.onPickImportMediaFile { pickedFile, pickedDisplayName ->
            onUpdateCandidate(pickedFile, pickedDisplayName)
        }
    }

    InfinityBottomSheet(
        show = true,
        onDismiss = onDismiss,
        title = stringResource(Res.string.voice_import_sheet_title),
        height = InfinitySheetHeight.Content,
        scrollContent = false,
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // 文件选择或已选文件信息摘要卡
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = InfinityShapeTokens.Field,
                color = scheme.surfaceContainer,
                border = BorderStroke(0.5.dp, scheme.outlineVariant.copy(alpha = 0.45f)),
            ) {
                when (validation) {
                    null -> {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(40.dp)
                                        .clip(InfinityShapeTokens.Medium)
                                        .background(scheme.primaryContainer.copy(alpha = 0.65f)),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.UploadFile,
                                        contentDescription = null,
                                        tint = scheme.primary,
                                        modifier = Modifier.size(20.dp),
                                    )
                                }
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(2.dp),
                                ) {
                                    Text(
                                        text = stringResource(Res.string.voice_import_pick_hint),
                                        style = InfinityTypography.titleSmall.copy(fontWeight = FontWeight.Medium),
                                        color = scheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    InfinityScrollingLine(modifier = Modifier.fillMaxWidth()) {
                                        InfinityMetaLine(
                                            segments = VOICE_IMPORT_FORMAT_LABELS,
                                            style = InfinityTypography.bodySmall,
                                            color = scheme.onSurfaceVariant,
                                            maxLines = 1,
                                        )
                                    }
                                }
                            }
                            InfinityButton(
                                text = stringResource(Res.string.voice_import_pick_file),
                                onClick = launchPicker,
                                variant = InfinityButtonVariant.Surface,
                                size = InfinityButtonSize.Standard,
                                icon = Icons.Rounded.UploadFile,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }

                    is VoiceImportValidationResult.Valid -> {
                        val sizeText = formatRecordingShortFileSize(
                            probedMetadata?.fileSizeBytes ?: validation.fileSizeBytes,
                        )
                        val metaSegments = buildList {
                            val durMs = probedMetadata?.durationMs ?: 0L
                            if (durMs > 0L) add(recordingTimestamp(durMs))
                            if (validation.fileSizeBytes > 0L) add(sizeText)
                            add(validation.extension.uppercase())
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(InfinityShapeTokens.Medium)
                                    .background(scheme.primaryContainer.copy(alpha = 0.65f)),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = if (validation.isVideoContainer) {
                                        Icons.Rounded.VideoFile
                                    } else {
                                        Icons.Rounded.AudioFile
                                    },
                                    contentDescription = null,
                                    tint = scheme.primary,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(2.dp),
                            ) {
                                InfinityScrollingLine(modifier = Modifier.fillMaxWidth()) {
                                    Text(
                                        text = validation.resolvedDisplayName,
                                        style = InfinityTypography.titleSmall.copy(fontWeight = FontWeight.Medium),
                                        color = scheme.onSurface,
                                        maxLines = 1,
                                        softWrap = false,
                                    )
                                }
                                InfinityScrollingLine(modifier = Modifier.fillMaxWidth()) {
                                    InfinityMetaLine(
                                        segments = metaSegments,
                                        style = InfinityTypography.bodySmall.copy(fontFeatureSettings = "tnum"),
                                        color = scheme.onSurfaceVariant,
                                        maxLines = 1,
                                    )
                                }
                            }
                            InfinityButton(
                                text = stringResource(Res.string.voice_import_repick_file),
                                onClick = launchPicker,
                                variant = InfinityButtonVariant.Subtle,
                                size = InfinityButtonSize.Compact,
                            )
                        }
                    }

                    is VoiceImportValidationResult.UnsupportedFormat,
                    is VoiceImportValidationResult.UnreadableOrEmpty,
                    -> {
                        val badName = when (validation) {
                            is VoiceImportValidationResult.UnsupportedFormat -> validation.resolvedDisplayName
                            is VoiceImportValidationResult.UnreadableOrEmpty -> validation.resolvedDisplayName
                            else -> ""
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(2.dp),
                            ) {
                                InfinityScrollingLine(modifier = Modifier.fillMaxWidth()) {
                                    Text(
                                        text = badName,
                                        style = InfinityTypography.titleSmall.copy(fontWeight = FontWeight.Medium),
                                        color = scheme.onSurface,
                                        maxLines = 1,
                                        softWrap = false,
                                    )
                                }
                                Text(
                                    text = stringResource(Res.string.voice_import_unsupported_notice),
                                    style = InfinityTypography.bodySmall,
                                    color = scheme.error,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            InfinityButton(
                                text = stringResource(Res.string.voice_import_repick_file),
                                onClick = launchPicker,
                                variant = InfinityButtonVariant.Surface,
                                size = InfinityButtonSize.Compact,
                            )
                        }
                    }
                }
            }

            // 转写与说话人开关：严格复用 BettboxListGroup + SettingsToggle，零冗余脚注
            ProvideUniformRowHeight(twoLine = true) {
                BettboxListGroup(modifier = Modifier.fillMaxWidth()) {
                    SettingsToggle(
                        title = stringResource(Res.string.voice_import_toggle_recognize_title),
                        description = stringResource(Res.string.voice_import_toggle_recognize_desc),
                        icon = Icons.Rounded.GraphicEq,
                        checked = autoRecognize,
                        onCheckedChange = { autoRecognize = it },
                    )
                    InfinityGroupDivider()
                    SettingsToggle(
                        title = stringResource(Res.string.voice_import_toggle_speakers_title),
                        description = stringResource(Res.string.voice_import_toggle_speakers_desc),
                        icon = Icons.Rounded.RecordVoiceOver,
                        checked = distinguishSpeakers,
                        onCheckedChange = { distinguishSpeakers = it },
                    )
                }
            }

            val validCandidate = validation as? VoiceImportValidationResult.Valid
            val primaryLabel = if (autoRecognize) {
                stringResource(Res.string.voice_import_start_with_asr)
            } else {
                stringResource(Res.string.voice_import_start_only)
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                InfinityButton(
                    text = stringResource(Res.string.voice_common_cancel),
                    onClick = onDismiss,
                    variant = InfinityButtonVariant.Subtle,
                    size = InfinityButtonSize.Standard,
                )
                InfinityButton(
                    text = primaryLabel,
                    onClick = {
                        val candidate = validCandidate ?: return@InfinityButton
                        val options = ExternalImportOptions(
                            customTitle = candidate.defaultSessionTitle,
                            autoRecognize = autoRecognize,
                            rewriteOrganized = autoRecognize && runtime.store.mode != RecordingMode.Raw,
                            distinguishSpeakers = distinguishSpeakers,
                        )
                        onStartImport(candidate.file, options)
                    },
                    variant = InfinityButtonVariant.Primary,
                    size = InfinityButtonSize.Standard,
                    icon = Icons.Rounded.GraphicEq,
                    enabled = validCandidate != null,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}
