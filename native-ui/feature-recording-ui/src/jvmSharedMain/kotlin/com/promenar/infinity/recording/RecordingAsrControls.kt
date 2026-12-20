package com.promenar.infinity.recording

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.promenar.infinity.design.resources.Res as DesignRes
import com.promenar.infinity.design.resources.shared_btn_retry
import com.promenar.infinity.recording.resources.Res
import com.promenar.infinity.recording.resources.recording_asr_audio_only
import com.promenar.infinity.recording.resources.recording_asr_download
import com.promenar.infinity.recording.resources.recording_asr_downloading
import com.promenar.infinity.recording.resources.recording_asr_installed
import com.promenar.infinity.recording.resources.recording_asr_installing
import com.promenar.infinity.recording.resources.recording_asr_missing
import com.promenar.infinity.recording.resources.recording_asr_size
import com.promenar.infinity.recording.resources.recording_asr_title
import com.promenar.infinity.recording.resources.recording_cancel
import com.promenar.infinity.recording.resources.recording_progress_label
import com.promenar.infinity.recording.resources.recording_refine_active_deferred
import com.promenar.infinity.recording.resources.recording_refine_active_realtime
import com.promenar.infinity.recording.resources.recording_refine_active_uninstalled
import com.promenar.infinity.recording.resources.recording_refine_degraded_notice
import com.promenar.infinity.recording.resources.recording_refine_description
import com.promenar.infinity.recording.resources.recording_refine_downloading
import com.promenar.infinity.recording.resources.recording_refine_hardware_recommended
import com.promenar.infinity.recording.resources.recording_refine_installing
import com.promenar.infinity.recording.resources.recording_refine_mode_always
import com.promenar.infinity.recording.resources.recording_refine_mode_auto
import com.promenar.infinity.recording.resources.recording_refine_mode_off
import com.promenar.infinity.recording.resources.recording_refine_size
import com.promenar.infinity.recording.resources.recording_refine_strategy_title
import com.promenar.infinity.recording.resources.recording_refine_title
import com.promenar.infinity.recording.resources.recording_speaker_model
import com.promenar.infinity.recording.resources.recording_speaker_model_missing
import com.promenar.infinity.recording.resources.recording_speaker_model_size
import com.promenar.infinity.ui.common.InfinityLinearProgressIndicator
import com.promenar.infinity.ui.common.InfinityPillButton
import com.promenar.infinity.ui.common.InfinityPillTone
import com.promenar.infinity.ui.common.InfinityScrollingLine
import com.promenar.infinity.ui.common.InfinitySegment
import com.promenar.infinity.ui.common.InfinitySegmentedControl
import com.promenar.infinity.ui.theme.InfinityMotion
import com.promenar.infinity.ui.theme.InfinitySpacing
import com.promenar.infinity.ui.theme.InfinityTypography
import com.promenar.infinity.ui.theme.infinityDomainColors
import com.promenar.infinity.ui.theme.keepCjkTailTogether
import com.promenar.infinity.ui.theme.rememberLastNonNull
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

@Composable
fun RecordingAsrControls(
    state: RecordingAsrModelState,
    onDownload: () -> Unit,
    onCancel: () -> Unit,
    inTranscript: Boolean = false,
    speaker: Boolean = false,
) {
    val spec = RecordingAsrPackage.CURRENT
    val modelTitle = if (speaker) Res.string.recording_speaker_model else Res.string.recording_asr_title
    val modelMissing = if (speaker) Res.string.recording_speaker_model_missing else Res.string.recording_asr_missing
    val installedBytes = if (speaker) RecordingSpeakerModelManager.INSTALLED_BYTES else spec.installedBytes
    val installed = state == RecordingAsrModelState.Installed
    val titleRes = if (inTranscript && !installed) modelMissing else modelTitle
    val sizeRes = if (speaker) Res.string.recording_speaker_model_size else Res.string.recording_asr_size
    val noteText = if (inTranscript && !speaker && state == RecordingAsrModelState.Missing) {
        stringResource(Res.string.recording_asr_audio_only)
    } else {
        null
    }
    RecordingModelPackageCard(
        icon = if (speaker) Icons.Rounded.Memory else Icons.Rounded.GraphicEq,
        title = stringResource(titleRes),
        sizeLine = stringResource(
            sizeRes,
            (installedBytes + 500_000) / 1_000_000,
        ),
        description = noteText,
        state = state,
        downloadingLabel = Res.string.recording_asr_downloading,
        installingLabel = Res.string.recording_asr_installing,
        onDownload = onDownload,
        onCancel = onCancel,
    )
}

