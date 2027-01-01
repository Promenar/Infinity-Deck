@file:OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)

package com.promenar.infinity.ui.story

import com.promenar.infinity.ui.common.InfinityNoticeSource
import com.promenar.infinity.ui.theme.InfinityPureBlack
import com.promenar.infinity.platform.LocalPlatformCapabilities
import androidx.compose.ui.backhandler.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterExitState
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.ImageNotSupported
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.promenar.infinity.data.local.db.entity.AgentEntity
import com.promenar.infinity.data.mediagen.cloud.ProviderCloudMediaModelSource
import com.promenar.infinity.data.story.access.key
import com.promenar.infinity.data.story.catalog.StoryCastProposalKind
import com.promenar.infinity.data.story.catalog.StoryCastProposalPayload
import com.promenar.infinity.data.story.catalog.StoryExternalKnowledgeConfig
import com.promenar.infinity.data.story.catalog.StoryMood
import com.promenar.infinity.data.story.catalog.StoryOpaquePortraitScenePolicy
import com.promenar.infinity.data.story.catalog.StoryParticipantDraft
import com.promenar.infinity.data.story.catalog.StoryParticipantPatch
import com.promenar.infinity.data.story.catalog.StoryPerspective
import com.promenar.infinity.data.story.catalog.StoryPlayerInputMode
import com.promenar.infinity.data.story.catalog.StoryPortraitAsset
import com.promenar.infinity.data.story.catalog.StoryPortraitDisplayMode
import com.promenar.infinity.data.story.catalog.StoryRoomScenario
import com.promenar.infinity.data.story.catalog.StoryRoomStudioConfig
import com.promenar.infinity.data.story.catalog.StorySceneBackdropMode
import com.promenar.infinity.data.story.catalog.StorySceneScrimLevel
import com.promenar.infinity.data.story.catalog.StoryScheduling
import com.promenar.infinity.data.story.catalog.StoryStageMediaKind
import com.promenar.infinity.data.story.catalog.StoryStageMediaPayload
import com.promenar.infinity.data.story.catalog.StoryStageMediaPurpose
import com.promenar.infinity.data.story.catalog.StoryStageMediaStatus
import com.promenar.infinity.data.story.catalog.StoryMediaSuggestionPayload
import com.promenar.infinity.data.story.catalog.effectivePortraitManifest
import com.promenar.infinity.data.story.catalog.effectivePortraitOverrideManifest
import com.promenar.infinity.data.story.catalog.isActiveOnBranch
import com.promenar.infinity.data.story.catalog.manifest
import com.promenar.infinity.data.story.catalog.portraitDisplayModeOverride
import com.promenar.infinity.data.story.catalog.profile
import com.promenar.infinity.data.story.catalog.resolvePortrait
import com.promenar.infinity.data.story.catalog.roomPortraitOverride
import com.promenar.infinity.data.story.catalog.roomPortraitOverrideLabel
import com.promenar.infinity.data.story.external.StoryExternalChapterItem
import com.promenar.infinity.data.story.external.StoryExternalCollectionCandidate
import com.promenar.infinity.data.story.external.StoryExternalFileCandidate
import com.promenar.infinity.data.story.orchestration.StoryChapterBookmarkItem
import com.promenar.infinity.data.story.orchestration.StoryLiveStage
import com.promenar.infinity.data.story.orchestration.MAX_SYNC_SEGMENTS
import com.promenar.infinity.data.story.orchestration.StoryOrchestratorPhase
import com.promenar.infinity.data.story.orchestration.StoryQuickChoice
import com.promenar.infinity.data.story.orchestration.StoryRecoverableFailure
import com.promenar.infinity.data.story.orchestration.StoryTimelineItem
import com.promenar.infinity.data.story.relation.StoryRelationUpdate
import com.promenar.infinity.data.story.state.StoryStateFieldVisibility
import com.promenar.infinity.data.story.state.StoryStateRule
import com.promenar.infinity.data.story.state.StoryStateTarget
import com.promenar.infinity.data.story.storage.SessionParticipantEntity
import com.promenar.infinity.data.story.storage.SessionSceneAssetEntity
import com.promenar.infinity.data.story.studio.TheaterChapterCompileRequest
import com.promenar.infinity.desktop.dragdrop.DesktopTheaterDropPlan
import com.promenar.infinity.desktop.dragdrop.appendDroppedPathsToDraft
import com.promenar.infinity.desktop.dragdrop.classifyDesktopTheaterDrop
import com.promenar.infinity.domain.generation.GenerationFailureCode
import com.promenar.infinity.resources.theater_cast_archived_notice
import com.promenar.infinity.resources.theater_cast_proposal_applied_absent
import com.promenar.infinity.resources.theater_cast_proposal_applied_archive
import com.promenar.infinity.resources.theater_cast_proposal_applied_join
import com.promenar.infinity.resources.theater_cast_proposal_applied_profile
import com.promenar.infinity.resources.theater_cast_saved_to_library_notice
import com.promenar.infinity.resources.theater_cast_unarchived_notice
import com.promenar.infinity.resources.desktop_drop_notice_paths_pasted
import com.promenar.infinity.resources.desktop_drop_notice_unsupported
import com.promenar.infinity.resources.desktop_drop_pill_browser_image
import com.promenar.infinity.resources.desktop_drop_pill_files
import com.promenar.infinity.resources.desktop_drop_pill_folders
import com.promenar.infinity.resources.desktop_drop_pill_regular_images
import com.promenar.infinity.resources.desktop_drop_theater_hub_hint
import com.promenar.infinity.resources.desktop_drop_theater_hub_title
import com.promenar.infinity.resources.desktop_drop_theater_regular_image_hint
import com.promenar.infinity.resources.desktop_drop_theater_regular_image_notice
import com.promenar.infinity.resources.desktop_drop_theater_regular_image_title
import com.promenar.infinity.resources.desktop_drop_theater_stage_hint
import com.promenar.infinity.resources.desktop_drop_theater_stage_title
import com.promenar.infinity.ui.common.DesktopDropOverlay
import com.promenar.infinity.ui.common.DesktopDropOverlayPill
import com.promenar.infinity.ui.common.DesktopDropPreview
import com.promenar.infinity.ui.common.RegisterDesktopDropTarget
import com.promenar.infinity.domain.generation.GenerationRetry
import com.promenar.infinity.ui.chat.ChatAutoFollowPolicy
import com.promenar.infinity.ui.chat.ChatAutoFollowResumeTolerance
import com.promenar.infinity.ui.chat.ChatAutoFollowState
import com.promenar.infinity.ui.chat.ChatComposerHeightCache
import com.promenar.infinity.ui.chat.ChatGeneratingExtraBottom
import com.promenar.infinity.ui.chat.ChatItemKind
import com.promenar.infinity.ui.chat.ChatReadAloudUiState
import com.promenar.infinity.ui.chat.ChatSkeleton
import com.promenar.infinity.ui.chat.ComposerIslandHorizontalPadding
import com.promenar.infinity.ui.chat.HISTORY_WINDOW_HEADER_KEY
import com.promenar.infinity.ui.chat.HistoryWindowHeader
import com.promenar.infinity.ui.chat.LocalComposerBackdrop
import com.promenar.infinity.ui.chat.MessageTextSelectionSheet
import com.promenar.infinity.ui.chat.SpeechOverride
import com.promenar.infinity.ui.chat.TimelineAutoLoadOlderEffect
import com.promenar.infinity.ui.chat.TimelinePrependAnchorEffect
import com.promenar.infinity.ui.chat.chatComposerInsets
import com.promenar.infinity.ui.chat.chatItemSpacing
import com.promenar.infinity.ui.chat.composerBackdropSource
import com.promenar.infinity.ui.chat.computeScrollIntoViewDelta
import com.promenar.infinity.ui.chat.inspectorStripDrag
import com.promenar.infinity.ui.chat.rememberChatReadAloudController
import com.promenar.infinity.ui.chat.rememberTimelineAutoFollowConnection
import com.promenar.infinity.ui.common.InfinityButton
import com.promenar.infinity.ui.common.InfinityButtonSize
import com.promenar.infinity.ui.common.InfinityButtonVariant
import com.promenar.infinity.ui.common.InfinityConfirmDialog
import com.promenar.infinity.ui.common.InfinityFloatingActionButton
import com.promenar.infinity.ui.common.InfinityInspectorGutter
import com.promenar.infinity.ui.common.InfinityInspectorPlacement
import com.promenar.infinity.ui.common.InfinityInspectorWidth
import com.promenar.infinity.ui.common.InfinityNoticeAction
import com.promenar.infinity.ui.common.InfinityNoticeSeverity
import com.promenar.infinity.ui.common.InfinitySurfaceMood
import com.promenar.infinity.ui.common.InfinityTextField
import com.promenar.infinity.ui.common.LocalInfinityInspectorLayout
import com.promenar.infinity.ui.common.LocalInfinityNoticeController
import com.promenar.infinity.ui.common.LocalInfinitySurfaceMood
import com.promenar.infinity.ui.common.ReportInfinityNoticeHorizontalClearance
import com.promenar.infinity.ui.common.infinityInspectorCanDock
import com.promenar.infinity.ui.common.infinityInspectorPlacement
import com.promenar.infinity.ui.common.infinityInspectorStripInset
import com.promenar.infinity.ui.common.infinityInspectorWidth
import com.promenar.infinity.ui.common.motion.GenerationMotionPhase
import com.promenar.infinity.ui.common.motion.LocalGenerationMotion
import com.promenar.infinity.ui.common.motion.TokenMotionInput
import com.promenar.infinity.ui.common.motion.rememberGenerationMotion
import com.promenar.infinity.ui.common.network.rememberAnimationsEnabled
import com.promenar.infinity.ui.common.rememberBackdropSource
import com.promenar.infinity.ui.theme.ComposerSurfaceStyle
import com.promenar.infinity.ui.common.InfinitySwitch
import com.promenar.infinity.ui.theme.InfinityMotion
import com.promenar.infinity.ui.theme.InfinityShapeTokens
import com.promenar.infinity.ui.theme.InfinityTypography
import com.promenar.infinity.ui.theme.InfinitySpacing
import com.promenar.infinity.ui.theme.LocalInfinityMotionStyles
import com.promenar.infinity.ui.theme.TouchLockUnlock
import com.promenar.infinity.ui.theme.infinityDomainColors
import com.promenar.infinity.ui.wallpaper.ChatWallpaperLayer
import com.promenar.infinity.ui.wallpaper.LocalChatWallpaperConfig
import java.io.File
import java.util.WeakHashMap
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.abs
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import com.promenar.infinity.resources.Res
import com.promenar.infinity.resources.chat_cd_scroll_bottom
import com.promenar.infinity.resources.chat_copy_success
import com.promenar.infinity.resources.chat_inspector_collapse
import com.promenar.infinity.resources.chat_inspector_restore_width
import com.promenar.infinity.resources.history_window_load_older_theater
import com.promenar.infinity.resources.history_window_loading_older
import com.promenar.infinity.resources.history_window_remaining_count
import com.promenar.infinity.resources.theater_action_delete
import com.promenar.infinity.resources.theater_bookmarks_created_notice
import com.promenar.infinity.resources.theater_bookmarks_default_act
import com.promenar.infinity.resources.theater_bookmarks_deleted_notice
import com.promenar.infinity.resources.theater_bookmarks_restored_notice
import com.promenar.infinity.resources.theater_bookmarks_updated_notice
import com.promenar.infinity.resources.theater_chapter_compile_dispatched
import com.promenar.infinity.resources.theater_clone_open_action
import com.promenar.infinity.resources.theater_clone_success_notice
import com.promenar.infinity.resources.theater_scene_cast_saved_notice
import com.promenar.infinity.resources.theater_delete_room_message
import com.promenar.infinity.resources.theater_delete_room_studio_desc
import com.promenar.infinity.resources.theater_delete_room_studio_toggle
import com.promenar.infinity.resources.theater_delete_room_title
import com.promenar.infinity.resources.theater_ext_saved_notice
import com.promenar.infinity.resources.theater_host_display_name
import com.promenar.infinity.resources.theater_msg_delete_message
import com.promenar.infinity.resources.theater_msg_delete_title
import com.promenar.infinity.resources.theater_msg_deleted_notice
import com.promenar.infinity.resources.theater_msg_edited_notice
import com.promenar.infinity.resources.theater_portrait_exit_clear_view
import com.promenar.infinity.resources.theater_portrait_override_cleared_notice
import com.promenar.infinity.resources.theater_portrait_override_saved_notice
import com.promenar.infinity.resources.theater_private_settle_started
import com.promenar.infinity.resources.theater_quick_choice_prefilled
import com.promenar.infinity.resources.theater_recovery_retry_action
import com.promenar.infinity.resources.theater_relations_saved_notice
import com.promenar.infinity.resources.theater_rename_room_confirm
import com.promenar.infinity.resources.theater_rename_room_hint
import com.promenar.infinity.resources.theater_rename_room_label
import com.promenar.infinity.resources.theater_rename_room_title
import com.promenar.infinity.resources.theater_reset_success_notice
import com.promenar.infinity.resources.theater_room_empty_stage
import com.promenar.infinity.resources.theater_room_lorebook_bound
import com.promenar.infinity.resources.theater_room_lorebook_refreshed
import com.promenar.infinity.resources.theater_room_lorebook_unbound
import com.promenar.infinity.resources.theater_room_player_saved
import com.promenar.infinity.resources.theater_rules_deleted_notice
import com.promenar.infinity.resources.theater_rules_saved_notice
import com.promenar.infinity.resources.theater_rundock_actor_speaking
import com.promenar.infinity.resources.theater_rundock_actor_tools
import com.promenar.infinity.resources.theater_rundock_compacting
import com.promenar.infinity.resources.theater_rundock_expanding_intent
import com.promenar.infinity.resources.theater_rundock_host_planning
import com.promenar.infinity.resources.theater_rundock_host_settlement
import com.promenar.infinity.resources.theater_rundock_narrator
import com.promenar.infinity.resources.theater_rundock_preparing
import com.promenar.infinity.resources.theater_rundock_retrying
import com.promenar.infinity.resources.theater_scenario_saved_notice
import com.promenar.infinity.resources.theater_seat_saved_notice
import com.promenar.infinity.resources.theater_state_field_added
import com.promenar.infinity.resources.theater_state_field_deleted
import com.promenar.infinity.resources.theater_state_field_saved
import com.promenar.infinity.resources.theater_state_narrow_npc_done
import com.promenar.infinity.resources.theater_state_perm_saved
import com.promenar.infinity.resources.theater_studio_dispatched_notice
import com.promenar.infinity.resources.theater_studio_export_done
import com.promenar.infinity.resources.theater_studio_scene_saved_notice
import com.promenar.infinity.resources.theater_sync_delete_message
import com.promenar.infinity.resources.theater_sync_delete_title
import com.promenar.infinity.resources.theater_sync_queue_blocked_trigger
import com.promenar.infinity.resources.theater_sync_queue_limit_notice
import com.promenar.infinity.resources.theater_title
import com.promenar.infinity.resources.theater_unlock_dialog_confirm
import com.promenar.infinity.resources.theater_unlock_dialog_message
import com.promenar.infinity.resources.theater_unlock_dialog_title
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import org.jetbrains.compose.resources.getString

private val TheaterItemFadeIn = tween<Float>(InfinityMotion.DurationMedium, easing = InfinityMotion.EmphasizedDecelerate)
private val TheaterItemFadeOut = tween<Float>(InfinityMotion.DurationFadeOut, easing = FastOutLinearInEasing)

internal fun storyGenerationMotionPhase(phase: StoryOrchestratorPhase): GenerationMotionPhase? = when (phase) {
    StoryOrchestratorPhase.IDLE -> null
    StoryOrchestratorPhase.ACQUIRING,
    StoryOrchestratorPhase.PLANNING,
    StoryOrchestratorPhase.BUILDING_CONTEXT,
    StoryOrchestratorPhase.COMMITTING,
    StoryOrchestratorPhase.CANCELLING -> GenerationMotionPhase.WAIT
    StoryOrchestratorPhase.STREAMING -> GenerationMotionPhase.STREAM
    StoryOrchestratorPhase.EXECUTING_TOOLS -> GenerationMotionPhase.TOOL
}

@Composable
internal expect fun TheaterStagePetOverlay(
    islandBounds: Rect,
    phase: StoryOrchestratorPhase,
    contentLength: Int,
    modelId: String?,
    sessionId: String?,
    emptySession: Boolean,
    sessionTitle: String?,
    startedAt: Long?,
)

