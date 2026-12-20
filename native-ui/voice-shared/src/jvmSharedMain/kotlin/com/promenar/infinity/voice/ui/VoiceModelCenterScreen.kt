@file:OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)

package com.promenar.infinity.voice.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.backhandler.BackHandler
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.promenar.infinity.recording.contracts.RecordingModelAssetState
import com.promenar.infinity.recording.recordingMessageText
import com.promenar.infinity.ui.common.InfinityButton
import com.promenar.infinity.ui.common.InfinityButtonSize
import com.promenar.infinity.ui.common.InfinityButtonVariant
import com.promenar.infinity.ui.common.InfinityConfirmDialog
import com.promenar.infinity.ui.common.InfinityDropdownMenu
import com.promenar.infinity.ui.common.InfinityIconButton
import com.promenar.infinity.ui.common.InfinityIconButtonSize
import com.promenar.infinity.ui.common.InfinityIconButtonVariant
import com.promenar.infinity.ui.common.InfinityLinearProgressIndicator
import com.promenar.infinity.ui.common.InfinityMenuDivider
import com.promenar.infinity.ui.common.InfinityMenuItem
import com.promenar.infinity.ui.common.InfinityMetaLine
import com.promenar.infinity.ui.common.InfinityNoticeSeverity
import com.promenar.infinity.ui.common.InfinityScrollingLine
import com.promenar.infinity.ui.common.InfinitySettingsPageLayout
import com.promenar.infinity.ui.common.LocalInfinityNoticeController
import com.promenar.infinity.ui.theme.InfinityShapeTokens
import com.promenar.infinity.ui.theme.InfinityTypography
import com.promenar.infinity.voice.models.VoiceLocalLlmCandidateState
import com.promenar.infinity.voice.models.VoiceModelCardId
import com.promenar.infinity.voice.models.VoiceModelCardState
import com.promenar.infinity.voice.resources.Res
import com.promenar.infinity.voice.resources.voice_common_cancel
import com.promenar.infinity.voice.resources.voice_model_action_cancel_cd
import com.promenar.infinity.voice.resources.voice_model_action_delete
import com.promenar.infinity.voice.resources.voice_model_action_delete_current
import com.promenar.infinity.voice.resources.voice_model_action_download
import com.promenar.infinity.voice.resources.voice_model_action_import_gguf
import com.promenar.infinity.voice.resources.voice_model_action_retry
import com.promenar.infinity.voice.resources.voice_model_action_select_llm_cd
import com.promenar.infinity.voice.resources.voice_model_badge_downloading
import com.promenar.infinity.voice.resources.voice_model_badge_failed
import com.promenar.infinity.voice.resources.voice_model_badge_installing
import com.promenar.infinity.voice.resources.voice_model_badge_missing
import com.promenar.infinity.voice.resources.voice_model_badge_ready
import com.promenar.infinity.voice.resources.voice_model_card_asr_subtitle
import com.promenar.infinity.voice.resources.voice_model_card_asr_title
import com.promenar.infinity.voice.resources.voice_model_card_llm_subtitle
import com.promenar.infinity.voice.resources.voice_model_card_llm_title
import com.promenar.infinity.voice.resources.voice_model_card_refine_subtitle
import com.promenar.infinity.voice.resources.voice_model_card_refine_title
import com.promenar.infinity.voice.resources.voice_model_card_speaker_subtitle
import com.promenar.infinity.voice.resources.voice_model_card_speaker_title
import com.promenar.infinity.voice.resources.voice_model_delete_confirm_message
import com.promenar.infinity.voice.resources.voice_model_delete_confirm_title
import com.promenar.infinity.voice.resources.voice_model_delete_failed_notice
import com.promenar.infinity.voice.resources.voice_model_deleted_notice
import com.promenar.infinity.voice.resources.voice_model_import_failed_notice
import com.promenar.infinity.voice.resources.voice_model_import_invalid_ext_notice
import com.promenar.infinity.voice.resources.voice_model_import_invalid_header_notice
import com.promenar.infinity.voice.resources.voice_model_import_projector_notice
import com.promenar.infinity.voice.resources.voice_model_import_success_notice
import com.promenar.infinity.voice.resources.voice_model_importing_gguf
import com.promenar.infinity.voice.resources.voice_model_meta_installing
import com.promenar.infinity.voice.resources.voice_model_meta_local_resident
import com.promenar.infinity.voice.resources.voice_model_meta_voiceprint_support
import com.promenar.infinity.voice.resources.voice_model_summary_ready
import com.promenar.infinity.voice.resources.voice_model_summary_storage
import com.promenar.infinity.voice.resources.voice_model_switched_notice
import com.promenar.infinity.voice.resources.voice_settings_model_center_title
import com.promenar.infinity.voice.runtime.VoiceRuntimeGraph
import java.io.File
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.getString
import org.jetbrains.compose.resources.stringResource

