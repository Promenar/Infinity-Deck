@file:OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)

package com.promenar.infinity.voice.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.MenuOpen
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.HeadsetMic
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.backhandler.BackHandler
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.promenar.infinity.platform.LocalPlatformCapabilities
import com.promenar.infinity.platform.formatPlatformAbbrevDateTime
import com.promenar.infinity.recording.RecordingConfirm
import com.promenar.infinity.recording.RecordingInputDeviceSheet
import com.promenar.infinity.recording.RecordingPhase
import com.promenar.infinity.recording.RecordingScreenState
import com.promenar.infinity.recording.RecordingSession
import com.promenar.infinity.recording.recordingTimestamp
import com.promenar.infinity.recording.resources.Res as RecordingRes
import com.promenar.infinity.recording.resources.recording_dialog_finish_cleanup
import com.promenar.infinity.recording.resources.recording_dialog_manual_kept
import com.promenar.infinity.recording.resources.recording_discard_all
import com.promenar.infinity.recording.resources.recording_discard_append
import com.promenar.infinity.recording.resources.recording_discard_append_detail
import com.promenar.infinity.recording.resources.recording_discard_append_question
import com.promenar.infinity.recording.resources.recording_discard_cloud
import com.promenar.infinity.recording.resources.recording_discard_detail
import com.promenar.infinity.recording.resources.recording_discard_question
import com.promenar.infinity.recording.resources.recording_finish_detail
import com.promenar.infinity.recording.resources.recording_finish_question
import com.promenar.infinity.recording.resources.recording_finish_save
import com.promenar.infinity.recording.resources.recording_return_active
import com.promenar.infinity.ui.common.BettboxListGroup
import com.promenar.infinity.ui.common.InfinityButton
import com.promenar.infinity.ui.common.InfinityButtonSize
import com.promenar.infinity.ui.common.InfinityButtonVariant
import com.promenar.infinity.ui.common.InfinityFilterChip
import com.promenar.infinity.ui.common.InfinityGroupDivider
import com.promenar.infinity.ui.common.InfinityIconButton
import com.promenar.infinity.ui.common.InfinityIconButtonSize
import com.promenar.infinity.ui.common.InfinityIconButtonVariant
import com.promenar.infinity.ui.common.InfinityLinearProgressIndicator
import com.promenar.infinity.ui.common.InfinityMetaLine
import com.promenar.infinity.ui.common.InfinityPageSearch
import com.promenar.infinity.ui.common.InfinityScrollingLine
import com.promenar.infinity.ui.common.InfinitySearchBar
import com.promenar.infinity.ui.common.InfinitySearchTopBar
import com.promenar.infinity.ui.common.InfinitySettingsSection
import com.promenar.infinity.ui.common.InfinityVerticalScrollbar
import com.promenar.infinity.ui.common.LocalInfinitySettingsLeading
import com.promenar.infinity.ui.common.ProvideUniformRowHeight
import com.promenar.infinity.ui.common.network.rememberAnimationsEnabled
import com.promenar.infinity.ui.theme.InfinityMotion
import com.promenar.infinity.ui.theme.InfinityShapeTokens
import com.promenar.infinity.ui.theme.InfinitySpacing
import com.promenar.infinity.ui.theme.InfinityTypography
import com.promenar.infinity.ui.theme.infinityDomainColors
import com.promenar.infinity.voice.importing.ExternalImportUiState
import com.promenar.infinity.voice.resources.Res
import com.promenar.infinity.voice.resources.voice_active_discard
import com.promenar.infinity.voice.resources.voice_active_finish
import com.promenar.infinity.voice.resources.voice_active_open_detail
import com.promenar.infinity.voice.resources.voice_active_opening_title
import com.promenar.infinity.voice.resources.voice_active_pause
import com.promenar.infinity.voice.resources.voice_active_paused_title
import com.promenar.infinity.voice.resources.voice_active_recording_title
import com.promenar.infinity.voice.resources.voice_active_resume
import com.promenar.infinity.voice.resources.voice_active_switch_device
import com.promenar.infinity.voice.resources.voice_common_close
import com.promenar.infinity.voice.resources.voice_common_retry
import com.promenar.infinity.voice.resources.voice_import_banner_section
import com.promenar.infinity.voice.resources.voice_import_cancel_cd
import com.promenar.infinity.voice.resources.voice_import_cancelled
import com.promenar.infinity.voice.resources.voice_import_completed
import com.promenar.infinity.voice.resources.voice_import_failed
import com.promenar.infinity.voice.resources.voice_import_finalizing
import com.promenar.infinity.voice.resources.voice_import_open_session
import com.promenar.infinity.voice.resources.voice_import_probing
import com.promenar.infinity.voice.resources.voice_import_transcoding
import com.promenar.infinity.voice.resources.voice_stage_empty_desktop_title
import com.promenar.infinity.voice.resources.voice_stage_empty_filtered
import com.promenar.infinity.voice.resources.voice_stage_empty_title
import com.promenar.infinity.voice.resources.voice_stage_filter_all
import com.promenar.infinity.voice.resources.voice_stage_filter_imported
import com.promenar.infinity.voice.resources.voice_stage_filter_organized
import com.promenar.infinity.voice.resources.voice_stage_filter_pending
import com.promenar.infinity.voice.resources.voice_stage_import_cd
import com.promenar.infinity.voice.resources.voice_stage_import_media
import com.promenar.infinity.voice.resources.voice_stage_match_count
import com.promenar.infinity.voice.resources.voice_stage_match_organized
import com.promenar.infinity.voice.resources.voice_stage_match_title
import com.promenar.infinity.voice.resources.voice_stage_match_transcript
import com.promenar.infinity.voice.resources.voice_stage_new_recording
import com.promenar.infinity.voice.resources.voice_stage_record_count
import com.promenar.infinity.voice.resources.voice_stage_search_placeholder
import com.promenar.infinity.voice.resources.voice_stage_section_earlier
import com.promenar.infinity.voice.resources.voice_stage_section_matches
import com.promenar.infinity.voice.resources.voice_stage_section_recent
import com.promenar.infinity.voice.resources.voice_stage_section_today
import com.promenar.infinity.voice.resources.voice_stage_section_yesterday
import com.promenar.infinity.voice.resources.voice_stage_settings_cd
import com.promenar.infinity.voice.resources.voice_stage_sidebar_collapse_cd
import com.promenar.infinity.voice.resources.voice_stage_sidebar_expand_cd
import com.promenar.infinity.voice.resources.voice_stage_speaker_count
import com.promenar.infinity.voice.resources.voice_stage_status_organized
import com.promenar.infinity.voice.resources.voice_stage_status_organizing
import com.promenar.infinity.voice.resources.voice_stage_status_paused
import com.promenar.infinity.voice.resources.voice_stage_status_pending_transcript
import com.promenar.infinity.voice.resources.voice_stage_status_recognizing
import com.promenar.infinity.voice.resources.voice_stage_status_recording
import com.promenar.infinity.voice.resources.voice_stage_status_transcribed
import com.promenar.infinity.voice.resources.voice_stage_sync_ready
import com.promenar.infinity.voice.resources.voice_stage_tag_imported
import com.promenar.infinity.voice.runtime.VoiceRuntimeGraph
import org.jetbrains.compose.resources.stringResource

