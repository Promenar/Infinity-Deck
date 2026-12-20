@file:OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)

package com.promenar.infinity.voice.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.backhandler.BackHandler
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.promenar.infinity.platform.LocalPlatformCapabilities
import com.promenar.infinity.recording.RecordingAsrModelState
import com.promenar.infinity.recording.formatRecordingShortFileSize
import com.promenar.infinity.recording.recordingMessageText
import com.promenar.infinity.ui.common.BettboxListGroup
import com.promenar.infinity.ui.common.InfinityButton
import com.promenar.infinity.ui.common.InfinityButtonSize
import com.promenar.infinity.ui.common.InfinityButtonVariant
import com.promenar.infinity.ui.common.InfinityChoiceOptionCard
import com.promenar.infinity.ui.common.InfinityGroupDivider
import com.promenar.infinity.ui.common.InfinityIconButton
import com.promenar.infinity.ui.common.InfinityIconButtonSize
import com.promenar.infinity.ui.common.InfinityIconButtonVariant
import com.promenar.infinity.ui.common.InfinityLinearProgressIndicator
import com.promenar.infinity.ui.common.InfinityMetaLine
import com.promenar.infinity.ui.common.InfinityScrollingLine
import com.promenar.infinity.ui.common.network.rememberAnimationsEnabled
import com.promenar.infinity.ui.theme.InfinityMotion
import com.promenar.infinity.ui.theme.InfinityShapeTokens
import com.promenar.infinity.ui.theme.InfinitySpacing
import com.promenar.infinity.ui.theme.InfinityTypography
import com.promenar.infinity.voice.brand.VoiceOnboardingAiMode
import com.promenar.infinity.voice.resources.Res
import com.promenar.infinity.voice.resources.voice_common_back
import com.promenar.infinity.voice.resources.voice_onboarding_asr_download
import com.promenar.infinity.voice.resources.voice_onboarding_asr_installing
import com.promenar.infinity.voice.resources.voice_onboarding_asr_pause_cd
import com.promenar.infinity.voice.resources.voice_onboarding_asr_ready
import com.promenar.infinity.voice.resources.voice_onboarding_asr_retry
import com.promenar.infinity.voice.resources.voice_onboarding_asr_subtitle
import com.promenar.infinity.voice.resources.voice_onboarding_asr_title
import com.promenar.infinity.voice.resources.voice_onboarding_btn_continue
import com.promenar.infinity.voice.resources.voice_onboarding_btn_download_continue
import com.promenar.infinity.voice.resources.voice_onboarding_btn_open_config
import com.promenar.infinity.voice.resources.voice_onboarding_btn_skip_download
import com.promenar.infinity.voice.resources.voice_onboarding_btn_start_now
import com.promenar.infinity.voice.resources.voice_onboarding_btn_wait_download
import com.promenar.infinity.voice.resources.voice_onboarding_mic_allow
import com.promenar.infinity.voice.resources.voice_onboarding_mic_granted
import com.promenar.infinity.voice.resources.voice_onboarding_mic_settings
import com.promenar.infinity.voice.resources.voice_onboarding_mic_subtitle
import com.promenar.infinity.voice.resources.voice_onboarding_mic_title
import com.promenar.infinity.voice.resources.voice_onboarding_mode_local_subtitle
import com.promenar.infinity.voice.resources.voice_onboarding_mode_local_title
import com.promenar.infinity.voice.resources.voice_onboarding_mode_raw_subtitle
import com.promenar.infinity.voice.resources.voice_onboarding_mode_raw_title
import com.promenar.infinity.voice.resources.voice_onboarding_step2_subtitle
import com.promenar.infinity.voice.resources.voice_onboarding_step2_title
import com.promenar.infinity.voice.resources.voice_onboarding_tagline
import com.promenar.infinity.voice.runtime.VoiceRuntimeGraph
import kotlin.math.roundToInt
import org.jetbrains.compose.resources.stringResource

