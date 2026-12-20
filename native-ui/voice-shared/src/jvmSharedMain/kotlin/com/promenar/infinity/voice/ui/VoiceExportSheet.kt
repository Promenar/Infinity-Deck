package com.promenar.infinity.voice.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.ShortText
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.promenar.infinity.recording.RecordingExportEstimate
import com.promenar.infinity.recording.RecordingExportFormat
import com.promenar.infinity.recording.RecordingExportScope
import com.promenar.infinity.recording.RecordingSession
import com.promenar.infinity.recording.formatRecordingShortFileSize
import com.promenar.infinity.recording.recordingAudioExportState
import com.promenar.infinity.recording.recordingTimestamp
import com.promenar.infinity.ui.common.InfinityBottomSheet
import com.promenar.infinity.ui.common.InfinityButton
import com.promenar.infinity.ui.common.InfinityButtonSize
import com.promenar.infinity.ui.common.InfinityButtonVariant
import com.promenar.infinity.ui.common.InfinityFilterChip
import com.promenar.infinity.ui.common.InfinityLinearProgressIndicator
import com.promenar.infinity.ui.common.InfinityMetaLine
import com.promenar.infinity.ui.common.InfinityNoticeSeverity
import com.promenar.infinity.ui.common.InfinitySegment
import com.promenar.infinity.ui.common.InfinitySegmentedControl
import com.promenar.infinity.ui.common.InfinitySheetHeight
import com.promenar.infinity.ui.common.LocalInfinityNoticeController
import com.promenar.infinity.ui.theme.InfinityTypography
import com.promenar.infinity.voice.resources.Res
import com.promenar.infinity.voice.resources.voice_common_cancel
import com.promenar.infinity.voice.resources.voice_export_btn_save
import com.promenar.infinity.voice.resources.voice_export_btn_share
import com.promenar.infinity.voice.resources.voice_export_delivered_notice
import com.promenar.infinity.voice.resources.voice_export_est_audio_stream
import com.promenar.infinity.voice.resources.voice_export_est_pages
import com.promenar.infinity.voice.resources.voice_export_est_size
import com.promenar.infinity.voice.resources.voice_export_failed_notice
import com.promenar.infinity.voice.resources.voice_export_fmt_html
import com.promenar.infinity.voice.resources.voice_export_fmt_m4a
import com.promenar.infinity.voice.resources.voice_export_fmt_markdown
import com.promenar.infinity.voice.resources.voice_export_fmt_pdf
import com.promenar.infinity.voice.resources.voice_export_fmt_png
import com.promenar.infinity.voice.resources.voice_export_fmt_txt
import com.promenar.infinity.voice.resources.voice_export_fmt_wav
import com.promenar.infinity.voice.resources.voice_export_in_progress
import com.promenar.infinity.voice.resources.voice_export_scope_both
import com.promenar.infinity.voice.resources.voice_export_scope_organized
import com.promenar.infinity.voice.resources.voice_export_scope_raw
import com.promenar.infinity.voice.resources.voice_export_section_audio
import com.promenar.infinity.voice.resources.voice_export_section_document
import com.promenar.infinity.voice.resources.voice_export_sheet_title
import com.promenar.infinity.voice.runtime.VoiceRuntimeGraph
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.getString
import org.jetbrains.compose.resources.stringResource

private data class VoiceFormatOption(
    val format: RecordingExportFormat,
    val label: String,
    val icon: ImageVector,
    val enabled: Boolean = true,
)