private val VoiceMasterDetailBreakpoint = 840.dp
private val VoiceDesktopSidebarWidth = 304.dp

/**
 * P0-2 自适应主舞台：
 * - 手机窄屏（`< 840dp`）：单舞台列表 ↔ 详情切页 + `BackHandler`，顶部复用 [InfinitySearchTopBar] 实现 `+0px` 就地单行搜索展开；
 * - 平板/折叠屏/macOS 宽屏（`>= 840dp`）：经典两栏 Master-Detail（左侧列表栏可由 `ToggleSidebar` 折叠，右侧详情/空态）；
 * - 聚合筛选芯片（全部 / 已整理 / 待识别 / 已导入）、[VoiceImportProgressBanner]、底部/内联活跃录音条与零录音空态。
 */
@Composable
internal fun VoiceMainStageScreen(
    runtime: VoiceRuntimeGraph,
    platformHost: VoicePlatformHost,
    importedSessionIds: Set<String>,
    selectedSessionId: String?,
    sidebarExpanded: Boolean,
    searchActive: Boolean,
    searchQuery: String,
    searchFocusToken: Int,
    canRetryImport: Boolean,
    onSelectSession: (String?) -> Unit,
    onToggleSidebar: () -> Unit,
    onSearchActiveChange: (Boolean) -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onStartNewRecording: () -> Unit,
    onOpenImport: () -> Unit,
    onRetryFailedImport: () -> Unit,
    onOpenExport: (RecordingSession) -> Unit,
    onOpenSettings: () -> Unit,
    onOpenSettingsSubRoute: (VoiceSettingsSubRoute) -> Unit,
    modifier: Modifier = Modifier,
) {
    val controller = runtime.controller
    val screenState by controller.state.collectAsStateWithLifecycle()
    val importState by runtime.importPipeline.state.collectAsStateWithLifecycle()
    val inputDevices by controller.inputDevices.collectAsStateWithLifecycle()
    val selectedInputDeviceId by controller.selectedInputDeviceId.collectAsStateWithLifecycle()

    var selectedFilterName by rememberSaveable { mutableStateOf(VoiceSessionFilter.ALL.name) }
    val selectedFilter = VoiceSessionFilter.entries.firstOrNull { it.name == selectedFilterName }
        ?: VoiceSessionFilter.ALL

    var showFinishConfirm by rememberSaveable { mutableStateOf(false) }
    var showDiscardConfirm by rememberSaveable { mutableStateOf(false) }
    var showInputDeviceSheet by rememberSaveable { mutableStateOf(false) }

    val activeSession = remember(screenState.sessions, screenState.activeId) {
        screenState.activeId?.let { id -> screenState.sessions.firstOrNull { it.id == id } }
    }
    val selectedSession = remember(screenState.sessions, selectedSessionId) {
        selectedSessionId?.let { id -> screenState.sessions.firstOrNull { it.id == id } }
    }

    LaunchedEffect(selectedSessionId, screenState.ready, screenState.sessions) {
        if (screenState.ready && selectedSessionId != null && selectedSession == null) {
            onSelectSession(null)
        }
    }

    val filteredSessions = remember(
        screenState.sessions,
        searchQuery,
        selectedFilter,
        importedSessionIds,
    ) {
        filterVoiceSessions(
            sessions = screenState.sessions,
            query = searchQuery,
            filter = selectedFilter,
            importedSessionIds = importedSessionIds,
        )
    }

    val scheme = MaterialTheme.colorScheme
    val animationsEnabled = rememberAnimationsEnabled()

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(scheme.background),
    ) {
        val isWideMasterDetail = maxWidth >= VoiceMasterDetailBreakpoint

        if (isWideMasterDetail) {
            VoiceWideMasterDetailLayout(
                runtime = runtime,
                platformHost = platformHost,
                screenState = screenState,
                activeSession = activeSession,
                selectedSession = selectedSession,
                filteredSessions = filteredSessions,
                selectedFilter = selectedFilter,
                onSelectFilter = { selectedFilterName = it.name },
                sidebarExpanded = sidebarExpanded,
                searchQuery = searchQuery,
                searchFocusToken = searchFocusToken,
                importState = importState,
                canSwitchInputDevice = inputDevices.isNotEmpty(),
                canRetryImport = canRetryImport,
                onToggleSidebar = onToggleSidebar,
                onSearchQueryChange = onSearchQueryChange,
                onSearchActiveChange = onSearchActiveChange,
                onSelectSession = onSelectSession,
                onStartNewRecording = onStartNewRecording,
                onOpenImport = onOpenImport,
                onCancelImport = runtime.importPipeline::cancelActiveImport,
                onDismissImportBanner = runtime.importPipeline::resetState,
                onRetryImport = onRetryFailedImport,
                onPauseOrResumeActive = {
                    val active = activeSession ?: return@VoiceWideMasterDetailLayout
                    if (active.phase == RecordingPhase.Paused) {
                        platformHost.onBeginCapture(active.id)
                    } else {
                        controller.pause()
                    }
                },
                onRequestFinishActive = { showFinishConfirm = true },
                onRequestDiscardActive = { showDiscardConfirm = true },
                onRequestSwitchInputDevice = { showInputDeviceSheet = true },
                onOpenExport = onOpenExport,
                onOpenSettings = onOpenSettings,
                onOpenSettingsSubRoute = onOpenSettingsSubRoute,
            )
        } else {
            BackHandler(enabled = selectedSession != null && !searchActive) {
                onSelectSession(null)
            }
            AnimatedContent(
                targetState = selectedSession,
                contentKey = { it?.id },
                transitionSpec = {
                    if (animationsEnabled) {
                        InfinityMotion.sharedAxisX(forward = targetState != null)
                    } else {
                        EnterTransition.None togetherWith ExitTransition.None
                    }
                },
                modifier = Modifier.fillMaxSize(),
                label = "voice_mobile_stage_switch",
            ) { targetSession ->
                if (targetSession != null) {
                    VoiceDetailScreen(
                        session = targetSession,
                        runtime = runtime,
                        platformHost = platformHost,
                        embeddedInMasterDetail = false,
                        onBack = { onSelectSession(null) },
                        onOpenExport = onOpenExport,
                        onOpenHotwordLibrary = {
                            onOpenSettingsSubRoute(VoiceSettingsSubRoute.HOTWORD_LIBRARY)
                        },
                        onOpenVoiceprintLibrary = {
                            onOpenSettingsSubRoute(VoiceSettingsSubRoute.VOICE_LIBRARY)
                        },
                        onSelectSession = { nextId -> onSelectSession(nextId) },
                    )
                } else {
                    VoiceMobileListStage(
                        brandName = runtime.brand.displayName,
                        screenState = screenState,
                        activeSession = activeSession,
                        waveformFlow = controller.waveform,
                        filteredSessions = filteredSessions,
                        selectedFilter = selectedFilter,
                        onSelectFilter = { selectedFilterName = it.name },
                        searchActive = searchActive,
                        searchQuery = searchQuery,
                        searchFocusToken = searchFocusToken,
                        importState = importState,
                        canSwitchInputDevice = inputDevices.isNotEmpty(),
                        canRetryImport = canRetryImport,
                        onSearchActiveChange = onSearchActiveChange,
                        onSearchQueryChange = onSearchQueryChange,
                        onSelectSession = { id -> onSelectSession(id) },
                        onStartNewRecording = onStartNewRecording,
                        onOpenImport = onOpenImport,
                        onOpenSettings = onOpenSettings,
                        onCancelImport = runtime.importPipeline::cancelActiveImport,
                        onDismissImportBanner = runtime.importPipeline::resetState,
                        onRetryImport = onRetryFailedImport,
                        onPauseOrResumeActive = {
                            val active = activeSession ?: return@VoiceMobileListStage
                            if (active.phase == RecordingPhase.Paused) {
                                platformHost.onBeginCapture(active.id)
                            } else {
                                controller.pause()
                            }
                        },
                        onRequestFinishActive = { showFinishConfirm = true },
                        onRequestDiscardActive = { showDiscardConfirm = true },
                        onRequestSwitchInputDevice = { showInputDeviceSheet = true },
                    )
                }
            }
        }
    }

    if (showFinishConfirm && activeSession != null) {
        RecordingConfirm(
            title = RecordingRes.string.recording_finish_question,
            message = stringResource(RecordingRes.string.recording_finish_detail),
            confirm = RecordingRes.string.recording_finish_save,
            dismiss = { showFinishConfirm = false },
            action = {
                showFinishConfirm = false
                platformHost.onFinishCapture()
            },
            cancel = stringResource(RecordingRes.string.recording_return_active),
            icon = Icons.Rounded.Stop,
            note = stringResource(
                if (activeSession.manualEdit) RecordingRes.string.recording_dialog_manual_kept
                else RecordingRes.string.recording_dialog_finish_cleanup,
            ),
        )
    }

    if (showDiscardConfirm && activeSession != null) {
        val detail = stringResource(
            if (screenState.appending) RecordingRes.string.recording_discard_append_detail
            else RecordingRes.string.recording_discard_detail,
        )
        RecordingConfirm(
            title = stringResource(
                if (screenState.appending) RecordingRes.string.recording_discard_append_question
                else RecordingRes.string.recording_discard_question,
            ),
            message = detail,
            confirm = stringResource(
                if (screenState.appending) RecordingRes.string.recording_discard_append
                else RecordingRes.string.recording_discard_all,
            ),
            cancel = stringResource(RecordingRes.string.recording_return_active),
            destructive = true,
            note = if (activeSession.cloudConsent == null) null else stringResource(RecordingRes.string.recording_discard_cloud),
            warning = true,
            action = {
                showDiscardConfirm = false
                platformHost.onDiscardCapture()
            },
            dismiss = { showDiscardConfirm = false },
        )
    }

    if (showInputDeviceSheet && activeSession != null) {
        RecordingInputDeviceSheet(
            devices = inputDevices,
            selectedDeviceId = selectedInputDeviceId,
            onDismiss = { showInputDeviceSheet = false },
            onConfirmAndResume = { chosenId ->
                controller.selectInputDevice(chosenId)
                showInputDeviceSheet = false
                platformHost.onBeginCapture(activeSession.id)
            },
        )
    }
}