/**
 * P0-1 两步极简首次引导（自适应手机全屏与宽屏/桌面居中引导卡）：
 * - Step 1：品牌欢迎 + 麦克风权限授权 + 离线识别引擎（X-ASR）实时状态与一键下载/跳过；
 * - Step 2：AI 整理模式选择（纯离线转写 / 端侧离线智能整理），完成后写入 [VoiceRuntimeGraph.onboardingStore]。
 */
@Composable
internal fun VoiceOnboardingScreen(
    runtime: VoiceRuntimeGraph,
    platformHost: VoicePlatformHost,
    onCompleted: (openSettingsSubRoute: VoiceSettingsSubRoute?) -> Unit,
    modifier: Modifier = Modifier,
) {
    val asrState by runtime.controller.asrModel.collectAsStateWithLifecycle()
    val onboardingSnapshot by runtime.onboardingStore.state.collectAsStateWithLifecycle()
    val animationsEnabled = rememberAnimationsEnabled()
    val capabilities = LocalPlatformCapabilities.current

    var stepOrdinal by rememberSaveable { mutableStateOf(VoiceOnboardingStep.PREPARE_ENGINE.ordinal) }
    var micGranted by rememberSaveable { mutableStateOf(false) }
    var micDenied by rememberSaveable { mutableStateOf(false) }
    var skippedDownload by rememberSaveable { mutableStateOf(onboardingSnapshot.offlineModelDownloadSkipped) }
    var selectedAiModeName by rememberSaveable {
        val initial = onboardingSnapshot.aiMode
            .takeIf { it == VoiceOnboardingAiMode.LOCAL_OFFLINE || it == VoiceOnboardingAiMode.TRANSCRIPT_ONLY }
            ?: VoiceOnboardingAiMode.TRANSCRIPT_ONLY
        mutableStateOf(initial.name)
    }

    val flowState = VoiceOnboardingFlowState(
        step = VoiceOnboardingStep.entries.getOrElse(stepOrdinal) { VoiceOnboardingStep.PREPARE_ENGINE },
        micPermissionGranted = micGranted,
        micPermissionDenied = micDenied,
        offlineDownloadSkipped = skippedDownload,
        selectedAiMode = VoiceOnboardingAiMode.entries.firstOrNull { it.name == selectedAiModeName }
            ?: VoiceOnboardingAiMode.TRANSCRIPT_ONLY,
    )

    fun dispatch(event: VoiceOnboardingEvent) {
        val next = reduceVoiceOnboardingEvent(flowState, event, asrState)
        stepOrdinal = next.step.ordinal
        micGranted = next.micPermissionGranted
        micDenied = next.micPermissionDenied
        skippedDownload = next.offlineDownloadSkipped
        selectedAiModeName = next.selectedAiMode.name
        if (event is VoiceOnboardingEvent.SkipAsrDownload) {
            runtime.onboardingStore.markOfflineModelDownloadSkipped(true)
        }
    }

    fun finishOnboarding(openConfigSubRoute: VoiceSettingsSubRoute? = null) {
        val chosenMode = flowState.selectedAiMode
        runtime.controller.setMode(null, mapOnboardingAiModeToRecordingMode(chosenMode))
        runtime.onboardingStore.completeWith(
            offlineModelDownloadSkipped = flowState.offlineDownloadSkipped && asrState !is RecordingAsrModelState.Installed,
            aiMode = chosenMode,
        )
        onCompleted(openConfigSubRoute)
    }

    BackHandler(enabled = flowState.step == VoiceOnboardingStep.CHOOSE_AI_MODE) {
        dispatch(VoiceOnboardingEvent.BackToStep1)
    }

    val scheme = MaterialTheme.colorScheme
    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(scheme.background)
            .windowInsetsPadding(WindowInsets.safeDrawing),
    ) {
        val wideCardLayout = maxWidth >= 840.dp || platformHost.isDesktopWindow || capabilities.isDesktop
        val topTrafficLightClearance = if (capabilities.supportsNativeMacWindowChrome) 28.dp else 0.dp

        AnimatedContent(
            targetState = flowState.step,
            transitionSpec = {
                if (animationsEnabled) {
                    InfinityMotion.sharedAxisX(forward = targetState == VoiceOnboardingStep.CHOOSE_AI_MODE)
                } else {
                    EnterTransition.None togetherWith ExitTransition.None
                }
            },
            modifier = Modifier.fillMaxSize(),
            label = "voice_onboarding_step",
        ) { activeStep ->
            if (wideCardLayout) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(top = topTrafficLightClearance)
                        .padding(32.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Surface(
                        modifier = Modifier.widthIn(max = 560.dp).fillMaxWidth(),
                        shape = RoundedCornerShape(20.dp),
                        color = scheme.surfaceContainerLow,
                        border = BorderStroke(0.5.dp, scheme.outlineVariant.copy(alpha = 0.5f)),
                    ) {
                        when (activeStep) {
                            VoiceOnboardingStep.PREPARE_ENGINE -> VoiceOnboardingStep1DesktopContent(
                                brandName = runtime.brand.displayName,
                                asrState = asrState,
                                asrExpectedBytes = runtime.controller.asrModelDownloadBytes,
                                micGranted = flowState.micPermissionGranted,
                                micDenied = flowState.micPermissionDenied,
                                onRequestMic = {
                                    platformHost.onRequestMicrophonePermission { granted ->
                                        dispatch(VoiceOnboardingEvent.MicrophonePermissionResult(granted))
                                    }
                                },
                                onOpenMicSettings = platformHost.onOpenSystemMicrophoneSettings,
                                onDownloadAsr = runtime.controller::downloadAsrModel,
                                onCancelAsr = runtime.controller::cancelAsrModelDownload,
                                onContinue = { dispatch(VoiceOnboardingEvent.ContinueWithInstalledAsr) },
                                onSkipDownload = { dispatch(VoiceOnboardingEvent.SkipAsrDownload) },
                            )
                            VoiceOnboardingStep.CHOOSE_AI_MODE -> VoiceOnboardingStep2Content(
                                wideCard = true,
                                selectedMode = flowState.selectedAiMode,
                                onSelectMode = { dispatch(VoiceOnboardingEvent.SelectAiMode(it)) },
                                onBack = { dispatch(VoiceOnboardingEvent.BackToStep1) },
                                onCompleteStart = { finishOnboarding(null) },
                                onOpenSettingsRoute = { route -> finishOnboarding(route) },
                            )
                        }
                    }
                }
            } else {
                when (activeStep) {
                    VoiceOnboardingStep.PREPARE_ENGINE -> VoiceOnboardingStep1MobileContent(
                        brandName = runtime.brand.displayName,
                        asrState = asrState,
                        asrExpectedBytes = runtime.controller.asrModelDownloadBytes,
                        micGranted = flowState.micPermissionGranted,
                        micDenied = flowState.micPermissionDenied,
                        onRequestMic = {
                            platformHost.onRequestMicrophonePermission { granted ->
                                dispatch(VoiceOnboardingEvent.MicrophonePermissionResult(granted))
                            }
                        },
                        onOpenMicSettings = platformHost.onOpenSystemMicrophoneSettings,
                        onDownloadAsr = runtime.controller::downloadAsrModel,
                        onCancelAsr = runtime.controller::cancelAsrModelDownload,
                        onContinue = { dispatch(VoiceOnboardingEvent.ContinueWithInstalledAsr) },
                        onSkipDownload = { dispatch(VoiceOnboardingEvent.SkipAsrDownload) },
                    )
                    VoiceOnboardingStep.CHOOSE_AI_MODE -> VoiceOnboardingStep2Content(
                        wideCard = false,
                        selectedMode = flowState.selectedAiMode,
                        onSelectMode = { dispatch(VoiceOnboardingEvent.SelectAiMode(it)) },
                        onBack = { dispatch(VoiceOnboardingEvent.BackToStep1) },
                        onCompleteStart = { finishOnboarding(null) },
                        onOpenSettingsRoute = { route -> finishOnboarding(route) },
                    )
                }
            }
        }
    }
}

