package com.promenar.infinity.ui.story

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.DirectionsWalk
import androidx.compose.material.icons.automirrored.rounded.LibraryBooks
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.automirrored.rounded.MenuOpen
import androidx.compose.material.icons.automirrored.rounded.ViewSidebar
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.promenar.infinity.InfinityApplication
import com.promenar.infinity.R
import com.promenar.infinity.data.manager.ProviderManager
import com.promenar.infinity.data.mediagen.cloud.ProviderCloudMediaModelSource
import com.promenar.infinity.data.model.Message
import com.promenar.infinity.data.model.MessageRole
import com.promenar.infinity.data.story.access.key
import com.promenar.infinity.data.story.catalog.StoryContextBudgetPreset
import com.promenar.infinity.data.story.catalog.StoryExternalKnowledgeConfig
import com.promenar.infinity.data.story.catalog.StoryMood
import com.promenar.infinity.data.story.catalog.StoryParticipantPatch
import com.promenar.infinity.data.story.catalog.StoryPerspective
import com.promenar.infinity.data.story.catalog.StoryPortraitAsset
import com.promenar.infinity.data.story.catalog.StoryPortraitDisplayMode
import com.promenar.infinity.data.story.catalog.StoryRoomScenario
import com.promenar.infinity.data.story.catalog.StoryScheduling
import com.promenar.infinity.data.story.catalog.effectivePortraitManifest
import com.promenar.infinity.data.story.catalog.portraitDisplayModeOverride
import com.promenar.infinity.data.story.catalog.profile
import com.promenar.infinity.data.story.catalog.resolvePortrait
import com.promenar.infinity.data.story.catalog.roomPortraitOverride
import com.promenar.infinity.data.story.catalog.roomPortraitOverrideLabel
import com.promenar.infinity.data.story.external.StoryExternalChapterItem
import com.promenar.infinity.data.story.external.StoryExternalCollectionCandidate
import com.promenar.infinity.data.story.external.StoryExternalFileCandidate
import com.promenar.infinity.data.story.orchestration.StoryOrchestratorPhase
import com.promenar.infinity.data.story.orchestration.StoryPresenceEvent
import com.promenar.infinity.data.story.orchestration.StoryTimelineItem
import com.promenar.infinity.data.story.storage.SessionParticipantEntity
import com.promenar.infinity.ui.chat.AssistantActionRow
import com.promenar.infinity.ui.chat.ChatAutoFollowPolicy
import com.promenar.infinity.ui.chat.ChatAutoFollowResumeTolerance
import com.promenar.infinity.ui.chat.ChatComposerIslandShell
import com.promenar.infinity.ui.chat.ChatComposerToolChip
import com.promenar.infinity.ui.chat.ChatGeneratingExtraBottom
import com.promenar.infinity.ui.chat.ComposerIslandHorizontalPadding
import com.promenar.infinity.ui.chat.GenerationStatus
import com.promenar.infinity.ui.chat.GenerationStatusButton
import com.promenar.infinity.ui.chat.HISTORY_WINDOW_HEADER_KEY
import com.promenar.infinity.ui.chat.HistoryWindowHeader
import com.promenar.infinity.ui.chat.LocalComposerBackdrop
import com.promenar.infinity.ui.chat.MessageContextMenu
import com.promenar.infinity.ui.chat.MessageTextSelectionSheet
import com.promenar.infinity.ui.chat.ReadAloudPhase
import com.promenar.infinity.ui.chat.SpeechOverride
import com.promenar.infinity.ui.chat.TimelineAutoLoadOlderEffect
import com.promenar.infinity.ui.chat.TimelinePrependAnchorEffect
import com.promenar.infinity.ui.chat.UserMessageBubble
import com.promenar.infinity.ui.chat.chatComposerInsets
import com.promenar.infinity.ui.chat.composerBackdropSource
import com.promenar.infinity.ui.chat.composerIslandMaterial
import com.promenar.infinity.ui.chat.computeScrollIntoViewDelta
import com.promenar.infinity.ui.chat.copyToClipboard
import com.promenar.infinity.ui.chat.rememberChatReadAloudController
import com.promenar.infinity.ui.chat.rememberTimelineAutoFollowConnection
import com.promenar.infinity.ui.common.FrostedTopBar
import com.promenar.infinity.ui.common.GenerationDots
import com.promenar.infinity.ui.common.InfinityBottomSheet
import com.promenar.infinity.ui.common.InfinityButton
import com.promenar.infinity.ui.common.InfinityButtonSize
import com.promenar.infinity.ui.common.InfinityButtonVariant
import com.promenar.infinity.ui.common.InfinityConfirmDialog
import com.promenar.infinity.ui.common.InfinityDropdownMenu
import com.promenar.infinity.ui.common.InfinityFilterChip
import com.promenar.infinity.ui.common.InfinityFloatingActionButton
import com.promenar.infinity.ui.common.InfinityHeaderTitle
import com.promenar.infinity.ui.common.InfinityIconButton
import com.promenar.infinity.ui.common.InfinityIconButtonSize
import com.promenar.infinity.ui.common.InfinityIconButtonVariant
import com.promenar.infinity.ui.common.InfinityMenuDivider
import com.promenar.infinity.ui.common.InfinityMenuHeader
import com.promenar.infinity.ui.common.InfinityMenuItem
import com.promenar.infinity.ui.common.InfinityMetaLine
import com.promenar.infinity.ui.common.InfinityNoticeSeverity
import com.promenar.infinity.ui.common.InfinitySheetHeight
import com.promenar.infinity.ui.common.InfinitySurfaceMood
import com.promenar.infinity.ui.common.InfinityTextField
import com.promenar.infinity.ui.common.LocalInfinityNoticeController
import com.promenar.infinity.ui.common.LocalInfinitySurfaceMood
import com.promenar.infinity.ui.common.MarkdownText
import com.promenar.infinity.ui.common.horizontalFadingEdges
import com.promenar.infinity.ui.common.infinityMenuTouch
import com.promenar.infinity.ui.common.motion.GenerationMotionPhase
import com.promenar.infinity.ui.common.motion.LocalGenerationMotion
import com.promenar.infinity.ui.common.motion.TokenMotionInput
import com.promenar.infinity.ui.common.motion.rememberGenerationMotion
import com.promenar.infinity.ui.common.network.rememberAnimationsEnabled
import com.promenar.infinity.ui.common.rememberBackdropSource
import com.promenar.infinity.ui.common.rememberInfinityMenuTouch
import com.promenar.infinity.ui.theme.ComposerSurfaceStyle
import com.promenar.infinity.ui.theme.InfinityMotion
import com.promenar.infinity.ui.theme.InfinityShapeTokens
import com.promenar.infinity.ui.theme.InfinitySpacing
import com.promenar.infinity.ui.theme.LocalInfinityMotionStyles
import com.promenar.infinity.ui.theme.infinityDomainColors
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

@Composable
internal fun TheaterRoomRoute(
    sessionId: String,
    onNavigateBack: () -> Unit,
    onOpenDefaultModels: () -> Unit,
    showBackButton: Boolean = true,
    embeddedInWidePane: Boolean = false,
    listPaneExpanded: Boolean? = null,
    onToggleListPane: (() -> Unit)? = null,
) {
    val context = LocalContext.current
    val resources = LocalResources.current
    val app = context.applicationContext as InfinityApplication
    val vm: TheaterRoomViewModel = viewModel(
        key = "theater-room-$sessionId",
        factory = TheaterRoomViewModel.Factory(app, sessionId),
    )
    val state by vm.uiState.collectAsState()
    val notice = LocalInfinityNoticeController.current
    val readAloud = rememberChatReadAloudController(
        sessionId = sessionId,
        providerManager = ProviderManager.getInstance(),
        cloudModels = remember { ProviderCloudMediaModelSource(ProviderManager.getInstance()) },
        backend = { app.productionMediaRuntime.geminiAudioBackend },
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

    val showError: (String) -> Unit = { msg ->
        notice?.show(InfinityNoticeSeverity.ERROR, msg)
    }
    val showSuccess: (String) -> Unit = { msg ->
        notice?.show(InfinityNoticeSeverity.SUCCESS, msg)
    }

    LaunchedEffect(state.liveState.errorSeq, state.liveState.lastError) {
        val err = state.liveState.lastError
        if (!err.isNullOrBlank()) {
            notice?.show(InfinityNoticeSeverity.ERROR, err)
            vm.consumeError()
        }
    }

    CompositionLocalProvider(LocalInfinitySurfaceMood provides InfinitySurfaceMood.Obsidian) {
        TheaterRoomContent(
            state = state,
            readAloudState = readAloud.uiState,
            showBackButton = showBackButton,
            embeddedInWidePane = embeddedInWidePane,
            listPaneExpanded = listPaneExpanded,
            onToggleListPane = onToggleListPane,
            onNavigateBack = onNavigateBack,
            onDraftChange = vm::setDraftText,
            onModeChange = vm::setComposerMode,
            onTogglePrivateTarget = vm::togglePrivateTarget,
            onToggleSettleWorldEffects = vm::toggleSettleWorldEffects,
            onCueActor = { vm.onCueActorClicked(it, showError) },
            onSend = { vm.send(showError) },
            onCancelRun = vm::cancelRun,
            onCopyMessage = { text ->
                copyToClipboard(context, text)
                showSuccess(resources.getString(R.string.chat_copy_success))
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
                    onSuccess = { showSuccess(resources.getString(R.string.theater_msg_deleted_notice)) },
                    onError = showError,
                )
            },
            onEditMessage = { msgId, newContent ->
                vm.editMessage(
                    messageId = msgId,
                    newContent = newContent,
                    onSuccess = { showSuccess(resources.getString(R.string.theater_msg_edited_notice)) },
                    onError = showError,
                )
            },
            onEditAndRegeneratePlayer = { msgId, newContent ->
                vm.editAndRegeneratePlayerMessage(msgId, newContent, showError)
            },
            onRegenerateFromPlayer = { msgId ->
                vm.regenerateFromPlayerMessage(msgId, showError)
            },
            onSettleWorldEffects = { msgId ->
                vm.settlePrivateWorldEffects(
                    sourceMessageId = msgId,
                    onSuccess = { showSuccess(resources.getString(R.string.theater_private_settle_started)) },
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
                        showSuccess(resources.getString(R.string.theater_seat_saved_notice, name))
                        onDone()
                    },
                    onError = showError,
                )
            },
            onRemoveParticipant = { id -> vm.removeParticipant(id, showError) },
            onAddCharacter = { cardId -> vm.addCharacterFromLibrary(cardId, onError = showError) },
            onAddGuestAgent = { agent -> vm.addGuestAgent(agent, showError) },
            onAddManualStateField = { ownerId, key, label, type, rawValue, maxVal, secret ->
                vm.addOrEditManualStateField(ownerId, key, label, type, rawValue, maxVal, secret, showError)
            },
            onUpdateRoomModel = { modelId -> vm.updateRoomModel(modelId, showError) },
            onBindLorebook = { bookId, title ->
                vm.bindLorebook(
                    bookId = bookId,
                    onSuccess = { showSuccess(resources.getString(R.string.theater_room_lorebook_bound, title)) },
                    onError = showError,
                )
            },
            onUnbindLorebook = { bindingId, title ->
                vm.unbindLorebook(
                    bindingId = bindingId,
                    onSuccess = { showSuccess(resources.getString(R.string.theater_room_lorebook_unbound, title)) },
                    onError = showError,
                )
            },
            onRefreshLorebook = { bindingId, title ->
                vm.refreshLorebookBinding(
                    bindingId = bindingId,
                    onSuccess = { showSuccess(resources.getString(R.string.theater_room_lorebook_refreshed, title)) },
                    onError = showError,
                )
            },
            onSwitchPlayerPersona = { personaId ->
                vm.switchRoomPlayerPersona(
                    personaId = personaId,
                    onSuccess = { showSuccess(resources.getString(R.string.theater_room_player_saved)) },
                    onError = showError,
                )
            },
            onUpdatePlayerPersona = { name, desc, secret, writeBack ->
                vm.updateRoomPlayerPersona(
                    name = name,
                    description = desc,
                    secretNotes = secret,
                    writeBackToLibrary = writeBack,
                    onSuccess = { showSuccess(resources.getString(R.string.theater_room_player_saved)) },
                    onError = showError,
                )
            },
            onUpdateRoomPortraitMode = { mode -> vm.updateRoomPortraitMode(mode, showError) },
            onSelectQuickChoice = { choice -> vm.sendQuickChoice(choice, showError) },
            onUpdateRoomConfig = { preset, rag, graph, choices, presenceIso ->
                vm.updateRoomConfig(preset, rag, graph, choices, presenceIso, showError)
            },
            onUpdateRoomScenario = { scenario ->
                vm.updateRoomScenario(
                    scenario = scenario,
                    onSuccess = { showSuccess(resources.getString(R.string.theater_scenario_saved_notice)) },
                    onError = showError,
                )
            },
            onUpdateExternalKnowledge = { externalConfig ->
                vm.updateExternalKnowledge(
                    config = externalConfig,
                    onSuccess = { showSuccess(resources.getString(R.string.theater_ext_saved_notice)) },
                    onError = showError,
                )
            },
            onLoadExternalSources = vm::loadAvailableExternalSources,
            onLoadCollectionChapters = vm::loadCollectionChapters,
            onRetryBackgroundTasks = vm::retryBackgroundTasks,
            onLoadOlderHistory = vm::loadOlderHistory,
            onDeleteRoom = { vm.deleteRoom(onNavigateBack) },
        )
    }
}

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