private data class PendingModelDeletion(
    val cardId: VoiceModelCardId,
    val displayName: String,
    val sizeBytes: Long,
    val targetFileName: String? = null,
)

/**
 * P1-1 统一离线模型中心：
 * - 实时订阅 [VoiceRuntimeGraph.modelCenter] 状态并冷启动刷新磁盘占用；
 * - 顶部紧凑摘要栏展示离线模型总本地占用（`tnum`）与已就绪项数（如 `3 / 4`）；
 * - 4 张严格等高能力卡（实时语音转写 / 高精度精修 / 说话人区分 / 离线智能整理纯文本 GGUF），
 *   第 4 卡使用紧贴入口展开的 [InfinityDropdownMenu] + [InfinityMenuItem] 切换纯文本模型；
 * - 底部提供手动导入本地纯文本 `.gguf` 模型入口，校验 GGUF 头并拦截视觉投影器后拷贝入库。
 */
@Composable
internal fun VoiceModelCenterScreen(
    runtime: VoiceRuntimeGraph,
    platformHost: VoicePlatformHost,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val state by runtime.modelCenter.state.collectAsStateWithLifecycle()
    val summary = remember(state) { summarizeVoiceModelCenter(state) }
    val activeLlmCandidate = remember(state) { resolveActiveLocalLlmCandidate(state) }
    val scope = rememberCoroutineScope()
    val noticeController = LocalInfinityNoticeController.current
    val fontScale = LocalDensity.current.fontScale
    val cardHeight = if (fontScale > 1.15f) 128.dp else 110.dp

    var pendingDeletion by remember { mutableStateOf<PendingModelDeletion?>(null) }
    var deleting by remember { mutableStateOf(false) }
    var importingGguf by remember { mutableStateOf(false) }
    var llmDropdownExpanded by remember { mutableStateOf(false) }

    LaunchedEffect(runtime.modelCenter) {
        runtime.modelCenter.refresh()
    }

    BackHandler(enabled = true, onBack = onBack)

    fun handleManualImportGguf() {
        if (importingGguf) return
        platformHost.onPickLocalModelFile { pickedFile, displayName ->
            scope.launch {
                importingGguf = true
                try {
                    val validation = withContext(Dispatchers.IO) {
                        validateLocalGgufFile(
                            file = pickedFile,
                            displayName = displayName,
                            requirePhysicalFile = true,
                        )
                    }
                    when (validation) {
                        is VoiceLocalGgufValidationResult.InvalidExtension -> {
                            noticeController?.show(
                                severity = InfinityNoticeSeverity.ERROR,
                                message = getString(Res.string.voice_model_import_invalid_ext_notice),
                            )
                        }
                        is VoiceLocalGgufValidationResult.ProjectorNotAllowed -> {
                            noticeController?.show(
                                severity = InfinityNoticeSeverity.ERROR,
                                message = getString(Res.string.voice_model_import_projector_notice),
                            )
                        }
                        is VoiceLocalGgufValidationResult.InvalidHeader -> {
                            noticeController?.show(
                                severity = InfinityNoticeSeverity.ERROR,
                                message = getString(Res.string.voice_model_import_invalid_header_notice),
                            )
                        }
                        is VoiceLocalGgufValidationResult.UnreadableOrEmpty -> {
                            noticeController?.show(
                                severity = InfinityNoticeSeverity.ERROR,
                                message = getString(Res.string.voice_model_import_failed_notice),
                            )
                        }
                        is VoiceLocalGgufValidationResult.Valid -> {
                            val importResult = withContext(Dispatchers.IO) {
                                importValidatedGgufIntoStorage(
                                    sourceFile = validation.file,
                                    cleanFileName = validation.cleanFileName,
                                    cacheRoot = runtime.paths.cacheDir,
                                    runtime = runtime,
                                )
                            }
                            importResult.fold(
                                onSuccess = { stored ->
                                    runtime.modelCenter.selectDefaultLocalLlm(stored.fileName)
                                    runtime.modelCenter.refresh()
                                    val label = stored.modelName.ifBlank { stored.fileName }
                                    noticeController?.show(
                                        severity = InfinityNoticeSeverity.SUCCESS,
                                        message = getString(Res.string.voice_model_import_success_notice, label),
                                    )
                                },
                                onFailure = { error ->
                                    val fallback = getString(Res.string.voice_model_import_failed_notice)
                                    noticeController?.show(
                                        severity = InfinityNoticeSeverity.ERROR,
                                        message = error.message?.takeIf(String::isNotBlank) ?: fallback,
                                    )
                                },
                            )
                        }
                    }
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (_: Throwable) {
                    noticeController?.show(
                        severity = InfinityNoticeSeverity.ERROR,
                        message = getString(Res.string.voice_model_import_failed_notice),
                    )
                } finally {
                    cleanupTempFileIfInsideCache(file = pickedFile, cacheRoot = runtime.paths.cacheDir)
                    importingGguf = false
                }
            }
        }
    }

    InfinitySettingsPageLayout(
        title = stringResource(Res.string.voice_settings_model_center_title),
        onBack = onBack,
        modifier = modifier,
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(padding),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            VoiceModelCenterSummaryStrip(
                readyCount = summary.readyCount,
                totalCount = summary.totalCount,
                totalInstalledBytes = summary.totalInstalledBytes,
            )

            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                // 1. 实时语音转写（X-ASR）
                VoiceStandardModelCard(
                    icon = Icons.Rounded.GraphicEq,
                    title = stringResource(Res.string.voice_model_card_asr_title),
                    subtitle = stringResource(Res.string.voice_model_card_asr_subtitle),
                    card = state.realtimeAsr,
                    extraReadyMeta = stringResource(Res.string.voice_model_meta_local_resident),
                    extraMissingMeta = null,
                    cardHeight = cardHeight,
                    onDownload = { runtime.modelCenter.download(VoiceModelCardId.REALTIME_ASR) },
                    onCancelDownload = { runtime.modelCenter.pause(VoiceModelCardId.REALTIME_ASR) },
                    onRequestDelete = {
                        pendingDeletion = PendingModelDeletion(
                            cardId = VoiceModelCardId.REALTIME_ASR,
                            displayName = state.realtimeAsr.title,
                            sizeBytes = state.realtimeAsr.installedBytes.coerceAtLeast(state.realtimeAsr.expectedBytes),
                        )
                    },
                )

                // 2. 高精度精修（SenseVoice）
                VoiceStandardModelCard(
                    icon = Icons.Rounded.AutoFixHigh,
                    title = stringResource(Res.string.voice_model_card_refine_title),
                    subtitle = stringResource(Res.string.voice_model_card_refine_subtitle),
                    card = state.offlineRefine,
                    extraReadyMeta = null,
                    extraMissingMeta = null,
                    cardHeight = cardHeight,
                    onDownload = { runtime.modelCenter.download(VoiceModelCardId.OFFLINE_REFINE) },
                    onCancelDownload = { runtime.modelCenter.pause(VoiceModelCardId.OFFLINE_REFINE) },
                    onRequestDelete = {
                        pendingDeletion = PendingModelDeletion(
                            cardId = VoiceModelCardId.OFFLINE_REFINE,
                            displayName = state.offlineRefine.title,
                            sizeBytes = state.offlineRefine.installedBytes.coerceAtLeast(state.offlineRefine.expectedBytes),
                        )
                    },
                )

                // 3. 说话人区分（Pyannote + 声纹）
                VoiceStandardModelCard(
                    icon = Icons.Rounded.RecordVoiceOver,
                    title = stringResource(Res.string.voice_model_card_speaker_title),
                    subtitle = stringResource(Res.string.voice_model_card_speaker_subtitle),
                    card = state.speakerDiarization,
                    extraReadyMeta = stringResource(Res.string.voice_model_meta_voiceprint_support),
                    extraMissingMeta = stringResource(Res.string.voice_model_meta_voiceprint_support),
                    cardHeight = cardHeight,
                    onDownload = { runtime.modelCenter.download(VoiceModelCardId.SPEAKER_DIARIZATION) },
                    onCancelDownload = { runtime.modelCenter.pause(VoiceModelCardId.SPEAKER_DIARIZATION) },
                    onRequestDelete = {
                        pendingDeletion = PendingModelDeletion(
                            cardId = VoiceModelCardId.SPEAKER_DIARIZATION,
                            displayName = state.speakerDiarization.title,
                            sizeBytes = state.speakerDiarization.installedBytes.coerceAtLeast(state.speakerDiarization.expectedBytes),
                        )
                    },
                )

                // 4. 离线智能整理（纯文本端侧 GGUF，严格无视觉投影器）
                VoiceLocalLlmModelCard(
                    card = state.localSummaryLlm,
                    candidates = state.localLlmCandidates,
                    activeCandidate = activeLlmCandidate,
                    cardHeight = cardHeight,
                    dropdownExpanded = llmDropdownExpanded,
                    onDropdownExpandedChange = { llmDropdownExpanded = it },
                    onSelectCandidate = { candidate ->
                        llmDropdownExpanded = false
                        runtime.modelCenter.selectDefaultLocalLlm(candidate.fileName)
                        if (candidate.isInstalled) {
                            scope.launch {
                                noticeController?.show(
                                    severity = InfinityNoticeSeverity.SUCCESS,
                                    message = getString(
                                        Res.string.voice_model_switched_notice,
                                        candidate.displayName,
                                    ),
                                )
                            }
                        }
                    },
                    onDownload = { candidate ->
                        runtime.modelCenter.download(
                            cardId = VoiceModelCardId.LOCAL_SUMMARY_LLM,
                            recommendationId = candidate?.id,
                        )
                    },
                    onCancelDownload = { candidate ->
                        runtime.modelCenter.pause(
                            cardId = VoiceModelCardId.LOCAL_SUMMARY_LLM,
                            recommendationId = candidate?.id,
                        )
                    },
                    onRequestDelete = { candidate ->
                        llmDropdownExpanded = false
                        pendingDeletion = PendingModelDeletion(
                            cardId = VoiceModelCardId.LOCAL_SUMMARY_LLM,
                            displayName = candidate?.displayName ?: state.localSummaryLlm.title,
                            sizeBytes = candidate?.installedBytes?.takeIf { it > 0L }
                                ?: state.localSummaryLlm.installedBytes,
                            targetFileName = candidate?.fileName,
                        )
                    },
                )
            }

            if (importingGguf) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = stringResource(Res.string.voice_model_importing_gguf),
                        style = InfinityTypography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    InfinityLinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                }
            }

            InfinityButton(
                text = stringResource(Res.string.voice_model_action_import_gguf),
                onClick = ::handleManualImportGguf,
                modifier = Modifier.fillMaxWidth(),
                variant = InfinityButtonVariant.Subtle,
                size = InfinityButtonSize.Standard,
                icon = Icons.Rounded.FolderOpen,
                enabled = !importingGguf,
            )
        }
    }

    val deleteTarget = pendingDeletion
    if (deleteTarget != null) {
        InfinityConfirmDialog(
            title = stringResource(Res.string.voice_model_delete_confirm_title),
            message = stringResource(
                Res.string.voice_model_delete_confirm_message,
                deleteTarget.displayName,
                formatVoiceByteSize(deleteTarget.sizeBytes),
            ),
            confirmText = stringResource(Res.string.voice_model_action_delete),
            cancelText = stringResource(Res.string.voice_common_cancel),
            isDestructive = true,
            confirmEnabled = !deleting,
            cancelEnabled = !deleting,
            onCancel = {
                if (!deleting) pendingDeletion = null
            },
            onConfirm = {
                if (deleting) return@InfinityConfirmDialog
                deleting = true
                scope.launch {
                    try {
                        val result = runtime.modelCenter.delete(
                            cardId = deleteTarget.cardId,
                            fileNameOrRecommendationId = deleteTarget.targetFileName,
                        )
                        result.fold(
                            onSuccess = {
                                noticeController?.show(
                                    severity = InfinityNoticeSeverity.SUCCESS,
                                    message = getString(
                                        Res.string.voice_model_deleted_notice,
                                        deleteTarget.displayName,
                                    ),
                                )
                            },
                            onFailure = { error ->
                                val reason = error.message?.takeIf(String::isNotBlank) ?: deleteTarget.displayName
                                noticeController?.show(
                                    severity = InfinityNoticeSeverity.ERROR,
                                    message = getString(Res.string.voice_model_delete_failed_notice, reason),
                                )
                            },
                        )
                    } finally {
                        deleting = false
                        pendingDeletion = null
                    }
                }
            },
        )
    }
}