@Composable
private fun VoiceOnboardingStep1MobileContent(
    brandName: String,
    asrState: RecordingAsrModelState,
    asrExpectedBytes: Long,
    micGranted: Boolean,
    micDenied: Boolean,
    onRequestMic: () -> Unit,
    onOpenMicSettings: (() -> Unit)?,
    onDownloadAsr: () -> Unit,
    onCancelAsr: () -> Unit,
    onContinue: () -> Unit,
    onSkipDownload: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = InfinitySpacing.ScreenHorizontal, vertical = 20.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().height(40.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.End,
        ) {
            VoiceStepPill("1 / 2")
        }

        Spacer(Modifier.height(20.dp))

        VoiceBrandGlyph(size = 56.dp)
        Spacer(Modifier.height(16.dp))
        Text(
            text = brandName,
            style = InfinityTypography.headlineLarge,
            color = scheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = stringResource(Res.string.voice_onboarding_tagline),
            style = InfinityTypography.bodyMedium,
            color = scheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )

        Spacer(Modifier.height(28.dp))

        VoiceOnboardingStep1Cards(
            asrState = asrState,
            asrExpectedBytes = asrExpectedBytes,
            micGranted = micGranted,
            micDenied = micDenied,
            onRequestMic = onRequestMic,
            onOpenMicSettings = onOpenMicSettings,
            onDownloadAsr = onDownloadAsr,
            onCancelAsr = onCancelAsr,
        )

        Spacer(Modifier.weight(1f))
        Spacer(Modifier.height(24.dp))

        VoiceOnboardingStep1Actions(
            wideCard = false,
            asrState = asrState,
            onDownloadAsr = onDownloadAsr,
            onContinue = onContinue,
            onSkipDownload = onSkipDownload,
        )
    }
}

