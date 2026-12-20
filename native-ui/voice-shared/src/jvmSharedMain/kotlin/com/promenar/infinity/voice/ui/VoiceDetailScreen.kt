@file:OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)

package com.promenar.infinity.voice.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.IosShare
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.backhandler.BackHandler
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.promenar.infinity.recording.LocalRecordingUiHostConfig
import com.promenar.infinity.recording.RecordingAsrModelState
import com.promenar.infinity.recording.RecordingConfirm
import com.promenar.infinity.recording.RecordingDialog
import com.promenar.infinity.recording.RecordingDialogActions
import com.promenar.infinity.recording.RecordingDialogGroup
import com.promenar.infinity.recording.RecordingDialogRow
import com.promenar.infinity.recording.RecordingEditorContent
import com.promenar.infinity.recording.RecordingInlineEditor
import com.promenar.infinity.recording.RecordingInputDeviceSheet
import com.promenar.infinity.recording.RecordingLanguage
import com.promenar.infinity.recording.RecordingPhase
import com.promenar.infinity.recording.RecordingRoute
import com.promenar.infinity.recording.RecordingSession
import com.promenar.infinity.recording.RecordingSpeakerSelection
import com.promenar.infinity.recording.RecordingSpeakerSheet
import com.promenar.infinity.recording.RecordingUiHostConfig
import com.promenar.infinity.recording.RecordingUiMessage
import com.promenar.infinity.recording.RecordingWorkspaceSettings
import com.promenar.infinity.recording.chooseRecordingRoute
import com.promenar.infinity.recording.effectiveRecordingHotwords
import com.promenar.infinity.recording.recordingCanRecognize
import com.promenar.infinity.recording.recordingTimestamp
import com.promenar.infinity.recording.recordingUiMessageCode
import com.promenar.infinity.recording.resources.Res as RecordingRes
import com.promenar.infinity.recording.resources.recording_allow
import com.promenar.infinity.recording.resources.recording_append_detail
import com.promenar.infinity.recording.resources.recording_append_start
import com.promenar.infinity.recording.resources.recording_consent_detail
import com.promenar.infinity.recording.resources.recording_dialog_append_position
import com.promenar.infinity.recording.resources.recording_dialog_finish_cleanup
import com.promenar.infinity.recording.resources.recording_dialog_keep_editing
import com.promenar.infinity.recording.resources.recording_dialog_manual_kept
import com.promenar.infinity.recording.resources.recording_dialog_recognize_keep
import com.promenar.infinity.recording.resources.recording_dialog_recognize_replace
import com.promenar.infinity.recording.resources.recording_dialog_start_recognition
import com.promenar.infinity.recording.resources.recording_dialog_title
import com.promenar.infinity.recording.resources.recording_discard
import com.promenar.infinity.recording.resources.recording_discard_all
import com.promenar.infinity.recording.resources.recording_discard_append
import com.promenar.infinity.recording.resources.recording_discard_append_detail
import com.promenar.infinity.recording.resources.recording_discard_append_question
import com.promenar.infinity.recording.resources.recording_discard_cloud
import com.promenar.infinity.recording.resources.recording_discard_detail
import com.promenar.infinity.recording.resources.recording_discard_edit_detail
import com.promenar.infinity.recording.resources.recording_discard_edit_question
import com.promenar.infinity.recording.resources.recording_discard_question
import com.promenar.infinity.recording.resources.recording_enable_cloud
import com.promenar.infinity.recording.resources.recording_finish_detail
import com.promenar.infinity.recording.resources.recording_finish_question
import com.promenar.infinity.recording.resources.recording_finish_save
import com.promenar.infinity.recording.resources.recording_recognize
import com.promenar.infinity.recording.resources.recording_recognize_raw_only
import com.promenar.infinity.recording.resources.recording_recognize_rewrite
import com.promenar.infinity.recording.resources.recording_rename_title
import com.promenar.infinity.recording.resources.recording_reorganize_language
import com.promenar.infinity.recording.resources.recording_resume
import com.promenar.infinity.recording.resources.recording_return_active
import com.promenar.infinity.recording.resources.recording_save
import com.promenar.infinity.recording.resources.recording_ui_delete
import com.promenar.infinity.recording.resources.recording_ui_delete_confirm
import com.promenar.infinity.recording.resources.recording_ui_delete_detail
import com.promenar.infinity.recording.resources.recording_ui_delete_detail_document
import com.promenar.infinity.recording.resources.recording_ui_reprocess
import com.promenar.infinity.recording.stripStandaloneRecordingSeekLines
import com.promenar.infinity.ui.common.InfinityBottomSheet
import com.promenar.infinity.ui.common.InfinityConfirmDialog
import com.promenar.infinity.ui.common.InfinityDropdownMenu
import com.promenar.infinity.ui.common.InfinityMenuDivider
import com.promenar.infinity.ui.common.InfinityMenuItem
import com.promenar.infinity.ui.common.InfinityPanePresentation
import com.promenar.infinity.ui.common.InfinitySheetHeight
import com.promenar.infinity.ui.common.LocalInfinityPanePresentation
import com.promenar.infinity.ui.common.SettingsInput
import com.promenar.infinity.ui.theme.InfinityTypography
import com.promenar.infinity.voice.resources.Res
import com.promenar.infinity.voice.resources.voice_common_back
import com.promenar.infinity.voice.resources.voice_detail_menu_delete
import com.promenar.infinity.voice.resources.voice_detail_menu_edit_organized
import com.promenar.infinity.voice.resources.voice_detail_menu_export
import com.promenar.infinity.voice.resources.voice_detail_menu_hotwords
import com.promenar.infinity.voice.resources.voice_detail_menu_language
import com.promenar.infinity.voice.resources.voice_detail_menu_rename
import com.promenar.infinity.voice.resources.voice_detail_menu_retranscribe
import com.promenar.infinity.voice.resources.voice_detail_menu_voiceprints
import com.promenar.infinity.voice.runtime.VoiceRuntimeGraph
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.stringResource

