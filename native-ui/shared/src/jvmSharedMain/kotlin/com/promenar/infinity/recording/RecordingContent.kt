@file:OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)

package com.promenar.infinity.recording

import com.promenar.infinity.ui.theme.infinityDomainColors
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyItemScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.InlineTextContent
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.appendInlineContent
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.BluetoothAudio
import androidx.compose.material.icons.rounded.BluetoothDisabled
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckBox
import androidx.compose.material.icons.rounded.CheckBoxOutlineBlank
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.HeadsetMic
import androidx.compose.material.icons.rounded.IosShare
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Usb
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.backhandler.BackHandler
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.testTag
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.Placeholder
import androidx.compose.ui.text.PlaceholderVerticalAlign
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.promenar.infinity.distribution.AppBuildInfo
import com.promenar.infinity.navigation.InfinityPageStack
import com.promenar.infinity.platform.LocalPlatformCapabilities
import com.promenar.infinity.resources.Res
import com.promenar.infinity.resources.recording_actions
import com.promenar.infinity.resources.recording_active_card
import com.promenar.infinity.resources.recording_add_tile
import com.promenar.infinity.resources.recording_allow
import com.promenar.infinity.resources.recording_append_detail
import com.promenar.infinity.resources.recording_append_start
import com.promenar.infinity.resources.recording_asr_audio_only_live
import com.promenar.infinity.resources.recording_cancel
import com.promenar.infinity.resources.recording_cleanup_settings_entry
import com.promenar.infinity.resources.recording_capture_paused_bt
import com.promenar.infinity.resources.recording_capture_paused_bt_hint
import com.promenar.infinity.resources.recording_capture_paused_error
import com.promenar.infinity.resources.recording_capture_paused_route
import com.promenar.infinity.resources.recording_capture_paused_storage
import com.promenar.infinity.resources.recording_capture_paused_storage_hint
import com.promenar.infinity.resources.recording_capture_paused_system
import com.promenar.infinity.resources.recording_capture_paused_system_hint
import com.promenar.infinity.resources.recording_capture_resume_now
import com.promenar.infinity.resources.recording_capture_switch_device
import com.promenar.infinity.resources.recording_close
import com.promenar.infinity.resources.recording_consent_detail
import com.promenar.infinity.resources.recording_continue_action
import com.promenar.infinity.resources.recording_default_language
import com.promenar.infinity.resources.recording_device_confirm_resume
import com.promenar.infinity.resources.recording_device_empty
import com.promenar.infinity.resources.recording_device_keep_paused
import com.promenar.infinity.resources.recording_device_kind_bluetooth
import com.promenar.infinity.resources.recording_device_kind_builtin
import com.promenar.infinity.resources.recording_device_kind_other
import com.promenar.infinity.resources.recording_device_kind_usb
import com.promenar.infinity.resources.recording_device_kind_wired
import com.promenar.infinity.resources.recording_device_sheet_subtitle
import com.promenar.infinity.resources.recording_device_sheet_title
import com.promenar.infinity.resources.recording_device_system_default
import com.promenar.infinity.resources.recording_device_system_default_sub
import com.promenar.infinity.resources.recording_dialog_append_position
import com.promenar.infinity.resources.recording_dialog_apply
import com.promenar.infinity.resources.recording_dialog_capture_options
import com.promenar.infinity.resources.recording_dialog_finish_cleanup
import com.promenar.infinity.resources.recording_dialog_hotword_scope
import com.promenar.infinity.resources.recording_dialog_keep_editing
import com.promenar.infinity.resources.recording_dialog_manual_kept
import com.promenar.infinity.resources.recording_dialog_mode_cloud
import com.promenar.infinity.resources.recording_dialog_mode_local
import com.promenar.infinity.resources.recording_dialog_mode_raw
import com.promenar.infinity.resources.recording_dialog_organize_output
import com.promenar.infinity.resources.recording_dialog_resources
import com.promenar.infinity.resources.recording_dialog_save_hotwords
import com.promenar.infinity.resources.recording_dialog_scope_new
import com.promenar.infinity.resources.recording_dialog_scope_one
import com.promenar.infinity.resources.recording_dialog_start_recognition
import com.promenar.infinity.resources.recording_dialog_title
import com.promenar.infinity.resources.recording_discard
import com.promenar.infinity.resources.recording_discard_all
import com.promenar.infinity.resources.recording_discard_append
import com.promenar.infinity.resources.recording_discard_append_detail
import com.promenar.infinity.resources.recording_discard_append_question
import com.promenar.infinity.resources.recording_discard_cloud
import com.promenar.infinity.resources.recording_discard_detail
import com.promenar.infinity.resources.recording_discard_edit_detail
import com.promenar.infinity.resources.recording_discard_edit_question
import com.promenar.infinity.resources.recording_discard_question
import com.promenar.infinity.resources.recording_document_title
import com.promenar.infinity.resources.recording_edit
import com.promenar.infinity.resources.recording_edit_summary
import com.promenar.infinity.resources.recording_enable_cloud
import com.promenar.infinity.resources.recording_export_action
import com.promenar.infinity.resources.recording_export_raw
import com.promenar.infinity.resources.recording_fallback
import com.promenar.infinity.resources.recording_finish_detail
import com.promenar.infinity.resources.recording_finish_question
import com.promenar.infinity.resources.recording_finish_save
import com.promenar.infinity.resources.recording_generate_summary
import com.promenar.infinity.resources.recording_has_summary
import com.promenar.infinity.resources.recording_history
import com.promenar.infinity.resources.recording_hotword_add
import com.promenar.infinity.resources.recording_hotword_enabled_count
import com.promenar.infinity.resources.recording_hotword_library
import com.promenar.infinity.resources.recording_hotword_remove
import com.promenar.infinity.resources.recording_hotword_session
import com.promenar.infinity.resources.recording_hotword_session_duplicate
import com.promenar.infinity.resources.recording_hotword_session_limit
import com.promenar.infinity.resources.recording_hotword_use_library
import com.promenar.infinity.resources.recording_hotword_words
import com.promenar.infinity.resources.recording_language_next
import com.promenar.infinity.resources.recording_live_setting
import com.promenar.infinity.resources.recording_mode_auto
import com.promenar.infinity.resources.recording_mode_local
import com.promenar.infinity.resources.recording_mode_raw
import com.promenar.infinity.resources.recording_new
import com.promenar.infinity.resources.recording_no_organized
import com.promenar.infinity.resources.recording_organize_history_failed
import com.promenar.infinity.resources.recording_organize_history_running
import com.promenar.infinity.resources.recording_organized
import com.promenar.infinity.resources.recording_audio_syncing
import com.promenar.infinity.resources.recording_audio_text_only
import com.promenar.infinity.resources.recording_original_audio
import com.promenar.infinity.resources.recording_output_language
import com.promenar.infinity.resources.recording_pause
import com.promenar.infinity.resources.recording_paused
import com.promenar.infinity.resources.recording_play
import com.promenar.infinity.resources.recording_playback_speed_cd
import com.promenar.infinity.resources.recording_playing_source
import com.promenar.infinity.resources.recording_raw
import com.promenar.infinity.resources.recording_recognize
import com.promenar.infinity.resources.recording_recognize_confirm_detail
import com.promenar.infinity.resources.recording_recognize_rewrite_toggle
import com.promenar.infinity.resources.recording_recognizing
import com.promenar.infinity.resources.recording_rename_title
import com.promenar.infinity.resources.recording_reorganize_language
import com.promenar.infinity.resources.recording_resume
import com.promenar.infinity.resources.recording_return_active
import com.promenar.infinity.resources.recording_revoke
import com.promenar.infinity.resources.recording_route_title
import com.promenar.infinity.resources.recording_running
import com.promenar.infinity.resources.recording_save
import com.promenar.infinity.resources.recording_save_library
import com.promenar.infinity.resources.recording_search
import com.promenar.infinity.resources.recording_search_empty
import com.promenar.infinity.resources.recording_selection_all
import com.promenar.infinity.resources.recording_selection_clear
import com.promenar.infinity.resources.recording_selection_count
import com.promenar.infinity.resources.recording_selection_delete_failed
import com.promenar.infinity.resources.recording_selection_delete_more
import com.promenar.infinity.resources.recording_selection_delete_partial
import com.promenar.infinity.resources.recording_selection_delete_question
import com.promenar.infinity.resources.recording_selection_delete_skipped
import com.promenar.infinity.resources.recording_selection_delete_unavailable
import com.promenar.infinity.resources.recording_selection_deleted
import com.promenar.infinity.resources.recording_selection_exit
import com.promenar.infinity.resources.recording_selection_hidden
import com.promenar.infinity.resources.recording_selection_item
import com.promenar.infinity.resources.recording_selection_keep_documents
import com.promenar.infinity.resources.recording_selection_results
import com.promenar.infinity.resources.recording_settings
import com.promenar.infinity.resources.recording_setup_title
import com.promenar.infinity.resources.recording_speaker_default
import com.promenar.infinity.resources.recording_speaker_distinguish
import com.promenar.infinity.resources.recording_speaker_library
import com.promenar.infinity.resources.recording_start
import com.promenar.infinity.resources.recording_title
import com.promenar.infinity.resources.recording_today
import com.promenar.infinity.resources.recording_transcript_actions
import com.promenar.infinity.resources.recording_transcript_menu_short
import com.promenar.infinity.resources.recording_ui_delete
import com.promenar.infinity.resources.recording_ui_delete_confirm
import com.promenar.infinity.resources.recording_ui_delete_detail
import com.promenar.infinity.resources.recording_ui_delete_detail_document
import com.promenar.infinity.resources.recording_ui_interrupted
import com.promenar.infinity.resources.recording_ui_listening
import com.promenar.infinity.resources.recording_ui_no_history
import com.promenar.infinity.resources.recording_ui_no_raw
import com.promenar.infinity.resources.recording_ui_opening
import com.promenar.infinity.resources.recording_ui_position
import com.promenar.infinity.resources.recording_ui_reprocess
import com.promenar.infinity.resources.recording_waveform_scrub_click
import com.promenar.infinity.resources.recording_waveform_scrub_pause_gap
import com.promenar.infinity.resources.recording_waveform_scrub_release
import com.promenar.infinity.resources.recording_waveform_scrub_status
import com.promenar.infinity.resources.recording_yesterday
import com.promenar.infinity.ui.common.*
import com.promenar.infinity.ui.common.motion.indicatorDesignSize
import com.promenar.infinity.ui.common.network.rememberAnimationsEnabled
import com.promenar.infinity.ui.theme.InfinityMonospace
import com.promenar.infinity.ui.theme.InfinityMotion
import com.promenar.infinity.ui.theme.InfinityShapeTokens
import com.promenar.infinity.ui.theme.InfinitySpacing
import com.promenar.infinity.ui.theme.InfinityTypography
import com.promenar.infinity.ui.theme.LocalInfinityMotionStyles
import com.promenar.infinity.ui.theme.forInput
import com.promenar.infinity.ui.theme.forReading
import com.promenar.infinity.ui.theme.rememberLastNonNull
import java.io.IOException
import java.text.DateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/** 录音顶栏 `⋯` 锚定下拉菜单的宿主扩展项（音频导出、在访达中显示等）。 */
internal data class RecordingOverflowAction(
    val label: String,
    val icon: ImageVector,
    val destructive: Boolean = false,
    val enabled: Boolean = true,
    val onClick: () -> Unit,
)

/** 跨端录音工作台宿主能力契约：由 Android / Desktop 入口注入采集、回放与导出桥接。 */
internal class RecordingUiHost(
    val playback: RecordingUiPlayback,
    val onBeginCapture: (String?) -> Unit,
    val onFinishCapture: () -> Unit,
    val onDiscardCapture: () -> Unit,
    val onExportRaw: (RecordingSession) -> Unit = {},
    val onOpenExport: ((RecordingSession) -> Unit)? = null,
    val localInferenceAvailable: Boolean = AppBuildInfo.localInferenceAvailable,
    val onAddTile: (() -> Unit)? = null,
    val onQuickModels: () -> Unit = {},
    val onLocalModels: () -> Unit = {},
    val showModelSettingsRow: Boolean = false,
    val onOpenRecordingSettings: (() -> Unit)? = null,
    val overflowActions: (@Composable (RecordingSession) -> List<RecordingOverflowAction>)? = null,
    val onSwitchAudioInput: (() -> Unit)? = null,
    val desktopMasterDetail: Boolean = false,
    val onRevealSessionInFinder: ((RecordingSession) -> Unit)? = null,
)

/**
 * 跨端离线录音完整主工作台：
 * 承接会话列表、实时录制与波形、按段说话人时间轴、富格式整理稿与内联编辑、
 * 说话人重命名/合并弹层，以及模型引导、模型设置、热词库、声纹库子页面。
 */