@Composable
private fun VoiceOnboardingStep1DesktopContent(
    brandName: String,
    asrState: RecordingAsrModelState,
    asrExpectedBytes: Long,
    micGranted: Boolean,
    micDenied: Boolean,
    onRequestMic: () -> Unit,
    onOpenMicSettings: (() -> Unit)?,
    onDownloadAsr: () -> Unit,
    onCancelAsr: () -> Unit,
    onContinue: () -> Unit,
    onSkipDownload: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    Column(
        modifier = Modifier.fillMaxWidth().padding(28.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            VoiceBrandGlyph(size = 48.dp)
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = brandName,
                    style = InfinityTypography.headlineMedium,
                    color = scheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = stringResource(Res.string.voice_onboarding_tagline),
                    style = InfinityTypography.bodySmall,
                    color = scheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            VoiceStepPill("1 / 2")
        }

        VoiceOnboardingStep1Cards(
            asrState = asrState,
            asrExpectedBytes = asrExpectedBytes,
            micGranted = micGranted,
            micDenied = micDenied,
            onRequestMic = onRequestMic,
            onOpenMicSettings = onOpenMicSettings,
            onDownloadAsr = onDownloadAsr,
            onCancelAsr = onCancelAsr,
        )

        VoiceOnboardingStep1Actions(
            wideCard = true,
            asrState = asrState,
            onDownloadAsr = onDownloadAsr,
            onContinue = onContinue,
            onSkipDownload = onSkipDownload,
        )
    }
}