private enum class VoiceDetailDialogKind {
    NONE,
    RENAME,
    RECOGNIZE,
    ORGANIZE,
    MODE_SETTINGS,
    CONSENT,
    FINISH_CAPTURE,
    CONTINUE_CAPTURE,
    DISCARD_CAPTURE,
    UNSAVED_EDIT,
    DELETE_SESSION,
    SPEAKER_SHEET,
    INPUT_DEVICE_SHEET,
    FULL_EDITOR_SHEET,
}

/**
 * P0-3 录音详情页：
 * - 通过 [LocalRecordingUiHostConfig] 挂载 `:feature-recording-ui` 的 `RecordingPageContent`、
 *   [RecordingEditorContent]、[RecordingSpeakerSheet]、[RecordingInputDeviceSheet] 与多说话人波形回放组件；
 * - 顶部更多操作采用 `4dp` 贴合触发入口展开的 [InfinityDropdownMenu] + [InfinityMenuItem]，严格执行 `⌄` / `>` 行尾语义。
 */
@Composable
internal fun VoiceDetailScreen(
    session: RecordingSession,
    runtime: VoiceRuntimeGraph,
    platformHost: VoicePlatformHost,
    embeddedInMasterDetail: Boolean,
    onBack: () -> Unit,
    onOpenExport: (RecordingSession) -> Unit,
    onOpenHotwordLibrary: () -> Unit,
    onOpenVoiceprintLibrary: () -> Unit,
    onSelectSession: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val controller = runtime.controller
    val playback = platformHost.playback
    val state by controller.state.collectAsStateWithLifecycle()
    val asrState by controller.asrModel.collectAsStateWithLifecycle()
    val hotwords by controller.hotwords.collectAsStateWithLifecycle()
    val speakerModel by controller.speakerModel.collectAsStateWithLifecycle()
    val captureState by controller.captureState.collectAsStateWithLifecycle()
    val inputDevices by controller.inputDevices.collectAsStateWithLifecycle()
    val selectedInputDeviceId by controller.selectedInputDeviceId.collectAsStateWithLifecycle()

    val active = state.activeId == session.id
    val paused = session.phase == RecordingPhase.Paused
    val route = chooseRecordingRoute(
        mode = session.mode,
        cloudKey = state.cloudKey,
        consent = session.cloudConsent,
        localReady = state.localReady,
        fallback = session.fallback,
    )

    var organizedTab by rememberSaveable(session.id) { mutableStateOf(false) }
    var moreMenuExpanded by rememberSaveable(session.id) { mutableStateOf(false) }
    var languageSubmenuOpen by rememberSaveable(session.id) { mutableStateOf(false) }
    var dialogKindName by rememberSaveable(session.id) { mutableStateOf(VoiceDetailDialogKind.NONE.name) }
    val dialogKind = VoiceDetailDialogKind.entries.firstOrNull { it.name == dialogKindName }
        ?: VoiceDetailDialogKind.NONE
    fun setDialog(kind: VoiceDetailDialogKind) {
        dialogKindName = kind.name
    }

    var editingInline by rememberSaveable(session.id) { mutableStateOf(false) }
    var editorText by rememberSaveable(session.id) { mutableStateOf("") }
    var editorBaseline by rememberSaveable(session.id) { mutableStateOf("") }
    var leaveAfterDiscardEdit by rememberSaveable(session.id) { mutableStateOf(false) }
    var pendingLanguage by rememberSaveable(session.id) { mutableStateOf<RecordingLanguage?>(null) }

    var selectedSpeakerId by rememberSaveable(session.id) { mutableStateOf<Int?>(null) }
    var selectedSpeakerSegmentMs by rememberSaveable(session.id) { mutableStateOf<Long?>(null) }
    var selectedSpeakerSegmentList by rememberSaveable(session.id) { mutableStateOf(arrayListOf<Long>()) }

    var playbackEnvelope by remember(
        session.id,
        session.audioBytes,
        session.audio.audioRevision,
        session.audio.representationRevision,
        active,
    ) { mutableStateOf(emptyList<Float>()) }

    LaunchedEffect(
        session.id,
        session.audioBytes,
        session.audio.audioRevision,
        session.audio.representationRevision,
        active,
        session.captureRollbackPending,
    ) {
        if (active || session.captureRollbackPending) return@LaunchedEffect
        playbackEnvelope = withContext(Dispatchers.IO) {
            try {
                controller.playbackEnvelope(session)
            } catch (_: IOException) {
                emptyList()
            }
        }
    }

    DisposableEffect(playback, session.id, active) {
        onDispose { playback.release() }
    }

    val playAt: (Long) -> Unit = { timeMs ->
        if (!session.captureRollbackPending) {
            val audioFile = controller.playableAudioFile(session)
            if (audioFile == null || !playback.play(audioFile, timeMs) {
                    controller.report(recordingUiMessageCode(RecordingUiMessage.PLAY_FAILED))
                }
            ) {
                controller.report(recordingUiMessageCode(RecordingUiMessage.PLAY_FAILED))
            }
        }
    }

    val effectiveHotwords = remember(session.hotwords, session.useHotwordLibrary, hotwords) {
        effectiveRecordingHotwords(session, hotwords)
    }
    val canRecognize = recordingCanRecognize(session, state.activeId, state.recognizingId) &&
        asrState == RecordingAsrModelState.Installed
    val canExport = !active && (session.organized.isNotBlank() || session.segments.isNotEmpty() || session.audioBytes > 0L)

    val handleBack: () -> Unit = {
        if (editingInline && editorText != editorBaseline) {
            leaveAfterDiscardEdit = true
            setDialog(VoiceDetailDialogKind.UNSAVED_EDIT)
        } else {
            editingInline = false
            onBack()
        }
    }

    BackHandler(enabled = !embeddedInMasterDetail || editingInline, onBack = handleBack)

    val startInlineEdit: () -> Unit = {
        val sanitized = stripStandaloneRecordingSeekLines(session.organized)
        editorBaseline = sanitized
        editorText = sanitized
        editingInline = true
        organizedTab = true
    }

    val recommendations = remember(runtime.localModelSelector) {
        runtime.localModelSelector.recordingRecommendations()
    }
    val hostUiConfig = remember(runtime.brand, recommendations) {
        RecordingUiHostConfig(
            localInferenceAvailable = true,
            brandConfig = runtime.brand.toRecordingBrandConfig(),
            localRecommendations = recommendations,
        )
    }
    val panePresentation = if (embeddedInMasterDetail) {
        InfinityPanePresentation.Inspector
    } else {
        InfinityPanePresentation.Page
    }

    CompositionLocalProvider(
        LocalRecordingUiHostConfig provides hostUiConfig,
        LocalInfinityPanePresentation provides panePresentation,
    ) {
        Box(modifier = modifier.fillMaxSize()) {
            com.promenar.infinity.recording.RecordingPageContent(
                state = state,
                current = session,
                organized = organizedTab,
                route = route,
                waveform = controller.waveform,
                playing = playback.playing,
                positionMs = playback.position,
                playbackEnvelope = playbackEnvelope,
                playbackSpeed = playback.playbackSpeed,
                onPlaybackSpeedChange = { speed -> playback.setPlaybackSpeed(speed) },
                captureState = captureState,
                canSwitchInputDevice = inputDevices.isNotEmpty(),
                onResumeCapture = { platformHost.onBeginCapture(session.id) },
                onSwitchInputDevice = { setDialog(VoiceDetailDialogKind.INPUT_DEVICE_SHEET) },
                onBack = handleBack,
                onHistory = handleBack,
                onMode = { setDialog(VoiceDetailDialogKind.MODE_SETTINGS) },
                onSelect = { chosen -> onSelectSession(chosen.id) },
                onOrganizedChange = { if (!editingInline) organizedTab = it },
                onEdit = startInlineEdit,
                onRecordMenu = {
                    languageSubmenuOpen = false
                    moreMenuExpanded = true
                },
                onRename = { setDialog(VoiceDetailDialogKind.RENAME) },
                onLanguage = {
                    languageSubmenuOpen = true
                    moreMenuExpanded = true
                },
                onExport = if (canExport) ({ onOpenExport(session) }) else null,
                onDiscard = { setDialog(VoiceDetailDialogKind.DISCARD_CAPTURE) },
                onReturnActive = {
                    state.activeId?.let { activeId ->
                        organizedTab = false
                        onSelectSession(activeId)
                    }
                },
                editor = if (!editingInline) null else RecordingInlineEditor(
                    text = editorText,
                    onChange = { editorText = it },
                    onSave = {
                        if (editorText != editorBaseline || editorText != session.organized) {
                            controller.updateDraft(
                                session.id,
                                session.title,
                                session.hotwords,
                                session.useHotwordLibrary,
                                editorText,
                            )
                        }
                        editingInline = false
                    },
                    onCancel = {
                        if (editorText == editorBaseline) {
                            editingInline = false
                        } else {
                            leaveAfterDiscardEdit = false
                            setDialog(VoiceDetailDialogKind.UNSAVED_EDIT)
                        }
                    },
                ),
                onConsent = { setDialog(VoiceDetailDialogKind.CONSENT) },
                onTranscriptMenu = {
                    if (canRecognize) {
                        setDialog(VoiceDetailDialogKind.RECOGNIZE)
                    } else {
                        setDialog(VoiceDetailDialogKind.FULL_EDITOR_SHEET)
                    }
                },
                onPlay = playAt,
                onTogglePlayback = {
                    if (playback.playing) playback.pause() else playAt(playback.position.toLong())
                },
                onSeek = { playback.position = it },
                onSeekFinished = { playAt(playback.position.toLong()) },
                onBegin = { platformHost.onBeginCapture(null) },
                onPauseResume = {
                    if (paused) platformHost.onBeginCapture(session.id) else controller.pause()
                },
                onFinish = { setDialog(VoiceDetailDialogKind.FINISH_CAPTURE) },
                onContinue = { setDialog(VoiceDetailDialogKind.CONTINUE_CAPTURE) },
                onOrganize = { setDialog(VoiceDetailDialogKind.ORGANIZE) },
                onRetryOrganize = { controller.retry(session.id) },
                onCancelOrganize = { controller.cancelOrganize(session.id) },
                onSwitchToLocal = { controller.switchToLocalAndRetry(session.id) },
                onDismissFailure = controller::dismissFailure,
                asrModel = asrState,
                effectiveHotwords = effectiveHotwords,
                onDownloadAsr = controller::downloadAsrModel,
                onCancelDownload = controller::cancelAsrModelDownload,
                onRecognize = {
                    if (canRecognize) setDialog(VoiceDetailDialogKind.RECOGNIZE)
                },
                onCancelRecognize = controller::cancelRecognize,
                speakerModel = speakerModel,
                onAnalyzeSpeakers = { controller.analyzeSpeakers(session.id) },
                onSpeakerSettings = { setDialog(VoiceDetailDialogKind.MODE_SETTINGS) },
                onSpeakerSelect = { selection ->
                    selectedSpeakerId = selection.id
                    selectedSpeakerSegmentMs = selection.segmentStartMs
                    selectedSpeakerSegmentList = ArrayList(selection.segmentStartMsList)
                    setDialog(VoiceDetailDialogKind.SPEAKER_SHEET)
                },
                onDeleteRecordings = { ids -> controller.deleteBatch(ids).await() },
                onAddTile = platformHost.onAddQuickTile,
            )

            // 顶栏右上角 MoreHoriz 按钮精确锚点（高度 52dp 对齐 64dp TopAppBar 内按钮底缘，内置 4dp 贴合展开 = 56dp）
            val anchorTopModifier = if (embeddedInMasterDetail) {
                Modifier
            } else {
                Modifier.windowInsetsPadding(
                    WindowInsets.systemBars.only(WindowInsetsSides.Top + WindowInsetsSides.End),
                )
            }
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .then(anchorTopModifier)
                    .padding(end = 8.dp)
                    .width(48.dp)
                    .height(52.dp),
            ) {
                VoiceDetailAnchoredMenu(
                    expanded = moreMenuExpanded,
                    languageSubmenuOpen = languageSubmenuOpen,
                    currentLanguage = session.outputLanguage,
                    canExport = canExport,
                    canRecognize = canRecognize,
                    canDelete = !active && !session.captureRollbackPending,
                    onDismiss = {
                        moreMenuExpanded = false
                        languageSubmenuOpen = false
                    },
                    onToggleLanguageSubmenu = { languageSubmenuOpen = !languageSubmenuOpen },
                    onSelectLanguage = { chosen ->
                        moreMenuExpanded = false
                        languageSubmenuOpen = false
                        if (chosen != session.outputLanguage) {
                            controller.selectLanguage(session.id, chosen)
                            if (!active && session.organized.isNotBlank()) {
                                pendingLanguage = chosen
                                setDialog(VoiceDetailDialogKind.ORGANIZE)
                            }
                        }
                    },
                    onExport = {
                        moreMenuExpanded = false
                        onOpenExport(session)
                    },
                    onRename = {
                        moreMenuExpanded = false
                        setDialog(VoiceDetailDialogKind.RENAME)
                    },
                    onRetranscribe = {
                        moreMenuExpanded = false
                        if (canRecognize) setDialog(VoiceDetailDialogKind.RECOGNIZE)
                    },
                    onEditOrganized = {
                        moreMenuExpanded = false
                        setDialog(VoiceDetailDialogKind.FULL_EDITOR_SHEET)
                    },
                    onManageHotwords = {
                        moreMenuExpanded = false
                        onOpenHotwordLibrary()
                    },
                    onManageVoiceprints = {
                        moreMenuExpanded = false
                        onOpenVoiceprintLibrary()
                    },
                    onDelete = {
                        moreMenuExpanded = false
                        setDialog(VoiceDetailDialogKind.DELETE_SESSION)
                    },
                )
            }
        }

        // 详情页弹窗与面板状态分发（严禁弹层套弹层）
        when (dialogKind) {
            VoiceDetailDialogKind.NONE -> Unit

            VoiceDetailDialogKind.RENAME -> {
                var draftTitle by rememberSaveable(session.id) { mutableStateOf(session.title) }
                RecordingDialog(
                    title = stringResource(RecordingRes.string.recording_rename_title),
                    dismiss = { setDialog(VoiceDetailDialogKind.NONE) },
                    icon = Icons.Rounded.Edit,
                    width = 412.dp,
                    footer = {
                        RecordingDialogActions(
                            confirm = stringResource(RecordingRes.string.recording_save),
                            onConfirm = {
                                controller.updateDraft(
                                    session.id,
                                    draftTitle.trim(),
                                    session.hotwords,
                                    session.useHotwordLibrary,
                                    null,
                                )
                                setDialog(VoiceDetailDialogKind.NONE)
                            },
                            dismiss = { setDialog(VoiceDetailDialogKind.NONE) },
                            confirmEnabled = draftTitle.isNotBlank(),
                        )
                    },
                ) {
                    SettingsInput(
                        value = draftTitle,
                        onValueChange = { draftTitle = it.take(100) },
                        label = stringResource(RecordingRes.string.recording_dialog_title),
                    )
                }
            }

            VoiceDetailDialogKind.RECOGNIZE -> if (canRecognize) {
                var rewrite by rememberSaveable(session.id) { mutableStateOf(false) }
                val dismiss = { setDialog(VoiceDetailDialogKind.NONE) }
                RecordingDialog(
                    title = stringResource(RecordingRes.string.recording_recognize),
                    dismiss = dismiss,
                    icon = Icons.Rounded.Refresh,
                    subtitle = session.title,
                    width = 412.dp,
                    footer = {
                        RecordingDialogActions(
                            confirm = stringResource(RecordingRes.string.recording_dialog_start_recognition),
                            onConfirm = {
                                dismiss()
                                controller.recognize(
                                    id = session.id,
                                    rewriteOrganized = route != RecordingRoute.Raw && rewrite,
                                )
                            },
                            dismiss = dismiss,
                        )
                    },
                ) {
                    RecordingDialogGroup {
                        RecordingDialogRow(
                            title = stringResource(RecordingRes.string.recording_recognize_raw_only),
                            onClick = { rewrite = false },
                            subtitle = stringResource(RecordingRes.string.recording_dialog_recognize_keep),
                            selected = !rewrite || route == RecordingRoute.Raw,
                        )
                        if (route != RecordingRoute.Raw) {
                            RecordingDialogRow(
                                title = stringResource(RecordingRes.string.recording_recognize_rewrite),
                                onClick = { rewrite = true },
                                subtitle = stringResource(RecordingRes.string.recording_dialog_recognize_replace),
                                selected = rewrite,
                            )
                        }
                    }
                }
            }

            VoiceDetailDialogKind.ORGANIZE -> {
                val targetLanguage = pendingLanguage ?: session.outputLanguage
                RecordingConfirm(
                    title = RecordingRes.string.recording_ui_reprocess,
                    message = stringResource(RecordingRes.string.recording_reorganize_language, targetLanguage.label),
                    confirm = RecordingRes.string.recording_ui_reprocess,
                    dismiss = {
                        pendingLanguage = null
                        setDialog(VoiceDetailDialogKind.NONE)
                    },
                    action = {
                        pendingLanguage = null
                        if (route == RecordingRoute.Consent) {
                            setDialog(VoiceDetailDialogKind.CONSENT)
                        } else {
                            setDialog(VoiceDetailDialogKind.NONE)
                        }
                        if (route == RecordingRoute.Local || route == RecordingRoute.Cloud || route == RecordingRoute.Consent) {
                            controller.retry(session.id, targetLanguage)
                            organizedTab = true
                        } else {
                            val msg = if (route == RecordingRoute.Raw) {
                                RecordingUiMessage.MODE_RAW
                            } else {
                                RecordingUiMessage.ROUTE_UNAVAILABLE
                            }
                            controller.report(recordingUiMessageCode(msg))
                        }
                    },
                    icon = Icons.Rounded.Refresh,
                )
            }

            VoiceDetailDialogKind.MODE_SETTINGS -> {
                RecordingWorkspaceSettings(
                    mode = session.mode,
                    language = session.outputLanguage,
                    live = session.liveOrganization,
                    speakers = session.distinguishSpeakers,
                    fallback = controller.store.fallback,
                    single = true,
                    dismiss = { setDialog(VoiceDetailDialogKind.NONE) },
                    onSave = { mode, language, live, speakers, _ ->
                        controller.configure(session.id, mode, language, live, speakers)
                        setDialog(VoiceDetailDialogKind.NONE)
                    },
                    localInferenceAvailable = true,
                ) {}
            }

            VoiceDetailDialogKind.CONSENT -> {
                val cloudKey = state.cloudKey
                val cloudName = state.cloudLabel
                if (cloudKey != null && cloudName != null) {
                    RecordingConfirm(
                        title = RecordingRes.string.recording_enable_cloud,
                        message = stringResource(RecordingRes.string.recording_consent_detail, cloudName),
                        confirm = RecordingRes.string.recording_allow,
                        dismiss = { setDialog(VoiceDetailDialogKind.NONE) },
                        action = {
                            setDialog(VoiceDetailDialogKind.NONE)
                            controller.allowCloud(session.id, cloudKey)
                        },
                        icon = Icons.Rounded.Cloud,
                    )
                } else {
                    setDialog(VoiceDetailDialogKind.NONE)
                }
            }

            VoiceDetailDialogKind.FINISH_CAPTURE -> {
                RecordingConfirm(
                    title = RecordingRes.string.recording_finish_question,
                    message = stringResource(RecordingRes.string.recording_finish_detail),
                    confirm = RecordingRes.string.recording_finish_save,
                    dismiss = { setDialog(VoiceDetailDialogKind.NONE) },
                    action = {
                        setDialog(VoiceDetailDialogKind.NONE)
                        organizedTab = true
                        platformHost.onFinishCapture()
                    },
                    cancel = stringResource(RecordingRes.string.recording_return_active),
                    icon = Icons.Rounded.Stop,
                    note = stringResource(
                        if (session.manualEdit) RecordingRes.string.recording_dialog_manual_kept
                        else RecordingRes.string.recording_dialog_finish_cleanup,
                    ),
                )
            }

            VoiceDetailDialogKind.CONTINUE_CAPTURE -> if (!active) {
                RecordingConfirm(
                    title = RecordingRes.string.recording_resume,
                    message = stringResource(RecordingRes.string.recording_append_detail, session.title),
                    confirm = RecordingRes.string.recording_append_start,
                    dismiss = { setDialog(VoiceDetailDialogKind.NONE) },
                    action = {
                        setDialog(VoiceDetailDialogKind.NONE)
                        platformHost.onBeginCapture(session.id)
                    },
                    icon = Icons.Rounded.Mic,
                    note = stringResource(
                        RecordingRes.string.recording_dialog_append_position,
                        recordingTimestamp(session.durationMs),
                    ),
                )
            }

            VoiceDetailDialogKind.DISCARD_CAPTURE -> if (active) {
                val detail = stringResource(
                    if (state.appending) RecordingRes.string.recording_discard_append_detail
                    else RecordingRes.string.recording_discard_detail,
                )
                RecordingConfirm(
                    title = stringResource(
                        if (state.appending) RecordingRes.string.recording_discard_append_question
                        else RecordingRes.string.recording_discard_question,
                    ),
                    message = detail,
                    confirm = stringResource(
                        if (state.appending) RecordingRes.string.recording_discard_append
                        else RecordingRes.string.recording_discard_all,
                    ),
                    cancel = stringResource(RecordingRes.string.recording_return_active),
                    destructive = true,
                    note = if (session.cloudConsent == null) null else stringResource(RecordingRes.string.recording_discard_cloud),
                    warning = true,
                    action = {
                        setDialog(VoiceDetailDialogKind.NONE)
                        organizedTab = false
                        platformHost.onDiscardCapture()
                    },
                    dismiss = { setDialog(VoiceDetailDialogKind.NONE) },
                )
            }

            VoiceDetailDialogKind.UNSAVED_EDIT -> {
                InfinityConfirmDialog(
                    title = stringResource(RecordingRes.string.recording_discard_edit_question),
                    message = stringResource(RecordingRes.string.recording_discard_edit_detail),
                    confirmText = stringResource(RecordingRes.string.recording_discard),
                    cancelText = stringResource(RecordingRes.string.recording_dialog_keep_editing),
                    isDestructive = true,
                    onConfirm = {
                        setDialog(VoiceDetailDialogKind.NONE)
                        editingInline = false
                        if (leaveAfterDiscardEdit) onBack()
                    },
                    onCancel = { setDialog(VoiceDetailDialogKind.NONE) },
                )
            }

            VoiceDetailDialogKind.DELETE_SESSION -> if (!active) {
                InfinityConfirmDialog(
                    title = stringResource(RecordingRes.string.recording_ui_delete),
                    message = stringResource(
                        if (session.documentId == null) RecordingRes.string.recording_ui_delete_detail
                        else RecordingRes.string.recording_ui_delete_detail_document,
                    ),
                    confirmText = stringResource(RecordingRes.string.recording_ui_delete_confirm),
                    isDestructive = true,
                    icon = Icons.Rounded.Delete,
                    onConfirm = {
                        setDialog(VoiceDetailDialogKind.NONE)
                        onBack()
                        controller.delete(session.id)
                    },
                    onCancel = { setDialog(VoiceDetailDialogKind.NONE) },
                )
            }

            VoiceDetailDialogKind.SPEAKER_SHEET -> {
                val targetSpeakerId = selectedSpeakerId
                if (targetSpeakerId != null) {
                    RecordingSpeakerSheet(
                        session = session,
                        selection = RecordingSpeakerSelection(
                            id = targetSpeakerId,
                            segmentStartMs = selectedSpeakerSegmentMs,
                            segmentStartMsList = selectedSpeakerSegmentList,
                        ),
                        controller = controller,
                        onClose = { setDialog(VoiceDetailDialogKind.NONE) },
                    )
                } else {
                    setDialog(VoiceDetailDialogKind.NONE)
                }
            }

            VoiceDetailDialogKind.INPUT_DEVICE_SHEET -> if (active) {
                RecordingInputDeviceSheet(
                    devices = inputDevices,
                    selectedDeviceId = selectedInputDeviceId,
                    onDismiss = { setDialog(VoiceDetailDialogKind.NONE) },
                    onConfirmAndResume = { chosenId ->
                        controller.selectInputDevice(chosenId)
                        setDialog(VoiceDetailDialogKind.NONE)
                        platformHost.onBeginCapture(session.id)
                    },
                )
            }

            VoiceDetailDialogKind.FULL_EDITOR_SHEET -> {
                var sheetTitle by rememberSaveable(session.id) { mutableStateOf(session.title) }
                var sheetHotwords by rememberSaveable(session.id) { mutableStateOf(ArrayList(session.hotwords)) }
                var sheetUseLibrary by rememberSaveable(session.id) { mutableStateOf(session.useHotwordLibrary) }
                var sheetDraft by rememberSaveable(session.id) {
                    mutableStateOf(stripStandaloneRecordingSeekLines(session.organized))
                }
                InfinityBottomSheet(
                    show = true,
                    onDismiss = { setDialog(VoiceDetailDialogKind.NONE) },
                    height = InfinitySheetHeight.Large,
                    scrollContent = false,
                    dragGesturesEnabled = false,
                ) {
                    RecordingEditorContent(
                        title = sheetTitle,
                        hotwords = sheetHotwords,
                        useLibrary = sheetUseLibrary,
                        enabledHotwordCount = hotwords.count { it.enabled },
                        draft = sheetDraft,
                        onTitle = { sheetTitle = it.take(100) },
                        onHotwords = { sheetHotwords = ArrayList(it) },
                        onUseLibrary = { sheetUseLibrary = it },
                        onDraft = { sheetDraft = it },
                        onSave = { finalHotwords ->
                            controller.updateDraft(
                                id = session.id,
                                title = sheetTitle.trim().ifBlank { session.title },
                                hotwords = finalHotwords,
                                useHotwordLibrary = sheetUseLibrary,
                                editedText = sheetDraft,
                            )
                            organizedTab = true
                            setDialog(VoiceDetailDialogKind.NONE)
                        },
                        onCancel = { setDialog(VoiceDetailDialogKind.NONE) },
                    )
                }
            }
        }
    }
}