@Composable
internal fun RecordingContent(
    controller: RecordingController,
    host: RecordingUiHost,
    onBack: () -> Unit = {},
    incomingDocument: String? = null,
    incomingRevision: Int = 0,
    batchOperation: RecordingBatchOperation = remember { RecordingBatchOperation() },
) {
    val state by controller.state.collectAsStateWithLifecycle()
    val asr by controller.asrModel.collectAsStateWithLifecycle()
    val hotwords by controller.hotwords.collectAsStateWithLifecycle()
    val speakerModel by controller.speakerModel.collectAsStateWithLifecycle()
    val captureState by controller.captureState.collectAsStateWithLifecycle()
    val inputDevices by controller.inputDevices.collectAsStateWithLifecycle()
    val selectedInputDeviceId by controller.selectedInputDeviceId.collectAsStateWithLifecycle()
    var showHotwords by rememberSaveable { mutableStateOf(false) }
    var showVoice by rememberSaveable { mutableStateOf(false) }
    var showSetup by rememberSaveable { mutableStateOf(false) }
    var showModelSettings by rememberSaveable { mutableStateOf(false) }
    var speakerId by rememberSaveable { mutableStateOf<Int?>(null) }
    var speakerSegment by rememberSaveable { mutableStateOf<Long?>(null) }
    var speakerSegments by rememberSaveable { mutableStateOf(arrayListOf<Long>()) }
    var selected by rememberSaveable(incomingDocument, incomingRevision) { mutableStateOf(incomingDocument) }
    var userClearedSelection by rememberSaveable(incomingDocument, incomingRevision) { mutableStateOf(false) }
    var pendingSelectId by rememberSaveable(incomingDocument, incomingRevision) { mutableStateOf<String?>(null) }
    var contextTargetId by rememberSaveable(incomingDocument, incomingRevision) { mutableStateOf<String?>(null) }
    var historyParent by rememberSaveable(incomingDocument, incomingRevision) { mutableStateOf(incomingDocument == null) }
    var organized by rememberSaveable(incomingRevision) { mutableStateOf(false) }
    var dialog by rememberSaveable(incomingDocument, incomingRevision) { mutableStateOf<String?>(null) }
    var defaultMode by remember { mutableStateOf(controller.store.mode) }
    var editing by rememberSaveable { mutableStateOf(false) }
    var editorText by rememberSaveable { mutableStateOf("") }
    var editorBaseline by rememberSaveable { mutableStateOf("") }
    var pendingLanguage by rememberSaveable(selected, incomingRevision) { mutableStateOf<RecordingLanguage?>(null) }
    var leaveToHistory by rememberSaveable { mutableStateOf(false) }
    val resolvedSelectedId = if (host.desktopMasterDetail && !userClearedSelection) {
        resolveDesktopRecordingSelectionId(state.ready, selected, state.activeId, state.sessions)
    } else {
        selected
    }
    LaunchedEffect(host.desktopMasterDetail, resolvedSelectedId, selected, userClearedSelection) {
        if (host.desktopMasterDetail && !userClearedSelection && resolvedSelectedId != selected) {
            selected = resolvedSelectedId
        }
    }
    val current = state.sessions.firstOrNull { it.id == resolvedSelectedId }
    val active = current != null && state.activeId == current.id
    val paused = current?.phase == RecordingPhase.Paused
    val playback = host.playback

    LaunchedEffect(state.lastDiscardedId) {
        if (state.lastDiscardedId == selected && state.sessions.none { it.id == selected }) {
            selected = if (host.desktopMasterDetail) {
                resolveDesktopRecordingSelectionId(state.ready, null, state.activeId, state.sessions)
            } else {
                null
            }
        }
    }
    LaunchedEffect(state.activeId) {
        if (state.activeId != null) {
            selected = state.activeId
            userClearedSelection = false
            organized = false
            editing = false
            if (dialog == "delete" || dialog == "recognize") dialog = null
        }
    }
    val route = chooseRecordingRoute(
        current?.mode ?: defaultMode,
        state.cloudKey,
        current?.cloudConsent,
        state.localReady,
        current?.fallback ?: controller.store.fallback,
    )
    var playbackEnvelope by remember(
        current?.id,
        current?.audioBytes,
        current?.audio?.audioRevision,
        current?.audio?.representationRevision,
        active,
    ) { mutableStateOf(emptyList<Float>()) }
    LaunchedEffect(
        current?.id,
        current?.audioBytes,
        current?.audio?.audioRevision,
        current?.audio?.representationRevision,
        active,
        current?.captureRollbackPending,
    ) {
        val item = current?.takeUnless { active || it.captureRollbackPending } ?: return@LaunchedEffect
        playbackEnvelope = withContext(Dispatchers.IO) {
            try {
                controller.playbackEnvelope(item)
            } catch (_: IOException) {
                emptyList()
            }
        }
    }
    DisposableEffect(playback, current?.id, active) {
        onDispose { playback.release() }
    }
    RecordingStopLifecycleEffect { playback.release() }
    val play: (Long) -> Unit = { time ->
        val item = current?.takeUnless { it.captureRollbackPending }
        if (item != null) {
            val audioFile = controller.playableAudioFile(item)
            if (audioFile == null || !playback.play(audioFile, time) {
                    controller.report(recordingUiMessageCode(RecordingUiMessage.PLAY_FAILED))
                }
            ) {
                controller.report(recordingUiMessageCode(RecordingUiMessage.PLAY_FAILED))
            }
        }
    }
    LaunchedEffect(playback, playback.playing) {
        while (playback.playing) {
            delay(250)
            playback.refreshPosition()
        }
    }
    val showHistory = {
        selected = null
        userClearedSelection = true
        historyParent = true
        organized = false
    }
    val selectSession: (RecordingSession) -> Unit = { target ->
        if (editing && current != null && target.id != current.id) {
            if (editorText != editorBaseline) {
                pendingSelectId = target.id
                leaveToHistory = false
                dialog = "unsaved"
            } else {
                editing = false
                selected = target.id
                userClearedSelection = false
                historyParent = true
                organized = false
            }
        } else {
            selected = target.id
            userClearedSelection = false
            historyParent = true
            organized = false
        }
    }
    val backToHistory = current != null && (active || historyParent)
    val backAction: () -> Unit = {
        if (editing && current != null && editorText != editorBaseline) {
            leaveToHistory = true
            dialog = "unsaved"
        } else {
            editing = false
            if (backToHistory) showHistory() else onBack()
        }
    }
    val subpage = when {
        showSetup -> "setup"
        showModelSettings -> "settings"
        showHotwords -> "hotwords"
        showVoice -> "voice"
        else -> null
    }
    BackHandler(enabled = subpage == null && (backToHistory || editing), onBack = backAction)
    val closeSubpage = {
        showSetup = false
        showModelSettings = false
        showHotwords = false
        showVoice = false
    }
    val effectiveHotwords = remember(current?.hotwords, current?.useHotwordLibrary, hotwords) {
        current?.let { effectiveRecordingHotwords(it, hotwords) }.orEmpty()
    }
    val canRecognize = current != null && recordingCanRecognize(current, state.activeId, state.recognizingId) &&
        asr == RecordingAsrModelState.Installed
    val openExport: (() -> Unit)? = if (
        !active && current != null && host.onOpenExport != null &&
        (current.organized.isNotBlank() || current.segments.isNotEmpty() || current.audioBytes > 0L)
    ) {
        {
            dialog = null
            host.onOpenExport.invoke(current)
        }
    } else null
    val recordOverflowDropdown: @Composable (Boolean, () -> Unit) -> Unit = { expanded, dismiss ->
        val session = current
        if (session != null) {
            val extraActions = if (!active) host.overflowActions?.invoke(session).orEmpty() else emptyList()
            val hasExportGroup = openExport != null || extraActions.isNotEmpty()
            InfinityDropdownMenu(
                expanded = expanded,
                onDismissRequest = dismiss,
                alignToAnchorEnd = true,
                minWidth = 204.dp,
            ) {
                InfinityMenuItem(
                    leadingIcon = { Icon(Icons.Rounded.Tune, null, Modifier.size(17.dp)) },
                    text = { Text(stringResource(Res.string.recording_settings), maxLines = 1, softWrap = false) },
                    onClick = { dismiss(); dialog = "mode" },
                )
                InfinityMenuItem(
                    leadingIcon = { Icon(Icons.Rounded.Description, null, Modifier.size(17.dp)) },
                    text = { Text(stringResource(Res.string.recording_hotword_session), maxLines = 1, softWrap = false) },
                    onClick = { dismiss(); dialog = "hotwords" },
                )
                if (state.ready && !active && session.segments.isNotEmpty()) {
                    InfinityMenuItem(
                        leadingIcon = { Icon(Icons.Rounded.Refresh, null, Modifier.size(17.dp)) },
                        text = { Text(stringResource(Res.string.recording_ui_reprocess), maxLines = 1, softWrap = false) },
                        onClick = { dismiss(); dialog = "organize" },
                    )
                }
                if (active && route == RecordingRoute.Consent) {
                    InfinityMenuItem(
                        leadingIcon = { Icon(Icons.Rounded.Cloud, null, Modifier.size(17.dp)) },
                        text = { Text(stringResource(Res.string.recording_enable_cloud), maxLines = 1, softWrap = false) },
                        onClick = { dismiss(); dialog = "consent" },
                    )
                }
                if (!active && session.documentId == null) {
                    InfinityMenuItem(
                        leadingIcon = { Icon(Icons.Rounded.Save, null, Modifier.size(17.dp)) },
                        text = { Text(stringResource(Res.string.recording_save_library), maxLines = 1, softWrap = false) },
                        onClick = { dismiss(); controller.publish(session.id) },
                    )
                }
                if (hasExportGroup) {
                    InfinityMenuDivider()
                    if (openExport != null) {
                        InfinityMenuItem(
                            leadingIcon = { Icon(Icons.Rounded.IosShare, null, Modifier.size(17.dp)) },
                            text = { Text(stringResource(Res.string.recording_export_action), maxLines = 1, softWrap = false) },
                            onClick = { dismiss(); openExport() },
                        )
                    }
                    extraActions.forEach { action ->
                        InfinityMenuItem(
                            leadingIcon = { Icon(action.icon, null, Modifier.size(17.dp)) },
                            text = { Text(action.label, maxLines = 1, softWrap = false) },
                            destructive = action.destructive,
                            enabled = action.enabled,
                            onClick = {
                                dismiss()
                                action.onClick()
                            },
                        )
                    }
                }
                if (!active) {
                    InfinityMenuDivider()
                    InfinityMenuItem(
                        leadingIcon = { Icon(Icons.Rounded.DeleteOutline, null, Modifier.size(17.dp)) },
                        text = { Text(stringResource(Res.string.recording_ui_delete), maxLines = 1, softWrap = false) },
                        destructive = true,
                        onClick = {
                            dismiss()
                            contextTargetId = null
                            dialog = "delete"
                        },
                    )
                }
            }
        }
    }

    InfinityPageStack(
        pages = listOfNotNull(subpage),
        popped = subpage?.let { emptyList() },
        onPop = closeSubpage,
        modifier = Modifier.fillMaxSize(),
    ) { stack ->
        when (stack.lastOrNull()) {
            "setup" -> RecordingSetupPage(
                controller = controller,
                onFinish = closeSubpage,
                firstRun = false,
                supportsLocalInference = host.localInferenceAvailable,
            )
            "settings" -> RecordingSettingsScreen(
                controller = controller,
                onBack = closeSubpage,
                onQuickModels = host.onQuickModels,
                onLocalModels = host.onLocalModels,
                localInferenceAvailable = host.localInferenceAvailable,
            )
            "hotwords" -> RecordingHotwordLibrary(controller, onBack = closeSubpage)
            "voice" -> RecordingVoiceLibrary(controller, onBack = closeSubpage)
            else -> RecordingPageContent(
                state = state,
                current = current,
                organized = organized,
                route = route,
                waveform = controller.waveform,
                playing = playback.playing,
                positionMs = playback.position,
                playbackEnvelope = playbackEnvelope,
                playbackSpeed = playback.playbackSpeed,
                onPlaybackSpeedChange = { speed -> playback.setPlaybackSpeed(speed) },
                captureState = captureState,
                canSwitchInputDevice = inputDevices.isNotEmpty() || host.onSwitchAudioInput != null,
                onResumeCapture = { current?.let { host.onBeginCapture(it.id) } },
                onSwitchInputDevice = {
                    if (host.onSwitchAudioInput != null) {
                        host.onSwitchAudioInput.invoke()
                    } else {
                        dialog = "input-device"
                    }
                },
                onBack = backAction,
                onHistory = showHistory,
                onMode = { dialog = "mode" },
                onSelect = selectSession,
                desktopMasterDetail = host.desktopMasterDetail,
                onAutoSelectDesktop = { targetId ->
                    selected = targetId
                    userClearedSelection = false
                },
                onRenameSession = { target ->
                    contextTargetId = target.id
                    dialog = "rename"
                },
                onDeleteSession = { target ->
                    contextTargetId = target.id
                    dialog = "delete"
                },
                onExportSession = host.onOpenExport,
                onRevealSessionInFinder = host.onRevealSessionInFinder,
                onOrganizedChange = { if (!editing) organized = it },
                onEdit = {
                    current?.let {
                        val sanitized = stripStandaloneRecordingSeekLines(it.organized)
                        editorBaseline = sanitized
                        editorText = sanitized
                        editing = true
                        organized = true
                    }
                },
                recordOverflowDropdown = recordOverflowDropdown,
                onRename = { contextTargetId = null; dialog = "rename" },
                onSelectLanguage = { language ->
                    if (current != null && language != current.outputLanguage) {
                        controller.selectLanguage(current.id, language)
                        pendingLanguage = language
                        dialog = if (!active && current.organized.isNotBlank()) "organize" else null
                    }
                },
                onExport = openExport,
                onExportRaw = current?.let { target -> { host.onExportRaw(target) } },
                canRecognizeTranscript = canRecognize,
                onOpenHotwords = { dialog = "hotwords" },
                onDiscard = { dialog = "discard" },
                onReturnActive = { selected = state.activeId; userClearedSelection = false; organized = false },
                editor = if (!editing || current == null) null else RecordingInlineEditor(
                    editorText,
                    { editorText = it },
                    onSave = {
                        if (editorText != editorBaseline || editorText != current.organized) {
                            controller.updateDraft(current.id, current.title, current.hotwords, current.useHotwordLibrary, editorText)
                        }
                        editing = false
                    },
                    onCancel = {
                        if (editorText == editorBaseline) editing = false
                        else {
                            leaveToHistory = false
                            dialog = "unsaved"
                        }
                    },
                ),
                onConsent = { dialog = "consent" },
                onPlay = play,
                onTogglePlayback = {
                    if (playback.playing) playback.pause() else play(playback.position.toLong())
                },
                onSeek = { playback.position = it },
                onSeekFinished = { play(playback.position.toLong()) },
                onBegin = { host.onBeginCapture(null) },
                onPauseResume = {
                    current?.let { if (paused) host.onBeginCapture(it.id) else controller.pause() }
                },
                onFinish = { dialog = "finish" },
                onContinue = { dialog = "continue" },
                onOrganize = { dialog = "organize" },
                onRetryOrganize = { current?.let { controller.retry(it.id) } },
                onCancelOrganize = { current?.let { controller.cancelOrganize(it.id) } },
                onSwitchToLocal = { current?.let { controller.switchToLocalAndRetry(it.id) } },
                onDismissFailure = controller::dismissFailure,
                asrModel = asr,
                effectiveHotwords = effectiveHotwords,
                onDownloadAsr = controller::downloadAsrModel,
                onCancelDownload = controller::cancelAsrModelDownload,
                onRecognize = {
                    if (canRecognize && current != null) {
                        dialog = "recognize"
                    }
                },
                onCancelRecognize = controller::cancelRecognize,
                speakerModel = speakerModel,
                onAnalyzeSpeakers = { current?.let { controller.analyzeSpeakers(it.id) } },
                onSpeakerSettings = { dialog = "mode" },
                onSpeakerSelect = {
                    speakerId = it.id
                    speakerSegment = it.segmentStartMs
                    speakerSegments = ArrayList(it.segmentStartMsList)
                    dialog = "speaker"
                },
                batchOperation = batchOperation,
                onDeleteRecordings = { controller.deleteBatch(it).await() },
                onAddTile = host.onAddTile,
            )
        }
    }

    if (subpage == null) when (dialog) {
        "mode" -> if (state.ready && (selected == null || current != null)) RecordingWorkspaceSettings(
            mode = current?.mode ?: defaultMode,
            language = current?.outputLanguage ?: controller.store.outputLanguage,
            live = current?.liveOrganization ?: controller.store.liveOrganization,
            speakers = current?.distinguishSpeakers ?: controller.store.distinguishSpeakers,
            fallback = controller.store.fallback,
            single = current != null,
            dismiss = { dialog = null },
            onSave = { mode, language, live, speakers, fallback ->
                if (current == null) {
                    defaultMode = mode
                    controller.store.fallback = fallback
                }
                controller.configure(current?.id, mode, language, live, speakers)
                dialog = null
            },
            localInferenceAvailable = host.localInferenceAvailable,
        ) {
            if (current?.cloudConsent != null) {
                RecordingDialogGroup {
                    RecordingDialogRow(
                        stringResource(Res.string.recording_revoke),
                        { controller.allowCloud(current.id, null); dialog = null },
                        icon = Icons.Rounded.Cloud,
                        destructive = true,
                    )
                }
            }
            RecordingDialogGroup(stringResource(Res.string.recording_dialog_resources)) {
                val showRecordingSettingsEntry = host.onOpenRecordingSettings != null ||
                    (host.showModelSettingsRow && !host.desktopMasterDetail)
                if (showRecordingSettingsEntry) {
                    RecordingDialogRow(
                        stringResource(Res.string.recording_cleanup_settings_entry),
                        {
                            dialog = null
                            val openExternal = host.onOpenRecordingSettings
                            if (openExternal != null) {
                                openExternal()
                            } else if (!host.desktopMasterDetail) {
                                showModelSettings = true
                            }
                        },
                        icon = Icons.Rounded.Settings,
                    )
                    InfinityGroupDivider()
                }
                RecordingDialogRow(
                    stringResource(Res.string.recording_setup_title),
                    { dialog = null; showSetup = true },
                    icon = Icons.Rounded.FileDownload,
                )
                InfinityGroupDivider()
                RecordingDialogRow(
                    stringResource(Res.string.recording_hotword_library),
                    { dialog = null; showHotwords = true },
                    icon = Icons.Rounded.Description,
                )
                InfinityGroupDivider()
                RecordingDialogRow(
                    stringResource(Res.string.recording_speaker_library),
                    { dialog = null; showVoice = true },
                    icon = Icons.Rounded.Person,
                )
            }
        }

        "speaker" -> if (current != null) {
            val targetSpeakerId = speakerId
            if (targetSpeakerId != null) {
                RecordingSpeakerSheet(
                    current,
                    RecordingSpeakerSelection(targetSpeakerId, speakerSegment, speakerSegments),
                    controller,
                ) {
                    dialog = null
                }
            }
        }

        "finish" -> RecordingConfirm(
            title = Res.string.recording_finish_question,
            message = stringResource(Res.string.recording_finish_detail),
            confirm = Res.string.recording_finish_save,
            dismiss = { dialog = null },
            action = { dialog = null; organized = true; host.onFinishCapture() },
            cancel = stringResource(Res.string.recording_return_active),
            icon = Icons.Rounded.Stop,
            note = stringResource(
                if (current?.manualEdit == true) Res.string.recording_dialog_manual_kept
                else Res.string.recording_dialog_finish_cleanup,
            ),
        )

        "continue" -> if (current != null && !active) {
            RecordingConfirm(
                title = Res.string.recording_resume,
                message = stringResource(Res.string.recording_append_detail, current.title),
                confirm = Res.string.recording_append_start,
                dismiss = { dialog = null },
                action = { dialog = null; host.onBeginCapture(current.id) },
                icon = Icons.Rounded.Mic,
                note = stringResource(Res.string.recording_dialog_append_position, recordingTimestamp(current.durationMs)),
            )
        }

        "discard" -> if (current != null && active) {
            val detail = stringResource(
                if (state.appending) Res.string.recording_discard_append_detail else Res.string.recording_discard_detail,
            )
            RecordingConfirm(
                title = stringResource(
                    if (state.appending) Res.string.recording_discard_append_question else Res.string.recording_discard_question,
                ),
                message = detail,
                confirm = stringResource(
                    if (state.appending) Res.string.recording_discard_append else Res.string.recording_discard_all,
                ),
                cancel = stringResource(Res.string.recording_return_active),
                destructive = true,
                note = if (current.cloudConsent == null) null else stringResource(Res.string.recording_discard_cloud),
                warning = true,
                action = { dialog = null; organized = false; host.onDiscardCapture() },
                dismiss = { dialog = null },
            )
        }

        "rename" -> {
            val renameTarget = state.sessions.firstOrNull { it.id == (contextTargetId ?: current?.id) }
            if (renameTarget != null) {
                RecordingSharedRenameDialog(
                    renameTarget,
                    { contextTargetId = null; dialog = null },
                ) { title ->
                    controller.updateDraft(renameTarget.id, title, renameTarget.hotwords, renameTarget.useHotwordLibrary, null)
                    contextTargetId = null
                    dialog = null
                }
            }
        }

        "unsaved" -> RecordingConfirm(
            title = stringResource(Res.string.recording_discard_edit_question),
            message = stringResource(Res.string.recording_discard_edit_detail),
            confirm = stringResource(Res.string.recording_discard),
            dismiss = { pendingSelectId = null; dialog = null },
            action = {
                dialog = null
                editing = false
                val nextId = pendingSelectId
                pendingSelectId = null
                if (nextId != null) {
                    selected = nextId
                    userClearedSelection = false
                    organized = false
                } else if (leaveToHistory) {
                    if (backToHistory) showHistory() else onBack()
                }
            },
            cancel = stringResource(Res.string.recording_dialog_keep_editing),
            destructive = true,
        )

        "consent" -> {
            val key = state.cloudKey
            val name = state.cloudLabel
            if (current != null && key != null && name != null) {
                RecordingConfirm(
                    title = Res.string.recording_enable_cloud,
                    message = stringResource(Res.string.recording_consent_detail, name),
                    confirm = Res.string.recording_allow,
                    dismiss = { dialog = null },
                    action = { dialog = null; controller.allowCloud(current.id, key) },
                    icon = Icons.Rounded.Cloud,
                )
            }
        }

        "organize" -> if (current != null) {
            val language = pendingLanguage ?: current.outputLanguage
            RecordingConfirm(
                title = Res.string.recording_ui_reprocess,
                message = stringResource(Res.string.recording_reorganize_language, language.label),
                confirm = Res.string.recording_ui_reprocess,
                dismiss = { pendingLanguage = null; dialog = null },
                action = {
                    pendingLanguage = null
                    dialog = if (route == RecordingRoute.Consent) "consent" else null
                    if (route == RecordingRoute.Local || route == RecordingRoute.Cloud || route == RecordingRoute.Consent) {
                        controller.retry(current.id, language)
                        organized = true
                    } else {
                        val msg = if (route == RecordingRoute.Raw) RecordingUiMessage.MODE_RAW else RecordingUiMessage.ROUTE_UNAVAILABLE
                        controller.report(recordingUiMessageCode(msg))
                    }
                },
                icon = Icons.Rounded.Refresh,
            )
        }

        "delete" -> {
            val deleteTarget = state.sessions.firstOrNull { it.id == (contextTargetId ?: current?.id) }
            if (deleteTarget != null && deleteTarget.id != state.activeId) {
                RecordingConfirm(
                    title = stringResource(Res.string.recording_ui_delete),
                    message = stringResource(
                        if (deleteTarget.documentId == null) Res.string.recording_ui_delete_detail
                        else Res.string.recording_ui_delete_detail_document,
                    ),
                    confirm = stringResource(Res.string.recording_ui_delete_confirm),
                    destructive = true,
                    action = {
                        dialog = null
                        contextTargetId = null
                        if (deleteTarget.id == resolvedSelectedId) {
                            if (host.desktopMasterDetail) {
                                selected = resolveDesktopRecordingAfterDelete(deleteTarget.id, state.sessions, state.activeId)
                                userClearedSelection = false
                            } else {
                                showHistory()
                            }
                        }
                        controller.delete(deleteTarget.id)
                    },
                    dismiss = { contextTargetId = null; dialog = null },
                )
            }
        }

        "recognize" -> if (current != null && canRecognize) {
            if (route == RecordingRoute.Raw) {
                RecordingConfirm(
                    title = stringResource(Res.string.recording_recognize),
                    message = stringResource(Res.string.recording_recognize_confirm_detail, current.title),
                    confirm = stringResource(Res.string.recording_dialog_start_recognition),
                    dismiss = { dialog = null },
                    action = {
                        dialog = null
                        controller.recognize(current.id, rewriteOrganized = false)
                    },
                    icon = Icons.Rounded.Refresh,
                )
            } else {
                var rewrite by rememberSaveable(current.id) { mutableStateOf(false) }
                InfinityConfirmDialog(
                    title = stringResource(Res.string.recording_recognize),
                    message = stringResource(Res.string.recording_recognize_confirm_detail, current.title),
                    confirmText = stringResource(Res.string.recording_dialog_start_recognition),
                    cancelText = stringResource(Res.string.recording_cancel),
                    onConfirm = {
                        dialog = null
                        controller.recognize(current.id, rewriteOrganized = rewrite)
                    },
                    onCancel = { dialog = null },
                    modifier = Modifier.semantics { testTag = "recording_dialog" },
                    icon = Icons.Rounded.Refresh,
                    content = {
                        BettboxListGroup {
                            SettingsToggle(
                                title = stringResource(Res.string.recording_recognize_rewrite_toggle),
                                checked = rewrite,
                                onCheckedChange = { rewrite = it },
                            )
                        }
                    },
                )
            }
        }

        "hotwords" -> if (current != null) RecordingSharedSessionHotwords(current, { dialog = null }) { words, useLibrary ->
            controller.updateDraft(current.id, current.title, words, useLibrary, null)
            dialog = null
        }

        "input-device" -> if (current != null && active) {
            RecordingInputDeviceSheet(
                devices = inputDevices,
                selectedDeviceId = selectedInputDeviceId,
                onDismiss = { dialog = null },
                onConfirmAndResume = { chosenId ->
                    controller.selectInputDevice(chosenId)
                    dialog = null
                    host.onBeginCapture(current.id)
                },
            )
        }
    }
}

@Composable
private fun RecordingSharedRenameDialog(item: RecordingSession, dismiss: () -> Unit, save: (String) -> Unit) {
    var title by rememberSaveable(item.id) { mutableStateOf(item.title) }
    RecordingDialog(
        stringResource(Res.string.recording_rename_title),
        dismiss,
        icon = Icons.Rounded.Edit,
        width = 412.dp,
        footer = {
            RecordingDialogActions(
                stringResource(Res.string.recording_save),
                { save(title) },
                dismiss,
                confirmEnabled = title.isNotBlank(),
            )
        },
    ) {
        val focus = remember { FocusRequester() }
        val keyboard = LocalSoftwareKeyboardController.current
        SettingsInput(
            title,
            { title = it.take(100) },
            stringResource(Res.string.recording_dialog_title),
            modifier = Modifier.focusRequester(focus),
        )
        LaunchedEffect(Unit) { focus.requestFocus(); keyboard?.show() }
    }
}

@Composable
private fun RecordingSharedSessionHotwords(item: RecordingSession, dismiss: () -> Unit, save: (List<String>, Boolean) -> Unit) {
    var words by rememberSaveable(item.id) { mutableStateOf(item.hotwords.joinToString("\n")) }
    var useLibrary by rememberSaveable(item.id) { mutableStateOf(item.useHotwordLibrary) }
    RecordingDialog(
        stringResource(Res.string.recording_hotword_session),
        dismiss,
        icon = Icons.Rounded.Description,
        subtitle = item.title,
        footer = {
            RecordingDialogActions(
                stringResource(Res.string.recording_dialog_save_hotwords),
                { save(words.lines(), useLibrary) },
                dismiss,
            )
        },
    ) {
        RecordingDialogGroup {
            RecordingDialogRow(
                stringResource(Res.string.recording_hotword_use_library),
                { useLibrary = !useLibrary },
                checked = useLibrary,
            )
        }
        InfinityTextField(
            words,
            { words = it },
            Modifier.fillMaxWidth(),
            minLines = 4,
            maxLines = 6,
            label = { Text(stringResource(Res.string.recording_hotword_words)) },
            textStyle = MaterialTheme.typography.bodyMedium.forInput(),
        )
        RecordingDialogNote(stringResource(Res.string.recording_dialog_hotword_scope))
    }
}