@Composable
private fun VoiceModelCenterSummaryStrip(
    readyCount: Int,
    totalCount: Int,
    totalInstalledBytes: Long,
) {
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Surface(
            shape = InfinityShapeTokens.Capsule,
            color = scheme.surfaceContainerHigh,
            border = BorderStroke(0.5.dp, scheme.outlineVariant.copy(alpha = 0.45f)),
        ) {
            Text(
                text = stringResource(Res.string.voice_model_summary_ready, readyCount, totalCount),
                style = InfinityTypography.labelMedium.copy(
                    fontWeight = FontWeight.Medium,
                    fontFeatureSettings = "tnum",
                ),
                color = if (readyCount == totalCount) scheme.primary else scheme.onSurfaceVariant,
                maxLines = 1,
                softWrap = false,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            )
        }
        Surface(
            shape = InfinityShapeTokens.Capsule,
            color = scheme.surfaceContainerHigh,
            border = BorderStroke(0.5.dp, scheme.outlineVariant.copy(alpha = 0.45f)),
        ) {
            Text(
                text = stringResource(
                    Res.string.voice_model_summary_storage,
                    formatVoiceByteSize(totalInstalledBytes),
                ),
                style = InfinityTypography.labelMedium.copy(fontFeatureSettings = "tnum"),
                color = scheme.onSurfaceVariant,
                maxLines = 1,
                softWrap = false,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            )
        }
    }
}