private fun formatStoryElapsed(seconds: Long): String {
    val safe = seconds.coerceAtLeast(0)
    return "%d:%02d".format(safe / 60, safe % 60)
}

@Composable
private fun TheaterRoomContent(
    state: TheaterRoomUiState,
    readAloudState: com.promenar.infinity.ui.chat.ChatReadAloudUiState,
    showBackButton: Boolean,
    embeddedInWidePane: Boolean,
    listPaneExpanded: Boolean?,
    onToggleListPane: (() -> Unit)?,
    onNavigateBack: () -> Unit,
    onDraftChange: (String) -> Unit,
    onModeChange: (TheaterComposerMode) -> Unit,
    onTogglePrivateTarget: (String) -> Unit,
    onToggleSettleWorldEffects: () -> Unit,
    onCueActor: (String) -> Unit,
    onSend: () -> Unit,
    onCancelRun: () -> Unit,
    onCopyMessage: (String) -> Unit,
    onReadAloud: (StoryTimelineItem.Visible) -> Unit,
    onReroll: (String) -> Unit,
    onDeleteMessage: (String) -> Unit,
    onEditMessage: (String, String) -> Unit,
    onEditAndRegeneratePlayer: (String, String) -> Unit,
    onRegenerateFromPlayer: (String) -> Unit,
    onSettleWorldEffects: (String) -> Unit,
    onSwitchBranch: (String) -> Unit,
    onSwitchPerspective: (StoryPerspective) -> Unit,
    onConcludeAndUnlock: () -> Unit,
    onUpdateRoomSettings: (StoryScheduling?, Int?, Boolean?, Boolean?) -> Unit,
    onTogglePresence: (participantId: String, present: Boolean, note: String) -> Unit,
    onUpdateParticipantInRoom: (participantId: String, patch: StoryParticipantPatch, writeBackToLibrary: Boolean, onDone: () -> Unit) -> Unit,
    onRemoveParticipant: (String) -> Unit,
    onAddCharacter: (String) -> Unit,
    onAddGuestAgent: (com.promenar.infinity.data.local.db.entity.AgentEntity) -> Unit,
    onAddManualStateField: (String?, String, String, String, String, Double?, Boolean) -> Unit,
    onUpdateRoomModel: (String?) -> Unit,
    onBindLorebook: (bookId: String, title: String) -> Unit,
    onUnbindLorebook: (bindingId: String, title: String) -> Unit,
    onRefreshLorebook: (bindingId: String, title: String) -> Unit,
    onSwitchPlayerPersona: (String?) -> Unit,
    onUpdatePlayerPersona: (name: String, description: String, secretNotes: String?, writeBackToLibrary: Boolean) -> Unit,
    onUpdateRoomPortraitMode: (StoryPortraitDisplayMode?) -> Unit,
    onSelectQuickChoice: (String) -> Unit,
    onUpdateRoomConfig: (StoryContextBudgetPreset?, Boolean?, Boolean?, Boolean?, Boolean?) -> Unit,
    onUpdateRoomScenario: (StoryRoomScenario) -> Unit,
    onUpdateExternalKnowledge: (StoryExternalKnowledgeConfig) -> Unit,
    onLoadExternalSources: suspend () -> Pair<List<StoryExternalCollectionCandidate>, List<StoryExternalFileCandidate>>,
    onLoadCollectionChapters: suspend (String) -> List<StoryExternalChapterItem>,
    onRetryBackgroundTasks: () -> Unit,
    onLoadOlderHistory: () -> Unit,
    onDeleteRoom: () -> Unit,
) {
    val palette = rememberTheaterObsidianPalette()
    val scheme = MaterialTheme.colorScheme
    val domain = MaterialTheme.infinityDomainColors
    val snapshot = state.snapshot

    var inspectorTab by remember(snapshot?.room?.sessionId) { mutableStateOf(TheaterInspectorTab.STATE) }
    var inspectorSheetOpen by remember { mutableStateOf(false) }
    var dockedInspectorOpen by remember { mutableStateOf(false) }
    var optionsMenuOpen by remember { mutableStateOf(false) }
    var clearViewMode by remember(snapshot?.room?.sessionId) { mutableStateOf(false) }
    var manualFocusActorId by remember(snapshot?.room?.sessionId) { mutableStateOf<String?>(null) }
    var lightboxTarget by remember { mutableStateOf<Pair<SessionParticipantEntity, String?>?>(null) }
    var peekConfirmOpen by remember { mutableStateOf(false) }
    var unlockConfirmOpen by remember { mutableStateOf(false) }
    var deleteConfirmOpen by remember { mutableStateOf(false) }
    var deleteMessageTarget by remember { mutableStateOf<StoryTimelineItem.Visible?>(null) }
    var editMessageTarget by remember { mutableStateOf<StoryTimelineItem.Visible?>(null) }
    var editMessageDraft by remember { mutableStateOf("") }
    var selectTextTarget by remember { mutableStateOf<StoryTimelineItem.Visible?>(null) }
    val animationsEnabled = rememberAnimationsEnabled()
    val uiScope = rememberCoroutineScope()

    val effectivePortraitMode = snapshot?.effectivePortraitDisplayMode ?: state.theaterDefaultModels.portraitDisplayMode
    val roomPortraitModeOverride = snapshot?.room?.portraitDisplayModeOverride()
    val participantsById = remember(snapshot?.participants) {
        snapshot?.participants.orEmpty().associateBy { it.id }
    }
    val presentActors = remember(snapshot?.participants) {
        snapshot?.participants.orEmpty().filter { it.presence == "PRESENT" && !it.profile().retired }
    }
    val actorMoods = snapshot?.actorMoods.orEmpty()
    val presentPortraitActors = remember(presentActors, actorMoods) {
        presentActors.filter { seat -> seat.resolvePortrait(actorMoods[seat.id]) != null }
    }
    val latestVisibleSpeakerId = remember(snapshot?.timeline) {
        snapshot?.timeline.orEmpty()
            .asReversed()
            .filterIsInstance<StoryTimelineItem.Visible>()
            .firstOrNull { it.participantId != null }
            ?.participantId
    }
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
        presentPortraitActors.firstOrNull { it.id == streamingId }
            ?: presentPortraitActors.firstOrNull { it.id == manualFocusActorId }
            ?: presentPortraitActors.firstOrNull { it.id == latestVisibleSpeakerId }
            ?: presentPortraitActors.firstOrNull()
    }
    val ambientMood = ambientActor?.let { actorMoods[it.id] }
    val ambientAsset = ambientActor?.resolvePortrait(ambientMood)
    val ambientIndex = remember(presentPortraitActors, ambientActor) {
        presentPortraitActors.indexOfFirst { it.id == ambientActor?.id }.coerceAtLeast(0)
    }

    val roomScrollKey = "${snapshot?.room?.sessionId.orEmpty()}:${state.viewer.key}"
    val listState = remember(roomScrollKey) { LazyListState() }
    val density = LocalDensity.current
    val inInspection = LocalInspectionMode.current
    val timelineItems = snapshot?.timeline.orEmpty()
    val timelineKeys = remember(timelineItems) {
        timelineItems.map { item ->
            when (item) {
                is StoryTimelineItem.Visible -> item.messageId
                is StoryTimelineItem.HiddenPrivateEvent -> "hidden-${item.createdAt}-${item.participantNames.joinToString()}"
            }
        }
    }
    val timelineSize = timelineItems.size
    val isActive = state.liveState.phase != StoryOrchestratorPhase.IDLE
    val showHistoryHeader = state.historyWindow.hasOlder || state.historyWindow.loadingOlder
    val leadingItemCount = if (showHistoryHeader) 1 else 0
    val tailItemIndex = when {
        isActive -> leadingItemCount + timelineSize
        timelineSize > 0 -> leadingItemCount + timelineSize - 1
        else -> -1
    }

    var initialSettled by remember(roomScrollKey) { mutableStateOf(inInspection) }
    var autoFollowEnabled by remember(roomScrollKey) { mutableStateOf(true) }
    var measuredComposerHeightPx by remember { mutableIntStateOf(0) }
    val currentComposerHeightPx by rememberUpdatedState(measuredComposerHeightPx)
    val composerHeight = with(density) { measuredComposerHeightPx.toDp() }
    val composerInsets = chatComposerInsets(composerHeight, runDockVisible = false)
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
    val isUserScrolledAway by remember(tailItemIndex, measuredComposerHeightPx) {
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
        isAutoFollowEnabled = { autoFollowEnabled },
        onAutoFollowChange = { autoFollowEnabled = it },
    )

    suspend fun snapTailToBottom(targetIndex: Int) {
        if (targetIndex < 0) return
        val visible = listState.layoutInfo.visibleItemsInfo.firstOrNull { it.index == targetIndex }
        if (visible == null) {
            listState.scrollToItem(targetIndex, 100_000)
            withFrameNanos { }
        }
        val layout = listState.layoutInfo
        val item = layout.visibleItemsInfo.firstOrNull { it.index == targetIndex } ?: return
        val liveInsets = chatComposerInsets(with(density) { currentComposerHeightPx.toDp() })
        val overlapPx = with(density) {
            (if (isActive) liveInsets.streamingOverlap else liveInsets.contentBottom).roundToPx()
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

    // 首次进入/切换房间/切换视角：复用对话页同款无动画瞬时落底，彻底消除从顶部飞速刷到底。
    LaunchedEffect(roomScrollKey, state.loading, snapshot != null, tailItemIndex) {
        if (initialSettled) return@LaunchedEffect
        if (state.loading || snapshot == null) return@LaunchedEffect
        if (tailItemIndex >= 0) {
            snapTailToBottom(tailItemIndex)
        }
        initialSettled = true
    }

    // 向上扩窗加载更早历史时，锁定原首可见消息像素位置不跳动；滑近顶部自动预加载上一窗。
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

    // 仅在处于底部跟随态时贴底跟随新消息与流式文本；上滑看旧剧情绝不拉回。
    val tailItemKey = timelineKeys.lastOrNull()
    LaunchedEffect(
        roomScrollKey,
        initialSettled,
        autoFollowEnabled,
        tailItemIndex,
        tailItemKey,
        isActive,
        state.liveState.streamingText.length,
    ) {
        if (!initialSettled || !autoFollowEnabled || tailItemIndex < 0) return@LaunchedEffect
        withFrameNanos { }
        snapTailToBottom(tailItemIndex)
    }

    // 布局变化（如流式增高、输入栏变化）期间维持尾部可见；与 ChatScreen 同构。
    LaunchedEffect(roomScrollKey, initialSettled, autoFollowEnabled, tailItemIndex) {
        if (!initialSettled || !autoFollowEnabled || tailItemIndex < 0) return@LaunchedEffect
        snapshotFlow {
            val layout = listState.layoutInfo
            val target = layout.visibleItemsInfo.firstOrNull { it.index == tailItemIndex }
            listOf(
                currentComposerHeightPx,
                layout.viewportEndOffset,
                layout.afterContentPadding,
                layout.totalItemsCount,
                target?.offset ?: Int.MIN_VALUE,
                target?.size ?: 0,
            )
        }.collectLatest { geometry ->
            if (geometry[1] <= 0 || geometry[3] == 0) return@collectLatest
            withFrameNanos { }
            if (autoFollowEnabled) snapTailToBottom(tailItemIndex)
        }
    }

    // 惯性滑回尾部容差内时自动恢复跟随（复用 ChatAutoFollowPolicy）。
    LaunchedEffect(roomScrollKey, tailItemIndex) {
        if (tailItemIndex < 0) return@LaunchedEffect
        snapshotFlow { listState.isScrollInProgress }.collect { scrolling ->
            if (scrolling || autoFollowEnabled) return@collect
            val layout = listState.layoutInfo
            val contentEdge = layout.viewportEndOffset - layout.afterContentPadding
            val tailOverflow = layout.visibleItemsInfo.firstOrNull { it.index == tailItemIndex }
                ?.let { it.offset + it.size - contentEdge }
            if (ChatAutoFollowPolicy.resumesWhenSettled(
                    tailOverflowPx = tailOverflow,
                    canScrollForward = listState.canScrollForward,
                    tolerancePx = with(density) { ChatAutoFollowResumeTolerance.roundToPx() },
                )
            ) {
                autoFollowEnabled = true
            }
        }
    }

    // 接入外观页「剧场会话」独立动效覆盖与对话级 LocalGenerationMotion 实时阶段/速率驱动。
    val baseMotionStyles = LocalInfinityMotionStyles.current
    val theaterMotionStyles = remember(baseMotionStyles) { baseMotionStyles.forTheater() }
    val activeRunStartedAt = remember(state.liveState.activeRunId, isActive) {
        if (isActive) System.currentTimeMillis() else null
    }
    val theaterGenerationMotion = rememberGenerationMotion(
        phase = storyGenerationMotionPhase(state.liveState.phase),
        retry = null,
        sessionKey = snapshot?.room?.sessionId,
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

    var openSettingsTarget by remember { mutableStateOf(false) }

    CompositionLocalProvider(
        LocalInfinityMotionStyles provides theaterMotionStyles,
        LocalGenerationMotion provides theaterGenerationMotion,
    ) {
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.canvas),
    ) {
        val canDockInspector = maxWidth >= 620.dp
        val dockedInspectorWidth = if (maxWidth >= 680.dp) 320.dp else 300.dp
        val inspectorDockedNow = canDockInspector && dockedInspectorOpen && snapshot != null
        val wideAmbientLayout = maxWidth >= 600.dp && !inspectorDockedNow
        val ambientActive = effectivePortraitMode == StoryPortraitDisplayMode.AMBIENT &&
            ambientActor != null && ambientAsset != null && !inspectorDockedNow
        val compactTopBarMode = maxWidth < 520.dp || inspectorDockedNow
        val compactScreen = maxWidth < 520.dp
        val useCenteredInlineWidth = !ambientActive && !inspectorDockedNow &&
            (effectivePortraitMode == StoryPortraitDisplayMode.INLINE_CARD ||
                effectivePortraitMode == StoryPortraitDisplayMode.CARD_BACKDROP) && maxWidth >= 640.dp

        LaunchedEffect(ambientActive) {
            if (!ambientActive && clearViewMode) clearViewMode = false
        }
        LaunchedEffect(openSettingsTarget, canDockInspector) {
            if (openSettingsTarget) {
                openSettingsTarget = false
                inspectorTab = TheaterInspectorTab.SETTINGS
                when {
                    canDockInspector -> dockedInspectorOpen = true
                    onToggleListPane != null && listPaneExpanded == true -> {
                        dockedInspectorOpen = true
                        onToggleListPane()
                    }
                    else -> inspectorSheetOpen = true
                }
            }
        }
        val handleTogglePerspective: () -> Unit = {
            when {
                state.isDirectorView -> onSwitchPerspective(StoryPerspective.PLAYER)
                state.isSpoilerLocked -> unlockConfirmOpen = true
                else -> peekConfirmOpen = true
            }
        }
        val topBarContent: @Composable () -> Unit = {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .heightIn(min = 60.dp)
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                if (showBackButton) {
                    InfinityIconButton(
                        onClick = onNavigateBack,
                        variant = InfinityIconButtonVariant.Ghost,
                        size = InfinityIconButtonSize.Compact,
                        contentDescription = stringResource(R.string.common_cd_back),
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = null, modifier = Modifier.size(20.dp))
                    }
                } else if (onToggleListPane != null) {
                    val expanded = listPaneExpanded == true
                    InfinityIconButton(
                        onClick = onToggleListPane,
                        variant = InfinityIconButtonVariant.Ghost,
                        size = InfinityIconButtonSize.Compact,
                        contentDescription = stringResource(
                            if (expanded) R.string.theater_list_pane_collapse_cd
                            else R.string.theater_list_pane_expand_cd,
                        ),
                    ) {
                        Icon(
                            imageVector = if (expanded) Icons.AutoMirrored.Rounded.MenuOpen else Icons.Rounded.Menu,
                            contentDescription = null,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                } else {
                    Spacer(Modifier.width(6.dp))
                }
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clickable(role = Role.Button, onClick = handleTogglePerspective),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    InfinityHeaderTitle(
                        text = snapshot?.session?.title ?: stringResource(R.string.theater_title),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = scheme.onSurface,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    val headerMetaScroll = rememberScrollState()
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalFadingEdges(headerMetaScroll)
                            .horizontalScroll(headerMetaScroll),
                    ) {
                        val externalConfig = snapshot?.roomConfig?.externalKnowledge
                        val externalMountCount = if (externalConfig?.enabled == true) {
                            maxOf(snapshot.externalMountDiagnostics.size, externalConfig.totalMountCount())
                        } else {
                            0
                        }
                        if (externalMountCount > 0) {
                            TheaterTagBadge(
                                text = stringResource(R.string.theater_header_external_badge, externalMountCount),
                                accent = domain.success,
                                icon = Icons.AutoMirrored.Rounded.LibraryBooks,
                            )
                        }
                        val loreInfos = snapshot?.lorebookInfos.orEmpty()
                        if (loreInfos.isNotEmpty()) {
                            val firstTitle = loreInfos.first().title
                            val loreBadge = if (loreInfos.size > 1) "$firstTitle +${loreInfos.size - 1}" else firstTitle
                            TheaterTagBadge(
                                text = loreBadge,
                                accent = domain.success,
                                icon = Icons.AutoMirrored.Rounded.MenuBook,
                                modifier = Modifier.widthIn(max = 132.dp),
                            )
                        }
                        snapshot?.room?.schedulingMode?.let { mode ->
                            Text(
                                text = stringResource(schedulingLabelRes(mode)),
                                style = MaterialTheme.typography.labelSmall,
                                color = scheme.onSurfaceVariant,
                                maxLines = 1,
                                softWrap = false,
                            )
                        }
                        if (state.isSpoilerLocked && !state.isDirectorView) {
                            TheaterTagBadge(
                                text = stringResource(R.string.theater_badge_player_locked),
                                accent = domain.warning,
                                icon = Icons.Rounded.Lock,
                            )
                        }
                    }
                }
                if (snapshot != null) {
                    TheaterHeaderBackgroundPill(
                        roomConfig = snapshot.roomConfig,
                        backgroundStatus = state.backgroundStatus,
                        palette = palette,
                        onClick = {
                            inspectorTab = if (snapshot.roomConfig.graphEnabled) {
                                TheaterInspectorTab.GRAPH
                            } else {
                                TheaterInspectorTab.SETTINGS
                            }
                            if (canDockInspector) {
                                dockedInspectorOpen = true
                            } else {
                                inspectorSheetOpen = true
                            }
                        },
                    )
                }
                if (wideAmbientLayout && ambientActive) {
                    InfinityIconButton(
                        onClick = { clearViewMode = !clearViewMode },
                        variant = InfinityIconButtonVariant.Ghost,
                        size = InfinityIconButtonSize.Compact,
                        contentDescription = stringResource(R.string.theater_portrait_clear_view_cd),
                    ) {
                        Icon(Icons.Rounded.Visibility, contentDescription = null, modifier = Modifier.size(20.dp))
                    }
                }
                InfinityIconButton(
                    onClick = {
                        when {
                            canDockInspector -> dockedInspectorOpen = !dockedInspectorOpen
                            onToggleListPane != null && listPaneExpanded == true -> {
                                dockedInspectorOpen = true
                                onToggleListPane()
                            }
                            else -> inspectorSheetOpen = true
                        }
                    },
                    variant = InfinityIconButtonVariant.Ghost,
                    size = InfinityIconButtonSize.Compact,
                    contentDescription = stringResource(R.string.theater_room_inspector_cd),
                ) {
                    Icon(Icons.AutoMirrored.Rounded.ViewSidebar, contentDescription = null, modifier = Modifier.size(20.dp))
                }
                Box {
                    InfinityIconButton(
                        onClick = { optionsMenuOpen = true },
                        variant = InfinityIconButtonVariant.Ghost,
                        size = InfinityIconButtonSize.Compact,
                        contentDescription = stringResource(R.string.theater_room_more_cd),
                    ) {
                        Icon(Icons.Rounded.MoreVert, contentDescription = null, modifier = Modifier.size(20.dp))
                    }
                    InfinityDropdownMenu(
                        expanded = optionsMenuOpen,
                        onDismissRequest = { optionsMenuOpen = false },
                        alignToAnchorEnd = true,
                        minWidth = 196.dp,
                    ) {
                        InfinityMenuHeader(stringResource(R.string.theater_room_actions_header))
                        if (state.isSpoilerLocked && !state.isDirectorView) {
                            InfinityMenuItem(
                                text = { Text(stringResource(R.string.theater_menu_conclude_unlock)) },
                                leadingIcon = { Icon(Icons.Rounded.LockOpen, contentDescription = null, modifier = Modifier.size(18.dp)) },
                                onClick = {
                                    optionsMenuOpen = false
                                    unlockConfirmOpen = true
                                },
                            )
                        }
                        InfinityMenuItem(
                            text = { Text(stringResource(R.string.theater_menu_room_settings)) },
                            leadingIcon = { Icon(Icons.Rounded.Tune, contentDescription = null, modifier = Modifier.size(18.dp)) },
                            onClick = {
                                optionsMenuOpen = false
                                openSettingsTarget = true
                            },
                        )
                        InfinityMenuDivider()
                        InfinityMenuItem(
                            text = { Text(stringResource(R.string.theater_menu_delete_room)) },
                            leadingIcon = { Icon(Icons.Rounded.Delete, contentDescription = null, modifier = Modifier.size(18.dp)) },
                            destructive = true,
                            onClick = {
                                optionsMenuOpen = false
                                deleteConfirmOpen = true
                            },
                        )
                    }
                }
            }
        }

        val composerSurface = LocalInfinityMotionStyles.current.surface
        val theaterBackdrop = rememberBackdropSource(
            enabled = composerSurface == ComposerSurfaceStyle.FROSTED,
        )
        val itemsList = snapshot?.timeline.orEmpty()
        val lastVisibleIdx = remember(itemsList) {
            itemsList.indexOfLast { it is StoryTimelineItem.Visible }
        }
        val hasPresentHost = remember(presentActors) { presentActors.any { it.kind == "GM" } }

        Row(modifier = Modifier.fillMaxSize()) {
            // ── 完整复刻智能体会话页（ChatScreen）叠层结构：磨砂顶栏 + 全高可穿透列表 + 底部半透明毛玻璃浮岛 + 悬浮回底按钮 ──
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .background(palette.canvas),
            ) {
                Scaffold(
                    containerColor = Color.Transparent,
                    topBar = {
                        if (!(ambientActive && clearViewMode)) {
                            FrostedTopBar(
                                source = theaterBackdrop,
                                bottomEdgeAlpha = if (showTopBarDivider && !ambientActive) 1f else 0f,
                            ) {
                                topBarContent()
                            }
                        }
                    },
                ) { scaffoldPadding ->
                    val topBarInset = scaffoldPadding.calculateTopPadding()
                    val layoutDirection = LocalLayoutDirection.current
                    val stagePaddingModifier = Modifier
                        .fillMaxSize()
                        .padding(
                            start = scaffoldPadding.calculateStartPadding(layoutDirection),
                            end = scaffoldPadding.calculateEndPadding(layoutDirection),
                            bottom = scaffoldPadding.calculateBottomPadding(),
                        )
                        .imePadding()
                    val frostedReadable = ambientActive && wideAmbientLayout
                    val focusManager = LocalFocusManager.current

                    Box(modifier = Modifier.fillMaxSize()) {
                        // Layer 1（背景录制源）：映影背景与全高消息列表整体录制，顶栏与底部浮岛实时折射滚动消息
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .composerBackdropSource(theaterBackdrop),
                        ) {
                            if (ambientActive && ambientActor != null && ambientAsset != null) {
                                TheaterAmbientPortraitBackdrop(
                                    actorName = ambientActor.displayName,
                                    actorAvatarPath = ambientActor.avatarPath,
                                    actorSeed = ambientActor.id,
                                    actorColor = ambientActor.profile().avatarColor,
                                    isGm = ambientActor.kind == "GM",
                                    asset = ambientAsset,
                                    moodKey = ambientMood,
                                    presentPortraitCount = presentPortraitActors.size,
                                    selectedPortraitIndex = ambientIndex,
                                    wideLayout = wideAmbientLayout,
                                    clearViewMode = clearViewMode,
                                    palette = palette,
                                    onCycleActor = {
                                        if (presentPortraitActors.size > 1) {
                                            val next = presentPortraitActors[(ambientIndex + 1) % presentPortraitActors.size]
                                            manualFocusActorId = next.id
                                        }
                                    },
                                    onOpenLightbox = { lightboxTarget = ambientActor to ambientMood },
                                    onToggleClearView = { clearViewMode = !clearViewMode },
                                    modifier = Modifier.align(Alignment.TopCenter),
                                )
                            }

                            androidx.compose.animation.AnimatedVisibility(
                                visible = !(ambientActive && clearViewMode),
                                enter = if (animationsEnabled) fadeIn() else EnterTransition.None,
                                exit = if (animationsEnabled) fadeOut() else ExitTransition.None,
                                modifier = stagePaddingModifier.then(
                                    if (ambientActive && !wideAmbientLayout) Modifier.padding(top = 426.dp) else Modifier,
                                ),
                            ) {
                                val listAlignmentModifier = if (ambientActive && wideAmbientLayout) {
                                    Modifier
                                        .align(Alignment.TopStart)
                                        .fillMaxWidth(0.57f)
                                        .fillMaxHeight()
                                } else {
                                    Modifier
                                        .align(Alignment.Center)
                                        .widthIn(max = InfinitySpacing.ChatMaxWidth)
                                        .fillMaxWidth()
                                        .fillMaxHeight()
                                }
                                val listTopPadding = if (ambientActive && !wideAmbientLayout) 10.dp else topBarInset + 10.dp
                                val horizontalPadding = if (useCenteredInlineWidth) 22.dp else InfinitySpacing.ChatHorizontal

                                LazyColumn(
                                    state = listState,
                                    modifier = listAlignmentModifier
                                        .nestedScroll(userScrollConnection)
                                        .graphicsLayer {
                                            alpha = if (initialSettled || tailItemIndex < 0) 1f else 0f
                                        }
                                        .pointerInput(focusManager) {
                                            detectTapGestures(onLongPress = {}, onTap = { focusManager.clearFocus() })
                                        },
                                    contentPadding = PaddingValues(
                                        start = horizontalPadding,
                                        top = listTopPadding,
                                        end = horizontalPadding,
                                        bottom = composerInsets.contentBottom + generatingExtraBottom,
                                    ),
                                    verticalArrangement = Arrangement.spacedBy(
                                        if (effectivePortraitMode == StoryPortraitDisplayMode.INLINE_CARD ||
                                            effectivePortraitMode == StoryPortraitDisplayMode.CARD_BACKDROP
                                        ) 15.dp else 12.dp,
                                    ),
                                ) {
                                    if (showHistoryHeader) {
                                        item(key = HISTORY_WINDOW_HEADER_KEY, contentType = "history_window_header") {
                                            HistoryWindowHeader(
                                                segments = if (state.historyWindow.loadingOlder) {
                                                    listOf(stringResource(R.string.history_window_loading_older))
                                                } else {
                                                    listOf(
                                                        stringResource(R.string.history_window_load_older_theater),
                                                        stringResource(R.string.history_window_remaining_count, state.historyWindow.remainingCount),
                                                    )
                                                },
                                                loading = state.historyWindow.loadingOlder,
                                                onLoadOlder = onLoadOlderHistory,
                                            )
                                        }
                                    }
                                    if (itemsList.isEmpty() && !isActive) {
                                        item(key = "empty-stage", contentType = "empty_stage") {
                                            Surface(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(vertical = 24.dp),
                                                shape = InfinityShapeTokens.Large,
                                                color = if (frostedReadable) palette.card.copy(alpha = 0.76f) else palette.card,
                                                border = BorderStroke(0.75.dp, palette.hairline),
                                            ) {
                                                Text(
                                                    text = stringResource(R.string.theater_room_empty_stage),
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    color = scheme.onSurfaceVariant,
                                                    modifier = Modifier.padding(16.dp),
                                                )
                                            }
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
                                        when (item) {
                                            is StoryTimelineItem.HiddenPrivateEvent -> HiddenPrivateEventRow(item = item, palette = palette)
                                            is StoryTimelineItem.Visible -> {
                                                val seat = item.participantId?.let(participantsById::get)
                                                val resolvedPortrait = seat?.takeIf { it.kind != "GM" }?.resolvePortrait(item.expressionMood)
                                                VisibleTimelineRow(
                                                    item = item,
                                                    palette = palette,
                                                    isDirectorView = state.isDirectorView,
                                                    readAloudPhase = readAloudState.phaseFor(item.messageId),
                                                    busy = isActive,
                                                    portraitMode = effectivePortraitMode,
                                                    portraitAsset = resolvedPortrait,
                                                    compactScreen = compactScreen,
                                                    allowInlineAnimatedGif = idx == lastVisibleIdx,
                                                    frostedReadable = frostedReadable,
                                                    onOpenPortrait = if (seat != null && resolvedPortrait != null) {
                                                        { lightboxTarget = seat to item.expressionMood }
                                                    } else {
                                                        null
                                                    },
                                                    onCopy = { onCopyMessage(item.content) },
                                                    onSelectText = { selectTextTarget = item },
                                                    onReadAloud = { onReadAloud(item) },
                                                    onReroll = { onReroll(item.messageId) },
                                                    onRegeneratePlayer = { onRegenerateFromPlayer(item.messageId) },
                                                    onEditPlayerSubmit = { newContent ->
                                                        autoFollowEnabled = true
                                                        onEditAndRegeneratePlayer(item.messageId, newContent)
                                                    },
                                                    onRequestEdit = {
                                                        editMessageTarget = item
                                                        editMessageDraft = item.content
                                                    },
                                                    onRequestDelete = { deleteMessageTarget = item },
                                                    onSettleWorldEffects = {
                                                        autoFollowEnabled = true
                                                        onSettleWorldEffects(item.messageId)
                                                    },
                                                    onSwitchBranch = onSwitchBranch,
                                                )
                                            }
                                        }
                                    }

                                    if (isActive) {
                                        item(key = "live-streaming", contentType = "live_streaming") {
                                            LiveStreamingRow(
                                                liveState = state.liveState,
                                                participants = snapshot?.participants.orEmpty(),
                                                palette = palette,
                                                runStartedAtMs = activeRunStartedAt,
                                            )
                                        }
                                    }

                                    item(key = "theater_bottom_spacer", contentType = "bottom_spacer") {
                                        Spacer(modifier = Modifier.height(16.dp))
                                    }
                                }
                            }
                        }

                        // Layer 2（位于背景源之外，杜绝自录制递归）：一键回底悬浮按钮 + 底部半透明毛玻璃浮岛与快捷选项
                        if (!(ambientActive && clearViewMode)) {
                            Box(modifier = stagePaddingModifier) {
                                val overlayColumnModifier = if (ambientActive && wideAmbientLayout) {
                                    Modifier
                                        .align(Alignment.BottomStart)
                                        .fillMaxWidth(0.57f)
                                } else {
                                    Modifier
                                        .align(Alignment.BottomCenter)
                                        .widthIn(max = InfinitySpacing.ChatMaxWidth)
                                        .fillMaxWidth()
                                }

                                androidx.compose.animation.AnimatedVisibility(
                                    visible = isUserScrolledAway && (!isActive || !autoFollowEnabled),
                                    enter = fadeIn(),
                                    exit = fadeOut(),
                                    modifier = Modifier
                                        .then(
                                            if (ambientActive && wideAmbientLayout) {
                                                Modifier
                                                    .align(Alignment.BottomStart)
                                                    .fillMaxWidth(0.57f)
                                            } else {
                                                Modifier.align(Alignment.BottomCenter)
                                            },
                                        )
                                        .padding(bottom = composerInsets.fabBottom),
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        InfinityFloatingActionButton(
                                            icon = Icons.Rounded.ArrowDownward,
                                            contentDescription = stringResource(R.string.chat_cd_scroll_bottom),
                                            onClick = {
                                                autoFollowEnabled = true
                                                uiScope.launch { snapTailToBottom(tailItemIndex) }
                                            },
                                            primary = false,
                                            compact = true,
                                        )
                                    }
                                }

                                CompositionLocalProvider(LocalComposerBackdrop provides theaterBackdrop) {
                                    val quickChoices = snapshot?.quickChoices.orEmpty()
                                    val showQuickChoices = snapshot?.roomConfig?.quickChoicesEnabled == true &&
                                        quickChoices.isNotEmpty() && !isActive
                                    Column(
                                        modifier = overlayColumnModifier
                                            .onSizeChanged { measuredComposerHeightPx = it.height }
                                            .padding(horizontal = ComposerIslandHorizontalPadding)
                                            .padding(bottom = 8.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        AnimatedVisibility(
                                            visible = showQuickChoices,
                                            enter = if (animationsEnabled) InfinityMotion.expandIn else EnterTransition.None,
                                            exit = if (animationsEnabled) InfinityMotion.shrinkOut else ExitTransition.None,
                                        ) {
                                            TheaterQuickChoicesStrip(
                                                choices = quickChoices,
                                                palette = palette,
                                                enabled = !isActive,
                                                onSelectChoice = {
                                                    autoFollowEnabled = true
                                                    onSelectQuickChoice(it)
                                                },
                                            )
                                        }
                                        TheaterComposerDock(
                                            presentActors = presentActors,
                                            hasPresentHost = hasPresentHost,
                                            composerMode = state.composerMode,
                                            draftText = state.draftText,
                                            privateTargetIds = state.privateTargetIds,
                                            cueParticipantId = state.cueParticipantId,
                                            settleWorldEffects = state.settleWorldEffects,
                                            isGenerating = isActive,
                                            isDirectorView = state.isDirectorView,
                                            isSpoilerLocked = state.isSpoilerLocked,
                                            effectivePortraitMode = effectivePortraitMode,
                                            roomPortraitModeOverride = roomPortraitModeOverride,
                                            defaultPortraitMode = state.theaterDefaultModels.portraitDisplayMode,
                                            palette = palette,
                                            onDraftChange = onDraftChange,
                                            onModeChange = onModeChange,
                                            onTogglePrivateTarget = onTogglePrivateTarget,
                                            onToggleSettleWorldEffects = onToggleSettleWorldEffects,
                                            onCueActor = onCueActor,
                                            onTogglePerspective = handleTogglePerspective,
                                            onUpdateRoomPortraitMode = onUpdateRoomPortraitMode,
                                            onSend = {
                                                autoFollowEnabled = true
                                                onSend()
                                            },
                                            onCancelRun = onCancelRun,
                                        )
                                    }
                                }
                            }
                        }

                        androidx.compose.animation.AnimatedVisibility(
                            visible = ambientActive && clearViewMode,
                            enter = if (animationsEnabled) fadeIn() else EnterTransition.None,
                            exit = if (animationsEnabled) fadeOut() else ExitTransition.None,
                            modifier = Modifier.fillMaxSize(),
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .clickable(role = Role.Button) { clearViewMode = false },
                            ) {
                                InfinityButton(
                                    text = stringResource(R.string.theater_portrait_exit_clear_view),
                                    onClick = { clearViewMode = false },
                                    variant = InfinityButtonVariant.Surface,
                                    size = InfinityButtonSize.Compact,
                                    icon = Icons.Rounded.VisibilityOff,
                                    modifier = Modifier
                                        .align(Alignment.BottomCenter)
                                        .navigationBarsPadding()
                                        .padding(bottom = 24.dp),
                                )
                            }
                        }
                    }
                }
            }

            AnimatedVisibility(
                visible = inspectorDockedNow,
                enter = if (animationsEnabled) expandHorizontally() + fadeIn() else EnterTransition.None,
                exit = if (animationsEnabled) shrinkHorizontally() + fadeOut() else ExitTransition.None,
            ) {
                if (snapshot != null) {
                    Row(modifier = Modifier.fillMaxHeight()) {
                        Box(
                            modifier = Modifier
                                .width(1.dp)
                                .fillMaxHeight()
                                .background(palette.hairline),
                        )
                        TheaterInspectorPanel(
                            snapshot = snapshot,
                            activeTab = inspectorTab,
                            onSelectTab = { inspectorTab = it },
                            isDirectorView = state.isDirectorView,
                            libraryCharacters = state.libraryCharacters,
                            libraryPersonas = state.libraryPersonas,
                            libraryLorebooks = state.libraryLorebooks,
                            theaterDefaultModels = state.theaterDefaultModels,
                            dailyAgents = state.dailyAgents,
                            onTogglePresence = onTogglePresence,
                            onUpdateParticipantInRoom = onUpdateParticipantInRoom,
                            onRemoveParticipant = onRemoveParticipant,
                            onAddCharacter = onAddCharacter,
                            onAddGuestAgent = onAddGuestAgent,
                            onAddManualStateField = onAddManualStateField,
                            onUpdateRoomModel = onUpdateRoomModel,
                            onUpdateRoomPortraitMode = onUpdateRoomPortraitMode,
                            onBindLorebook = onBindLorebook,
                            onUnbindLorebook = onUnbindLorebook,
                            onRefreshLorebook = onRefreshLorebook,
                            onSwitchPlayerPersona = onSwitchPlayerPersona,
                            onUpdatePlayerPersona = onUpdatePlayerPersona,
                            onUpdateRoomSettings = onUpdateRoomSettings,
                            backgroundStatus = state.backgroundStatus,
                            onUpdateRoomConfig = onUpdateRoomConfig,
                            onUpdateRoomScenario = onUpdateRoomScenario,
                            onRetryBackgroundTasks = onRetryBackgroundTasks,
                            isSpoilerLocked = state.isSpoilerLocked,
                            onUpdateExternalKnowledge = onUpdateExternalKnowledge,
                            onLoadExternalSources = onLoadExternalSources,
                            onLoadCollectionChapters = onLoadCollectionChapters,
                            docked = true,
                            modifier = Modifier
                                .width(dockedInspectorWidth)
                                .background(palette.chrome)
                                .windowInsetsPadding(WindowInsets.statusBars)
                                .navigationBarsPadding(),
                        )
                    }
                }
            }
        }
    }

    // Inspector BottomSheet on compact screens
    if (snapshot != null) {
        InfinityBottomSheet(
            show = inspectorSheetOpen,
            onDismiss = { inspectorSheetOpen = false },
            title = stringResource(R.string.theater_room_inspector_cd),
            height = InfinitySheetHeight.Large,
            dragGesturesEnabled = false,
        ) {
            TheaterInspectorPanel(
                snapshot = snapshot,
                activeTab = inspectorTab,
                onSelectTab = { inspectorTab = it },
                isDirectorView = state.isDirectorView,
                libraryCharacters = state.libraryCharacters,
                libraryPersonas = state.libraryPersonas,
                libraryLorebooks = state.libraryLorebooks,
                theaterDefaultModels = state.theaterDefaultModels,
                dailyAgents = state.dailyAgents,
                onTogglePresence = onTogglePresence,
                onUpdateParticipantInRoom = onUpdateParticipantInRoom,
                onRemoveParticipant = onRemoveParticipant,
                onAddCharacter = onAddCharacter,
                onAddGuestAgent = onAddGuestAgent,
                onAddManualStateField = onAddManualStateField,
                onUpdateRoomModel = onUpdateRoomModel,
                onUpdateRoomPortraitMode = onUpdateRoomPortraitMode,
                onBindLorebook = onBindLorebook,
                onUnbindLorebook = onUnbindLorebook,
                onRefreshLorebook = onRefreshLorebook,
                onSwitchPlayerPersona = onSwitchPlayerPersona,
                onUpdatePlayerPersona = onUpdatePlayerPersona,
                onUpdateRoomSettings = onUpdateRoomSettings,
                backgroundStatus = state.backgroundStatus,
                onUpdateRoomConfig = onUpdateRoomConfig,
                onUpdateRoomScenario = onUpdateRoomScenario,
                onRetryBackgroundTasks = onRetryBackgroundTasks,
                isSpoilerLocked = state.isSpoilerLocked,
                onUpdateExternalKnowledge = onUpdateExternalKnowledge,
                onLoadExternalSources = onLoadExternalSources,
                onLoadCollectionChapters = onLoadCollectionChapters,
                modifier = Modifier.fillMaxSize(),
            )
        }
    }

    // Full-screen Portrait Lightbox
    lightboxTarget?.let { (seat, moodKey) ->
        TheaterPortraitLightbox(
            actorName = seat.displayName,
            subtitle = snapshot?.session?.title,
            avatarPath = seat.avatarPath,
            actorSeed = seat.id,
            actorColor = seat.profile().avatarColor,
            isGm = seat.kind == "GM",
            manifest = seat.effectivePortraitManifest(),
            roomOverride = seat.roomPortraitOverride(),
            roomOverrideLabel = seat.roomPortraitOverrideLabel(),
            initialMood = moodKey ?: actorMoods[seat.id],
            onDismiss = { lightboxTarget = null },
        )
    }

    if (peekConfirmOpen) {
        InfinityConfirmDialog(
            title = stringResource(R.string.theater_peek_dialog_title),
            message = stringResource(R.string.theater_peek_dialog_message),
            confirmText = stringResource(R.string.theater_peek_dialog_confirm),
            onConfirm = {
                peekConfirmOpen = false
                onSwitchPerspective(StoryPerspective.DIRECTOR)
            },
            onCancel = { peekConfirmOpen = false },
        )
    }

    if (unlockConfirmOpen) {
        InfinityConfirmDialog(
            title = stringResource(R.string.theater_unlock_dialog_title),
            message = stringResource(R.string.theater_unlock_dialog_message),
            confirmText = stringResource(R.string.theater_unlock_dialog_confirm),
            onConfirm = {
                unlockConfirmOpen = false
                onConcludeAndUnlock()
            },
            onCancel = { unlockConfirmOpen = false },
            isDestructive = true,
        )
    }

    if (deleteConfirmOpen) {
        InfinityConfirmDialog(
            title = stringResource(R.string.theater_delete_room_title),
            message = stringResource(R.string.theater_delete_room_message),
            confirmText = stringResource(R.string.theater_action_delete),
            onConfirm = {
                deleteConfirmOpen = false
                onDeleteRoom()
            },
            onCancel = { deleteConfirmOpen = false },
            isDestructive = true,
        )
    }

    deleteMessageTarget?.let { target ->
        InfinityConfirmDialog(
            title = stringResource(R.string.theater_msg_delete_title),
            message = stringResource(R.string.theater_msg_delete_message),
            confirmText = stringResource(R.string.theater_action_delete),
            onConfirm = {
                deleteMessageTarget = null
                onDeleteMessage(target.messageId)
            },
            onCancel = { deleteMessageTarget = null },
            isDestructive = true,
        )
    }

    editMessageTarget?.let { target ->
        InfinityConfirmDialog(
            title = stringResource(R.string.theater_msg_edit_title),
            message = stringResource(R.string.theater_msg_edit_hint),
            confirmText = stringResource(R.string.theater_action_save),
            confirmEnabled = editMessageDraft.isNotBlank(),
            onConfirm = {
                val updated = editMessageDraft.trim()
                editMessageTarget = null
                if (updated.isNotEmpty()) {
                    onEditMessage(target.messageId, updated)
                }
            },
            onCancel = { editMessageTarget = null },
            content = {
                InfinityTextField(
                    value = editMessageDraft,
                    onValueChange = { editMessageDraft = it },
                    minLines = 3,
                    maxLines = 8,
                    compact = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            },
        )
    }

    selectTextTarget?.let { target ->
        MessageTextSelectionSheet(
            show = true,
            text = target.content,
            sourceMessageId = target.messageId,
            fontSize = 15,
            onDismiss = { selectTextTarget = null },
        )
    }
    }
}