@Composable
internal fun TheaterRoomRoute(
    sessionId: String,
    onNavigateBack: () -> Unit,
    onOpenDefaultModels: () -> Unit,
    showBackButton: Boolean = true,
    embeddedInWidePane: Boolean = false,
    listPaneExpanded: Boolean? = null,
    onToggleListPane: (() -> Unit)? = null,
    onOpenRoom: ((String) -> Unit)? = null,
) {
    val host = rememberPlatformTheaterHost()
    val routeScope = rememberCoroutineScope()
    val vm: TheaterRoomViewModel = viewModel(
        key = "theater-room-$sessionId",
        factory = TheaterRoomViewModel.factory(host, sessionId),
    )
    val state by vm.uiState.collectAsState()
    val themePrefs by host.themePreferencesFlow.collectAsState()
    val notice = LocalInfinityNoticeController.current
    val readAloud = rememberChatReadAloudController(
        sessionId = sessionId,
        providerManager = host.providerManager,
        cloudModels = remember(host.providerManager) { ProviderCloudMediaModelSource(host.providerManager) },
        backend = host.readAloudBackend,
        noticeController = { notice },
        onOpenDefaultModels = onOpenDefaultModels,
    )

    val visibleIds = remember(state.snapshot?.timeline) {
        state.snapshot?.timeline.orEmpty()
            .filterIsInstance<StoryTimelineItem.Visible>()
            .mapTo(hashSetOf()) { it.messageId }
    }
    LaunchedEffect(visibleIds) {
        readAloud.onVisibilityNarrowed(visibleIds)
    }

    val showInfo: (String) -> Unit = { msg ->
        notice?.show(InfinityNoticeSeverity.INFO, msg, source = InfinityNoticeSource.THEATER)
    }
    val showError: (String) -> Unit = { msg ->
        notice?.show(InfinityNoticeSeverity.ERROR, msg, source = InfinityNoticeSource.THEATER)
    }
    val showSuccess: (String) -> Unit = { msg ->
        notice?.show(InfinityNoticeSeverity.SUCCESS, msg, source = InfinityNoticeSource.THEATER)
    }
    val showSuccessRes: (StringResource) -> Unit = { res ->
        routeScope.launch { showSuccess(getString(res)) }
    }
    val showSuccessResArg: (StringResource, Any) -> Unit = { res, arg ->
        routeScope.launch { showSuccess(getString(res, arg)) }
    }
    val showInfoRes: (StringResource) -> Unit = { res ->
        routeScope.launch { showInfo(getString(res)) }
    }
    val blockedQueueNoticeText = stringResource(Res.string.theater_sync_queue_blocked_trigger)
    val syncQueueLimitNoticeText = stringResource(Res.string.theater_sync_queue_limit_notice, MAX_SYNC_SEGMENTS)

    LaunchedEffect(state.liveState.errorSeq, state.liveState.lastError) {
        val err = state.liveState.lastError
        if (!err.isNullOrBlank()) {
            val retryAction = if (state.liveState.recoverableFailure != null) {
                InfinityNoticeAction(
                    label = getString(Res.string.theater_recovery_retry_action),
                    onClick = { vm.retryFailedTurn(showError) },
                )
            } else {
                null
            }
            notice?.show(
                severity = InfinityNoticeSeverity.ERROR,
                message = err,
                action = retryAction,
                source = InfinityNoticeSource.THEATER,
            )
            vm.consumeError()
        }
    }

    val cardDropImporter = LocalTheaterCardDropImporter.current
    val latestStageDraft by rememberUpdatedState(state.draftText)
    var stageDropPreview by remember(sessionId) { mutableStateOf<DesktopDropPreview?>(null) }

    RegisterDesktopDropTarget(
        enabled = true,
        priority = 15,
        onDragChanged = { stageDropPreview = it },
        onDrop = { droppedFiles ->
            routeScope.launch {
                val plan = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                    classifyDesktopTheaterDrop(droppedFiles, acceptsPortraitDrop = false)
                }
                var handled = false
                if (plan.folderPathsToPaste.isNotEmpty()) {
                    vm.setDraftText(appendDroppedPathsToDraft(latestStageDraft, plan.folderPathsToPaste))
                    showSuccess(getString(Res.string.desktop_drop_notice_paths_pasted, plan.folderPathsToPaste.size))
                    handled = true
                }
                val importFiles = plan.characterCardPngFiles + plan.characterOrLoreJsonFiles
                if (importFiles.isNotEmpty() && cardDropImporter != null) {
                    cardDropImporter(importFiles)
                    handled = true
                }
                if (!handled && plan.regularImageFiles.isNotEmpty()) {
                    notice?.show(InfinityNoticeSeverity.INFO, getString(Res.string.desktop_drop_theater_regular_image_notice), source = InfinityNoticeSource.THEATER)
                    handled = true
                }
                if (!handled) {
                    notice?.show(InfinityNoticeSeverity.WARNING, getString(Res.string.desktop_drop_notice_unsupported), source = InfinityNoticeSource.THEATER)
                }
            }
            true
        },
    )

    CompositionLocalProvider(LocalInfinitySurfaceMood provides InfinitySurfaceMood.Obsidian) {
        Box(modifier = Modifier.fillMaxSize()) {
        TheaterStageScreen(
            roomSessionId = sessionId,
            inspectorPreferenceStore = host.inspectorPreferenceStore,
            state = state,
            readAloudState = readAloud.uiState,
            touchLockUnlock = themePrefs.touchLockUnlock,
            showBackButton = showBackButton,
            listPaneExpanded = listPaneExpanded,
            onToggleListPane = onToggleListPane,
            onNavigateBack = onNavigateBack,
            onDraftChange = vm::setDraftText,
            onModeChange = vm::setComposerMode,
            onToggleNarratorAutoRelay = vm::toggleNarratorAutoRelay,
            onToggleInputMode = { vm.toggleInputMode(showError) },
            onTogglePrivateTarget = vm::togglePrivateTarget,
            onToggleSettleWorldEffects = vm::toggleSettleWorldEffects,
            onCueActor = {
                vm.onCueActorClicked(
                    participantId = it,
                    onError = { msg ->
                        if (msg == blockedQueueNoticeText) showInfo(msg)
                        else showError(msg)
                    },
                    blockedQueueMessage = blockedQueueNoticeText,
                )
            },
            onTriggerNarratorAdvance = {
                vm.triggerNarratorAdvance(
                    onError = { msg ->
                        if (msg == blockedQueueNoticeText) showInfo(msg)
                        else showError(msg)
                    },
                    blockedQueueMessage = blockedQueueNoticeText,
                )
            },
            onEnqueueSyncAction = {
                vm.enqueueDraftToSyncQueue(
                    limitMessage = syncQueueLimitNoticeText,
                    onError = showInfo,
                )
            },
            onEditQueuedSyncAction = vm::popSyncActionToDraft,
            onRemoveQueuedSyncAction = vm::removeQueuedSyncAction,
            onClearQueuedSyncActions = vm::clearQueuedSyncActions,
            onReplaceQueuedSyncActions = vm::replaceQueuedSyncActions,
            onSendSyncTurnFromSheet = { actions -> vm.sendSyncTurnFromSheet(actions, showError) },
            onEditAndRegenerateSyncTurn = { rootId, actions ->
                vm.editAndRegenerateSyncTurn(rootId, actions, showError)
            },
            onCompactContextNow = {
                vm.compactContextNow(
                    onResult = showSuccess,
                    onError = showError,
                )
            },
            onRenameRoom = { newTitle -> vm.renameRoom(newTitle, showError) },
            onSend = { vm.send(showError) },
            onCancelRun = vm::cancelRun,
            onRetryFailedTurn = { vm.retryFailedTurn(showError) },
            onDismissFailedTurn = vm::dismissFailedTurn,
            onCopyMessage = { text ->
                host.copyToClipboard(text)
                showSuccessRes(Res.string.chat_copy_success)
            },
            onReadAloud = { item ->
                readAloud.toggleStory(
                    messageId = item.messageId,
                    rawBodyMarkdown = item.content,
                    authorized = true,
                    isSecretDiceOnly = false,
                    speechOverride = item.speechOverride?.let { SpeechOverride(it.speechModelId, it.voiceId) },
                )
            },
            onReroll = { vm.reroll(it, showError) },
            onDeleteMessage = { msgId ->
                vm.deleteMessage(
                    messageId = msgId,
                    onSuccess = { showSuccessRes(Res.string.theater_msg_deleted_notice) },
                    onError = showError,
                )
            },
            onEditMessage = { msgId, newContent ->
                vm.editMessage(
                    messageId = msgId,
                    newContent = newContent,
                    onSuccess = { showSuccessRes(Res.string.theater_msg_edited_notice) },
                    onError = showError,
                )
            },
            onEditAndRegeneratePlayer = { msgId, newContent, expandIntent ->
                vm.editAndRegeneratePlayerMessage(msgId, newContent, showError, expandIntent = expandIntent)
            },
            onRegenerateFromPlayer = { msgId ->
                vm.regenerateFromPlayerMessage(msgId, showError)
            },
            onSettleWorldEffects = { msgId ->
                vm.settlePrivateWorldEffects(
                    sourceMessageId = msgId,
                    onSuccess = { showSuccessRes(Res.string.theater_private_settle_started) },
                    onError = showError,
                )
            },
            onSwitchBranch = { vm.switchBranch(it, showError) },
            onSwitchPerspective = { vm.setPerspective(it, showError) },
            onConcludeAndUnlock = { vm.concludeAndUnlock(showError) },
            onUpdateRoomSettings = { sched, cap, backstage, selfWrite ->
                vm.updateRoomSettings(sched, cap, backstage, selfWrite, showError)
            },
            onTogglePresence = { id, present, note -> vm.setParticipantPresence(id, present, note, showError) },
            onUpdateParticipantInRoom = { id, patch, writeBack, onDone ->
                vm.updateParticipantInRoom(
                    participantId = id,
                    patch = patch,
                    writeBackToLibrary = writeBack,
                    onSuccess = { name ->
                        showSuccessResArg(Res.string.theater_seat_saved_notice, name)
                        onDone()
                    },
                    onError = showError,
                )
            },
            onRemoveParticipant = { id -> vm.removeParticipant(id, showError) },
            onArchiveParticipant = { id, reason ->
                vm.archiveParticipant(
                    participantId = id,
                    reason = reason,
                    onSuccess = { name -> showSuccessResArg(Res.string.theater_cast_archived_notice, name) },
                    onError = showError,
                )
            },
            onUnarchiveParticipant = { id ->
                vm.unarchiveParticipant(
                    participantId = id,
                    onSuccess = { name -> showSuccessResArg(Res.string.theater_cast_unarchived_notice, name) },
                    onError = showError,
                )
            },
            onSaveRoomActorToLibrary = { id ->
                vm.saveRoomActorToLibrary(
                    participantId = id,
                    onSuccess = { name -> showSuccessResArg(Res.string.theater_cast_saved_to_library_notice, name) },
                    onError = showError,
                )
            },
            onAddCharacter = { cardId -> vm.addCharacterFromLibrary(cardId, onError = showError) },
            onAddGuestAgent = { agent -> vm.addGuestAgent(agent, showError) },
            onAddManualStateField = { target, key, label, type, rawValue, maxVal, unit, listItems, visibility ->
                vm.addManualStateField(
                    target = target,
                    key = key,
                    label = label,
                    type = type,
                    rawValue = rawValue,
                    meterMax = maxVal,
                    unit = unit,
                    listItems = listItems,
                    visibility = visibility,
                    onSuccess = { showSuccessRes(Res.string.theater_state_field_added) },
                    onError = showError,
                )
            },
            onUpdateManualStateField = { sourceTarget, fieldId, label, type, rawValue, maxVal, unit, listItems, destTarget, visibility ->
                vm.updateManualStateField(
                    sourceTarget = sourceTarget,
                    fieldId = fieldId,
                    label = label,
                    type = type,
                    rawValue = rawValue,
                    meterMax = maxVal,
                    unit = unit,
                    listItems = listItems,
                    destTarget = destTarget,
                    visibility = visibility,
                    onSuccess = { showSuccessRes(Res.string.theater_state_field_saved) },
                    onError = showError,
                )
            },
            onDeleteManualStateField = { sourceTarget, fieldId ->
                vm.deleteManualStateField(
                    sourceTarget = sourceTarget,
                    fieldId = fieldId,
                    onSuccess = { showSuccessRes(Res.string.theater_state_field_deleted) },
                    onError = showError,
                )
            },
            onReorderOrMoveManualStateField = { sourceTarget, fieldId, destTarget, targetIndex, visibility, onRollback ->
                vm.reorderOrMoveManualStateField(
                    sourceTarget = sourceTarget,
                    fieldId = fieldId,
                    destTarget = destTarget,
                    targetIndex = targetIndex,
                    visibility = visibility,
                    onError = { msg ->
                        onRollback()
                        showError(msg)
                    },
                )
            },
            onUpdateStateFieldVisibility = { sourceTarget, fieldId, destTarget, visibility ->
                vm.updateManualStateFieldVisibility(
                    sourceTarget = sourceTarget,
                    fieldId = fieldId,
                    destTarget = destTarget,
                    visibility = visibility,
                    onSuccess = { showSuccessRes(Res.string.theater_state_perm_saved) },
                    onError = showError,
                )
            },
            onNarrowNpcPublicFields = { cardId, fieldIds ->
                vm.narrowNpcPublicFieldsToActorPlayer(
                    cardId = cardId,
                    fieldIds = fieldIds,
                    onSuccess = { count -> showSuccessResArg(Res.string.theater_state_narrow_npc_done, count) },
                    onError = showError,
                )
            },
            onUpdateRoomModel = { modelId -> vm.updateRoomModel(modelId, showError) },
            onBindLorebook = { bookId, title ->
                vm.bindLorebook(
                    bookId = bookId,
                    onSuccess = { showSuccessResArg(Res.string.theater_room_lorebook_bound, title) },
                    onError = showError,
                )
            },
            onUnbindLorebook = { bindingId, title ->
                vm.unbindLorebook(
                    bindingId = bindingId,
                    onSuccess = { showSuccessResArg(Res.string.theater_room_lorebook_unbound, title) },
                    onError = showError,
                )
            },
            onRefreshLorebook = { bindingId, title ->
                vm.refreshLorebookBinding(
                    bindingId = bindingId,
                    onSuccess = { showSuccessResArg(Res.string.theater_room_lorebook_refreshed, title) },
                    onError = showError,
                )
            },
            onSwitchPlayerPersona = { personaId ->
                vm.switchRoomPlayerPersona(
                    personaId = personaId,
                    onSuccess = { showSuccessRes(Res.string.theater_room_player_saved) },
                    onError = showError,
                )
            },
            onUpdatePlayerPersona = { name, desc, secret, writeBack ->
                vm.updateRoomPlayerPersona(
                    name = name,
                    description = desc,
                    secretNotes = secret,
                    writeBackToLibrary = writeBack,
                    onSuccess = { showSuccessRes(Res.string.theater_room_player_saved) },
                    onError = showError,
                )
            },
            onUpdateRoomPortraitMode = { mode -> vm.updateRoomPortraitMode(mode, showError) },
            onUpdateScenePresentation = { backdropMode, scrimLevel, opaquePolicy ->
                vm.updateScenePresentation(backdropMode, scrimLevel, opaquePolicy, showError)
            },
            onSelectQuickChoice = { choice -> vm.sendQuickChoice(choice, showError) },
            onLongPressQuickChoice = { choice ->
                vm.prefillQuickChoiceToDraft(choice)
                showInfoRes(Res.string.theater_quick_choice_prefilled)
            },
            onUpdateRoomConfig = { patch ->
                vm.updateRoomConfig(
                    ragEnabled = patch.ragEnabled,
                    graphEnabled = patch.graphEnabled,
                    quickChoicesEnabled = patch.quickChoicesEnabled,
                    presenceIsolationEnabled = patch.presenceIsolationEnabled,
                    hostCastProposalsEnabled = patch.hostCastProposalsEnabled,
                    ragTopK = patch.ragTopK,
                    autoCompactionThreshold = patch.autoCompactionThreshold,
                    keepRecentMessages = patch.keepRecentMessages,
                    characterWordTarget = patch.characterWordTarget,
                    narratorWordTarget = patch.narratorWordTarget,
                    narratorModelId = patch.narratorModelId,
                    clearNarratorModel = patch.clearNarratorModel,
                    hostModelId = patch.hostModelId,
                    clearHostModel = patch.clearHostModel,
                    intentExpanderModelId = patch.intentExpanderModelId,
                    clearIntentExpanderModel = patch.clearIntentExpanderModel,
                    playerIntentWordTarget = patch.playerIntentWordTarget,
                    playerIntentPov = patch.playerIntentPov,
                    defaultInputMode = patch.defaultInputMode,
                    narrativeStyle = patch.narrativeStyle,
                    onError = showError,
                )
            },
            onUpdateRoomScenario = { scenario ->
                vm.updateRoomScenario(
                    scenario = scenario,
                    onSuccess = { showSuccessRes(Res.string.theater_scenario_saved_notice) },
                    onError = showError,
                )
            },
            onUpdateExternalKnowledge = { externalConfig ->
                vm.updateExternalKnowledge(
                    config = externalConfig,
                    onSuccess = { showSuccessRes(Res.string.theater_ext_saved_notice) },
                    onError = showError,
                )
            },
            onLoadExternalSources = vm::loadAvailableExternalSources,
            onLoadCollectionChapters = vm::loadCollectionChapters,
            onRetryBackgroundTasks = vm::retryBackgroundTasks,
            onLoadOlderHistory = vm::loadOlderHistory,
            onAcknowledgePendingCommit = vm::acknowledgePendingCommit,
            onUpsertStateRule = { rule ->
                vm.upsertStateRule(
                    rule = rule,
                    onSuccess = { showSuccessRes(Res.string.theater_rules_saved_notice) },
                    onError = showError,
                )
            },
            onRemoveStateRule = { ruleId ->
                vm.removeStateRule(
                    ruleId = ruleId,
                    onSuccess = { showSuccessRes(Res.string.theater_rules_deleted_notice) },
                    onError = showError,
                )
            },
            onUpdateRelations = { update ->
                vm.updateRelations(
                    update = update,
                    onSuccess = { showSuccessRes(Res.string.theater_relations_saved_notice) },
                    onError = showError,
                )
            },
            onCreateChapterBookmark = { anchorId, title, note ->
                vm.createChapterBookmark(
                    anchorMessageId = anchorId,
                    title = title,
                    note = note,
                    onSuccess = { showSuccessRes(Res.string.theater_bookmarks_created_notice) },
                    onError = showError,
                )
            },
            onRenameChapterBookmark = { bookmarkId, title, note ->
                vm.renameChapterBookmark(
                    bookmarkId = bookmarkId,
                    title = title,
                    note = note,
                    onSuccess = { showSuccessRes(Res.string.theater_bookmarks_updated_notice) },
                    onError = showError,
                )
            },
            onDeleteChapterBookmark = { bookmarkId ->
                vm.deleteChapterBookmark(
                    bookmarkId = bookmarkId,
                    onSuccess = { showSuccessRes(Res.string.theater_bookmarks_deleted_notice) },
                    onError = showError,
                )
            },
            onRestoreChapterBookmark = { bookmark ->
                vm.restoreChapterBookmark(
                    bookmarkId = bookmark.id,
                    onSuccess = {
                        showSuccessResArg(Res.string.theater_bookmarks_restored_notice, bookmark.title)
                    },
                    onError = showError,
                )
            },
            onSetRoomPortraitOverride = { seatId, mood, asset, label ->
                vm.setRoomPortraitOverride(
                    seatId = seatId,
                    mood = mood,
                    asset = asset,
                    label = label,
                    onSuccess = { showSuccessRes(Res.string.theater_portrait_override_saved_notice) },
                    onError = showError,
                )
            },
            onBatchSetRoomPortraitOverrides = { seatId, entries, label ->
                vm.batchSetRoomPortraitOverrides(
                    seatId = seatId,
                    entries = entries,
                    label = label,
                    onSuccess = { showSuccessRes(Res.string.theater_portrait_override_saved_notice) },
                    onError = showError,
                )
            },
            onClearRoomPortraitOverride = { seatId, mood ->
                vm.clearRoomPortraitOverride(
                    seatId = seatId,
                    mood = mood,
                    onSuccess = { showSuccessRes(Res.string.theater_portrait_override_cleared_notice) },
                    onError = showError,
                )
            },
            onCloneRoomAsDraft = { newTitle, keepPortraits ->
                vm.cloneRoomAsDraft(
                    newTitle = newTitle,
                    includePortraitOverrides = keepPortraits,
                    onSuccess = { cloned ->
                        routeScope.launch {
                            val openLabel = if (onOpenRoom != null) getString(Res.string.theater_clone_open_action) else null
                            notice?.show(
                                severity = InfinityNoticeSeverity.SUCCESS,
                                message = getString(Res.string.theater_clone_success_notice, newTitle),
                                action = if (onOpenRoom != null && openLabel != null) {
                                    InfinityNoticeAction(
                                        label = openLabel,
                                        onClick = { onOpenRoom(cloned.sessionId) },
                                    )
                                } else {
                                    null
                                },
                                source = InfinityNoticeSource.THEATER,
                            )
                        }
                    },
                    onError = showError,
                )
            },
            onResetRoomToDraft = {
                vm.resetRoomToDraft(
                    onSuccess = { showSuccessRes(Res.string.theater_reset_success_notice) },
                    onError = showError,
                )
            },
            onCanDeleteBoundStudioSession = vm::canDeleteBoundStudioSession,
            onDeleteRoom = { deleteStudio ->
                vm.deleteRoom(deleteStudioSession = deleteStudio, onError = showError, onDeleted = onNavigateBack)
            },
            loadOrdinarySessions = host.studioActions.loadOrdinarySessions,
            resolveStudioMediaFile = host.studioActions.resolveWorkspaceMediaFile,
            onOpenStudioSession = { studioId, openProduction ->
                host.studioActions.openStudioSession(studioId, openProduction)
            },
            onOpenExternalVideo = host.studioActions.openExternalVideo,
            onCreateAndBindStudio = { agentId, onDone ->
                vm.createAndBindStudioSession(
                    agentId = agentId,
                    onSuccess = { onDone() },
                    onError = { msg ->
                        onDone()
                        showError(msg)
                    },
                )
            },
            onBindExistingStudio = { studioId, onDone ->
                vm.bindExistingStudioSession(
                    studioSessionId = studioId,
                    onSuccess = { onDone() },
                    onError = { msg ->
                        onDone()
                        showError(msg)
                    },
                )
            },
            onUnbindStudio = {
                vm.unbindStudioSession(onError = showError)
            },
            onUpdateStudioConfig = { cfg ->
                vm.updateStudioConfig(cfg, showError)
            },
            onBindLibraryScene = { sceneId ->
                vm.bindLibraryScene(sceneId, onError = showError)
            },
            onUnbindRoomScene = { bindingId ->
                vm.unbindRoomScene(bindingId, onError = showError)
            },
            onSetActiveRoomScene = { bindingId, syncCast, viewId ->
                vm.setActiveRoomScene(bindingId, syncCast, viewId, showError)
            },
            onUpdateSceneCast = { sceneBindingId, participantIds, sceneName ->
                vm.updateSceneCast(
                    sceneBindingId = sceneBindingId,
                    participantIds = participantIds,
                    onSuccess = { showSuccessResArg(Res.string.theater_scene_cast_saved_notice, sceneName) },
                    onError = showError,
                )
            },
            onDispatchChapterCompile = { request, onDone ->
                vm.dispatchChapterCompilation(
                    request = request,
                    onSuccess = { result ->
                        onDone()
                        showSuccessRes(Res.string.theater_chapter_compile_dispatched)
                        host.studioActions.openStudioSession(result.studioSessionId, false)
                    },
                    onError = { msg ->
                        onDone()
                        showError(msg)
                    },
                )
            },
            onDispatchStageMedia = { request ->
                vm.dispatchStageMedia(
                    request = request,
                    onSuccess = { showSuccessRes(Res.string.theater_studio_dispatched_notice) },
                    onError = showError,
                )
            },
            onCancelStageMedia = { mediaId -> vm.cancelStageMedia(mediaId, showError) },
            onSyncStageMedia = { mediaId -> vm.syncStageMediaFromStudio(mediaId, showError) },
            onSelectStageMediaCandidate = { mediaId -> vm.selectStageMediaCandidate(mediaId, showError) },
            onDeleteStageMedia = { mediaId -> vm.deleteStageMedia(mediaId, showError) },
            onDismissMediaSuggestion = { suggestionId -> vm.dismissMediaSuggestion(suggestionId, showError) },
            onConfirmCastProposal = { proposal, overrideDraft, saveToLibrary ->
                vm.confirmCastProposal(
                    proposalId = proposal.id,
                    overrideDraft = overrideDraft,
                    saveToLibrary = saveToLibrary,
                    onSuccess = { applied ->
                        val label = overrideDraft?.name?.trim()?.takeIf(String::isNotBlank) ?: applied.actorName
                        val noticeRes = when (applied.kind) {
                            StoryCastProposalKind.CREATE_ROOM_ACTOR,
                            StoryCastProposalKind.ADD_FROM_LIBRARY,
                            -> Res.string.theater_cast_proposal_applied_join
                            StoryCastProposalKind.ARCHIVE_ACTOR -> Res.string.theater_cast_proposal_applied_archive
                            StoryCastProposalKind.UPDATE_ACTOR_PROFILE -> Res.string.theater_cast_proposal_applied_profile
                        }
                        showSuccessResArg(noticeRes, label)
                    },
                    onError = showError,
                )
            },
            onDismissCastProposal = { proposalId -> vm.dismissCastProposal(proposalId, showError) },
            onMarkCastProposalAbsentInstead = { proposal ->
                vm.markCastProposalAbsentInstead(
                    proposalId = proposal.id,
                    onSuccess = { showSuccessResArg(Res.string.theater_cast_proposal_applied_absent, proposal.actorName) },
                    onError = showError,
                )
            },
            onPromoteStageMediaToScene = { mediaId, name, writeBack ->
                vm.promoteStageMediaToScene(
                    mediaId = mediaId,
                    sceneName = name,
                    writeBackToLibrary = writeBack,
                    onSuccess = { showSuccessRes(Res.string.theater_studio_scene_saved_notice) },
                    onError = showError,
                )
            },
            onExportToProduction = { onDone ->
                vm.exportToProduction(
                    onSuccess = { summary ->
                        onDone()
                        routeScope.launch {
                            showSuccess(
                                getString(
                                    Res.string.theater_studio_export_done,
                                    summary.importedCharacters,
                                    summary.importedScenes,
                                    summary.importedMedia,
                                ),
                            )
                        }
                        host.studioActions.openStudioSession(summary.studioSessionId, true)
                    },
                    onError = { msg ->
                        onDone()
                        showError(msg)
                    },
                )
            },
        )

        val stagePreviewPlan by produceState<DesktopTheaterDropPlan?>(null, stageDropPreview) {
            val files = stageDropPreview?.files
            value = if (files.isNullOrEmpty()) null else kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                classifyDesktopTheaterDrop(files, acceptsPortraitDrop = false)
            }
        }
        val folderCount = stagePreviewPlan?.folderPathsToPaste?.size ?: 0
        val cardFileCount = (stagePreviewPlan?.characterCardPngFiles?.size ?: 0) +
            (stagePreviewPlan?.characterOrLoreJsonFiles?.size ?: 0)
        val regularImageCount = stagePreviewPlan?.regularImageFiles?.size ?: 0
        val hasBrowserRegularImage = stageDropPreview?.files == null && stageDropPreview?.hasImageFlavor == true
        val showHubImportHint = cardFileCount > 0 && folderCount == 0 && cardDropImporter != null
        val showRegularImageHint = folderCount == 0 && !showHubImportHint && (regularImageCount > 0 || hasBrowserRegularImage)
        val stageDropPills = buildList {
            if (folderCount > 0) {
                add(DesktopDropOverlayPill(Icons.Rounded.Folder, stringResource(Res.string.desktop_drop_pill_folders, folderCount), accent = true))
            }
            if (cardFileCount > 0 && cardDropImporter != null) {
                add(DesktopDropOverlayPill(Icons.Rounded.UploadFile, stringResource(Res.string.desktop_drop_pill_files, cardFileCount), accent = true))
            }
            if (regularImageCount > 0) {
                add(DesktopDropOverlayPill(Icons.Rounded.Image, stringResource(Res.string.desktop_drop_pill_regular_images, regularImageCount)))
            } else if (hasBrowserRegularImage) {
                add(DesktopDropOverlayPill(Icons.Rounded.Image, stringResource(Res.string.desktop_drop_pill_browser_image)))
            }
        }
        DesktopDropOverlay(
            visible = stageDropPreview != null,
            icon = when {
                showRegularImageHint -> Icons.Rounded.ImageNotSupported
                showHubImportHint -> Icons.Rounded.UploadFile
                else -> Icons.Rounded.Folder
            },
            title = stringResource(
                when {
                    showRegularImageHint -> Res.string.desktop_drop_theater_regular_image_title
                    showHubImportHint -> Res.string.desktop_drop_theater_hub_title
                    else -> Res.string.desktop_drop_theater_stage_title
                },
            ),
            subtitle = stringResource(
                when {
                    showRegularImageHint -> Res.string.desktop_drop_theater_regular_image_hint
                    showHubImportHint -> Res.string.desktop_drop_theater_hub_hint
                    else -> Res.string.desktop_drop_theater_stage_hint
                },
            ),
            pills = stageDropPills,
        )
        }
    }
}