@Composable
private fun VoiceMobileListStage(
    brandName: String,
    screenState: RecordingScreenState,
    activeSession: RecordingSession?,
    waveformFlow: kotlinx.coroutines.flow.StateFlow<com.promenar.infinity.recording.RecordingWaveformSamples>,
    filteredSessions: List<VoiceFilteredSession>,
    selectedFilter: VoiceSessionFilter,
    onSelectFilter: (VoiceSessionFilter) -> Unit,
    searchActive: Boolean,
    searchQuery: String,
    searchFocusToken: Int,
    importState: ExternalImportUiState,
    canSwitchInputDevice: Boolean,
    canRetryImport: Boolean,
    onSearchActiveChange: (Boolean) -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onSelectSession: (String) -> Unit,
    onStartNewRecording: () -> Unit,
    onOpenImport: () -> Unit,
    onOpenSettings: () -> Unit,
    onCancelImport: () -> Unit,
    onDismissImportBanner: () -> Unit,
    onRetryImport: () -> Unit,
    onPauseOrResumeActive: () -> Unit,
    onRequestFinishActive: () -> Unit,
    onRequestDiscardActive: () -> Unit,
    onRequestSwitchInputDevice: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val listState = rememberLazyListState()
    val nowMs = remember(filteredSessions.size, searchQuery) { System.currentTimeMillis() }

    LaunchedEffect(searchFocusToken) {
        if (searchFocusToken > 0 && !searchActive) {
            onSearchActiveChange(true)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(scheme.background),
    ) {
        // 顶栏严格复用 InfinitySearchTopBar 实现 +0px 原地单行搜索展开
        CompositionLocalProvider(
            LocalInfinitySettingsLeading provides {
                VoiceBrandGlyph(
                    size = 28.dp,
                    modifier = Modifier.padding(start = 12.dp, end = 4.dp),
                )
            },
        ) {
            InfinitySearchTopBar(
                title = brandName,
                search = InfinityPageSearch(
                    query = searchQuery,
                    active = searchActive,
                    onQueryChange = onSearchQueryChange,
                    onActiveChange = onSearchActiveChange,
                    placeholder = stringResource(Res.string.voice_stage_search_placeholder),
                    fieldTag = "voice_main_search_field",
                ),
                actions = {
                    InfinityIconButton(
                        icon = Icons.Rounded.UploadFile,
                        contentDescription = stringResource(Res.string.voice_stage_import_cd),
                        onClick = onOpenImport,
                        variant = InfinityIconButtonVariant.Ghost,
                        size = InfinityIconButtonSize.Standard,
                    )
                    InfinityIconButton(
                        icon = Icons.Rounded.Settings,
                        contentDescription = stringResource(Res.string.voice_stage_settings_cd),
                        onClick = onOpenSettings,
                        variant = InfinityIconButtonVariant.Ghost,
                        size = InfinityIconButtonSize.Standard,
                    )
                },
            )
        }

        VoiceFilterChipRow(
            selectedFilter = selectedFilter,
            onSelectFilter = onSelectFilter,
            horizontalPadding = InfinitySpacing.ScreenHorizontal,
        )

        Spacer(Modifier.height(12.dp))

        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            val isZeroRecordings = screenState.sessions.isEmpty() &&
                searchQuery.isBlank() &&
                selectedFilter == VoiceSessionFilter.ALL

            if (isZeroRecordings && importState is ExternalImportUiState.Idle && activeSession == null) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = InfinitySpacing.ScreenHorizontal, vertical = 24.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    VoiceEmptyStageCard(
                        desktopDashed = false,
                        onStartNewRecording = onStartNewRecording,
                        onOpenImport = onOpenImport,
                    )
                }
            } else {
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(bottom = 20.dp),
                ) {
                    if (importState !is ExternalImportUiState.Idle) {
                        item(key = "import_progress_banner") {
                            VoiceImportProgressBanner(
                                state = importState,
                                canRetry = canRetryImport,
                                onCancel = onCancelImport,
                                onRetry = onRetryImport,
                                onOpenSession = onSelectSession,
                                onDismiss = onDismissImportBanner,
                                modifier = Modifier.padding(bottom = 14.dp),
                            )
                        }
                    }

                    if (activeSession != null) {
                        item(key = "active_recording_hero") {
                            VoiceActiveRecordingCard(
                                session = activeSession,
                                screenState = screenState,
                                waveformFlow = waveformFlow,
                                canSwitchInputDevice = canSwitchInputDevice,
                                compact = false,
                                onOpenDetail = { onSelectSession(activeSession.id) },
                                onPauseOrResume = onPauseOrResumeActive,
                                onFinish = onRequestFinishActive,
                                onDiscard = onRequestDiscardActive,
                                onSwitchInputDevice = onRequestSwitchInputDevice,
                                modifier = Modifier
                                    .padding(horizontal = InfinitySpacing.ScreenHorizontal)
                                    .padding(bottom = 16.dp),
                            )
                        }
                    }

                    if (filteredSessions.isEmpty()) {
                        item(key = "empty_filtered") {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = InfinitySpacing.ScreenHorizontal, vertical = 48.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = stringResource(Res.string.voice_stage_empty_filtered),
                                    style = InfinityTypography.bodyMedium,
                                    color = scheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    } else if (searchQuery.isNotBlank()) {
                        item(key = "search_matches_section") {
                            ProvideUniformRowHeight(twoLine = true) {
                                InfinitySettingsSection(
                                    title = stringResource(Res.string.voice_stage_section_matches),
                                    trailingHeader = stringResource(
                                        Res.string.voice_stage_match_count,
                                        filteredSessions.size,
                                    ),
                                    headerStartPadding = InfinitySpacing.ScreenHorizontal,
                                ) {
                                    filteredSessions.forEachIndexed { index, entry ->
                                        VoiceHistoryListRow(
                                            entry = entry,
                                            screenState = screenState,
                                            selected = false,
                                            compactDesktop = false,
                                            includeDateInMeta = true,
                                            onClick = { onSelectSession(entry.session.id) },
                                        )
                                        if (index < filteredSessions.lastIndex) {
                                            InfinityGroupDivider()
                                        }
                                    }
                                }
                            }
                        }
                    } else {
                        val buckets = groupVoiceSessionsByDayBucket(filteredSessions, nowMs)
                        buckets.forEach { (bucket, entries) ->
                            item(key = "day_bucket_${bucket.name}") {
                                val bucketTitle = when (bucket) {
                                    VoiceDayBucket.TODAY -> stringResource(Res.string.voice_stage_section_today)
                                    VoiceDayBucket.YESTERDAY -> stringResource(Res.string.voice_stage_section_yesterday)
                                    VoiceDayBucket.EARLIER -> stringResource(Res.string.voice_stage_section_earlier)
                                }
                                val showFullDate = bucket == VoiceDayBucket.EARLIER
                                ProvideUniformRowHeight(twoLine = true) {
                                    InfinitySettingsSection(
                                        title = bucketTitle,
                                        headerStartPadding = InfinitySpacing.ScreenHorizontal,
                                        bottomSpacing = 18.dp,
                                    ) {
                                        entries.forEachIndexed { index, entry ->
                                            VoiceHistoryListRow(
                                                entry = entry,
                                                screenState = screenState,
                                                selected = false,
                                                compactDesktop = false,
                                                includeDateInMeta = showFullDate,
                                                onClick = { onSelectSession(entry.session.id) },
                                            )
                                            if (index < entries.lastIndex) {
                                                InfinityGroupDivider()
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // 手机端底部单手主操作栏（仅在已有历史录音且当前无活跃录制时显示，零空态重复按钮）
        AnimatedVisibility(
            visible = activeSession == null && screenState.sessions.isNotEmpty(),
            enter = InfinityMotion.expandIn,
            exit = InfinityMotion.shrinkOut,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(scheme.background)
                    .windowInsetsPadding(WindowInsets.navigationBars),
            ) {
                HorizontalDivider(thickness = 0.5.dp, color = scheme.outlineVariant.copy(alpha = 0.45f))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = InfinitySpacing.ScreenHorizontal, vertical = 10.dp),
                ) {
                    InfinityButton(
                        text = stringResource(Res.string.voice_stage_new_recording),
                        onClick = onStartNewRecording,
                        variant = InfinityButtonVariant.Primary,
                        size = InfinityButtonSize.Large,
                        icon = Icons.Rounded.Mic,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }
    }
}

@Composable
private fun VoiceWideMasterDetailLayout(
    runtime: VoiceRuntimeGraph,
    platformHost: VoicePlatformHost,
    screenState: RecordingScreenState,
    activeSession: RecordingSession?,
    selectedSession: RecordingSession?,
    filteredSessions: List<VoiceFilteredSession>,
    selectedFilter: VoiceSessionFilter,
    onSelectFilter: (VoiceSessionFilter) -> Unit,
    sidebarExpanded: Boolean,
    searchQuery: String,
    searchFocusToken: Int,
    importState: ExternalImportUiState,
    canSwitchInputDevice: Boolean,
    canRetryImport: Boolean,
    onToggleSidebar: () -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onSearchActiveChange: (Boolean) -> Unit,
    onSelectSession: (String?) -> Unit,
    onStartNewRecording: () -> Unit,
    onOpenImport: () -> Unit,
    onCancelImport: () -> Unit,
    onDismissImportBanner: () -> Unit,
    onRetryImport: () -> Unit,
    onPauseOrResumeActive: () -> Unit,
    onRequestFinishActive: () -> Unit,
    onRequestDiscardActive: () -> Unit,
    onRequestSwitchInputDevice: () -> Unit,
    onOpenExport: (RecordingSession) -> Unit,
    onOpenSettings: () -> Unit,
    onOpenSettingsSubRoute: (VoiceSettingsSubRoute) -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val capabilities = LocalPlatformCapabilities.current
    val animationsEnabled = rememberAnimationsEnabled()
    val sidebarSearchFocus = remember { FocusRequester() }
    val sidebarListState = rememberLazyListState()

    LaunchedEffect(searchFocusToken) {
        if (searchFocusToken > 0 && sidebarExpanded) {
            runCatching { sidebarSearchFocus.requestFocus() }
        }
    }

    val macTrafficLightTopPadding = if (capabilities.supportsNativeMacWindowChrome) 36.dp else 0.dp
    val sideWindowInsets = WindowInsets.systemBars.only(
        WindowInsetsSides.Top + WindowInsetsSides.Bottom + WindowInsetsSides.Start,
    )

    Row(modifier = Modifier.fillMaxSize()) {
        AnimatedVisibility(
            visible = sidebarExpanded,
            enter = if (animationsEnabled) expandHorizontally() + fadeIn() else EnterTransition.None,
            exit = if (animationsEnabled) shrinkHorizontally() + fadeOut() else ExitTransition.None,
        ) {
            Column(
                modifier = Modifier
                    .width(VoiceDesktopSidebarWidth)
                    .fillMaxHeight()
                    .background(scheme.surfaceContainerLowest)
                    .windowInsetsPadding(sideWindowInsets)
                    .padding(top = macTrafficLightTopPadding),
            ) {
                // 侧边栏品牌头与折叠开关
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    VoiceBrandGlyph(size = 26.dp)
                    Text(
                        text = runtime.brand.displayName,
                        style = InfinityTypography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = scheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    InfinityIconButton(
                        icon = Icons.AutoMirrored.Rounded.MenuOpen,
                        contentDescription = stringResource(Res.string.voice_stage_sidebar_collapse_cd),
                        onClick = onToggleSidebar,
                        variant = InfinityIconButtonVariant.Ghost,
                        size = InfinityIconButtonSize.Compact,
                    )
                }

                // 新建录音 + 导入音视频
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    InfinityButton(
                        text = stringResource(Res.string.voice_stage_new_recording),
                        onClick = onStartNewRecording,
                        variant = InfinityButtonVariant.Primary,
                        size = InfinityButtonSize.Compact,
                        icon = Icons.Rounded.Mic,
                        modifier = Modifier.weight(1f),
                    )
                    InfinityIconButton(
                        icon = Icons.Rounded.UploadFile,
                        contentDescription = stringResource(Res.string.voice_stage_import_cd),
                        onClick = onOpenImport,
                        variant = InfinityIconButtonVariant.Surface,
                        size = InfinityIconButtonSize.Compact,
                    )
                }

                Spacer(Modifier.height(6.dp))

                // 就地无边框搜索框（响应 VoiceAppCommand.FocusSearch）
                Box(modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp)) {
                    InfinitySearchBar(
                        value = searchQuery,
                        onValueChange = { next ->
                            onSearchQueryChange(next)
                            onSearchActiveChange(next.isNotEmpty())
                        },
                        placeholder = stringResource(Res.string.voice_stage_search_placeholder),
                        onEscape = {
                            onSearchQueryChange("")
                            onSearchActiveChange(false)
                        },
                        fieldModifier = Modifier.focusRequester(sidebarSearchFocus),
                        borderless = true,
                    )
                }

                Spacer(Modifier.height(10.dp))

                VoiceFilterChipRow(
                    selectedFilter = selectedFilter,
                    onSelectFilter = onSelectFilter,
                    horizontalPadding = 12.dp,
                )

                Spacer(Modifier.height(10.dp))

                if (importState !is ExternalImportUiState.Idle) {
                    VoiceImportProgressBanner(
                        state = importState,
                        canRetry = canRetryImport,
                        onCancel = onCancelImport,
                        onRetry = onRetryImport,
                        onOpenSession = { id -> onSelectSession(id) },
                        onDismiss = onDismissImportBanner,
                        compactSidebar = true,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    )
                }

                if (activeSession != null) {
                    VoiceActiveRecordingCard(
                        session = activeSession,
                        screenState = screenState,
                        waveformFlow = runtime.controller.waveform,
                        canSwitchInputDevice = canSwitchInputDevice,
                        compact = true,
                        onOpenDetail = { onSelectSession(activeSession.id) },
                        onPauseOrResume = onPauseOrResumeActive,
                        onFinish = onRequestFinishActive,
                        onDiscard = onRequestDiscardActive,
                        onSwitchInputDevice = onRequestSwitchInputDevice,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    )
                }

                // 录音会话列表 + 桌面悬浮滚动条
                Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                    if (filteredSessions.isEmpty()) {
                        Box(
                            modifier = Modifier.fillMaxSize().padding(16.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = if (screenState.sessions.isEmpty()) {
                                    stringResource(Res.string.voice_stage_empty_title)
                                } else {
                                    stringResource(Res.string.voice_stage_empty_filtered)
                                },
                                style = InfinityTypography.bodySmall,
                                color = scheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    } else {
                        LazyColumn(
                            state = sidebarListState,
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(vertical = 4.dp),
                        ) {
                            item(key = "sidebar_header_label") {
                                val headerText = if (searchQuery.isNotBlank()) {
                                    stringResource(Res.string.voice_stage_section_matches)
                                } else {
                                    stringResource(Res.string.voice_stage_section_recent)
                                }
                                Text(
                                    text = headerText,
                                    style = InfinityTypography.labelMedium,
                                    color = scheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(start = 14.dp, end = 14.dp, bottom = 4.dp),
                                )
                            }
                            items(
                                items = filteredSessions,
                                key = { it.session.id },
                            ) { entry ->
                                VoiceHistoryListRow(
                                    entry = entry,
                                    screenState = screenState,
                                    selected = selectedSession?.id == entry.session.id,
                                    compactDesktop = true,
                                    includeDateInMeta = true,
                                    onClick = { onSelectSession(entry.session.id) },
                                )
                            }
                        }
                        InfinityVerticalScrollbar(listState = sidebarListState)
                    }
                }

                HorizontalDivider(thickness = 0.5.dp, color = scheme.outlineVariant.copy(alpha = 0.45f))

                // 底部状态与设置栏
                val statusDotColor = scheme.primary.copy(alpha = 0.65f)
                val footerSegments = listOf(
                    stringResource(Res.string.voice_stage_sync_ready),
                    stringResource(Res.string.voice_stage_record_count, screenState.sessions.size),
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Box(Modifier.size(8.dp).clip(CircleShape).background(statusDotColor))
                    InfinityScrollingLine(modifier = Modifier.weight(1f)) {
                        InfinityMetaLine(
                            segments = footerSegments,
                            style = InfinityTypography.labelMedium.copy(fontFeatureSettings = "tnum"),
                            color = scheme.onSurfaceVariant,
                            maxLines = 1,
                        )
                    }
                    InfinityIconButton(
                        icon = Icons.Rounded.Settings,
                        contentDescription = stringResource(Res.string.voice_stage_settings_cd),
                        onClick = onOpenSettings,
                        variant = InfinityIconButtonVariant.Ghost,
                        size = InfinityIconButtonSize.Compact,
                    )
                }
            }
        }

        // 侧边栏折叠态紧凑工具轨：同时为 macOS 原生红绿灯保留 76dp 安全水平宽度
        if (!sidebarExpanded) {
            val collapsedRailWidth = if (capabilities.supportsNativeMacWindowChrome) 76.dp else 52.dp
            Column(
                modifier = Modifier
                    .width(collapsedRailWidth)
                    .fillMaxHeight()
                    .background(scheme.surfaceContainerLowest)
                    .windowInsetsPadding(sideWindowInsets)
                    .padding(top = macTrafficLightTopPadding, bottom = 10.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Spacer(Modifier.height(6.dp))
                InfinityIconButton(
                    icon = Icons.Rounded.Menu,
                    contentDescription = stringResource(Res.string.voice_stage_sidebar_expand_cd),
                    onClick = onToggleSidebar,
                    variant = InfinityIconButtonVariant.Ghost,
                    size = InfinityIconButtonSize.Compact,
                )
                InfinityIconButton(
                    icon = Icons.Rounded.Mic,
                    contentDescription = stringResource(Res.string.voice_stage_new_recording),
                    onClick = onStartNewRecording,
                    variant = InfinityIconButtonVariant.Primary,
                    size = InfinityIconButtonSize.Compact,
                )
                InfinityIconButton(
                    icon = Icons.Rounded.UploadFile,
                    contentDescription = stringResource(Res.string.voice_stage_import_cd),
                    onClick = onOpenImport,
                    variant = InfinityIconButtonVariant.Surface,
                    size = InfinityIconButtonSize.Compact,
                )
                Spacer(Modifier.weight(1f))
                InfinityIconButton(
                    icon = Icons.Rounded.Settings,
                    contentDescription = stringResource(Res.string.voice_stage_settings_cd),
                    onClick = onOpenSettings,
                    variant = InfinityIconButtonVariant.Ghost,
                    size = InfinityIconButtonSize.Compact,
                )
            }
        }

        VerticalDivider(thickness = 0.5.dp, color = scheme.outlineVariant.copy(alpha = 0.45f))

        // 右栏详情或未选中空态舞台
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .background(scheme.background),
        ) {
            if (selectedSession != null) {
                VoiceDetailScreen(
                    session = selectedSession,
                    runtime = runtime,
                    platformHost = platformHost,
                    embeddedInMasterDetail = true,
                    onBack = { onSelectSession(null) },
                    onOpenExport = onOpenExport,
                    onOpenHotwordLibrary = {
                        onOpenSettingsSubRoute(VoiceSettingsSubRoute.HOTWORD_LIBRARY)
                    },
                    onOpenVoiceprintLibrary = {
                        onOpenSettingsSubRoute(VoiceSettingsSubRoute.VOICE_LIBRARY)
                    },
                    onSelectSession = { nextId -> onSelectSession(nextId) },
                )
            } else {
                Box(
                    modifier = Modifier.fillMaxSize().padding(36.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    VoiceEmptyStageCard(
                        desktopDashed = true,
                        onStartNewRecording = onStartNewRecording,
                        onOpenImport = onOpenImport,
                    )
                }
            }
        }
    }
}

@Composable
private fun VoiceFilterChipRow(
    selectedFilter: VoiceSessionFilter,
    onSelectFilter: (VoiceSessionFilter) -> Unit,
    horizontalPadding: Dp,
) {
    val chips = listOf(
        VoiceSessionFilter.ALL to stringResource(Res.string.voice_stage_filter_all),
        VoiceSessionFilter.ORGANIZED to stringResource(Res.string.voice_stage_filter_organized),
        VoiceSessionFilter.PENDING_TRANSCRIPT to stringResource(Res.string.voice_stage_filter_pending),
        VoiceSessionFilter.IMPORTED to stringResource(Res.string.voice_stage_filter_imported),
    )
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = horizontalPadding),
        horizontalArrangement = Arrangement.spacedBy(InfinitySpacing.Small),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        chips.forEach { (filter, label) ->
            InfinityFilterChip(
                selected = filter == selectedFilter,
                onClick = { onSelectFilter(filter) },
                modifier = Modifier.focusProperties { canFocus = false },
                showSelectedCheck = false,
                label = {
                    Text(
                        text = label,
                        maxLines = 1,
                        softWrap = false,
                    )
                },
            )
        }
    }
}

/** 严格等高历史录音行：双行单行锁定 + T2 渐隐横滑，窄屏与 1.3× 大字号下零折行高度漂移。 */
@Composable
private fun VoiceHistoryListRow(
    entry: VoiceFilteredSession,
    screenState: RecordingScreenState,
    selected: Boolean,
    compactDesktop: Boolean,
    includeDateInMeta: Boolean,
    onClick: () -> Unit,
) {
    val session = entry.session
    val scheme = MaterialTheme.colorScheme
    val rowBg = if (selected) scheme.primary.copy(alpha = 0.14f) else Color.Transparent

    val isActivelyRecording = screenState.activeId == session.id
    val isRecognizing = screenState.recognizingId == session.id
    val isOrganizing = screenState.organizingId == session.id || screenState.organizeRun?.sessionId == session.id

    val (statusLabel, statusTone) = when {
        isActivelyRecording && session.phase == RecordingPhase.Paused ->
            stringResource(Res.string.voice_stage_status_paused) to VoiceStatusTone.WARNING
        isActivelyRecording ->
            stringResource(Res.string.voice_stage_status_recording) to VoiceStatusTone.ACTIVE
        isRecognizing ->
            stringResource(Res.string.voice_stage_status_recognizing) to VoiceStatusTone.ACTIVE
        isOrganizing ->
            stringResource(Res.string.voice_stage_status_organizing) to VoiceStatusTone.ACTIVE
        session.organized.isNotBlank() ->
            stringResource(Res.string.voice_stage_status_organized) to VoiceStatusTone.READY
        session.segments.isEmpty() ->
            stringResource(Res.string.voice_stage_status_pending_transcript) to VoiceStatusTone.NEUTRAL
        else ->
            stringResource(Res.string.voice_stage_status_transcribed) to VoiceStatusTone.NEUTRAL
    }

    val timeLabel = formatPlatformAbbrevDateTime(
        millis = session.createdAt,
        includeYear = includeDateInMeta,
    )
    val durationLabel = recordingTimestamp(
        if (isActivelyRecording) screenState.durationMs else session.durationMs,
    )
    val speakerCount = remember(session.segments, session.distinguishSpeakers) {
        if (!session.distinguishSpeakers) 0
        else session.segments.mapNotNull { it.speakerId }.distinct().size
    }

    val trailingMetaTag = when (entry.matchKind) {
        VoiceSearchMatchKind.TITLE -> stringResource(Res.string.voice_stage_match_title)
        VoiceSearchMatchKind.ORGANIZED -> stringResource(Res.string.voice_stage_match_organized)
        VoiceSearchMatchKind.TRANSCRIPT -> stringResource(Res.string.voice_stage_match_transcript)
        VoiceSearchMatchKind.NONE -> when {
            entry.isImported -> stringResource(Res.string.voice_stage_tag_imported)
            speakerCount >= 2 -> stringResource(Res.string.voice_stage_speaker_count, speakerCount)
            else -> null
        }
    }
    val metaSegments = buildList {
        add(timeLabel)
        add(durationLabel)
        if (trailingMetaTag != null) add(trailingMetaTag)
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(
                if (compactDesktop) {
                    Modifier
                        .padding(horizontal = 8.dp, vertical = 2.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(rowBg)
                        .clickable(onClick = onClick)
                        .heightIn(min = 58.dp)
                        .padding(horizontal = 10.dp, vertical = 9.dp)
                } else {
                    Modifier
                        .clickable(onClick = onClick)
                        .heightIn(min = 68.dp)
                        .padding(horizontal = InfinitySpacing.RowHorizontal, vertical = 12.dp)
                },
            ),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            InfinityScrollingLine(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = session.title,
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
        VoiceStatusBadge(
            label = statusLabel,
            tone = statusTone,
        )
    }
}

/** 活跃录音横幅卡：实时声波、`tnum` 计时、暂停/继续/完成/放弃与采集音频设备切换。 */
@Composable
private fun VoiceActiveRecordingCard(
    session: RecordingSession,
    screenState: RecordingScreenState,
    waveformFlow: kotlinx.coroutines.flow.StateFlow<com.promenar.infinity.recording.RecordingWaveformSamples>,
    canSwitchInputDevice: Boolean,
    compact: Boolean,
    onOpenDetail: () -> Unit,
    onPauseOrResume: () -> Unit,
    onFinish: () -> Unit,
    onDiscard: () -> Unit,
    onSwitchInputDevice: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val domain = MaterialTheme.infinityDomainColors
    val accent = scheme.primary
    val isPaused = session.phase == RecordingPhase.Paused
    val isOpening = screenState.opening

    val statusTitle = when {
        isOpening -> stringResource(Res.string.voice_active_opening_title)
        isPaused -> stringResource(Res.string.voice_active_paused_title)
        else -> stringResource(Res.string.voice_active_recording_title)
    }
    val indicatorColor = when {
        isPaused -> domain.signalPending
        else -> domain.signalDown
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clip(if (compact) InfinityShapeTokens.Field else InfinityShapeTokens.ListGroup)
            .clickable(onClick = onOpenDetail),
        shape = if (compact) InfinityShapeTokens.Field else InfinityShapeTokens.ListGroup,
        color = scheme.surfaceContainer,
        border = BorderStroke(0.5.dp, scheme.outlineVariant.copy(alpha = 0.45f)),
    ) {
        Box {
            if (!compact) {
                Canvas(Modifier.matchParentSize()) {
                    clipRect(left = size.width * 0.54f) {
                        val center = Offset(size.width * 0.84f, size.height * 0.55f)
                        rotate(-32f, center) {
                            repeat(10) { index ->
                                val w = (28 + index * 11).dp.toPx()
                                val h = w * 0.64f
                                drawOval(
                                    color = accent.copy(alpha = (0.24f - index * 0.018f).coerceAtLeast(0.04f)),
                                    topLeft = Offset(center.x - w / 2f, center.y - h / 2f),
                                    size = Size(w, h),
                                    style = Stroke(0.8.dp.toPx()),
                                )
                            }
                        }
                    }
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(if (compact) 12.dp else 16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Box(Modifier.size(8.dp).clip(CircleShape).background(indicatorColor))
                    Text(
                        text = statusTitle,
                        style = InfinityTypography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = scheme.onSurface,
                        maxLines = 1,
                        softWrap = false,
                    )
                    Text(
                        text = recordingTimestamp(screenState.durationMs),
                        style = InfinityTypography.labelLarge.copy(
                            fontFeatureSettings = "tnum",
                            fontWeight = FontWeight.Medium,
                        ),
                        color = scheme.primary,
                        maxLines = 1,
                        softWrap = false,
                    )
                    Spacer(Modifier.weight(1f))
                    VoiceMiniLiveWaveform(
                        waveformFlow = waveformFlow,
                        live = !isPaused && !isOpening,
                    )
                }

                InfinityScrollingLine(modifier = Modifier.fillMaxWidth(0.86f)) {
                    Text(
                        text = session.title,
                        style = InfinityTypography.bodySmall,
                        color = scheme.onSurfaceVariant,
                        maxLines = 1,
                        softWrap = false,
                    )
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    InfinityButton(
                        text = if (isPaused) {
                            stringResource(Res.string.voice_active_resume)
                        } else {
                            stringResource(Res.string.voice_active_pause)
                        },
                        onClick = onPauseOrResume,
                        variant = InfinityButtonVariant.Surface,
                        size = InfinityButtonSize.Compact,
                        icon = if (isPaused) Icons.Rounded.PlayArrow else Icons.Rounded.Pause,
                    )
                    InfinityButton(
                        text = stringResource(Res.string.voice_active_finish),
                        onClick = onFinish,
                        variant = InfinityButtonVariant.Primary,
                        size = InfinityButtonSize.Compact,
                        icon = Icons.Rounded.Stop,
                    )
                    if (canSwitchInputDevice) {
                        InfinityButton(
                            text = stringResource(Res.string.voice_active_switch_device),
                            onClick = onSwitchInputDevice,
                            variant = InfinityButtonVariant.Surface,
                            size = InfinityButtonSize.Compact,
                            icon = Icons.Rounded.HeadsetMic,
                        )
                    }
                    if (!compact) {
                        InfinityButton(
                            text = stringResource(Res.string.voice_active_open_detail),
                            onClick = onOpenDetail,
                            variant = InfinityButtonVariant.Subtle,
                            size = InfinityButtonSize.Compact,
                            icon = Icons.Rounded.Mic,
                        )
                    }
                    InfinityIconButton(
                        icon = Icons.Rounded.Delete,
                        contentDescription = stringResource(Res.string.voice_active_discard),
                        onClick = onDiscard,
                        variant = InfinityIconButtonVariant.Ghost,
                        size = InfinityIconButtonSize.Compact,
                    )
                }
            }
        }
    }
}

/**
 * P0-4 外部音视频导入实时进度横幅：
 * 订阅 [VoiceRuntimeGraph.importPipeline] 状态流，展示 `0..100%` `tnum` 进度、取消按钮与失败重试。
 */
@Composable
internal fun VoiceImportProgressBanner(
    state: ExternalImportUiState,
    canRetry: Boolean,
    onCancel: () -> Unit,
    onRetry: () -> Unit,
    onOpenSession: (String) -> Unit,
    onDismiss: () -> Unit,
    compactSidebar: Boolean = false,
    modifier: Modifier = Modifier,
) {
    if (state is ExternalImportUiState.Idle) return

    val scheme = MaterialTheme.colorScheme
    val sourceFileName = when (state) {
        ExternalImportUiState.Idle -> return
        is ExternalImportUiState.Probing -> state.sourceFileName
        is ExternalImportUiState.Transcoding -> state.sourceFileName
        is ExternalImportUiState.Finalizing -> state.sourceFileName
        is ExternalImportUiState.Completed -> state.sourceFileName
        is ExternalImportUiState.Cancelled -> state.sourceFileName
        is ExternalImportUiState.Failed -> state.sourceFileName
    }

    val isRunning = state is ExternalImportUiState.Probing ||
        state is ExternalImportUiState.Transcoding ||
        state is ExternalImportUiState.Finalizing
    val isFailed = state is ExternalImportUiState.Failed

    val cardContent: @Composable () -> Unit = {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = if (compactSidebar) 12.dp else InfinitySpacing.RowHorizontal, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(InfinityShapeTokens.Medium)
                        .background(
                            if (isFailed) scheme.errorContainer.copy(alpha = 0.7f)
                            else scheme.primaryContainer.copy(alpha = 0.65f),
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AudioFile,
                        contentDescription = null,
                        tint = if (isFailed) scheme.onErrorContainer else scheme.primary,
                        modifier = Modifier.size(18.dp),
                    )
                }
                InfinityScrollingLine(modifier = Modifier.weight(1f)) {
                    Text(
                        text = sourceFileName,
                        style = InfinityTypography.titleSmall.copy(fontWeight = FontWeight.Medium),
                        color = scheme.onSurface,
                        maxLines = 1,
                        softWrap = false,
                    )
                }
                if (isRunning) {
                    InfinityIconButton(
                        icon = Icons.Rounded.Close,
                        contentDescription = stringResource(Res.string.voice_import_cancel_cd),
                        onClick = onCancel,
                        variant = InfinityIconButtonVariant.Ghost,
                        size = InfinityIconButtonSize.Compact,
                    )
                } else {
                    InfinityIconButton(
                        icon = Icons.Rounded.Close,
                        contentDescription = stringResource(Res.string.voice_common_close),
                        onClick = onDismiss,
                        variant = InfinityIconButtonVariant.Ghost,
                        size = InfinityIconButtonSize.Compact,
                    )
                }
            }

            when (state) {
                is ExternalImportUiState.Probing -> {
                    Text(
                        text = stringResource(Res.string.voice_import_probing),
                        style = InfinityTypography.bodySmall,
                        color = scheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    InfinityLinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                }

                is ExternalImportUiState.Transcoding -> {
                    val segments = buildList {
                        add(stringResource(Res.string.voice_import_transcoding))
                        if (state.totalMs > 0L) {
                            add("${recordingTimestamp(state.decodedMs)} / ${recordingTimestamp(state.totalMs)}")
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        InfinityMetaLine(
                            segments = segments,
                            style = InfinityTypography.bodySmall.copy(fontFeatureSettings = "tnum"),
                            color = scheme.onSurfaceVariant,
                            maxLines = 1,
                            modifier = Modifier.weight(1f),
                        )
                        Text(
                            text = "${state.progressPercent}%",
                            style = InfinityTypography.labelLarge.copy(
                                fontFeatureSettings = "tnum",
                                fontWeight = FontWeight.SemiBold,
                            ),
                            color = scheme.primary,
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                    InfinityLinearProgressIndicator(
                        progress = { state.fraction },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }

                is ExternalImportUiState.Finalizing -> {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = stringResource(Res.string.voice_import_finalizing),
                            style = InfinityTypography.bodySmall,
                            color = scheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = "100%",
                            style = InfinityTypography.labelLarge.copy(
                                fontFeatureSettings = "tnum",
                                fontWeight = FontWeight.SemiBold,
                            ),
                            color = scheme.primary,
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                    InfinityLinearProgressIndicator(
                        progress = { 1f },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }

                is ExternalImportUiState.Completed -> {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        InfinityMetaLine(
                            segments = listOf(
                                stringResource(Res.string.voice_import_completed),
                                recordingTimestamp(state.durationMs),
                            ),
                            style = InfinityTypography.bodySmall.copy(fontFeatureSettings = "tnum"),
                            color = scheme.primary,
                            maxLines = 1,
                            modifier = Modifier.weight(1f),
                        )
                        InfinityButton(
                            text = stringResource(Res.string.voice_import_open_session),
                            onClick = {
                                onOpenSession(state.session.id)
                                onDismiss()
                            },
                            variant = InfinityButtonVariant.Surface,
                            size = InfinityButtonSize.Compact,
                        )
                    }
                }

                is ExternalImportUiState.Cancelled -> {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = stringResource(Res.string.voice_import_cancelled),
                            style = InfinityTypography.bodySmall,
                            color = scheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        if (canRetry) {
                            InfinityButton(
                                text = stringResource(Res.string.voice_common_retry),
                                onClick = onRetry,
                                variant = InfinityButtonVariant.Surface,
                                size = InfinityButtonSize.Compact,
                                icon = Icons.Rounded.Refresh,
                            )
                        }
                    }
                }

                is ExternalImportUiState.Failed -> {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        InfinityScrollingLine(modifier = Modifier.weight(1f)) {
                            Text(
                                text = state.message.ifBlank { stringResource(Res.string.voice_import_failed) },
                                style = InfinityTypography.bodySmall,
                                color = scheme.error,
                                maxLines = 1,
                                softWrap = false,
                            )
                        }
                        if (canRetry) {
                            InfinityButton(
                                text = stringResource(Res.string.voice_common_retry),
                                onClick = onRetry,
                                variant = InfinityButtonVariant.Surface,
                                size = InfinityButtonSize.Compact,
                                icon = Icons.Rounded.Refresh,
                            )
                        }
                    }
                }

                ExternalImportUiState.Idle -> Unit
            }
        }
    }

    if (compactSidebar) {
        BettboxListGroup(modifier = modifier.fillMaxWidth()) {
            cardContent()
        }
    } else {
        InfinitySettingsSection(
            title = stringResource(Res.string.voice_import_banner_section),
            headerStartPadding = InfinitySpacing.ScreenHorizontal,
            bottomSpacing = 4.dp,
            modifier = modifier,
        ) {
            cardContent()
        }
    }
}

/** 零录音/未选中空态舞台卡：纯矢量麦克风图形 + 「开始录音」主按钮 + 「导入音视频」次按钮。 */
@Composable
private fun VoiceEmptyStageCard(
    desktopDashed: Boolean,
    onStartNewRecording: () -> Unit,
    onOpenImport: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val dashColor = scheme.outlineVariant.copy(alpha = 0.85f)

    Box(
        modifier = modifier
            .widthIn(max = 460.dp)
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(if (desktopDashed) scheme.surfaceContainerLowest else scheme.surfaceContainerLow),
    ) {
        if (desktopDashed) {
            Canvas(modifier = Modifier.matchParentSize()) {
                drawRoundRect(
                    color = dashColor,
                    style = Stroke(
                        width = 1.25.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 10f), 0f),
                    ),
                    cornerRadius = CornerRadius(20.dp.toPx(), 20.dp.toPx()),
                )
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 28.dp, vertical = 38.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(CircleShape)
                    .background(scheme.primaryContainer.copy(alpha = 0.65f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Mic,
                    contentDescription = null,
                    tint = scheme.primary,
                    modifier = Modifier.size(28.dp),
                )
            }
            Text(
                text = if (desktopDashed) {
                    stringResource(Res.string.voice_stage_empty_desktop_title)
                } else {
                    stringResource(Res.string.voice_stage_empty_title)
                },
                style = InfinityTypography.headlineMedium.copy(fontSize = 18.sp, lineHeight = 26.sp),
                color = scheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            InfinityScrollingLine {
                InfinityMetaLine(
                    segments = VOICE_IMPORT_FORMAT_LABELS,
                    style = InfinityTypography.bodySmall,
                    color = scheme.onSurfaceVariant,
                    maxLines = 1,
                )
            }
            Spacer(Modifier.height(4.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                InfinityButton(
                    text = stringResource(Res.string.voice_stage_new_recording),
                    onClick = onStartNewRecording,
                    variant = InfinityButtonVariant.Primary,
                    size = InfinityButtonSize.Standard,
                    icon = Icons.Rounded.Mic,
                )
                InfinityButton(
                    text = stringResource(Res.string.voice_stage_import_media),
                    onClick = onOpenImport,
                    variant = InfinityButtonVariant.Surface,
                    size = InfinityButtonSize.Standard,
                    icon = Icons.Rounded.UploadFile,
                )
            }
        }
    }
}