@Composable
private fun VoiceOnboardingStep1Cards(
    asrState: RecordingAsrModelState,
    asrExpectedBytes: Long,
    micGranted: Boolean,
    micDenied: Boolean,
    onRequestMic: () -> Unit,
    onOpenMicSettings: (() -> Unit)?,
    onDownloadAsr: () -> Unit,
    onCancelAsr: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    BettboxListGroup(modifier = Modifier.fillMaxWidth()) {
        // 卡片 1：麦克风权限授权行
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 72.dp)
                .padding(horizontal = InfinitySpacing.RowHorizontal, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(InfinitySpacing.Medium),
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(InfinityShapeTokens.Medium)
                    .background(scheme.primaryContainer.copy(alpha = 0.6f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Mic,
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
                        text = stringResource(Res.string.voice_onboarding_mic_title),
                        style = InfinityTypography.titleSmall.copy(fontWeight = FontWeight.Medium),
                        color = scheme.onSurface,
                        maxLines = 1,
                        softWrap = false,
                    )
                }
                InfinityScrollingLine(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = stringResource(Res.string.voice_onboarding_mic_subtitle),
                        style = InfinityTypography.bodySmall,
                        color = scheme.onSurfaceVariant,
                        maxLines = 1,
                        softWrap = false,
                    )
                }
            }
            when {
                micGranted -> VoiceStatusBadge(
                    label = stringResource(Res.string.voice_onboarding_mic_granted),
                    tone = VoiceStatusTone.READY,
                )
                micDenied && onOpenMicSettings != null -> InfinityButton(
                    text = stringResource(Res.string.voice_onboarding_mic_settings),
                    onClick = onOpenMicSettings,
                    variant = InfinityButtonVariant.Surface,
                    size = InfinityButtonSize.Compact,
                )
                else -> InfinityButton(
                    text = stringResource(Res.string.voice_onboarding_mic_allow),
                    onClick = onRequestMic,
                    variant = InfinityButtonVariant.Primary,
                    size = InfinityButtonSize.Compact,
                )
            }
        }

        InfinityGroupDivider()

        // 卡片 2：基础离线识别引擎（实时响应 runtime.controller.asrModel，强制 tnum）
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 72.dp)
                .padding(horizontal = InfinitySpacing.RowHorizontal, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(InfinitySpacing.Medium),
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(InfinityShapeTokens.Medium)
                        .background(scheme.primaryContainer.copy(alpha = 0.6f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.GraphicEq,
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
                            text = stringResource(Res.string.voice_onboarding_asr_title),
                            style = InfinityTypography.titleSmall.copy(fontWeight = FontWeight.Medium),
                            color = scheme.onSurface,
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                    InfinityScrollingLine(modifier = Modifier.fillMaxWidth()) {
                        when (asrState) {
                            is RecordingAsrModelState.Downloading -> {
                                val total = asrState.totalBytes.coerceAtLeast(1L)
                                val pct = ((asrState.downloadedBytes.toDouble() / total.toDouble()) * 100.0)
                                    .roundToInt()
                                    .coerceIn(0, 100)
                                val downloadedLabel = formatRecordingShortFileSize(asrState.downloadedBytes)
                                val totalLabel = formatRecordingShortFileSize(asrState.totalBytes)
                                InfinityMetaLine(
                                    segments = listOf("$pct%", "$downloadedLabel / $totalLabel"),
                                    style = InfinityTypography.bodySmall.copy(fontFeatureSettings = "tnum"),
                                    color = scheme.primary,
                                    maxLines = 1,
                                )
                            }
                            RecordingAsrModelState.Installing -> Text(
                                text = stringResource(Res.string.voice_onboarding_asr_installing),
                                style = InfinityTypography.bodySmall,
                                color = scheme.primary,
                                maxLines = 1,
                                softWrap = false,
                            )
                            RecordingAsrModelState.Installed -> Text(
                                text = stringResource(Res.string.voice_onboarding_asr_subtitle),
                                style = InfinityTypography.bodySmall,
                                color = scheme.onSurfaceVariant,
                                maxLines = 1,
                                softWrap = false,
                            )
                            is RecordingAsrModelState.Failed -> Text(
                                text = recordingMessageText(asrState.message),
                                style = InfinityTypography.bodySmall,
                                color = scheme.error,
                                maxLines = 1,
                                softWrap = false,
                            )
                            RecordingAsrModelState.Missing -> {
                                val expectedSize = formatRecordingShortFileSize(asrExpectedBytes)
                                InfinityMetaLine(
                                    segments = listOf(
                                        stringResource(Res.string.voice_onboarding_asr_subtitle),
                                        expectedSize,
                                    ),
                                    style = InfinityTypography.bodySmall.copy(fontFeatureSettings = "tnum"),
                                    color = scheme.onSurfaceVariant,
                                    maxLines = 1,
                                )
                            }
                        }
                    }
                }
                when (asrState) {
                    is RecordingAsrModelState.Downloading -> InfinityIconButton(
                        icon = Icons.Rounded.Pause,
                        contentDescription = stringResource(Res.string.voice_onboarding_asr_pause_cd),
                        onClick = onCancelAsr,
                        variant = InfinityIconButtonVariant.Surface,
                        size = InfinityIconButtonSize.Compact,
                    )
                    RecordingAsrModelState.Installing -> Unit
                    RecordingAsrModelState.Installed -> VoiceStatusBadge(
                        label = stringResource(Res.string.voice_onboarding_asr_ready),
                        tone = VoiceStatusTone.READY,
                    )
                    is RecordingAsrModelState.Failed -> InfinityButton(
                        text = stringResource(Res.string.voice_onboarding_asr_retry),
                        onClick = onDownloadAsr,
                        variant = InfinityButtonVariant.Surface,
                        size = InfinityButtonSize.Compact,
                    )
                    RecordingAsrModelState.Missing -> InfinityButton(
                        text = stringResource(Res.string.voice_onboarding_asr_download),
                        onClick = onDownloadAsr,
                        variant = InfinityButtonVariant.Surface,
                        size = InfinityButtonSize.Compact,
                    )
                }
            }
            when (asrState) {
                is RecordingAsrModelState.Downloading -> {
                    val total = asrState.totalBytes.coerceAtLeast(1L)
                    val fraction = (asrState.downloadedBytes.toFloat() / total.toFloat()).coerceIn(0f, 1f)
                    InfinityLinearProgressIndicator(
                        progress = { fraction },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                RecordingAsrModelState.Installing -> {
                    InfinityLinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                }
                else -> Unit
            }
        }
    }
}

