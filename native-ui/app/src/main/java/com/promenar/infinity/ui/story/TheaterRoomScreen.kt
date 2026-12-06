package com.promenar.infinity.ui.story

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.DirectionsWalk
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.automirrored.rounded.MenuOpen
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.automirrored.rounded.ViewSidebar
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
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
import com.promenar.infinity.data.story.catalog.StoryMood
import com.promenar.infinity.data.story.catalog.StoryParticipantPatch
import com.promenar.infinity.data.story.catalog.StoryPerspective
import com.promenar.infinity.data.story.catalog.StoryPortraitAsset
import com.promenar.infinity.data.story.catalog.StoryPortraitDisplayMode
import com.promenar.infinity.data.story.catalog.StoryScheduling
import com.promenar.infinity.data.story.catalog.effectivePortraitManifest
import com.promenar.infinity.data.story.catalog.portraitDisplayModeOverride
import com.promenar.infinity.data.story.catalog.profile
import com.promenar.infinity.data.story.catalog.resolvePortrait
import com.promenar.infinity.data.story.catalog.roomPortraitOverride
import com.promenar.infinity.data.story.catalog.roomPortraitOverrideLabel
import com.promenar.infinity.data.story.orchestration.StoryOrchestratorPhase
import com.promenar.infinity.data.story.orchestration.StoryPresenceEvent
import com.promenar.infinity.data.story.orchestration.StoryTimelineItem
import com.promenar.infinity.data.story.storage.SessionParticipantEntity
import com.promenar.infinity.ui.chat.ReadAloudPhase
import com.promenar.infinity.ui.chat.SpeechOverride
import com.promenar.infinity.ui.chat.rememberChatReadAloudController
import com.promenar.infinity.ui.common.GenerationDots
import com.promenar.infinity.ui.common.BettboxListGroup
import com.promenar.infinity.ui.common.InfinityBottomSheet
import com.promenar.infinity.ui.common.InfinityButton
import com.promenar.infinity.ui.common.InfinityButtonSize
import com.promenar.infinity.ui.common.InfinityButtonVariant
import com.promenar.infinity.ui.common.InfinityConfirmDialog
import com.promenar.infinity.ui.common.InfinityGroupDivider
import com.promenar.infinity.ui.common.InfinityFilterChip
import com.promenar.infinity.ui.common.InfinityIconButton
import com.promenar.infinity.ui.common.InfinityIconButtonSize
import com.promenar.infinity.ui.common.InfinityIconButtonVariant
import com.promenar.infinity.ui.common.InfinityNoticeSeverity
import com.promenar.infinity.ui.common.InfinitySheetHeight
import com.promenar.infinity.ui.common.InfinitySurfaceMood
import com.promenar.infinity.ui.common.LocalInfinityNoticeController
import com.promenar.infinity.ui.common.LocalInfinitySurfaceMood
import com.promenar.infinity.ui.common.MarkdownText
import com.promenar.infinity.ui.common.network.rememberAnimationsEnabled
import com.promenar.infinity.ui.common.obsidianTopGlint
import com.promenar.infinity.ui.theme.InfinityMotion
import com.promenar.infinity.ui.theme.InfinityShapeTokens
import com.promenar.infinity.ui.theme.forInput
import com.promenar.infinity.ui.theme.infinityDomainColors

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
            onCueActor = { vm.onCueActorClicked(it, showError) },
            onSend = { vm.send(showError) },
            onCancelRun = vm::cancelRun,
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
            onDeleteRoom = { vm.deleteRoom(onNavigateBack) },
        )
    }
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
    onCueActor: (String) -> Unit,
    onSend: () -> Unit,
    onCancelRun: () -> Unit,
    onReadAloud: (StoryTimelineItem.Visible) -> Unit,
    onReroll: (String) -> Unit,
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
    onDeleteRoom: () -> Unit,
) {
    val palette = rememberTheaterObsidianPalette()
    val scheme = MaterialTheme.colorScheme
    val domain = MaterialTheme.infinityDomainColors
    val snapshot = state.snapshot

    var inspectorTab by remember(snapshot?.room?.sessionId) { mutableStateOf(TheaterInspectorTab.STATE) }
    var inspectorSheetOpen by remember { mutableStateOf(false) }
    var dockedInspectorOpen by remember { mutableStateOf(false) }
    var optionsSheetOpen by remember { mutableStateOf(false) }
    var portraitModeSheetOpen by remember { mutableStateOf(false) }
    var clearViewMode by remember(snapshot?.room?.sessionId) { mutableStateOf(false) }
    var manualFocusActorId by remember(snapshot?.room?.sessionId) { mutableStateOf<String?>(null) }
    var lightboxTarget by remember { mutableStateOf<Pair<SessionParticipantEntity, String?>?>(null) }
    var peekConfirmOpen by remember { mutableStateOf(false) }
    var unlockConfirmOpen by remember { mutableStateOf(false) }
    var deleteConfirmOpen by remember { mutableStateOf(false) }
    val animationsEnabled = rememberAnimationsEnabled()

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

    val listState = rememberLazyListState()
    val timelineSize = snapshot?.timeline?.size ?: 0
    val isActive = state.liveState.phase != StoryOrchestratorPhase.IDLE

    LaunchedEffect(timelineSize, state.liveState.streamingText.length) {
        val total = timelineSize + if (isActive) 1 else 0
        if (total > 0) {
            runCatching { listState.animateScrollToItem(total - 1) }
        }
    }

    var openSettingsTarget by remember { mutableStateOf(false) }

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
            effectivePortraitMode == StoryPortraitDisplayMode.INLINE_CARD && maxWidth >= 640.dp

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
        val topBarContent: @Composable (Boolean) -> Unit = { floatingOverArtwork ->
            val barBg = if (floatingOverArtwork) {
                palette.chrome.copy(alpha = if (palette.isDark) 0.56f else 0.78f)
            } else {
                palette.chrome
            }
            val iconVariant = if (floatingOverArtwork && palette.isDark) {
                InfinityIconButtonVariant.Surface
            } else {
                InfinityIconButtonVariant.Ghost
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(barBg)
                    .windowInsetsPadding(WindowInsets.statusBars)
                    .heightIn(min = 64.dp)
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                if (showBackButton) {
                    InfinityIconButton(
                        onClick = onNavigateBack,
                        variant = iconVariant,
                        size = InfinityIconButtonSize.Compact,
                        contentDescription = stringResource(R.string.common_cd_back),
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = null, modifier = Modifier.size(19.dp))
                    }
                } else if (onToggleListPane != null) {
                    val expanded = listPaneExpanded == true
                    InfinityIconButton(
                        onClick = onToggleListPane,
                        variant = iconVariant,
                        size = InfinityIconButtonSize.Compact,
                        contentDescription = stringResource(
                            if (expanded) R.string.theater_list_pane_collapse_cd
                            else R.string.theater_list_pane_expand_cd,
                        ),
                    ) {
                        Icon(
                            imageVector = if (expanded) Icons.AutoMirrored.Rounded.MenuOpen else Icons.Rounded.Menu,
                            contentDescription = null,
                            modifier = Modifier.size(19.dp),
                        )
                    }
                } else {
                    Spacer(Modifier.width(6.dp))
                }
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clickable(role = Role.Button) {
                            when {
                                state.isDirectorView -> onSwitchPerspective(StoryPerspective.PLAYER)
                                state.isSpoilerLocked -> unlockConfirmOpen = true
                                else -> peekConfirmOpen = true
                            }
                        },
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = snapshot?.session?.title ?: stringResource(R.string.theater_title),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = scheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                    ) {
                        val badgeText = when {
                            state.isDirectorView -> stringResource(R.string.theater_badge_director)
                            state.isSpoilerLocked -> stringResource(R.string.theater_badge_player_locked)
                            else -> stringResource(R.string.theater_badge_player)
                        }
                        val badgeAccent = when {
                            state.isDirectorView -> scheme.primary
                            state.isSpoilerLocked -> domain.warning
                            else -> domain.info
                        }
                        val badgeIcon = when {
                            state.isDirectorView -> Icons.Rounded.Visibility
                            state.isSpoilerLocked -> Icons.Rounded.Lock
                            else -> Icons.Rounded.VisibilityOff
                        }
                        TheaterTagBadge(text = badgeText, accent = badgeAccent, icon = badgeIcon)
                        val loreInfos = snapshot?.lorebookInfos.orEmpty()
                        if (loreInfos.isNotEmpty()) {
                            val firstTitle = loreInfos.first().title
                            val loreBadge = if (loreInfos.size > 1) "$firstTitle +${loreInfos.size - 1}" else firstTitle
                            TheaterTagBadge(
                                text = loreBadge,
                                accent = domain.success,
                                icon = Icons.AutoMirrored.Rounded.MenuBook,
                            )
                        }
                        if (!compactTopBarMode) {
                            snapshot?.room?.schedulingMode?.let { mode ->
                                Text(
                                    text = stringResource(schedulingLabelRes(mode)),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = scheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
                val modeShortLabel = stringResource(storyPortraitModeShortLabelRes(effectivePortraitMode))
                val modeIcon = storyPortraitModeIcon(effectivePortraitMode)
                if (compactTopBarMode) {
                    InfinityIconButton(
                        onClick = { portraitModeSheetOpen = true },
                        variant = InfinityIconButtonVariant.Surface,
                        size = InfinityIconButtonSize.Compact,
                        contentDescription = stringResource(R.string.theater_portrait_mode_cd, modeShortLabel),
                    ) {
                        Icon(
                            imageVector = modeIcon,
                            contentDescription = null,
                            tint = if (effectivePortraitMode == StoryPortraitDisplayMode.OFF) scheme.onSurfaceVariant else scheme.primary,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                } else {
                    InfinityButton(
                        text = modeShortLabel,
                        onClick = { portraitModeSheetOpen = true },
                        variant = if (effectivePortraitMode == StoryPortraitDisplayMode.OFF) {
                            InfinityButtonVariant.Surface
                        } else {
                            InfinityButtonVariant.AccentSurface
                        },
                        size = InfinityButtonSize.Compact,
                        icon = modeIcon,
                    )
                }
                if (wideAmbientLayout && ambientActive) {
                    InfinityIconButton(
                        onClick = { clearViewMode = !clearViewMode },
                        variant = InfinityIconButtonVariant.Surface,
                        size = InfinityIconButtonSize.Compact,
                        contentDescription = stringResource(R.string.theater_portrait_clear_view_cd),
                    ) {
                        Icon(Icons.Rounded.Visibility, contentDescription = null, modifier = Modifier.size(18.dp))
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
                    variant = iconVariant,
                    size = InfinityIconButtonSize.Compact,
                    contentDescription = stringResource(R.string.theater_room_inspector_cd),
                ) {
                    Icon(Icons.AutoMirrored.Rounded.ViewSidebar, contentDescription = null, modifier = Modifier.size(19.dp))
                }
                InfinityIconButton(
                    onClick = { optionsSheetOpen = true },
                    variant = iconVariant,
                    size = InfinityIconButtonSize.Compact,
                    contentDescription = stringResource(R.string.theater_room_more_cd),
                ) {
                    Icon(Icons.Rounded.MoreVert, contentDescription = null, modifier = Modifier.size(19.dp))
                }
            }
        }

        val timelineAndComposerContent: @Composable (Modifier, Boolean) -> Unit = { hostModifier, frostedReadable ->
            val itemsList = snapshot?.timeline.orEmpty()
            val lastVisibleIdx = remember(itemsList) {
                itemsList.indexOfLast { it is StoryTimelineItem.Visible }
            }
            Column(modifier = hostModifier) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentAlignment = Alignment.TopCenter,
                ) {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier
                            .then(if (useCenteredInlineWidth) Modifier.widthIn(max = 680.dp) else Modifier)
                            .fillMaxSize(),
                        contentPadding = PaddingValues(
                            horizontal = if (useCenteredInlineWidth) 22.dp else 12.dp,
                            vertical = 12.dp,
                        ),
                        verticalArrangement = Arrangement.spacedBy(if (effectivePortraitMode == StoryPortraitDisplayMode.INLINE_CARD) 15.dp else 12.dp),
                    ) {
                        if (itemsList.isEmpty() && !isActive) {
                            item(key = "empty-stage") {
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

                        itemsIndexed(itemsList, key = { _, item ->
                            when (item) {
                                is StoryTimelineItem.Visible -> item.messageId
                                is StoryTimelineItem.HiddenPrivateEvent -> "hidden-${item.createdAt}-${item.participantNames.joinToString()}"
                            }
                        }) { idx, item ->
                            when (item) {
                                is StoryTimelineItem.HiddenPrivateEvent -> HiddenPrivateEventRow(item = item, palette = palette)
                                is StoryTimelineItem.Visible -> {
                                    val seat = item.participantId?.let(participantsById::get)
                                    val resolvedPortrait = seat?.resolvePortrait(item.expressionMood)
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
                                        onReadAloud = { onReadAloud(item) },
                                        onReroll = { onReroll(item.messageId) },
                                        onSwitchBranch = onSwitchBranch,
                                    )
                                }
                            }
                        }

                        if (isActive) {
                            item(key = "live-streaming") {
                                LiveStreamingRow(
                                    liveState = state.liveState,
                                    participants = snapshot?.participants.orEmpty(),
                                    palette = palette,
                                )
                            }
                        }
                    }
                }

                Box(
                    modifier = Modifier.fillMaxWidth(),
                    contentAlignment = Alignment.Center,
                ) {
                    TheaterComposerDock(
                        presentActors = presentActors,
                        composerMode = state.composerMode,
                        draftText = state.draftText,
                        privateTargetIds = state.privateTargetIds,
                        cueParticipantId = state.cueParticipantId,
                        isGenerating = isActive,
                        palette = palette,
                        embeddedInWidePane = embeddedInWidePane,
                        onDraftChange = onDraftChange,
                        onModeChange = onModeChange,
                        onTogglePrivateTarget = onTogglePrivateTarget,
                        onCueActor = onCueActor,
                        onSend = onSend,
                        onCancelRun = onCancelRun,
                        modifier = if (useCenteredInlineWidth) Modifier.widthIn(max = 680.dp) else Modifier,
                    )
                }
            }
        }

        Row(modifier = Modifier.fillMaxSize()) {
            if (ambientActive && ambientActor != null && ambientAsset != null) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .background(palette.canvas),
                ) {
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

                    androidx.compose.animation.AnimatedVisibility(
                        visible = !clearViewMode,
                        enter = if (animationsEnabled) fadeIn() else EnterTransition.None,
                        exit = if (animationsEnabled) fadeOut() else ExitTransition.None,
                        modifier = Modifier.fillMaxSize(),
                    ) {
                        Box(modifier = Modifier.fillMaxSize()) {
                            if (wideAmbientLayout) {
                                timelineAndComposerContent(
                                    Modifier
                                        .align(Alignment.TopStart)
                                        .fillMaxWidth(0.57f)
                                        .fillMaxHeight()
                                        .imePadding()
                                        .windowInsetsPadding(WindowInsets.statusBars)
                                        .padding(top = 64.dp),
                                    true,
                                )
                            } else {
                                timelineAndComposerContent(
                                    Modifier
                                        .fillMaxSize()
                                        .imePadding()
                                        .padding(top = 426.dp),
                                    false,
                                )
                            }
                            Box(modifier = Modifier.align(Alignment.TopCenter)) {
                                topBarContent(true)
                            }
                        }
                    }

                    androidx.compose.animation.AnimatedVisibility(
                        visible = clearViewMode,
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
            } else {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .imePadding(),
                ) {
                    topBarContent(false)
                    HorizontalDivider(color = palette.hairline)
                    timelineAndComposerContent(
                        Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        false,
                    )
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
                modifier = Modifier.fillMaxSize(),
            )
        }
    }

    // Portrait Display Mode Picker Sheet
    TheaterPortraitModePickerSheet(
        show = portraitModeSheetOpen,
        title = stringResource(R.string.theater_portrait_mode_title),
        selectedMode = roomPortraitModeOverride,
        followDefaultMode = state.theaterDefaultModels.portraitDisplayMode,
        onSelect = onUpdateRoomPortraitMode,
        onDismiss = { portraitModeSheetOpen = false },
    )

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

    // Room Options Sheet (compact 460dp grouped menu)
    TheaterCompactOptionSheet(
        show = optionsSheetOpen,
        onDismiss = { optionsSheetOpen = false },
        title = snapshot?.session?.title ?: stringResource(R.string.theater_room_more_cd),
        centeredMaxWidth = 460.dp,
    ) {
        BettboxListGroup {
            if (state.isDirectorView) {
                TheaterPickerOptionRow(
                    label = stringResource(R.string.theater_menu_switch_player),
                    leadingIcon = Icons.Rounded.VisibilityOff,
                    onClick = {
                        optionsSheetOpen = false
                        onSwitchPerspective(StoryPerspective.PLAYER)
                    },
                )
            } else if (state.isSpoilerLocked) {
                TheaterPickerOptionRow(
                    label = stringResource(R.string.theater_menu_conclude_unlock),
                    leadingIcon = Icons.Rounded.LockOpen,
                    selected = true,
                    onClick = {
                        optionsSheetOpen = false
                        unlockConfirmOpen = true
                    },
                )
            } else {
                TheaterPickerOptionRow(
                    label = stringResource(R.string.theater_menu_switch_director),
                    leadingIcon = Icons.Rounded.Visibility,
                    onClick = {
                        optionsSheetOpen = false
                        peekConfirmOpen = true
                    },
                )
            }
            InfinityGroupDivider()
            TheaterPickerOptionRow(
                label = stringResource(R.string.theater_menu_room_settings),
                leadingIcon = Icons.Rounded.Tune,
                onClick = {
                    optionsSheetOpen = false
                    openSettingsTarget = true
                },
            )
            InfinityGroupDivider()
            TheaterPickerOptionRow(
                label = stringResource(R.string.theater_menu_delete_room),
                leadingIcon = Icons.Rounded.Delete,
                destructive = true,
                onClick = {
                    optionsSheetOpen = false
                    deleteConfirmOpen = true
                },
            )
        }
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
    onReadAloud: () -> Unit,
    onReroll: () -> Unit,
    onSwitchBranch: (String) -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val domain = MaterialTheme.infinityDomainColors

    when (item.authorKind) {
        "NARRATOR" -> {
            Surface(
                modifier = Modifier.fillMaxWidth(),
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
                            .padding(top = 2.dp)
                            .size(15.dp),
                    )
                    Text(
                        text = item.content,
                        style = MaterialTheme.typography.bodySmall,
                        color = scheme.onSurfaceVariant,
                    )
                }
            }
        }

        "PLAYER" -> {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                Surface(
                    shape = RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp, bottomStart = 16.dp, bottomEnd = 4.dp),
                    color = palette.selectedBubble,
                    border = BorderStroke(0.85.dp, scheme.primary.copy(alpha = 0.50f)),
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        val privateNames = item.privateAudienceNames?.filterNot { it == item.authorName }
                        if (!privateNames.isNullOrEmpty()) {
                            TheaterTagBadge(
                                text = stringResource(R.string.theater_badge_private_to, privateNames.joinToString("、")),
                                accent = scheme.primary,
                                icon = Icons.Rounded.Lock,
                            )
                        }
                        Text(
                            text = item.content,
                            style = MaterialTheme.typography.bodyMedium,
                            color = scheme.onSurface,
                        )
                    }
                }
            }
        }

        else -> {
            val isGm = item.authorKind == "GM"
            val accent = theaterActorAccent(item.participantId ?: item.authorName, item.avatarColor, isGm)
            val isPrivate = !item.privateAudienceNames.isNullOrEmpty()
            val isBackstage = isPrivate && isDirectorView
            val useInlineCard = portraitMode == StoryPortraitDisplayMode.INLINE_CARD && portraitAsset != null
            val moodBadge = item.expressionMood?.takeIf { it != StoryMood.NEUTRAL.key }?.let {
                stringResource(storyMoodLabelRes(it))
            }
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
                            avatarPath = item.avatarPath,
                            avatarColor = item.avatarColor,
                            seed = item.participantId ?: item.authorName,
                            isGm = isGm,
                            size = 30.dp,
                            highlighted = readAloudPhase != ReadAloudPhase.IDLE,
                            modifier = if (onOpenPortrait != null) {
                                Modifier.clickable(role = Role.Button, onClick = onOpenPortrait)
                            } else {
                                Modifier
                            },
                        )
                    }
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                        ) {
                            Text(
                                text = item.authorName,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = accent,
                            )
                            if (moodBadge != null) {
                                TheaterTagBadge(text = moodBadge, accent = scheme.primary)
                            }
                            if (isGm) {
                                TheaterTagBadge(text = stringResource(R.string.theater_badge_gm), accent = accent)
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

                        if (item.hiddenDiceCount > 0) {
                            TheaterHiddenDiceStrip(count = item.hiddenDiceCount, palette = palette)
                        }
                        item.diceRolls.forEach { roll ->
                            TheaterDiceRollCard(roll = roll, palette = palette)
                        }

                        MarkdownText(
                            markdown = item.content,
                            fontSize = 15,
                            compactSpacing = true,
                        )

                        Row(
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            InfinityIconButton(
                                onClick = onReadAloud,
                                variant = if (readAloudPhase != ReadAloudPhase.IDLE) {
                                    InfinityIconButtonVariant.Surface
                                } else {
                                    InfinityIconButtonVariant.Ghost
                                },
                                size = InfinityIconButtonSize.Compact,
                                contentDescription = stringResource(R.string.theater_read_aloud_cd),
                            ) {
                                Icon(
                                    imageVector = if (readAloudPhase == ReadAloudPhase.PLAYING) Icons.Rounded.Stop else Icons.AutoMirrored.Rounded.VolumeUp,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                            if (item.canReroll) {
                                InfinityIconButton(
                                    onClick = onReroll,
                                    enabled = !busy,
                                    variant = InfinityIconButtonVariant.Ghost,
                                    size = InfinityIconButtonSize.Compact,
                                    contentDescription = stringResource(R.string.theater_reroll_cd),
                                ) {
                                    Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                }
                            }
                            if (item.siblingMessageIds.isNotEmpty()) {
                                val nextSibling = item.siblingMessageIds.first()
                                InfinityButton(
                                    text = stringResource(R.string.theater_branch_label, 1, item.siblingMessageIds.size + 1),
                                    onClick = { onSwitchBranch(nextSibling) },
                                    variant = InfinityButtonVariant.Subtle,
                                    size = InfinityButtonSize.Compact,
                                    enabled = !busy,
                                )
                            }
                            item.speechOverride?.voiceId?.takeIf(String::isNotBlank)?.let { voice ->
                                Text(
                                    text = voice,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = scheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            }

            if (isBackstage) {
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
) {
    val scheme = MaterialTheme.colorScheme
    val seat = participants.firstOrNull { it.id == liveState.activeSpeakerParticipantId }
    val name = liveState.activeSpeakerName ?: seat?.displayName
    val statusText = when (liveState.phase) {
        StoryOrchestratorPhase.EXECUTING_TOOLS ->
            stringResource(R.string.theater_status_tools, name ?: "GM")
        StoryOrchestratorPhase.STREAMING ->
            if (name != null) stringResource(R.string.theater_status_streaming, name)
            else stringResource(R.string.theater_status_planning)
        else -> stringResource(R.string.theater_status_planning)
    }

    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Top) {
        if (seat != null) {
            TheaterActorAvatar(
                name = seat.displayName,
                avatarPath = seat.avatarPath,
                seed = seat.id,
                isGm = seat.kind == "GM",
                size = 30.dp,
                highlighted = true,
            )
        }
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                GenerationDots()
                Text(
                    text = statusText,
                    style = MaterialTheme.typography.labelMedium,
                    color = scheme.primary,
                )
            }
            if (liveState.streamingText.isNotBlank()) {
                MarkdownText(
                    markdown = liveState.streamingText,
                    isStreaming = true,
                    fontSize = 15,
                    compactSpacing = true,
                )
            }
        }
    }
}

@Composable
private fun TheaterComposerDock(
    presentActors: List<SessionParticipantEntity>,
    composerMode: TheaterComposerMode,
    draftText: String,
    privateTargetIds: Set<String>,
    cueParticipantId: String?,
    isGenerating: Boolean,
    palette: TheaterObsidianPalette,
    embeddedInWidePane: Boolean,
    onDraftChange: (String) -> Unit,
    onModeChange: (TheaterComposerMode) -> Unit,
    onTogglePrivateTarget: (String) -> Unit,
    onCueActor: (String) -> Unit,
    onSend: () -> Unit,
    onCancelRun: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val privateNames = presentActors.filter { it.id in privateTargetIds }.map { it.displayName }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        if (presentActors.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.theater_cue_prefix),
                    style = MaterialTheme.typography.labelSmall,
                    color = scheme.onSurfaceVariant,
                )
                presentActors.forEach { seat ->
                    val isGm = seat.kind == "GM"
                    val accent = theaterActorAccent(seat.id, isGm = isGm)
                    val selected = if (composerMode == TheaterComposerMode.PRIVATE) {
                        seat.id in privateTargetIds
                    } else {
                        seat.id == cueParticipantId
                    }
                    Row(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(if (selected) accent.copy(alpha = 0.22f) else palette.chip)
                            .border(
                                0.75.dp,
                                if (selected) accent.copy(alpha = 0.70f) else palette.hairline,
                                CircleShape,
                            )
                            .clickable(enabled = !isGenerating, role = Role.Button) {
                                onCueActor(seat.id)
                            }
                            .padding(start = 3.dp, end = 8.dp, top = 3.dp, bottom = 3.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        TheaterActorAvatar(
                            name = seat.displayName,
                            avatarPath = seat.avatarPath,
                            seed = seat.id,
                            isGm = isGm,
                            size = 20.dp,
                        )
                        Text(
                            text = if (isGm) stringResource(R.string.theater_badge_gm) else seat.displayName.substringAfter('·'),
                            style = MaterialTheme.typography.labelSmall,
                            color = scheme.onSurface,
                            maxLines = 1,
                        )
                    }
                }
            }
        }

        AnimatedVisibility(
            visible = composerMode == TheaterComposerMode.PRIVATE && presentActors.isNotEmpty(),
            enter = InfinityMotion.expandIn,
            exit = InfinityMotion.shrinkOut,
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                presentActors.forEach { seat ->
                    val checked = seat.id in privateTargetIds
                    InfinityFilterChip(
                        selected = checked,
                        onClick = { onTogglePrivateTarget(seat.id) },
                        leadingIcon = if (checked) {
                            { Icon(Icons.Rounded.Lock, contentDescription = null, modifier = Modifier.size(13.dp)) }
                        } else null,
                        label = { Text(seat.displayName, maxLines = 1) },
                    )
                }
            }
        }

        val placeholder = when (composerMode) {
            TheaterComposerMode.PUBLIC -> stringResource(R.string.theater_composer_hint_public)
            TheaterComposerMode.NARRATOR -> stringResource(R.string.theater_composer_hint_narrator)
            TheaterComposerMode.PRIVATE -> if (privateNames.isNotEmpty()) {
                stringResource(R.string.theater_composer_hint_private, privateNames.joinToString("、"))
            } else {
                stringResource(R.string.theater_composer_hint_private_pick)
            }
        }

        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .then(
                    if (palette.isDark) Modifier.obsidianTopGlint(color = palette.topGlint, cornerRadius = 22.dp)
                    else Modifier,
                ),
            shape = RoundedCornerShape(22.dp),
            color = palette.chrome,
            border = BorderStroke(1.dp, palette.hairline),
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp),
                ) {
                    if (draftText.isEmpty()) {
                        Text(
                            text = placeholder,
                            style = MaterialTheme.typography.bodyMedium,
                            color = scheme.onSurfaceVariant,
                        )
                    }
                    BasicTextField(
                        value = draftText,
                        onValueChange = onDraftChange,
                        textStyle = MaterialTheme.typography.bodyMedium.forInput().copy(color = scheme.onSurface),
                        cursorBrush = SolidColor(scheme.primary),
                        maxLines = 5,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    InfinityFilterChip(
                        selected = composerMode == TheaterComposerMode.PUBLIC,
                        onClick = { onModeChange(TheaterComposerMode.PUBLIC) },
                        label = { Text(stringResource(R.string.theater_composer_mode_public)) },
                    )
                    InfinityFilterChip(
                        selected = composerMode == TheaterComposerMode.PRIVATE,
                        onClick = { onModeChange(TheaterComposerMode.PRIVATE) },
                        leadingIcon = { Icon(Icons.Rounded.Lock, contentDescription = null, modifier = Modifier.size(13.dp)) },
                        label = {
                            Text(
                                text = if (composerMode == TheaterComposerMode.PRIVATE && privateNames.size == 1) {
                                    stringResource(R.string.theater_composer_mode_private_target, privateNames.single().substringAfter('·'))
                                } else {
                                    stringResource(R.string.theater_composer_mode_private)
                                },
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        },
                    )
                    InfinityFilterChip(
                        selected = composerMode == TheaterComposerMode.NARRATOR,
                        onClick = { onModeChange(TheaterComposerMode.NARRATOR) },
                        label = { Text(stringResource(R.string.theater_composer_mode_narrator)) },
                    )
                    Spacer(Modifier.weight(1f))
                    if (isGenerating) {
                        InfinityIconButton(
                            onClick = onCancelRun,
                            variant = InfinityIconButtonVariant.Primary,
                            size = InfinityIconButtonSize.Compact,
                            contentDescription = stringResource(R.string.theater_composer_stop_cd),
                        ) {
                            Icon(Icons.Rounded.Stop, contentDescription = null, modifier = Modifier.size(16.dp))
                        }
                    } else {
                        InfinityIconButton(
                            onClick = onSend,
                            enabled = draftText.isNotBlank(),
                            variant = InfinityIconButtonVariant.Primary,
                            size = InfinityIconButtonSize.Compact,
                            contentDescription = stringResource(R.string.theater_composer_send_cd),
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = null, modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }
        }
    }
}