@Composable
private fun HiddenPrivateEventRow(
    item: StoryTimelineItem.HiddenPrivateEvent,
    palette: TheaterObsidianPalette,
) {
    val scheme = MaterialTheme.colorScheme
    val warning = MaterialTheme.infinityDomainColors.warning
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        if (item.hiddenDiceCount > 0) {
            TheaterHiddenDiceStrip(count = item.hiddenDiceCount, palette = palette)
        }
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = InfinityShapeTokens.Medium,
            color = palette.chip,
            border = BorderStroke(0.75.dp, warning.copy(alpha = 0.30f)),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(7.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Rounded.Lock, contentDescription = null, tint = warning, modifier = Modifier.size(14.dp))
                Text(
                    text = stringResource(
                        R.string.theater_hidden_private_event,
                        item.participantNames.joinToString("、"),
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = scheme.onSurfaceVariant,
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun VisibleTimelineRow(
    item: StoryTimelineItem.Visible,
    palette: TheaterObsidianPalette,
    isDirectorView: Boolean,
    readAloudPhase: ReadAloudPhase,
    busy: Boolean,
    portraitMode: StoryPortraitDisplayMode,
    portraitAsset: StoryPortraitAsset?,
    compactScreen: Boolean,
    allowInlineAnimatedGif: Boolean,
    frostedReadable: Boolean,
    onOpenPortrait: (() -> Unit)?,
    onCopy: () -> Unit,
    onSelectText: () -> Unit,
    onReadAloud: () -> Unit,
    onReroll: () -> Unit,
    onRegeneratePlayer: () -> Unit,
    onEditPlayerSubmit: (String) -> Unit,
    onRequestEdit: () -> Unit,
    onRequestDelete: () -> Unit,
    onSettleWorldEffects: () -> Unit,
    onSwitchBranch: (String) -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val domain = MaterialTheme.infinityDomainColors
    val timestampText = remember(item.createdAt) {
        SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(item.createdAt))
    }
    val branchIds = remember(item.messageId, item.orderedBranchMessageIds, item.siblingMessageIds) {
        item.orderedBranchMessageIds.ifEmpty { listOf(item.messageId) + item.siblingMessageIds }
    }
    val totalBranches = maxOf(item.branchCount, branchIds.size)
    val settleMenuBlock: (@Composable (dismiss: () -> Unit) -> Unit)? =
        if (item.canSettleWorldEffects && !busy) {
            { dismiss ->
                InfinityMenuItem(
                    text = { Text(stringResource(R.string.theater_private_settle_action)) },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            tint = scheme.primary,
                            modifier = Modifier.size(18.dp),
                        )
                    },
                    onClick = {
                        dismiss()
                        onSettleWorldEffects()
                    },
                )
            }
        } else {
            null
        }

    when (item.authorKind) {
        "NARRATOR" -> {
            var showNarratorMenu by remember(item.messageId) { mutableStateOf(false) }
            val menuTouch = rememberInfinityMenuTouch()
            Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Box {
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .infinityMenuTouch(menuTouch)
                            .combinedClickable(
                                onClick = {},
                                onLongClick = { showNarratorMenu = true },
                            ),
                        shape = InfinityShapeTokens.Medium,
                        color = if (frostedReadable) palette.chip.copy(alpha = 0.78f) else palette.chip,
                        border = BorderStroke(0.75.dp, palette.hairline),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(7.dp),
                            verticalAlignment = Alignment.Top,
                        ) {
                            Icon(
                                Icons.Rounded.Campaign,
                                contentDescription = null,
                                tint = scheme.onSurfaceVariant,
                                modifier = Modifier
                                    .padding(top = 3.dp)
                                    .size(15.dp),
                            )
                            MarkdownText(
                                markdown = item.content,
                                fontSize = 14,
                                overrideColor = scheme.onSurfaceVariant,
                                compactSpacing = false,
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                    MessageContextMenu(
                        expanded = showNarratorMenu,
                        onDismiss = { showNarratorMenu = false },
                        touch = menuTouch,
                        onCopy = onCopy,
                        onSelectText = if (item.content.isNotBlank()) onSelectText else null,
                        onEdit = if (item.canEdit && !busy) onRequestEdit else null,
                        onDelete = if (item.canDelete && !busy) onRequestDelete else null,
                        timestamp = timestampText,
                    )
                }
                if (totalBranches > 1) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End,
                    ) {
                        TheaterBranchPill(
                            branchIds = branchIds,
                            currentIndex = item.branchIndex,
                            totalBranches = totalBranches,
                            busy = busy,
                            palette = palette,
                            onSwitchBranch = onSwitchBranch,
                        )
                    }
                }
            }
        }

        "PLAYER" -> {
            val privateNames = item.privateAudienceNames?.filterNot { it == item.authorName }
            val syntheticMessage = remember(item.messageId, item.content, item.createdAt) {
                Message(
                    id = item.messageId,
                    role = MessageRole.USER,
                    content = item.content,
                    createdAt = item.createdAt,
                )
            }
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                if (!privateNames.isNullOrEmpty()) {
                    TheaterTagBadge(
                        text = stringResource(R.string.theater_badge_private_to, privateNames.joinToString("、")),
                        accent = scheme.primary,
                        icon = Icons.Rounded.Lock,
                    )
                }
                UserMessageBubble(
                    message = syntheticMessage,
                    fontSize = 15,
                    onCopy = onCopy,
                    onRegenerate = if (item.canRegenerate && !busy) onRegeneratePlayer else null,
                    onEditSubmit = if (item.canEdit && !busy) { payload ->
                        onEditPlayerSubmit(payload.content)
                    } else null,
                    onDelete = if (item.canDelete && !busy) onRequestDelete else null,
                    extraMenuItems = settleMenuBlock,
                )
                if (totalBranches > 1) {
                    TheaterBranchPill(
                        branchIds = branchIds,
                        currentIndex = item.branchIndex,
                        totalBranches = totalBranches,
                        busy = busy,
                        palette = palette,
                        onSwitchBranch = onSwitchBranch,
                    )
                }
            }
        }

        else -> {
            val isGm = item.authorKind == "GM"
            val accent = theaterActorAccent(item.participantId ?: item.authorName, item.avatarColor, isGm)
            val isPrivate = !item.privateAudienceNames.isNullOrEmpty()
            val isBackstage = isPrivate && isDirectorView
            val useInlineCard = !isGm && portraitMode == StoryPortraitDisplayMode.INLINE_CARD && portraitAsset != null
            val useCardBackdrop = !isGm && portraitMode == StoryPortraitDisplayMode.CARD_BACKDROP && portraitAsset != null
            val moodBadge = item.expressionMood?.takeIf { !isGm && it != StoryMood.NEUTRAL.key }?.let {
                stringResource(storyMoodLabelRes(it))
            }
            var showActorContextMenu by remember(item.messageId) { mutableStateOf(false) }
            val actorMenuTouch = rememberInfinityMenuTouch()

            val bubbleContent: @Composable () -> Unit = {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(if (useInlineCard) 12.dp else 8.dp),
                    verticalAlignment = Alignment.Top,
                ) {
                    if (useInlineCard && portraitAsset != null) {
                        TheaterInlinePortraitCard(
                            asset = portraitAsset,
                            actorName = item.authorName,
                            actorSeed = item.participantId ?: item.authorName,
                            actorColor = item.avatarColor,
                            isGm = isGm,
                            cardWidth = if (compactScreen) 50.dp else 62.dp,
                            cardHeight = if (compactScreen) 74.dp else 90.dp,
                            allowAnimatedGif = allowInlineAnimatedGif,
                            onClick = { onOpenPortrait?.invoke() },
                        )
                    } else {
                        TheaterActorAvatar(
                            name = item.authorName,
                            avatarPath = if (isGm) null else item.avatarPath,
                            avatarColor = if (isGm) null else item.avatarColor,
                            seed = item.participantId ?: item.authorName,
                            isGm = isGm,
                            size = 30.dp,
                            highlighted = readAloudPhase != ReadAloudPhase.IDLE,
                            modifier = if (onOpenPortrait != null && !isGm) {
                                Modifier.clickable(role = Role.Button, onClick = onOpenPortrait)
                            } else {
                                Modifier
                            },
                        )
                    }
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        Box {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .infinityMenuTouch(actorMenuTouch)
                                    .combinedClickable(
                                        onClick = {},
                                        onLongClick = { showActorContextMenu = true },
                                    ),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                            ) {
                                Text(
                                    text = if (isGm) stringResource(R.string.theater_host_display_name) else item.authorName,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = accent,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false),
                                )
                                if (isGm) {
                                    TheaterTagBadge(text = stringResource(R.string.theater_badge_gm), accent = accent)
                                }
                                if (moodBadge != null) {
                                    TheaterTagBadge(text = moodBadge, accent = scheme.primary)
                                }
                                if (isPrivate) {
                                    TheaterTagBadge(
                                        text = if (isDirectorView) {
                                            stringResource(R.string.theater_badge_only_visible, item.privateAudienceNames!!.joinToString("、"))
                                        } else {
                                            stringResource(R.string.theater_badge_private_reply)
                                        },
                                        accent = if (isDirectorView) domain.warning else accent,
                                        icon = Icons.Rounded.Lock,
                                    )
                                }
                            }
                            MessageContextMenu(
                                expanded = showActorContextMenu,
                                onDismiss = { showActorContextMenu = false },
                                touch = actorMenuTouch,
                                onCopy = onCopy,
                                onSelectText = if (item.content.isNotBlank()) onSelectText else null,
                                onEdit = if (item.canEdit && !busy) onRequestEdit else null,
                                onRegenerate = if (item.canReroll && !busy) onReroll else null,
                                onDelete = if (item.canDelete && !busy) onRequestDelete else null,
                                extraMenuItems = settleMenuBlock,
                                timestamp = timestampText,
                            )
                        }

                        if (item.hiddenDiceCount > 0) {
                            TheaterHiddenDiceStrip(count = item.hiddenDiceCount, palette = palette)
                        }
                        item.diceRolls.forEach { roll ->
                            TheaterDiceRollCard(roll = roll, palette = palette)
                        }
                        item.retrievalTrace?.let { trace ->
                            TheaterRetrievalTraceInline(
                                trace = trace,
                                palette = palette,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }

                        SelectionContainer {
                            MarkdownText(
                                markdown = item.content,
                                fontSize = 15,
                                compactSpacing = false,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .then(if (useCardBackdrop) Modifier.padding(end = 14.dp) else Modifier),
                            )
                        }

                        // 直接复用智能体会话页同款 AssistantActionRow（复制、朗读、重生成、更多->选字/编辑/结算/删除 + 时间戳）
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(modifier = Modifier.weight(1f)) {
                                AssistantActionRow(
                                    modelDisplayName = "",
                                    timestamp = timestampText,
                                    isGenerating = false,
                                    onCopy = onCopy,
                                    onReadAloud = onReadAloud,
                                    readAloudPhase = readAloudPhase,
                                    onRegenerate = if (item.canReroll && !busy) onReroll else null,
                                    onSelectText = if (item.content.isNotBlank()) onSelectText else null,
                                    onEdit = if (item.canEdit && !busy) onRequestEdit else null,
                                    onDelete = if (item.canDelete && !busy) onRequestDelete else null,
                                    extraMenuItems = settleMenuBlock,
                                    animateVisibility = false,
                                )
                            }
                            if (totalBranches > 1) {
                                Spacer(Modifier.width(4.dp))
                                TheaterBranchPill(
                                    branchIds = branchIds,
                                    currentIndex = item.branchIndex,
                                    totalBranches = totalBranches,
                                    busy = busy,
                                    palette = palette,
                                    onSwitchBranch = onSwitchBranch,
                                )
                            }
                        }
                    }
                }
            }

            if (useCardBackdrop && portraitAsset != null) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    item.presenceEvents.forEach { event ->
                        PresenceEventBanner(event = event, fallbackOperator = item.authorName, palette = palette)
                    }
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = InfinityShapeTokens.Large,
                        color = palette.card,
                        border = BorderStroke(
                            0.85.dp,
                            if (isBackstage) domain.warning.copy(alpha = 0.45f) else accent.copy(alpha = 0.28f),
                        ),
                    ) {
                        Box(modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
                            TheaterCardBackdropLayer(
                                asset = portraitAsset,
                                actorName = item.authorName,
                                accent = accent,
                                allowAnimatedGif = allowInlineAnimatedGif,
                                palette = palette,
                                modifier = Modifier.matchParentSize(),
                            )
                            Box(modifier = Modifier.padding(horizontal = 13.dp, vertical = 11.dp)) {
                                bubbleContent()
                            }
                        }
                    }
                }
            } else if (isBackstage) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = InfinityShapeTokens.Large,
                    color = if (frostedReadable) palette.card.copy(alpha = 0.80f) else palette.card,
                    border = BorderStroke(0.85.dp, domain.warning.copy(alpha = 0.42f)),
                ) {
                    Box(modifier = Modifier.padding(10.dp)) { bubbleContent() }
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    item.presenceEvents.forEach { event ->
                        PresenceEventBanner(event = event, fallbackOperator = item.authorName, palette = palette)
                    }
                    if (frostedReadable) {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = InfinityShapeTokens.Large,
                            color = palette.card.copy(alpha = 0.74f),
                            border = BorderStroke(0.75.dp, palette.hairline),
                        ) {
                            Box(modifier = Modifier.padding(11.dp)) { bubbleContent() }
                        }
                    } else {
                        bubbleContent()
                    }
                }
            }
        }
    }
}