@Composable
private fun VoiceOnboardingStep1Actions(
    wideCard: Boolean,
    asrState: RecordingAsrModelState,
    onDownloadAsr: () -> Unit,
    onContinue: () -> Unit,
    onSkipDownload: () -> Unit,
) {
    val isReady = asrState is RecordingAsrModelState.Installed
    val isDownloadingOrInstalling = asrState is RecordingAsrModelState.Downloading ||
        asrState is RecordingAsrModelState.Installing

    val primaryText = when {
        isReady -> stringResource(Res.string.voice_onboarding_btn_continue)
        isDownloadingOrInstalling -> stringResource(Res.string.voice_onboarding_btn_wait_download)
        else -> stringResource(Res.string.voice_onboarding_btn_download_continue)
    }
    val primaryAction: () -> Unit = when {
        isReady -> onContinue
        isDownloadingOrInstalling -> ({})
        else -> onDownloadAsr
    }

    if (wideCard) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (!isReady) {
                InfinityButton(
                    text = stringResource(Res.string.voice_onboarding_btn_skip_download),
                    onClick = onSkipDownload,
                    variant = InfinityButtonVariant.Subtle,
                    size = InfinityButtonSize.Standard,
                )
            }
            Spacer(Modifier.weight(1f))
            InfinityButton(
                text = primaryText,
                onClick = primaryAction,
                variant = InfinityButtonVariant.Primary,
                size = InfinityButtonSize.Standard,
                enabled = !isDownloadingOrInstalling,
            )
        }
    } else {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            InfinityButton(
                text = primaryText,
                onClick = primaryAction,
                variant = InfinityButtonVariant.Primary,
                size = InfinityButtonSize.Large,
                enabled = !isDownloadingOrInstalling,
                modifier = Modifier.fillMaxWidth(),
            )
            if (!isReady) {
                InfinityButton(
                    text = stringResource(Res.string.voice_onboarding_btn_skip_download),
                    onClick = onSkipDownload,
                    variant = InfinityButtonVariant.Subtle,
                    size = InfinityButtonSize.Standard,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

@Composable
private fun VoiceOnboardingStep2Content(
    wideCard: Boolean,
    selectedMode: VoiceOnboardingAiMode,
    onSelectMode: (VoiceOnboardingAiMode) -> Unit,
    onBack: () -> Unit,
    onCompleteStart: () -> Unit,
    onOpenSettingsRoute: (VoiceSettingsSubRoute) -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val configTargetRoute = when (selectedMode) {
        VoiceOnboardingAiMode.LOCAL_OFFLINE -> VoiceSettingsSubRoute.P1_OFFLINE_MODEL_CENTER
        VoiceOnboardingAiMode.CLOUD_BYOK,
        VoiceOnboardingAiMode.TRANSCRIPT_ONLY,
        VoiceOnboardingAiMode.UNCONFIGURED,
        -> null
    }

    Column(
        modifier = if (wideCard) {
            Modifier.fillMaxWidth().padding(28.dp)
        } else {
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = InfinitySpacing.ScreenHorizontal, vertical = 20.dp)
        },
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().height(40.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            InfinityIconButton(
                icon = Icons.AutoMirrored.Rounded.ArrowBack,
                contentDescription = stringResource(Res.string.voice_common_back),
                onClick = onBack,
                variant = InfinityIconButtonVariant.Ghost,
                size = if (wideCard) InfinityIconButtonSize.Compact else InfinityIconButtonSize.Standard,
            )
            VoiceStepPill("2 / 2")
        }

        Spacer(Modifier.height(if (wideCard) 14.dp else 20.dp))

        Text(
            text = stringResource(Res.string.voice_onboarding_step2_title),
            style = if (wideCard) InfinityTypography.headlineMedium else InfinityTypography.headlineLarge,
            color = scheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = stringResource(Res.string.voice_onboarding_step2_subtitle),
            style = InfinityTypography.bodyMedium,
            color = scheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )

        Spacer(Modifier.height(22.dp))

        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            InfinityChoiceOptionCard(
                selected = selectedMode == VoiceOnboardingAiMode.TRANSCRIPT_ONLY,
                title = stringResource(Res.string.voice_onboarding_mode_raw_title),
                subtitle = stringResource(Res.string.voice_onboarding_mode_raw_subtitle),
                icon = Icons.Rounded.GraphicEq,
                onClick = { onSelectMode(VoiceOnboardingAiMode.TRANSCRIPT_ONLY) },
            )
            InfinityChoiceOptionCard(
                selected = selectedMode == VoiceOnboardingAiMode.LOCAL_OFFLINE,
                title = stringResource(Res.string.voice_onboarding_mode_local_title),
                subtitle = stringResource(Res.string.voice_onboarding_mode_local_subtitle),
                icon = Icons.Rounded.AutoAwesome,
                onClick = { onSelectMode(VoiceOnboardingAiMode.LOCAL_OFFLINE) },
            )
        }

        if (!wideCard) {
            Spacer(Modifier.weight(1f))
        }
        Spacer(Modifier.height(24.dp))

        if (wideCard) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (configTargetRoute != null) {
                    InfinityButton(
                        text = stringResource(Res.string.voice_onboarding_btn_open_config),
                        onClick = { onOpenSettingsRoute(configTargetRoute) },
                        variant = InfinityButtonVariant.Surface,
                        size = InfinityButtonSize.Standard,
                    )
                }
                Spacer(Modifier.weight(1f))
                InfinityButton(
                    text = stringResource(Res.string.voice_onboarding_btn_start_now),
                    onClick = onCompleteStart,
                    variant = InfinityButtonVariant.Primary,
                    size = InfinityButtonSize.Standard,
                    icon = Icons.Rounded.Mic,
                )
            }
        } else {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                InfinityButton(
                    text = stringResource(Res.string.voice_onboarding_btn_start_now),
                    onClick = onCompleteStart,
                    variant = InfinityButtonVariant.Primary,
                    size = InfinityButtonSize.Large,
                    icon = Icons.Rounded.Mic,
                    modifier = Modifier.fillMaxWidth(),
                )
                if (configTargetRoute != null) {
                    InfinityButton(
                        text = stringResource(Res.string.voice_onboarding_btn_open_config),
                        onClick = { onOpenSettingsRoute(configTargetRoute) },
                        variant = InfinityButtonVariant.Surface,
                        size = InfinityButtonSize.Standard,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }
    }
}