@Composable
fun RecordingRefineControls(
    state: RecordingAsrModelState,
    capability: RecordingRefineCapability,
    onDownload: () -> Unit,
    onCancel: () -> Unit,
) {
    val sizeMb = ((RecordingRefinePackage.CURRENT.bytes + 500_000) / 1_000_000).toInt()
    val badge = if (capability != RecordingRefineCapability.STREAMING_ONLY) {
        stringResource(Res.string.recording_refine_hardware_recommended)
    } else {
        null
    }
    RecordingModelPackageCard(
        icon = Icons.Rounded.AutoAwesome,
        title = stringResource(Res.string.recording_refine_title),
        sizeLine = stringResource(Res.string.recording_refine_size, sizeMb),
        description = stringResource(Res.string.recording_refine_description),
        badge = badge,
        state = state,
        downloadingLabel = Res.string.recording_refine_downloading,
        installingLabel = Res.string.recording_refine_installing,
        onDownload = onDownload,
        onCancel = onCancel,
    )
}

@Composable
fun RecordingRefineStrategyControls(
    selectedMode: RecordingRefineMode,
    capability: RecordingRefineCapability,
    refineInstalled: Boolean,
    runtimeDegraded: Boolean,
    onSelectMode: (RecordingRefineMode) -> Unit,
) {
    val effectiveStrategy = RecordingHardwareAdvisor.resolveStrategy(
        mode = selectedMode,
        refineModelInstalled = refineInstalled,
        capability = capability,
        runtimeDegraded = runtimeDegraded,
    )
    val isDegradedNotice = runtimeDegraded && selectedMode == RecordingRefineMode.AUTO && refineInstalled
    val footnoteText = when {
        !refineInstalled -> stringResource(Res.string.recording_refine_active_uninstalled)
        isDegradedNotice -> stringResource(Res.string.recording_refine_degraded_notice)
        effectiveStrategy == RecordingRefineStrategy.REALTIME_AND_DEFERRED ->
            stringResource(Res.string.recording_refine_active_realtime)
        effectiveStrategy == RecordingRefineStrategy.DEFERRED_ONLY ->
            stringResource(Res.string.recording_refine_active_deferred)
        else -> null
    }
    val lastFootnote = rememberLastNonNull(footnoteText)
    Column(
        Modifier
            .fillMaxWidth()
            .animateContentSize(InfinityMotion.contentSizeSpec())
            .padding(InfinitySpacing.RowHorizontal),
        verticalArrangement = Arrangement.spacedBy(InfinitySpacing.Small),
    ) {
        Text(
            text = stringResource(Res.string.recording_refine_strategy_title),
            style = InfinityTypography.titleSmall,
        )
        InfinitySegmentedControl(
            segments = listOf(
                InfinitySegment(RecordingRefineMode.AUTO, stringResource(Res.string.recording_refine_mode_auto)),
                InfinitySegment(RecordingRefineMode.ALWAYS_ON, stringResource(Res.string.recording_refine_mode_always)),
                InfinitySegment(RecordingRefineMode.OFF, stringResource(Res.string.recording_refine_mode_off)),
            ),
            selected = selectedMode,
            onSelect = onSelectMode,
            fillWidth = true,
            compact = true,
        )
        AnimatedVisibility(
            visible = !footnoteText.isNullOrBlank(),
            enter = InfinityMotion.expandIn,
            exit = InfinityMotion.shrinkOut,
        ) {
            lastFootnote?.let { text ->
                Text(
                    text = text.keepCjkTailTogether(),
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp, lineHeight = 17.sp),
                    color = if (isDegradedNotice) {
                        MaterialTheme.infinityDomainColors.warning
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.78f)
                    },
                )
            }
        }
    }
}

private enum class RecordingModelCardSlot {
    DOWNLOAD,
    RETRY,
    WORKING,
    INSTALLED,
}