@Composable
private fun TheaterBranchPill(
    branchIds: List<String>,
    currentIndex: Int,
    totalBranches: Int,
    busy: Boolean,
    palette: TheaterObsidianPalette,
    onSwitchBranch: (String) -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val currentIdx = currentIndex.coerceIn(0, totalBranches - 1)
    val hasPrev = currentIdx > 0 && !busy
    val hasNext = currentIdx < totalBranches - 1 && !busy
    Surface(
        shape = CircleShape,
        color = palette.chip,
        border = BorderStroke(0.75.dp, palette.hairline),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 3.dp, vertical = 1.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(26.dp)
                    .clip(CircleShape)
                    .clickable(enabled = hasPrev, role = Role.Button) {
                        branchIds.getOrNull(currentIdx - 1)?.let(onSwitchBranch)
                    },
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    Icons.Rounded.ChevronLeft,
                    contentDescription = stringResource(R.string.theater_branch_prev_cd),
                    tint = if (hasPrev) scheme.onSurface else scheme.onSurfaceVariant.copy(alpha = 0.35f),
                    modifier = Modifier.size(17.dp),
                )
            }
            Text(
                text = stringResource(R.string.theater_branch_counter, currentIdx + 1, totalBranches),
                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                fontWeight = FontWeight.Medium,
                color = scheme.onSurface,
                maxLines = 1,
                softWrap = false,
                modifier = Modifier.padding(horizontal = 4.dp),
            )
            Box(
                modifier = Modifier
                    .size(26.dp)
                    .clip(CircleShape)
                    .clickable(enabled = hasNext, role = Role.Button) {
                        branchIds.getOrNull(currentIdx + 1)?.let(onSwitchBranch)
                    },
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    Icons.Rounded.ChevronRight,
                    contentDescription = stringResource(R.string.theater_branch_next_cd),
                    tint = if (hasNext) scheme.onSurface else scheme.onSurfaceVariant.copy(alpha = 0.35f),
                    modifier = Modifier.size(17.dp),
                )
            }
        }
    }
}

