@file:OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)

package com.promenar.infinity.recording

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.backhandler.BackHandler
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.promenar.infinity.data.local.inference.RecordingModelPackage
import com.promenar.infinity.data.model.catalog.LocalModelPurpose
import com.promenar.infinity.data.model.catalog.LocalModelRecommendation
import com.promenar.infinity.data.model.catalog.LocalModelRecommendationLoader
import com.promenar.infinity.data.model.catalog.LocalModelTier
import com.promenar.infinity.platform.PlatformFormatters
import com.promenar.infinity.recording.resources.Res
import com.promenar.infinity.recording.resources.recording_setup_asr
import com.promenar.infinity.recording.resources.recording_setup_asr_detail
import com.promenar.infinity.recording.resources.recording_setup_continue
import com.promenar.infinity.recording.resources.recording_setup_download
import com.promenar.infinity.recording.resources.recording_setup_download_action
import com.promenar.infinity.recording.resources.recording_setup_enter
import com.promenar.infinity.recording.resources.recording_setup_heading
import com.promenar.infinity.recording.resources.recording_setup_intro
import com.promenar.infinity.recording.resources.recording_setup_local
import com.promenar.infinity.recording.resources.recording_setup_local_detail
import com.promenar.infinity.recording.resources.recording_setup_local_ready_with_model
import com.promenar.infinity.recording.resources.recording_setup_local_recommended_detail
import com.promenar.infinity.recording.resources.recording_setup_local_recommended_title
import com.promenar.infinity.recording.resources.recording_setup_mb
import com.promenar.infinity.recording.resources.recording_setup_pause
import com.promenar.infinity.recording.resources.recording_setup_paused
import com.promenar.infinity.recording.resources.recording_setup_percent
import com.promenar.infinity.recording.resources.recording_setup_preparing
import com.promenar.infinity.recording.resources.recording_setup_ready
import com.promenar.infinity.recording.resources.recording_setup_recommended
import com.promenar.infinity.recording.resources.recording_setup_refine
import com.promenar.infinity.recording.resources.recording_setup_refine_detail
import com.promenar.infinity.recording.resources.recording_setup_retry
import com.promenar.infinity.recording.resources.recording_setup_skip
import com.promenar.infinity.recording.resources.recording_setup_speakers
import com.promenar.infinity.recording.resources.recording_setup_speakers_detail
import com.promenar.infinity.recording.resources.recording_setup_tier_balanced
import com.promenar.infinity.recording.resources.recording_setup_tier_light
import com.promenar.infinity.recording.resources.recording_setup_title
import com.promenar.infinity.recording.resources.recording_setup_total_ready
import com.promenar.infinity.ui.common.InfinityLinearProgressIndicator
import com.promenar.infinity.ui.common.InfinityPageLayout
import com.promenar.infinity.ui.common.InfinityPillButton
import com.promenar.infinity.ui.common.InfinityPillTone
import com.promenar.infinity.ui.common.InfinityScrollingLine
import com.promenar.infinity.ui.theme.InfinityMotion
import com.promenar.infinity.ui.theme.InfinityShapeTokens
import com.promenar.infinity.ui.theme.InfinitySpacing
import com.promenar.infinity.ui.theme.InfinityTypography
import com.promenar.infinity.ui.theme.rememberLastNonNull
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

private enum class SetupModelId {
    ASR,
    REFINE,
    SPEAKERS,
    LOCAL,
}

private data class SetupModel(
    val id: SetupModelId,
    val title: StringResource,
    val detail: StringResource,
    val detailTextOverride: String? = null,
    val bytes: Long,
    val installed: Boolean,
    val downloaded: Long,
    val selected: Boolean,
    val recommended: Boolean = false,
    val toggle: (Boolean) -> Unit,
)