/**
 * 剧场房间舞台页：1:1 以 ChatScreen.kt 为架构母版从零重建。
 * - Scaffold + 主题背景 / 全局聊天壁纸 / 融景立绘全高背景录制源（composerBackdropSource）
 * - FrostedTopBar + Material3 TopAppBar + reportInfinityNoticeHeaderBottom
 * - 按舞台留白滚动 LazyColumn + ChatComposerHeightCache + WindowInsets.ime 跟随 + chatItemSpacing + animateItem
 * - 纯净 ChatComposerIslandShell + RunDockRow 点阵屏 + 外部单行统一舞台条
 * - 三形态统一毛玻璃检视器（宽屏悬浮分栏/覆盖卡 + 收起态可拖拽边缘条 / 竖屏 93% 熏黑毛玻璃上滑抽屉 + HorizontalPager）
 */
@Composable
private fun TheaterStageScreen(
    roomSessionId: String? = null,
    inspectorPreferenceStore: TheaterInspectorPreferenceStore? = null,
    state: TheaterRoomUiState,
    readAloudState: ChatReadAloudUiState,
    touchLockUnlock: TouchLockUnlock,
    showBackButton: Boolean,
    listPaneExpanded: Boolean?,
    onToggleListPane: (() -> Unit)?,
    onNavigateBack: () -> Unit,
    onDraftChange: (String) -> Unit,
    onModeChange: (TheaterComposerMode) -> Unit,
    onToggleNarratorAutoRelay: () -> Unit = {},
    onToggleInputMode: () -> Unit,
    onTogglePrivateTarget: (String) -> Unit,
    onToggleSettleWorldEffects: () -> Unit,
    onCueActor: (String) -> Unit,
    onTriggerNarratorAdvance: () -> Unit,
    onEnqueueSyncAction: () -> Unit,
    onEditQueuedSyncAction: (String) -> Unit,
    onRemoveQueuedSyncAction: (String) -> Unit,
    onClearQueuedSyncActions: () -> Unit,
    onReplaceQueuedSyncActions: (List<TheaterQueuedSyncAction>) -> Unit,
    onSendSyncTurnFromSheet: (List<TheaterQueuedSyncAction>) -> Unit,
    onEditAndRegenerateSyncTurn: (String, List<TheaterQueuedSyncAction>) -> Unit,
    onCompactContextNow: () -> Unit,
    onRenameRoom: (String) -> Unit,
    onSend: () -> Unit,
    onCancelRun: () -> Unit,
    onRetryFailedTurn: () -> Unit = {},
    onDismissFailedTurn: () -> Unit = {},
    onCopyMessage: (String) -> Unit,
    onReadAloud: (StoryTimelineItem.Visible) -> Unit,
    onReroll: (String) -> Unit,
    onDeleteMessage: (String) -> Unit,
    onEditMessage: (String, String) -> Unit,
    onEditAndRegeneratePlayer: (String, String, Boolean) -> Unit,
    onRegenerateFromPlayer: (String) -> Unit,
    onSettleWorldEffects: (String) -> Unit,
    onSwitchBranch: (String) -> Unit,
    onSwitchPerspective: (StoryPerspective) -> Unit,
    onConcludeAndUnlock: () -> Unit,
    onUpdateRoomSettings: (StoryScheduling?, Int?, Boolean?, Boolean?) -> Unit,
    onTogglePresence: (participantId: String, present: Boolean, note: String) -> Unit,
    onUpdateParticipantInRoom: (participantId: String, patch: StoryParticipantPatch, writeBackToLibrary: Boolean, onDone: () -> Unit) -> Unit,
    onRemoveParticipant: (String) -> Unit,
    onArchiveParticipant: (participantId: String, reason: String) -> Unit = { _, _ -> },
    onUnarchiveParticipant: (participantId: String) -> Unit = {},
    onSaveRoomActorToLibrary: (participantId: String) -> Unit = {},
    onAddCharacter: (String) -> Unit,
    onAddGuestAgent: (AgentEntity) -> Unit,
    onAddManualStateField: (StoryStateTarget, String, String, String, String, Double?, String?, List<String>?, StoryStateFieldVisibility) -> Unit,
    onUpdateManualStateField: (StoryStateTarget, String, String, String, String, Double?, String?, List<String>?, StoryStateTarget?, StoryStateFieldVisibility?) -> Unit,
    onDeleteManualStateField: (StoryStateTarget, String) -> Unit,
    onReorderOrMoveManualStateField: (StoryStateTarget, String, StoryStateTarget, Int, StoryStateFieldVisibility?, () -> Unit) -> Unit,
    onUpdateStateFieldVisibility: (StoryStateTarget, String, StoryStateTarget, StoryStateFieldVisibility) -> Unit,
    onNarrowNpcPublicFields: (String, List<String>) -> Unit,
    onUpdateRoomModel: (String?) -> Unit,
    onBindLorebook: (bookId: String, title: String) -> Unit,
    onUnbindLorebook: (bindingId: String, title: String) -> Unit,
    onRefreshLorebook: (bindingId: String, title: String) -> Unit,
    onSwitchPlayerPersona: (String?) -> Unit,
    onUpdatePlayerPersona: (name: String, description: String, secretNotes: String?, writeBackToLibrary: Boolean) -> Unit,
    onUpdateRoomPortraitMode: (StoryPortraitDisplayMode?) -> Unit,
    onUpdateScenePresentation: (
        sceneBackdropModeOverride: StorySceneBackdropMode?,
        sceneScrimLevelOverride: StorySceneScrimLevel?,
        opaquePortraitScenePolicyOverride: StoryOpaquePortraitScenePolicy?,
    ) -> Unit = { _, _, _ -> },
    onSelectQuickChoice: (StoryQuickChoice) -> Unit,
    onLongPressQuickChoice: (StoryQuickChoice) -> Unit,
    onUpdateRoomConfig: (TheaterRoomConfigPatch) -> Unit,
    onUpdateRoomScenario: (StoryRoomScenario) -> Unit,
    onUpdateExternalKnowledge: (StoryExternalKnowledgeConfig) -> Unit,
    onLoadExternalSources: suspend () -> Pair<List<StoryExternalCollectionCandidate>, List<StoryExternalFileCandidate>>,
    onLoadCollectionChapters: suspend (String) -> List<StoryExternalChapterItem>,
    onRetryBackgroundTasks: () -> Unit,
    onLoadOlderHistory: () -> Unit,
    onAcknowledgePendingCommit: (Set<String>) -> Unit = {},
    onUpsertStateRule: (StoryStateRule) -> Unit = {},
    onRemoveStateRule: (String) -> Unit = {},
    onUpdateRelations: (StoryRelationUpdate) -> Unit = {},
    onCreateChapterBookmark: (anchorMessageId: String, title: String, note: String?) -> Unit = { _, _, _ -> },
    onRenameChapterBookmark: (bookmarkId: String, title: String, note: String?) -> Unit = { _, _, _ -> },
    onDeleteChapterBookmark: (bookmarkId: String) -> Unit = {},
    onRestoreChapterBookmark: (StoryChapterBookmarkItem) -> Unit = {},
    onSetRoomPortraitOverride: (seatId: String, mood: StoryMood?, asset: StoryPortraitAsset, label: String?) -> Unit = { _, _, _, _ -> },
    onBatchSetRoomPortraitOverrides: (seatId: String, entries: List<Pair<StoryMood?, StoryPortraitAsset>>, label: String?) -> Unit = { _, _, _ -> },
    onClearRoomPortraitOverride: (seatId: String, mood: StoryMood?) -> Unit = { _, _ -> },
    onCloneRoomAsDraft: (newTitle: String, includePortraitOverrides: Boolean) -> Unit = { _, _ -> },
    onResetRoomToDraft: () -> Unit = {},
    onCanDeleteBoundStudioSession: suspend () -> Boolean = { false },
    onDeleteRoom: (deleteStudioSession: Boolean) -> Unit,
    loadOrdinarySessions: suspend () -> List<TheaterStudioSessionOption> = { emptyList() },
    resolveStudioMediaFile: suspend (String, String) -> File? = { _, _ -> null },
    onOpenStudioSession: (studioSessionId: String, openProductionPanel: Boolean) -> Unit = { _, _ -> },
    onOpenExternalVideo: (File) -> Boolean = { false },
    onCreateAndBindStudio: (agentId: String?, onDone: () -> Unit) -> Unit = { _, onDone -> onDone() },
    onBindExistingStudio: (studioSessionId: String, onDone: () -> Unit) -> Unit = { _, onDone -> onDone() },
    onUnbindStudio: () -> Unit = {},
    onUpdateStudioConfig: (StoryRoomStudioConfig) -> Unit = {},
    onBindLibraryScene: (String) -> Unit = {},
    onUnbindRoomScene: (String) -> Unit = {},
    onSetActiveRoomScene: (bindingId: String?, syncCast: Boolean, viewId: String?) -> Unit = { _, _, _ -> },
    onUpdateSceneCast: (sceneBindingId: String, participantIds: List<String>, sceneName: String) -> Unit = { _, _, _ -> },
    onDispatchChapterCompile: (request: TheaterChapterCompileRequest, onDone: () -> Unit) -> Unit = { _, it -> it() },
    onDispatchStageMedia: (TheaterStudioDispatchRequest) -> Unit = {},
    onCancelStageMedia: (String) -> Unit = {},
    onSyncStageMedia: (String) -> Unit = {},
    onSelectStageMediaCandidate: (String) -> Unit = {},
    onDeleteStageMedia: (String) -> Unit = {},
    onDismissMediaSuggestion: (String) -> Unit = {},
    onConfirmCastProposal: (proposal: StoryCastProposalPayload, overrideDraft: StoryParticipantDraft?, saveToLibrary: Boolean) -> Unit = { _, _, _ -> },
    onDismissCastProposal: (String) -> Unit = {},
    onMarkCastProposalAbsentInstead: (StoryCastProposalPayload) -> Unit = {},
    onPromoteStageMediaToScene: (mediaId: String, sceneName: String, writeBackToLibrary: Boolean) -> Unit = { _, _, _ -> },
    onExportToProduction: (onDone: () -> Unit) -> Unit = { it() },
) {
    val snapshot = state.snapshot
    val sessionId = roomSessionId ?: snapshot?.room?.sessionId
    var hasLoadedRoom by remember(sessionId) { mutableStateOf(snapshot != null) }
    LaunchedEffect(sessionId, snapshot != null) {
        if (snapshot != null) hasLoadedRoom = true
    }
    val inspectorHostReady = snapshot != null || (state.loading && hasLoadedRoom)
    val palette = rememberTheaterObsidianPalette()
    val scheme = MaterialTheme.colorScheme
    val wallpaperConfig = LocalChatWallpaperConfig.current
    val wallpaperDark = scheme.background.luminance() < 0.5f
    val animationsEnabled = rememberAnimationsEnabled()
    val density = LocalDensity.current
    val inInspection = LocalInspectionMode.current
    val defaultActLabel = stringResource(Res.string.theater_bookmarks_default_act)
    val emptyStageHint = stringResource(Res.string.theater_room_empty_stage)
    val stageNotice = LocalInfinityNoticeController.current
    val uiScope = rememberCoroutineScope()

    val effectivePortraitMode = snapshot?.effectivePortraitDisplayMode ?: state.theaterDefaultModels.portraitDisplayMode
    val roomPortraitModeOverride = snapshot?.room?.portraitDisplayModeOverride()
    val sessionFontSize = remember(snapshot?.session?.options) {
        snapshot?.session?.options
            ?.takeIf { it.isNotBlank() }
            ?.let { raw -> runCatching { Json.parseToJsonElement(raw).jsonObject["fontSize"]?.jsonPrimitive?.intOrNull }.getOrNull() }
            ?.coerceIn(12, 24)
            ?: 15
    }
    val participantsById = remember(snapshot?.participants) {
        snapshot?.participants.orEmpty().associateBy { it.id }
    }
    val presentActors = remember(snapshot?.participants) {
        snapshot?.participants.orEmpty().filter { it.presence == "PRESENT" && it.isActiveOnBranch() }
    }
    val hasPresentHost = remember(presentActors) { presentActors.any { it.kind == "GM" } }
    val actorMoods = snapshot?.actorMoods.orEmpty()
    val presentPortraitActors = remember(presentActors, actorMoods) {
        presentActors.filter { seat -> seat.kind != "GM" && seat.resolvePortrait(actorMoods[seat.id]) != null }
    }
    val latestVisibleSpeakerId = remember(snapshot?.timeline) {
        snapshot?.timeline.orEmpty()
            .asReversed()
            .filterIsInstance<StoryTimelineItem.Visible>()
            .firstOrNull { it.participantId != null }
            ?.participantId
    }

    var clearViewMode by remember(sessionId) { mutableStateOf(false) }
    var manualFocusActorId by remember(sessionId) { mutableStateOf<String?>(null) }
    var lightboxTarget by remember { mutableStateOf<Pair<SessionParticipantEntity, String?>?>(null) }
    var unlockConfirmOpen by remember { mutableStateOf(false) }
    var reviewDiffProposal by remember { mutableStateOf<StoryCastProposalPayload?>(null) }
    var tweakCastProposal by remember { mutableStateOf<StoryCastProposalPayload?>(null) }
    var inspectLibraryProposal by remember { mutableStateOf<StoryCastProposalPayload?>(null) }
    var renameDialogOpen by remember { mutableStateOf(false) }
    var renameDraft by remember(sessionId) { mutableStateOf("") }
    var deleteRoomConfirmOpen by remember { mutableStateOf(false) }
    var canDeleteBoundStudio by remember { mutableStateOf(false) }
    var deleteBoundStudioChecked by remember { mutableStateOf(false) }
    LaunchedEffect(deleteRoomConfirmOpen, sessionId) {
        if (deleteRoomConfirmOpen) {
            deleteBoundStudioChecked = false
            canDeleteBoundStudio = runCatching { onCanDeleteBoundStudioSession() }.getOrDefault(false)
        }
    }
    var deleteMessageTarget by remember { mutableStateOf<StoryTimelineItem.Visible?>(null) }
    var selectTextTarget by remember { mutableStateOf<StoryTimelineItem.Visible?>(null) }
    var syncQueueManageOpen by remember(sessionId) { mutableStateOf(false) }
    var editingSyncTurnTarget by remember(sessionId) { mutableStateOf<StoryTimelineItem.Visible?>(null) }
    var creatingBookmarkAnchor by remember(sessionId) { mutableStateOf<Pair<String, String>?>(null) }
    var editingBookmarkTarget by remember(sessionId) { mutableStateOf<StoryChapterBookmarkItem?>(null) }
    var restoringBookmarkTarget by remember(sessionId) { mutableStateOf<StoryChapterBookmarkItem?>(null) }
    var cloneRoomDialogOpen by remember(sessionId) { mutableStateOf(false) }
    var resetRoomConfirmOpen by remember(sessionId) { mutableStateOf(false) }
    var touchLocked by remember(sessionId) { mutableStateOf(false) }
    var generateMediaDraft by remember(sessionId) { mutableStateOf<TheaterGenerateMediaSheetDraft?>(null) }
    var bindStudioSheetOpen by remember(sessionId) { mutableStateOf(false) }
    var editingSceneCastTarget by remember(sessionId) { mutableStateOf<SessionSceneAssetEntity?>(null) }
    var chapterCompileSheetOpen by remember(sessionId) { mutableStateOf(false) }
    var dispatchingChapterCompile by remember(sessionId) { mutableStateOf(false) }
    var promoteSceneTarget by remember(sessionId) { mutableStateOf<Pair<StoryStageMediaPayload, Boolean>?>(null) }
    var stageImageLightboxMediaId by remember(sessionId) { mutableStateOf<String?>(null) }
    var stageVideoPlayerTarget by remember(sessionId) { mutableStateOf<Pair<StoryStageMediaPayload, File>?>(null) }
    var exportingProduction by remember(sessionId) { mutableStateOf(false) }

    val activeScene = remember(snapshot?.scenes, snapshot?.activeSceneBindingId) {
        snapshot?.scenes?.firstOrNull { it.id == snapshot.activeSceneBindingId }
    }
    val completedStageImages = remember(snapshot?.allStageMedia) {
        snapshot?.allStageMedia.orEmpty().filter {
            it.kind == StoryStageMediaKind.IMAGE && it.status == StoryStageMediaStatus.COMPLETED && !it.mediaPath.isNullOrBlank()
        }
    }
    val triggerExportProduction: () -> Unit = {
        if (!exportingProduction) {
            exportingProduction = true
            onExportToProduction { exportingProduction = false }
        }
    }

    // 统一三形态检视器状态（宽屏固定/覆盖卡 + 竖屏 93% 熏黑毛玻璃上滑抽屉共用）
    var inspectorOpen by rememberSaveable(sessionId) { mutableStateOf(false) }
    var activeInspectorTab by rememberSaveable(sessionId) { mutableStateOf(TheaterInspectorTab.STATE) }
    var wideInspectorRestored by rememberSaveable(sessionId) { mutableStateOf(false) }
    var settingsSectionTarget by remember(sessionId) { mutableStateOf(TheaterSettingsSectionTarget.NONE) }
    var settingsSectionNonce by remember(sessionId) { mutableIntStateOf(0) }
    var inspectorWidened by rememberSaveable { mutableStateOf(false) }
    var inspectorSubpageOpen by remember(sessionId) { mutableStateOf(false) }

    LaunchedEffect(state.liveState.activeSpeakerParticipantId) {
        if (!state.liveState.activeSpeakerParticipantId.isNullOrBlank()) {
            manualFocusActorId = null
        }
    }

    val ambientActor = remember(
        presentPortraitActors,
        state.liveState.activeSpeakerParticipantId,
        manualFocusActorId,
        latestVisibleSpeakerId,
    ) {
        val streamingId = state.liveState.activeSpeakerParticipantId
        presentPortraitActors.firstOrNull { it.id == manualFocusActorId }
            ?: presentPortraitActors.firstOrNull { it.id == streamingId }
            ?: presentPortraitActors.firstOrNull { it.id == latestVisibleSpeakerId }
            ?: presentPortraitActors.firstOrNull()
    }
    val ambientMood = ambientActor?.let { actorMoods[it.id] }
    val ambientAsset = ambientActor?.resolvePortrait(ambientMood)
    val ambientIndex = remember(presentPortraitActors, ambientActor) {
        presentPortraitActors.indexOfFirst { it.id == ambientActor?.id }.coerceAtLeast(0)
    }

    val roomScrollKey = sessionId.orEmpty()
    val listState = remember(roomScrollKey) { LazyListState() }
    val timelineItems = snapshot?.timeline.orEmpty()
    val timelineKeys = remember(timelineItems) {
        timelineItems.map { item ->
            when (item) {
                is StoryTimelineItem.Visible -> item.messageId
                is StoryTimelineItem.HiddenPrivateEvent -> "hidden-${item.createdAt}-${item.participantNames.joinToString()}"
            }
        }
    }
    val visibleMessageIds = remember(timelineItems) {
        buildSet {
            timelineItems.forEach { item ->
                if (item is StoryTimelineItem.Visible) {
                    add(item.messageId)
                    item.syncSegments.forEach { add(it.messageId) }
                }
            }
        }
    }
    val activePendingCommit = remember(state.liveState.pendingCommit, visibleMessageIds) {
        state.liveState.pendingCommit?.takeIf { pending ->
            pending.committedMessageIds.isNotEmpty() &&
                pending.committedMessageIds.none(visibleMessageIds::contains)
        }
    }
    val graduatedMessageIds = remember(sessionId) { LinkedHashSet<String>() }
    state.liveState.pendingCommit?.committedMessageIds?.let { ids ->
        graduatedMessageIds.addAll(ids)
        while (graduatedMessageIds.size > 96) {
            graduatedMessageIds.iterator().let { iter ->
                iter.next()
                iter.remove()
            }
        }
    }
    LaunchedEffect(state.liveState.pendingCommit, visibleMessageIds) {
        val pending = state.liveState.pendingCommit ?: return@LaunchedEffect
        if (pending.committedMessageIds.any(visibleMessageIds::contains)) {
            onAcknowledgePendingCommit(visibleMessageIds)
        }
    }

    val turnSize = remember(sessionId, state.isDirectorView) { TheaterTurnSize() }
    val timelineSize = timelineItems.size
    val isActive = state.liveState.phase != StoryOrchestratorPhase.IDLE
    val activeRecovery = state.liveState.recoverableFailure.takeIf { !isActive }
    val showRecoveryRow = activeRecovery != null
    val hasPendingCommitRow = activePendingCommit != null
    val showLiveStreamingRow = isActive && !(hasPendingCommitRow && state.liveState.phase == StoryOrchestratorPhase.COMMITTING)
    val showHistoryHeader = state.historyWindow.hasOlder || state.historyWindow.loadingOlder
    val leadingItemCount = if (showHistoryHeader) 1 else 0
    val pendingCommitCount = if (hasPendingCommitRow) 1 else 0
    val liveStreamingCount = if (showLiveStreamingRow) 1 else 0
    val threadLast = timelineSize + pendingCommitCount + liveStreamingCount - 1
    fun threadAuthor(stage: StoryLiveStage?, participantId: String?) = when (stage) {
        StoryLiveStage.PLAYER_INTENT_EXPANSION -> "PLAYER"
        else -> participantsById[participantId]?.kind ?: "NARRATOR"
    }
    val tailItemIndex = when {
        showRecoveryRow -> leadingItemCount + timelineSize + pendingCommitCount + liveStreamingCount
        showLiveStreamingRow -> leadingItemCount + timelineSize + pendingCommitCount
        hasPendingCommitRow -> leadingItemCount + timelineSize
        timelineSize > 0 -> leadingItemCount + timelineSize - 1
        else -> -1
    }

    // 与 ChatScreen 同构：进程级基线高度缓存 + 实测动态留白 + IME 动画平滑跟随
    val cachedComposerHeightPx = ChatComposerHeightCache.shared.get(
        hasRunDock = isActive,
        density = density.density,
        fontScale = density.fontScale,
    ) ?: 0
    var measuredComposerHeightPx by remember { mutableIntStateOf(0) }
    // 等待建议条与发言席收放完毕，沿用空草稿时的阅读基线。长草稿和同步队列仍按实测增高。
    var settledDockHeight by remember(roomScrollKey, density, effectivePortraitMode) { mutableIntStateOf(0) }
    val resting = !isActive && state.draftText.isEmpty() && state.queuedSyncActions.isEmpty()
    LaunchedEffect(resting, measuredComposerHeightPx, effectivePortraitMode) {
        if (resting && measuredComposerHeightPx > 0) {
            if (settledDockHeight > 0) delay(320L)
            settledDockHeight = measuredComposerHeightPx
        }
    }
    val composerHeightPx = when {
        measuredComposerHeightPx > 0 -> maxOf(settledDockHeight, measuredComposerHeightPx)
        cachedComposerHeightPx > 0 -> cachedComposerHeightPx
        else -> 0
    }
    val currentComposerHeightPx by rememberUpdatedState(composerHeightPx)
    val currentRunDockVisible by rememberUpdatedState(isActive)
    val composerHeight = with(density) { composerHeightPx.toDp() }
    val composerInsets = chatComposerInsets(composerHeight, runDockVisible = isActive)
    val canCacheBaselineHeight = state.draftText.isEmpty() &&
        (state.composerMode == TheaterComposerMode.PUBLIC || state.composerMode == TheaterComposerMode.DIRECTOR_CUE) &&
        state.queuedSyncActions.isEmpty() &&
        snapshot?.quickChoices.orEmpty().isEmpty()
    LaunchedEffect(
        measuredComposerHeightPx,
        isActive,
        canCacheBaselineHeight,
        density.density,
        density.fontScale,
    ) {
        if (measuredComposerHeightPx <= 0 || !canCacheBaselineHeight) return@LaunchedEffect
        delay(250L)
        ChatComposerHeightCache.shared.record(
            hasRunDock = isActive,
            heightPx = measuredComposerHeightPx,
            density = density.density,
            fontScale = density.fontScale,
        )
    }

    var initialSettled by remember(roomScrollKey) { mutableStateOf(inInspection) }
    var autoFollowState by remember(roomScrollKey) { mutableStateOf(ChatAutoFollowState.FOLLOWING) }
    val autoFollowEnabled = autoFollowState.enabled
    var branchSwitchNonce by remember(roomScrollKey) { mutableLongStateOf(0L) }
    var pendingBranchSwitch by remember(roomScrollKey) { mutableStateOf<TheaterBranchSwitchRequest?>(null) }
    var activeBranchTransition by remember(roomScrollKey) { mutableStateOf<TheaterActiveBranchTransition?>(null) }
    val branchAnimProgress = remember(roomScrollKey) { Animatable(1f) }
    val branchSlideDistancePx = with(density) { TheaterBranchTransitionPolicy.SLIDE_DISTANCE_DP.dp.toPx() }
    val matchedPendingForkIndex = pendingBranchSwitch?.let { req ->
        TheaterBranchTransitionPolicy.resolveForkIndex(timelineItems, req.targetMessageId)
    }
    LaunchedEffect(pendingBranchSwitch?.id, matchedPendingForkIndex, animationsEnabled) {
        val req = pendingBranchSwitch ?: return@LaunchedEffect
        val forkIdx = matchedPendingForkIndex
        if (forkIdx == null) {
            // 若数据库切分支失败或被拦截，超时自动清理挂起状态，避免悬挂影响后续切换
            delay(1_500L)
            if (pendingBranchSwitch?.id == req.id) pendingBranchSwitch = null
            return@LaunchedEffect
        }
        val transition = TheaterActiveBranchTransition(req.id, forkIdx, req.direction)
        activeBranchTransition = transition
        pendingBranchSwitch = null
        try {
            if (animationsEnabled) {
                branchAnimProgress.snapTo(0f)
            } else {
                branchAnimProgress.snapTo(1f)
            }
            // 在新分支淡入起步阶段（alpha = 0）静默对齐分叉点纵坐标，避免手指点按位置跳跑
            if (req.anchorOffsetPx != null) {
                withFrameNanos { }
                val newItem = listState.layoutInfo.visibleItemsInfo.firstOrNull { it.key == req.targetMessageId }
                if (newItem != null) {
                    val delta = newItem.offset - req.anchorOffsetPx
                    if (abs(delta) > 2) listState.scrollBy(delta.toFloat())
                } else {
                    listState.scrollToItem((leadingItemCount + forkIdx).coerceAtLeast(0), 0)
                }
            }
            if (animationsEnabled) {
                branchAnimProgress.animateTo(
                    targetValue = 1f,
                    animationSpec = tween(InfinityMotion.DurationMedium, easing = InfinityMotion.EmphasizedDecelerate),
                )
            }
        } finally {
            if (activeBranchTransition?.id == transition.id) {
                branchAnimProgress.snapTo(1f)
                activeBranchTransition = null
            }
        }
    }
    val handleSwitchBranchWithTransition: (fromMessageId: String, targetMessageId: String, direction: Int) -> Unit =
        { fromMessageId, targetMessageId, direction ->
            if (targetMessageId != fromMessageId) {
                val anchorOffset = listState.layoutInfo.visibleItemsInfo
                    .firstOrNull { it.key == fromMessageId }
                    ?.offset
                autoFollowState = ChatAutoFollowState.PAUSED_BY_USER
                branchSwitchNonce += 1L
                pendingBranchSwitch = TheaterBranchSwitchRequest(
                    id = branchSwitchNonce,
                    fromMessageId = fromMessageId,
                    targetMessageId = targetMessageId,
                    direction = direction,
                    anchorOffsetPx = anchorOffset,
                )
                onSwitchBranch(targetMessageId)
            }
        }
    var petIslandBounds by remember { mutableStateOf(Rect.Zero) }
    val generatingExtraBottom by animateDpAsState(
        targetValue = if (isActive) ChatGeneratingExtraBottom else 0.dp,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMediumLow,
        ),
        label = "theater_generating_bottom",
    )
    val showTopBarDivider by remember {
        derivedStateOf {
            listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > 0
        }
    }
    val isUserScrolledAway by remember(tailItemIndex, composerHeightPx) {
        derivedStateOf {
            if (tailItemIndex < 0) return@derivedStateOf false
            val layoutInfo = listState.layoutInfo
            val visibleItems = layoutInfo.visibleItemsInfo
            if (visibleItems.isEmpty()) return@derivedStateOf false
            val threshold = with(density) { 60.dp.toPx() }
            val contentEdge = layoutInfo.viewportEndOffset - layoutInfo.afterContentPadding
            val targetItem = visibleItems.firstOrNull { it.index == tailItemIndex }
                ?: return@derivedStateOf true
            val targetBottom = targetItem.offset + targetItem.size
            targetBottom > contentEdge + threshold
        }
    }
    val userScrollConnection = rememberTimelineAutoFollowConnection(
        state = { autoFollowState },
        onStateChange = { autoFollowState = it },
    )

    suspend fun snapTailToBottom(targetIndex: Int) {
        if (targetIndex < 0) return
        val visible = listState.layoutInfo.visibleItemsInfo.firstOrNull { it.index == targetIndex }
        if (visible == null) {
            listState.requestScrollToItem(targetIndex, 100_000)
            withFrameNanos { }
            withFrameNanos { }
        }
        val layout = listState.layoutInfo
        val item = layout.visibleItemsInfo.firstOrNull { it.index == targetIndex } ?: return
        val liveInsets = chatComposerInsets(
            with(density) { currentComposerHeightPx.toDp() },
            runDockVisible = currentRunDockVisible,
        )
        val overlapPx = with(density) {
            (if (currentRunDockVisible) liveInsets.streamingOverlap else liveInsets.contentBottom).roundToPx()
        }
        val delta = computeScrollIntoViewDelta(
            itemOffset = item.offset,
            itemSize = item.size,
            viewportStart = layout.viewportStartOffset,
            targetBottom = layout.viewportEndOffset - overlapPx,
            preserveTop = false,
        )
        if (delta > 0 && listState.canScrollForward) {
            listState.scrollBy(delta.toFloat())
        }
    }

    LaunchedEffect(roomScrollKey, state.loading, snapshot != null, tailItemIndex) {
        if (initialSettled) return@LaunchedEffect
        if (state.loading || snapshot == null) return@LaunchedEffect
        if (tailItemIndex >= 0) {
            snapTailToBottom(tailItemIndex)
        }
        initialSettled = true
    }

    TimelinePrependAnchorEffect(
        sessionKey = roomScrollKey,
        listState = listState,
        contentKeys = timelineKeys,
        leadingItemCount = leadingItemCount,
    )
    TimelineAutoLoadOlderEffect(
        sessionKey = roomScrollKey,
        listState = listState,
        historyWindow = state.historyWindow,
        initialSettled = initialSettled,
        onLoadOlder = onLoadOlderHistory,
    )

    val tailItemKey = timelineKeys.lastOrNull()
    LaunchedEffect(
        roomScrollKey,
        initialSettled,
        tailItemIndex,
        tailItemKey,
        isActive,
        activePendingCommit?.committedMessageIds,
        state.liveState.syncExpansionDrafts.size,
        state.liveState.streamingText.length,
        showRecoveryRow,
    ) {
        if (!initialSettled || !autoFollowState.enabled || tailItemIndex < 0) return@LaunchedEffect
        withFrameNanos { }
        if (autoFollowState.enabled && !listState.isScrollInProgress) {
            snapTailToBottom(tailItemIndex)
        }
    }

    // 与 ChatScreen 一致：监听输入区高度、软键盘 IME 高度与尾项几何变化，.conflate() 平滑跟随；
    // 不把 autoFollowState 作为 effect key，避免松手后被动恢复跟随瞬间把视口强行弹回底部。
    val imeInsets = WindowInsets.ime
    LaunchedEffect(roomScrollKey, initialSettled, tailItemIndex) {
        if (!initialSettled || tailItemIndex < 0) return@LaunchedEffect
        snapshotFlow {
            val layout = listState.layoutInfo
            val target = layout.visibleItemsInfo.firstOrNull { it.index == tailItemIndex }
            listOf(
                currentComposerHeightPx,
                imeInsets.getBottom(density),
                layout.viewportEndOffset,
                layout.afterContentPadding,
                layout.totalItemsCount,
                target?.offset ?: Int.MIN_VALUE,
                target?.size ?: 0,
            )
        }.conflate().collect { geometry ->
            if (!autoFollowState.enabled || listState.isScrollInProgress) return@collect
            if (geometry[2] <= 0 || geometry[4] == 0) return@collect
            withFrameNanos { }
            if (autoFollowState.enabled && !listState.isScrollInProgress) {
                snapTailToBottom(tailItemIndex)
            }
        }
    }

    LaunchedEffect(roomScrollKey, tailItemIndex) {
        if (tailItemIndex < 0) return@LaunchedEffect
        snapshotFlow { listState.isScrollInProgress }.collect { scrolling ->
            if (scrolling || autoFollowState.enabled) return@collect
            val layout = listState.layoutInfo
            val contentEdge = layout.viewportEndOffset - layout.afterContentPadding
            val tailOverflow = layout.visibleItemsInfo.firstOrNull { it.index == tailItemIndex }
                ?.let { it.offset + it.size - contentEdge }
            val next = ChatAutoFollowPolicy.afterScrollSettled(
                state = autoFollowState,
                tailOverflowPx = tailOverflow,
                canScrollForward = listState.canScrollForward,
                tolerancePx = with(density) { ChatAutoFollowResumeTolerance.roundToPx() },
            )
            if (next != autoFollowState) autoFollowState = next
        }
    }

    // 剧场独立动效覆盖 + 实时生成阶段/Token 速率驱动 RunDockScope 点阵屏与浮岛光效
    val baseMotionStyles = LocalInfinityMotionStyles.current
    val theaterMotionStyles = remember(baseMotionStyles) { baseMotionStyles.forTheater() }
    val activeRunStartedAt = remember(state.liveState.activeRunId, isActive) {
        if (isActive) System.currentTimeMillis() else null
    }
    val isRetrying = isActive && state.liveState.retryAttempt > 0 && state.liveState.retryMaxAttempts > 0
    val activeRetryState = remember(isRetrying, state.liveState.retryAttempt, state.liveState.retryMaxAttempts, state.liveState.retryFailureCode) {
        if (!isRetrying) null else {
            val code = state.liveState.retryFailureCode?.let { raw ->
                GenerationFailureCode.entries.firstOrNull { it.name == raw }
            } ?: GenerationFailureCode.SERVER
            GenerationRetry(
                attempt = state.liveState.retryAttempt,
                maxAttempts = state.liveState.retryMaxAttempts,
                code = code,
                delayMs = 1_000L,
            )
        }
    }
    val theaterGenerationMotion = rememberGenerationMotion(
        phase = storyGenerationMotionPhase(state.liveState.phase),
        retry = activeRetryState,
        sessionKey = sessionId,
        tokenInput = TokenMotionInput(
            content = state.liveState.streamingText,
            reasoning = "",
            messageId = state.liveState.activeRunId,
            modelId = snapshot?.session?.modelId,
            runStartedAt = activeRunStartedAt,
            requestStartedAt = activeRunStartedAt,
            firstOutputAt = null,
            endedAt = null,
            actualTokens = null,
            eligibleUsage = false,
        ),
    )

    val hostLabel = stringResource(Res.string.theater_host_display_name)
    val retryDockTitle = if (isRetrying) {
        stringResource(Res.string.theater_rundock_retrying, state.liveState.retryAttempt, state.liveState.retryMaxAttempts)
    } else null
    val retrievalDockTitle = state.liveState.retrievalStatusText
        ?.takeIf { it.isNotBlank() && state.liveState.phase == StoryOrchestratorPhase.BUILDING_CONTEXT }
    val runDockTitle = retryDockTitle ?: retrievalDockTitle ?: run {
        val seat = state.liveState.activeSpeakerParticipantId?.let(participantsById::get)
        val speakerName = when {
            seat?.kind == "GM" -> hostLabel
            !state.liveState.activeSpeakerName.isNullOrBlank() -> state.liveState.activeSpeakerName
            else -> seat?.displayName
        }
        when (state.liveState.stage) {
            StoryLiveStage.PLAYER_INTENT_EXPANSION -> stringResource(Res.string.theater_rundock_expanding_intent)
            StoryLiveStage.COMPACTION -> stringResource(Res.string.theater_rundock_compacting)
            StoryLiveStage.HOST_PLANNING -> stringResource(Res.string.theater_rundock_host_planning)
            StoryLiveStage.HOST_SETTLEMENT -> stringResource(Res.string.theater_rundock_host_settlement)
            StoryLiveStage.NARRATOR -> stringResource(Res.string.theater_rundock_narrator)
            else -> when {
                !speakerName.isNullOrBlank() && state.liveState.phase == StoryOrchestratorPhase.EXECUTING_TOOLS ->
                    stringResource(Res.string.theater_rundock_actor_tools, speakerName)
                !speakerName.isNullOrBlank() ->
                    stringResource(Res.string.theater_rundock_actor_speaking, speakerName)
                else ->
                    stringResource(Res.string.theater_rundock_preparing)
            }
        }
    }
    val backgroundSignal = remember(snapshot?.roomConfig, state.backgroundStatus) {
        resolveTheaterBackgroundSignal(snapshot, state.backgroundStatus)
    }

    val hud = rememberTheaterHud(sessionId, snapshot, inspectorPreferenceStore)
    val stageLinks = remember(sessionId) { TheaterStageLinks() }
    CompositionLocalProvider(
        LocalTheaterHud provides hud,
        LocalTheaterStageLinks provides stageLinks,
        LocalInfinityMotionStyles provides theaterMotionStyles,
        LocalGenerationMotion provides theaterGenerationMotion,
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            // 与 ChatScreen 1:1 对齐的三形态检视器判定：
            // 宽屏（内屏/平板）：右缘独立 20dp 圆角悬浮/固定分栏卡片 + 收起态 24dp 可拖拽边缘条；
            // 竖屏外屏：同窗口 93% 熏黑毛玻璃上滑抽屉 + HorizontalPager 跟手横滑。
            val wideInspectorMode = LocalInfinityInspectorLayout.current || maxWidth >= 680.dp
            var previousWideInspectorMode by remember(sessionId) { mutableStateOf(wideInspectorMode) }
            val collapsingToNarrow = previousWideInspectorMode && !wideInspectorMode
            val cachedWideInspectorState = remember(sessionId, inspectorPreferenceStore) {
                if (inspectorPreferenceStore != null && !sessionId.isNullOrBlank()) {
                    readCachedTheaterInspectorState(inspectorPreferenceStore, sessionId)
                } else {
                    null
                }
            }
            var loadedWideInspectorState by remember(sessionId, inspectorPreferenceStore) {
                mutableStateOf(cachedWideInspectorState)
            }
            LaunchedEffect(sessionId, inspectorPreferenceStore, wideInspectorMode) {
                val store = inspectorPreferenceStore ?: return@LaunchedEffect
                if (!wideInspectorMode || sessionId.isNullOrBlank() || loadedWideInspectorState != null) {
                    return@LaunchedEffect
                }
                val loaded = withContext(theaterInspectorIoDispatcher) { store.read(sessionId) }
                val entry = loaded?.let(CachedTheaterInspectorState::Present) ?: CachedTheaterInspectorState.Absent
                putCachedTheaterInspectorState(store, sessionId, entry)
                loadedWideInspectorState = entry
            }
            val persistedWideInspectorState = (loadedWideInspectorState as? CachedTheaterInspectorState.Present)?.state
            val wideInspectorPrefsSettled = inspectorPreferenceStore == null ||
                sessionId.isNullOrBlank() ||
                loadedWideInspectorState != null
            val shouldApplyPersistedWide = wideInspectorMode &&
                !wideInspectorRestored &&
                !inspectorOpen &&
                persistedWideInspectorState != null
            val effectiveInspectorOpen = when {
                collapsingToNarrow -> false
                shouldApplyPersistedWide -> persistedWideInspectorState.open
                else -> inspectorOpen
            }
            val effectiveInspectorTab = if (shouldApplyPersistedWide) persistedWideInspectorState.tab else activeInspectorTab
            SideEffect {
                if (collapsingToNarrow) {
                    // 宽屏切回窄屏（折叠外屏 / 窗口缩窄 / 展开左列表）：收起抽屉但不覆盖已保存的宽屏偏好，
                    // 回到宽屏形态时再按该房间偏好恢复展开状态与页签。
                    inspectorOpen = false
                    wideInspectorRestored = false
                } else if (wideInspectorMode && !wideInspectorRestored && wideInspectorPrefsSettled) {
                    wideInspectorRestored = true
                    if (!inspectorOpen && persistedWideInspectorState != null) {
                        inspectorOpen = persistedWideInspectorState.open
                        activeInspectorTab = persistedWideInspectorState.tab
                    }
                }
                if (previousWideInspectorMode != wideInspectorMode) {
                    previousWideInspectorMode = wideInspectorMode
                }
            }
            val updateInspectorState: (Boolean, TheaterInspectorTab?) -> Unit = { nextOpen, nextTab ->
                val resolvedTab = nextTab ?: effectiveInspectorTab
                inspectorOpen = nextOpen
                activeInspectorTab = resolvedTab
                if (wideInspectorMode) {
                    wideInspectorRestored = true
                    val store = inspectorPreferenceStore
                    if (store != null && !sessionId.isNullOrBlank()) {
                        val saved = SavedTheaterInspectorState(open = nextOpen, tab = resolvedTab)
                        putCachedTheaterInspectorState(store, sessionId, CachedTheaterInspectorState.Present(saved))
                        loadedWideInspectorState = CachedTheaterInspectorState.Present(saved)
                        uiScope.launch(start = CoroutineStart.UNDISPATCHED) {
                            withContext(theaterInspectorIoDispatcher + NonCancellable) {
                                store.record(sessionId, open = nextOpen, tab = resolvedTab)
                            }
                        }
                    }
                }
            }
            val selectInspectorTab: (TheaterInspectorTab) -> Unit = { tab ->
                if (tab != effectiveInspectorTab) {
                    activeInspectorTab = tab
                    if (wideInspectorMode) {
                        wideInspectorRestored = true
                        val store = inspectorPreferenceStore
                        if (store != null && !sessionId.isNullOrBlank()) {
                            val saved = SavedTheaterInspectorState(open = effectiveInspectorOpen, tab = tab)
                            putCachedTheaterInspectorState(store, sessionId, CachedTheaterInspectorState.Present(saved))
                            loadedWideInspectorState = CachedTheaterInspectorState.Present(saved)
                            uiScope.launch(start = CoroutineStart.UNDISPATCHED) {
                                withContext(theaterInspectorIoDispatcher + NonCancellable) {
                                    store.record(sessionId, open = effectiveInspectorOpen, tab = tab)
                                }
                            }
                        }
                    }
                }
            }
            val hostMaxWidth = maxWidth
            val inspectorResize = com.promenar.infinity.ui.common.LocalInfinityInspectorResize.current
            var draggingInspectorWidth by remember { mutableStateOf<androidx.compose.ui.unit.Dp?>(null) }
            val customInspectorWidth = draggingInspectorWidth ?: inspectorResize?.persistedWidthDp?.dp
            val isResizingInspector = draggingInspectorWidth != null
            val inspectorWidth = com.promenar.infinity.ui.common.resolveDesktopInspectorWidth(
                windowWidth = hostMaxWidth,
                customWidth = customInspectorWidth,
                widened = inspectorWidened,
            )
            val inspectorFloats = infinityInspectorPlacement(maxWidth, inspectorWidth) == InfinityInspectorPlacement.Float
            val wideInspectorDockedOpen = wideInspectorMode && effectiveInspectorOpen && !inspectorFloats && inspectorHostReady
            val wideInspectorOverlayOpen = wideInspectorMode && effectiveInspectorOpen && inspectorFloats && inspectorHostReady
            val portraitDrawerOpen = !wideInspectorMode && effectiveInspectorOpen && inspectorHostReady
            val canRestoreToDocked = inspectorWidened && infinityInspectorCanDock(maxWidth, InfinityInspectorWidth)
            val dismissWideOverlay: () -> Unit = {
                if (canRestoreToDocked) inspectorWidened = false else updateInspectorState(false, null)
            }

            val animatedStageEndReserved by animateDpAsState(
                targetValue = if (wideInspectorDockedOpen) inspectorWidth + InfinityInspectorGutter else 0.dp,
                animationSpec = tween(if (animationsEnabled) 340 else 0, easing = androidx.compose.animation.core.FastOutSlowInEasing),
                label = "theater_inspector_reserved",
            )
            val stageEndReserved = if (isResizingInspector && wideInspectorDockedOpen) {
                inspectorWidth + InfinityInspectorGutter
            } else {
                animatedStageEndReserved
            }
            val stageStripInset by animateDpAsState(
                targetValue = if (wideInspectorMode && !wideInspectorDockedOpen && inspectorHostReady) {
                    infinityInspectorStripInset(maxWidth, InfinitySpacing.ChatMaxWidth, InfinitySpacing.ChatHorizontal)
                } else {
                    0.dp
                },
                animationSpec = tween(InfinityMotion.DurationMedium, easing = InfinityMotion.EmphasizedDecelerate),
                label = "theater_strip_inset",
            )

            val wideAmbientLayout = maxWidth >= 600.dp
            val effectiveSceneBackdropMode = snapshot?.effectiveSceneBackdropMode
                ?: state.theaterDefaultModels.sceneBackdropMode
            val effectiveSceneScrimLevel = snapshot?.effectiveSceneScrimLevel
                ?: state.theaterDefaultModels.sceneScrimLevel
            val effectiveOpaquePortraitPolicy = snapshot?.effectiveOpaquePortraitScenePolicy
                ?: state.theaterDefaultModels.opaquePortraitScenePolicy
            val activeSceneImagePath = remember(activeScene?.manifestJson, snapshot?.activeSceneViewId) {
                activeScene?.manifest()?.resolveImagePath(snapshot?.activeSceneViewId)?.takeIf(String::isNotBlank)
            }
            val sceneBackdropFileExists = snapshot?.activeSceneImageExists == true
            val sceneBackdropActive = activeScene != null &&
                effectiveSceneBackdropMode != StorySceneBackdropMode.OFF &&
                sceneBackdropFileExists
            val fullSceneBackdropActive = sceneBackdropActive &&
                effectiveSceneBackdropMode == StorySceneBackdropMode.FULLSCREEN
            val suppressOpaqueAmbientForScene = fullSceneBackdropActive &&
                ambientAsset != null &&
                !ambientAsset.hasAlpha &&
                effectiveOpaquePortraitPolicy == StoryOpaquePortraitScenePolicy.SCENE_FIRST
            val ambientActive = effectivePortraitMode == StoryPortraitDisplayMode.AMBIENT &&
                ambientActor != null && ambientAsset != null && !suppressOpaqueAmbientForScene
            val canClearView = ambientActive || fullSceneBackdropActive
            val compactScreen = maxWidth < 520.dp
            val readings = hud?.selected.orEmpty()

            // 收放检视器时，舞台、消息和输入岛使用同一条移动边界。分栏压缩时将人物移至上方。
            val dock = (stageEndReserved.value / (inspectorWidth + InfinityInspectorGutter).value.coerceAtLeast(1f))
                .coerceIn(0f, 1f)
            val freeSpan = (maxWidth - stageEndReserved).coerceAtLeast(1.dp)
            val readingWidth = minOf(maxWidth * .57f, freeSpan)
            val centeredSpan = minOf(InfinitySpacing.ChatMaxWidth, freeSpan)
            val header = theaterHeaderLayout(ambientActive, readings.isNotEmpty(), density.fontScale)
            val presence by animateFloatAsState(
                targetValue = if (ambientActive) 1f else 0f,
                animationSpec = tween(if (animationsEnabled) 300 else 0),
                label = "融景留白",
            )
            val split = if (wideAmbientLayout) presence else 0f
            val compactFraction = if (wideAmbientLayout) dock else 1f
            val textLeft = (freeSpan - centeredSpan) * .5f * (1f - split)
            val textSpan = centeredSpan * (1f - split) + (readingWidth * (1f - dock) + freeSpan * dock) * split
            // 检视器自身已逐帧收放，只对立绘显隐和读数高度做补间，防止二次滞后。
            val compactHeight by animateDpAsState(
                header.height.dp, tween(if (animationsEnabled) 300 else 0), label = "人物与读数"
            )
            val bar by animateDpAsState(
                header.meter.dp, tween(if (animationsEnabled) 300 else 0), label = "状态留白"
            )
            val band = header.reserved(compactFraction, compactHeight.value, bar.value).dp

            LaunchedEffect(canClearView) {
                if (!canClearView && clearViewMode) clearViewMode = false
            }

            val handleTogglePerspective: () -> Unit = {
                if (!state.isDirectorParticipation) {
                    when {
                        state.isDirectorView -> onSwitchPerspective(StoryPerspective.PLAYER)
                        state.isSpoilerLocked -> unlockConfirmOpen = true
                        else -> onSwitchPerspective(StoryPerspective.DIRECTOR)
                    }
                }
            }
            val openInspectorAt: (TheaterInspectorTab) -> Unit = { tab ->
                updateInspectorState(true, tab)
                if (!wideInspectorMode && onToggleListPane != null && listPaneExpanded == true) {
                    onToggleListPane()
                }
            }
            val openSettingsSection: (TheaterSettingsSectionTarget) -> Unit = { target ->
                settingsSectionTarget = target
                settingsSectionNonce += 1
                openInspectorAt(TheaterInspectorTab.SETTINGS)
            }

            val composerSurface = LocalInfinityMotionStyles.current.surface
            val stageBackdrop = rememberBackdropSource(
                enabled = composerSurface == ComposerSurfaceStyle.FROSTED,
            )
            val itemsList = snapshot?.timeline.orEmpty()
            val lastVisibleIdx = remember(itemsList) {
                itemsList.indexOfLast { it is StoryTimelineItem.Visible }
            }

            // 三形态共用的 HorizontalPager 检视器正文（与 ChatScreen renderInspectorBody 同构）
            val renderInspectorPager: @Composable (Boolean) -> Unit = { animateSwitch ->
                val navigation = rememberTheaterInspectorPager(
                    sessionId = sessionId,
                    selected = effectiveInspectorTab,
                    onSelect = selectInspectorTab,
                    motion = animationsEnabled && (animateSwitch || LocalPlatformCapabilities.current.isDesktop),
                )
                val tabs = navigation.pages
                HorizontalPager(
                    state = navigation.state,
                    beyondViewportPageCount = 0,
                    userScrollEnabled = !inspectorSubpageOpen && !navigation.switching,
                    key = { tabs[it].name },
                    modifier = Modifier
                        .fillMaxSize()
                        .clipToBounds(),
                ) { pageIndex ->
                    if (snapshot != null) {
                        TheaterInspectorTabContent(
                            snapshot = snapshot,
                            tab = tabs[pageIndex],
                            isDirectorView = state.isDirectorView,
                            libraryCharacters = state.libraryCharacters,
                            libraryScenes = state.libraryScenes,
                            libraryPersonas = state.libraryPersonas,
                            libraryLorebooks = state.libraryLorebooks,
                            theaterDefaultModels = state.theaterDefaultModels,
                            dailyAgents = state.dailyAgents,
                            backgroundStatus = state.backgroundStatus,
                            isSpoilerLocked = state.isSpoilerLocked,
                            docked = wideInspectorMode,
                            settingsSectionTarget = settingsSectionTarget,
                            settingsSectionNonce = settingsSectionNonce,
                            onSelectTab = selectInspectorTab,
                            onSubpageOpenChanged = { inspectorSubpageOpen = it },
                            onTogglePerspective = handleTogglePerspective,
                            onRequestUnlock = { unlockConfirmOpen = true },
                            onTogglePresence = onTogglePresence,
                            onUpdateParticipantInRoom = onUpdateParticipantInRoom,
                            onRemoveParticipant = onRemoveParticipant,
                            onArchiveParticipant = onArchiveParticipant,
                            onUnarchiveParticipant = onUnarchiveParticipant,
                            onSaveRoomActorToLibrary = onSaveRoomActorToLibrary,
                            onAddCharacter = onAddCharacter,
                            onAddGuestAgent = onAddGuestAgent,
                            onAddManualStateField = onAddManualStateField,
                            onUpdateManualStateField = onUpdateManualStateField,
                            onDeleteManualStateField = onDeleteManualStateField,
                            onReorderOrMoveManualStateField = onReorderOrMoveManualStateField,
                            onUpdateStateFieldVisibility = onUpdateStateFieldVisibility,
                            onNarrowNpcPublicFields = onNarrowNpcPublicFields,
                            onUpdateRoomModel = onUpdateRoomModel,
                            onUpdateRoomPortraitMode = onUpdateRoomPortraitMode,
                            onUpdateScenePresentation = onUpdateScenePresentation,
                            onBindLorebook = onBindLorebook,
                            onUnbindLorebook = onUnbindLorebook,
                            onRefreshLorebook = onRefreshLorebook,
                            onSwitchPlayerPersona = onSwitchPlayerPersona,
                            onUpdatePlayerPersona = onUpdatePlayerPersona,
                            onUpdateRoomSettings = onUpdateRoomSettings,
                            onUpdateRoomConfig = onUpdateRoomConfig,
                            onUpdateRoomScenario = onUpdateRoomScenario,
                            onRetryBackgroundTasks = onRetryBackgroundTasks,
                            onUpdateExternalKnowledge = onUpdateExternalKnowledge,
                            onLoadExternalSources = onLoadExternalSources,
                            onLoadCollectionChapters = onLoadCollectionChapters,
                            onUpsertStateRule = onUpsertStateRule,
                            onRemoveStateRule = onRemoveStateRule,
                            onUpdateRelations = onUpdateRelations,
                            onRequestCreateBookmark = {
                                val anchorId = snapshot.room.activeHeadMessageId
                                    ?: snapshot.timeline.filterIsInstance<StoryTimelineItem.Visible>().lastOrNull()?.messageId
                                if (anchorId != null) {
                                    val nextIdx = snapshot.bookmarks.size + 1
                                    val defaultTitle = snapshot.scenario.currentAct.trim().takeIf(String::isNotEmpty)
                                        ?: "$defaultActLabel #$nextIdx"
                                    creatingBookmarkAnchor = anchorId to defaultTitle
                                }
                            },
                            onRequestEditBookmark = { editingBookmarkTarget = it },
                            onRequestRestoreBookmark = { restoringBookmarkTarget = it },
                            onRequestCompileChapter = {
                                if (!wideInspectorMode) updateInspectorState(false, null)
                                chapterCompileSheetOpen = true
                            },
                            onSetRoomPortraitOverride = onSetRoomPortraitOverride,
                            onBatchSetRoomPortraitOverrides = onBatchSetRoomPortraitOverrides,
                            onClearRoomPortraitOverride = onClearRoomPortraitOverride,
                            onRequestCloneRoom = { cloneRoomDialogOpen = true },
                            onRequestResetRoom = { resetRoomConfirmOpen = true },
                            exportingProduction = exportingProduction,
                            resolveStudioMediaFile = resolveStudioMediaFile,
                            onOpenBindStudio = {
                                if (!wideInspectorMode) updateInspectorState(false, null)
                                bindStudioSheetOpen = true
                            },
                            onOpenStudioSession = { studioId -> onOpenStudioSession(studioId, false) },
                            onSetActiveRoomScene = { bindingId, syncCast ->
                                onSetActiveRoomScene(bindingId, syncCast, null)
                            },
                            onRequestEditSceneCast = { scene ->
                                if (!wideInspectorMode) updateInspectorState(false, null)
                                editingSceneCastTarget = scene
                            },
                            onBindLibraryScene = onBindLibraryScene,
                            onUnbindRoomScene = onUnbindRoomScene,
                            onRequestDrawNewScene = {
                                val anchorId = snapshot.room.activeHeadMessageId
                                    ?: snapshot.timeline.filterIsInstance<StoryTimelineItem.Visible>().lastOrNull()?.messageId
                                if (anchorId != null) {
                                    if (!wideInspectorMode) updateInspectorState(false, null)
                                    generateMediaDraft = TheaterGenerateMediaSheetDraft(
                                        anchorMessageId = anchorId,
                                        initialKind = StoryStageMediaKind.IMAGE,
                                        initialParticipantIds = emptyList(),
                                        initialPurpose = StoryStageMediaPurpose.SCENE_BACKDROP,
                                        initialReplaceActiveScene = true,
                                    )
                                } else {
                                    stageNotice?.show(
                                        InfinityNoticeSeverity.INFO,
                                        emptyStageHint,
                                        source = InfinityNoticeSource.THEATER,
                                    )
                                }
                            },
                            onOpenStageImageLightbox = { media -> stageImageLightboxMediaId = media.id },
                            onPlayStageVideo = { media, file -> stageVideoPlayerTarget = media to file },
                            onExportToProduction = triggerExportProduction,
                            onUpdateStudioConfig = onUpdateStudioConfig,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                }
            }

            val supportsTouchLock = !LocalPlatformCapabilities.current.isDesktop
            if (supportsTouchLock && touchLocked) {
                TheaterStageTouchLockOverlay(
                    isGenerating = isActive,
                    stepLabel = runDockTitle,
                    startedAtMs = activeRunStartedAt,
                    unlock = touchLockUnlock,
                    onUnlock = { touchLocked = false },
                )
            }

            Scaffold(
                containerColor = scheme.background,
                topBar = {
                    run {
                        TheaterStageTopBar(
                            backdrop = stageBackdrop,
                            title = snapshot?.session?.title ?: stringResource(Res.string.theater_title),
                            snapshot = snapshot,
                            isDirectorView = state.isDirectorView,
                            isSpoilerLocked = state.isSpoilerLocked,
                            showDivider = showTopBarDivider && band == 0.dp && !ambientActive && !fullSceneBackdropActive,
                            showBackButton = showBackButton,
                            listPaneExpanded = listPaneExpanded,
                            onToggleListPane = onToggleListPane,
                            onNavigateBack = onNavigateBack,
                            wideInspectorMode = wideInspectorMode,
                            isGenerating = isActive,
                            backgroundSignal = backgroundSignal,
                            showClearViewButton = canClearView,
                            hasPresentHost = hasPresentHost,
                            onToggleClearView = { clearViewMode = !clearViewMode },
                            onRenameRoom = {
                                renameDraft = snapshot?.session?.title.orEmpty()
                                renameDialogOpen = true
                            },
                            onSelectScheduling = { sched ->
                                onUpdateRoomSettings(sched, null, null, null)
                            },
                            onOpenLorebooksSettings = { openSettingsSection(TheaterSettingsSectionTarget.LOREBOOKS) },
                            onOpenExternalKnowledgeSettings = { openSettingsSection(TheaterSettingsSectionTarget.EXTERNAL_KNOWLEDGE) },
                            onOpenStudioInspector = { openInspectorAt(TheaterInspectorTab.STUDIO) },
                            onSelectActiveScene = { bindingId, viewId, syncCast ->
                                onSetActiveRoomScene(bindingId, syncCast, viewId)
                            },
                            onTogglePerspective = handleTogglePerspective,
                            onLockTouch = { touchLocked = true },
                            onOpenPortraitInspector = { openInspectorAt(effectiveInspectorTab) },
                            onOpenRoomSettings = { openSettingsSection(TheaterSettingsSectionTarget.NONE) },
                            onRequestUnlock = { unlockConfirmOpen = true },
                            onRequestDeleteRoom = { deleteRoomConfirmOpen = true },
                            onRequestCloneRoom = { cloneRoomDialogOpen = true },
                            onRequestResetRoom = { resetRoomConfirmOpen = true },
                        )
                    }
                },
            ) { scaffoldPadding ->
                val topBarInset = scaffoldPadding.calculateTopPadding()
                val layoutDirection = LocalLayoutDirection.current
                val stageContentModifier = Modifier
                    .fillMaxSize()
                    .padding(
                        start = scaffoldPadding.calculateStartPadding(layoutDirection),
                        end = scaffoldPadding.calculateEndPadding(layoutDirection),
                        bottom = scaffoldPadding.calculateBottomPadding(),
                    )
                    .padding(end = stageEndReserved)
                    .imePadding()
                val focusManager = LocalFocusManager.current
                val showWallpaper = wallpaperConfig.isActive && !ambientActive && !fullSceneBackdropActive

                Box(modifier = Modifier.fillMaxSize()) {
                    // Layer 1（背景录制源）：聊天壁纸 / 全画幅场景立绘 / 融景立绘 + 全高消息列表整体录制，顶栏、浮岛与毛玻璃检视器实时折射
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .composerBackdropSource(stageBackdrop),
                    ) {
                        if (showWallpaper) {
                            ChatWallpaperLayer(
                                config = wallpaperConfig,
                                dark = wallpaperDark,
                                modifier = Modifier.fillMaxSize(),
                            )
                        }
                        if (sceneBackdropActive) {
                            TheaterStageSceneBackdrop(
                                activeScene = activeScene,
                                activeViewId = snapshot?.activeSceneViewId,
                                backdropMode = effectiveSceneBackdropMode,
                                scrimLevel = effectiveSceneScrimLevel,
                                wideLayout = wideAmbientLayout,
                                clearViewMode = false,
                                sceneImageExists = snapshot?.activeSceneImageExists,
                                modifier = if (fullSceneBackdropActive) Modifier.fillMaxSize() else Modifier.align(Alignment.TopCenter),
                            )
                        }
                        if (sceneBackdropActive || presence > 0f || bar > 0.dp || ambientActive || readings.isNotEmpty()) {
                            // 权限或席位集合变化时销毁旧图层，避免在新视角过渡期间短暂保留上一个视角的内容。
                            androidx.compose.runtime.key(sessionId, state.isDirectorView, presentPortraitActors.map { it.id }) {
                                FusionStage(
                                    actor = if (presence > 0f && ambientAsset != null &&
                                        !suppressOpaqueAmbientForScene
                                    ) {
                                        FocusPortrait(
                                            art = ambientAsset,
                                            name = ambientActor.displayName,
                                            canCycle = presentPortraitActors.size > 1,
                                            motion = !clearViewMode,
                                        )
                                    } else null,
                                    scenePath = activeSceneImagePath.takeIf { sceneBackdropActive },
                                    sceneName = activeScene?.name.takeIf { sceneBackdropActive },
                                    scrimLevel = effectiveSceneScrimLevel,
                                    wallpaper = showWallpaper,
                                    wide = wideAmbientLayout,
                                    fold = dock,
                                    bar = bar,
                                    compactHeight = compactHeight,
                                    band = band,
                                    readSpan = textSpan,
                                    readStart = textLeft,
                                    top = topBarInset,
                                    core = readings,
                                    visibility = presence,
                                    cycle = {
                                        if (presentPortraitActors.size > 1) {
                                            manualFocusActorId = presentPortraitActors[(ambientIndex + 1) % presentPortraitActors.size].id
                                        } else if (ambientActor != null) {
                                            lightboxTarget = ambientActor to ambientMood
                                        }
                                    },
                                    zoom = { if (ambientActor != null) lightboxTarget = ambientActor to ambientMood },
                                    open = {
                                        stageLinks.board = true
                                        openInspectorAt(TheaterInspectorTab.STATE)
                                    },
                                    studio = {
                                        stageLinks.scenes = true
                                        openInspectorAt(TheaterInspectorTab.STUDIO)
                                    },
                                    modifier = Modifier.fillMaxSize().padding(end = stageEndReserved),
                                )
                            }
                        }

                        Box(
                            modifier = stageContentModifier
                                .padding(top = if (band > 0.dp) topBarInset + band else 0.dp)
                                .clipToBounds()
                                .wrapContentSize(Alignment.CenterStart),
                        ) {
                            val listAlignmentModifier = Modifier.align(Alignment.TopStart)
                                .padding(start = textLeft)
                                .widthIn(min = textSpan, max = textSpan)
                                .fillMaxHeight()
                            val listTopPadding = if (band > 0.dp) 8.dp else topBarInset + 8.dp
                            val horizontalStart = 14.dp
                            val horizontalEnd = horizontalStart + stageStripInset * (1f - split)

                            LazyColumn(
                                state = listState,
                                modifier = listAlignmentModifier
                                    .then(
                                        if (band > 0.dp) Modifier.stageReadingEdge(listState)
                                        else Modifier
                                    )
                                    .nestedScroll(userScrollConnection)
                                    .graphicsLayer {
                                        alpha = if (initialSettled || tailItemIndex < 0) 1f else 0f
                                        // 等待下一次滚动校正时仅对齐尾部溢出的距离，不改变用户手动回看时的锚点。
                                        if (initialSettled && autoFollowState.enabled && !listState.isScrollInProgress && !inInspection) {
                                            val info = listState.layoutInfo
                                            val tail = info.visibleItemsInfo.lastOrNull { it.index == tailItemIndex }
                                            if (tail != null) {
                                                val overflow = tail.offset + tail.size - info.viewportEndOffset + info.afterContentPadding
                                                translationY = -overflow.coerceAtLeast(0).toFloat()
                                            }
                                        }
                                    }
                                    .pointerInput(focusManager) {
                                        detectTapGestures(onLongPress = {}, onTap = { focusManager.clearFocus() })
                                    },
                                contentPadding = PaddingValues(
                                    start = horizontalStart,
                                    top = listTopPadding,
                                    end = horizontalEnd,
                                    bottom = composerInsets.contentBottom + generatingExtraBottom,
                                ),
                            ) {
                                if (showHistoryHeader) {
                                    item(key = HISTORY_WINDOW_HEADER_KEY, contentType = "history_window_header") {
                                        HistoryWindowHeader(
                                            segments = if (state.historyWindow.loadingOlder) {
                                                listOf(stringResource(Res.string.history_window_loading_older))
                                            } else {
                                                listOf(
                                                    stringResource(Res.string.history_window_load_older_theater),
                                                    stringResource(Res.string.history_window_remaining_count, state.historyWindow.remainingCount),
                                                )
                                            },
                                            loading = state.historyWindow.loadingOlder,
                                            onLoadOlder = onLoadOlderHistory,
                                        )
                                    }
                                }

                                if (!state.loading && itemsList.isEmpty() && !isActive) {
                                    item(key = "empty-stage", contentType = "empty_stage") {
                                        TheaterStageEmptyPlaceholder(
                                            roomTitle = snapshot?.session?.title ?: stringResource(Res.string.theater_title),
                                        )
                                    }
                                }

                                itemsIndexed(
                                    items = itemsList,
                                    key = { _, item ->
                                        when (item) {
                                            is StoryTimelineItem.Visible -> item.messageId
                                            is StoryTimelineItem.HiddenPrivateEvent -> "hidden-${item.createdAt}-${item.participantNames.joinToString()}"
                                        }
                                    },
                                    contentType = { _, item ->
                                        when (item) {
                                            is StoryTimelineItem.HiddenPrivateEvent -> "hidden_private"
                                            is StoryTimelineItem.Visible -> item.authorKind
                                        }
                                    },
                                ) { idx, item ->
                                    val spacingBefore = 12.dp
                                    // Frame-0 同步匹配待执行分叉：首帧即以 progress=0 渲染分叉后代，杜绝 1 帧硬闪
                                    val liveBranchTransition = activeBranchTransition
                                    val effectiveForkIndex = when {
                                        matchedPendingForkIndex != null && pendingBranchSwitch != null -> matchedPendingForkIndex
                                        liveBranchTransition != null -> liveBranchTransition.forkIndex
                                        else -> null
                                    }
                                    val effectiveDirection = when {
                                        matchedPendingForkIndex != null && pendingBranchSwitch != null -> pendingBranchSwitch!!.direction
                                        liveBranchTransition != null -> liveBranchTransition.direction
                                        else -> 0
                                    }
                                    val effectiveProgress = if (matchedPendingForkIndex != null && pendingBranchSwitch != null) {
                                        0f
                                    } else {
                                        branchAnimProgress.value
                                    }
                                    val inBranchTransition = effectiveForkIndex != null && idx >= effectiveForkIndex
                                    val branchMotion = if (inBranchTransition) {
                                        TheaterBranchTransitionPolicy.computeItemMotion(
                                            itemIndex = idx,
                                            forkIndex = effectiveForkIndex,
                                            direction = effectiveDirection,
                                            progress = effectiveProgress,
                                            slideDistancePx = branchSlideDistancePx,
                                            animationsEnabled = animationsEnabled,
                                        )
                                    } else {
                                        null
                                    }
                                    val isGraduated = item is StoryTimelineItem.Visible &&
                                        (item.messageId in graduatedMessageIds || item.syncSegments.any { it.messageId in graduatedMessageIds })
                                    Column(
                                        modifier = Modifier
                                            .animateItem(
                                                fadeInSpec = if (inBranchTransition || !animationsEnabled || isGraduated) null else TheaterItemFadeIn,
                                                placementSpec = null,
                                                fadeOutSpec = if (animationsEnabled) TheaterItemFadeOut else null,
                                            )
                                            .graphicsLayer {
                                                if (branchMotion != null) {
                                                    alpha = branchMotion.alpha
                                                    translationX = branchMotion.translationX
                                                }
                                            }
                                            .stageTurnArrival(
                                                animationsEnabled && isGraduated && idx == itemsList.lastIndex && !inBranchTransition,
                                                (item as? StoryTimelineItem.Visible)?.messageId,
                                                turnSize,
                                            )
                                            .stageThread((item as? StoryTimelineItem.Visible)?.authorKind, idx, threadLast, spacingBefore)
                                            .padding(top = spacingBefore),
                                    ) {
                                        when (item) {
                                            is StoryTimelineItem.HiddenPrivateEvent -> TheaterStageHiddenPrivateRow(item = item)
                                            is StoryTimelineItem.Visible -> {
                                                val seat = item.participantId?.let(participantsById::get)
                                                val resolvedPortrait = seat?.takeIf { it.kind != "GM" }?.resolvePortrait(item.expressionMood)
                                                TheaterStageVisibleRow(
                                                    item = item,
                                                    fontSize = sessionFontSize,
                                                    isDirectorView = state.isDirectorView,
                                                    readAloudPhase = readAloudState.phaseFor(item.messageId),
                                                    busy = isActive,
                                                    portraitMode = if (suppressOpaqueAmbientForScene && effectivePortraitMode == StoryPortraitDisplayMode.AMBIENT) {
                                                        StoryPortraitDisplayMode.CARD_BACKDROP
                                                    } else {
                                                        effectivePortraitMode
                                                    },
                                                    portraitAsset = resolvedPortrait,
                                                    compactScreen = compactScreen,
                                                    allowInlineAnimatedGif = idx == lastVisibleIdx,
                                                    frostedReadable = showWallpaper,
                                                    onOpenPortrait = if (seat != null && resolvedPortrait != null) {
                                                        { lightboxTarget = seat to item.expressionMood }
                                                    } else {
                                                        null
                                                    },
                                                    onCopy = { onCopyMessage(item.content) },
                                                    onSelectText = { selectTextTarget = item },
                                                    onReadAloud = { onReadAloud(item) },
                                                    onReroll = {
                                                        pendingBranchSwitch = null
                                                        activeBranchTransition = null
                                                        autoFollowState = ChatAutoFollowState.FOLLOWING
                                                        onReroll(item.messageId)
                                                    },
                                                    onRegeneratePlayer = {
                                                        pendingBranchSwitch = null
                                                        activeBranchTransition = null
                                                        autoFollowState = ChatAutoFollowState.FOLLOWING
                                                        onRegenerateFromPlayer(item.messageId)
                                                    },
                                                    onEditPlayerSubmit = { newContent, expandIntent ->
                                                        pendingBranchSwitch = null
                                                        activeBranchTransition = null
                                                        autoFollowState = ChatAutoFollowState.FOLLOWING
                                                        onEditAndRegeneratePlayer(item.messageId, newContent, expandIntent)
                                                    },
                                                    onEditSyncTurn = {
                                                        editingSyncTurnTarget = item
                                                    },
                                                    onEditInlineSubmit = { newContent ->
                                                        onEditMessage(item.messageId, newContent)
                                                    },
                                                    onRequestDelete = { deleteMessageTarget = item },
                                                    onSettleWorldEffects = {
                                                        pendingBranchSwitch = null
                                                        activeBranchTransition = null
                                                        autoFollowState = ChatAutoFollowState.FOLLOWING
                                                        onSettleWorldEffects(item.messageId)
                                                    },
                                                    onSwitchBranch = { targetId, direction ->
                                                        handleSwitchBranchWithTransition(item.messageId, targetId, direction)
                                                    },
                                                    onCreateBookmark = {
                                                        val nextIdx = (snapshot?.bookmarks?.size ?: 0) + 1
                                                        val defaultTitle = snapshot?.scenario?.currentAct?.trim()?.takeIf(String::isNotEmpty)
                                                            ?: "$defaultActLabel #$nextIdx"
                                                        creatingBookmarkAnchor = item.messageId to defaultTitle
                                                    },
                                                    stageMediaItems = snapshot?.stageMediaByAnchor?.get(item.messageId).orEmpty(),
                                                    mediaSuggestion = snapshot?.mediaSuggestionsByAnchor?.get(item.messageId),
                                                    castProposals = snapshot?.castProposalsByAnchor?.get(item.messageId).orEmpty(),
                                                    resolveStudioMediaFile = resolveStudioMediaFile,
                                                    onRequestDrawMedia = {
                                                        generateMediaDraft = TheaterGenerateMediaSheetDraft(
                                                            anchorMessageId = item.messageId,
                                                            initialKind = StoryStageMediaKind.IMAGE,
                                                        )
                                                    },
                                                    onSelectStageMediaCandidate = onSelectStageMediaCandidate,
                                                    onOpenStudioSession = { studioId -> onOpenStudioSession(studioId, false) },
                                                    onCancelStageMedia = onCancelStageMedia,
                                                    onSyncStageMedia = onSyncStageMedia,
                                                    onSetStageMediaAsScene = { media -> promoteSceneTarget = media to false },
                                                    onSaveStageMediaToLibrary = { media -> promoteSceneTarget = media to true },
                                                    onAnimateStageMedia = { media ->
                                                        generateMediaDraft = TheaterGenerateMediaSheetDraft(
                                                            anchorMessageId = item.messageId,
                                                            initialKind = StoryStageMediaKind.VIDEO,
                                                            initialPrompt = media.prompt,
                                                            firstFrameMediaId = media.id,
                                                        )
                                                    },
                                                    onRegenerateStageMedia = { media ->
                                                        generateMediaDraft = TheaterGenerateMediaSheetDraft(
                                                            anchorMessageId = item.messageId,
                                                            initialKind = media.kind,
                                                            initialPrompt = media.prompt,
                                                            initialParticipantIds = media.participantIds.takeIf { it.isNotEmpty() },
                                                            initialSceneBindingIds = listOfNotNull(media.sceneBindingId).takeIf { it.isNotEmpty() },
                                                        )
                                                    },
                                                    onExportToProduction = triggerExportProduction,
                                                    onDeleteStageMedia = onDeleteStageMedia,
                                                    onOpenStageImageLightbox = { media -> stageImageLightboxMediaId = media.id },
                                                    onPlayStageVideo = { media, file -> stageVideoPlayerTarget = media to file },
                                                    onEditSuggestion = { suggestion ->
                                                        val isSceneSuggest = suggestion.purpose == StoryStageMediaPurpose.SCENE_BACKDROP
                                                        generateMediaDraft = TheaterGenerateMediaSheetDraft(
                                                            anchorMessageId = item.messageId,
                                                            initialKind = suggestion.kind,
                                                            initialPrompt = suggestion.prompt,
                                                            initialParticipantIds = suggestion.participantIds.takeIf { it.isNotEmpty() },
                                                            initialSceneBindingIds = listOfNotNull(suggestion.sceneBindingId).takeIf { it.isNotEmpty() },
                                                            suggestionId = suggestion.id,
                                                            initialPurpose = suggestion.purpose,
                                                            initialReplaceActiveScene = isSceneSuggest,
                                                            initialTargetSceneName = suggestion.sceneName,
                                                        )
                                                    },
                                                    onConfirmSuggestion = { suggestion ->
                                                        val isSceneSuggest = suggestion.purpose == StoryStageMediaPurpose.SCENE_BACKDROP
                                                        if (snapshot?.studioSessionId == null) {
                                                            generateMediaDraft = TheaterGenerateMediaSheetDraft(
                                                                anchorMessageId = item.messageId,
                                                                initialKind = suggestion.kind,
                                                                initialPrompt = suggestion.prompt,
                                                                initialParticipantIds = suggestion.participantIds.takeIf { it.isNotEmpty() },
                                                                initialSceneBindingIds = listOfNotNull(suggestion.sceneBindingId).takeIf { it.isNotEmpty() },
                                                                suggestionId = suggestion.id,
                                                                initialPurpose = suggestion.purpose,
                                                                initialReplaceActiveScene = isSceneSuggest,
                                                                initialTargetSceneName = suggestion.sceneName,
                                                            )
                                                        } else {
                                                            val studioCfg = snapshot.studioConfig
                                                            onDispatchStageMedia(
                                                                TheaterStudioDispatchRequest(
                                                                    anchorMessageId = item.messageId,
                                                                    kind = suggestion.kind,
                                                                    userPrompt = suggestion.prompt,
                                                                    aspectRatio = studioCfg.defaultAspectRatio,
                                                                    durationSeconds = if (suggestion.kind == StoryStageMediaKind.VIDEO) {
                                                                        studioCfg.defaultVideoDurationSeconds
                                                                    } else null,
                                                                    selectedParticipantIds = suggestion.participantIds,
                                                                    selectedSceneBindingIds = listOfNotNull(
                                                                        suggestion.sceneBindingId ?: snapshot.activeSceneBindingId,
                                                                    ),
                                                                    suggestionId = suggestion.id,
                                                                    purpose = suggestion.purpose,
                                                                    replaceActiveScene = isSceneSuggest,
                                                                    targetSceneName = suggestion.sceneName,
                                                                ),
                                                            )
                                                        }
                                                    },
                                                    onDismissSuggestion = { suggestion -> onDismissMediaSuggestion(suggestion.id) },
                                                    onConfirmCastProposalDirect = { proposal ->
                                                        onConfirmCastProposal(proposal, null, false)
                                                    },
                                                    onTweakCastProposal = { proposal ->
                                                        tweakCastProposal = proposal
                                                    },
                                                    onInspectCastProposalCard = { proposal ->
                                                        inspectLibraryProposal = proposal
                                                    },
                                                    onMarkCastProposalAbsentInstead = onMarkCastProposalAbsentInstead,
                                                    onReviewCastProposalDiff = { proposal ->
                                                        reviewDiffProposal = proposal
                                                    },
                                                    onDismissCastProposal = { proposal ->
                                                        onDismissCastProposal(proposal.id)
                                                    },
                                                )
                                            }
                                        }
                                    }
                                }

                                if (activePendingCommit != null) {
                                    item(key = "pending-commit", contentType = "pending_commit") {
                                        // 同一轮提交中，流式光标退场后保留已占高度，判定和操作行逐步接替。
                                        val liveHeight = remember(activePendingCommit.committedMessageIds) {
                                            if (turnSize.runId == state.liveState.activeRunId && turnSize.runId != null &&
                                                !showLiveStreamingRow
                                            ) turnSize.height else 0
                                        }
                                        Column(
                                            modifier = Modifier
                                                .animateItem(fadeInSpec = null, placementSpec = null, fadeOutSpec = null)
                                                .onSizeChanged {
                                                    turnSize.pendingId = activePendingCommit.committedMessageIds.singleOrNull()
                                                    turnSize.height = it.height
                                                }
                                                .heightIn(min = with(density) { liveHeight.toDp() })
                                                .stageThread(
                                                    threadAuthor(activePendingCommit.stage, activePendingCommit.speakerParticipantId),
                                                    timelineSize, threadLast, 12.dp,
                                                )
                                                .padding(top = 12.dp),
                                        ) {
                                            TheaterStagePendingCommitRow(
                                                pending = activePendingCommit,
                                                participants = snapshot?.participants.orEmpty(),
                                                fontSize = sessionFontSize,
                                                frostedReadable = showWallpaper,
                                            )
                                        }
                                    }
                                }

                                if (showLiveStreamingRow) {
                                    item(key = "live-streaming", contentType = "live_streaming") {
                                        Column(
                                            modifier = Modifier
                                                .animateItem(
                                                    fadeInSpec = if (animationsEnabled && state.liveState.syncExpansionDrafts.isEmpty()) {
                                                        TheaterItemFadeIn
                                                    } else {
                                                        null
                                                    },
                                                    placementSpec = null,
                                                    fadeOutSpec = null,
                                                )
                                                .stageLiveEntry(animationsEnabled && state.liveState.syncExpansionDrafts.isEmpty())
                                                .onSizeChanged {
                                                    turnSize.height = it.height
                                                    turnSize.pendingId = null
                                                    turnSize.runId = state.liveState.activeRunId
                                                }
                                                .stageThread(
                                                    threadAuthor(state.liveState.stage, state.liveState.activeSpeakerParticipantId),
                                                    timelineSize + pendingCommitCount, threadLast, 12.dp,
                                                )
                                                .padding(top = 12.dp),
                                        ) {
                                            TheaterStageStreamingRow(
                                                liveState = state.liveState,
                                                participants = snapshot?.participants.orEmpty(),
                                                fontSize = sessionFontSize,
                                            )
                                        }
                                    }
                                }

                                if (activeRecovery != null) {
                                    item(key = "recoverable-failure-${activeRecovery.errorSeq}", contentType = "recoverable_failure") {
                                        TheaterStageFailureRecoveryRow(
                                            failure = activeRecovery,
                                            onRetry = {
                                                autoFollowState = ChatAutoFollowState.FOLLOWING
                                                onRetryFailedTurn()
                                            },
                                            onDismiss = onDismissFailedTurn,
                                            modifier = Modifier
                                                .animateItem(
                                                    fadeInSpec = if (animationsEnabled) TheaterItemFadeIn else null,
                                                    placementSpec = null,
                                                    fadeOutSpec = null,
                                                )
                                                .padding(top = 14.dp),
                                        )
                                    }
                                }

                                item(key = "theater_bottom_spacer", contentType = "bottom_spacer") {
                                    Spacer(
                                        modifier = Modifier.height(
                                            chatItemSpacing(
                                                previous = null,
                                                current = ChatItemKind.ASSISTANT,
                                                isLast = true,
                                            ).afterDp.dp,
                                        ),
                                    )
                                }
                            }
                        }
                    }

                    // Layer 2（背景录制源之外，杜绝自录制递归）：骨架屏 + 悬浮输入岛 + 桌宠 + 一键回底 FAB
                    run {
                        Box(modifier = stageContentModifier) {
                            androidx.compose.animation.AnimatedVisibility(
                                visible = state.loading && itemsList.isEmpty(),
                                enter = fadeIn(),
                                exit = fadeOut(),
                                modifier = Modifier
                                    .align(Alignment.Center)
                                    .fillMaxHeight()
                                    .widthIn(max = InfinitySpacing.ChatMaxWidth)
                                    .fillMaxWidth()
                                    .padding(top = topBarInset, bottom = 160.dp),
                            ) {
                                ChatSkeleton(modifier = Modifier.fillMaxSize())
                            }

                            val overlayColumnModifier = Modifier.align(Alignment.BottomStart)
                                .padding(start = textLeft)
                                .widthIn(min = textSpan, max = textSpan)

                            val bottomEdgeScrimModifier = if (!ambientActive && !showWallpaper) {
                                Modifier.background(
                                    Brush.verticalGradient(
                                        0f to Color.Transparent,
                                        0.38f to scheme.background.copy(alpha = 0.84f),
                                        1f to scheme.background,
                                    ),
                                )
                            } else {
                                Modifier
                            }

                            CompositionLocalProvider(LocalComposerBackdrop provides stageBackdrop) {
                                Box(
                                    modifier = overlayColumnModifier
                                        .then(bottomEdgeScrimModifier)
                                        .onSizeChanged {
                                            measuredComposerHeightPx = it.height
                                        }
                                        .padding(horizontal = ComposerIslandHorizontalPadding)
                                        .padding(bottom = 8.dp)
                                        .onGloballyPositioned { petIslandBounds = it.boundsInRoot() },
                                ) {
                                    TheaterStageComposerDock(
                                        sessionKey = sessionId,
                                        presentActors = presentActors,
                                        hasPresentHost = hasPresentHost,
                                        quickChoices = snapshot?.quickChoiceItems.orEmpty(),
                                        quickChoicesVisible = snapshot?.roomConfig?.quickChoicesEnabled == true,
                                        composerMode = state.composerMode,
                                        inputMode = state.inputMode,
                                        draftText = state.draftText,
                                        privateTargetIds = state.privateTargetIds,
                                        cueParticipantId = state.cueParticipantId,
                                        settleWorldEffects = state.settleWorldEffects,
                                        queuedSyncActions = state.queuedSyncActions,
                                        isGenerating = isActive,
                                        isCompressing = state.isCompressing,
                                        contextUsage = snapshot?.contextUsage,
                                        runDockTitle = runDockTitle,
                                        runStartedAtMs = activeRunStartedAt,
                                        isRetrying = isRetrying,
                                        effectivePortraitMode = effectivePortraitMode,
                                        roomPortraitModeOverride = roomPortraitModeOverride,
                                        defaultPortraitMode = state.theaterDefaultModels.portraitDisplayMode,
                                        onDraftChange = onDraftChange,
                                        onModeChange = onModeChange,
                                        onToggleInputMode = onToggleInputMode,
                                        onTogglePrivateTarget = onTogglePrivateTarget,
                                        onToggleSettleWorldEffects = onToggleSettleWorldEffects,
                                        onCueActor = onCueActor,
                                        onTriggerNarratorAdvance = {
                                            if (state.queuedSyncActions.isEmpty()) {
                                                autoFollowState = ChatAutoFollowState.FOLLOWING
                                            }
                                            onTriggerNarratorAdvance()
                                        },
                                        onEnqueueSyncAction = onEnqueueSyncAction,
                                        onEditQueuedSyncAction = onEditQueuedSyncAction,
                                        onRemoveQueuedSyncAction = onRemoveQueuedSyncAction,
                                        onOpenSyncManageSheet = { syncQueueManageOpen = true },
                                        onCompactContextNow = onCompactContextNow,
                                        onOpenCastInspector = { openInspectorAt(TheaterInspectorTab.CAST) },
                                        onOpenRunInspector = { openInspectorAt(TheaterInspectorTab.STATE) },
                                        onUpdateRoomPortraitMode = onUpdateRoomPortraitMode,
                                        onSelectQuickChoice = {
                                            autoFollowState = ChatAutoFollowState.FOLLOWING
                                            onSelectQuickChoice(it)
                                        },
                                        onLongPressQuickChoice = onLongPressQuickChoice,
                                        onSend = {
                                            autoFollowState = ChatAutoFollowState.FOLLOWING
                                            onSend()
                                        },
                                        onCancelRun = onCancelRun,
                                        isDirectorParticipation = state.isDirectorParticipation,
                                        narratorAutoRelay = state.narratorAutoRelay,
                                        onToggleNarratorAutoRelay = onToggleNarratorAutoRelay,
                                    )
                                }
                            }

                            if (!ambientActive) {
                                TheaterStagePetOverlay(
                                    islandBounds = petIslandBounds,
                                    phase = state.liveState.phase,
                                    contentLength = state.liveState.streamingText.length,
                                    modelId = snapshot?.session?.modelId,
                                    sessionId = sessionId,
                                    emptySession = snapshot != null && !state.loading && itemsList.isEmpty(),
                                    sessionTitle = snapshot?.session?.title,
                                    startedAt = activeRunStartedAt,
                                )
                            }

                            androidx.compose.animation.AnimatedVisibility(
                                visible = isUserScrolledAway && (!isActive || !autoFollowEnabled),
                                enter = fadeIn(),
                                exit = fadeOut(),
                                modifier = Modifier
                                    .align(Alignment.BottomStart)
                                    .padding(start = textLeft)
                                    .widthIn(min = textSpan, max = textSpan)
                                    .padding(bottom = composerInsets.fabBottom),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    InfinityFloatingActionButton(
                                        icon = Icons.Rounded.ArrowDownward,
                                        contentDescription = stringResource(Res.string.chat_cd_scroll_bottom),
                                        onClick = {
                                            autoFollowState = ChatAutoFollowState.FOLLOWING
                                            uiScope.launch { snapTailToBottom(tailItemIndex) }
                                        },
                                        primary = false,
                                        compact = true,
                                    )
                                }
                            }
                        }
                    }

                    // Layer 3（宽屏三形态检视器）：1:1 复刻 ChatScreen 的悬浮分栏/覆盖卡 + 收起态可拖拽边缘条
                    if (wideInspectorMode && inspectorHostReady) {
                        val composerReserve = with(density) { composerHeightPx.toDp() }
                        val animatedInspectorWidth by animateDpAsState(
                            targetValue = inspectorWidth,
                            animationSpec = tween(InfinityMotion.DurationMedium, easing = InfinityMotion.EmphasizedDecelerate),
                            label = "theater_inspector_width",
                        )
                        val effectiveInspectorWidth = if (isResizingInspector) inspectorWidth else animatedInspectorWidth
                        val latestInspectorWidth by rememberUpdatedState(inspectorWidth)
                        val latestResizingInspector by rememberUpdatedState(isResizingInspector)
                        val inspectorWidthSettled by remember {
                            derivedStateOf { latestResizingInspector || animatedInspectorWidth == latestInspectorWidth }
                        }
                        ReportInfinityNoticeHorizontalClearance(
                            endOffset = effectiveInspectorWidth + InfinityInspectorGutter + 12.dp,
                            enabled = effectiveInspectorOpen,
                        )

                        val scrimDark = MaterialTheme.infinityDomainColors.isDark
                        val scrimInteraction = remember { MutableInteractionSource() }
                        val scrimLabel = stringResource(
                            if (canRestoreToDocked) Res.string.chat_inspector_restore_width else Res.string.chat_inspector_collapse,
                        )
                        androidx.compose.animation.AnimatedVisibility(
                            visible = wideInspectorOverlayOpen,
                            enter = fadeIn(tween(InfinityMotion.DurationShort)),
                            exit = fadeOut(tween(InfinityMotion.DurationShort)),
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(top = topBarInset),
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(scheme.scrim.copy(alpha = if (scrimDark) 0.46f else 0.18f))
                                    .clickable(
                                        interactionSource = scrimInteraction,
                                        indication = null,
                                        role = Role.Button,
                                        onClickLabel = scrimLabel,
                                        onClick = dismissWideOverlay,
                                    ),
                            )
                        }

                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(top = topBarInset, bottom = scaffoldPadding.calculateBottomPadding())
                                .imePadding(),
                        ) {
                            androidx.compose.animation.AnimatedVisibility(
                                visible = effectiveInspectorOpen,
                                enter = slideInHorizontally(tween(InfinityMotion.DurationMedium, easing = InfinityMotion.EmphasizedDecelerate)) { it / 3 } +
                                    fadeIn(tween(InfinityMotion.DurationShort)),
                                exit = slideOutHorizontally(tween(InfinityMotion.DurationShort, easing = InfinityMotion.EmphasizedAccelerate)) { it / 3 } +
                                    fadeOut(tween(InfinityMotion.DurationShort)),
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(top = 8.dp, end = InfinityInspectorGutter, bottom = 8.dp)
                                    .width(effectiveInspectorWidth)
                                    .fillMaxHeight(),
                            ) {
                                BackHandler(enabled = effectiveInspectorOpen && !inspectorSubpageOpen) {
                                    updateInspectorState(false, null)
                                }
                                TheaterStageInspectorCard(
                                    activeTab = effectiveInspectorTab,
                                    onSelectTab = selectInspectorTab,
                                    widened = inspectorWidened,
                                    onToggleWiden = {
                                        draggingInspectorWidth = null
                                        inspectorResize?.onPersistWidthDp(null)
                                        inspectorWidened = !inspectorWidened
                                    },
                                    onCollapse = { updateInspectorState(false, null) },
                                    backgroundSignal = backgroundSignal,
                                    floating = inspectorFloats,
                                    frosted = inspectorFloats || showWallpaper || ambientActive,
                                    backdrop = stageBackdrop,
                                    onLockTouch = if (supportsTouchLock && isActive) ({ touchLocked = true }) else null,
                                ) {
                                    val settled = inspectorWidthSettled &&
                                        !transition.isRunning &&
                                        transition.currentState == EnterExitState.Visible &&
                                        transition.targetState == EnterExitState.Visible
                                    renderInspectorPager(settled)
                                }
                            }
                            if (inspectorResize != null && effectiveInspectorOpen && !inspectorFloats) {
                                com.promenar.infinity.ui.common.InfinityInspectorResizeHandle(
                                    currentWidth = effectiveInspectorWidth,
                                    windowWidth = hostMaxWidth,
                                    onDragStart = {
                                        inspectorWidened = false
                                        draggingInspectorWidth = inspectorWidth
                                    },
                                    onWidthChange = { nextWidth -> draggingInspectorWidth = nextWidth },
                                    onDragEnd = { finalWidth ->
                                        draggingInspectorWidth = null
                                        inspectorResize.onPersistWidthDp(finalWidth.value.toInt())
                                    },
                                    onReset = {
                                        draggingInspectorWidth = null
                                        inspectorWidened = false
                                        inspectorResize.onPersistWidthDp(null)
                                    },
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .padding(
                                            top = 8.dp,
                                            end = (effectiveInspectorWidth + InfinityInspectorGutter - 4.dp).coerceAtLeast(0.dp),
                                            bottom = 8.dp,
                                        ),
                                )
                            }

                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(top = 8.dp, end = InfinityInspectorGutter, bottom = composerReserve + 8.dp),
                            ) {
                                androidx.compose.animation.AnimatedVisibility(
                                    visible = !effectiveInspectorOpen,
                                    enter = fadeIn(tween(InfinityMotion.DurationShort, delayMillis = 90)) +
                                        slideInHorizontally(tween(InfinityMotion.DurationMedium, easing = InfinityMotion.EmphasizedDecelerate)) { it },
                                    exit = fadeOut(tween(InfinityMotion.DurationShort)) +
                                        slideOutHorizontally(tween(InfinityMotion.DurationShort, easing = InfinityMotion.EmphasizedAccelerate)) { it },
                                    modifier = Modifier
                                        .align(Alignment.BottomEnd)
                                        .inspectorStripDrag(
                                            with(density) { (composerReserve + scaffoldPadding.calculateBottomPadding() - topBarInset).toPx() },
                                        ),
                                ) {
                                    TheaterStageInspectorStrip(
                                        activeTab = effectiveInspectorTab,
                                        onOpenTab = { tab -> updateInspectorState(true, tab) },
                                        onExpand = { updateInspectorState(true, null) },
                                        backgroundSignal = backgroundSignal,
                                        isDirectorView = state.isDirectorView,
                                        backdrop = stageBackdrop,
                                        onLockTouch = if (supportsTouchLock && isActive) ({ touchLocked = true }) else null,
                                    )
                                }
                            }
                        }
                    }

                }
            }

            // 赏绘覆盖在完整舞台之上，关闭后仍保持阅读位置和检视器页面。
            androidx.compose.animation.AnimatedVisibility(
                visible = canClearView && clearViewMode,
                enter = if (animationsEnabled) fadeIn(tween(295)) else EnterTransition.None,
                exit = if (animationsEnabled) fadeOut(tween(275)) else ExitTransition.None,
                modifier = Modifier.fillMaxSize(),
            ) {
                BackHandler { clearViewMode = false }
                ClearScene(
                    scene = activeSceneImagePath.takeIf { sceneBackdropActive },
                    actor = ambientAsset.takeIf { ambientActive },
                    name = ambientActor?.displayName,
                    dismiss = { clearViewMode = false },
                ) {
                    InfinityButton(
                        text = stringResource(Res.string.theater_portrait_exit_clear_view),
                        onClick = { clearViewMode = false },
                        variant = InfinityButtonVariant.Surface,
                        size = InfinityButtonSize.Compact,
                        icon = Icons.Rounded.VisibilityOff,
                        modifier = Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 24.dp),
                    )
                }
            }

            // Layer 4（竖屏 93% 熏黑毛玻璃上滑抽屉）：叠在 Scaffold（含 TopBar）之上，1:1 复刻 ChatPortraitObsidianDrawer
            if (!wideInspectorMode && inspectorHostReady) {
                val scrimDark = MaterialTheme.infinityDomainColors.isDark
                val scrimInteraction = remember { MutableInteractionSource() }
                val collapseLabel = stringResource(Res.string.chat_inspector_collapse)
                androidx.compose.animation.AnimatedVisibility(
                    visible = portraitDrawerOpen,
                    enter = fadeIn(tween(InfinityMotion.DurationShort)),
                    exit = fadeOut(tween(InfinityMotion.DurationShort)),
                    modifier = Modifier.fillMaxSize(),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(scheme.scrim.copy(alpha = if (scrimDark) 0.56f else 0.22f))
                            .clickable(
                                interactionSource = scrimInteraction,
                                indication = null,
                                role = Role.Button,
                                onClickLabel = collapseLabel,
                                onClick = { updateInspectorState(false, null) },
                            ),
                    )
                }
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .statusBarsPadding()
                        .imePadding(),
                ) {
                    androidx.compose.animation.AnimatedVisibility(
                        visible = portraitDrawerOpen,
                        enter = slideInVertically(
                            tween(InfinityMotion.DurationMedium, easing = InfinityMotion.EmphasizedDecelerate),
                        ) { it / 2 } + fadeIn(tween(InfinityMotion.DurationShort)),
                        exit = slideOutVertically(
                            tween(InfinityMotion.DurationShort, easing = InfinityMotion.EmphasizedAccelerate),
                        ) { it / 2 } + fadeOut(tween(InfinityMotion.DurationShort)),
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .fillMaxHeight(0.93f),
                    ) {
                        TheaterStagePortraitDrawer(
                            activeTab = effectiveInspectorTab,
                            onSelectTab = selectInspectorTab,
                            onClose = { updateInspectorState(false, null) },
                            backgroundSignal = backgroundSignal,
                            showBottomBar = !inspectorSubpageOpen,
                            backdrop = stageBackdrop,
                            modifier = Modifier.fillMaxSize(),
                        ) {
                            renderInspectorPager(true)
                        }
                    }
                }
            }
        }
    }

    // 高清立绘查看器
    val activeLightbox = lightboxTarget
    if (activeLightbox != null) {
        val (seat, moodKey) = activeLightbox
        TheaterPortraitLightbox(
            actorName = seat.displayName,
            subtitle = snapshot?.session?.title,
            avatarPath = seat.avatarPath,
            actorSeed = seat.id,
            actorColor = seat.profile().avatarColor,
            isGm = seat.kind == "GM",
            manifest = seat.effectivePortraitManifest(),
            roomOverride = seat.roomPortraitOverride(),
            roomOverrideManifest = seat.effectivePortraitOverrideManifest(),
            roomOverrideLabel = seat.roomPortraitOverrideLabel(),
            initialMood = moodKey ?: actorMoods[seat.id],
            onDismiss = { lightboxTarget = null },
        )
    }

    val activeBookmarkAnchor = creatingBookmarkAnchor
    if (activeBookmarkAnchor != null) {
        val (anchorId, defaultTitle) = activeBookmarkAnchor
        TheaterCreateOrEditBookmarkDialog(
            existing = null,
            defaultTitle = defaultTitle,
            onDismiss = { creatingBookmarkAnchor = null },
            onSave = { title, note ->
                creatingBookmarkAnchor = null
                onCreateChapterBookmark(anchorId, title, note)
            },
        )
    }

    val activeEditingBookmark = editingBookmarkTarget
    if (activeEditingBookmark != null) {
        TheaterCreateOrEditBookmarkDialog(
            existing = activeEditingBookmark,
            defaultTitle = activeEditingBookmark.title,
            onDismiss = { editingBookmarkTarget = null },
            onSave = { title, note ->
                editingBookmarkTarget = null
                onRenameChapterBookmark(activeEditingBookmark.id, title, note)
            },
            onDelete = {
                editingBookmarkTarget = null
                onDeleteChapterBookmark(activeEditingBookmark.id)
            },
        )
    }

    val activeRestoringBookmark = restoringBookmarkTarget
    if (activeRestoringBookmark != null) {
        TheaterRestoreBookmarkConfirmDialog(
            bookmark = activeRestoringBookmark,
            palette = palette,
            onDismiss = { restoringBookmarkTarget = null },
            onConfirm = {
                restoringBookmarkTarget = null
                onRestoreChapterBookmark(activeRestoringBookmark)
            },
        )
    }

    if (cloneRoomDialogOpen) {
        TheaterCloneRoomDialog(
            sourceTitle = snapshot?.session?.title.orEmpty(),
            palette = palette,
            onDismiss = { cloneRoomDialogOpen = false },
            onConfirm = { title, keepPortraits ->
                cloneRoomDialogOpen = false
                onCloneRoomAsDraft(title, keepPortraits)
            },
        )
    }

    if (resetRoomConfirmOpen) {
        TheaterResetRoomConfirmDialog(
            turnCount = snapshot?.totalTimelineCount ?: timelineItems.size,
            palette = palette,
            onDismiss = { resetRoomConfirmOpen = false },
            onConfirm = {
                resetRoomConfirmOpen = false
                onResetRoomToDraft()
            },
        )
    }

    if (unlockConfirmOpen) {
        InfinityConfirmDialog(
            title = stringResource(Res.string.theater_unlock_dialog_title),
            message = stringResource(Res.string.theater_unlock_dialog_message),
            confirmText = stringResource(Res.string.theater_unlock_dialog_confirm),
            onConfirm = {
                unlockConfirmOpen = false
                onConcludeAndUnlock()
            },
            onCancel = { unlockConfirmOpen = false },
            isDestructive = true,
        )
    }

    if (renameDialogOpen) {
        val trimmedTitle = renameDraft.trim()
        InfinityConfirmDialog(
            title = stringResource(Res.string.theater_rename_room_title),
            message = "",
            confirmText = stringResource(Res.string.theater_rename_room_confirm),
            confirmEnabled = trimmedTitle.isNotEmpty(),
            onConfirm = {
                renameDialogOpen = false
                if (trimmedTitle.isNotEmpty()) {
                    onRenameRoom(trimmedTitle)
                }
            },
            onCancel = { renameDialogOpen = false },
            content = {
                InfinityTextField(
                    value = renameDraft,
                    onValueChange = { renameDraft = it },
                    label = { androidx.compose.material3.Text(stringResource(Res.string.theater_rename_room_label)) },
                    placeholder = { androidx.compose.material3.Text(stringResource(Res.string.theater_rename_room_hint)) },
                    singleLine = true,
                    compact = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            },
        )
    }

    if (deleteRoomConfirmOpen) {
        InfinityConfirmDialog(
            title = stringResource(Res.string.theater_delete_room_title),
            message = stringResource(Res.string.theater_delete_room_message),
            confirmText = stringResource(Res.string.theater_action_delete),
            onConfirm = {
                val deleteStudio = canDeleteBoundStudio && deleteBoundStudioChecked
                deleteRoomConfirmOpen = false
                onDeleteRoom(deleteStudio)
            },
            onCancel = { deleteRoomConfirmOpen = false },
            isDestructive = true,
            content = if (canDeleteBoundStudio) {
                {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = InfinityShapeTokens.Medium,
                        color = scheme.surfaceContainerLow,
                        border = BorderStroke(0.6.dp, scheme.outlineVariant.copy(alpha = 0.35f)),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(role = Role.Switch) { deleteBoundStudioChecked = !deleteBoundStudioChecked }
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = stringResource(Res.string.theater_delete_room_studio_toggle),
                                    style = InfinityTypography.labelLarge,
                                    color = scheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = stringResource(Res.string.theater_delete_room_studio_desc),
                                    style = InfinityTypography.labelSmall,
                                    color = scheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            InfinitySwitch(
                                checked = deleteBoundStudioChecked,
                                onCheckedChange = { deleteBoundStudioChecked = it },
                            )
                        }
                    }
                }
            } else null,
        )
    }

    val activeDeleteMessage = deleteMessageTarget
    if (activeDeleteMessage != null) {
        val isSyncGroup = activeDeleteMessage.syncGroupId != null
        InfinityConfirmDialog(
            title = stringResource(
                if (isSyncGroup) Res.string.theater_sync_delete_title else Res.string.theater_msg_delete_title,
            ),
            message = stringResource(
                if (isSyncGroup) Res.string.theater_sync_delete_message else Res.string.theater_msg_delete_message,
            ),
            confirmText = stringResource(Res.string.theater_action_delete),
            onConfirm = {
                deleteMessageTarget = null
                onDeleteMessage(activeDeleteMessage.messageId)
            },
            onCancel = { deleteMessageTarget = null },
            isDestructive = true,
        )
    }

    if (syncQueueManageOpen) {
        val currentDraftForSheet = if (state.composerMode == TheaterComposerMode.NARRATOR) {
            state.draftText
        } else {
            state.draftText.trim()
        }
        val mergedDraftIntoSheet = currentDraftForSheet.isNotBlank() && state.queuedSyncActions.size < MAX_SYNC_SEGMENTS
        val initialSheetItems = remember(syncQueueManageOpen, state.queuedSyncActions, state.draftText) {
            if (mergedDraftIntoSheet) {
                state.queuedSyncActions + TheaterQueuedSyncAction(
                    channel = state.composerMode.toSyncChannel(),
                    content = currentDraftForSheet,
                    privateTargetIds = if (state.composerMode == TheaterComposerMode.PRIVATE) {
                        state.privateTargetIds.toList()
                    } else emptyList(),
                    settleWorldEffects = state.composerMode == TheaterComposerMode.PRIVATE && state.settleWorldEffects,
                    expandIntent = state.inputMode == StoryPlayerInputMode.INTENT &&
                        state.composerMode != TheaterComposerMode.NARRATOR,
                )
            } else {
                state.queuedSyncActions
            }
        }
        TheaterSyncTurnManageSheet(
            editMode = false,
            initialActions = initialSheetItems,
            presentActors = presentActors,
            hasPresentHost = hasPresentHost,
            onDismiss = { latest ->
                syncQueueManageOpen = false
                onReplaceQueuedSyncActions(latest.filter { it.content.isNotBlank() })
                if (mergedDraftIntoSheet) onDraftChange("")
            },
            onClearQueue = {
                syncQueueManageOpen = false
                onClearQueuedSyncActions()
            },
            onSubmit = { submitted ->
                syncQueueManageOpen = false
                autoFollowState = ChatAutoFollowState.FOLLOWING
                onSendSyncTurnFromSheet(submitted)
            },
            defaultInputMode = state.inputMode,
        )
    }

    val activeEditingSyncTurn = editingSyncTurnTarget
    if (activeEditingSyncTurn != null) {
        val editable = remember(activeEditingSyncTurn.messageId, activeEditingSyncTurn.syncSegments, presentActors) {
            activeEditingSyncTurn.syncSegments.toEditableSyncActions(presentActors)
        }
        TheaterSyncTurnManageSheet(
            editMode = true,
            initialActions = editable,
            presentActors = presentActors,
            hasPresentHost = hasPresentHost,
            onDismiss = { editingSyncTurnTarget = null },
            onClearQueue = null,
            onSubmit = { submitted ->
                editingSyncTurnTarget = null
                pendingBranchSwitch = null
                activeBranchTransition = null
                autoFollowState = ChatAutoFollowState.FOLLOWING
                onEditAndRegenerateSyncTurn(activeEditingSyncTurn.messageId, submitted)
            },
            defaultInputMode = state.inputMode,
        )
    }

    val activeSelectText = selectTextTarget
    if (activeSelectText != null) {
        MessageTextSelectionSheet(
            show = true,
            text = activeSelectText.content,
            sourceMessageId = activeSelectText.messageId,
            fontSize = sessionFontSize,
            onDismiss = { selectTextTarget = null },
        )
    }

    if (snapshot != null) {
        TheaterCastProfileDiffSheet(
            proposal = reviewDiffProposal,
            targetSeat = reviewDiffProposal?.targetParticipantId?.let { participantsById[it] },
            onDismiss = { reviewDiffProposal = null },
            onConfirmApply = { proposal ->
                reviewDiffProposal = null
                onConfirmCastProposal(proposal, null, false)
            },
        )

        TheaterCastProposalTweakSheet(
            proposal = tweakCastProposal,
            onDismiss = { tweakCastProposal = null },
            onConfirmCreate = { proposal, draft, saveToLibrary ->
                tweakCastProposal = null
                onConfirmCastProposal(proposal, draft, saveToLibrary)
            },
        )

        TheaterCastLibraryPreviewSheet(
            proposal = inspectLibraryProposal,
            card = inspectLibraryProposal?.characterCardId?.let { cardId ->
                state.libraryCharacters.firstOrNull { it.id == cardId }
            },
            onDismiss = { inspectLibraryProposal = null },
            onConfirmJoin = { proposal ->
                inspectLibraryProposal = null
                onConfirmCastProposal(proposal, null, false)
            },
        )

        TheaterGenerateMediaSheet(
            show = generateMediaDraft != null,
            draft = generateMediaDraft,
            snapshot = snapshot,
            dailyAgents = state.dailyAgents,
            loadOrdinarySessions = loadOrdinarySessions,
            resolveFile = resolveStudioMediaFile,
            onCreateAndBindStudio = onCreateAndBindStudio,
            onBindExistingStudio = onBindExistingStudio,
            onDispatch = onDispatchStageMedia,
            onDismiss = { generateMediaDraft = null },
        )

        TheaterBindStudioSheet(
            show = bindStudioSheetOpen,
            snapshot = snapshot,
            dailyAgents = state.dailyAgents,
            loadOrdinarySessions = loadOrdinarySessions,
            onCreateAndBind = { agentId -> onCreateAndBindStudio(agentId) {} },
            onBindExisting = { studioId -> onBindExistingStudio(studioId) {} },
            onUnbind = onUnbindStudio,
            onOpenStudio = { studioId -> onOpenStudioSession(studioId, false) },
            onDismiss = { bindStudioSheetOpen = false },
        )

        TheaterSceneCastPickerSheet(
            scene = editingSceneCastTarget,
            participants = snapshot.participants,
            initialSelectedIds = editingSceneCastTarget?.let { snapshot.sceneCastMap[it.id].orEmpty() }.orEmpty(),
            onSave = { bindingId, ids ->
                val sceneName = editingSceneCastTarget?.name.orEmpty()
                onUpdateSceneCast(bindingId, ids, sceneName)
            },
            onDismiss = { editingSceneCastTarget = null },
        )

        TheaterChapterCompileSheet(
            show = chapterCompileSheetOpen,
            snapshot = snapshot,
            dispatching = dispatchingChapterCompile,
            onOpenBindStudio = { bindStudioSheetOpen = true },
            onDispatch = { req ->
                if (!dispatchingChapterCompile) {
                    dispatchingChapterCompile = true
                    onDispatchChapterCompile(req) {
                        dispatchingChapterCompile = false
                        chapterCompileSheetOpen = false
                    }
                }
            },
            onDismiss = { if (!dispatchingChapterCompile) chapterCompileSheetOpen = false },
        )
    }

    val activePromoteTarget = promoteSceneTarget
    if (activePromoteTarget != null) {
        val (media, writeBack) = activePromoteTarget
        val defaultSceneName = activeScene?.name
            ?: media.prompt.trim().take(16).ifBlank { snapshot?.session?.title.orEmpty().ifBlank { "舞台场景" } }
        TheaterPromoteSceneDialog(
            target = media,
            writeBackToLibrary = writeBack,
            defaultName = defaultSceneName,
            onConfirm = { name, saveToLibrary ->
                onPromoteStageMediaToScene(media.id, name, saveToLibrary)
            },
            onDismiss = { promoteSceneTarget = null },
        )
    }

    TheaterStageMediaLightboxOverlay(
        images = completedStageImages,
        initialMediaId = stageImageLightboxMediaId,
        resolveFile = resolveStudioMediaFile,
        onDismiss = { stageImageLightboxMediaId = null },
    )

    TheaterStageVideoPlayerOverlay(
        target = stageVideoPlayerTarget,
        onOpenExternalVideo = onOpenExternalVideo,
        onDismiss = { stageVideoPlayerTarget = null },
    )
}