@Composable
private fun VoiceModelCapabilityCardShell(
    icon: ImageVector,
    title: String,
    subtitle: String,
    assetState: RecordingModelAssetState,
    cardHeight: Dp,
    bottomSlot: @Composable () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val dark = scheme.surface.luminance() < 0.5f
    val (badgeLabel, badgeTone) = resolveModelAssetBadge(assetState)

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .height(cardHeight),
        shape = InfinityShapeTokens.Large,
        color = scheme.surfaceContainerLow,
        border = BorderStroke(
            width = 0.5.dp,
            color = scheme.outlineVariant.copy(alpha = if (dark) 0.32f else 0.52f),
        ),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 14.dp, vertical = 12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Box(
                    modifier = Modifier
                        .padding(top = 2.dp)
                        .size(36.dp)
                        .clip(InfinityShapeTokens.Medium)
                        .background(scheme.primaryContainer.copy(alpha = 0.62f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = scheme.primary,
                        modifier = Modifier.size(19.dp),
                    )
                }
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        InfinityScrollingLine(modifier = Modifier.weight(1f)) {
                            Text(
                                text = title,
                                style = InfinityTypography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = scheme.onSurface,
                                maxLines = 1,
                                softWrap = false,
                            )
                        }
                        VoiceStatusBadge(
                            label = badgeLabel,
                            tone = badgeTone,
                        )
                    }
                    InfinityScrollingLine(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = subtitle,
                            style = InfinityTypography.bodySmall,
                            color = scheme.onSurfaceVariant,
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                }
            }

            Spacer(Modifier.weight(1f))

            bottomSlot()
        }
    }
}