@Composable
fun RecordingSetupPage(
    controller: RecordingController,
    onFinish: () -> Unit,
    firstRun: Boolean = true,
    supportsLocalInference: Boolean = LocalRecordingUiHostConfig.current.localInferenceAvailable,
    recommendations: List<LocalModelRecommendation> =
        LocalRecordingUiHostConfig.current.localRecommendations ?: remember { LocalModelRecommendationLoader.current() },
) {
    val screenState by controller.state.collectAsStateWithLifecycle()
    val asr by controller.asrModel.collectAsStateWithLifecycle()
    val refine by controller.refineModel.collectAsStateWithLifecycle()
    val speaker by controller.speakerModel.collectAsStateWithLifecycle()
    val gguf by controller.recommendedModel.state.collectAsStateWithLifecycle()
    val catalogRecommendations = recommendations
    val supportsLocal = supportsLocalInference
    LaunchedEffect(controller, supportsLocal) {
        if (supportsLocal) controller.refreshLocalModelOptions()
    }
    val starterTiers = remember(catalogRecommendations) {
        val candidates = catalogRecommendations.filter { LocalModelPurpose.RECORDING_ORGANIZE in it.purposes }
        if (candidates.isEmpty()) listOf(RecordingModelPackage.recommendation)
        else candidates.sortedBy { if (it.tier == LocalModelTier.LIGHT) 0 else 1 }
    }
    val defaultRecId = remember(starterTiers) {
        val manifestId = runCatching { controller.recommendedModel.manifest.id }.getOrNull()
        starterTiers.firstOrNull { it.id == manifestId }?.id ?: starterTiers.last().id
    }
    var selectedRecId by rememberSaveable(defaultRecId) { mutableStateOf(defaultRecId) }
    val selectedRec: LocalModelRecommendation = starterTiers.firstOrNull { it.id == selectedRecId } ?: starterTiers.last()
    val recommendRefine = screenState.refineCapability != RecordingRefineCapability.STREAMING_ONLY
    var useAsr by rememberSaveable { mutableStateOf(true) }
    var useRefineOverride by rememberSaveable { mutableStateOf<Boolean?>(null) }
    val useRefine = useRefineOverride ?: recommendRefine
    var useSpeaker by rememberSaveable { mutableStateOf(false) }
    var useLocal by rememberSaveable { mutableStateOf(false) }
    var started by rememberSaveable { mutableStateOf(false) }
    var paused by rememberSaveable { mutableStateOf(false) }
    val installedLocalChatName = remember(screenState.localModelOptions, screenState.preferredLocalModelFileName, screenState.localLabel) {
        val preferred = screenState.preferredLocalModelFileName
        screenState.localModelOptions.firstOrNull { preferred != null && it.fileName.equals(preferred, ignoreCase = true) }?.displayName
            ?: screenState.localModelOptions.firstOrNull()?.displayName
            ?: screenState.localLabel
    }
    val localInstalled = remember(gguf, supportsLocal, installedLocalChatName) {
        supportsLocal && (installedLocalChatName != null || controller.recommendedModel.installed())
    }
    val readyLocalDetail = installedLocalChatName?.let {
        stringResource(Res.string.recording_setup_local_ready_with_model, it)
    }
    val running = asr.busy() || refine.busy() || speaker.busy() || gguf?.isDownloading == true
    val failed = asr is RecordingAsrModelState.Failed ||
        refine is RecordingAsrModelState.Failed ||
        speaker is RecordingAsrModelState.Failed ||
        gguf?.error != null
    val models = buildList {
        add(
            SetupModel(
                id = SetupModelId.ASR,
                title = Res.string.recording_setup_asr,
                detail = Res.string.recording_setup_asr_detail,
                bytes = controller.asrModelDownloadBytes,
                installed = asr == RecordingAsrModelState.Installed,
                downloaded = asr.bytes(controller.asrModelDownloadBytes),
                selected = useAsr,
            ) { useAsr = it },
        )
        add(
            SetupModel(
                id = SetupModelId.REFINE,
                title = Res.string.recording_setup_refine,
                detail = Res.string.recording_setup_refine_detail,
                bytes = controller.refineModelDownloadBytes,
                installed = refine == RecordingAsrModelState.Installed,
                downloaded = refine.bytes(controller.refineModelDownloadBytes),
                selected = useRefine,
                recommended = recommendRefine,
            ) { useRefineOverride = it },
        )
        add(
            SetupModel(
                id = SetupModelId.SPEAKERS,
                title = Res.string.recording_setup_speakers,
                detail = Res.string.recording_setup_speakers_detail,
                bytes = RecordingSpeakerModelManager.DOWNLOAD_BYTES,
                installed = speaker == RecordingAsrModelState.Installed,
                downloaded = speaker.bytes(RecordingSpeakerModelManager.DOWNLOAD_BYTES),
                selected = useSpeaker,
            ) { useSpeaker = it },
        )
        if (supportsLocal) {
            add(
                SetupModel(
                    id = SetupModelId.LOCAL,
                    title = if (localInstalled) Res.string.recording_setup_local else Res.string.recording_setup_local_recommended_title,
                    detail = if (localInstalled) Res.string.recording_setup_local_detail else Res.string.recording_setup_local_recommended_detail,
                    detailTextOverride = if (localInstalled) readyLocalDetail else null,
                    bytes = selectedRec.bytes,
                    installed = localInstalled,
                    downloaded = if (localInstalled) selectedRec.bytes else gguf?.downloadedBytes ?: 0,
                    selected = useLocal,
                ) { useLocal = it },
            )
        }
    }
    val selected = models.filter { model ->
        model.selected || when (model.id) {
            SetupModelId.ASR -> asr.busy()
            SetupModelId.REFINE -> refine.busy()
            SetupModelId.SPEAKERS -> speaker.busy()
            SetupModelId.LOCAL -> gguf?.isDownloading == true
        }
    }
    val pendingBytes = selected.filterNot { it.installed }.sumOf { it.bytes }
    val complete = started && pendingBytes == 0L
    val totalBytes = selected.sumOf { it.bytes }
    val progress = (selected.sumOf { it.downloaded }.toFloat() / totalBytes.coerceAtLeast(1)).coerceIn(0f, 1f)
    val status: StringResource? = when {
        complete -> Res.string.recording_setup_total_ready
        running -> Res.string.recording_setup_preparing
        paused -> Res.string.recording_setup_paused
        failed || started -> Res.string.recording_setup_retry
        else -> null
    }
    BackHandler(enabled = firstRun, onBack = onFinish)
    InfinityPageLayout(
        title = stringResource(if (firstRun) Res.string.recording_setup_heading else Res.string.recording_setup_title),
        onBack = onFinish,
        scrollable = false,
        bodyPadding = PaddingValues(),
    ) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
            Column(Modifier.widthIn(max = 510.dp).fillMaxWidth().fillMaxHeight().padding(horizontal = 20.dp)) {
                Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(top = 17.dp, bottom = 14.dp)) {
                    if (firstRun) {
                        Surface(shape = RoundedCornerShape(15.dp), color = MaterialTheme.colorScheme.secondaryContainer) {
                            Box(Modifier.size(44.dp), contentAlignment = Alignment.Center) {
                                Icon(Icons.Rounded.Download, null, tint = MaterialTheme.colorScheme.primary)
                            }
                        }
                        Spacer(Modifier.height(13.dp))
                        Text(stringResource(Res.string.recording_setup_title), style = InfinityTypography.headlineSmall)
                    }
                    Text(
                        text = stringResource(Res.string.recording_setup_intro),
                        style = InfinityTypography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = if (firstRun) 6.dp else 0.dp, bottom = 14.dp),
                    )
                    Surface(shape = RoundedCornerShape(17.dp), color = MaterialTheme.colorScheme.surfaceContainer) {
                        Column {
                            models.forEachIndexed { index, model ->
                                if (index != 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                val enabled = !model.installed && !running && !paused
                                Row(
                                    Modifier.fillMaxWidth()
                                        .heightIn(min = 68.dp)
                                        .toggleable(
                                            model in selected || model.installed,
                                            enabled = enabled,
                                            role = Role.Checkbox,
                                            onValueChange = model.toggle,
                                        )
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    Checkbox(checked = model in selected || model.installed, onCheckedChange = null, enabled = enabled)
                                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(InfinitySpacing.XSmall + 2.dp),
                                        ) {
                                            InfinityScrollingLine(Modifier.weight(1f, fill = false)) {
                                                Text(
                                                    text = stringResource(model.title),
                                                    style = InfinityTypography.titleSmall,
                                                    maxLines = 1,
                                                    softWrap = false,
                                                )
                                            }
                                            if (model.recommended) {
                                                Surface(
                                                    shape = RoundedCornerShape(999.dp),
                                                    color = MaterialTheme.colorScheme.primaryContainer,
                                                ) {
                                                    Text(
                                                        text = stringResource(Res.string.recording_setup_recommended),
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                                        maxLines = 1,
                                                        softWrap = false,
                                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                                    )
                                                }
                                            }
                                        }
                                        InfinityScrollingLine(Modifier.fillMaxWidth()) {
                                            Text(
                                                text = model.detailTextOverride ?: stringResource(model.detail),
                                                style = InfinityTypography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                softWrap = false,
                                            )
                                        }
                                        if (model.id == SetupModelId.LOCAL && !model.installed && starterTiers.size > 1) {
                                            Row(
                                                modifier = Modifier.padding(top = 6.dp),
                                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            ) {
                                                starterTiers.forEach { tierRec ->
                                                    val isSelected = tierRec.id == selectedRec.id
                                                    val shortParam = tierRec.displayName.substringAfterLast('-', tierRec.displayName)
                                                    val pillText = if (tierRec.tier == LocalModelTier.LIGHT) {
                                                        stringResource(
                                                            Res.string.recording_setup_tier_light,
                                                            shortParam,
                                                            PlatformFormatters.formatFileSize(tierRec.bytes),
                                                        )
                                                    } else {
                                                        stringResource(Res.string.recording_setup_tier_balanced, shortParam)
                                                    }
                                                    val scheme = MaterialTheme.colorScheme
                                                    Surface(
                                                        shape = RoundedCornerShape(999.dp),
                                                        color = if (isSelected) scheme.primaryContainer else scheme.surfaceContainerHigh,
                                                        border = BorderStroke(
                                                            1.dp,
                                                            if (isSelected) scheme.primary.copy(alpha = 0.45f)
                                                            else scheme.outlineVariant.copy(alpha = 0.4f),
                                                        ),
                                                        modifier = Modifier.clickable(enabled = !running && !paused, role = Role.RadioButton) {
                                                            selectedRecId = tierRec.id
                                                            useLocal = true
                                                        },
                                                    ) {
                                                        Text(
                                                            text = pillText,
                                                            style = MaterialTheme.typography.labelSmall.copy(
                                                                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                                                            ),
                                                            color = if (isSelected) scheme.primary else scheme.onSurfaceVariant,
                                                            maxLines = 1,
                                                            softWrap = false,
                                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                    Text(
                                        text = if (model.installed) stringResource(Res.string.recording_setup_ready)
                                        else stringResource(Res.string.recording_setup_mb, (model.bytes + 500_000) / 1_000_000),
                                        style = InfinityTypography.labelMedium.copy(fontFeatureSettings = "tnum"),
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Ellipsis,
                                        color = if (model.installed) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }
                    val lastStatus = rememberLastNonNull(status)
                    AnimatedVisibility(
                        visible = status != null,
                        enter = InfinityMotion.expandIn,
                        exit = InfinityMotion.shrinkOut,
                        modifier = Modifier.padding(top = 12.dp),
                    ) {
                        if (lastStatus != null) {
                            Surface(shape = InfinityShapeTokens.Field, color = MaterialTheme.colorScheme.surfaceContainer) {
                                Column(
                                    Modifier
                                        .fillMaxWidth()
                                        .animateContentSize(InfinityMotion.contentSizeSpec())
                                        .padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Text(stringResource(lastStatus), style = InfinityTypography.titleSmall)
                                    AnimatedVisibility(
                                        visible = !complete,
                                        enter = InfinityMotion.expandIn,
                                        exit = InfinityMotion.shrinkOut,
                                    ) {
                                        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                            InfinityLinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth())
                                            Text(stringResource(Res.string.recording_setup_percent, (progress * 100).toInt()), style = InfinityTypography.bodySmall)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                val skipAlpha by animateFloatAsState(
                    targetValue = if (complete) 0.35f else 1f,
                    animationSpec = tween(InfinityMotion.DurationShort),
                    label = "recording_setup_skip_alpha",
                )
                val primarySlot = when {
                    complete -> RecordingSetupPrimarySlot.ENTER
                    running -> RecordingSetupPrimarySlot.PAUSE
                    else -> RecordingSetupPrimarySlot.DOWNLOAD
                }
                Row(
                    Modifier.fillMaxWidth().padding(bottom = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(InfinitySpacing.Small),
                ) {
                    InfinityPillButton(
                        text = stringResource(if (!firstRun || running) Res.string.recording_setup_enter else Res.string.recording_setup_skip),
                        onClick = onFinish,
                        tone = InfinityPillTone.NEUTRAL,
                        enabled = !complete,
                        modifier = Modifier.weight(1f).alpha(skipAlpha).testTag("recording-setup-skip"),
                    )
                    AnimatedContent(
                        targetState = primarySlot,
                        transitionSpec = { InfinityMotion.fadeThrough() },
                        modifier = Modifier.weight(1f),
                        label = "recording_setup_primary_slot",
                    ) { slot ->
                        when (slot) {
                            RecordingSetupPrimarySlot.ENTER -> InfinityPillButton(
                                text = stringResource(Res.string.recording_setup_enter),
                                onClick = onFinish,
                                tone = InfinityPillTone.PRIMARY,
                                modifier = Modifier.fillMaxWidth(),
                            )
                            RecordingSetupPrimarySlot.PAUSE -> InfinityPillButton(
                                text = stringResource(Res.string.recording_setup_pause),
                                onClick = {
                                    paused = true
                                    if (asr.busy()) { useAsr = true; controller.cancelAsrModelDownload() }
                                    if (refine.busy()) { useRefineOverride = true; controller.cancelRefineModelDownload() }
                                    if (speaker.busy()) { useSpeaker = true; controller.cancelSpeakerModel() }
                                    if (gguf?.isDownloading == true) { useLocal = true; controller.recommendedModel.pause() }
                                },
                                modifier = Modifier.fillMaxWidth(),
                            )
                            RecordingSetupPrimarySlot.DOWNLOAD -> InfinityPillButton(
                                text = when {
                                    paused || failed -> stringResource(Res.string.recording_setup_continue)
                                    pendingBytes == 0L -> stringResource(Res.string.recording_setup_download_action)
                                    else -> stringResource(Res.string.recording_setup_download, (pendingBytes + 500_000) / 1_000_000)
                                },
                                onClick = {
                                    started = true
                                    paused = false
                                    if (useAsr && asr != RecordingAsrModelState.Installed) controller.downloadAsrModel()
                                    if (useRefine && refine != RecordingAsrModelState.Installed) controller.downloadRefineModel()
                                    if (useSpeaker && speaker != RecordingAsrModelState.Installed) controller.downloadSpeakerModel()
                                    if (supportsLocal && useLocal && !localInstalled) {
                                        controller.recommendedModel.start(selectedRec)
                                    }
                                },
                                enabled = pendingBytes > 0,
                                tone = InfinityPillTone.PRIMARY,
                                icon = Icons.Rounded.Download,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }
                }
            }
        }
    }
}

private enum class RecordingSetupPrimarySlot {
    ENTER,
    PAUSE,
    DOWNLOAD,
}

private fun RecordingAsrModelState.busy() = this is RecordingAsrModelState.Downloading || this == RecordingAsrModelState.Installing

private fun RecordingAsrModelState.bytes(total: Long) = when (this) {
    is RecordingAsrModelState.Downloading -> downloadedBytes
    RecordingAsrModelState.Installing, RecordingAsrModelState.Installed -> total
    else -> 0L
}