@Composable
internal fun RecordingWorkspaceSettings(
    mode: RecordingMode,
    language: RecordingLanguage,
    live: Boolean,
    speakers: Boolean,
    fallback: Boolean,
    single: Boolean,
    dismiss: () -> Unit,
    onSave: (RecordingMode, RecordingLanguage, Boolean, Boolean, Boolean) -> Unit,
    localInferenceAvailable: Boolean = AppBuildInfo.localInferenceAvailable,
    resources: @Composable () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    var route by rememberSaveable { mutableStateOf(mode) }
    var output by rememberSaveable { mutableStateOf(language) }
    var draft by rememberSaveable { mutableStateOf(live) }
    var separate by rememberSaveable { mutableStateOf(speakers) }
    var fallbackState by rememberSaveable { mutableStateOf(fallback) }
    var modeMenuOpen by remember { mutableStateOf(false) }
    var languageMenuOpen by remember { mutableStateOf(false) }
    val modeOptions = remember(localInferenceAvailable) {
        buildList {
            if (localInferenceAvailable) {
                add(Triple(RecordingMode.Local, Res.string.recording_mode_local, Res.string.recording_dialog_mode_local))
            }
            add(Triple(RecordingMode.Auto, Res.string.recording_mode_auto, Res.string.recording_dialog_mode_cloud))
            add(Triple(RecordingMode.Raw, Res.string.recording_mode_raw, Res.string.recording_dialog_mode_raw))
        }
    }
    val currentModeLabel = stringResource(
        when (route) {
            RecordingMode.Local -> Res.string.recording_mode_local
            RecordingMode.Auto -> Res.string.recording_mode_auto
            RecordingMode.Raw -> Res.string.recording_mode_raw
        },
    )
    RecordingDialog(
        stringResource(Res.string.recording_settings),
        dismiss,
        icon = Icons.Rounded.Tune,
        subtitle = stringResource(if (single) Res.string.recording_dialog_scope_one else Res.string.recording_dialog_scope_new),
        width = 448.dp,
        footer = {
            RecordingDialogActions(
                stringResource(Res.string.recording_dialog_apply),
                { onSave(route, output, draft, separate, fallbackState) },
                dismiss,
            )
        },
    ) {
        RecordingDialogGroup(stringResource(Res.string.recording_dialog_organize_output)) {
            InfinitySettingsItem(
                title = stringResource(Res.string.recording_route_title),
                onClick = { modeMenuOpen = true },
                modifier = Modifier
                    .semantics { stateDescription = currentModeLabel }
                    .infinityMenuHost(active = modeMenuOpen),
                trailingContent = {
                    Box {
                        RecordingDropdownValueChip(
                            value = currentModeLabel,
                            active = modeMenuOpen,
                        )
                        InfinityDropdownMenu(
                            expanded = modeMenuOpen,
                            onDismissRequest = { modeMenuOpen = false },
                            alignToAnchorEnd = true,
                            minWidth = 220.dp,
                        ) {
                            modeOptions.forEach { (option, labelRes, detailRes) ->
                                val selected = route == option
                                InfinityMenuItem(
                                    text = {
                                        Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                                            Text(
                                                text = stringResource(labelRes),
                                                color = if (selected) scheme.primary else scheme.onSurface,
                                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                            Text(
                                                text = stringResource(detailRes),
                                                style = InfinityTypography.labelSmall.copy(fontSize = 11.sp),
                                                color = scheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                    },
                                    selected = selected,
                                    onClick = {
                                        route = option
                                        modeMenuOpen = false
                                    },
                                )
                            }
                        }
                    }
                },
            )
            InfinityGroupDivider()
            InfinitySettingsItem(
                title = stringResource(if (single) Res.string.recording_output_language else Res.string.recording_default_language),
                onClick = { languageMenuOpen = true },
                modifier = Modifier
                    .semantics { stateDescription = output.label }
                    .infinityMenuHost(active = languageMenuOpen),
                trailingContent = {
                    Box {
                        RecordingDropdownValueChip(
                            value = output.label,
                            active = languageMenuOpen,
                        )
                        InfinityDropdownMenu(
                            expanded = languageMenuOpen,
                            onDismissRequest = { languageMenuOpen = false },
                            alignToAnchorEnd = true,
                            minWidth = 176.dp,
                        ) {
                            RecordingLanguage.entries.forEach { option ->
                                InfinityMenuItem(
                                    text = { Text(option.label, maxLines = 1, softWrap = false) },
                                    selected = output == option,
                                    onClick = {
                                        output = option
                                        languageMenuOpen = false
                                    },
                                )
                            }
                        }
                    }
                },
            )
        }
        RecordingDialogGroup(stringResource(Res.string.recording_dialog_capture_options)) {
            RecordingDialogRow(stringResource(Res.string.recording_live_setting), { draft = !draft }, checked = draft)
            InfinityGroupDivider()
            RecordingDialogRow(stringResource(Res.string.recording_speaker_distinguish), { separate = !separate }, checked = separate)
            if (!single && localInferenceAvailable) {
                InfinityGroupDivider()
                RecordingDialogRow(stringResource(Res.string.recording_fallback), { fallbackState = !fallbackState }, checked = fallbackState)
            }
        }
        resources()
    }
}

/** 内容区达到这个宽度与高度时用内屏版式：通栏录音卡加逐字稿、整理稿双栏。 */
private val RecordingWideWidth = 600.dp
private val RecordingWideHeight = 480.dp

/**
 * 外屏版式下，内容区（顶栏以下、含底部操作区）达到这个高度时录音卡与页签固定在顶部、仅正文滚动；
 * 更矮的窗口整页滚动。固定的页头与操作区合计约 350dp，这个值保证正文至少留有 200dp 左右。
 */
private val RecordingPinnedHeight = 560.dp

/** 录音页一次渲染用到的状态，以及由它推出的几个判断。 */
internal class RecordingView(
    val state: RecordingScreenState,
    val current: RecordingSession?,
    val route: RecordingRoute,
    val playing: Boolean,
    val positionMs: Float,
    val playbackEnvelope: List<Float>,
    val playbackSpeed: Float,
    val captureState: RecordingCaptureState,
    val canSwitchInputDevice: Boolean,
    val asrModel: RecordingAsrModelState,
    val speakerModel: RecordingAsrModelState,
    val effectiveHotwords: List<RecordingHotword>,
    val waveform: StateFlow<RecordingWaveformSamples>,
) {
    val active = current != null && state.activeId == current.id
    val paused = current?.phase == RecordingPhase.Paused
    val organizing = current != null && (state.organizeRun?.sessionId == current.id || state.organizingId == current.id)
    val recognizing = current != null && state.recognizingId == current.id
    val canRecognize = asrModel == RecordingAsrModelState.Installed &&
        current?.let { recordingCanRecognize(it, state.activeId, state.recognizingId) } == true
}

/** 录音页只渲染状态和派发动作，录音、播放与整理的生命周期由宿主持有。 */
@Composable
internal fun RecordingPageContent(
    state: RecordingScreenState,
    current: RecordingSession?,
    organized: Boolean,
    route: RecordingRoute,
    waveform: StateFlow<RecordingWaveformSamples>,
    playing: Boolean = false,
    positionMs: Float = 0f,
    playbackEnvelope: List<Float> = emptyList(),
    playbackSpeed: Float = 1.0f,
    onPlaybackSpeedChange: (Float) -> Unit = {},
    captureState: RecordingCaptureState = RecordingCaptureState.Idle,
    canSwitchInputDevice: Boolean = false,
    onResumeCapture: () -> Unit = {},
    onSwitchInputDevice: () -> Unit = {},
    onBack: () -> Unit = {},
    onHistory: () -> Unit = {},
    onMode: () -> Unit = {},
    onSelect: (RecordingSession) -> Unit = {},
    onOrganizedChange: (Boolean) -> Unit = {},
    onEdit: () -> Unit = {},
    onConsent: () -> Unit = {},
    onPlay: (Long) -> Unit = {},
    onTogglePlayback: () -> Unit = {},
    onSeek: (Float) -> Unit = {},
    onSeekFinished: () -> Unit = {},
    onBegin: () -> Unit = {},
    onPauseResume: () -> Unit = {},
    onFinish: () -> Unit = {},
    onContinue: () -> Unit = {},
    onOrganize: () -> Unit = {},
    onRetryOrganize: () -> Unit = onOrganize,
    onCancelOrganize: () -> Unit = {},
    onSwitchToLocal: () -> Unit = {},
    onDismissFailure: (Int) -> Unit = {},
    asrModel: RecordingAsrModelState = RecordingAsrModelState.Installed,
    effectiveHotwords: List<RecordingHotword> = emptyList(),
    onDownloadAsr: () -> Unit = {},
    onCancelDownload: () -> Unit = {},
    onRecognize: () -> Unit = {},
    onCancelRecognize: () -> Unit = {},
    speakerModel: RecordingAsrModelState = RecordingAsrModelState.Installed,
    onAnalyzeSpeakers: () -> Unit = {},
    onSpeakerSettings: () -> Unit = {},
    onSpeakerSelect: (RecordingSpeakerSelection) -> Unit = {},
    recordOverflowDropdown: (@Composable (Boolean, () -> Unit) -> Unit)? = null,
    onRename: () -> Unit = onEdit,
    onSelectLanguage: (RecordingLanguage) -> Unit = {},
    onExport: (() -> Unit)? = null,
    onExportRaw: (() -> Unit)? = null,
    canRecognizeTranscript: Boolean = false,
    onOpenHotwords: () -> Unit = {},
    onDiscard: () -> Unit = {},
    onReturnActive: () -> Unit = onHistory,
    editor: RecordingInlineEditor? = null,
    batchOperation: RecordingBatchOperation = remember { RecordingBatchOperation() },
    onDeleteRecordings: suspend (Collection<String>) -> RecordingBatchDeletion = { RecordingBatchDeletion() },
    onAddTile: (() -> Unit)? = null,
    desktopMasterDetail: Boolean = false,
    onAutoSelectDesktop: ((String) -> Unit)? = null,
    onRenameSession: ((RecordingSession) -> Unit)? = null,
    onDeleteSession: ((RecordingSession) -> Unit)? = null,
    onExportSession: ((RecordingSession) -> Unit)? = null,
    onRevealSessionInFinder: ((RecordingSession) -> Unit)? = null,
) {
    var historyQuery by rememberSaveable { mutableStateOf("") }
    var selectedRecordings by rememberSaveable { mutableStateOf(arrayListOf<String>()) }
    var selectingRecordings by rememberSaveable { mutableStateOf(false) }
    var desktopSidebarCollapsed by rememberSaveable { mutableStateOf(false) }
    var batchConfirmation by remember { mutableStateOf<List<RecordingSession>?>(null) }
    var confirmationVisible by remember { mutableStateOf(false) }
    val deleting = batchOperation.deleting
    var deleteResult by remember { mutableStateOf<RecordingBatchDeletion?>(null) }
    val focus = LocalFocusManager.current
    val eligibleSelection = remember(state.sessions, state.activeId, selectedRecordings) {
        val selectedIds = selectedRecordings.toSet()
        state.sessions.filter { it.id in selectedIds && recordingDeletable(it, state.activeId) }
    }
    val clearSelection = {
        selectedRecordings = arrayListOf()
        selectingRecordings = false
    }
    val finishedDeletion = batchOperation.result
    LaunchedEffect(finishedDeletion) {
        val result = finishedDeletion ?: return@LaunchedEffect
        selectedRecordings = ArrayList(result.failed)
        selectingRecordings = result.failed.isNotEmpty()
        deleteResult = result
        batchOperation.consumeResult()
    }
    LaunchedEffect(current?.id, desktopMasterDetail) {
        if (!desktopMasterDetail && current != null && !deleting) {
            confirmationVisible = false
            clearSelection()
        }
    }
    val historySelecting = (current == null || desktopMasterDetail) && selectingRecordings
    val pageBack = {
        if (historySelecting) {
            if (!deleting) clearSelection()
        } else onBack()
    }
    BackHandler(enabled = historySelecting, onBack = pageBack)
    val historyList = rememberLazyListState()
    val animationsEnabled = rememberAnimationsEnabled()
    val haptics = LocalInfinityHaptics.current
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val desktopMetrics = if (desktopMasterDetail) {
            resolveDesktopRecordingLayout(maxWidth.value, maxHeight.value, desktopSidebarCollapsed)
        } else {
            null
        }
        val useDesktopSplit = desktopMetrics?.useMasterDetail == true
        LaunchedEffect(useDesktopSplit, state.ready, state.activeId, state.sessions, current?.id) {
            if (useDesktopSplit && current == null) {
                val autoId = resolveDesktopRecordingSelectionId(state.ready, null, state.activeId, state.sessions)
                if (autoId != null) {
                    onAutoSelectDesktop?.invoke(autoId)
                }
            }
        }
        if (useDesktopSplit && desktopMetrics != null) {
            val view = RecordingView(
                state = state,
                current = current,
                route = route,
                playing = playing,
                positionMs = positionMs,
                playbackEnvelope = playbackEnvelope,
                playbackSpeed = playbackSpeed,
                captureState = captureState,
                canSwitchInputDevice = canSwitchInputDevice,
                asrModel = asrModel,
                speakerModel = speakerModel,
                effectiveHotwords = effectiveHotwords,
                waveform = waveform,
            )
            val transcriptBanners: @Composable () -> Unit = {
                TranscriptPaneStatusBanners(view, onDownloadAsr, onCancelDownload, onCancelRecognize)
            }
            val transcriptDropdown: @Composable () -> Unit = {
                RecordingTranscriptDropdownControl(
                    view = view,
                    canRecognize = canRecognizeTranscript,
                    onRecognize = onRecognize,
                    onOpenHotwords = onOpenHotwords,
                    onExportRaw = onExportRaw,
                )
            }
            val speakerTools: @Composable () -> Unit = {
                val visibleSpeakerSession = rememberLastNonNull(
                    current?.takeIf { it.distinguishSpeakers && !view.active },
                )
                androidx.compose.animation.AnimatedVisibility(
                    visible = current?.distinguishSpeakers == true && !view.active,
                    enter = InfinityMotion.expandIn,
                    exit = InfinityMotion.shrinkOut,
                ) {
                    if (visibleSpeakerSession != null) {
                        RecordingSpeakerStatus(visibleSpeakerSession, state, speakerModel, onAnalyzeSpeakers, onSpeakerSettings)
                    }
                }
            }
            DesktopRecordingMasterDetailLayout(
                metrics = desktopMetrics,
                sidebarCollapsed = desktopSidebarCollapsed,
                onToggleSidebar = { desktopSidebarCollapsed = !desktopSidebarCollapsed },
                state = state,
                view = view,
                organized = organized,
                historyList = historyList,
                historyQuery = historyQuery,
                onHistoryQueryChange = { historyQuery = it },
                selecting = selectingRecordings,
                selectedIds = eligibleSelection.mapTo(mutableSetOf()) { it.id },
                onSelectionChange = {
                    selectingRecordings = true
                    selectedRecordings = ArrayList(it)
                },
                onExitSelection = clearSelection,
                onDeleteSelection = {
                    if (!batchOperation.deleting && batchConfirmation == null && eligibleSelection.isNotEmpty()) {
                        focus.clearFocus()
                        batchConfirmation = eligibleSelection
                        confirmationVisible = true
                    }
                },
                deleteResult = deleteResult,
                deleting = deleting,
                animationsEnabled = animationsEnabled,
                onMode = onMode,
                onSelect = onSelect,
                onStart = onBegin,
                onReturnActive = onReturnActive,
                onOrganizedChange = onOrganizedChange,
                onEdit = onEdit,
                onConsent = onConsent,
                recordOverflowDropdown = recordOverflowDropdown,
                onRename = onRename,
                onRenameSession = { target ->
                    onRenameSession?.invoke(target) ?: run {
                        onSelect(target)
                        onRename()
                    }
                },
                onDeleteSession = { target ->
                    onDeleteSession?.invoke(target) ?: run {
                        onSelect(target)
                    }
                },
                onExportSession = onExportSession,
                onRevealSessionInFinder = onRevealSessionInFinder,
                onSelectLanguage = onSelectLanguage,
                onExport = onExport,
                transcriptDropdown = transcriptDropdown,
                transcriptBanners = transcriptBanners,
                speakerTools = speakerTools,
                onPlay = onPlay,
                onTogglePlayback = onTogglePlayback,
                onPlaybackSpeedChange = onPlaybackSpeedChange,
                onResumeCapture = onResumeCapture,
                onSwitchInputDevice = onSwitchInputDevice,
                onSeek = onSeek,
                onSeekFinished = onSeekFinished,
                onPauseResume = onPauseResume,
                onFinish = onFinish,
                onContinue = onContinue,
                onDiscard = onDiscard,
                onOrganize = onOrganize,
                onRetryOrganize = onRetryOrganize,
                onCancelOrganize = onCancelOrganize,
                onSwitchToLocal = onSwitchToLocal,
                onDismissFailure = onDismissFailure,
                onSpeakerSelect = onSpeakerSelect,
                editor = editor,
            )
        } else {
        val outerWide = maxWidth >= RecordingWideWidth && maxHeight >= RecordingWideHeight + 64.dp
        val showTopBarContinue = outerWide && current != null &&
            state.activeId == null && current.canContinue && editor == null
        InfinityPageLayout(
            title = stringResource(Res.string.recording_title),
            onBack = if (desktopMasterDetail && current == null && !historySelecting) null else pageBack,
            scrollable = false,
            bodyPadding = PaddingValues(),
            titleContent = if (current == null) null else {
                {
                    Row(
                        Modifier.clickable(onClick = onRename).heightIn(min = 44.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            current.title,
                            style = InfinityTypography.titleLarge,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        Icon(
                            Icons.Rounded.Edit,
                            stringResource(Res.string.recording_rename_title),
                            Modifier.size(16.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            },
            actions = {
                if (showTopBarContinue) {
                    InfinityPillButton(
                        text = stringResource(Res.string.recording_resume),
                        onClick = onContinue,
                        tone = InfinityPillTone.NEUTRAL,
                        icon = Icons.Rounded.Mic,
                        compact = true,
                        modifier = Modifier.padding(end = 4.dp),
                    )
                }
                if (current == null) {
                    InfinityIconButton(
                        icon = Icons.Rounded.Settings,
                        contentDescription = stringResource(Res.string.recording_settings),
                        onClick = { clearSelection(); onMode() },
                        enabled = !deleting,
                    )
                } else {
                    var overflowMenuOpen by remember(current.id) { mutableStateOf(false) }
                    Box {
                        InfinityIconButton(
                            icon = Icons.Rounded.MoreHoriz,
                            contentDescription = stringResource(Res.string.recording_actions),
                            onClick = {
                                if (recordOverflowDropdown != null) overflowMenuOpen = true else onMode()
                            },
                            enabled = !deleting,
                            modifier = Modifier.infinityMenuHost(active = overflowMenuOpen),
                        )
                        recordOverflowDropdown?.invoke(overflowMenuOpen) { overflowMenuOpen = false }
                    }
                }
            },
        ) {
            BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
                val wide = maxWidth >= RecordingWideWidth && maxHeight >= RecordingWideHeight
                val pinned = maxHeight >= RecordingPinnedHeight
                val compactNarrowChrome = !wide && (maxWidth < 395.dp || LocalDensity.current.fontScale >= 1.15f)
                // 同一录音的实时听写持续更新，只在列表与详情之间播放转场。
                AnimatedContent(
                    targetState = current,
                    modifier = Modifier.fillMaxSize().clipToBounds(),
                    contentKey = { it != null },
                    transitionSpec = {
                        if (animationsEnabled) InfinityMotion.sharedAxisX(forward = targetState != null)
                        else EnterTransition.None togetherWith ExitTransition.None
                    },
                    label = "recording_navigation",
                ) { shown ->
                    val foreground = (shown == null) == (current == null)
                    val view = RecordingView(
                        state = state,
                        current = shown,
                        route = route,
                        playing = playing,
                        positionMs = positionMs,
                        playbackEnvelope = playbackEnvelope,
                        playbackSpeed = playbackSpeed,
                        captureState = captureState,
                        canSwitchInputDevice = canSwitchInputDevice,
                        asrModel = asrModel,
                        speakerModel = speakerModel,
                        effectiveHotwords = effectiveHotwords,
                        waveform = waveform,
                    )
                    val transcriptBanners: @Composable () -> Unit = {
                        TranscriptPaneStatusBanners(view, onDownloadAsr, onCancelDownload, onCancelRecognize)
                    }
                    val transcriptDropdown: @Composable () -> Unit = {
                        RecordingTranscriptDropdownControl(
                            view = view,
                            canRecognize = canRecognizeTranscript,
                            onRecognize = onRecognize,
                            onOpenHotwords = onOpenHotwords,
                            onExportRaw = onExportRaw,
                        )
                    }
                    val speakerTools: @Composable () -> Unit = {
                        val visibleSpeakerSession = rememberLastNonNull(
                            shown?.takeIf { it.distinguishSpeakers && !view.active },
                        )
                        androidx.compose.animation.AnimatedVisibility(
                            visible = shown?.distinguishSpeakers == true && !view.active,
                            enter = InfinityMotion.expandIn,
                            exit = InfinityMotion.shrinkOut,
                        ) {
                            if (visibleSpeakerSession != null) {
                                RecordingSpeakerStatus(visibleSpeakerSession, state, speakerModel, onAnalyzeSpeakers, onSpeakerSettings)
                            }
                        }
                    }
                    val buttons: @Composable (Boolean) -> Unit = { compact ->
                        RecordingActionButtons(view, compact, onPauseResume, onFinish, onContinue, onReturnActive)
                    }
                    Box(if (foreground) Modifier.fillMaxSize() else Modifier.fillMaxSize().clearAndSetSemantics {}) {
                        Column(Modifier.fillMaxSize()) {
                            Box(Modifier.weight(1f).fillMaxWidth()) {
                                if (shown == null) {
                                    RecordingWorkspaceHistory(
                                        state, historyList, historyQuery, { historyQuery = it },
                                        onStart = {
                                            clearSelection()
                                            haptics.perform(InfinityHapticEvent.PRIMARY_ACTION)
                                            onBegin()
                                        },
                                        onReturn = { clearSelection(); onReturnActive() },
                                        onSelect = onSelect,
                                        selecting = historySelecting,
                                        selected = eligibleSelection.mapTo(mutableSetOf()) { it.id },
                                        onSelectionChange = {
                                            selectingRecordings = true
                                            selectedRecordings = ArrayList(it)
                                        },
                                        onExitSelection = clearSelection,
                                        onDeleteSelection = {
                                            if (!batchOperation.deleting && batchConfirmation == null && eligibleSelection.isNotEmpty()) {
                                                focus.clearFocus()
                                                batchConfirmation = eligibleSelection
                                                confirmationVisible = true
                                            }
                                        },
                                        enabled = !deleting,
                                        animationsEnabled = animationsEnabled,
                                        onAddTile = onAddTile,
                                    )
                                    RecordingDeleteNotice(
                                        deleteResult,
                                        animationsEnabled,
                                        Modifier.align(Alignment.BottomCenter).widthIn(max = FailureNoticeMaxWidth),
                                    )
                                } else if (wide) {
                                    RecordingWideBody(
                                        view, onMode, onEdit, onConsent, transcriptDropdown, transcriptBanners, onPlay,
                                        onTogglePlayback, onPlaybackSpeedChange, onResumeCapture, onSwitchInputDevice,
                                        onSeek, onSeekFinished, onOrganize, onRetryOrganize, onCancelOrganize, onSwitchToLocal,
                                        onSelectLanguage, onExport, editor, speakerTools, onSpeakerSelect,
                                    )
                                } else {
                                    RecordingNarrowBody(
                                        view, organized, pinned, compactNarrowChrome, onMode, onOrganizedChange, onEdit, onConsent,
                                        transcriptDropdown, transcriptBanners, onPlay, onTogglePlayback, onPlaybackSpeedChange,
                                        onResumeCapture, onSwitchInputDevice, onSeek, onSeekFinished, onOrganize, onRetryOrganize,
                                        onCancelOrganize, onSwitchToLocal, onSelectLanguage, onExport, editor,
                                        speakerTools, onSpeakerSelect,
                                    )
                                }
                                if (foreground) {
                                    // 失败提示只在当前页组合，且浮在操作区上方；整理失败改为页面内状态卡常驻展示。
                                    RecordingFailureNotice(
                                        failure = state.failure?.takeUnless { it == RecordingMessage.ORGANIZE_FAILED.code },
                                        onDismiss = onDismissFailure,
                                        modifier = Modifier.align(Alignment.BottomCenter).widthIn(max = FailureNoticeMaxWidth),
                                    )
                                }
                            }
                            val hasFooterActions = shown != null && (
                                view.active || view.state.activeId != null || (!outerWide && shown.canContinue)
                            )
                            AnimatedVisibility(
                                visible = hasFooterActions,
                                enter = InfinityMotion.expandIn,
                                exit = InfinityMotion.shrinkOut,
                            ) {
                                Column(Modifier.fillMaxWidth()) {
                                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                    Row(
                                        Modifier.fillMaxWidth().padding(horizontal = if (outerWide) 20.dp else 16.dp, vertical = 9.dp),
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        AnimatedVisibility(
                                            visible = view.active,
                                            enter = expandHorizontally(tween(InfinityMotion.DurationMedium, easing = InfinityMotion.EmphasizedDecelerate)) + fadeIn(tween(InfinityMotion.DurationMedium)),
                                            exit = shrinkHorizontally(tween(InfinityMotion.DurationShort + InfinityMotion.DurationFadeOut, easing = InfinityMotion.EmphasizedAccelerate)) + fadeOut(tween(InfinityMotion.DurationShort)),
                                        ) {
                                            InfinityPillButton(
                                                text = stringResource(Res.string.recording_discard),
                                                onClick = {
                                                    haptics.perform(InfinityHapticEvent.DESTRUCTIVE)
                                                    onDiscard()
                                                },
                                                tone = InfinityPillTone.DANGER,
                                                compact = true,
                                            )
                                        }
                                        Spacer(Modifier.weight(1f))
                                        buttons(false)
                                    }
                                }
                            }
                        }
                        // 退场内容在过渡期间保持绘制，但不接收点击。
                        if (!foreground) Box(Modifier.matchParentSize().pointerInput(Unit) {
                            awaitPointerEventScope {
                                while (true) awaitPointerEvent().changes.forEach { it.consume() }
                            }
                        })
                    }
                }
            }
        }
        }
    }
    val confirmedBatch = batchConfirmation
    val batchConfirmOpen = confirmationVisible && (current == null || desktopMasterDetail)
    if (confirmedBatch != null) {
        RecordingBatchDeleteDialog(
            confirmedBatch,
            batchConfirmOpen,
            animationsEnabled,
            dismiss = { confirmationVisible = false },
            onExit = { batchConfirmation = null },
            onConfirm = {
                if (batchConfirmOpen && !batchOperation.deleting) {
                    confirmationVisible = false
                    deleteResult = null
                    batchOperation.submit(confirmedBatch.map { it.id }, onDeleteRecordings)
                }
            },
        )
    }
    LaunchedEffect(deleteResult) {
        if (deleteResult != null) {
            delay(FailureNoticeMillis)
            deleteResult = null
        }
    }
}

/** 覆盖配置变化期间的删除请求，重建后由当前录音页面消费结果。 */
internal class RecordingBatchOperation : ViewModel() {
    var deleting by mutableStateOf(false)
        private set
    var result by mutableStateOf<RecordingBatchDeletion?>(null)
        private set

    fun submit(ids: List<String>, delete: suspend (Collection<String>) -> RecordingBatchDeletion) {
        if (deleting) return
        deleting = true
        viewModelScope.launch {
            try {
                result = delete(ids)
            } finally {
                deleting = false
            }
        }
    }

    fun consumeResult() { result = null }
}

internal class RecordingInlineEditor(val text: String, val onChange: (String) -> Unit, val onSave: () -> Unit, val onCancel: () -> Unit)

@Composable
private fun RecordingNarrowBody(
    view: RecordingView,
    organized: Boolean,
    pinned: Boolean,
    compactChrome: Boolean,
    onMode: () -> Unit,
    onOrganizedChange: (Boolean) -> Unit,
    onEdit: () -> Unit,
    onConsent: () -> Unit,
    transcriptDropdown: @Composable () -> Unit,
    transcriptBanners: @Composable () -> Unit,
    onPlay: (Long) -> Unit,
    onTogglePlayback: () -> Unit,
    onPlaybackSpeedChange: (Float) -> Unit,
    onResumeCapture: () -> Unit,
    onSwitchInputDevice: () -> Unit,
    onSeek: (Float) -> Unit,
    onSeekFinished: () -> Unit,
    onOrganize: () -> Unit,
    onRetryOrganize: () -> Unit,
    onCancelOrganize: () -> Unit,
    onSwitchToLocal: () -> Unit,
    onSelectLanguage: (RecordingLanguage) -> Unit,
    onExport: (() -> Unit)?,
    editor: RecordingInlineEditor?,
    speakerTools: @Composable () -> Unit,
    onSpeakerSelect: (RecordingSpeakerSelection) -> Unit,
) {
    val current = requireNotNull(view.current)
    val paragraphs = remember(current.segments, current.distinguishSpeakers) {
        groupRecordingTranscriptParagraphs(current.segments, current.distinguishSpeakers)
    }
    var seekJumpSeq by remember(current.id) { mutableIntStateOf(0) }
    var seekJumpMs by remember(current.id) { mutableLongStateOf(0L) }
    val handleSeekCommit: (Long) -> Unit = { targetMs ->
        onSeek(targetMs.toFloat())
        onSeekFinished()
        seekJumpMs = targetMs
        seekJumpSeq++
    }
    val edge = 16.dp
    val narrowTabs = listOf(false, true)
    val pagerState = rememberPanelTabPagerState(
        tabs = narrowTabs,
        selected = organized,
        onSelect = onOrganizedChange,
        key = current.id,
    )
    val organizeDot = when {
        view.organizing -> MaterialTheme.colorScheme.primary
        current.lastOrganizeFailure != null && view.route != RecordingRoute.Raw -> MaterialTheme.colorScheme.error
        else -> null
    }
    val pinHeader = pinned || editor != null
    val padding = PaddingValues(start = edge, end = edge, top = 8.dp, bottom = edge)
    val paneTabs: @Composable (Boolean) -> Unit = { activeTabOrganized ->
        InfinityPanelTabs(
            tabs = listOf(
                InfinityPanelTab(false, stringResource(Res.string.recording_raw)),
                InfinityPanelTab(true, stringResource(Res.string.recording_organized), dot = organizeDot),
            ),
            selected = organized,
            onSelect = onOrganizedChange,
            bleed = edge,
            pagerState = pagerState,
            compactPadding = compactChrome,
            trailing = {
                if (activeTabOrganized) {
                    OrganizedPaneTrailingActions(
                        view = view,
                        compactLanguage = compactChrome,
                        editing = editor != null,
                        onSelectLanguage = onSelectLanguage,
                        onEdit = onEdit,
                        onExport = onExport,
                    )
                } else {
                    transcriptDropdown()
                }
            },
        )
    }
    val paneSubHeader: @Composable (Boolean) -> Unit = { pageOrganized ->
        if (!pageOrganized) {
            Column(Modifier.fillMaxWidth().animateContentSize(InfinityMotion.contentSizeSpec())) {
                transcriptBanners()
                speakerTools()
                val stripSession = rememberLastNonNull(
                    current.takeIf { it.distinguishSpeakers && !view.active && view.state.speakerAnalysisId != it.id },
                    current.id,
                )
                AnimatedVisibility(
                    visible = current.distinguishSpeakers && !view.active && view.state.speakerAnalysisId != current.id,
                    enter = InfinityMotion.expandIn,
                    exit = InfinityMotion.shrinkOut,
                ) {
                    if (stripSession != null) {
                        Box(Modifier.padding(top = 8.dp)) {
                            RecordingSpeakerStrip(stripSession, onSpeakerSelect)
                        }
                    }
                }
            }
        }
    }
    Column(Modifier.fillMaxSize()) {
        if (pinHeader) {
            Column(Modifier.padding(horizontal = edge)) {
                WorkspaceRecorder(
                    view = view,
                    wide = false,
                    paragraphs = paragraphs,
                    onPlay = onTogglePlayback,
                    onPlaybackSpeedChange = onPlaybackSpeedChange,
                    onResumeCapture = onResumeCapture,
                    onSwitchInputDevice = onSwitchInputDevice,
                    onSeek = onSeek,
                    onSeekCommit = handleSeekCommit,
                )
                paneTabs(organized)
            }
        }
        HorizontalPager(
            state = pagerState,
            key = { narrowTabs[it] },
            userScrollEnabled = editor == null,
            verticalAlignment = Alignment.Top,
            modifier = Modifier.weight(1f).fillMaxWidth(),
        ) { pageIndex ->
            val pageOrganized = narrowTabs[pageIndex]
            val leading: (@Composable () -> Unit)? = if (pinHeader) null else {
                {
                    Column {
                        WorkspaceRecorder(
                            view = view,
                            wide = false,
                            paragraphs = paragraphs,
                            onPlay = onTogglePlayback,
                            onPlaybackSpeedChange = onPlaybackSpeedChange,
                            onResumeCapture = onResumeCapture,
                            onSwitchInputDevice = onSwitchInputDevice,
                            onSeek = onSeek,
                            onSeekCommit = handleSeekCommit,
                        )
                        paneTabs(pageOrganized)
                        paneSubHeader(pageOrganized)
                    }
                }
            }
            Column(Modifier.fillMaxSize()) {
                if (pinHeader) {
                    Column(Modifier.padding(horizontal = edge)) {
                        paneSubHeader(pageOrganized)
                    }
                }
                val pane = Modifier.weight(1f).fillMaxWidth()
                if (pageOrganized) {
                    RecordingOrganizedList(
                        view, leading, pinHeader, padding, onMode, pane, onOrganize,
                        onRetryOrganize, onCancelOrganize, onConsent, onSwitchToLocal, onPlay, editor,
                    )
                } else {
                    RecordingTranscriptList(
                        view = view,
                        paragraphs = paragraphs,
                        leading = leading,
                        fill = pinHeader,
                        contentPadding = padding,
                        onPlay = onPlay,
                        seekJumpSeq = seekJumpSeq,
                        seekJumpMs = seekJumpMs,
                        modifier = pane,
                        onSpeakerSelect = onSpeakerSelect,
                    )
                }
            }
        }
    }
}

@Composable
private fun RecordingWideBody(
    view: RecordingView,
    onMode: () -> Unit,
    onEdit: () -> Unit,
    onConsent: () -> Unit,
    transcriptDropdown: @Composable () -> Unit,
    transcriptBanners: @Composable () -> Unit,
    onPlay: (Long) -> Unit,
    onTogglePlayback: () -> Unit,
    onPlaybackSpeedChange: (Float) -> Unit,
    onResumeCapture: () -> Unit,
    onSwitchInputDevice: () -> Unit,
    onSeek: (Float) -> Unit,
    onSeekFinished: () -> Unit,
    onOrganize: () -> Unit,
    onRetryOrganize: () -> Unit,
    onCancelOrganize: () -> Unit,
    onSwitchToLocal: () -> Unit,
    onSelectLanguage: (RecordingLanguage) -> Unit,
    onExport: (() -> Unit)?,
    editor: RecordingInlineEditor?,
    speakerTools: @Composable () -> Unit,
    onSpeakerSelect: (RecordingSpeakerSelection) -> Unit,
) {
    val current = requireNotNull(view.current)
    val paragraphs = remember(current.segments, current.distinguishSpeakers) {
        groupRecordingTranscriptParagraphs(current.segments, current.distinguishSpeakers)
    }
    var seekJumpSeq by remember(current.id) { mutableIntStateOf(0) }
    var seekJumpMs by remember(current.id) { mutableLongStateOf(0L) }
    val handleSeekCommit: (Long) -> Unit = { targetMs ->
        onSeek(targetMs.toFloat())
        onSeekFinished()
        seekJumpMs = targetMs
        seekJumpSeq++
    }
    val padding = PaddingValues(top = 12.dp, bottom = 16.dp)
    val stripSession = rememberLastNonNull(
        current.takeIf { it.distinguishSpeakers && !view.active && view.state.speakerAnalysisId != it.id },
        current.id,
    )
    Column(Modifier.fillMaxSize().padding(horizontal = 20.dp)) {
        WorkspaceRecorder(
            view = view,
            wide = true,
            paragraphs = paragraphs,
            onPlay = onTogglePlayback,
            onPlaybackSpeedChange = onPlaybackSpeedChange,
            onResumeCapture = onResumeCapture,
            onSwitchInputDevice = onSwitchInputDevice,
            onSeek = onSeek,
            onSeekCommit = handleSeekCommit,
        )
        Spacer(Modifier.height(10.dp))
        Row(Modifier.weight(1f).fillMaxWidth()) {
            Column(Modifier.weight(1f).fillMaxHeight().padding(end = 16.dp)) {
                RecordingPaneHeader(stringResource(Res.string.recording_raw)) {
                    transcriptDropdown()
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                transcriptBanners()
                speakerTools()
                AnimatedVisibility(
                    visible = current.distinguishSpeakers && !view.active && view.state.speakerAnalysisId != current.id,
                    enter = InfinityMotion.expandIn,
                    exit = InfinityMotion.shrinkOut,
                ) {
                    if (stripSession != null) {
                        Box(Modifier.padding(top = 10.dp)) {
                            RecordingSpeakerStrip(stripSession, onSpeakerSelect)
                        }
                    }
                }
                RecordingTranscriptList(
                    view = view,
                    paragraphs = paragraphs,
                    leading = null,
                    fill = true,
                    contentPadding = padding,
                    onPlay = onPlay,
                    seekJumpSeq = seekJumpSeq,
                    seekJumpMs = seekJumpMs,
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    onSpeakerSelect = onSpeakerSelect,
                )
            }
            VerticalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
            Column(Modifier.weight(1f).fillMaxHeight().padding(start = 16.dp)) {
                RecordingPaneHeader(stringResource(Res.string.recording_organized)) {
                    OrganizedPaneTrailingActions(
                        view = view,
                        compactLanguage = false,
                        editing = editor != null,
                        onSelectLanguage = onSelectLanguage,
                        onEdit = onEdit,
                        onExport = onExport,
                    )
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                RecordingOrganizedList(
                    view, null, true, padding, onMode, Modifier.weight(1f).fillMaxWidth(),
                    onOrganize, onRetryOrganize, onCancelOrganize, onConsent, onSwitchToLocal, onPlay, editor,
                )
            }
        }
    }
}

@Composable
internal fun WorkspaceRecorder(
    view: RecordingView,
    wide: Boolean,
    paragraphs: List<RecordingTranscriptParagraph>,
    onPlay: () -> Unit,
    onPlaybackSpeedChange: (Float) -> Unit,
    onResumeCapture: () -> Unit,
    onSwitchInputDevice: () -> Unit,
    onSeek: (Float) -> Unit,
    onSeekCommit: (Long) -> Unit,
) {
    val current = requireNotNull(view.current)
    val scheme = MaterialTheme.colorScheme
    val domain = MaterialTheme.infinityDomainColors
    val haptics = LocalInfinityHaptics.current
    val animationsEnabled = rememberAnimationsEnabled()
    val isDesktop = LocalPlatformCapabilities.current.isDesktop
    val elapsed = if (view.active) view.state.durationMs else if (view.playing || view.positionMs > 0) view.positionMs.toLong() else current.durationMs
    val speakerSpans = remember(current.segments, current.durationMs, current.distinguishSpeakers) {
        buildRecordingWaveformSpeakerSpans(current.segments, current.durationMs, current.distinguishSpeakers)
    }
    var draggingMs by remember(current.id) { mutableStateOf<Long?>(null) }
    var hoveringMs by remember(current.id) { mutableStateOf<Long?>(null) }
    var cardWidthPx by remember { mutableIntStateOf(0) }
    var waveLeftInCardPx by remember { mutableIntStateOf(0) }
    var waveWidthPx by remember { mutableIntStateOf(0) }
    val activeScrubMs = if (view.active) null else (draggingMs ?: hoveringMs)
    val activeScrubPreview = remember(
        activeScrubMs,
        current.segments,
        paragraphs,
        current.durationMs,
        current.distinguishSpeakers,
    ) {
        activeScrubMs?.let { ms ->
            resolveRecordingWaveformScrubPreview(
                segments = current.segments,
                paragraphs = paragraphs,
                durationMs = current.durationMs,
                positionMs = ms,
                distinguishSpeakers = current.distinguishSpeakers,
            )
        }
    }

    val interruptionReason: CapturePauseReason? = if (view.active && !view.state.opening) {
        when (val cs = view.captureState) {
            is RecordingCaptureState.Paused -> cs.reason.takeUnless { it == CapturePauseReason.USER_REQUEST }
            is RecordingCaptureState.Pausing -> cs.reason.takeUnless { it == CapturePauseReason.USER_REQUEST }
            is RecordingCaptureState.Failed -> cs.pauseReason ?: CapturePauseReason.CAPTURE_FAILURE
            else -> null
        }
    } else {
        null
    }
    val isInterruptionRecovery = view.active && interruptionReason != null && (
        view.paused || view.captureState is RecordingCaptureState.Paused || view.captureState is RecordingCaptureState.Failed
    )
    val isDeviceDisconnect = interruptionReason == CapturePauseReason.INPUT_DEVICE_DISCONNECTED ||
        interruptionReason == CapturePauseReason.INPUT_ROUTE_CHANGED
    val showSwitchDevice = isDeviceDisconnect ||
        (interruptionReason == CapturePauseReason.CAPTURE_FAILURE && view.canSwitchInputDevice)
    val activeDeviceLabel = (view.captureState as? RecordingCaptureState.Recording)
        ?.inputDeviceLabel
        ?.takeIf(String::isNotBlank)

    val cardColor by animateColorAsState(
        targetValue = if (isInterruptionRecovery) lerp(scheme.surfaceContainer, domain.warning, 0.08f) else scheme.surfaceContainer,
        animationSpec = if (animationsEnabled) tween(InfinityMotion.DurationShort) else snap(),
        label = "recording_card_bg",
    )
    val cardBorderColor by animateColorAsState(
        targetValue = if (isInterruptionRecovery) domain.warning.copy(alpha = 0.45f) else scheme.outlineVariant,
        animationSpec = if (animationsEnabled) tween(InfinityMotion.DurationShort) else snap(),
        label = "recording_card_border",
    )

    Box(Modifier.fillMaxWidth()) {
        Surface(
            shape = RoundedCornerShape(19.dp),
            color = cardColor,
            border = BorderStroke(0.75.dp, cardBorderColor),
            modifier = Modifier
                .fillMaxWidth()
                .onSizeChanged { cardWidthPx = it.width },
        ) {
        if (view.active) {
            val statusRes: StringResource = when {
                view.state.opening -> Res.string.recording_ui_opening
                isInterruptionRecovery -> when (interruptionReason) {
                    CapturePauseReason.INPUT_DEVICE_DISCONNECTED -> Res.string.recording_capture_paused_bt
                    CapturePauseReason.INPUT_ROUTE_CHANGED -> Res.string.recording_capture_paused_route
                    CapturePauseReason.STORAGE_FULL -> Res.string.recording_capture_paused_storage
                    CapturePauseReason.CAPTURE_FAILURE -> Res.string.recording_capture_paused_error
                    else -> Res.string.recording_capture_paused_system
                }
                view.paused -> Res.string.recording_paused
                else -> Res.string.recording_running
            }
            val recoveryHintRes: StringResource = when (interruptionReason) {
                CapturePauseReason.INPUT_DEVICE_DISCONNECTED,
                CapturePauseReason.INPUT_ROUTE_CHANGED,
                -> Res.string.recording_capture_paused_bt_hint
                CapturePauseReason.STORAGE_FULL -> Res.string.recording_capture_paused_storage_hint
                else -> Res.string.recording_capture_paused_system_hint
            }
            val statusRow: @Composable (Boolean) -> Unit = { alignEnd ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp, if (alignEnd) Alignment.End else Alignment.Start),
                ) {
                    when {
                        isInterruptionRecovery -> Icon(
                            imageVector = if (isDeviceDisconnect) Icons.Rounded.BluetoothDisabled else Icons.Rounded.WarningAmber,
                            contentDescription = null,
                            tint = domain.warning,
                            modifier = Modifier.size(14.dp),
                        )
                        !view.paused && !view.state.opening -> RecordingDot()
                        else -> Box(
                            Modifier
                                .size(InfinitySpacing.Small)
                                .background(scheme.onSurfaceVariant.copy(alpha = 0.55f), CircleShape),
                        )
                    }
                    Text(
                        text = stringResource(statusRes),
                        style = InfinityTypography.labelSmall,
                        fontWeight = if (isInterruptionRecovery) FontWeight.SemiBold else FontWeight.Medium,
                        color = if (isInterruptionRecovery) domain.warning else scheme.onSurfaceVariant,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (!isInterruptionRecovery && !view.paused && !view.state.opening && activeDeviceLabel != null) {
                        Text(
                            text = InfinityMetaSeparator,
                            style = InfinityTypography.labelSmall,
                            color = scheme.onSurfaceVariant,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Clip,
                        )
                        Text(
                            text = activeDeviceLabel,
                            style = InfinityTypography.labelSmall,
                            color = scheme.onSurfaceVariant,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
            val slotContent: @Composable () -> Unit = {
                // 固定高度原位交叉淡入槽：正常波形与中断恢复操作零高度跳变（ΔH = 0dp）。
                AnimatedContent(
                    targetState = Triple(isInterruptionRecovery, showSwitchDevice, recoveryHintRes),
                    transitionSpec = {
                        if (animationsEnabled) {
                            fadeIn(tween(InfinityMotion.DurationShort)) togetherWith fadeOut(tween(InfinityMotion.DurationShort))
                        } else {
                            EnterTransition.None togetherWith ExitTransition.None
                        }
                    },
                    label = "recording_live_slot",
                ) { (recovering, canSwitch, hintRes) ->
                    if (!recovering) {
                        key(current.id) {
                            RecordingWaveform(
                                view.waveform,
                                live = !view.paused && !view.state.opening,
                                paused = view.paused,
                                modifier = Modifier.fillMaxWidth().height(32.dp),
                            )
                        }
                    } else if (!wide && canSwitch) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            InfinityButton(
                                text = stringResource(Res.string.recording_capture_switch_device),
                                onClick = onSwitchInputDevice,
                                variant = InfinityButtonVariant.Surface,
                                size = InfinityButtonSize.Compact,
                                icon = Icons.Rounded.HeadsetMic,
                                modifier = Modifier.weight(1f),
                            )
                            InfinityButton(
                                text = stringResource(Res.string.recording_capture_resume_now),
                                onClick = {
                                    haptics.perform(InfinityHapticEvent.PRIMARY_ACTION)
                                    onResumeCapture()
                                },
                                variant = InfinityButtonVariant.Primary,
                                size = InfinityButtonSize.Compact,
                                icon = Icons.Rounded.Mic,
                                modifier = Modifier.weight(1f),
                            )
                        }
                    } else {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                text = stringResource(hintRes),
                                style = InfinityTypography.bodySmall,
                                color = scheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            if (canSwitch) {
                                InfinityButton(
                                    text = stringResource(Res.string.recording_capture_switch_device),
                                    onClick = onSwitchInputDevice,
                                    variant = InfinityButtonVariant.Surface,
                                    size = InfinityButtonSize.Compact,
                                    icon = Icons.Rounded.HeadsetMic,
                                )
                            }
                            InfinityButton(
                                text = stringResource(Res.string.recording_capture_resume_now),
                                onClick = {
                                    haptics.perform(InfinityHapticEvent.PRIMARY_ACTION)
                                    onResumeCapture()
                                },
                                variant = InfinityButtonVariant.Primary,
                                size = InfinityButtonSize.Compact,
                                icon = Icons.Rounded.Mic,
                            )
                        }
                    }
                }
            }

            if (wide) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp)
                        .height(52.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Column(
                        modifier = Modifier.widthIn(min = 168.dp, max = 236.dp),
                        verticalArrangement = Arrangement.spacedBy(3.dp),
                    ) {
                        Text(
                            text = recordingTimestamp(elapsed),
                            style = InfinityTypography.headlineSmall.copy(fontFamily = InfinityMonospace, fontFeatureSettings = "tnum"),
                            maxLines = 1,
                            softWrap = false,
                        )
                        statusRow(false)
                    }
                    VerticalDivider(
                        modifier = Modifier.height(34.dp),
                        color = scheme.outlineVariant.copy(alpha = 0.6f),
                    )
                    Box(
                        modifier = Modifier.weight(1f).height(48.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        slotContent()
                    }
                }
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().heightIn(min = 26.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text(
                            text = recordingTimestamp(elapsed),
                            style = InfinityTypography.titleLarge.copy(
                                fontFamily = InfinityMonospace,
                                fontFeatureSettings = "tnum",
                                fontWeight = FontWeight.SemiBold,
                            ),
                            maxLines = 1,
                            softWrap = false,
                        )
                        Box(
                            modifier = Modifier.weight(1f),
                            contentAlignment = Alignment.CenterEnd,
                        ) {
                            statusRow(true)
                        }
                    }
                    Box(
                        modifier = Modifier.fillMaxWidth().height(48.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        slotContent()
                    }
                }
            }
        } else {
            val audioSyncState = view.state.audioSyncStates[current.id]
            val isAudioSyncing = audioSyncState == RecordingAudioSyncState.SYNCING
            val isAudioTextOnly = audioSyncState == RecordingAudioSyncState.TEXT_ONLY
            val canPlay = current.audioBytes > 0 && !current.captureRollbackPending && !isAudioSyncing && !isAudioTextOnly
            val hasMultiSpeakers = speakerSpans.isNotEmpty()
            val speakerTints = (0 until 6).map { recordingSpeakerTint(it) }
            val currentPosition = view.positionMs.coerceIn(0f, current.durationMs.toFloat())
            val duration = current.durationMs.coerceAtLeast(1).toFloat()
            val displayElapsed = activeScrubMs ?: elapsed
            val activePosition = activeScrubMs?.toFloat() ?: currentPosition
            val activeFraction = (activePosition / duration).coerceIn(0f, 1f)
            val seekLabel = stringResource(Res.string.recording_ui_position)
            val elapsedColor = scheme.primary
            val pendingColor = scheme.outline
            val latestPosition by rememberUpdatedState(currentPosition)
            val latestOnSeek by rememberUpdatedState(onSeek)
            val latestOnSeekCommit by rememberUpdatedState(onSeekCommit)
            val latestParagraphs by rememberUpdatedState(paragraphs)
            val latestSegments by rememberUpdatedState(current.segments)
            val latestDistinguishSpeakers by rememberUpdatedState(current.distinguishSpeakers)
            val latestDurationMs by rememberUpdatedState(current.durationMs)

            Row(
                Modifier
                    .padding(horizontal = if (wide) 14.dp else 12.dp, vertical = 10.dp)
                    .heightIn(min = 52.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(if (wide) 12.dp else 8.dp),
            ) {
                when {
                    isAudioSyncing -> {
                        val syncingLabel = stringResource(Res.string.recording_audio_syncing)
                        Surface(
                            shape = CircleShape,
                            color = scheme.surfaceContainerHighest.copy(alpha = 0.95f),
                            modifier = Modifier
                                .size(40.dp)
                                .semantics { contentDescription = syncingLabel },
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                InfinityCircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp,
                                    color = scheme.primary,
                                    trackColor = scheme.primary.copy(alpha = 0.22f),
                                )
                            }
                        }
                    }
                    isAudioTextOnly -> InfinityIconButton(
                        icon = Icons.Rounded.CloudOff,
                        contentDescription = stringResource(Res.string.recording_audio_text_only),
                        onClick = {},
                        variant = InfinityIconButtonVariant.Surface,
                        enabled = false,
                    )
                    else -> InfinityIconButton(
                        icon = if (view.playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = stringResource(if (view.playing) Res.string.recording_pause else Res.string.recording_play),
                        onClick = {
                            haptics.perform(if (view.playing) InfinityHapticEvent.TOGGLE_OFF else InfinityHapticEvent.TOGGLE_ON)
                            onPlay()
                        },
                        variant = InfinityIconButtonVariant.Surface,
                        enabled = canPlay,
                    )
                }
                Column(
                    modifier = Modifier.widthIn(min = if (wide) 73.dp else 54.dp),
                    verticalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    Text(
                        recordingTimestamp(displayElapsed),
                        style = (if (wide) InfinityTypography.headlineSmall else InfinityTypography.titleLarge).copy(
                            fontFamily = InfinityMonospace,
                            fontFeatureSettings = "tnum",
                            fontWeight = FontWeight.SemiBold,
                        ),
                        color = if (activeScrubMs != null) scheme.primary else scheme.onSurface,
                        maxLines = 1,
                        softWrap = false,
                    )
                    val status: StringResource = when {
                        activeScrubMs != null -> Res.string.recording_waveform_scrub_status
                        isAudioSyncing -> Res.string.recording_audio_syncing
                        isAudioTextOnly -> Res.string.recording_audio_text_only
                        view.playing -> Res.string.recording_playing_source
                        current.phase == RecordingPhase.Interrupted -> Res.string.recording_ui_interrupted
                        else -> Res.string.recording_original_audio
                    }
                    Text(
                        stringResource(status),
                        style = InfinityTypography.labelSmall,
                        color = when {
                            activeScrubMs != null -> scheme.primary.copy(alpha = 0.85f)
                            isAudioSyncing -> scheme.primary
                            else -> scheme.onSurfaceVariant
                        },
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Box(
                    Modifier
                        .weight(1f)
                        .widthIn(min = 64.dp)
                        .height(48.dp)
                        .onGloballyPositioned { coords ->
                            waveLeftInCardPx = coords.positionInParent().x.roundToInt()
                            waveWidthPx = coords.size.width
                        }
                        .infinityPointerHand(canPlay)
                        .semantics {
                            contentDescription = seekLabel
                            if (canPlay && current.durationMs > 0L) {
                                setProgress { targetFraction ->
                                    val ms = (targetFraction.coerceIn(0f, 1f) * current.durationMs).toLong()
                                    latestOnSeekCommit(ms)
                                    true
                                }
                            }
                        }
                        .pointerInput(current.id, canPlay, current.durationMs) {
                            if (!canPlay || current.durationMs <= 0L) return@pointerInput
                            awaitEachGesture {
                                val down = awaitFirstDown(requireUnconsumed = false)
                                val preDragPosition = latestPosition
                                fun xToMs(x: Float): Long {
                                    val width = size.width.coerceAtLeast(1).toFloat()
                                    return ((x / width).coerceIn(0f, 1f) * latestDurationMs).toLong()
                                }
                                var currentMs = xToMs(down.position.x)
                                var lastParagraphIdx = resolveRecordingWaveformScrubPreview(
                                    latestSegments,
                                    latestParagraphs,
                                    latestDurationMs,
                                    currentMs,
                                    latestDistinguishSpeakers,
                                ).paragraphIndex
                                draggingMs = currentMs
                                latestOnSeek(currentMs.toFloat())
                                haptics.perform(InfinityHapticEvent.SELECTION)
                                down.consume()
                                var committed = false
                                var cancelled = false
                                while (true) {
                                    val event = awaitPointerEvent()
                                    val change = event.changes.firstOrNull { it.id == down.id }
                                        ?: event.changes.firstOrNull()
                                    if (change == null) {
                                        cancelled = true
                                        break
                                    }
                                    if (!change.pressed) {
                                        currentMs = xToMs(change.position.x)
                                        change.consume()
                                        committed = true
                                        break
                                    }
                                    if (change.isConsumed) {
                                        cancelled = true
                                        break
                                    }
                                    val nextMs = xToMs(change.position.x)
                                    if (nextMs != currentMs) {
                                        currentMs = nextMs
                                        draggingMs = currentMs
                                        latestOnSeek(currentMs.toFloat())
                                        val nextIdx = resolveRecordingWaveformScrubPreview(
                                            latestSegments,
                                            latestParagraphs,
                                            latestDurationMs,
                                            currentMs,
                                            latestDistinguishSpeakers,
                                        ).paragraphIndex
                                        if (nextIdx != lastParagraphIdx && nextIdx >= 0) {
                                            lastParagraphIdx = nextIdx
                                            haptics.perform(InfinityHapticEvent.SELECTION)
                                        }
                                    }
                                    change.consume()
                                }
                                draggingMs = null
                                if (committed) {
                                    latestOnSeekCommit(currentMs)
                                } else if (cancelled) {
                                    latestOnSeek(preDragPosition)
                                }
                            }
                        }
                        .then(
                            if (isDesktop && canPlay && current.durationMs > 0L) {
                                Modifier.pointerInput(current.id, current.durationMs) {
                                    awaitPointerEventScope {
                                        while (true) {
                                            val event = awaitPointerEvent(PointerEventPass.Main)
                                            when (event.type) {
                                                PointerEventType.Enter, PointerEventType.Move -> {
                                                    if (draggingMs == null) {
                                                        val pos = event.changes.firstOrNull()?.position
                                                        if (pos != null) {
                                                            val width = size.width.coerceAtLeast(1).toFloat()
                                                            hoveringMs = ((pos.x / width).coerceIn(0f, 1f) * latestDurationMs).toLong()
                                                        }
                                                    }
                                                }
                                                PointerEventType.Exit -> hoveringMs = null
                                            }
                                        }
                                    }
                                }
                            } else Modifier,
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Canvas(Modifier.fillMaxWidth().height(if (hasMultiSpeakers) 38.dp else 32.dp)) {
                        val ribbonHeight = if (hasMultiSpeakers) 2.5.dp.toPx() else 0f
                        val ribbonGap = if (hasMultiSpeakers) 4.dp.toPx() else 0f
                        val waveHeight = size.height - ribbonHeight - ribbonGap
                        val waveCenterY = waveHeight / 2f
                        val columns = (size.width / 5.dp.toPx()).toInt().coerceIn(1, 96)
                        val step = size.width / columns
                        val strokeW = 2.dp.toPx()
                        val showProgressContrast = view.playing || activeScrubMs != null || activeFraction > 0.001f
                        repeat(columns) { index ->
                            val x = (index + 0.5f) * step
                            val progress = index.toFloat() / columns
                            val level = view.playbackEnvelope.getOrNull((progress * view.playbackEnvelope.size).toInt()) ?: 0f
                            val half = 1.dp.toPx() + level * waveHeight * 0.43f
                            val played = progress <= activeFraction
                            val barColor = if (isAudioTextOnly) {
                                scheme.onSurfaceVariant.copy(alpha = 0.32f)
                            } else if (hasMultiSpeakers) {
                                val sp = speakerSpans.firstOrNull { progress >= it.startFraction && progress <= it.endFraction }
                                if (sp != null) {
                                    val tint = speakerTints[Math.floorMod(sp.speakerId, speakerTints.size)]
                                    when {
                                        isAudioSyncing -> tint.copy(alpha = 0.58f)
                                        !showProgressContrast -> tint.copy(alpha = 0.82f)
                                        played -> tint
                                        else -> tint.copy(alpha = 0.36f)
                                    }
                                } else {
                                    if (showProgressContrast && played) elapsedColor.copy(alpha = 0.55f) else pendingColor.copy(alpha = 0.55f)
                                }
                            } else {
                                when {
                                    isAudioSyncing -> pendingColor.copy(alpha = 0.6f)
                                    played -> elapsedColor
                                    else -> pendingColor
                                }
                            }
                            drawLine(
                                barColor,
                                Offset(x, waveCenterY - half),
                                Offset(x, waveCenterY + half),
                                strokeW,
                                StrokeCap.Round,
                            )
                        }
                        if (hasMultiSpeakers) {
                            val ribbonY = waveHeight + ribbonGap
                            val gapPx = 1.5.dp.toPx()
                            val corner = CornerRadius(ribbonHeight / 2f, ribbonHeight / 2f)
                            speakerSpans.forEach { span ->
                                val left = (span.startFraction * size.width + gapPx * 0.5f).coerceIn(0f, size.width)
                                val right = (span.endFraction * size.width - gapPx * 0.5f).coerceIn(left, size.width)
                                if (right - left >= 2f) {
                                    val tint = speakerTints[Math.floorMod(span.speakerId, speakerTints.size)]
                                    val activeSpan = span.startFraction <= activeFraction
                                    drawRoundRect(
                                        color = when {
                                            !showProgressContrast -> tint.copy(alpha = 0.85f)
                                            activeSpan -> tint
                                            else -> tint.copy(alpha = 0.42f)
                                        },
                                        topLeft = Offset(left, ribbonY),
                                        size = Size(right - left, ribbonHeight),
                                        cornerRadius = corner,
                                    )
                                }
                            }
                        }
                        if (activeScrubMs != null || view.playing) {
                            val headX = (activeFraction * size.width).coerceIn(2.dp.toPx(), size.width - 2.dp.toPx())
                            val headSpeakerId = activeScrubPreview?.speakerId
                            val headColor = if (headSpeakerId != null && hasMultiSpeakers) {
                                speakerTints[Math.floorMod(headSpeakerId, speakerTints.size)]
                            } else {
                                elapsedColor
                            }
                            drawLine(
                                color = headColor,
                                start = Offset(headX, 1.dp.toPx()),
                                end = Offset(headX, waveHeight - 1.dp.toPx()),
                                strokeWidth = 2.dp.toPx(),
                                cap = StrokeCap.Round,
                            )
                            if (activeScrubMs != null) {
                                drawCircle(
                                    color = headColor,
                                    radius = 3.5.dp.toPx(),
                                    center = Offset(headX, 2.dp.toPx()),
                                )
                            }
                        }
                    }
                }
                RecordingPlaybackSpeedButton(
                    speed = view.playbackSpeed,
                    enabled = canPlay,
                    onCycle = {
                        haptics.perform(InfinityHapticEvent.SELECTION)
                        onPlaybackSpeedChange(nextRecordingPlaybackSpeed(view.playbackSpeed))
                    },
                )
            }
        }
    }
    if (activeScrubPreview != null && !view.active) {
        val speakerName = activeScrubPreview.speakerId?.let { id ->
            val defaultSpeaker = stringResource(Res.string.recording_speaker_default, id + 1)
            current.speakers.firstOrNull { it.id == id }?.name?.takeIf(String::isNotBlank) ?: defaultSpeaker
        }
        RecordingWaveformScrubPopup(
            preview = activeScrubPreview,
            totalDurationMs = current.durationMs,
            speakerName = speakerName,
            isDragging = draggingMs != null,
            wide = wide,
            cardWidthPx = cardWidthPx,
            waveLeftInCardPx = waveLeftInCardPx,
            waveWidthPx = waveWidthPx,
        )
    }
    }
}

/**
 * 波形交互式逐字稿悬浮预览浮层：
 * 使用非聚焦 `Popup` 渲染在波形卡片正下方（ΔH = 0dp，绝不挤压正文与页签高度，且不中断拖动与鼠标事件），
 * 窄屏贴合卡片等宽，桌面宽屏按游标位置水平追踪并限宽 340dp。
 */
@Composable
private fun RecordingWaveformScrubPopup(
    preview: RecordingWaveformScrubPreview,
    totalDurationMs: Long,
    speakerName: String?,
    isDragging: Boolean,
    wide: Boolean,
    cardWidthPx: Int,
    waveLeftInCardPx: Int,
    waveWidthPx: Int,
) {
    val density = LocalDensity.current
    val scheme = MaterialTheme.colorScheme
    val dark = scheme.background.red + scheme.background.green + scheme.background.blue < 1.5f
    val obsidian = dark && scheme.background.red < 0.02f && scheme.background.green < 0.02f && scheme.background.blue < 0.02f
    val shape = RoundedCornerShape(14.dp)
    val latestFraction by rememberUpdatedState(preview.fraction)
    val latestWaveLeft by rememberUpdatedState(waveLeftInCardPx)
    val latestWaveWidth by rememberUpdatedState(waveWidthPx)

    val positionProvider = remember(density, wide) {
        object : PopupPositionProvider {
            override fun calculatePosition(
                anchorBounds: IntRect,
                windowSize: IntSize,
                layoutDirection: LayoutDirection,
                popupContentSize: IntSize,
            ): IntOffset {
                val halo = InfinityPopupHaloPx.from(density)
                val gapPx = with(density) { 8.dp.roundToPx() }
                val visibleWidth = (popupContentSize.width - halo.horizontal).coerceAtLeast(1)
                val visibleHeight = (popupContentSize.height - halo.vertical).coerceAtLeast(1)
                val visibleLeft = if (!wide) {
                    anchorBounds.left
                } else {
                    val span = latestWaveWidth.coerceAtLeast(1)
                    val centerX = anchorBounds.left + latestWaveLeft + (span * latestFraction).roundToInt()
                    val minLeft = anchorBounds.left
                    val maxLeft = (anchorBounds.right - visibleWidth).coerceAtLeast(minLeft)
                    (centerX - visibleWidth / 2).coerceIn(minLeft, maxLeft)
                }
                val belowTop = anchorBounds.bottom + gapPx
                val visibleTop = if (belowTop + visibleHeight <= windowSize.height - gapPx) {
                    belowTop
                } else {
                    (anchorBounds.top - gapPx - visibleHeight).coerceAtLeast(gapPx)
                }
                return IntOffset(visibleLeft - halo.start, visibleTop - halo.top)
            }
        }
    }

    val cardWidthDp = with(density) {
        val measured = cardWidthPx.toDp()
        if (wide) minOf(340.dp, measured.takeIf { it > 0.dp } ?: 340.dp)
        else measured.takeIf { it > 0.dp } ?: 340.dp
    }
    val speakerTint = preview.speakerId?.let { recordingSpeakerTint(it) }
    val actionHint = stringResource(
        if (isDragging) Res.string.recording_waveform_scrub_release else Res.string.recording_waveform_scrub_click,
    )
    val pauseGapPrefix = stringResource(Res.string.recording_waveform_scrub_pause_gap)

    Popup(
        popupPositionProvider = positionProvider,
        properties = PopupProperties(
            focusable = false,
            dismissOnBackPress = false,
            dismissOnClickOutside = false,
            clippingEnabled = false,
        ),
    ) {
        Box(Modifier.padding(InfinityPopupHaloPadding)) {
            Surface(
                shape = shape,
                color = scheme.surfaceContainerHigh,
                border = BorderStroke(1.dp, scheme.outlineVariant),
                modifier = Modifier
                    .width(cardWidthDp)
                    .infinityPopupDropShadow(shape = shape, dark = dark, obsidian = obsidian),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Text(
                                    text = recordingTimestamp(preview.positionMs),
                                    style = InfinityTypography.labelMedium.copy(
                                        fontFamily = InfinityMonospace,
                                        fontFeatureSettings = "tnum",
                                        fontWeight = FontWeight.SemiBold,
                                    ),
                                    color = speakerTint ?: scheme.primary,
                                    maxLines = 1,
                                    softWrap = false,
                                )
                                Text(
                                    text = "/ ${recordingTimestamp(totalDurationMs)}",
                                    style = InfinityTypography.labelSmall.copy(
                                        fontFamily = InfinityMonospace,
                                        fontFeatureSettings = "tnum",
                                    ),
                                    color = scheme.onSurfaceVariant,
                                    maxLines = 1,
                                    softWrap = false,
                                )
                            }
                            if (speakerName != null && speakerTint != null) {
                                Surface(
                                    shape = CircleShape,
                                    color = speakerTint.copy(alpha = 0.16f),
                                    modifier = Modifier.weight(1f, fill = false),
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                                    ) {
                                        Box(Modifier.size(6.dp).background(speakerTint, CircleShape))
                                        Text(
                                            text = speakerName,
                                            style = InfinityTypography.labelSmall.copy(fontWeight = FontWeight.Medium),
                                            color = scheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                            }
                        }
                        Text(
                            text = actionHint,
                            style = InfinityTypography.labelSmall,
                            color = scheme.onSurfaceVariant,
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                    if (preview.text.isNotBlank()) {
                        val snippet = remember(preview.text, preview.isPauseGap, pauseGapPrefix, scheme.onSurfaceVariant) {
                            if (!preview.isPauseGap) {
                                buildAnnotatedString { append(preview.text) }
                            } else {
                                buildAnnotatedString {
                                    pushStyle(SpanStyle(color = scheme.onSurfaceVariant))
                                    append(pauseGapPrefix)
                                    append(" · ")
                                    pop()
                                    append(preview.text)
                                }
                            }
                        }
                        Text(
                            text = snippet,
                            style = InfinityTypography.bodyMedium.copy(lineHeight = 20.sp),
                            color = scheme.onSurface,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}

internal fun nextRecordingPlaybackSpeed(current: Float): Float {
    val presets = RECORDING_PLAYBACK_SPEED_PRESETS
    val currentIndex = presets.indices.minByOrNull { abs(presets[it] - current) } ?: 1
    return presets[(currentIndex + 1) % presets.size]
}

internal fun formatRecordingPlaybackSpeed(speed: Float): String {
    val normalized = normalizeRecordingPlaybackSpeed(speed)
    val label = when {
        abs(normalized - 0.75f) < 0.01f -> "0.75"
        abs(normalized - 1.0f) < 0.01f -> "1"
        abs(normalized - 1.25f) < 0.01f -> "1.25"
        abs(normalized - 1.5f) < 0.01f -> "1.5"
        abs(normalized - 2.0f) < 0.01f -> "2"
        else -> String.format(Locale.US, "%.2f", normalized).trimEnd('0').trimEnd('.')
    }
    return "${label}×"
}

/** 回放栏精密微边扁平倍速胶囊按钮：非 1× 时以主题强调态提示，窄屏与大字号下固定单行不挤压波形。 */
@Composable
private fun RecordingPlaybackSpeedButton(
    speed: Float,
    enabled: Boolean,
    onCycle: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val label = formatRecordingPlaybackSpeed(speed)
    val isModified = abs(speed - 1.0f) > 0.01f
    val accessibilityLabel = stringResource(Res.string.recording_playback_speed_cd, label)
    val bgColor = when {
        !enabled -> scheme.surfaceContainerHigh.copy(alpha = 0.5f)
        isModified -> scheme.primary.copy(alpha = 0.14f)
        else -> scheme.surfaceContainerHigh
    }
    val borderColor = when {
        !enabled -> scheme.outlineVariant.copy(alpha = 0.5f)
        isModified -> scheme.primary.copy(alpha = 0.40f)
        else -> scheme.outlineVariant
    }
    val textColor = when {
        !enabled -> scheme.onSurface.copy(alpha = 0.38f)
        isModified -> scheme.primary
        else -> scheme.onSurface
    }
    Box(
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .widthIn(min = 48.dp)
            .height(36.dp)
            .clip(InfinityShapeTokens.Capsule)
            .background(bgColor)
            .border(1.dp, borderColor, InfinityShapeTokens.Capsule)
            .infinityPointerHand(enabled)
            .clickable(
                enabled = enabled,
                role = Role.Button,
                onClickLabel = accessibilityLabel,
                onClick = onCycle,
            )
            .semantics { contentDescription = accessibilityLabel }
            .padding(horizontal = 9.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = InfinityTypography.labelMedium.copy(
                fontFamily = InfinityMonospace,
                fontFeatureSettings = "tnum",
                fontWeight = FontWeight.SemiBold,
                fontSize = 12.5.sp,
            ),
            color = textColor,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Clip,
        )
    }
}

/** 录音中的红点；系统未关闭动画时缓慢明暗。 */
@Composable
private fun RecordingDot() {
    val color = MaterialTheme.colorScheme.error
    val pulse = if (rememberAnimationsEnabled() && !LocalInspectionMode.current) {
        rememberInfiniteTransition(label = "recordingDot").animateFloat(
            initialValue = 1f,
            targetValue = 0.35f,
            animationSpec = infiniteRepeatable(tween(700), RepeatMode.Reverse),
            label = "recordingDotAlpha",
        )
    } else null
    Box(Modifier.size(InfinitySpacing.Small).graphicsLayer { alpha = pulse?.value ?: 1f }.background(color, CircleShape))
}

private val WaveformPitch = 6.dp
private val WaveformBarWidth = 3.dp
private val WaveformMinBar = 4.dp
private val WaveformFade = 30.dp

/** 低于这个电平按静音画成圆点。 */
private const val WaveformSilence = 0.06f

/**
 * 波形只在绘制阶段读取音量和位移。暂停保持最后一帧，系统关闭动画时按采样间距更新。
 */
@Composable
private fun RecordingWaveform(
    waveform: StateFlow<RecordingWaveformSamples>,
    live: Boolean,
    paused: Boolean,
    modifier: Modifier = Modifier,
) {
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    val voiced = if (paused) muted else MaterialTheme.colorScheme.primary
    val smooth = rememberAnimationsEnabled() && !LocalInspectionMode.current
    val samples = waveform.collectAsStateWithLifecycle()
    val motion = remember(smooth) { RecordingWaveformMotion() }
    var animated by remember(smooth) { mutableStateOf<RecordingWaveformFrame?>(null) }
    LaunchedEffect(live, smooth) {
        try {
            while (live && smooth) {
                withFrameNanos { animated = motion.frame(samples.value, it) }
            }
        } finally {
            motion.pause()
        }
    }
    Canvas(modifier) {
        val frame = animated.takeIf { smooth } ?: RecordingWaveformFrame(samples.value.levels, 0f)
        val levels = frame.levels
        val pitch = WaveformPitch.toPx()
        val bar = WaveformBarWidth.toPx()
        val fade = WaveformFade.toPx()
        val minBar = WaveformMinBar.toPx()
        val offset = frame.offset * pitch
        val slots = ceil(size.width / pitch).toInt() + 2
        clipRect {
            repeat(slots) { slot ->
                val x = size.width - bar / 2 - slot * pitch + offset
                if (x < -bar) return@repeat
                val level = levels.getOrNull(levels.lastIndex - slot)?.coerceIn(0f, 1f) ?: 0f
                val alpha = ((x + bar / 2) / fade).coerceIn(0f, 1f)
                if (level < WaveformSilence) {
                    drawCircle(muted, radius = bar / 2, center = Offset(x, center.y), alpha = alpha * .29f)
                } else {
                    // 圆头端帽各伸出半个线宽，线段长度相应减去。
                    val half = ((minBar + level * (size.height - minBar) - bar) / 2).coerceAtLeast(0f)
                    drawLine(
                        voiced,
                        Offset(x, center.y - half),
                        Offset(x, center.y + half),
                        strokeWidth = bar,
                        cap = StrokeCap.Round,
                        alpha = alpha,
                    )
                }
            }
        }
    }
}

/** 待录音页的整理方式入口。 */
@Composable
private fun RecordingModeRow(route: RecordingRoute, onMode: () -> Unit) {
    BettboxListGroup {
        InfinitySettingsItem(
            title = stringResource(Res.string.recording_settings),
            subtitle = stringResource(recordingRouteLabel(route)),
            onClick = onMode,
            singleLineTitle = true,
            subtitleMaxLines = 1,
            showChevron = true,
        )
    }
}

/** 宽屏双栏的单栏页头（46dp 对称高度，左栏标题 + 右侧紧贴下拉/紧凑图标）。 */
@Composable
internal fun RecordingPaneHeader(title: String?, content: @Composable RowScope.() -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = PaneHeaderHeight),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(InfinitySpacing.Small),
    ) {
        if (title != null) {
            Text(
                title,
                style = InfinityTypography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
        } else {
            Spacer(Modifier.weight(1f))
        }
        content()
    }
}

private val PaneHeaderHeight = 48.dp

/** 录音页统一轻胶囊下拉触发器（遵循视觉宪法：2–7 项原地展开下拉选单配 `⌄` 箭头）。 */
@Composable
private fun RecordingDropdownPill(
    label: String,
    leadingIcon: ImageVector,
    active: Boolean,
    contentDescription: String,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    Surface(
        shape = CircleShape,
        color = if (active) scheme.primary.copy(alpha = 0.14f) else scheme.surfaceContainerHigh,
        border = BorderStroke(
            0.75.dp,
            if (active) scheme.primary.copy(alpha = 0.55f) else scheme.outlineVariant.copy(alpha = 0.65f),
        ),
        modifier = Modifier
            .clip(CircleShape)
            .semantics { this.contentDescription = contentDescription }
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick),
    ) {
        Row(
            modifier = Modifier.padding(start = 8.dp, end = 5.dp, top = 5.dp, bottom = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Icon(
                imageVector = leadingIcon,
                contentDescription = null,
                tint = if (active) scheme.primary else scheme.onSurfaceVariant,
                modifier = Modifier.size(14.dp),
            )
            Text(
                text = label,
                style = InfinityTypography.labelMedium.copy(fontWeight = FontWeight.Medium),
                color = if (active) scheme.primary else scheme.onSurface,
                maxLines = 1,
                softWrap = false,
            )
            Icon(
                imageVector = Icons.Rounded.ExpandMore,
                contentDescription = null,
                tint = if (active) scheme.primary else scheme.onSurfaceVariant,
                modifier = Modifier.size(15.dp),
            )
        }
    }
}

/** 逐字稿右侧「转写 ⌄」轻胶囊与紧贴 3 项下拉选单（重新识别 / 本次热词 / 导出逐字稿）。 */
@Composable
internal fun RecordingTranscriptDropdownControl(
    view: RecordingView,
    canRecognize: Boolean,
    onRecognize: () -> Unit,
    onOpenHotwords: () -> Unit,
    onExportRaw: (() -> Unit)?,
) {
    val current = view.current ?: return
    var expanded by remember(current.id) { mutableStateOf(false) }
    LaunchedEffect(view.active) {
        if (view.active) expanded = false
    }
    val alpha by animateFloatAsState(
        targetValue = if (!view.active) 1f else 0f,
        animationSpec = tween(InfinityMotion.DurationShort),
        label = "recording_transcript_menu_alpha",
    )
    if (view.active && alpha < 0.01f) return
    Box(modifier = Modifier.alpha(alpha)) {
        RecordingDropdownPill(
            label = stringResource(Res.string.recording_transcript_menu_short),
            leadingIcon = Icons.Rounded.GraphicEq,
            active = expanded,
            contentDescription = stringResource(Res.string.recording_transcript_actions),
            enabled = !view.active,
            onClick = { expanded = true },
        )
        InfinityDropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            alignToAnchorEnd = true,
        ) {
            InfinityMenuItem(
                leadingIcon = { Icon(Icons.Rounded.Refresh, null, Modifier.size(18.dp)) },
                text = { Text(stringResource(Res.string.recording_recognize), maxLines = 1, softWrap = false) },
                enabled = canRecognize,
                onClick = {
                    expanded = false
                    onRecognize()
                },
            )
            InfinityMenuItem(
                leadingIcon = { Icon(Icons.Rounded.Description, null, Modifier.size(18.dp)) },
                text = { Text(stringResource(Res.string.recording_hotword_session), maxLines = 1, softWrap = false) },
                onClick = {
                    expanded = false
                    onOpenHotwords()
                },
            )
            InfinityMenuItem(
                leadingIcon = { Icon(Icons.Rounded.IosShare, null, Modifier.size(18.dp)) },
                text = { Text(stringResource(Res.string.recording_export_raw), maxLines = 1, softWrap = false) },
                enabled = current.segments.isNotEmpty() && onExportRaw != null,
                onClick = {
                    expanded = false
                    onExportRaw?.invoke()
                },
            )
        }
    }
}

/** 逐字稿动态状态横幅（仅在重新识别或缺少离线听写模型时展开，空闲态零空行）。 */
@Composable
internal fun TranscriptPaneStatusBanners(
    view: RecordingView,
    onDownload: () -> Unit,
    onCancelDownload: () -> Unit,
    onCancelRecognize: () -> Unit,
) {
    if (view.current == null) return
    val lastRecognizeProgress = rememberLastNonNull(view.state.recognizeProgress, view.current?.id)
    AnimatedVisibility(
        visible = view.recognizing,
        enter = InfinityMotion.expandIn,
        exit = InfinityMotion.shrinkOut,
    ) {
        RecordingWorkProgress(
            Res.string.recording_recognizing,
            if (view.recognizing) view.state.recognizeProgress else lastRecognizeProgress,
            onCancelRecognize,
        )
    }
    val model = view.asrModel
    val missingModel = rememberLastNonNull(model.takeIf { it != RecordingAsrModelState.Installed })
    AnimatedVisibility(
        visible = model != RecordingAsrModelState.Installed,
        enter = InfinityMotion.expandIn,
        exit = InfinityMotion.shrinkOut,
    ) {
        if (missingModel != null) {
            Box(Modifier.padding(top = 8.dp)) {
                BettboxListGroup { RecordingAsrControls(missingModel, onDownload, onCancelDownload, inTranscript = true) }
            }
        }
    }
}

/** 整理稿页签/栏头右侧紧凑动作组：语言紧贴下拉胶囊 + 编辑文稿（EditNote）+ 导出。 */
@Composable
internal fun OrganizedPaneTrailingActions(
    view: RecordingView,
    compactLanguage: Boolean,
    editing: Boolean,
    onSelectLanguage: (RecordingLanguage) -> Unit,
    onEdit: () -> Unit,
    onExport: (() -> Unit)?,
) {
    val current = view.current ?: return
    val showEditSlot = !view.active && current.organized.isNotBlank()
    val canEdit = showEditSlot && !view.organizing
    val canExport = !view.active && onExport != null && (current.organized.isNotBlank() || current.segments.isNotEmpty() || current.audioBytes > 0L)
    var languageMenuOpen by remember(current.id) { mutableStateOf(false) }
    LaunchedEffect(editing) {
        if (editing) languageMenuOpen = false
    }
    val editAlpha by animateFloatAsState(
        targetValue = if (canEdit) 1f else 0.35f,
        animationSpec = tween(InfinityMotion.DurationShort),
        label = "recording_organized_edit_alpha",
    )
    AnimatedVisibility(
        visible = !editing,
        enter = expandHorizontally(tween(InfinityMotion.DurationMedium, easing = InfinityMotion.EmphasizedDecelerate)) + fadeIn(tween(InfinityMotion.DurationMedium)),
        exit = shrinkHorizontally(tween(InfinityMotion.DurationShort + InfinityMotion.DurationFadeOut, easing = InfinityMotion.EmphasizedAccelerate)) + fadeOut(tween(InfinityMotion.DurationShort)),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            val next = current.publishedLanguage != null && current.outputLanguage != current.publishedLanguage
            val baseLabel = if (compactLanguage) current.outputLanguage.shortLabel else current.outputLanguage.label
            val pillLabel = if (next) stringResource(Res.string.recording_language_next, baseLabel) else baseLabel
            Box {
                RecordingDropdownPill(
                    label = pillLabel,
                    leadingIcon = Icons.Rounded.Language,
                    active = languageMenuOpen,
                    contentDescription = stringResource(Res.string.recording_output_language),
                    onClick = { languageMenuOpen = true },
                )
                InfinityDropdownMenu(
                    expanded = languageMenuOpen,
                    onDismissRequest = { languageMenuOpen = false },
                    alignToAnchorEnd = true,
                ) {
                    RecordingLanguage.entries.forEach { language ->
                        InfinityMenuItem(
                            text = { Text(language.label, maxLines = 1, softWrap = false) },
                            selected = language == current.outputLanguage,
                            onClick = {
                                languageMenuOpen = false
                                onSelectLanguage(language)
                            },
                        )
                    }
                }
            }
            if (showEditSlot) {
                InfinityIconButton(
                    icon = Icons.Rounded.EditNote,
                    contentDescription = stringResource(Res.string.recording_edit_summary),
                    onClick = onEdit,
                    enabled = canEdit,
                    size = InfinityIconButtonSize.Compact,
                    modifier = Modifier.alpha(editAlpha),
                )
            }
            if (canExport && onExport != null) {
                InfinityIconButton(
                    icon = Icons.Rounded.IosShare,
                    contentDescription = stringResource(Res.string.recording_export_action),
                    onClick = onExport,
                    enabled = true,
                    size = InfinityIconButtonSize.Compact,
                )
            }
        }
    }
}

/** 正在录入的片段每多这么多字，列表再跟到底一次。 */
private const val PartialFollowStep = 24

/** 列表是否停在末尾附近：用户往回翻看时不再自动跟随新内容。 */
private fun LazyListState.followsEnd(): Boolean {
    val info = layoutInfo
    val last = info.visibleItemsInfo.lastOrNull() ?: return true
    return last.index >= info.totalItemsCount - 2
}

/** 逐字稿：合并同说话人相邻短句为自然段落；录音中末尾是正在录入的片段，结束后时间戳可点按播放，播放到的一段高亮。 */
@Composable
internal fun RecordingTranscriptList(
    view: RecordingView,
    paragraphs: List<RecordingTranscriptParagraph>,
    leading: (@Composable () -> Unit)?,
    fill: Boolean,
    contentPadding: PaddingValues,
    onPlay: (Long) -> Unit,
    seekJumpSeq: Int = 0,
    seekJumpMs: Long = 0L,
    modifier: Modifier = Modifier,
    onSpeakerSelect: (RecordingSpeakerSelection) -> Unit = {},
    desktopStyle: Boolean = false,
) {
    val current = view.current ?: return
    val list = key(current.id) { rememberLazyListState() }
    val live = view.active && !view.paused
    val leadingCount = if (leading != null) 1 else 0
    val lastIndex = leadingCount + paragraphs.size + (if (live) 1 else 0) - 1
    val inspecting = LocalInspectionMode.current
    LaunchedEffect(current.id, paragraphs.size, live, view.state.partial.length / PartialFollowStep) {
        if (!inspecting && view.active && lastIndex >= 0 && !list.isScrollInProgress && list.followsEnd()) {
            list.scrollToItem(lastIndex)
        }
    }
    LaunchedEffect(current.id, seekJumpSeq) {
        if (!inspecting && !view.active && seekJumpSeq > 0 && paragraphs.isNotEmpty()) {
            val targetIdx = recordingParagraphAt(paragraphs, seekJumpMs).coerceAtLeast(0)
            list.animateScrollToItem(leadingCount + targetIdx)
        }
    }
    val playingIndex = if (view.playing) recordingParagraphAt(paragraphs, view.positionMs.toLong()) else -1
    val stamp = InfinityTypography.labelMedium.copy(fontFamily = InfinityMonospace)
    val reading = InfinityTypography.bodyLarge.forReading()
    val hotwordPattern = remember(view.effectiveHotwords) { recordingHotwordPattern(view.effectiveHotwords) }
    val speakers = remember(current.speakers) { current.speakers.associateBy { it.id } }
    val scheme = MaterialTheme.colorScheme
    val dark = MaterialTheme.infinityDomainColors.isDark
    LazyColumn(state = list, modifier = modifier, contentPadding = contentPadding) {
        if (leading != null) item(key = "recording_header") { RecordingLeading(leading) }
        itemsIndexed(paragraphs, key = { _, paragraph -> paragraph.startMs }) { index, paragraph ->
            val isActiveParagraph = index == playingIndex
            val paragraphModifier = if (desktopStyle) {
                val activeShape = RoundedCornerShape(10.dp)
                Modifier
                    .fillMaxWidth()
                    .padding(bottom = 8.dp)
                    .clip(activeShape)
                    .then(
                        if (isActiveParagraph) {
                            Modifier
                                .background(scheme.primary.copy(alpha = if (dark) 0.10f else 0.06f))
                                .border(0.75.dp, scheme.primary.copy(alpha = if (dark) 0.28f else 0.22f), activeShape)
                        } else {
                            Modifier
                        },
                    )
                    .padding(horizontal = 10.dp, vertical = 9.dp)
            } else {
                Modifier.fillMaxWidth().padding(bottom = InfinitySpacing.Large)
            }
            Column(
                paragraphModifier,
                verticalArrangement = Arrangement.spacedBy(InfinitySpacing.XSmall),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(InfinitySpacing.Small),
                ) {
                    if (view.active) {
                        InfinityPillButton(
                            text = recordingTimestamp(paragraph.startMs),
                            onClick = {},
                            enabled = false,
                            tone = InfinityPillTone.NEUTRAL,
                            icon = Icons.Rounded.PlayArrow,
                            compact = true,
                        )
                    } else {
                        InfinityPillButton(
                            text = recordingTimestamp(paragraph.startMs),
                            onClick = { onPlay(paragraph.startMs) },
                            tone = if (index == playingIndex) InfinityPillTone.PRIMARY else InfinityPillTone.NEUTRAL,
                            icon = Icons.Rounded.PlayArrow,
                            compact = true,
                        )
                    }
                    if (current.distinguishSpeakers && !view.active) {
                        if (view.state.speakerAnalysisId == current.id) {
                            RecordingSpeakerPendingChip()
                        } else {
                            val speaker = speakers[paragraph.speakerId]
                            if (speaker != null) {
                                RecordingSpeakerChip(speaker) {
                                    onSpeakerSelect(
                                        RecordingSpeakerSelection(
                                            id = speaker.id,
                                            segmentStartMs = paragraph.startMs,
                                            segmentStartMsList = paragraph.segmentStartMsList,
                                        ),
                                    )
                                }
                            }
                        }
                    }
                }
                val text = remember(paragraph.text, hotwordPattern) {
                    buildAnnotatedString {
                        append(paragraph.text)
                        hotwordPattern?.findAll(paragraph.text)?.forEach { match ->
                            addStyle(SpanStyle(textDecoration = TextDecoration.Underline), match.range.first, match.range.last + 1)
                        }
                    }
                }
                Text(text, style = reading, color = scheme.onSurface)
            }
        }
        if (live) item(key = "partial") {
            Column(
                Modifier.fillMaxWidth().padding(bottom = InfinitySpacing.Large),
                verticalArrangement = Arrangement.spacedBy(InfinitySpacing.XSmall),
            ) {
                Text(
                    recordingTimestamp(current.segments.lastOrNull()?.endMs ?: 0L),
                    color = MaterialTheme.colorScheme.primary,
                    style = stamp,
                )
                LiveTranscriptText(
                    text = when {
                        view.state.opening -> stringResource(Res.string.recording_ui_opening)
                        view.state.audioOnly -> stringResource(Res.string.recording_asr_audio_only_live)
                        view.state.partial.isBlank() -> stringResource(Res.string.recording_ui_listening)
                        else -> view.state.partial
                    },
                    animate = !view.state.opening && !view.state.audioOnly,
                )
            }
        }
        if (current.segments.isEmpty() && !live && !view.recognizing) item(key = "empty") {
            RecordingEmpty(fill) {
                RecordingEmptyLabel(Icons.Rounded.Description, stringResource(Res.string.recording_ui_no_raw))
            }
        }
    }
}

/** 动画参与正文排版，始终跟在最后一个字后面。 */
@Composable
private fun LiveTranscriptText(text: String, animate: Boolean) {
    val reading = InfinityTypography.bodyLarge.forReading()
    val color = MaterialTheme.colorScheme.onSurfaceVariant
    if (!animate) {
        Text(text, style = reading, color = color)
        return
    }

    val indicator = LocalInfinityMotionStyles.current.indicator
    val design = indicatorDesignSize(indicator)
    val gap = InfinitySpacing.Small
    val placeholder = with(LocalDensity.current) {
        Placeholder((design.width + gap).toSp(), design.height.toSp(), PlaceholderVerticalAlign.TextCenter)
    }
    val inline = remember(placeholder, gap, indicator) {
        mapOf(LiveIndicatorId to InlineTextContent(placeholder) {
            Box(Modifier.fillMaxSize().padding(start = gap), contentAlignment = Alignment.Center) {
                GenerationDots(style = indicator)
            }
        })
    }
    val annotated = remember(text) {
        buildAnnotatedString {
            append(text)
            appendInlineContent(LiveIndicatorId)
        }
    }
    Text(annotated, inlineContent = inline, style = reading, color = color)
}

private const val LiveIndicatorId = "recording-live-indicator"

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun RecordingOrganizedList(
    view: RecordingView,
    leading: (@Composable () -> Unit)?,
    fill: Boolean,
    contentPadding: PaddingValues,
    onMode: () -> Unit,
    modifier: Modifier = Modifier,
    onOrganize: () -> Unit,
    onRetryOrganize: () -> Unit,
    onCancelOrganize: () -> Unit,
    onConsent: () -> Unit,
    onSwitchToLocal: () -> Unit,
    onPlay: (Long) -> Unit,
    editor: RecordingInlineEditor?,
) {
    val current = view.current ?: return
    val segmentStarts = remember(current.segments) { current.segments.mapTo(hashSetOf(), RecordingSegment::startMs) }
    if (editor != null) {
        RecordingRichInlineEditor(
            draft = editor.text,
            onDraftChange = editor.onChange,
            validSegmentStarts = segmentStarts,
            onPlayAtMs = onPlay,
            onCancel = editor.onCancel,
            onSave = editor.onSave,
            modifier = modifier.padding(contentPadding).imePadding(),
            fillHeight = true,
        )
        return
    }
    val nowMs = rememberRecordingOrganizeNowMs(current, view.state)
    val organizeState = recordingOrganizeState(current, view.state, view.route, view.speakerModel, nowMs)
    val cardModel = recordingOrganizeCardModel(
        state = organizeState,
        current = current,
        localReady = view.state.localReady,
        onRetry = onRetryOrganize,
        onReorganizeWithConfirm = onOrganize,
        onCancel = onCancelOrganize,
        onConsent = onConsent,
        onSwitchToLocal = onSwitchToLocal,
        onSettings = onMode,
    )
    val list = key(current.id, current.distinguishSpeakers) { rememberLazyListState() }
    val dimSummary = organizeState is RecordingOrganizeState.RunningRerun
    val showVersionLabel = current.organized.isNotBlank() && cardModel != null && (
        organizeState is RecordingOrganizeState.RunningRerun ||
            organizeState is RecordingOrganizeState.FailedKeptOld ||
            current.organizedSource != null
        )
    LazyColumn(
        state = list,
        modifier = modifier,
        contentPadding = contentPadding,
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        if (leading != null) item(key = "recording_header") { RecordingLeading(leading) }
        if (view.active) {
            if (cardModel != null) {
                item(key = "organize_status") { RecordingOrganizeStatusCard(cardModel) }
            }
            if (current.liveOrganization && view.route !in setOf(RecordingRoute.Raw, RecordingRoute.Consent, RecordingRoute.Unavailable)) {
                items(current.draftBatches, key = { it.from }) { batch ->
                    val time = current.segments.getOrNull(batch.from)?.startMs ?: 0L
                    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        Text(
                            recordingTimestamp(time),
                            style = InfinityTypography.labelMedium.copy(fontFamily = InfinityMonospace),
                            color = MaterialTheme.colorScheme.primary,
                        )
                        Text(batch.text, style = InfinityTypography.bodyLarge.forReading())
                    }
                }
            }
        } else {
            if (cardModel != null) {
                item(key = "organize_status") { RecordingOrganizeStatusCard(cardModel) }
            } else if (organizeState is RecordingOrganizeState.Completed &&
                (organizeState.source != null || organizeState.justUpdated || current.manualEdit)
            ) {
                item(key = "organize_provenance") {
                    RecordingProvenanceRow(organizeState.source, organizeState.justUpdated, current.manualEdit)
                }
            }
            if (current.organized.isNotBlank()) {
                if (showVersionLabel) {
                    item(key = "organize_version") {
                        RecordingVersionLabel(
                            isPrevious = organizeState is RecordingOrganizeState.RunningRerun,
                            source = current.organizedSource,
                        )
                    }
                }
                val bodyAlpha = if (dimSummary) .5f else 1f
                item(key = "organized_rich_body") {
                    RecordingRichSummaryBody(
                        markdown = current.organized,
                        validSegmentStarts = segmentStarts,
                        onPlayAtMs = onPlay,
                        alpha = bodyAlpha,
                    )
                }
            } else if (cardModel == null) item {
                RecordingEmpty(fill && leading == null) {
                    RecordingEmptyLabel(
                        Icons.Rounded.Description,
                        stringResource(if (view.route == RecordingRoute.Raw) Res.string.recording_mode_raw else Res.string.recording_no_organized),
                    )
                    if (current.segments.isNotEmpty()) {
                        val openSettings = view.route in setOf(RecordingRoute.Raw, RecordingRoute.Unavailable)
                        InfinityPillButton(
                            text = stringResource(if (openSettings) Res.string.recording_settings else Res.string.recording_generate_summary),
                            onClick = if (openSettings) onMode else onOrganize,
                            tone = if (openSettings) InfinityPillTone.NEUTRAL else InfinityPillTone.PRIMARY,
                            compact = true,
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RecordingWorkspaceHistory(
    state: RecordingScreenState,
    list: LazyListState,
    query: String,
    onQuery: (String) -> Unit,
    onStart: () -> Unit,
    onReturn: () -> Unit,
    onSelect: (RecordingSession) -> Unit,
    selecting: Boolean,
    selected: Set<String>,
    onSelectionChange: (Set<String>) -> Unit,
    onExitSelection: () -> Unit,
    onDeleteSelection: () -> Unit,
    enabled: Boolean,
    animationsEnabled: Boolean,
    onAddTile: (() -> Unit)? = null,
) {
    val active = state.sessions.firstOrNull { it.id == state.activeId }
    val today = stringResource(Res.string.recording_today)
    val yesterday = stringResource(Res.string.recording_yesterday)
    val locale = rememberRecordingLocale()
    val dayFormat = remember(locale) { DateFormat.getDateInstance(DateFormat.MEDIUM, locale) }
    val timeFormat = remember(locale) { DateFormat.getTimeInstance(DateFormat.SHORT, locale) }
    val groups = remember(state.sessions, state.activeId, query, today, yesterday, dayFormat) {
        fun day(date: Long) = Calendar.getInstance().apply { timeInMillis = date }
            .let { it.get(Calendar.YEAR) to it.get(Calendar.DAY_OF_YEAR) }
        val now = System.currentTimeMillis()
        val yesterdayDate = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, -1) }.timeInMillis
        state.sessions.filter { it.id != state.activeId && it.title.contains(query.trim(), ignoreCase = true) }
            .groupBy { item ->
                when (day(item.createdAt)) {
                    day(now) -> today
                    day(yesterdayDate) -> yesterday
                    else -> dayFormat.format(Date(item.createdAt))
                }
            }
    }
    val matching = remember(groups, state.activeId) {
        groups.values.flatten().filter { recordingDeletable(it, state.activeId) }.mapTo(mutableSetOf()) { it.id }
    }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val wide = maxWidth >= RecordingWideWidth
        val wideHeader = maxWidth >= (620 * maxOf(1f, LocalDensity.current.fontScale)).dp
        val edge = if (wide) 20.dp else 16.dp
        LazyColumn(state = list, modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(start = edge, end = edge, bottom = 24.dp)) {
            item(key = "recording-start-card") {
                val accent = MaterialTheme.colorScheme.primary
                Surface(
                    shape = RoundedCornerShape(23.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Box {
                        Canvas(Modifier.matchParentSize()) {
                            clipRect(left = size.width * .50f) {
                                val center = Offset(size.width * .79f, size.height * .56f)
                                rotate(-34f, center) {
                                    repeat(19) { index ->
                                        val w = (32 + index * 11).dp.toPx()
                                        val h = w * .65f
                                        drawOval(
                                            accent.copy(alpha = (.32f - index * .012f).coerceAtLeast(.065f)),
                                            topLeft = Offset(center.x - w / 2, center.y - h / 2),
                                            size = Size(w, h),
                                            style = Stroke(.8.dp.toPx()),
                                        )
                                    }
                                }
                            }
                        }
                        Column(
                            Modifier.fillMaxWidth().heightIn(min = if (wide) 168.dp else 152.dp)
                                .padding(if (wide) 24.dp else 17.dp),
                            verticalArrangement = Arrangement.spacedBy(7.dp, Alignment.CenterVertically),
                        ) {
                            Text(
                                stringResource(if (active == null) Res.string.recording_new else Res.string.recording_active_card),
                                style = InfinityTypography.headlineSmall,
                            )
                            if (active != null) {
                                InfinityScrollingLine(Modifier.fillMaxWidth(if (wide) .55f else .72f)) {
                                    Text(
                                        active.title,
                                        style = InfinityTypography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        softWrap = false,
                                    )
                                }
                            }
                            Spacer(Modifier.height(3.dp))
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                InfinityPillButton(
                                    stringResource(if (active == null) Res.string.recording_start else Res.string.recording_return_active),
                                    if (active == null) onStart else onReturn,
                                    tone = InfinityPillTone.PRIMARY,
                                    enabled = state.ready && enabled,
                                    icon = Icons.Rounded.Mic,
                                )
                                if (onAddTile != null) {
                                    InfinityPillButton(
                                        text = stringResource(Res.string.recording_add_tile),
                                        onClick = onAddTile,
                                        tone = InfinityPillTone.NEUTRAL,
                                        enabled = enabled,
                                        icon = Icons.Rounded.Widgets,
                                    )
                                }
                            }
                        }
                    }
                }
            }
            item(key = "recording-history-gap") { Spacer(Modifier.height(16.dp)) }
            stickyHeader(key = "recording-search") {
                RecordingHistoryHeader(
                    wideHeader, query, onQuery, selecting, selected, matching, onSelectionChange, onExitSelection,
                    onDeleteSelection, enabled, animationsEnabled, minOf((maxWidth - edge * 2) * .44f, 300.dp),
                )
            }
            if (groups.isEmpty()) item(key = "recording-empty") {
                RecordingEmpty(fill = false) {
                    RecordingEmptyLabel(
                        Icons.Rounded.Mic,
                        stringResource(if (query.isBlank()) Res.string.recording_ui_no_history else Res.string.recording_search_empty),
                    )
                }
            }
            groups.forEach { (day, sessions) ->
                item(key = "date-$day") {
                    Text(
                        day,
                        Modifier.padding(top = 14.dp, bottom = 6.dp),
                        style = InfinityTypography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                itemsIndexed(sessions, key = { _, item -> item.id }) { index, item ->
                    val condition: StringResource = when {
                        item.phase == RecordingPhase.Interrupted -> Res.string.recording_ui_interrupted
                        item.organized.isNotBlank() -> Res.string.recording_has_summary
                        item.segments.isNotEmpty() -> Res.string.recording_raw
                        else -> Res.string.recording_original_audio
                    }
                    val organizeBadge = recordingOrganizeHistoryStatus(item, state)
                    val conditionLabel = stringResource(condition)
                    val organizeBadgeLabel = when (organizeBadge) {
                        RecordingOrganizeHistoryBadge.Organizing -> stringResource(Res.string.recording_organize_history_running)
                        RecordingOrganizeHistoryBadge.Failed -> stringResource(Res.string.recording_organize_history_failed)
                        null -> null
                    }
                    val audioSyncLabel = when (state.audioSyncStates[item.id]) {
                        RecordingAudioSyncState.SYNCING -> stringResource(Res.string.recording_audio_syncing)
                        RecordingAudioSyncState.TEXT_ONLY -> stringResource(Res.string.recording_audio_text_only)
                        else -> null
                    }
                    val subtitleSegments = buildList {
                        add(timeFormat.format(Date(item.createdAt)))
                        add(conditionLabel)
                        if (organizeBadgeLabel != null) add(organizeBadgeLabel)
                        if (audioSyncLabel != null) add(audioSyncLabel)
                    }
                    val canSelect = item.id in matching
                    val marked = item.id in selected
                    val toggle = { onSelectionChange(if (marked) selected - item.id else selected + item.id) }
                    RecordingHistoryRow(
                        item,
                        subtitleSegments,
                        organizeBadge,
                        modifier = Modifier.bettboxListGroupItem(index, sessions.size),
                        selecting = selecting,
                        checked = marked,
                        enabled = enabled && (!selecting || canSelect),
                        onClick = { if (selecting) toggle() else onSelect(item) },
                        onLongClick = if (enabled && !selecting && canSelect) toggle else null,
                        animationsEnabled = animationsEnabled,
                    )
                }
            }
        }
    }
}

private val RecordingSelectionEasing = CubicBezierEasing(.2f, .65f, .35f, 1f)

@Composable
private fun recordingSelectionProgress(visible: Boolean, animationsEnabled: Boolean): State<Float> =
    animateFloatAsState(
        if (visible) 1f else 0f,
        if (animationsEnabled) tween(220, easing = RecordingSelectionEasing) else snap(),
        label = "recording_selection",
    )

@Composable
private fun RecordingHistoryHeader(
    wide: Boolean,
    query: String,
    onQuery: (String) -> Unit,
    selecting: Boolean,
    selected: Set<String>,
    matching: Set<String>,
    onSelectionChange: (Set<String>) -> Unit,
    onExitSelection: () -> Unit,
    onDeleteSelection: () -> Unit,
    enabled: Boolean,
    animationsEnabled: Boolean,
    wideSearchWidth: Dp,
) {
    val progress = recordingSelectionProgress(selecting, animationsEnabled)
    val hidden = selected.count { it !in matching }
    val all = matching.isNotEmpty() && selected.containsAll(matching)
    val selectLabel: StringResource = when {
        all -> Res.string.recording_selection_clear
        query.isNotBlank() -> Res.string.recording_selection_results
        else -> Res.string.recording_selection_all
    }
    val search: @Composable (Modifier) -> Unit = { modifier ->
        CompactOutlinedTextField(
            query,
            onQuery,
            modifier.heightIn(min = 48.dp),
            leadingIcon = { Icon(Icons.Rounded.Search, null, Modifier.size(18.dp)) },
            placeholder = stringResource(Res.string.recording_search),
        )
    }
    val heading: @Composable (Modifier) -> Unit = { modifier ->
        val minimumHeight = maxOf(48.dp, with(LocalDensity.current) {
            InfinityTypography.labelLarge.lineHeight.toDp() + InfinityTypography.labelSmall.lineHeight.toDp() + 6.dp
        })
        Box(modifier.heightIn(min = minimumHeight), contentAlignment = Alignment.CenterStart) {
            Text(
                stringResource(Res.string.recording_history),
                style = InfinityTypography.titleMedium,
                modifier = (if (selecting) Modifier.clearAndSetSemantics {} else Modifier).graphicsLayer {
                    alpha = 1f - progress.value
                    translationY = -5.dp.toPx() * progress.value
                },
            )
            // 只叠放在原栏头。退场保留按钮的尺寸和文案，直到淡出结束。
            var shownCount by remember { mutableStateOf(selected.size) }
            var shownHidden by remember { mutableStateOf(hidden) }
            var shownLabel by remember { mutableStateOf(selectLabel) }
            if (selecting) {
                SideEffect {
                    shownCount = selected.size
                    shownHidden = hidden
                    shownLabel = selectLabel
                }
            }
            if (selecting || progress.value > 0f) {
                Row(
                    Modifier.matchParentSize()
                        .then(if (selecting) Modifier else Modifier.clearAndSetSemantics {})
                        .graphicsLayer { alpha = progress.value; translationY = 5.dp.toPx() * (1f - progress.value) },
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    InfinityIconButton(
                        icon = Icons.Rounded.Close,
                        contentDescription = stringResource(Res.string.recording_selection_exit),
                        onClick = onExitSelection,
                        enabled = selecting && enabled,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Column(Modifier.weight(1f).semantics { liveRegion = LiveRegionMode.Polite }) {
                        val count = if (selecting) selected.size else shownCount
                        val outside = if (selecting) hidden else shownHidden
                        Text(
                            pluralStringResource(Res.plurals.recording_selection_count, count, count),
                            style = InfinityTypography.labelLarge,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (outside > 0) Text(
                            pluralStringResource(Res.plurals.recording_selection_hidden, outside, outside),
                            style = InfinityTypography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    InfinityPillButton(
                        stringResource(if (selecting) selectLabel else shownLabel),
                        { if (selecting) onSelectionChange(toggleRecordingSearchSelection(selected, matching)) },
                        compact = true,
                        enabled = enabled && matching.isNotEmpty(),
                    )
                    InfinityPillButton(
                        stringResource(Res.string.recording_ui_delete_confirm),
                        { if (selecting) onDeleteSelection() },
                        compact = true,
                        enabled = enabled && (if (selecting) selected.isNotEmpty() else shownCount > 0),
                        tone = InfinityPillTone.DANGER,
                    )
                }
            }
        }
    }
    val surface = Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.background).padding(bottom = 3.dp)
    if (wide) Row(surface, verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        heading(Modifier.weight(1f))
        search(Modifier.width(wideSearchWidth))
    } else Column(surface, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        heading(Modifier.fillMaxWidth())
        search(Modifier.fillMaxWidth())
    }
}

@Composable
private fun RecordingHistoryRow(
    item: RecordingSession,
    subtitle: List<String>,
    organizeBadge: RecordingOrganizeHistoryBadge?,
    modifier: Modifier,
    selecting: Boolean,
    checked: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)?,
    animationsEnabled: Boolean,
) {
    val scheme = MaterialTheme.colorScheme
    val progress = recordingSelectionProgress(selecting, animationsEnabled)
    val background = animateColorAsState(
        if (checked) scheme.secondaryContainer else scheme.surfaceContainerLow,
        if (animationsEnabled) tween(220, easing = RecordingSelectionEasing) else snap(),
        label = "recording_selected_color",
    )
    val selectItem = stringResource(Res.string.recording_selection_item)
    InfinitySettingsRowLayout(
        title = item.title,
        subtitleSegments = subtitle,
        singleLineTitle = true,
        modifier = modifier.drawBehind { drawRect(background.value) }
            .infinityContextClickable(
                enabled = enabled,
                role = if (selecting) Role.Checkbox else Role.Button,
                onClick = onClick,
                onLongClick = onLongClick,
                onLongClickLabel = if (onLongClick != null) selectItem else null,
            )
            .semantics { if (selecting) toggleableState = if (checked) ToggleableState.On else ToggleableState.Off },
        leadingContent = {
            Icon(
                Icons.Rounded.GraphicEq,
                null,
                Modifier.size(InfinitySpacing.RowIconSize).graphicsLayer {
                    alpha = 1f - progress.value
                },
                tint = scheme.onSurfaceVariant,
            )
            Icon(
                if (checked) Icons.Rounded.CheckBox else Icons.Rounded.CheckBoxOutlineBlank,
                null,
                Modifier.size(InfinitySpacing.RowIconSize).graphicsLayer {
                    alpha = progress.value * if (enabled) 1f else .38f
                    scaleX = .86f + .14f * progress.value
                    scaleY = scaleX
                },
                tint = if (checked) scheme.primary else scheme.onSurfaceVariant,
            )
        },
        trailingContent = {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                if (organizeBadge != null) {
                    val dotColor = if (organizeBadge == RecordingOrganizeHistoryBadge.Organizing) scheme.primary else scheme.error
                    Box(Modifier.size(7.dp).background(dotColor, CircleShape).clearAndSetSemantics {})
                }
                Text(
                    recordingTimestamp(item.durationMs),
                    style = InfinityTypography.labelMedium.copy(fontFamily = InfinityMonospace, fontFeatureSettings = "tnum"),
                    maxLines = 1,
                    softWrap = false,
                )
                Icon(
                    Icons.Rounded.ChevronRight,
                    null,
                    Modifier.size(16.dp).graphicsLayer { alpha = 1f - progress.value },
                    tint = scheme.onSurfaceVariant,
                )
            }
        },
    )
}

@Composable
private fun RecordingBatchDeleteDialog(
    confirmed: List<RecordingSession>,
    visible: Boolean,
    animationsEnabled: Boolean,
    dismiss: () -> Unit,
    onExit: () -> Unit,
    onConfirm: () -> Unit,
) {
    val count = confirmed.size
    RecordingDialog(
        pluralStringResource(Res.plurals.recording_selection_delete_question, count, count),
        dismiss,
        icon = Icons.Rounded.DeleteOutline,
        width = 412.dp,
        destructive = true,
        dismissEnabled = visible,
        visible = visible,
        animationsEnabled = animationsEnabled,
        onExit = onExit,
        footer = {
            RecordingDialogActions(
                stringResource(Res.string.recording_ui_delete_confirm),
                onConfirm,
                dismiss,
                destructive = true,
                enabled = visible,
            )
        },
    ) {
        Text(stringResource(Res.string.recording_ui_delete_detail), style = InfinityTypography.bodyMedium)
        Surface(shape = InfinityShapeTokens.Medium, color = MaterialTheme.colorScheme.surfaceContainerLow) {
            Column(
                Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                confirmed.take(3).forEach {
                    Text(it.title, style = InfinityTypography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                val remaining = count - 3
                if (remaining > 0) Text(
                    pluralStringResource(Res.plurals.recording_selection_delete_more, remaining, remaining),
                    style = InfinityTypography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Text(
            stringResource(Res.string.recording_selection_keep_documents),
            style = InfinityTypography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
internal fun RecordingDeleteNotice(result: RecordingBatchDeletion?, animationsEnabled: Boolean, modifier: Modifier) {
    var last by remember { mutableStateOf<RecordingBatchDeletion?>(null) }
    SideEffect { if (result != null) last = result }
    AnimatedVisibility(
        result != null,
        modifier,
        enter = if (animationsEnabled) fadeIn(tween(220)) + slideInVertically(tween(220)) { it / 2 } else EnterTransition.None,
        exit = if (animationsEnabled) fadeOut(tween(220)) else ExitTransition.None,
    ) {
        val shown = result ?: last ?: return@AnimatedVisibility
        val count = shown.deleted.size
        val failed = shown.failed.size
        val message = when {
            failed > 0 && shown.unavailable > 0 -> stringResource(Res.string.recording_selection_delete_partial, count, failed, shown.unavailable)
            failed > 0 -> stringResource(Res.string.recording_selection_delete_failed, count, failed)
            count == 0 -> stringResource(Res.string.recording_selection_delete_unavailable)
            shown.unavailable > 0 -> stringResource(Res.string.recording_selection_delete_skipped, count, shown.unavailable)
            else -> pluralStringResource(Res.plurals.recording_selection_deleted, count, count)
        }
        InfinitySnackbar(
            InfinitySnackbarData(message, if (failed > 0) SnackbarType.ERROR else if (count > 0) SnackbarType.SUCCESS else SnackbarType.INFO),
            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
        )
    }
}

/** 页头作为列表首项时，与正文之间留出间距。 */
@Composable
private fun RecordingLeading(header: @Composable () -> Unit) {
    Box(Modifier.padding(bottom = InfinitySpacing.Small)) { header() }
}

/** 一栏没有内容时的说明：[fill] 时在栏内居中，否则只占上下留白。 */
@Composable
private fun LazyItemScope.RecordingEmpty(fill: Boolean, content: @Composable ColumnScope.() -> Unit) {
    Column(
        if (fill) Modifier.fillParentMaxSize() else Modifier.fillMaxWidth().padding(vertical = InfinitySpacing.XXLarge),
        verticalArrangement = Arrangement.spacedBy(InfinitySpacing.Medium, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
        content = content,
    )
}

@Composable
private fun RecordingEmptyLabel(icon: ImageVector, text: String) {
    val color = MaterialTheme.colorScheme.onSurfaceVariant
    Icon(icon, contentDescription = null, tint = color.copy(alpha = 0.6f), modifier = Modifier.size(EmptyIconSize))
    Text(text, style = InfinityTypography.bodyMedium, color = color)
}

private val EmptyIconSize = 28.dp

private enum class RecordingFooterActionMode {
    ACTIVE,
    RETURN_ACTIVE,
    CONTINUE,
    NONE,
}

@Composable
internal fun RecordingActionButtons(
    view: RecordingView,
    compact: Boolean,
    onPauseResume: () -> Unit,
    onFinish: () -> Unit,
    onContinue: () -> Unit,
    onReturnActive: () -> Unit,
) {
    val haptics = LocalInfinityHaptics.current
    val actionMode = when {
        view.active -> RecordingFooterActionMode.ACTIVE
        view.state.activeId != null -> RecordingFooterActionMode.RETURN_ACTIVE
        view.current?.canContinue == true -> RecordingFooterActionMode.CONTINUE
        else -> RecordingFooterActionMode.NONE
    }
    AnimatedContent(
        targetState = actionMode,
        transitionSpec = { InfinityMotion.fadeThrough() },
        label = "recording_action_buttons",
    ) { mode ->
        when (mode) {
            RecordingFooterActionMode.ACTIVE -> Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                InfinityPillButton(
                    stringResource(if (view.paused) Res.string.recording_continue_action else Res.string.recording_pause),
                    {
                        haptics.perform(if (view.paused) InfinityHapticEvent.TOGGLE_ON else InfinityHapticEvent.TOGGLE_OFF)
                        onPauseResume()
                    },
                    compact = compact,
                    icon = if (view.paused) Icons.Rounded.PlayArrow else Icons.Rounded.Pause,
                )
                InfinityPillButton(
                    stringResource(Res.string.recording_finish_save),
                    {
                        haptics.perform(InfinityHapticEvent.PRIMARY_ACTION)
                        onFinish()
                    },
                    compact = compact,
                    tone = InfinityPillTone.PRIMARY,
                    icon = Icons.Rounded.Stop,
                )
            }
            RecordingFooterActionMode.RETURN_ACTIVE -> InfinityPillButton(
                stringResource(Res.string.recording_return_active),
                onReturnActive,
                icon = Icons.Rounded.Mic,
            )
            RecordingFooterActionMode.CONTINUE -> InfinityPillButton(
                stringResource(Res.string.recording_resume),
                {
                    haptics.perform(InfinityHapticEvent.PRIMARY_ACTION)
                    onContinue()
                },
                icon = Icons.Rounded.Mic,
                enabled = !view.recognizing,
            )
            RecordingFooterActionMode.NONE -> Spacer(Modifier)
        }
    }
}

/** 浮动提示连同自带外边距的最大宽度：内屏居中，不横贯整屏。 */
private val FailureNoticeMaxWidth = 472.dp

/** 失败提示自动收起前的停留时间。 */
private const val FailureNoticeMillis = 5_000L

/**
 * 失败提示：浮在页面底部，停留数秒后自动收起，也可手动关闭。
 * 收起时回调 [onDismiss]；宿主可能保留这条失败用于状态显示，所以收起与否由本地记录决定。
 */
@Composable
internal fun RecordingFailureNotice(failure: Int?, onDismiss: (Int) -> Unit, modifier: Modifier = Modifier) {
    var dismissed by rememberSaveable { mutableStateOf<Int?>(null) }
    // 退场动画期间仍显示刚才那条文字。
    var shown by remember { mutableStateOf(failure) }
    val dismiss by rememberUpdatedState(onDismiss)
    LaunchedEffect(failure) {
        if (failure == dismissed) return@LaunchedEffect
        dismissed = null
        if (failure == null) return@LaunchedEffect
        shown = failure
        delay(FailureNoticeMillis)
        dismissed = failure
        dismiss(failure)
    }
    AnimatedVisibility(
        visible = failure != null && failure != dismissed,
        modifier = modifier,
        enter = fadeIn() + slideInVertically { it / 2 },
        exit = fadeOut(),
    ) {
        val message = failure ?: shown ?: return@AnimatedVisibility
        InfinitySnackbar(
            data = InfinitySnackbarData(
                message = recordingMessageText(message),
                type = SnackbarType.ERROR,
                actionLabel = stringResource(Res.string.recording_close),
            ),
            onAction = {
                dismissed = message
                dismiss(message)
            },
            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
        )
    }
}

/** 表单整体滚动，键盘弹出时标题、热词和整理稿仍可访问。 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun RecordingEditorContent(
    title: String,
    hotwords: List<String>,
    useLibrary: Boolean,
    enabledHotwordCount: Int,
    draft: String,
    onTitle: (String) -> Unit,
    onHotwords: (List<String>) -> Unit,
    onUseLibrary: (Boolean) -> Unit,
    onDraft: (String) -> Unit,
    onSave: (List<String>) -> Unit,
    onCancel: () -> Unit,
) {
    var input by rememberSaveable { mutableStateOf("") }
    val word = input.trim()
    val duplicate = hotwords.any { it.lowercase(Locale.ROOT) == word.lowercase(Locale.ROOT) }
    val canAdd = word.isNotEmpty() && !duplicate && word.length <= RecordingHotwordPolicy.MAX_LENGTH &&
        hotwords.size < RecordingHotwordPolicy.MAX_SESSION
    val error: StringResource? = when {
        word.isEmpty() -> null
        duplicate -> Res.string.recording_hotword_session_duplicate
        word.length > RecordingHotwordPolicy.MAX_LENGTH || hotwords.size >= RecordingHotwordPolicy.MAX_SESSION ->
            Res.string.recording_hotword_session_limit
        else -> null
    }
    val add = {
        if (canAdd) {
            onHotwords(hotwords + word)
            input = ""
        }
    }
    Column(Modifier.fillMaxSize().imePadding(), verticalArrangement = Arrangement.spacedBy(InfinitySpacing.Medium)) {
        Text(stringResource(Res.string.recording_edit), style = InfinityTypography.titleLarge)
        Column(
            Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(InfinitySpacing.Small),
        ) {
            SettingsInput(title, onTitle, label = stringResource(Res.string.recording_document_title))
            if (hotwords.isNotEmpty()) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(InfinitySpacing.XSmall)) {
                    hotwords.forEach { term ->
                        val removeLabel = stringResource(Res.string.recording_hotword_remove, term)
                        InfinityFilterChip(
                            selected = false,
                            onClick = { onHotwords(hotwords - term) },
                            label = { Text(term, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                            trailingIcon = { Icon(Icons.Rounded.Close, contentDescription = null, modifier = Modifier.size(14.dp)) },
                            modifier = Modifier.semantics { contentDescription = removeLabel },
                        )
                    }
                }
            }
            val supporting: (@Composable () -> Unit)? = if (error != null) {
                { Text(stringResource(error)) }
            } else {
                null
            }
            InfinityTextField(
                value = input,
                onValueChange = { input = it },
                textStyle = InfinityTypography.bodyLarge.forInput(),
                label = { Text(stringResource(Res.string.recording_hotword_session)) },
                singleLine = true,
                isError = error != null,
                supportingText = supporting,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { add() }),
                trailingIcon = {
                    InfinityIconButton(
                        icon = Icons.Rounded.Add,
                        contentDescription = stringResource(Res.string.recording_hotword_add),
                        onClick = add,
                        enabled = canAdd,
                    )
                },
                modifier = Modifier.fillMaxWidth(),
            )
            BettboxListGroup {
                SettingsToggle(
                    title = stringResource(Res.string.recording_hotword_use_library),
                    description = stringResource(Res.string.recording_hotword_enabled_count, enabledHotwordCount),
                    checked = useLibrary,
                    onCheckedChange = onUseLibrary,
                )
            }
            SettingsInput(draft, onDraft, label = stringResource(Res.string.recording_organized), singleLine = false, maxLines = 8)
        }
        InfinityPillRow(Modifier.fillMaxWidth(), spacing = InfinitySpacing.Small, stackedSpacing = InfinitySpacing.XSmall) {
            InfinityPillButton(stringResource(Res.string.recording_cancel), onCancel)
            InfinityPillButton(
                stringResource(Res.string.recording_save),
                onClick = { onSave(if (canAdd) hotwords + word else hotwords) },
                enabled = error == null,
                tone = InfinityPillTone.PRIMARY,
            )
        }
    }
}

/** 录音输入设备选择弹层：确认新设备后由用户主动恢复录音，未确认前保持暂停保护。 */
@Composable
internal fun RecordingInputDeviceSheet(
    devices: List<RecordingInputDevice>,
    selectedDeviceId: String?,
    onDismiss: () -> Unit,
    onConfirmAndResume: (String?) -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val initialSelection = remember(devices, selectedDeviceId) {
        selectedDeviceId?.takeIf { id -> devices.any { it.id == id } }
    }
    var pendingDeviceId by remember(devices, selectedDeviceId) { mutableStateOf(initialSelection) }

    InfinityBottomSheet(
        show = true,
        onDismiss = onDismiss,
        title = stringResource(Res.string.recording_device_sheet_title),
        height = InfinitySheetHeight.Content,
        scrollContent = false,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(InfinitySpacing.Large),
        ) {
            Text(
                text = stringResource(Res.string.recording_device_sheet_subtitle),
                style = InfinityTypography.bodyMedium,
                color = scheme.onSurfaceVariant,
            )
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = scheme.surfaceContainerLow,
                border = BorderStroke(0.75.dp, scheme.outlineVariant),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(Modifier.fillMaxWidth().selectableGroup()) {
                    val defaultSelected = pendingDeviceId == null
                    InfinitySettingsItem(
                        icon = Icons.Rounded.Mic,
                        title = stringResource(Res.string.recording_device_system_default),
                        subtitle = stringResource(Res.string.recording_device_system_default_sub),
                        onClick = { pendingDeviceId = null },
                        role = Role.RadioButton,
                        selected = defaultSelected,
                        trailingContent = { RecordingDeviceRadioCircle(selected = defaultSelected) },
                    )
                    devices.forEach { device ->
                        InfinityGroupDivider()
                        val chosen = pendingDeviceId == device.id
                        val icon = when (device.kind) {
                            RecordingInputDeviceKind.BLUETOOTH -> Icons.Rounded.BluetoothAudio
                            RecordingInputDeviceKind.USB_MIC -> Icons.Rounded.Usb
                            RecordingInputDeviceKind.WIRED_HEADSET -> Icons.Rounded.HeadsetMic
                            RecordingInputDeviceKind.BUILTIN_MIC,
                            RecordingInputDeviceKind.OTHER,
                            -> Icons.Rounded.Mic
                        }
                        val kindLabelRes = when (device.kind) {
                            RecordingInputDeviceKind.BUILTIN_MIC -> Res.string.recording_device_kind_builtin
                            RecordingInputDeviceKind.BLUETOOTH -> Res.string.recording_device_kind_bluetooth
                            RecordingInputDeviceKind.USB_MIC -> Res.string.recording_device_kind_usb
                            RecordingInputDeviceKind.WIRED_HEADSET -> Res.string.recording_device_kind_wired
                            RecordingInputDeviceKind.OTHER -> Res.string.recording_device_kind_other
                        }
                        InfinitySettingsItem(
                            icon = icon,
                            title = device.label.ifBlank { stringResource(kindLabelRes) },
                            subtitle = stringResource(kindLabelRes),
                            onClick = { pendingDeviceId = device.id },
                            role = Role.RadioButton,
                            selected = chosen,
                            trailingContent = { RecordingDeviceRadioCircle(selected = chosen) },
                        )
                    }
                }
            }
            if (devices.isEmpty()) {
                Text(
                    text = stringResource(Res.string.recording_device_empty),
                    style = InfinityTypography.bodySmall,
                    color = scheme.onSurfaceVariant,
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(InfinitySpacing.Medium),
            ) {
                InfinityButton(
                    text = stringResource(Res.string.recording_device_keep_paused),
                    onClick = onDismiss,
                    variant = InfinityButtonVariant.Outline,
                    modifier = Modifier.weight(1f),
                )
                InfinityButton(
                    text = stringResource(Res.string.recording_device_confirm_resume),
                    onClick = { onConfirmAndResume(pendingDeviceId) },
                    variant = InfinityButtonVariant.Primary,
                    icon = Icons.Rounded.Mic,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun RecordingDeviceRadioCircle(selected: Boolean) {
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