@Composable
private fun VoiceStandardModelCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    card: VoiceModelCardState,
    extraReadyMeta: String?,
    extraMissingMeta: String?,
    cardHeight: Dp,
    onDownload: () -> Unit,
    onCancelDownload: () -> Unit,
    onRequestDelete: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    VoiceModelCapabilityCardShell(
        icon = icon,
        title = title,
        subtitle = subtitle,
        assetState = card.assetState,
        cardHeight = cardHeight,
    ) {
        when (val asset = card.assetState) {
            is RecordingModelAssetState.Downloading -> {
                VoiceModelDownloadingBottomRow(
                    downloadedBytes = asset.downloadedBytes,
                    totalBytes = asset.totalBytes.takeIf { it > 0L } ?: card.expectedBytes,
                    onCancelDownload = onCancelDownload,
                )
            }

            RecordingModelAssetState.Installing -> {
                VoiceModelInstallingBottomRow()
            }

            RecordingModelAssetState.Installed -> {
                val installedSize = formatVoiceByteSize(card.installedBytes.takeIf { it > 0L } ?: card.expectedBytes)
                val segments = listOfNotNull(installedSize, extraReadyMeta)
                Row(
                    modifier = Modifier.fillMaxWidth().height(34.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    InfinityScrollingLine(modifier = Modifier.weight(1f)) {
                        InfinityMetaLine(
                            segments = segments,
                            style = InfinityTypography.labelMedium.copy(fontFeatureSettings = "tnum"),
                            color = scheme.onSurfaceVariant,
                            maxLines = 1,
                        )
                    }
                    if (card.canDelete) {
                        Spacer(Modifier.width(8.dp))
                        InfinityButton(
                            text = stringResource(Res.string.voice_model_action_delete),
                            onClick = onRequestDelete,
                            variant = InfinityButtonVariant.Subtle,
                            size = InfinityButtonSize.Compact,
                        )
                    }
                }
            }

            is RecordingModelAssetState.Failed -> {
                val failureReason = asset.reason?.takeIf(String::isNotBlank)
                    ?: if (asset.messageCode >= 0) recordingMessageText(asset.messageCode) else null
                val sizeLabel = formatVoiceByteSize(card.expectedBytes)
                val segments = listOfNotNull(failureReason, sizeLabel)
                Row(
                    modifier = Modifier.fillMaxWidth().height(34.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    InfinityScrollingLine(modifier = Modifier.weight(1f)) {
                        InfinityMetaLine(
                            segments = segments,
                            style = InfinityTypography.labelMedium.copy(fontFeatureSettings = "tnum"),
                            color = scheme.error,
                            maxLines = 1,
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    InfinityButton(
                        text = stringResource(Res.string.voice_model_action_retry),
                        onClick = onDownload,
                        variant = InfinityButtonVariant.AccentSurface,
                        size = InfinityButtonSize.Compact,
                        icon = Icons.Rounded.Refresh,
                    )
                }
            }

            RecordingModelAssetState.Missing -> {
                val expectedSize = formatVoiceByteSize(card.expectedBytes)
                val segments = listOfNotNull(expectedSize, extraMissingMeta)
                Row(
                    modifier = Modifier.fillMaxWidth().height(34.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    InfinityScrollingLine(modifier = Modifier.weight(1f)) {
                        InfinityMetaLine(
                            segments = segments,
                            style = InfinityTypography.labelMedium.copy(fontFeatureSettings = "tnum"),
                            color = scheme.onSurfaceVariant,
                            maxLines = 1,
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    InfinityButton(
                        text = stringResource(Res.string.voice_model_action_download),
                        onClick = onDownload,
                        variant = InfinityButtonVariant.AccentSurface,
                        size = InfinityButtonSize.Compact,
                        icon = Icons.Rounded.Download,
                    )
                }
            }
        }
    }
}

@Composable
private fun VoiceLocalLlmModelCard(
    card: VoiceModelCardState,
    candidates: List<VoiceLocalLlmCandidateState>,
    activeCandidate: VoiceLocalLlmCandidateState?,
    cardHeight: Dp,
    dropdownExpanded: Boolean,
    onDropdownExpandedChange: (Boolean) -> Unit,
    onSelectCandidate: (VoiceLocalLlmCandidateState) -> Unit,
    onDownload: (VoiceLocalLlmCandidateState?) -> Unit,
    onCancelDownload: (VoiceLocalLlmCandidateState?) -> Unit,
    onRequestDelete: (VoiceLocalLlmCandidateState?) -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val effectiveAssetState = activeCandidate?.assetState ?: card.assetState
    val selectModelCd = stringResource(Res.string.voice_model_action_select_llm_cd)

    VoiceModelCapabilityCardShell(
        icon = Icons.Rounded.AutoAwesome,
        title = stringResource(Res.string.voice_model_card_llm_title),
        subtitle = stringResource(Res.string.voice_model_card_llm_subtitle),
        assetState = effectiveAssetState,
        cardHeight = cardHeight,
    ) {
        when (effectiveAssetState) {
            is RecordingModelAssetState.Downloading -> {
                VoiceModelDownloadingBottomRow(
                    downloadedBytes = effectiveAssetState.downloadedBytes,
                    totalBytes = effectiveAssetState.totalBytes.takeIf { it > 0L }
                        ?: activeCandidate?.expectedBytes
                        ?: card.expectedBytes,
                    onCancelDownload = { onCancelDownload(activeCandidate) },
                )
            }

            RecordingModelAssetState.Installing -> {
                VoiceModelInstallingBottomRow()
            }

            else -> {
                val activeBytes = when {
                    activeCandidate != null && activeCandidate.isInstalled && activeCandidate.installedBytes > 0L ->
                        activeCandidate.installedBytes
                    activeCandidate != null && activeCandidate.expectedBytes > 0L ->
                        activeCandidate.expectedBytes
                    card.installedBytes > 0L -> card.installedBytes
                    else -> card.expectedBytes
                }
                val isFailed = effectiveAssetState is RecordingModelAssetState.Failed
                val failureText = (effectiveAssetState as? RecordingModelAssetState.Failed)?.reason
                val leftMeta = listOfNotNull(
                    failureText?.takeIf(String::isNotBlank),
                    formatVoiceByteSize(activeBytes),
                )

                Row(
                    modifier = Modifier.fillMaxWidth().height(34.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    InfinityScrollingLine(modifier = Modifier.weight(1f)) {
                        InfinityMetaLine(
                            segments = leftMeta,
                            style = InfinityTypography.labelMedium.copy(fontFeatureSettings = "tnum"),
                            color = if (isFailed) scheme.error else scheme.onSurfaceVariant,
                            maxLines = 1,
                        )
                    }

                    if (candidates.isNotEmpty() && activeCandidate != null) {
                        Box {
                            InfinityButton(
                                onClick = { onDropdownExpandedChange(true) },
                                modifier = Modifier.semantics { contentDescription = selectModelCd },
                                variant = if (dropdownExpanded) {
                                    InfinityButtonVariant.AccentSurface
                                } else {
                                    InfinityButtonVariant.Surface
                                },
                                size = InfinityButtonSize.Compact,
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                            ) {
                                Text(
                                    text = activeCandidate.displayName,
                                    style = InfinityTypography.labelMedium.copy(
                                        fontWeight = FontWeight.Medium,
                                        fontFeatureSettings = "tnum",
                                    ),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.widthIn(max = 128.dp),
                                )
                                Spacer(Modifier.width(4.dp))
                                Icon(
                                    imageVector = Icons.Rounded.ExpandMore,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                )
                            }

                            InfinityDropdownMenu(
                                expanded = dropdownExpanded,
                                onDismissRequest = { onDropdownExpandedChange(false) },
                                alignToAnchorEnd = true,
                                minWidth = 204.dp,
                            ) {
                                candidates.forEach { candidate ->
                                    val sizeLabel = formatVoiceByteSize(
                                        if (candidate.isInstalled && candidate.installedBytes > 0L) {
                                            candidate.installedBytes
                                        } else {
                                            candidate.expectedBytes
                                        },
                                    )
                                    val itemSegments = buildList {
                                        add(candidate.displayName)
                                        add(sizeLabel)
                                        if (candidate.isInstalled) {
                                            add(stringResource(Res.string.voice_model_badge_ready))
                                        }
                                    }
                                    InfinityMenuItem(
                                        text = {
                                            InfinityMetaLine(
                                                segments = itemSegments,
                                                style = InfinityTypography.bodyMedium.copy(
                                                    fontFeatureSettings = "tnum",
                                                ),
                                                maxLines = 1,
                                            )
                                        },
                                        selected = candidate.fileName.equals(
                                            activeCandidate.fileName,
                                            ignoreCase = true,
                                        ),
                                        onClick = { onSelectCandidate(candidate) },
                                    )
                                }
                                if (activeCandidate.isInstalled) {
                                    InfinityMenuDivider()
                                    InfinityMenuItem(
                                        text = {
                                            Text(
                                                text = stringResource(Res.string.voice_model_action_delete_current),
                                                style = InfinityTypography.bodyMedium,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        },
                                        leadingIcon = {
                                            Icon(
                                                imageVector = Icons.Rounded.Delete,
                                                contentDescription = null,
                                                modifier = Modifier.size(18.dp),
                                            )
                                        },
                                        destructive = true,
                                        onClick = { onRequestDelete(activeCandidate) },
                                    )
                                }
                            }
                        }
                    }

                    if (activeCandidate == null || !activeCandidate.isInstalled) {
                        InfinityButton(
                            text = stringResource(
                                if (isFailed) {
                                    Res.string.voice_model_action_retry
                                } else {
                                    Res.string.voice_model_action_download
                                },
                            ),
                            onClick = { onDownload(activeCandidate) },
                            variant = InfinityButtonVariant.AccentSurface,
                            size = InfinityButtonSize.Compact,
                            icon = if (isFailed) Icons.Rounded.Refresh else Icons.Rounded.Download,
                        )
                    } else if (candidates.size <= 1) {
                        InfinityButton(
                            text = stringResource(Res.string.voice_model_action_delete),
                            onClick = { onRequestDelete(activeCandidate) },
                            variant = InfinityButtonVariant.Subtle,
                            size = InfinityButtonSize.Compact,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun VoiceModelDownloadingBottomRow(
    downloadedBytes: Long,
    totalBytes: Long,
    onCancelDownload: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val percent = computeVoiceDownloadPercent(downloadedBytes, totalBytes)
    val fraction = computeVoiceDownloadFraction(downloadedBytes, totalBytes)
    val progressLabel = "${formatVoiceByteSize(downloadedBytes)} / ${formatVoiceByteSize(totalBytes)}"

    Row(
        modifier = Modifier.fillMaxWidth().height(34.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            InfinityScrollingLine(modifier = Modifier.fillMaxWidth()) {
                InfinityMetaLine(
                    segments = listOf("$percent%", progressLabel),
                    style = InfinityTypography.labelMedium.copy(
                        fontWeight = FontWeight.SemiBold,
                        fontFeatureSettings = "tnum",
                    ),
                    color = scheme.primary,
                    maxLines = 1,
                )
            }
            InfinityLinearProgressIndicator(
                progress = { fraction },
                modifier = Modifier.fillMaxWidth().height(5.dp),
            )
        }
        InfinityIconButton(
            icon = Icons.Rounded.Close,
            contentDescription = stringResource(Res.string.voice_model_action_cancel_cd),
            onClick = onCancelDownload,
            variant = InfinityIconButtonVariant.Surface,
            size = InfinityIconButtonSize.Compact,
        )
    }
}

@Composable
private fun VoiceModelInstallingBottomRow() {
    val scheme = MaterialTheme.colorScheme
    Column(
        modifier = Modifier.fillMaxWidth().height(34.dp),
        verticalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Text(
            text = stringResource(Res.string.voice_model_meta_installing),
            style = InfinityTypography.labelMedium,
            color = scheme.primary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        InfinityLinearProgressIndicator(modifier = Modifier.fillMaxWidth().height(5.dp))
    }
}

@Composable
private fun resolveModelAssetBadge(state: RecordingModelAssetState): Pair<String, VoiceStatusTone> =
    when (state) {
        RecordingModelAssetState.Installed ->
            stringResource(Res.string.voice_model_badge_ready) to VoiceStatusTone.READY
        is RecordingModelAssetState.Downloading ->
            stringResource(Res.string.voice_model_badge_downloading) to VoiceStatusTone.ACTIVE
        RecordingModelAssetState.Installing ->
            stringResource(Res.string.voice_model_badge_installing) to VoiceStatusTone.ACTIVE
        is RecordingModelAssetState.Failed ->
            stringResource(Res.string.voice_model_badge_failed) to VoiceStatusTone.WARNING
        RecordingModelAssetState.Missing ->
            stringResource(Res.string.voice_model_badge_missing) to VoiceStatusTone.NEUTRAL
    }

private suspend fun importValidatedGgufIntoStorage(
    sourceFile: File,
    cleanFileName: String,
    cacheRoot: File,
    runtime: VoiceRuntimeGraph,
) = if (sourceFile.name.equals(cleanFileName, ignoreCase = true)) {
    runtime.localModelStorage.importFiles(listOf(sourceFile))
} else {
    val stagingBase = File(cacheRoot, "voice-gguf-rename-staging").apply { mkdirs() }
    val tempDir = Files.createTempDirectory(stagingBase.toPath(), "gguf-").toFile()
    val renamed = File(tempDir, cleanFileName)
    try {
        val linked = runCatching {
            Files.createLink(renamed.toPath(), sourceFile.toPath())
        }.isSuccess
        if (!linked) {
            Files.copy(sourceFile.toPath(), renamed.toPath(), StandardCopyOption.REPLACE_EXISTING)
        }
        runtime.localModelStorage.importFiles(listOf(renamed))
    } finally {
        runCatching { tempDir.deleteRecursively() }
    }
}

internal fun cleanupTempFileIfInsideCache(file: File, cacheRoot: File) {
    runCatching {
        val canonicalCache = cacheRoot.canonicalFile.toPath()
        val canonicalFile = file.canonicalFile.toPath()
        if (canonicalFile.startsWith(canonicalCache)) {
            file.delete()
            val parent = file.parentFile
            if (parent != null &&
                parent.canonicalFile.toPath().startsWith(canonicalCache) &&
                parent.canonicalFile != cacheRoot.canonicalFile &&
                parent.listFiles().isNullOrEmpty()
            ) {
                parent.delete()
            }
        }
    }
}