/**
 * P0-3 双端对称全 7 格式导出弹层（[InfinityBottomSheet]）：
 * - 文档格式：`PNG 长图`、`PDF`、`Markdown`、`HTML`、`TXT`；
 * - 音频格式：`WAV`、`M4A`；
 * - 内容范围：`仅整理稿` / `整理稿+逐字稿` / `仅逐字稿`；
 * - 支持「保存文件」与「直接分享」，调用 [VoiceRuntimeGraph.exporter] 并将 [VoiceExportDeliveryRequest] 交给 [VoicePlatformHost.onDeliverExportedFile]。
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun VoiceExportSheet(
    session: RecordingSession?,
    runtime: VoiceRuntimeGraph,
    platformHost: VoicePlatformHost,
    onDismiss: () -> Unit,
) {
    if (session == null) return

    val scheme = MaterialTheme.colorScheme
    val scope = rememberCoroutineScope()
    val noticeController = LocalInfinityNoticeController.current

    val hasOrganized = session.organized.isNotBlank()
    val hasRaw = session.segments.isNotEmpty()
    val hasTextContent = hasOrganized || hasRaw

    val audioAvailability = remember(
        session.id,
        session.audioBytes,
        session.audio.audioRevision,
        session.audio.representationRevision,
        session.captureRollbackPending,
    ) {
        recordingAudioExportState(session, runtime.controller.audioExportAvailability(session))
    }

    val initialFormat = remember(session.id, hasTextContent, audioAvailability) {
        when {
            hasTextContent -> RecordingExportFormat.PNG
            audioAvailability.canExportM4a -> RecordingExportFormat.M4A
            audioAvailability.canExportWav -> RecordingExportFormat.WAV
            else -> RecordingExportFormat.MARKDOWN
        }
    }

    var selectedFormatName by rememberSaveable(session.id) { mutableStateOf(initialFormat.name) }
    var requestedScopeName by rememberSaveable(session.id) {
        val defaultScope = when {
            hasOrganized && hasRaw -> RecordingExportScope.ORGANIZED_AND_RAW
            hasOrganized -> RecordingExportScope.ORGANIZED_ONLY
            else -> RecordingExportScope.RAW_ONLY
        }
        mutableStateOf(defaultScope.name)
    }

    val selectedFormat = RecordingExportFormat.entries.firstOrNull { it.name == selectedFormatName }
        ?: initialFormat
    val requestedScope = RecordingExportScope.entries.firstOrNull { it.name == requestedScopeName }
        ?: RecordingExportScope.ORGANIZED_AND_RAW
    val effectiveScope = resolveEffectiveVoiceExportScope(
        requestedScope = requestedScope,
        format = selectedFormat,
        hasOrganized = hasOrganized,
        hasRaw = hasRaw,
    )

    var estimate by remember(session.id) { mutableStateOf<RecordingExportEstimate?>(null) }
    var exporting by remember { mutableStateOf(false) }
    var errorText by remember { mutableStateOf<String?>(null) }
    var exportJob by remember { mutableStateOf<Job?>(null) }

    DisposableEffect(session.id) {
        onDispose {
            exportJob?.cancel()
        }
    }

    LaunchedEffect(
        session.id,
        session.organized,
        session.segments.size,
        session.audioBytes,
        selectedFormat,
        effectiveScope,
    ) {
        val canEstimate = if (isAudioExportFormat(selectedFormat)) {
            (selectedFormat == RecordingExportFormat.WAV && audioAvailability.canExportWav) ||
                (selectedFormat == RecordingExportFormat.M4A && audioAvailability.canExportM4a)
        } else {
            hasTextContent
        }
        if (!canEstimate) {
            estimate = null
            return@LaunchedEffect
        }
        estimate = try {
            withContext(Dispatchers.Default) {
                runtime.exporter.estimate(session, selectedFormat, effectiveScope)
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Throwable) {
            null
        }
    }

    fun triggerExport(shareDirectly: Boolean) {
        if (exporting) return
        exportJob?.cancel()
        errorText = null
        exporting = true
        exportJob = scope.launch {
            try {
                val result = runtime.exporter.export(session, selectedFormat, effectiveScope)
                platformHost.onDeliverExportedFile(
                    VoiceExportDeliveryRequest(
                        session = session,
                        format = selectedFormat,
                        result = result,
                        shareDirectly = shareDirectly,
                    ),
                )
                val firstFileName = result.files.firstOrNull()?.displayName ?: selectedFormat.extension.uppercase()
                noticeController?.show(
                    severity = InfinityNoticeSeverity.SUCCESS,
                    message = getString(Res.string.voice_export_delivered_notice, firstFileName),
                )
                onDismiss()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Throwable) {
                val failedMessage = getString(Res.string.voice_export_failed_notice)
                errorText = failedMessage
                noticeController?.show(
                    severity = InfinityNoticeSeverity.ERROR,
                    message = failedMessage,
                )
            } finally {
                exporting = false
            }
        }
    }

    val documentFormats = listOf(
        VoiceFormatOption(RecordingExportFormat.PNG, stringResource(Res.string.voice_export_fmt_png), Icons.Rounded.Image, hasTextContent),
        VoiceFormatOption(RecordingExportFormat.PDF, stringResource(Res.string.voice_export_fmt_pdf), Icons.Rounded.PictureAsPdf, hasTextContent),
        VoiceFormatOption(RecordingExportFormat.MARKDOWN, stringResource(Res.string.voice_export_fmt_markdown), Icons.Rounded.Description, hasTextContent),
        VoiceFormatOption(RecordingExportFormat.HTML, stringResource(Res.string.voice_export_fmt_html), Icons.Rounded.Language, hasTextContent),
        VoiceFormatOption(RecordingExportFormat.TXT, stringResource(Res.string.voice_export_fmt_txt), Icons.Rounded.ShortText, hasTextContent),
    )

    val audioFormats = listOf(
        VoiceFormatOption(RecordingExportFormat.WAV, stringResource(Res.string.voice_export_fmt_wav), Icons.Rounded.AudioFile, audioAvailability.canExportWav),
        VoiceFormatOption(RecordingExportFormat.M4A, stringResource(Res.string.voice_export_fmt_m4a), Icons.Rounded.AudioFile, audioAvailability.canExportM4a),
    )

    val isCurrentSelectionExecutable = when (selectedFormat) {
        RecordingExportFormat.WAV -> audioAvailability.canExportWav
        RecordingExportFormat.M4A -> audioAvailability.canExportM4a
        else -> hasTextContent
    }

    InfinityBottomSheet(
        show = true,
        onDismiss = {
            if (!exporting) onDismiss()
        },
        title = stringResource(Res.string.voice_export_sheet_title),
        height = InfinitySheetHeight.Content,
        dismissEnabled = !exporting,
        dragGesturesEnabled = !exporting,
        scrollContent = false,
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            InfinityMetaLine(
                segments = listOf(session.title, recordingTimestamp(session.durationMs)),
                style = InfinityTypography.bodySmall.copy(fontFeatureSettings = "tnum"),
                color = scheme.onSurfaceVariant,
                maxLines = 1,
            )

            // 内容范围分段选择器（仅整理稿 / 整理稿+逐字稿 / 仅逐字稿）
            InfinitySegmentedControl(
                segments = listOf(
                    InfinitySegment(
                        value = RecordingExportScope.ORGANIZED_ONLY,
                        label = stringResource(Res.string.voice_export_scope_organized),
                        clickable = hasOrganized && !isAudioExportFormat(selectedFormat),
                    ),
                    InfinitySegment(
                        value = RecordingExportScope.ORGANIZED_AND_RAW,
                        label = stringResource(Res.string.voice_export_scope_both),
                        clickable = hasOrganized && hasRaw && !isAudioExportFormat(selectedFormat),
                    ),
                    InfinitySegment(
                        value = RecordingExportScope.RAW_ONLY,
                        label = stringResource(Res.string.voice_export_scope_raw),
                        clickable = hasRaw || isAudioExportFormat(selectedFormat),
                    ),
                ),
                selected = effectiveScope,
                onSelect = { nextScope ->
                    requestedScopeName = nextScope.name
                    errorText = null
                },
                enabled = !exporting && !isAudioExportFormat(selectedFormat),
                fillWidth = true,
                modifier = Modifier.fillMaxWidth(),
            )

            // 5 种文档格式
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = stringResource(Res.string.voice_export_section_document),
                    style = InfinityTypography.labelMedium.copy(fontWeight = FontWeight.Medium),
                    color = scheme.primary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    documentFormats.forEach { option ->
                        val selected = selectedFormat == option.format
                        InfinityFilterChip(
                            selected = selected,
                            onClick = {
                                if (option.enabled && !exporting) {
                                    selectedFormatName = option.format.name
                                    errorText = null
                                }
                            },
                            enabled = option.enabled && !exporting,
                            showSelectedCheck = false,
                            leadingIcon = {
                                Icon(
                                    imageVector = if (selected) Icons.Rounded.Check else option.icon,
                                    contentDescription = null,
                                    modifier = Modifier.size(15.dp),
                                )
                            },
                            label = {
                                Text(
                                    text = option.label,
                                    maxLines = 1,
                                    softWrap = false,
                                )
                            },
                        )
                    }
                }
            }

            HorizontalDivider(thickness = 0.5.dp, color = scheme.outlineVariant.copy(alpha = 0.5f))

            // 2 种音频格式（WAV / M4A）
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = stringResource(Res.string.voice_export_section_audio),
                    style = InfinityTypography.labelMedium.copy(fontWeight = FontWeight.Medium),
                    color = scheme.primary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    audioFormats.forEach { option ->
                        val selected = selectedFormat == option.format
                        InfinityFilterChip(
                            selected = selected,
                            onClick = {
                                if (option.enabled && !exporting) {
                                    selectedFormatName = option.format.name
                                    errorText = null
                                }
                            },
                            enabled = option.enabled && !exporting,
                            showSelectedCheck = false,
                            leadingIcon = {
                                Icon(
                                    imageVector = if (selected) Icons.Rounded.Check else option.icon,
                                    contentDescription = null,
                                    modifier = Modifier.size(15.dp),
                                )
                            },
                            label = {
                                Text(
                                    text = option.label,
                                    maxLines = 1,
                                    softWrap = false,
                                )
                            },
                        )
                    }
                }
            }

            val currentEstimate = estimate
            if (currentEstimate != null && currentEstimate.approxBytes > 0L) {
                val pagesSegment = currentEstimate.approxPages?.let { pages ->
                    stringResource(Res.string.voice_export_est_pages, pages)
                }
                val sizeSegment = stringResource(
                    Res.string.voice_export_est_size,
                    formatRecordingShortFileSize(currentEstimate.approxBytes),
                )
                val segments = buildList {
                    if (pagesSegment != null) add(pagesSegment)
                    else if (isAudioExportFormat(selectedFormat)) {
                        add(stringResource(Res.string.voice_export_est_audio_stream))
                    }
                    add(sizeSegment)
                }
                InfinityMetaLine(
                    segments = segments,
                    style = InfinityTypography.bodySmall.copy(fontFeatureSettings = "tnum"),
                    color = scheme.onSurfaceVariant,
                    maxLines = 1,
                )
            }

            val currentError = errorText
            if (currentError != null) {
                Text(
                    text = currentError,
                    style = InfinityTypography.bodySmall,
                    color = scheme.error,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            if (exporting) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = stringResource(Res.string.voice_export_in_progress),
                            style = InfinityTypography.bodySmall,
                            color = scheme.primary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        InfinityButton(
                            text = stringResource(Res.string.voice_common_cancel),
                            onClick = {
                                exportJob?.cancel()
                                exportJob = null
                                exporting = false
                            },
                            variant = InfinityButtonVariant.Subtle,
                            size = InfinityButtonSize.Compact,
                        )
                    }
                    InfinityLinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    InfinityButton(
                        text = stringResource(Res.string.voice_export_btn_save),
                        onClick = { triggerExport(shareDirectly = false) },
                        variant = InfinityButtonVariant.Primary,
                        size = InfinityButtonSize.Standard,
                        icon = Icons.Rounded.FileDownload,
                        enabled = isCurrentSelectionExecutable,
                        modifier = Modifier.weight(1f),
                    )
                    InfinityButton(
                        text = stringResource(Res.string.voice_export_btn_share),
                        onClick = { triggerExport(shareDirectly = true) },
                        variant = InfinityButtonVariant.Surface,
                        size = InfinityButtonSize.Standard,
                        icon = Icons.Rounded.Share,
                        enabled = isCurrentSelectionExecutable,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}