@Composable
private fun PresenceEventBanner(
    event: StoryPresenceEvent,
    fallbackOperator: String,
    palette: TheaterObsidianPalette,
) {
    val scheme = MaterialTheme.colorScheme
    val domain = MaterialTheme.infinityDomainColors
    val accent = if (event.present) domain.success else domain.warning
    val operator = event.operatorName.ifBlank { fallbackOperator }
    val text = when {
        event.present -> stringResource(R.string.theater_presence_event_present, operator, event.actorName)
        event.note.isNotBlank() -> stringResource(R.string.theater_presence_event_absent_note, operator, event.actorName, event.note)
        else -> stringResource(R.string.theater_presence_event_absent, operator, event.actorName)
    }
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = InfinityShapeTokens.Large,
        color = palette.card,
        border = BorderStroke(0.75.dp, accent.copy(alpha = 0.45f)),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                Icons.AutoMirrored.Rounded.DirectionsWalk,
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(16.dp),
            )
            Text(
                text = text,
                style = MaterialTheme.typography.bodySmall,
                color = scheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun LiveStreamingRow(
    liveState: com.promenar.infinity.data.story.orchestration.StoryOrchestratorLiveState,
    participants: List<SessionParticipantEntity>,
    palette: TheaterObsidianPalette,
    runStartedAtMs: Long? = null,
) {
    val scheme = MaterialTheme.colorScheme
    val inInspection = LocalInspectionMode.current
    val seat = participants.firstOrNull { it.id == liveState.activeSpeakerParticipantId }
    val name = liveState.activeSpeakerName ?: seat?.displayName
    val elapsedSec by produceState(initialValue = 0L, runStartedAtMs, inInspection) {
        if (runStartedAtMs == null || inInspection) {
            value = 0L
        } else {
            while (true) {
                value = ((System.currentTimeMillis() - runStartedAtMs).coerceAtLeast(0L)) / 1_000L
                delay(1_000L)
            }
        }
    }
    val elapsedText = formatStoryElapsed(elapsedSec)
    val hasStreamingBody = liveState.streamingText.isNotBlank()
    val isGm = seat?.kind == "GM"
    val seatAvatarColor = remember(seat?.id, seat?.characterSnapshotJson) { seat?.profile()?.avatarColor }
    val speakerAccent = if (seat != null) {
        theaterActorAccent(seat.id, seatAvatarColor, isGm)
    } else {
        scheme.primary
    }
    val statusLabel = when {
        liveState.phase == StoryOrchestratorPhase.EXECUTING_TOOLS ->
            stringResource(R.string.theater_status_tools_label)
        hasStreamingBody || liveState.phase == StoryOrchestratorPhase.STREAMING ->
            stringResource(R.string.theater_status_streaming_label)
        else ->
            stringResource(R.string.theater_status_planning_label)
    }

    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Top) {
        if (seat != null) {
            TheaterActorAvatar(
                name = seat.displayName,
                avatarPath = seat.avatarPath,
                avatarColor = seatAvatarColor,
                seed = seat.id,
                isGm = isGm,
                size = 30.dp,
                highlighted = true,
            )
        }
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                // 对齐对话页 LiveStep 单活动点原则：首字前动画挂在状态行，正文到达后迁移至文末
                if (!hasStreamingBody) {
                    GenerationDots()
                }
                if (!name.isNullOrBlank()) {
                    Text(
                        text = name,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = speakerAccent,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                }
                InfinityMetaLine(
                    segments = listOf(statusLabel, elapsedText),
                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                    color = if (hasStreamingBody) scheme.onSurfaceVariant else scheme.primary,
                    maxLines = 1,
                )
            }
            val retrievalHint = liveState.retrievalStatusText?.takeIf {
                it.isNotBlank() && liveState.phase == StoryOrchestratorPhase.BUILDING_CONTEXT
            }
            if (retrievalHint != null) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = scheme.primary.copy(alpha = 0.08f),
                    border = BorderStroke(0.65.dp, scheme.primary.copy(alpha = 0.36f)),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        TheaterStatusDot(TheaterIndicatorTone.RUNNING)
                        Text(
                            text = retrievalHint,
                            style = MaterialTheme.typography.labelSmall,
                            color = scheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
            if (hasStreamingBody) {
                MarkdownText(
                    markdown = liveState.streamingText,
                    isStreaming = true,
                    fontSize = 15,
                    compactSpacing = false,
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    GenerationDots()
                }
            }
        }
    }
}