@Composable
private fun VoiceDetailAnchoredMenu(
    expanded: Boolean,
    languageSubmenuOpen: Boolean,
    currentLanguage: RecordingLanguage,
    canExport: Boolean,
    canRecognize: Boolean,
    canDelete: Boolean,
    onDismiss: () -> Unit,
    onToggleLanguageSubmenu: () -> Unit,
    onSelectLanguage: (RecordingLanguage) -> Unit,
    onExport: () -> Unit,
    onRename: () -> Unit,
    onRetranscribe: () -> Unit,
    onEditOrganized: () -> Unit,
    onManageHotwords: () -> Unit,
    onManageVoiceprints: () -> Unit,
    onDelete: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    InfinityDropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismiss,
        minWidth = 208.dp,
        alignToAnchorEnd = true,
    ) {
        if (languageSubmenuOpen) {
            InfinityMenuItem(
                leadingIcon = {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                },
                text = {
                    Text(
                        text = stringResource(Res.string.voice_common_back),
                        maxLines = 1,
                        softWrap = false,
                    )
                },
                onClick = onToggleLanguageSubmenu,
            )
            InfinityMenuDivider()
            RecordingLanguage.entries.forEach { language ->
                InfinityMenuItem(
                    text = {
                        Text(
                            text = language.label,
                            maxLines = 1,
                            softWrap = false,
                        )
                    },
                    selected = language == currentLanguage,
                    onClick = { onSelectLanguage(language) },
                )
            }
        } else {
            InfinityMenuItem(
                leadingIcon = { Icon(Icons.Rounded.Edit, null, Modifier.size(18.dp)) },
                text = { Text(stringResource(Res.string.voice_detail_menu_rename), maxLines = 1, softWrap = false) },
                onClick = onRename,
            )
            InfinityMenuItem(
                leadingIcon = { Icon(Icons.Rounded.Refresh, null, Modifier.size(18.dp)) },
                text = { Text(stringResource(Res.string.voice_detail_menu_retranscribe), maxLines = 1, softWrap = false) },
                enabled = canRecognize,
                onClick = onRetranscribe,
            )
            InfinityMenuItem(
                leadingIcon = { Icon(Icons.Rounded.Edit, null, Modifier.size(18.dp)) },
                text = { Text(stringResource(Res.string.voice_detail_menu_edit_organized), maxLines = 1, softWrap = false) },
                trailingIcon = {
                    Icon(
                        imageVector = Icons.Rounded.ChevronRight,
                        contentDescription = null,
                        tint = scheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp),
                    )
                },
                onClick = onEditOrganized,
            )
            InfinityMenuItem(
                leadingIcon = { Icon(Icons.Rounded.Language, null, Modifier.size(18.dp)) },
                text = { Text(stringResource(Res.string.voice_detail_menu_language), maxLines = 1, softWrap = false) },
                trailingIcon = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Text(
                            text = currentLanguage.label,
                            style = InfinityTypography.bodySmall,
                            color = scheme.onSurfaceVariant,
                            maxLines = 1,
                            softWrap = false,
                        )
                        Icon(
                            imageVector = Icons.Rounded.ExpandMore,
                            contentDescription = null,
                            tint = scheme.onSurfaceVariant,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                },
                onClick = onToggleLanguageSubmenu,
            )
            InfinityMenuItem(
                leadingIcon = { Icon(Icons.Rounded.Description, null, Modifier.size(18.dp)) },
                text = { Text(stringResource(Res.string.voice_detail_menu_hotwords), maxLines = 1, softWrap = false) },
                trailingIcon = {
                    Icon(
                        imageVector = Icons.Rounded.ChevronRight,
                        contentDescription = null,
                        tint = scheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp),
                    )
                },
                onClick = onManageHotwords,
            )
            InfinityMenuItem(
                leadingIcon = { Icon(Icons.Rounded.RecordVoiceOver, null, Modifier.size(18.dp)) },
                text = { Text(stringResource(Res.string.voice_detail_menu_voiceprints), maxLines = 1, softWrap = false) },
                trailingIcon = {
                    Icon(
                        imageVector = Icons.Rounded.ChevronRight,
                        contentDescription = null,
                        tint = scheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp),
                    )
                },
                onClick = onManageVoiceprints,
            )
            if (canExport) {
                InfinityMenuItem(
                    leadingIcon = { Icon(Icons.Rounded.IosShare, null, Modifier.size(18.dp)) },
                    text = { Text(stringResource(Res.string.voice_detail_menu_export), maxLines = 1, softWrap = false) },
                    trailingIcon = {
                        Icon(
                            imageVector = Icons.Rounded.ChevronRight,
                            contentDescription = null,
                            tint = scheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp),
                        )
                    },
                    onClick = onExport,
                )
            }
            InfinityMenuDivider()
            InfinityMenuItem(
                leadingIcon = { Icon(Icons.Rounded.Delete, null, Modifier.size(18.dp)) },
                text = { Text(stringResource(Res.string.voice_detail_menu_delete), maxLines = 1, softWrap = false) },
                enabled = canDelete,
                destructive = true,
                onClick = onDelete,
            )
        }
    }
}