// 在绘制阶段取本帧布局。跟随最新消息时，上一条不足一行的残片不参与绘制，
// 边缘只影响内容透明度，不调整滚动锚点，也不为滚动逐帧重组整个房间。
private fun Modifier.stageReadingEdge(state: LazyListState): Modifier =
    graphicsLayer { compositingStrategy = androidx.compose.ui.graphics.CompositingStrategy.Offscreen }
        .drawWithCache {
            val line = 24.dp.toPx() * fontScale.coerceIn(1f, 1.6f)
            val feather = Brush.verticalGradient(
                0f to Color.Transparent, .28f to Color.Transparent, 1f to InfinityPureBlack,
                endY = line * 1.5f,
            )
            onDrawWithContent {
                val layout = state.layoutInfo
                val first = layout.visibleItemsInfo.firstOrNull()
                if (first == null || !state.canScrollBackward) {
                    drawContent()
                } else {
                    val end = (first.offset + first.size - layout.viewportStartOffset).toFloat()
                    val crop = if (first.offset < layout.viewportStartOffset && end in 0f..line) end else 0f
                    clipRect(top = crop) { this@onDrawWithContent.drawContent() }
                    drawRect(
                        brush = feather,
                        size = androidx.compose.ui.geometry.Size(size.width, line * 1.5f),
                        blendMode = androidx.compose.ui.graphics.BlendMode.DstIn,
                    )
                }
            }
        }

private val theaterInspectorIoDispatcher = Dispatchers.IO.limitedParallelism(1)

private sealed interface CachedTheaterInspectorState {
    data object Absent : CachedTheaterInspectorState
    data class Present(val state: SavedTheaterInspectorState) : CachedTheaterInspectorState
}

private val theaterInspectorMemoryCacheLock = Any()
private val theaterInspectorMemoryCache =
    WeakHashMap<TheaterInspectorPreferenceStore, ConcurrentHashMap<String, CachedTheaterInspectorState>>()

private fun readCachedTheaterInspectorState(
    store: TheaterInspectorPreferenceStore,
    roomId: String,
): CachedTheaterInspectorState? {
    val bucket = synchronized(theaterInspectorMemoryCacheLock) { theaterInspectorMemoryCache[store] }
    return bucket?.get(roomId)
}

private fun putCachedTheaterInspectorState(
    store: TheaterInspectorPreferenceStore,
    roomId: String,
    entry: CachedTheaterInspectorState,
) {
    val bucket = synchronized(theaterInspectorMemoryCacheLock) {
        theaterInspectorMemoryCache.getOrPut(store) { ConcurrentHashMap() }
    }
    bucket[roomId] = entry
}