@Composable
private fun TheaterComposerDock(
    presentActors: List<SessionParticipantEntity>,
    hasPresentHost: Boolean,
    composerMode: TheaterComposerMode,
    draftText: String,
    privateTargetIds: Set<String>,
    cueParticipantId: String?,
    settleWorldEffects: Boolean,
    isGenerating: Boolean,
    isDirectorView: Boolean,
    isSpoilerLocked: Boolean,
    effectivePortraitMode: StoryPortraitDisplayMode,
    roomPortraitModeOverride: StoryPortraitDisplayMode?,
    defaultPortraitMode: StoryPortraitDisplayMode,
    palette: TheaterObsidianPalette,
    onDraftChange: (String) -> Unit,
    onModeChange: (TheaterComposerMode) -> Unit,
    onTogglePrivateTarget: (String) -> Unit,
    onToggleSettleWorldEffects: () -> Unit,
    onCueActor: (String) -> Unit,
    onTogglePerspective: () -> Unit,
    onUpdateRoomPortraitMode: (StoryPortraitDisplayMode?) -> Unit,
    onSend: () -> Unit,
    onCancelRun: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val domain = MaterialTheme.infinityDomainColors
    val hostLabel = stringResource(R.string.theater_host_display_name)
    val privateNames = presentActors
        .filter { it.id in privateTargetIds }
        .map { if (it.kind == "GM") hostLabel else it.displayName }
    val material = composerIslandMaterial()
    var speechModeMenuOpen by remember { mutableStateOf(false) }
    var portraitModeMenuOpen by remember { mutableStateOf(false) }

    val placeholder = when (composerMode) {
        TheaterComposerMode.PUBLIC -> stringResource(R.string.theater_composer_hint_public)
        TheaterComposerMode.NARRATOR -> stringResource(R.string.theater_composer_hint_narrator)
        TheaterComposerMode.PRIVATE -> if (privateNames.isNotEmpty()) {
            stringResource(R.string.theater_composer_hint_private, privateNames.joinToString("、"))
        } else {
            stringResource(R.string.theater_composer_hint_private_pick)
        }
    }

    // 直接复用与智能体会话页同源的 ChatComposerIslandShell + ChatComposerToolChip + GenerationStatusButton
    Box(modifier = modifier.fillMaxWidth()) {
        ChatComposerIslandShell(
            text = draftText,
            placeholder = placeholder,
            onTextChange = onDraftChange,
            canSubmit = draftText.isNotBlank() && !isGenerating,
            onSubmit = onSend,
            isGenerating = isGenerating,
            topContent = {
                if (presentActors.isNotEmpty()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 14.dp, end = 14.dp, top = 10.dp, bottom = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        val cueScroll = rememberScrollState()
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .horizontalFadingEdges(cueScroll)
                                .horizontalScroll(cueScroll),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Text(
                                text = stringResource(R.string.theater_cue_prefix),
                                style = MaterialTheme.typography.labelSmall,
                                color = scheme.onSurfaceVariant,
                                maxLines = 1,
                                softWrap = false,
                            )
                            presentActors.forEach { seat ->
                                val isGm = seat.kind == "GM"
                                val accent = theaterActorAccent(seat.id, seat.profile().avatarColor.takeUnless { isGm }, isGm = isGm)
                                val selected = if (composerMode == TheaterComposerMode.PRIVATE) {
                                    seat.id in privateTargetIds
                                } else {
                                    seat.id == cueParticipantId
                                }
                                Row(
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(if (selected) accent.copy(alpha = 0.22f) else material.chip)
                                        .then(
                                            if (selected) {
                                                Modifier.border(0.75.dp, accent.copy(alpha = 0.64f), CircleShape)
                                            } else {
                                                Modifier
                                            },
                                        )
                                        .clickable(enabled = !isGenerating, role = Role.Button) {
                                            if (composerMode == TheaterComposerMode.PRIVATE) {
                                                onTogglePrivateTarget(seat.id)
                                            } else {
                                                onCueActor(seat.id)
                                            }
                                        }
                                        .padding(start = 3.dp, end = 8.dp, top = 2.dp, bottom = 2.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                                ) {
                                    TheaterActorAvatar(
                                        name = if (isGm) hostLabel else seat.displayName,
                                        avatarPath = if (isGm) null else seat.avatarPath,
                                        avatarColor = if (isGm) null else seat.profile().avatarColor,
                                        seed = seat.id,
                                        isGm = isGm,
                                        size = 18.dp,
                                    )
                                    Text(
                                        text = if (isGm) hostLabel else seat.displayName.substringAfter('·'),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (selected) accent else scheme.onSurface,
                                        maxLines = 1,
                                        softWrap = false,
                                    )
                                }
                            }
                        }
                        Text(
                            text = stringResource(R.string.theater_composer_present_count, presentActors.size),
                            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                            color = scheme.onSurfaceVariant,
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                    HorizontalDivider(color = palette.hairline.copy(alpha = 0.65f))
                }

                AnimatedVisibility(
                    visible = composerMode == TheaterComposerMode.PRIVATE && presentActors.isNotEmpty(),
                    enter = InfinityMotion.expandIn,
                    exit = InfinityMotion.shrinkOut,
                ) {
                    val privateScroll = rememberScrollState()
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalFadingEdges(privateScroll)
                            .horizontalScroll(privateScroll)
                            .padding(start = 12.dp, end = 12.dp, top = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        presentActors.forEach { seat ->
                            val isGm = seat.kind == "GM"
                            val checked = seat.id in privateTargetIds
                            InfinityFilterChip(
                                selected = checked,
                                onClick = { onTogglePrivateTarget(seat.id) },
                                leadingIcon = if (checked) {
                                    { Icon(Icons.Rounded.Lock, contentDescription = null, modifier = Modifier.size(13.dp)) }
                                } else null,
                                label = { Text(if (isGm) hostLabel else seat.displayName, maxLines = 1, softWrap = false) },
                            )
                        }
                        if (hasPresentHost) {
                            InfinityFilterChip(
                                selected = settleWorldEffects,
                                onClick = onToggleSettleWorldEffects,
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Rounded.AutoAwesome,
                                        contentDescription = null,
                                        modifier = Modifier.size(13.dp),
                                    )
                                },
                                label = {
                                    Text(
                                        text = stringResource(R.string.theater_private_settle_chip),
                                        maxLines = 1,
                                        softWrap = false,
                                    )
                                },
                            )
                        }
                    }
                }
            },
            toolbarContent = { islandMaterial ->
                val modeIcon = when (composerMode) {
                    TheaterComposerMode.PUBLIC -> Icons.Rounded.Forum
                    TheaterComposerMode.PRIVATE -> Icons.Rounded.Lock
                    TheaterComposerMode.NARRATOR -> Icons.Rounded.Campaign
                }
                val modeLabel = when (composerMode) {
                    TheaterComposerMode.PUBLIC -> stringResource(R.string.theater_composer_mode_public)
                    TheaterComposerMode.PRIVATE -> if (privateNames.size == 1) {
                        stringResource(R.string.theater_composer_mode_private_target, privateNames.single().substringAfter('·'))
                    } else {
                        stringResource(R.string.theater_composer_mode_private)
                    }
                    TheaterComposerMode.NARRATOR -> stringResource(R.string.theater_composer_mode_narrator)
                }
                val toolbarScroll = rememberScrollState()
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .horizontalFadingEdges(toolbarScroll)
                        .horizontalScroll(toolbarScroll),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Box {
                        ChatComposerToolChip(
                            icon = modeIcon,
                            label = modeLabel,
                            containerColor = islandMaterial.chip,
                            selected = composerMode != TheaterComposerMode.PUBLIC,
                            showArrow = true,
                            onClick = { speechModeMenuOpen = true },
                        )
                        InfinityDropdownMenu(
                            expanded = speechModeMenuOpen,
                            onDismissRequest = { speechModeMenuOpen = false },
                            minWidth = 176.dp,
                        ) {
                            InfinityMenuItem(
                                text = { Text(stringResource(R.string.theater_composer_mode_public)) },
                                leadingIcon = { Icon(Icons.Rounded.Forum, contentDescription = null, modifier = Modifier.size(18.dp)) },
                                selected = composerMode == TheaterComposerMode.PUBLIC,
                                onClick = {
                                    speechModeMenuOpen = false
                                    onModeChange(TheaterComposerMode.PUBLIC)
                                },
                            )
                            InfinityMenuItem(
                                text = { Text(stringResource(R.string.theater_composer_mode_private)) },
                                leadingIcon = { Icon(Icons.Rounded.Lock, contentDescription = null, modifier = Modifier.size(18.dp)) },
                                selected = composerMode == TheaterComposerMode.PRIVATE,
                                onClick = {
                                    speechModeMenuOpen = false
                                    onModeChange(TheaterComposerMode.PRIVATE)
                                },
                            )
                            InfinityMenuItem(
                                text = { Text(stringResource(R.string.theater_composer_mode_narrator)) },
                                leadingIcon = { Icon(Icons.Rounded.Campaign, contentDescription = null, modifier = Modifier.size(18.dp)) },
                                selected = composerMode == TheaterComposerMode.NARRATOR,
                                onClick = {
                                    speechModeMenuOpen = false
                                    onModeChange(TheaterComposerMode.NARRATOR)
                                },
                            )
                        }
                    }

                    ChatComposerToolChip(
                        icon = when {
                            isDirectorView -> Icons.Rounded.Visibility
                            isSpoilerLocked -> Icons.Rounded.Lock
                            else -> Icons.Rounded.VisibilityOff
                        },
                        label = stringResource(
                            if (isDirectorView) R.string.theater_composer_perspective_director
                            else R.string.theater_composer_perspective_player,
                        ),
                        containerColor = islandMaterial.chip,
                        selected = isDirectorView,
                        showArrow = false,
                        accentOverride = if (!isDirectorView && isSpoilerLocked) domain.warning else null,
                        onClick = onTogglePerspective,
                    )

                    Box {
                        val portraitShort = stringResource(storyPortraitModeShortLabelRes(effectivePortraitMode))
                        ChatComposerToolChip(
                            icon = storyPortraitModeIcon(effectivePortraitMode),
                            label = portraitShort,
                            containerColor = islandMaterial.chip,
                            selected = effectivePortraitMode != StoryPortraitDisplayMode.OFF,
                            showArrow = true,
                            onClick = { portraitModeMenuOpen = true },
                        )
                        InfinityDropdownMenu(
                            expanded = portraitModeMenuOpen,
                            onDismissRequest = { portraitModeMenuOpen = false },
                            minWidth = 214.dp,
                        ) {
                            InfinityMenuHeader(stringResource(R.string.theater_portrait_mode_title))
                            StoryPortraitDisplayMode.entries.forEach { mode ->
                                InfinityMenuItem(
                                    text = { Text(stringResource(storyPortraitModeLabelRes(mode))) },
                                    leadingIcon = {
                                        Icon(storyPortraitModeIcon(mode), contentDescription = null, modifier = Modifier.size(18.dp))
                                    },
                                    selected = roomPortraitModeOverride == mode ||
                                        (roomPortraitModeOverride == null && effectivePortraitMode == mode),
                                    onClick = {
                                        portraitModeMenuOpen = false
                                        onUpdateRoomPortraitMode(mode)
                                    },
                                )
                            }
                            if (roomPortraitModeOverride != null) {
                                InfinityMenuDivider()
                                InfinityMenuItem(
                                    text = {
                                        Text(
                                            stringResource(
                                                R.string.theater_portrait_mode_follow_default,
                                                stringResource(storyPortraitModeLabelRes(defaultPortraitMode)),
                                            ),
                                        )
                                    },
                                    leadingIcon = {
                                        Icon(
                                            storyPortraitModeIcon(defaultPortraitMode),
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    },
                                    selected = false,
                                    onClick = {
                                        portraitModeMenuOpen = false
                                        onUpdateRoomPortraitMode(null)
                                    },
                                )
                            }
                        }
                    }
                }

                Spacer(Modifier.width(6.dp))

                GenerationStatusButton(
                    status = if (isGenerating) GenerationStatus.RECEIVING else GenerationStatus.IDLE,
                    onSend = onSend,
                    onStop = onCancelRun,
                    onDismissError = {},
                    enabled = draftText.isNotBlank(),
                    isModelSelected = true,
                )
            },
        )
    }
}