@Composable
private fun RecordingModelPackageCard(
    icon: ImageVector,
    title: String,
    sizeLine: String,
    description: String? = null,
    badge: String? = null,
    state: RecordingAsrModelState,
    downloadingLabel: StringResource,
    installingLabel: StringResource,
    onDownload: () -> Unit,
    onCancel: () -> Unit,
) {
    val activeDownloading = state as? RecordingAsrModelState.Downloading
    val lastDownloading = rememberLastNonNull(activeDownloading, title)
    val failedState = state as? RecordingAsrModelState.Failed
    val lastFailed = rememberLastNonNull(failedState, title)
    val lastDescription = rememberLastNonNull(description?.takeIf { it.isNotBlank() }, title)
    val isWorking = state is RecordingAsrModelState.Downloading || state == RecordingAsrModelState.Installing
    val progress = if (state == RecordingAsrModelState.Installing) {
        null
    } else {
        lastDownloading?.let { (it.downloadedBytes.toFloat() / it.totalBytes.coerceAtLeast(1)).coerceIn(0f, 1f) }
    }
    val actionSlot = when (state) {
        RecordingAsrModelState.Missing -> RecordingModelCardSlot.DOWNLOAD
        is RecordingAsrModelState.Failed -> RecordingModelCardSlot.RETRY
        is RecordingAsrModelState.Downloading, RecordingAsrModelState.Installing -> RecordingModelCardSlot.WORKING
        RecordingAsrModelState.Installed -> RecordingModelCardSlot.INSTALLED
    }
    val subtitleText = when (state) {
        is RecordingAsrModelState.Downloading -> {
            val pct = (((state.downloadedBytes.toFloat() / state.totalBytes.coerceAtLeast(1)).coerceIn(0f, 1f)) * 100).toInt()
            stringResource(Res.string.recording_progress_label, stringResource(downloadingLabel), pct)
        }
        RecordingAsrModelState.Installing -> stringResource(installingLabel)
        else -> sizeLine
    }
    Column(
        Modifier
            .fillMaxWidth()
            .animateContentSize(InfinityMotion.contentSizeSpec())
            .padding(InfinitySpacing.RowHorizontal),
        verticalArrangement = Arrangement.spacedBy(InfinitySpacing.Small),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(InfinitySpacing.Small),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(20.dp),
                tint = MaterialTheme.colorScheme.primary,
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(InfinitySpacing.Small),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    InfinityScrollingLine(Modifier.weight(1f, fill = false)) {
                        Text(
                            text = title,
                            style = InfinityTypography.titleSmall,
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                    if (!badge.isNullOrBlank()) {
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer,
                        ) {
                            Text(
                                text = badge,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
                InfinityScrollingLine(Modifier.fillMaxWidth()) {
                    Text(
                        text = subtitleText,
                        style = InfinityTypography.bodySmall.copy(fontFeatureSettings = "tnum"),
                        color = if (isWorking) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        softWrap = false,
                    )
                }
            }
            AnimatedContent(
                targetState = actionSlot,
                transitionSpec = { InfinityMotion.fadeThrough() },
                label = "recording_model_card_action",
            ) { slot ->
                when (slot) {
                    RecordingModelCardSlot.DOWNLOAD -> InfinityPillButton(
                        text = stringResource(Res.string.recording_asr_download),
                        onClick = onDownload,
                        tone = InfinityPillTone.PRIMARY,
                        icon = Icons.Rounded.Download,
                        compact = true,
                    )
                    RecordingModelCardSlot.RETRY -> InfinityPillButton(
                        text = stringResource(DesignRes.string.shared_btn_retry),
                        onClick = onDownload,
                        tone = InfinityPillTone.PRIMARY,
                        icon = Icons.Rounded.Download,
                        compact = true,
                    )
                    RecordingModelCardSlot.WORKING -> InfinityPillButton(
                        text = stringResource(Res.string.recording_cancel),
                        onClick = onCancel,
                        tone = InfinityPillTone.NEUTRAL,
                        compact = true,
                    )
                    RecordingModelCardSlot.INSTALLED -> Row(
                        modifier = Modifier.heightIn(min = 32.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CheckCircle,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                            tint = MaterialTheme.colorScheme.primary,
                        )
                        Text(
                            stringResource(Res.string.recording_asr_installed),
                            style = InfinityTypography.bodySmall,
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
        AnimatedVisibility(
            visible = !description.isNullOrBlank(),
            enter = InfinityMotion.expandIn,
            exit = InfinityMotion.shrinkOut,
        ) {
            if (lastDescription != null) {
                Text(
                    text = lastDescription,
                    style = InfinityTypography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        AnimatedVisibility(
            visible = failedState != null,
            enter = InfinityMotion.expandIn,
            exit = InfinityMotion.shrinkOut,
        ) {
            if (lastFailed != null) {
                Text(
                    recordingMessageText(lastFailed.message),
                    style = InfinityTypography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                )
            }
        }
        AnimatedVisibility(
            visible = isWorking,
            enter = InfinityMotion.expandIn,
            exit = InfinityMotion.shrinkOut,
        ) {
            if (progress == null) InfinityLinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            else InfinityLinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth())
        }
    }
}

@Composable
fun RecordingWorkProgress(label: StringResource, progress: Float?, onCancel: () -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .animateContentSize(InfinityMotion.contentSizeSpec()),
        verticalArrangement = Arrangement.spacedBy(InfinitySpacing.XSmall),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(InfinitySpacing.Small),
        ) {
            InfinityScrollingLine(Modifier.weight(1f)) {
                Text(
                    text = if (progress == null) stringResource(label) else stringResource(Res.string.recording_progress_label, stringResource(label), (progress * 100).toInt()),
                    style = InfinityTypography.bodySmall.copy(fontFeatureSettings = "tnum"),
                    maxLines = 1,
                    softWrap = false,
                )
            }
            InfinityPillButton(
                text = stringResource(Res.string.recording_cancel),
                onClick = onCancel,
                tone = InfinityPillTone.NEUTRAL,
                compact = true,
            )
        }
        if (progress == null) InfinityLinearProgressIndicator(modifier = Modifier.fillMaxWidth())
        else InfinityLinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth())
    }
}
