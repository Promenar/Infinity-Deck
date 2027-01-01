package com.promenar.infinity.ui.story

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.promenar.infinity.platform.LegacyApplication
import com.promenar.infinity.data.local.db.entity.AgentEntity
import com.promenar.infinity.data.state.StateField
import com.promenar.infinity.data.story.access.StoryReader
import com.promenar.infinity.data.story.access.allowsDirector
import com.promenar.infinity.data.story.catalog.StoryActorKind
import com.promenar.infinity.data.story.catalog.StoryCatalogRepository
import com.promenar.infinity.data.story.catalog.StoryContextBudgetPreset
import com.promenar.infinity.data.story.catalog.StoryDefaultModels
import com.promenar.infinity.data.story.catalog.StoryExternalKnowledgeConfig
import com.promenar.infinity.data.story.catalog.StoryIntentPov
import com.promenar.infinity.data.story.catalog.StoryMood
import com.promenar.infinity.data.story.catalog.StoryNarrativeStyle
import com.promenar.infinity.data.story.catalog.StoryParticipantDraft
import com.promenar.infinity.data.story.catalog.StoryParticipantPatch
import com.promenar.infinity.data.story.catalog.StoryCastProposalPayload
import com.promenar.infinity.data.story.catalog.StoryOpaquePortraitScenePolicy
import com.promenar.infinity.data.story.catalog.StoryPerspective
import com.promenar.infinity.data.story.catalog.StoryPlayerInputMode
import com.promenar.infinity.data.story.catalog.StoryPortraitAsset
import com.promenar.infinity.data.story.catalog.StoryPortraitDisplayMode
import com.promenar.infinity.data.story.catalog.StoryRoomManager
import com.promenar.infinity.data.story.catalog.StoryRoomScenario
import com.promenar.infinity.data.story.catalog.StoryRoomStudioConfig
import com.promenar.infinity.data.story.catalog.StorySceneBackdropMode
import com.promenar.infinity.data.story.catalog.StorySceneScrimLevel
import com.promenar.infinity.data.story.catalog.StoryScheduling
import com.promenar.infinity.data.story.catalog.StoryStageMediaPayload
import com.promenar.infinity.data.story.catalog.isActiveOnBranch
import com.promenar.infinity.data.story.catalog.isDirectorParticipation
import com.promenar.infinity.data.story.catalog.playerSnapshot
import com.promenar.infinity.data.story.catalog.profile
import com.promenar.infinity.data.story.studio.TheaterChapterCompileRequest
import com.promenar.infinity.data.story.studio.TheaterChapterCompileResult
import com.promenar.infinity.data.story.external.StoryExternalChapterItem
import com.promenar.infinity.data.story.external.StoryExternalCollectionCandidate
import com.promenar.infinity.data.story.external.StoryExternalFileCandidate
import com.promenar.infinity.data.story.external.StoryExternalKnowledgeService
import com.promenar.infinity.data.story.orchestration.MAX_SYNC_SEGMENTS
import com.promenar.infinity.data.story.orchestration.StoryChapterBookmarkItem
import com.promenar.infinity.data.story.orchestration.StoryQuickChoice
import com.promenar.infinity.data.story.orchestration.StorySyncActionChannel
import com.promenar.infinity.data.story.orchestration.StorySyncActionInput
import com.promenar.infinity.data.story.orchestration.StoryOrchestratorLiveState
import com.promenar.infinity.data.story.orchestration.StoryRoomBackgroundStatus
import com.promenar.infinity.data.story.orchestration.StoryRoomOrchestrator
import com.promenar.infinity.data.story.storage.StoryRunEntity
import com.promenar.infinity.data.story.orchestration.StoryLiveStage
import com.promenar.infinity.data.story.orchestration.StoryRoomSnapshot
import com.promenar.infinity.data.story.orchestration.StoryRoomSnapshotService
import com.promenar.infinity.data.story.orchestration.StoryTimelineItem
import com.promenar.infinity.data.story.relation.StoryRelationUpdate
import com.promenar.infinity.data.story.state.StoryStateFieldVisibility
import com.promenar.infinity.data.story.state.StoryStateRule
import com.promenar.infinity.data.story.state.StoryStateTarget
import com.promenar.infinity.data.story.storage.CharacterCardEntity
import com.promenar.infinity.data.story.storage.LorebookEntity
import com.promenar.infinity.data.story.storage.PlayerPersonaEntity
import com.promenar.infinity.data.story.storage.StoryArtifactDao
import com.promenar.infinity.data.story.storage.StoryRoomDao
import com.promenar.infinity.data.story.storage.StoryRoomEntity
import com.promenar.infinity.data.story.storage.StorySceneAssetEntity
import com.promenar.infinity.data.story.storage.SessionSceneAssetEntity
import com.promenar.infinity.domain.chat.DEFAULT_HISTORY_WINDOW_SIZE
import com.promenar.infinity.domain.chat.HISTORY_WINDOW_PAGE_STEP
import com.promenar.infinity.domain.chat.HistoryWindowState
import com.promenar.infinity.utils.InfinityLogger
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

internal enum class TheaterComposerMode { PUBLIC, PRIVATE, NARRATOR, DIRECTOR_CUE }
internal enum class TheaterInspectorTab { STATE, CAST, STUDIO, GRAPH, SETTINGS }

internal data class TheaterRoomUiState(
    val loading: Boolean = true,
    val viewer: StoryReader = StoryReader.Player,
    val snapshot: StoryRoomSnapshot? = null,
    val liveState: StoryOrchestratorLiveState = StoryOrchestratorLiveState(),
    val backgroundStatus: StoryRoomBackgroundStatus = StoryRoomBackgroundStatus(),
    val composerMode: TheaterComposerMode = TheaterComposerMode.PUBLIC,
    val narratorAutoRelay: Boolean = false,
    val inputMode: StoryPlayerInputMode = StoryPlayerInputMode.INTENT,
    val draftText: String = "",
    val privateTargetIds: Set<String> = emptySet(),
    val cueParticipantId: String? = null,
    val settleWorldEffects: Boolean = false,
    val queuedSyncActions: List<TheaterQueuedSyncAction> = emptyList(),
    val libraryCharacters: List<CharacterCardEntity> = emptyList(),
    val libraryScenes: List<StorySceneAssetEntity> = emptyList(),
    val libraryPersonas: List<PlayerPersonaEntity> = emptyList(),
    val libraryLorebooks: List<LorebookEntity> = emptyList(),
    val theaterDefaultModels: StoryDefaultModels = StoryDefaultModels(),
    val dailyAgents: List<AgentEntity> = emptyList(),
    val historyWindow: HistoryWindowState = HistoryWindowState(),
) {
    val isCompressing: Boolean get() = liveState.stage == StoryLiveStage.COMPACTION
    val isDirectorParticipation: Boolean get() = snapshot?.isDirectorParticipation == true
    val isDirectorView: Boolean get() = isDirectorParticipation || viewer == StoryReader.Director
    val isSpoilerLocked: Boolean get() = !isDirectorParticipation && snapshot?.room?.let { it.spoilerLocked && !it.allowsDirector() } == true
}

@OptIn(ExperimentalCoroutinesApi::class)
internal class TheaterRoomViewModel(
    val sessionId: String,
    private val catalog: StoryCatalogRepository,
    private val roomManager: StoryRoomManager,
    private val snapshotService: StoryRoomSnapshotService,
    private val orchestrator: StoryRoomOrchestrator,
    private val roomDao: StoryRoomDao,
    private val artifactDao: StoryArtifactDao,
    private val loadAgents: suspend () -> List<AgentEntity>,
    private val defaultModelsFlow: StateFlow<StoryDefaultModels> = MutableStateFlow(StoryDefaultModels()),
    private val backgroundStatusFlow: StateFlow<Map<String, StoryRoomBackgroundStatus>> = MutableStateFlow(emptyMap()),
    private val onRetryBackgroundTasks: (String) -> Unit = {},
    private val onEnsureLoreIndexed: (String, Boolean) -> Unit = { _, _ -> },
    private val externalKnowledgeService: StoryExternalKnowledgeService? = null,
    private val draftStore: TheaterComposerDraftStore = TheaterComposerDraftStore(),
    private val persistScope: CoroutineScope? = null,
    private val loadPersistedDraft: suspend () -> String? = { roomDao.getSession(sessionId)?.draft },
    private val savePersistedDraft: suspend (String?) -> Unit = { raw -> roomDao.updateSessionDraft(sessionId, raw) },
    private val studioActions: TheaterStudioActions = TheaterStudioActions(),
) : ViewModel() {

    private val cachedDraft = draftStore.get(sessionId)
    private val composerMode = MutableStateFlow(cachedDraft?.parsedMode() ?: TheaterComposerMode.PUBLIC)
    private val draftText = MutableStateFlow(cachedDraft?.draftText.orEmpty())
    private val privateTargetIds = MutableStateFlow(cachedDraft?.privateTargetIds?.toSet().orEmpty())
    private val cueParticipantId = MutableStateFlow<String?>(null)
    private val settleWorldEffects = MutableStateFlow(cachedDraft?.settleWorldEffects == true)
    private val queuedSyncActions = MutableStateFlow(cachedDraft?.parsedQueuedActions().orEmpty())
    private val localInputModeOverride = MutableStateFlow<StoryPlayerInputMode?>(null)
    private val narratorAutoRelayOverride = MutableStateFlow<Boolean?>(null)
    private var composerMutatedLocally = false
    internal var roomDeleted = false
        private set
    private var deletingRoom = false
    private var draftPersistJob: Job? = null
    private val dailyAgents = MutableStateFlow<List<AgentEntity>>(emptyList())
    private val timelineWindowLimit = MutableStateFlow(DEFAULT_HISTORY_WINDOW_SIZE)

    private val viewerFlow = roomDao.observeRoom(sessionId)
        .map { room -> effectiveViewer(room) }
        .distinctUntilChanged()

    private val snapshotFlow = viewerFlow.flatMapLatest { viewer ->
        if (viewer == null) flowOf(RoomProjectionBundle(StoryReader.Player, null, StoryOrchestratorLiveState(), timelineWindowLimit.value))
        else combine(
            snapshotService.observeRoomSnapshotWindow(sessionId, viewer, timelineWindowLimit, progressive = true),
            snapshotService.observeLiveState(sessionId, viewer),
        ) { window, live -> RoomProjectionBundle(viewer, window.snapshot, live, window.limit) }
    }

    private val composerStateFlow = combine(
        combine(composerMode, draftText, privateTargetIds, cueParticipantId, settleWorldEffects) {
            mode, draft, targets, cue, settle -> ComposerInputs(mode, draft, targets, cue, settle)
        },
        queuedSyncActions,
        localInputModeOverride,
        narratorAutoRelayOverride,
    ) { inputs, queued, modeOverride, autoRelayOverride ->
        inputs.copy(
            queuedSyncActions = queued,
            inputModeOverride = modeOverride,
            narratorAutoRelayOverride = autoRelayOverride,
        )
    }

    private val libraryFlow = combine(
        catalog.observeCharacters().onStart { emit(emptyList()) },
        catalog.observePersonas().onStart { emit(emptyList()) },
        catalog.observeLorebooks().onStart { emit(emptyList()) },
        defaultModelsFlow,
        dailyAgents,
    ) { chars, personas, lorebooks, defaultModels, agents ->
        LibraryInputs(chars, emptyList(), personas, lorebooks, defaultModels, agents)
    }.combine(catalog.observeScenes().onStart { emit(emptyList()) }) { lib, scenes ->
        lib.copy(scenes = scenes)
    }

    private val roomBackgroundFlow = backgroundStatusFlow
        .map { it[sessionId] ?: StoryRoomBackgroundStatus() }
        .distinctUntilChanged()

    val uiState: StateFlow<TheaterRoomUiState> = combine(
        snapshotFlow,
        composerStateFlow,
        libraryFlow,
        roomBackgroundFlow,
        timelineWindowLimit,
    ) { projection, composer, library, bgStatus, requestedLimit ->
        val snapshot = projection.snapshot
        val isDirectorMode = snapshot?.isDirectorParticipation == true
        val effectiveMode = when {
            isDirectorMode && composer.mode != TheaterComposerMode.DIRECTOR_CUE && composer.mode != TheaterComposerMode.NARRATOR ->
                TheaterComposerMode.DIRECTOR_CUE
            !isDirectorMode && composer.mode == TheaterComposerMode.DIRECTOR_CUE ->
                TheaterComposerMode.PUBLIC
            else -> composer.mode
        }
        val effectiveAutoRelay = composer.narratorAutoRelayOverride ?: isDirectorMode
        val presentSeats = snapshot?.participants.orEmpty()
            .filter { it.presence == "PRESENT" && it.isActiveOnBranch() }
        val validIds = presentSeats.mapTo(hashSetOf()) { it.id }
        val hasPresentHost = presentSeats.any { it.kind == "GM" }
        val filteredTargets = if (isDirectorMode) {
            linkedSetOf()
        } else {
            composer.targets.filterTo(linkedSetOf()) { it in validIds }.ifEmpty {
                if (effectiveMode == TheaterComposerMode.PRIVATE) {
                    val fallback = presentSeats.firstOrNull { it.kind == "CHARACTER" } ?: presentSeats.firstOrNull()
                    if (fallback != null) linkedSetOf(fallback.id) else linkedSetOf()
                } else {
                    linkedSetOf()
                }
            }
        }
        val filteredCue = composer.cue?.takeIf { id -> presentSeats.any { it.id == id && it.kind == "CHARACTER" } }
        val filteredQueued = if (isDirectorMode) {
            emptyList()
        } else {
            composer.queuedSyncActions.map { action ->
                if (action.channel == StorySyncActionChannel.PRIVATE) {
                    action.copy(
                        privateTargetIds = action.privateTargetIds.filter { it in validIds },
                        settleWorldEffects = action.settleWorldEffects && hasPresentHost,
                    )
                } else {
                    action
                }
            }
        }
        TheaterRoomUiState(
            loading = projection.limit == null,
            viewer = projection.viewer,
            snapshot = snapshot,
            liveState = projection.live,
            backgroundStatus = bgStatus,
            composerMode = effectiveMode,
            narratorAutoRelay = effectiveAutoRelay,
            inputMode = composer.inputModeOverride
                ?: snapshot?.roomConfig?.defaultInputMode
                ?: StoryPlayerInputMode.INTENT,
            draftText = composer.draft,
            privateTargetIds = filteredTargets,
            cueParticipantId = filteredCue,
            settleWorldEffects = !isDirectorMode &&
                composer.settleWorldEffects &&
                effectiveMode == TheaterComposerMode.PRIVATE &&
                hasPresentHost,
            queuedSyncActions = filteredQueued,
            libraryCharacters = library.characters,
            libraryScenes = library.scenes,
            libraryPersonas = library.personas,
            libraryLorebooks = library.lorebooks,
            theaterDefaultModels = library.defaultModels,
            dailyAgents = library.agents,
            historyWindow = HistoryWindowState(
                loadedCount = snapshot?.timeline?.size ?: 0,
                totalCount = snapshot?.totalTimelineCount ?: 0,
                hasOlder = snapshot?.hasOlderTimeline == true,
                loadingOlder = snapshot != null && projection.limit != requestedLimit,
            ),
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(replayExpirationMillis = 0), TheaterRoomUiState())

    init {
        viewModelScope.launch {
            dailyAgents.value = withContext(Dispatchers.IO) { runCatching { loadAgents() }.getOrDefault(emptyList()) }
        }
        if (cachedDraft == null) {
            viewModelScope.launch {
                val restored = withContext(Dispatchers.IO) {
                    runCatching { TheaterComposerDraftStore.decode(loadPersistedDraft()) }.getOrNull()
                }
                if (restored != null && !composerMutatedLocally && !roomDeleted) {
                    composerMode.value = restored.parsedMode()
                    draftText.value = restored.draftText
                    privateTargetIds.value = restored.privateTargetIds.toSet()
                    settleWorldEffects.value = restored.settleWorldEffects
                    queuedSyncActions.value = restored.parsedQueuedActions()
                    draftStore.put(sessionId, restored)
                }
            }
        }
    }

    override fun onCleared() {
        draftPersistJob?.cancel()
        if (!roomDeleted && composerMutatedLocally) {
            val encoded = TheaterComposerDraftStore.encode(currentDraftSnapshot())
            persistScope?.launch(Dispatchers.IO) {
                runCatching { savePersistedDraft(encoded) }
            }
        }
    }

    private fun currentDraftSnapshot(): TheaterComposerDraftSnapshot = TheaterComposerDraftSnapshot.fromInputs(
        draftText = draftText.value,
        composerMode = composerMode.value,
        privateTargetIds = privateTargetIds.value,
        settleWorldEffects = settleWorldEffects.value,
        queuedSyncActions = queuedSyncActions.value,
    )

    private var composerDraftRevision = 0L

    private fun syncComposerDraft(immediate: Boolean = false) {
        if (roomDeleted) return
        composerMutatedLocally = true
        composerDraftRevision++
        val snapshot = currentDraftSnapshot()
        draftStore.put(sessionId, snapshot)
        val encoded = TheaterComposerDraftStore.encode(snapshot)
        draftPersistJob?.cancel()
        draftPersistJob = viewModelScope.launch(Dispatchers.IO) {
            if (!immediate) delay(DRAFT_PERSIST_DEBOUNCE_MS)
            runCatching { savePersistedDraft(encoded) }
        }
    }

    fun loadOlderHistory() {
        val snapshot = uiState.value.snapshot ?: return
        if (!snapshot.hasOlderTimeline) return
        // 仍有较早消息时，当前条数等于已应用的窗口大小。只接受基于该窗口的第一次扩窗。
        val displayedLimit = snapshot.timeline.size
        val nextLimit = (displayedLimit.toLong() + HISTORY_WINDOW_PAGE_STEP).coerceAtMost(Int.MAX_VALUE.toLong()).toInt()
        timelineWindowLimit.compareAndSet(displayedLimit, nextLimit)
    }

    fun acknowledgePendingCommit(observedMessageIds: Set<String>) {
        if (observedMessageIds.isNotEmpty()) {
            orchestrator.clearPendingCommit(sessionId, observedMessageIds)
        }
    }

    fun ensureMessageVisible(messageId: String) {
        val snapshot = uiState.value.snapshot ?: return
        if (!snapshot.hasOlderTimeline || snapshot.timeline.any { (it as? StoryTimelineItem.Visible)?.messageId == messageId }) return
        // 用完整活跃链定位旧消息，并发追加仍由快照按当时的授权和分支投影。
        timelineWindowLimit.value = Int.MAX_VALUE
    }

    fun setDraftText(text: String) {
        draftText.value = text
        syncComposerDraft(immediate = text.isEmpty())
    }

    fun setInputMode(mode: StoryPlayerInputMode, onError: (String) -> Unit = {}) {
        localInputModeOverride.value = mode
        updateRoomConfig(defaultInputMode = mode, onError = onError)
    }

    fun toggleInputMode(onError: (String) -> Unit = {}) {
        val next = if (uiState.value.inputMode == StoryPlayerInputMode.INTENT) {
            StoryPlayerInputMode.PROSE
        } else {
            StoryPlayerInputMode.INTENT
        }
        setInputMode(next, onError)
    }

    fun setComposerMode(mode: TheaterComposerMode) {
        val isDirector = uiState.value.isDirectorParticipation
        if (isDirector && mode != TheaterComposerMode.DIRECTOR_CUE && mode != TheaterComposerMode.NARRATOR) return
        if (!isDirector && mode == TheaterComposerMode.DIRECTOR_CUE) return
        composerMode.value = mode
        if (mode != TheaterComposerMode.PRIVATE) {
            settleWorldEffects.value = false
        } else if (privateTargetIds.value.isEmpty()) {
            val present = uiState.value.snapshot?.participants.orEmpty()
                .filter { it.presence == "PRESENT" && it.isActiveOnBranch() }
            val firstPresent = present.firstOrNull { it.kind == "CHARACTER" } ?: present.firstOrNull()
            firstPresent?.let { privateTargetIds.value = setOf(it.id) }
        }
        syncComposerDraft(immediate = true)
    }

    fun setNarratorAutoRelay(enabled: Boolean) {
        narratorAutoRelayOverride.value = enabled
    }

    fun toggleNarratorAutoRelay() {
        narratorAutoRelayOverride.value = !uiState.value.narratorAutoRelay
    }

    fun setSettleWorldEffects(enabled: Boolean) {
        settleWorldEffects.value = enabled
        syncComposerDraft(immediate = true)
    }

    fun toggleSettleWorldEffects() {
        settleWorldEffects.value = !settleWorldEffects.value
        syncComposerDraft(immediate = true)
    }

    fun togglePrivateTarget(participantId: String) {
        val current = privateTargetIds.value.toMutableSet()
        if (!current.add(participantId) && current.size > 1) {
            current.remove(participantId)
        }
        privateTargetIds.value = current
        syncComposerDraft(immediate = true)
    }

    fun onCueActorClicked(
        participantId: String,
        onError: (String) -> Unit,
        blockedQueueMessage: String? = null,
    ) {
        val state = uiState.value
        if (state.composerMode == TheaterComposerMode.PRIVATE) {
            togglePrivateTarget(participantId)
            return
        }
        if (state.draftText.isBlank()) {
            if (state.queuedSyncActions.isNotEmpty()) {
                onError(blockedQueueMessage ?: "当前有待同步动作，请先发送或清空队列")
                return
            }
            triggerActor(participantId, onError)
        } else {
            cueParticipantId.value = if (cueParticipantId.value == participantId) null else participantId
        }
    }

    fun enqueueDraftToSyncQueue(
        limitMessage: String,
        onError: (String) -> Unit,
    ) {
        val state = uiState.value
        val mode = state.composerMode
        val content = if (mode == TheaterComposerMode.NARRATOR) state.draftText else state.draftText.trim()
        if (content.isBlank()) return
        if (state.queuedSyncActions.size >= MAX_SYNC_SEGMENTS) {
            onError(limitMessage)
            return
        }
        val targets = state.privateTargetIds.toList()
        if (mode == TheaterComposerMode.PRIVATE && targets.isEmpty()) {
            onError("请先选择至少一位私聊对象")
            return
        }
        val item = TheaterQueuedSyncAction(
            channel = mode.toSyncChannel(),
            content = content,
            privateTargetIds = if (mode == TheaterComposerMode.PRIVATE) targets else emptyList(),
            settleWorldEffects = mode == TheaterComposerMode.PRIVATE && state.settleWorldEffects,
            expandIntent = state.inputMode == StoryPlayerInputMode.INTENT && mode != TheaterComposerMode.NARRATOR,
        )
        queuedSyncActions.value = state.queuedSyncActions + item
        draftText.value = ""
        cueParticipantId.value = null
        syncComposerDraft(immediate = true)
    }

    fun popSyncActionToDraft(actionId: String) {
        val state = uiState.value
        val index = state.queuedSyncActions.indexOfFirst { it.id == actionId }
        if (index < 0) return
        val target = state.queuedSyncActions[index]
        val remaining = state.queuedSyncActions.toMutableList().apply { removeAt(index) }
        val currentDraft = if (state.composerMode == TheaterComposerMode.NARRATOR) {
            state.draftText
        } else {
            state.draftText.trim()
        }
        if (currentDraft.isNotBlank() && remaining.size < MAX_SYNC_SEGMENTS) {
            val currentValid = state.composerMode != TheaterComposerMode.PRIVATE || state.privateTargetIds.isNotEmpty()
            if (currentValid) {
                remaining.add(
                    index.coerceAtMost(remaining.size),
                    TheaterQueuedSyncAction(
                        channel = state.composerMode.toSyncChannel(),
                        content = currentDraft,
                        privateTargetIds = if (state.composerMode == TheaterComposerMode.PRIVATE) {
                            state.privateTargetIds.toList()
                        } else emptyList(),
                        settleWorldEffects = state.composerMode == TheaterComposerMode.PRIVATE && state.settleWorldEffects,
                        expandIntent = state.inputMode == StoryPlayerInputMode.INTENT &&
                            state.composerMode != TheaterComposerMode.NARRATOR,
                    ),
                )
            }
        }
        queuedSyncActions.value = remaining
        composerMode.value = target.channel.toComposerMode()
        if (target.channel != StorySyncActionChannel.NARRATOR) {
            localInputModeOverride.value = if (target.expandIntent) {
                StoryPlayerInputMode.INTENT
            } else {
                StoryPlayerInputMode.PROSE
            }
        }
        if (target.channel == StorySyncActionChannel.PRIVATE && target.privateTargetIds.isNotEmpty()) {
            privateTargetIds.value = target.privateTargetIds.toCollection(linkedSetOf())
        }
        settleWorldEffects.value = target.channel == StorySyncActionChannel.PRIVATE && target.settleWorldEffects
        draftText.value = target.content
        cueParticipantId.value = null
        syncComposerDraft(immediate = true)
    }

    fun removeQueuedSyncAction(actionId: String) {
        queuedSyncActions.value = queuedSyncActions.value.filterNot { it.id == actionId }
        syncComposerDraft(immediate = true)
    }

    fun clearQueuedSyncActions() {
        queuedSyncActions.value = emptyList()
        syncComposerDraft(immediate = true)
    }

    fun replaceQueuedSyncActions(updated: List<TheaterQueuedSyncAction>) {
        queuedSyncActions.value = updated.take(MAX_SYNC_SEGMENTS)
        syncComposerDraft(immediate = true)
    }

    fun send(onError: (String) -> Unit) {
        val state = uiState.value
        val mode = state.composerMode
        val content = if (mode == TheaterComposerMode.NARRATOR) state.draftText else state.draftText.trim()
        val queued = state.queuedSyncActions
        if (queued.isNotEmpty()) {
            val allActions = buildList {
                addAll(queued)
                if (content.isNotBlank()) {
                    val targets = state.privateTargetIds.toList()
                    if (mode == TheaterComposerMode.PRIVATE && targets.isEmpty()) {
                        onError("请先选择至少一位私聊对象")
                        return
                    }
                    add(
                        TheaterQueuedSyncAction(
                            channel = mode.toSyncChannel(),
                            content = content,
                            privateTargetIds = if (mode == TheaterComposerMode.PRIVATE) targets else emptyList(),
                            settleWorldEffects = mode == TheaterComposerMode.PRIVATE && state.settleWorldEffects,
                            expandIntent = state.inputMode == StoryPlayerInputMode.INTENT &&
                                mode != TheaterComposerMode.NARRATOR,
                        ),
                    )
                }
            }
            if (allActions.isEmpty()) return
            if (allActions.size > MAX_SYNC_SEGMENTS) {
                onError("单回合最多同步 $MAX_SYNC_SEGMENTS 项动作")
                return
            }
            if (allActions.any { it.channel == StorySyncActionChannel.PRIVATE && it.privateTargetIds.isEmpty() }) {
                onError("请先为所有私聊分轨选择至少一位在场对象")
                return
            }
            val inputs = allActions.map { it.toStorySyncActionInput() }
            val backupQueue = queued
            val backupDraft = state.draftText
            queuedSyncActions.value = emptyList()
            draftText.value = ""
            cueParticipantId.value = null
            syncComposerDraft(immediate = true)
            submitComposerInput(backupDraft, backupQueue, onError) {
                sendSyncTurn(sessionId = sessionId, actions = inputs)
            }
            return
        }
        if (content.isBlank()) return
        val targets = state.privateTargetIds.toList()
        val explicitTarget = state.cueParticipantId
        if (mode == TheaterComposerMode.PRIVATE && targets.isEmpty()) {
            onError("请先选择至少一位私聊对象")
            return
        }
        val expandIntent = state.inputMode == StoryPlayerInputMode.INTENT
        draftText.value = ""
        cueParticipantId.value = null
        syncComposerDraft(immediate = true)
        submitComposerInput(content, emptyList(), onError) {
            when (mode) {
                TheaterComposerMode.PUBLIC -> sendPlayerMessage(
                    sessionId = sessionId,
                    content = content,
                    audience = null,
                    explicitTargetParticipantId = explicitTarget,
                    expandIntent = expandIntent,
                )
                TheaterComposerMode.PRIVATE -> sendPlayerMessage(
                    sessionId = sessionId,
                    content = content,
                    audience = targets,
                    explicitTargetParticipantId = targets.singleOrNull(),
                    settleWorldEffects = state.settleWorldEffects,
                    expandIntent = expandIntent,
                )
                TheaterComposerMode.NARRATOR -> injectNarration(
                    sessionId = sessionId,
                    content = content,
                    triggerRelay = state.narratorAutoRelay,
                )
                TheaterComposerMode.DIRECTOR_CUE -> sendDirectorCue(
                    sessionId = sessionId,
                    content = content,
                )
            }
        }
    }

    private fun submitComposerInput(
        backupDraft: String,
        backupQueue: List<TheaterQueuedSyncAction>,
        onError: (String) -> Unit,
        action: suspend StoryRoomOrchestrator.() -> StoryRunEntity,
    ) {
        val revision = composerDraftRevision
        viewModelScope.launch {
            val result = orchestrator.submitInputInApplication(action)
            val error = result.errorMessage ?: return@launch
            if (!result.inputAlreadyCommitted) {
                if (!result.retryAvailable && !roomDeleted && composerDraftRevision == revision) {
                    queuedSyncActions.value = backupQueue
                    draftText.value = backupDraft
                    syncComposerDraft(immediate = true)
                }
                if (!result.reportedLive) onError(error)
            }
        }
    }

    fun sendSyncTurnFromSheet(
        actions: List<TheaterQueuedSyncAction>,
        onError: (String) -> Unit,
    ) {
        if (actions.isEmpty()) return
        if (actions.size > MAX_SYNC_SEGMENTS) {
            onError("单回合最多同步 $MAX_SYNC_SEGMENTS 项动作")
            return
        }
        if (actions.any { it.content.isBlank() }) {
            onError("同步分轨内容不能为空")
            return
        }
        if (actions.any { it.channel == StorySyncActionChannel.PRIVATE && it.privateTargetIds.isEmpty() }) {
            onError("请先为所有私聊分轨选择至少一位在场对象")
            return
        }
        val backupQueue = queuedSyncActions.value
        val backupDraft = draftText.value
        queuedSyncActions.value = emptyList()
        draftText.value = ""
        cueParticipantId.value = null
        syncComposerDraft(immediate = true)
        val inputs = actions.map { it.toStorySyncActionInput() }
        submitComposerInput(backupDraft, backupQueue, onError) {
            sendSyncTurn(sessionId = sessionId, actions = inputs)
        }
    }

    fun editAndRegenerateSyncTurn(
        rootMessageId: String,
        actions: List<TheaterQueuedSyncAction>,
        onError: (String) -> Unit,
    ) {
        if (actions.isEmpty()) return
        val viewer = uiState.value.viewer
        val inputs = actions.map { it.toStorySyncActionInput() }
        viewModelScope.launch {
            runCatching {
                orchestrator.runInApplication {
                    editAndRegenerateSyncTurn(
                        sessionId = sessionId,
                        rootMessageId = rootMessageId,
                        actions = inputs,
                        viewer = viewer,
                    )
                }
            }.onFailure { err ->
                if (err is CancellationException) throw err
                onError(err.message ?: err.javaClass.simpleName)
            }
        }
    }

    fun sendQuickChoice(choice: StoryQuickChoice, onError: (String) -> Unit) {
        val intent = choice.intent.trim().ifEmpty { choice.label.trim() }
        if (intent.isEmpty()) return
        composerMode.value = TheaterComposerMode.PUBLIC
        cueParticipantId.value = null
        viewModelScope.launch {
            runCatching {
                orchestrator.runInApplication {
                    sendQuickChoice(
                        sessionId = sessionId,
                        choice = choice,
                    )
                }
            }.onFailure { err ->
                if (err is CancellationException) throw err
                onError(err.message ?: err.javaClass.simpleName)
            }
        }
    }

    fun prefillQuickChoiceToDraft(choice: StoryQuickChoice) {
        val text = choice.intent.trim().ifEmpty { choice.label.trim() }
        if (text.isEmpty()) return
        composerMode.value = TheaterComposerMode.PUBLIC
        settleWorldEffects.value = false
        cueParticipantId.value = null
        if (uiState.value.inputMode != StoryPlayerInputMode.INTENT) {
            setInputMode(StoryPlayerInputMode.INTENT)
        }
        draftText.value = text
        syncComposerDraft(immediate = true)
    }

    val isCompressing: StateFlow<Boolean> = snapshotFlow.map { it.live.stage == StoryLiveStage.COMPACTION }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(), false)

    fun renameRoom(title: String, onError: (String) -> Unit) {
        viewModelScope.launch {
            runCatching { withContext(Dispatchers.IO) { roomManager.renameRoom(sessionId, title) } }
                .onFailure { if (it is CancellationException) throw it else onError(it.message ?: "房间重命名失败") }
        }
    }

    fun triggerNarratorAdvance(
        onError: (String) -> Unit,
        blockedQueueMessage: String? = null,
    ) {
        if (uiState.value.queuedSyncActions.isNotEmpty()) {
            onError(blockedQueueMessage ?: "当前有待同步动作，请先发送或清空队列")
            return
        }
        viewModelScope.launch {
            runCatching {
                val run = orchestrator.runInApplication { triggerNarratorAdvance(sessionId) }
                if (run.status != "COMPLETED" && run.status != "CANCELLED") {
                    val live = uiState.value.liveState
                    if (live.lastError.isNullOrBlank() && live.recoverableFailure == null) {
                        onError("旁白推进失败")
                    }
                }
            }.onFailure { if (it is CancellationException) throw it else onError(it.message ?: "旁白推进失败") }
        }
    }

    fun compactContextNow(onResult: (String) -> Unit, onError: (String) -> Unit) {
        val viewer = uiState.value.viewer
        viewModelScope.launch {
            runCatching {
                check(orchestrator.runInApplication { compactContextNow(sessionId, viewer) }) { "上下文压缩失败" }
            }.onSuccess { onResult("已压缩前情") }
                .onFailure { if (it is CancellationException) throw it else onError(it.message ?: "上下文压缩失败") }
        }
    }

    fun updateRoomConfig(
        budgetPreset: StoryContextBudgetPreset? = null,
        ragEnabled: Boolean? = null,
        graphEnabled: Boolean? = null,
        quickChoicesEnabled: Boolean? = null,
        presenceIsolationEnabled: Boolean? = null,
        hostCastProposalsEnabled: Boolean? = null,
        onError: (String) -> Unit = {},
        ragTopK: Int? = null,
        autoCompactionThreshold: Double? = null,
        keepRecentMessages: Int? = null,
        characterWordTarget: Int? = null,
        narratorWordTarget: Int? = null,
        narratorModelId: String? = null,
        clearNarratorModel: Boolean = false,
        hostModelId: String? = null,
        clearHostModel: Boolean = false,
        intentExpanderModelId: String? = null,
        clearIntentExpanderModel: Boolean = false,
        playerIntentWordTarget: Int? = null,
        playerIntentPov: StoryIntentPov? = null,
        defaultInputMode: StoryPlayerInputMode? = null,
        narrativeStyle: StoryNarrativeStyle? = null,
    ) {
        viewModelScope.launch {
            runCatching {
                withContext(Dispatchers.IO) {
                    roomManager.updateRoomConfig(
                        sessionId = sessionId,
                        budgetPreset = budgetPreset,
                        ragEnabled = ragEnabled,
                        graphEnabled = graphEnabled,
                        quickChoicesEnabled = quickChoicesEnabled,
                        presenceIsolationEnabled = presenceIsolationEnabled,
                        hostCastProposalsEnabled = hostCastProposalsEnabled,
                        ragTopK = ragTopK,
                        autoCompactionThreshold = autoCompactionThreshold,
                        keepRecentMessages = keepRecentMessages,
                        characterWordTarget = characterWordTarget,
                        narratorWordTarget = narratorWordTarget,
                        narratorModelId = narratorModelId,
                        clearNarratorModel = clearNarratorModel,
                        hostModelId = hostModelId,
                        clearHostModel = clearHostModel,
                        intentExpanderModelId = intentExpanderModelId,
                        clearIntentExpanderModel = clearIntentExpanderModel,
                        playerIntentWordTarget = playerIntentWordTarget,
                        playerIntentPov = playerIntentPov,
                        defaultInputMode = defaultInputMode,
                        narrativeStyle = narrativeStyle,
                    )
                }
            }.onSuccess {
                if (defaultInputMode != null && localInputModeOverride.value == defaultInputMode) {
                    localInputModeOverride.value = null
                }
            }.onFailure { err ->
                if (defaultInputMode != null && localInputModeOverride.value == defaultInputMode) {
                    localInputModeOverride.value = null
                }
                onError(err.message ?: err.javaClass.simpleName)
            }
        }
    }

    fun updateRoomScenario(
        scenario: StoryRoomScenario,
        onSuccess: () -> Unit = {},
        onError: (String) -> Unit = {},
    ) {
        val isDirector = uiState.value.isDirectorView
        viewModelScope.launch {
            runCatching {
                withContext(Dispatchers.IO) {
                    roomManager.updateRoomScenario(sessionId, scenario, isDirector)
                }
            }.onSuccess {
                onSuccess()
            }.onFailure { err ->
                onError(err.message ?: err.javaClass.simpleName)
            }
        }
    }

    fun updateExternalKnowledge(
        config: StoryExternalKnowledgeConfig,
        onSuccess: () -> Unit = {},
        onError: (String) -> Unit = {},
    ) {
        val isDirector = uiState.value.isDirectorView
        viewModelScope.launch {
            runCatching {
                withContext(Dispatchers.IO) {
                    val effective = if (isDirector) {
                        config
                    } else {
                        val existingPolicy = roomDao.getRoom(sessionId)
                            ?.playerSnapshot()
                            ?.roomConfig
                            ?.externalKnowledge
                            ?.spoilerPolicy
                        if (existingPolicy != null) config.copy(spoilerPolicy = existingPolicy) else config
                    }
                    roomManager.updateExternalKnowledge(sessionId, effective, isDirector)
                }
            }.onSuccess {
                onSuccess()
            }.onFailure { err ->
                onError(err.message ?: err.javaClass.simpleName)
            }
        }
    }

    suspend fun loadAvailableExternalSources(): Pair<List<StoryExternalCollectionCandidate>, List<StoryExternalFileCandidate>> {
        val service = externalKnowledgeService ?: return emptyList<StoryExternalCollectionCandidate>() to emptyList()
        return withContext(Dispatchers.IO) {
            val collections = runCatching { service.listAvailableCollections() }.getOrDefault(emptyList())
            val files = runCatching { service.listAvailableLibraryFiles() }.getOrDefault(emptyList())
            collections to files
        }
    }

    suspend fun loadCollectionChapters(collectionId: String): List<StoryExternalChapterItem> {
        val service = externalKnowledgeService ?: return emptyList()
        return withContext(Dispatchers.IO) {
            runCatching { service.listCollectionChapters(collectionId) }.getOrDefault(emptyList())
        }
    }

    fun retryBackgroundTasks() {
        onRetryBackgroundTasks(sessionId)
    }

    fun triggerActor(participantId: String, onError: (String) -> Unit) {
        viewModelScope.launch {
            runCatching {
                orchestrator.runInApplication {
                    triggerActorTurn(sessionId, participantId)
                }
            }.onFailure { err ->
                if (err is CancellationException) throw err
                onError(err.message ?: err.javaClass.simpleName)
            }
        }
    }

    fun reroll(messageId: String, onError: (String) -> Unit) {
        val viewer = uiState.value.viewer
        viewModelScope.launch {
            runCatching {
                orchestrator.runInApplication {
                    rerollMessage(sessionId, messageId, viewer)
                }
            }.onFailure { err ->
                if (err is CancellationException) throw err
                onError(err.message ?: err.javaClass.simpleName)
            }
        }
    }

    fun deleteMessage(messageId: String, onSuccess: () -> Unit = {}, onError: (String) -> Unit) {
        val viewer = uiState.value.viewer
        viewModelScope.launch {
            runCatching {
                orchestrator.deleteMessage(sessionId, messageId, viewer)
            }.onSuccess {
                onSuccess()
            }.onFailure { err ->
                onError(err.message ?: err.javaClass.simpleName)
            }
        }
    }

    fun editMessage(
        messageId: String,
        newContent: String,
        onSuccess: () -> Unit = {},
        onError: (String) -> Unit,
    ) {
        val trimmed = newContent.trim()
        if (trimmed.isEmpty()) return
        val viewer = uiState.value.viewer
        viewModelScope.launch {
            runCatching {
                orchestrator.editMessage(sessionId, messageId, trimmed, viewer)
            }.onSuccess {
                onSuccess()
            }.onFailure { err ->
                onError(err.message ?: err.javaClass.simpleName)
            }
        }
    }

    fun editAndRegeneratePlayerMessage(
        playerMessageId: String,
        newContent: String,
        onError: (String) -> Unit,
        expandIntent: Boolean = false,
    ) {
        val trimmed = newContent.trim()
        if (trimmed.isEmpty()) return
        val state = uiState.value
        val viewer = state.viewer
        viewModelScope.launch {
            runCatching {
                orchestrator.runInApplication {
                    editAndRegeneratePlayerMessage(
                        sessionId = sessionId,
                        playerMessageId = playerMessageId,
                        newContent = trimmed,
                        viewer = viewer,
                        settleWorldEffects = state.settleWorldEffects,
                        expandIntent = expandIntent,
                    )
                }
            }.onFailure { err ->
                if (err is CancellationException) throw err
                onError(err.message ?: err.javaClass.simpleName)
            }
        }
    }

    fun regenerateFromPlayerMessage(playerMessageId: String, onError: (String) -> Unit) {
        val state = uiState.value
        val viewer = state.viewer
        viewModelScope.launch {
            runCatching {
                orchestrator.runInApplication {
                    regenerateFromPlayerMessage(
                        sessionId = sessionId,
                        playerMessageId = playerMessageId,
                        viewer = viewer,
                        settleWorldEffects = state.settleWorldEffects,
                    )
                }
            }.onFailure { err ->
                if (err is CancellationException) throw err
                onError(err.message ?: err.javaClass.simpleName)
            }
        }
    }

    fun settlePrivateWorldEffects(
        sourceMessageId: String,
        onSuccess: () -> Unit = {},
        onError: (String) -> Unit,
    ) {
        val viewer = uiState.value.viewer
        viewModelScope.launch {
            runCatching {
                orchestrator.runInApplication {
                    settlePrivateWorldEffects(sessionId, sourceMessageId, viewer)
                }
            }.onSuccess {
                onSuccess()
            }.onFailure { err ->
                if (err is CancellationException) throw err
                onError(err.message ?: err.javaClass.simpleName)
            }
        }
    }

    fun switchBranch(targetMessageId: String, onError: (String) -> Unit) {
        viewModelScope.launch {
            runCatching {
                orchestrator.switchToBranch(sessionId, targetMessageId)
            }.onFailure { err ->
                onError(err.message ?: err.javaClass.simpleName)
            }
        }
    }

    fun cancelRun() {
        viewModelScope.launch {
            runCatching { orchestrator.cancelActiveRun(sessionId) }
        }
    }

    fun retryFailedTurn(onError: (String) -> Unit) {
        viewModelScope.launch {
            runCatching {
                orchestrator.runInApplication { retryFailedTurn(sessionId) }
            }.onFailure { err ->
                if (err is CancellationException) throw err
                onError(err.message ?: err.javaClass.simpleName)
            }
        }
    }

    fun dismissFailedTurn() {
        orchestrator.dismissFailedTurn(sessionId)
    }

    fun consumeError() {
        orchestrator.clearError(sessionId)
    }

    fun setPerspective(perspective: StoryPerspective, onError: (String) -> Unit) {
        viewModelScope.launch {
            runCatching {
                withContext(Dispatchers.IO) { roomManager.setPerspective(sessionId, perspective) }
            }.onFailure { err ->
                onError(err.message ?: err.javaClass.simpleName)
            }
        }
    }

    fun concludeAndUnlock(onError: (String) -> Unit) {
        viewModelScope.launch {
            runCatching {
                withContext(Dispatchers.IO) {
                    roomManager.concludeAndUnlock(sessionId)
                    roomManager.setPerspective(sessionId, StoryPerspective.DIRECTOR)
                }
            }.onFailure { err ->
                onError(err.message ?: err.javaClass.simpleName)
            }
        }
    }

    fun updateRoomSettings(
        scheduling: StoryScheduling? = null,
        maxAutoReplies: Int? = null,
        allowBackstageActions: Boolean? = null,
        allowSelfStateWrite: Boolean? = null,
        onError: (String) -> Unit = {},
    ) {
        viewModelScope.launch {
            runCatching {
                withContext(Dispatchers.IO) {
                    roomManager.updateSettings(
                        sessionId = sessionId,
                        scheduling = scheduling,
                        maxAutoReplies = maxAutoReplies,
                        allowBackstageActions = allowBackstageActions,
                        allowSelfStateWrite = allowSelfStateWrite,
                    )
                }
            }.onFailure { err ->
                onError(err.message ?: err.javaClass.simpleName)
            }
        }
    }

    fun setParticipantPresence(
        participantId: String,
        present: Boolean,
        note: String = "",
        onError: (String) -> Unit,
    ) {
        viewModelScope.launch {
            runCatching {
                withContext(Dispatchers.IO) {
                    roomManager.setParticipantPresence(sessionId, participantId, present, note)
                }
            }.onFailure { err ->
                onError(err.message ?: err.javaClass.simpleName)
            }
        }
    }

    fun updateParticipantInRoom(
        participantId: String,
        patch: StoryParticipantPatch,
        writeBackToLibrary: Boolean,
        onSuccess: (String) -> Unit,
        onError: (String) -> Unit,
    ) {
        viewModelScope.launch {
            runCatching {
                withContext(Dispatchers.IO) {
                    roomManager.updateParticipantInRoom(sessionId, participantId, patch, writeBackToLibrary)
                }
            }.onSuccess { updated ->
                onSuccess(updated.displayName)
            }.onFailure { err ->
                onError(err.message ?: err.javaClass.simpleName)
            }
        }
    }

    fun updateRoomModel(modelId: String?, onError: (String) -> Unit) {
        viewModelScope.launch {
            runCatching {
                withContext(Dispatchers.IO) { roomManager.updateRoomModel(sessionId, modelId) }
            }.onFailure { err ->
                onError(err.message ?: err.javaClass.simpleName)
            }
        }
    }

    fun bindLorebook(bookId: String, onSuccess: () -> Unit, onError: (String) -> Unit) {
        viewModelScope.launch {
            runCatching {
                withContext(Dispatchers.IO) { catalog.bindLorebook(sessionId, bookId) }
            }.onSuccess {
                onSuccess()
            }.onFailure { err ->
                onError(err.message ?: err.javaClass.simpleName)
            }
        }
    }

    fun unbindLorebook(bindingId: String, onSuccess: () -> Unit, onError: (String) -> Unit) {
        viewModelScope.launch {
            runCatching {
                withContext(Dispatchers.IO) { catalog.unbindLorebook(sessionId, bindingId) }
            }.onSuccess {
                onSuccess()
            }.onFailure { err ->
                onError(err.message ?: err.javaClass.simpleName)
            }
        }
    }

    fun refreshLorebookBinding(bindingId: String, onSuccess: () -> Unit, onError: (String) -> Unit) {
        viewModelScope.launch {
            runCatching {
                withContext(Dispatchers.IO) {
                    val info = uiState.value.snapshot?.lorebookInfos?.firstOrNull { it.bindingId == bindingId }
                    if (info?.sourceExists != false) {
                        catalog.refreshLorebookBinding(sessionId, bindingId)
                    } else {
                        onEnsureLoreIndexed(sessionId, true)
                    }
                }
            }.onSuccess {
                onSuccess()
            }.onFailure { err ->
                onError(err.message ?: err.javaClass.simpleName)
            }
        }
    }

    fun switchRoomPlayerPersona(personaId: String?, onSuccess: () -> Unit, onError: (String) -> Unit) {
        viewModelScope.launch {
            runCatching {
                withContext(Dispatchers.IO) { roomManager.switchRoomPlayerPersona(sessionId, personaId) }
            }.onSuccess {
                onSuccess()
            }.onFailure { err ->
                onError(err.message ?: err.javaClass.simpleName)
            }
        }
    }

    fun updateRoomPlayerPersona(
        name: String,
        description: String,
        secretNotes: String?,
        writeBackToLibrary: Boolean,
        onSuccess: () -> Unit,
        onError: (String) -> Unit,
    ) {
        viewModelScope.launch {
            runCatching {
                withContext(Dispatchers.IO) {
                    roomManager.updateRoomPlayerPersona(sessionId, name, description, secretNotes, writeBackToLibrary)
                }
            }.onSuccess {
                onSuccess()
            }.onFailure { err ->
                onError(err.message ?: err.javaClass.simpleName)
            }
        }
    }

    fun removeParticipant(participantId: String, onError: (String) -> Unit) {
        viewModelScope.launch {
            runCatching {
                withContext(Dispatchers.IO) { roomManager.removeParticipant(sessionId, participantId) }
            }.onFailure { err ->
                onError(err.message ?: err.javaClass.simpleName)
            }
        }
    }

    fun addCharacterFromLibrary(cardId: String, kind: StoryActorKind = StoryActorKind.CHARACTER, onError: (String) -> Unit) {
        viewModelScope.launch {
            runCatching {
                withContext(Dispatchers.IO) {
                    val draft = catalog.buildCharacterParticipantSnapshot(cardId, kind)
                    roomManager.addParticipant(sessionId, draft)
                }
            }.onFailure { err ->
                onError(err.message ?: err.javaClass.simpleName)
            }
        }
    }

    fun addGuestAgent(agent: AgentEntity, onError: (String) -> Unit) {
        viewModelScope.launch {
            runCatching {
                withContext(Dispatchers.IO) {
                    val draft = catalog.buildGuestParticipantSnapshot(agent)
                    roomManager.addParticipant(sessionId, draft)
                }
            }.onFailure { err ->
                onError(err.message ?: err.javaClass.simpleName)
            }
        }
    }

    fun addManualStateField(
        target: StoryStateTarget,
        key: String,
        label: String,
        type: String,
        rawValue: String,
        meterMax: Double?,
        unit: String?,
        listItems: List<String>?,
        visibility: StoryStateFieldVisibility,
        onSuccess: () -> Unit = {},
        onError: (String) -> Unit,
    ) {
        val viewer = uiState.value.viewer
        viewModelScope.launch {
            runCatching {
                val now = System.currentTimeMillis()
                val value = buildManualStateFieldValue(type, rawValue, meterMax, listItems)
                val normalizedUnit = unit?.trim()?.takeIf { it.isNotEmpty() }
                val newField = StateField(
                    key = key.trim(),
                    label = label.trim(),
                    type = type,
                    value = value,
                    unit = normalizedUnit,
                    updatedAt = now,
                )
                orchestrator.addManualStateField(sessionId, target, newField, visibility, viewer)
            }.onSuccess {
                onSuccess()
            }.onFailure { err ->
                onError(err.message ?: err.javaClass.simpleName)
            }
        }
    }

    fun updateManualStateField(
        sourceTarget: StoryStateTarget,
        fieldId: String,
        label: String,
        type: String,
        rawValue: String,
        meterMax: Double?,
        unit: String?,
        listItems: List<String>?,
        destTarget: StoryStateTarget?,
        visibility: StoryStateFieldVisibility?,
        onSuccess: () -> Unit = {},
        onError: (String) -> Unit,
    ) {
        val viewer = uiState.value.viewer
        viewModelScope.launch {
            runCatching {
                val value = buildManualStateFieldValue(type, rawValue, meterMax, listItems)
                val normalizedUnit = unit?.trim()?.takeIf { it.isNotEmpty() }
                orchestrator.updateManualStateField(
                    sessionId = sessionId,
                    sourceTarget = sourceTarget,
                    fieldId = fieldId,
                    label = label.trim(),
                    value = value,
                    unit = normalizedUnit,
                    destTarget = destTarget,
                    visibility = visibility,
                    viewer = viewer,
                )
            }.onSuccess {
                onSuccess()
            }.onFailure { err ->
                onError(err.message ?: err.javaClass.simpleName)
            }
        }
    }

    fun deleteManualStateField(
        sourceTarget: StoryStateTarget,
        fieldId: String,
        onSuccess: () -> Unit = {},
        onError: (String) -> Unit,
    ) {
        val viewer = uiState.value.viewer
        viewModelScope.launch {
            runCatching {
                orchestrator.deleteManualStateField(
                    sessionId = sessionId,
                    sourceTarget = sourceTarget,
                    fieldId = fieldId,
                    viewer = viewer,
                )
            }.onSuccess {
                onSuccess()
            }.onFailure { err ->
                onError(err.message ?: err.javaClass.simpleName)
            }
        }
    }

    fun reorderOrMoveManualStateField(
        sourceTarget: StoryStateTarget,
        fieldId: String,
        destTarget: StoryStateTarget,
        targetIndex: Int,
        visibility: StoryStateFieldVisibility? = null,
        onSuccess: () -> Unit = {},
        onError: (String) -> Unit,
    ) {
        val viewer = uiState.value.viewer
        viewModelScope.launch {
            runCatching {
                orchestrator.reorderOrMoveManualStateField(
                    sessionId = sessionId,
                    sourceTarget = sourceTarget,
                    fieldId = fieldId,
                    destTarget = destTarget,
                    targetIndex = targetIndex,
                    visibility = visibility,
                    viewer = viewer,
                )
            }.onSuccess {
                onSuccess()
            }.onFailure { err ->
                onError(err.message ?: err.javaClass.simpleName)
            }
        }
    }

    private fun buildManualStateFieldValue(
        type: String,
        rawValue: String,
        meterMax: Double?,
        listItems: List<String>?,
    ): JsonElement = when (type) {
        "number" -> JsonPrimitive(rawValue.trim().toDouble())
        "meter" -> buildJsonObject {
            val cur = rawValue.trim().toDouble()
            val max = (meterMax ?: maxOf(cur, 100.0)).coerceAtLeast(1.0)
            put("current", cur.coerceIn(0.0, max))
            put("max", max)
        }
        "list" -> {
            val items = listItems
                ?.map(String::trim)
                ?.filter(String::isNotEmpty)
                ?: rawValue.split(',', '，', '\n').map(String::trim).filter(String::isNotEmpty)
            kotlinx.serialization.json.JsonArray(items.map(::JsonPrimitive))
        }
        "inventory" -> {
            val parsed = runCatching { Json.parseToJsonElement(rawValue) }.getOrNull()
            if (parsed is kotlinx.serialization.json.JsonArray) {
                parsed
            } else {
                val items = listItems
                    ?.map(String::trim)
                    ?.filter(String::isNotEmpty)
                    ?.map { TheaterInventoryItemUi(name = it, qty = 1.0, note = null) }
                    .orEmpty()
                buildInventoryJson(items)
            }
        }
        "clock" -> {
            val parsed = runCatching { Json.parseToJsonElement(rawValue) }.getOrNull()
            if (parsed is kotlinx.serialization.json.JsonObject) {
                parsed
            } else {
                val cur = rawValue.trim().toDoubleOrNull() ?: 0.0
                val max = (meterMax ?: maxOf(cur, 6.0)).coerceAtLeast(1.0)
                buildClockJson(current = cur, max = max, deadline = null, onTrigger = null)
            }
        }
        else -> JsonPrimitive(rawValue.trim())
    }

    fun upsertStateRule(
        rule: StoryStateRule,
        onSuccess: () -> Unit = {},
        onError: (String) -> Unit,
    ) {
        val viewer = uiState.value.viewer
        viewModelScope.launch {
            runCatching {
                orchestrator.upsertStateRule(sessionId, rule, viewer)
            }.onSuccess {
                onSuccess()
            }.onFailure { err ->
                if (err is CancellationException) throw err
                onError(err.message ?: err.javaClass.simpleName)
            }
        }
    }

    fun removeStateRule(
        ruleId: String,
        onSuccess: () -> Unit = {},
        onError: (String) -> Unit,
    ) {
        val viewer = uiState.value.viewer
        viewModelScope.launch {
            runCatching {
                orchestrator.removeStateRule(sessionId, ruleId, viewer)
            }.onSuccess {
                onSuccess()
            }.onFailure { err ->
                if (err is CancellationException) throw err
                onError(err.message ?: err.javaClass.simpleName)
            }
        }
    }

    fun updateRelations(
        update: StoryRelationUpdate,
        onSuccess: () -> Unit = {},
        onError: (String) -> Unit,
    ) {
        val viewer = uiState.value.viewer
        viewModelScope.launch {
            runCatching {
                orchestrator.updateRelations(sessionId, update, viewer)
            }.onSuccess {
                onSuccess()
            }.onFailure { err ->
                if (err is CancellationException) throw err
                onError(err.message ?: err.javaClass.simpleName)
            }
        }
    }

    fun createChapterBookmark(
        anchorMessageId: String,
        title: String,
        note: String?,
        onSuccess: (StoryChapterBookmarkItem) -> Unit = {},
        onError: (String) -> Unit,
    ) {
        viewModelScope.launch {
            runCatching {
                orchestrator.createChapterBookmark(
                    sessionId = sessionId,
                    anchorMessageId = anchorMessageId,
                    title = title,
                    note = note,
                )
            }.onSuccess { created ->
                onSuccess(created)
            }.onFailure { err ->
                if (err is CancellationException) throw err
                onError(err.message ?: err.javaClass.simpleName)
            }
        }
    }

    fun renameChapterBookmark(
        bookmarkId: String,
        title: String,
        note: String?,
        onSuccess: () -> Unit = {},
        onError: (String) -> Unit,
    ) {
        viewModelScope.launch {
            runCatching {
                orchestrator.renameChapterBookmark(sessionId, bookmarkId, title, note)
            }.onSuccess {
                onSuccess()
            }.onFailure { err ->
                if (err is CancellationException) throw err
                onError(err.message ?: err.javaClass.simpleName)
            }
        }
    }

    fun deleteChapterBookmark(
        bookmarkId: String,
        onSuccess: () -> Unit = {},
        onError: (String) -> Unit,
    ) {
        viewModelScope.launch {
            runCatching {
                orchestrator.deleteChapterBookmark(sessionId, bookmarkId)
            }.onSuccess {
                onSuccess()
            }.onFailure { err ->
                if (err is CancellationException) throw err
                onError(err.message ?: err.javaClass.simpleName)
            }
        }
    }

    fun restoreChapterBookmark(
        bookmarkId: String,
        onSuccess: () -> Unit = {},
        onError: (String) -> Unit,
    ) {
        viewModelScope.launch {
            runCatching {
                orchestrator.restoreChapterBookmark(sessionId, bookmarkId)
            }.onSuccess {
                onSuccess()
            }.onFailure { err ->
                if (err is CancellationException) throw err
                onError(err.message ?: err.javaClass.simpleName)
            }
        }
    }

    fun setRoomPortraitOverride(
        seatId: String,
        mood: StoryMood?,
        asset: StoryPortraitAsset,
        label: String?,
        onSuccess: () -> Unit = {},
        onError: (String) -> Unit,
    ) {
        viewModelScope.launch {
            runCatching {
                orchestrator.setRoomPortraitOverride(
                    sessionId = sessionId,
                    seatId = seatId,
                    mood = mood,
                    asset = asset,
                    label = label,
                )
            }.onSuccess {
                onSuccess()
            }.onFailure { err ->
                if (err is CancellationException) throw err
                onError(err.message ?: err.javaClass.simpleName)
            }
        }
    }

    fun batchSetRoomPortraitOverrides(
        seatId: String,
        entries: List<Pair<StoryMood?, StoryPortraitAsset>>,
        label: String?,
        onSuccess: (Int) -> Unit = {},
        onError: (String) -> Unit,
    ) {
        if (entries.isEmpty()) return
        viewModelScope.launch {
            runCatching {
                entries.forEach { (mood, asset) ->
                    orchestrator.setRoomPortraitOverride(
                        sessionId = sessionId,
                        seatId = seatId,
                        mood = mood,
                        asset = asset,
                        label = label,
                    )
                }
            }.onSuccess {
                onSuccess(entries.size)
            }.onFailure { err ->
                if (err is CancellationException) throw err
                onError(err.message ?: err.javaClass.simpleName)
            }
        }
    }

    fun clearRoomPortraitOverride(
        seatId: String,
        mood: StoryMood?,
        onSuccess: () -> Unit = {},
        onError: (String) -> Unit,
    ) {
        viewModelScope.launch {
            runCatching {
                orchestrator.clearRoomPortraitOverride(
                    sessionId = sessionId,
                    seatId = seatId,
                    mood = mood,
                )
            }.onSuccess {
                onSuccess()
            }.onFailure { err ->
                if (err is CancellationException) throw err
                onError(err.message ?: err.javaClass.simpleName)
            }
        }
    }

    fun cloneRoomAsDraft(
        newTitle: String,
        includePortraitOverrides: Boolean,
        onSuccess: (StoryRoomEntity) -> Unit,
        onError: (String) -> Unit,
    ) {
        val viewerIsDirector = uiState.value.isDirectorView
        viewModelScope.launch {
            runCatching {
                orchestrator.cloneRoomAsDraft(
                    sourceSessionId = sessionId,
                    newTitle = newTitle,
                    includePortraitOverrides = includePortraitOverrides,
                    viewerIsDirector = viewerIsDirector,
                )
            }.onSuccess { cloned ->
                onSuccess(cloned)
            }.onFailure { err ->
                if (err is CancellationException) throw err
                onError(err.message ?: err.javaClass.simpleName)
            }
        }
    }

    fun resetRoomToDraft(
        onSuccess: () -> Unit = {},
        onError: (String) -> Unit,
    ) {
        viewModelScope.launch {
            runCatching {
                orchestrator.resetRoomToDraft(
                    sessionId = sessionId,
                    allowWhenSpoilerLocked = false,
                )
            }.onSuccess {
                queuedSyncActions.value = emptyList()
                draftText.value = ""
                cueParticipantId.value = null
                syncComposerDraft(immediate = true)
                onSuccess()
            }.onFailure { err ->
                if (err is CancellationException) throw err
                onError(err.message ?: err.javaClass.simpleName)
            }
        }
    }

    fun moveSharedFieldsToPlayer(
        fieldIds: List<String>,
        onSuccess: (Int) -> Unit,
        onError: (String) -> Unit,
    ) {
        if (fieldIds.isEmpty()) return
        val viewer = uiState.value.viewer
        viewModelScope.launch {
            runCatching {
                orchestrator.moveSharedFieldsToPlayer(sessionId, fieldIds, viewer)
            }.onSuccess {
                onSuccess(fieldIds.size)
            }.onFailure { err ->
                onError(err.message ?: err.javaClass.simpleName)
            }
        }
    }

    fun narrowNpcPublicFieldsToActorPlayer(
        cardId: String,
        fieldIds: List<String>,
        onSuccess: (Int) -> Unit,
        onError: (String) -> Unit,
    ) {
        if (fieldIds.isEmpty()) return
        val viewer = uiState.value.viewer
        viewModelScope.launch {
            runCatching {
                orchestrator.narrowNpcPublicFieldsToActorPlayer(sessionId, cardId, fieldIds, viewer)
            }.onSuccess {
                onSuccess(fieldIds.size)
            }.onFailure { err ->
                onError(err.message ?: err.javaClass.simpleName)
            }
        }
    }

    fun updateManualStateFieldVisibility(
        sourceTarget: StoryStateTarget,
        fieldId: String,
        destTarget: StoryStateTarget,
        visibility: StoryStateFieldVisibility,
        onSuccess: () -> Unit,
        onError: (String) -> Unit,
    ) {
        val viewer = uiState.value.viewer
        viewModelScope.launch {
            runCatching {
                orchestrator.updateManualStateFieldVisibility(
                    sessionId = sessionId,
                    sourceTarget = sourceTarget,
                    fieldId = fieldId,
                    destTarget = destTarget,
                    visibility = visibility,
                    viewer = viewer,
                )
            }.onSuccess {
                onSuccess()
            }.onFailure { err ->
                onError(err.message ?: err.javaClass.simpleName)
            }
        }
    }

    fun updateRoomPortraitMode(mode: StoryPortraitDisplayMode?, onError: (String) -> Unit) {
        viewModelScope.launch {
            runCatching {
                withContext(Dispatchers.IO) { catalog.updateRoomPortraitMode(sessionId, mode) }
            }.onFailure { err ->
                onError(err.message ?: err.javaClass.simpleName)
            }
        }
    }

    fun updateScenePresentation(
        sceneBackdropModeOverride: StorySceneBackdropMode?,
        sceneScrimLevelOverride: StorySceneScrimLevel?,
        opaquePortraitScenePolicyOverride: StoryOpaquePortraitScenePolicy?,
        onError: (String) -> Unit,
    ) {
        viewModelScope.launch {
            runCatching {
                withContext(Dispatchers.IO) {
                    roomManager.updateScenePresentation(
                        sessionId = sessionId,
                        sceneBackdropModeOverride = sceneBackdropModeOverride,
                        sceneScrimLevelOverride = sceneScrimLevelOverride,
                        opaquePortraitScenePolicyOverride = opaquePortraitScenePolicyOverride,
                    )
                }
            }.onFailure { err ->
                if (err is CancellationException) throw err
                onError(err.message ?: err.javaClass.simpleName)
            }
        }
    }

    fun bindLibraryScene(sceneId: String, onSuccess: () -> Unit = {}, onError: (String) -> Unit) {
        viewModelScope.launch {
            runCatching {
                withContext(Dispatchers.IO) { catalog.bindSceneToRoom(sessionId, sceneId) }
            }.onSuccess { onSuccess() }.onFailure { err ->
                if (err is CancellationException) throw err
                onError(err.message ?: err.javaClass.simpleName)
            }
        }
    }

    fun unbindRoomScene(bindingId: String, onSuccess: () -> Unit = {}, onError: (String) -> Unit) {
        viewModelScope.launch {
            runCatching {
                withContext(Dispatchers.IO) { catalog.unbindSceneFromRoom(sessionId, bindingId) }
            }.onSuccess { onSuccess() }.onFailure { err ->
                if (err is CancellationException) throw err
                onError(err.message ?: err.javaClass.simpleName)
            }
        }
    }

    fun setActiveRoomScene(
        bindingId: String?,
        syncCast: Boolean = true,
        viewId: String? = null,
        onError: (String) -> Unit,
    ) {
        viewModelScope.launch {
            runCatching {
                withContext(Dispatchers.IO) {
                    roomManager.setActiveScene(sessionId, bindingId, syncCast = syncCast, viewId = viewId)
                }
            }.onFailure { err ->
                if (err is CancellationException) throw err
                onError(err.message ?: err.javaClass.simpleName)
            }
        }
    }

    fun updateSceneCast(
        sceneBindingId: String,
        participantIds: List<String>,
        onSuccess: () -> Unit = {},
        onError: (String) -> Unit,
    ) {
        viewModelScope.launch {
            runCatching {
                withContext(Dispatchers.IO) { roomManager.updateSceneCast(sessionId, sceneBindingId, participantIds) }
            }.onSuccess { onSuccess() }.onFailure { err ->
                if (err is CancellationException) throw err
                onError(err.message ?: err.javaClass.simpleName)
            }
        }
    }

    fun dispatchChapterCompilation(
        request: TheaterChapterCompileRequest,
        onSuccess: (TheaterChapterCompileResult) -> Unit,
        onError: (String) -> Unit,
    ) {
        viewModelScope.launch {
            runCatching {
                withContext(Dispatchers.IO) {
                    studioActions.dispatchChapterCompilation(request.copy(roomSessionId = sessionId))
                }
            }.onSuccess(onSuccess).onFailure { err ->
                if (err is CancellationException) throw err
                onError(err.message ?: err.javaClass.simpleName)
            }
        }
    }

    fun updateStudioConfig(config: StoryRoomStudioConfig, onError: (String) -> Unit) {
        viewModelScope.launch {
            runCatching {
                withContext(Dispatchers.IO) { catalog.updateStudioConfig(sessionId, config) }
            }.onFailure { err ->
                if (err is CancellationException) throw err
                onError(err.message ?: err.javaClass.simpleName)
            }
        }
    }

    fun createAndBindStudioSession(agentId: String? = null, onSuccess: (String) -> Unit = {}, onError: (String) -> Unit) {
        viewModelScope.launch {
            runCatching {
                withContext(Dispatchers.IO) { studioActions.createAndBindStudioSession(sessionId, agentId) }
            }.onSuccess(onSuccess).onFailure { err ->
                if (err is CancellationException) throw err
                onError(err.message ?: err.javaClass.simpleName)
            }
        }
    }

    fun bindExistingStudioSession(studioSessionId: String, onSuccess: () -> Unit = {}, onError: (String) -> Unit) {
        viewModelScope.launch {
            runCatching {
                withContext(Dispatchers.IO) { studioActions.bindExistingStudioSession(sessionId, studioSessionId) }
            }.onSuccess { onSuccess() }.onFailure { err ->
                if (err is CancellationException) throw err
                onError(err.message ?: err.javaClass.simpleName)
            }
        }
    }

    fun unbindStudioSession(onSuccess: () -> Unit = {}, onError: (String) -> Unit) {
        viewModelScope.launch {
            runCatching {
                withContext(Dispatchers.IO) { studioActions.unbindStudioSession(sessionId) }
            }.onSuccess { onSuccess() }.onFailure { err ->
                if (err is CancellationException) throw err
                onError(err.message ?: err.javaClass.simpleName)
            }
        }
    }

    fun dispatchStageMedia(
        request: TheaterStudioDispatchRequest,
        onSuccess: (StoryStageMediaPayload) -> Unit = {},
        onError: (String) -> Unit,
    ) {
        viewModelScope.launch {
            runCatching {
                withContext(Dispatchers.IO) { studioActions.dispatchStageMedia(sessionId, request) }
            }.onSuccess(onSuccess).onFailure { err ->
                if (err is CancellationException) throw err
                onError(err.message ?: err.javaClass.simpleName)
            }
        }
    }

    fun cancelStageMedia(mediaId: String, onError: (String) -> Unit) {
        viewModelScope.launch {
            runCatching {
                withContext(Dispatchers.IO) { studioActions.cancelStageMedia(sessionId, mediaId) }
            }.onFailure { err ->
                if (err is CancellationException) throw err
                onError(err.message ?: err.javaClass.simpleName)
            }
        }
    }

    fun syncStageMediaFromStudio(mediaId: String, onError: (String) -> Unit) {
        viewModelScope.launch {
            runCatching {
                withContext(Dispatchers.IO) { studioActions.syncStageMediaFromStudio(sessionId, mediaId) }
            }.onFailure { err ->
                if (err is CancellationException) throw err
                onError(err.message ?: err.javaClass.simpleName)
            }
        }
    }

    fun selectStageMediaCandidate(mediaId: String, onError: (String) -> Unit) {
        viewModelScope.launch {
            runCatching {
                withContext(Dispatchers.IO) { studioActions.selectStageMediaCandidate(sessionId, mediaId) }
            }.onFailure { err ->
                if (err is CancellationException) throw err
                onError(err.message ?: err.javaClass.simpleName)
            }
        }
    }

    fun deleteStageMedia(mediaId: String, onError: (String) -> Unit) {
        viewModelScope.launch {
            runCatching {
                withContext(Dispatchers.IO) { studioActions.deleteStageMedia(sessionId, mediaId) }
            }.onFailure { err ->
                if (err is CancellationException) throw err
                onError(err.message ?: err.javaClass.simpleName)
            }
        }
    }

    fun dismissMediaSuggestion(suggestionId: String, onError: (String) -> Unit) {
        viewModelScope.launch {
            runCatching {
                withContext(Dispatchers.IO) { studioActions.dismissMediaSuggestion(sessionId, suggestionId) }
            }.onFailure { err ->
                if (err is CancellationException) throw err
                onError(err.message ?: err.javaClass.simpleName)
            }
        }
    }

    fun archiveParticipant(
        participantId: String,
        reason: String,
        onSuccess: (String) -> Unit = {},
        onError: (String) -> Unit,
    ) {
        viewModelScope.launch {
            runCatching {
                withContext(Dispatchers.IO) {
                    roomManager.archiveParticipant(sessionId, participantId, reason = reason, updatedBy = "USER")
                }
            }.onSuccess { seat ->
                onSuccess(seat.displayName)
            }.onFailure { err ->
                if (err is CancellationException) throw err
                onError(err.message ?: err.javaClass.simpleName)
            }
        }
    }

    fun unarchiveParticipant(
        participantId: String,
        onSuccess: (String) -> Unit = {},
        onError: (String) -> Unit,
    ) {
        viewModelScope.launch {
            runCatching {
                withContext(Dispatchers.IO) {
                    roomManager.unarchiveParticipant(sessionId, participantId, updatedBy = "USER")
                }
            }.onSuccess { seat ->
                onSuccess(seat.displayName)
            }.onFailure { err ->
                if (err is CancellationException) throw err
                onError(err.message ?: err.javaClass.simpleName)
            }
        }
    }

    fun saveRoomActorToLibrary(
        participantId: String,
        onSuccess: (String) -> Unit = {},
        onError: (String) -> Unit,
    ) {
        viewModelScope.launch {
            runCatching {
                withContext(Dispatchers.IO) {
                    roomManager.saveRoomActorToLibrary(sessionId, participantId)
                }
            }.onSuccess { card ->
                onSuccess(card.name)
            }.onFailure { err ->
                if (err is CancellationException) throw err
                onError(err.message ?: err.javaClass.simpleName)
            }
        }
    }

    fun confirmCastProposal(
        proposalId: String,
        overrideDraft: StoryParticipantDraft? = null,
        saveToLibrary: Boolean = false,
        onSuccess: (StoryCastProposalPayload) -> Unit = {},
        onError: (String) -> Unit,
    ) {
        viewModelScope.launch {
            runCatching {
                orchestrator.runInApplication {
                    confirmCastProposal(
                        sessionId = sessionId,
                        proposalId = proposalId,
                        overrideDraft = overrideDraft,
                        saveToLibrary = saveToLibrary,
                    )
                }
            }.onSuccess(onSuccess).onFailure { err ->
                if (err is CancellationException) throw err
                onError(err.message ?: err.javaClass.simpleName)
            }
        }
    }

    fun dismissCastProposal(
        proposalId: String,
        onError: (String) -> Unit,
    ) {
        viewModelScope.launch {
            runCatching {
                orchestrator.runInApplication {
                    dismissCastProposal(sessionId = sessionId, proposalId = proposalId)
                }
            }.onFailure { err ->
                if (err is CancellationException) throw err
                onError(err.message ?: err.javaClass.simpleName)
            }
        }
    }

    fun markCastProposalAbsentInstead(
        proposalId: String,
        onSuccess: (StoryCastProposalPayload) -> Unit = {},
        onError: (String) -> Unit,
    ) {
        viewModelScope.launch {
            runCatching {
                orchestrator.runInApplication {
                    markCastProposalAbsentInstead(sessionId = sessionId, proposalId = proposalId)
                }
            }.onSuccess(onSuccess).onFailure { err ->
                if (err is CancellationException) throw err
                onError(err.message ?: err.javaClass.simpleName)
            }
        }
    }

    fun promoteStageMediaToScene(
        mediaId: String,
        sceneName: String,
        writeBackToLibrary: Boolean,
        onSuccess: (SessionSceneAssetEntity) -> Unit = {},
        onError: (String) -> Unit,
    ) {
        viewModelScope.launch {
            runCatching {
                withContext(Dispatchers.IO) {
                    studioActions.promoteStageMediaToScene(sessionId, mediaId, sceneName, writeBackToLibrary)
                }
            }.onSuccess(onSuccess).onFailure { err ->
                if (err is CancellationException) throw err
                onError(err.message ?: err.javaClass.simpleName)
            }
        }
    }

    fun exportToProduction(
        onSuccess: (TheaterStudioProductionExportSummary) -> Unit,
        onError: (String) -> Unit,
    ) {
        viewModelScope.launch {
            runCatching {
                withContext(Dispatchers.IO) { studioActions.exportToProduction(sessionId) }
            }.onSuccess(onSuccess).onFailure { err ->
                if (err is CancellationException) throw err
                onError(err.message ?: err.javaClass.simpleName)
            }
        }
    }

    suspend fun canDeleteBoundStudioSession(): Boolean = withContext(Dispatchers.IO) {
        runCatching { roomManager.canDeleteBoundStudioSession(sessionId) }.getOrDefault(false)
    }

    fun deleteRoom(deleteStudioSession: Boolean = false, onError: (String) -> Unit, onDeleted: () -> Unit) {
        if (roomDeleted || deletingRoom) return
        deletingRoom = true
        viewModelScope.launch {
            val failure = try {
                withContext(Dispatchers.IO) { roomManager.deleteRoom(sessionId, deleteStudioSession = deleteStudioSession) }
                null
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (failure: Throwable) {
                InfinityLogger.logError("theater:$sessionId:deleteStudioSession=$deleteStudioSession", failure)
                InfinityLogger.diagnostic("write_failed", mapOf(
                    "sessionId" to sessionId,
                    "reason" to "theater.deleteStudioSession.$deleteStudioSession",
                    "cause" to failure.javaClass.simpleName,
                ))
                failure
            } finally {
                deletingRoom = false
            }
            if (failure != null) {
                onError("删除房间失败，请重试")
                return@launch
            }
            roomDeleted = true
            draftPersistJob?.cancel()
            draftStore.clear(sessionId)
            onDeleted()
        }
    }

    private fun effectiveViewer(room: StoryRoomEntity?): StoryReader? {
        room ?: return null
        return if (room.isDirectorParticipation() || (room.perspectiveMode == "DIRECTOR" && room.allowsDirector())) {
            StoryReader.Director
        } else {
            StoryReader.Player
        }
    }

    private data class RoomProjectionBundle(
        val viewer: StoryReader,
        val snapshot: StoryRoomSnapshot?,
        val live: StoryOrchestratorLiveState,
        val limit: Int?,
    )

    private data class ComposerInputs(
        val mode: TheaterComposerMode,
        val draft: String,
        val targets: Set<String>,
        val cue: String?,
        val settleWorldEffects: Boolean,
        val queuedSyncActions: List<TheaterQueuedSyncAction> = emptyList(),
        val inputModeOverride: StoryPlayerInputMode? = null,
        val narratorAutoRelayOverride: Boolean? = null,
    )

    private data class LibraryInputs(
        val characters: List<CharacterCardEntity>,
        val scenes: List<StorySceneAssetEntity>,
        val personas: List<PlayerPersonaEntity>,
        val lorebooks: List<LorebookEntity>,
        val defaultModels: StoryDefaultModels,
        val agents: List<AgentEntity>,
    )

    companion object {
        private const val DRAFT_PERSIST_DEBOUNCE_MS = 300L

        fun factory(application: LegacyApplication, sessionId: String): ViewModelProvider.Factory =
            platformTheaterRoomViewModelFactory(application, sessionId)

        fun factory(host: TheaterHostDependencies, sessionId: String): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                TheaterRoomViewModel(
                    sessionId = sessionId,
                    catalog = host.catalog,
                    roomManager = host.roomManager,
                    snapshotService = host.snapshotService,
                    orchestrator = host.orchestrator,
                    roomDao = host.roomDao,
                    artifactDao = host.artifactDao,
                    loadAgents = host.loadAgents,
                    defaultModelsFlow = host.defaultModelStore.state,
                    backgroundStatusFlow = host.backgroundStatusFlow,
                    onRetryBackgroundTasks = host.onRetryBackgroundTasks,
                    onEnsureLoreIndexed = host.onEnsureLoreIndexed,
                    externalKnowledgeService = host.externalKnowledgeService,
                    draftStore = host.draftStore,
                    persistScope = host.draftPersistScope,
                    studioActions = host.studioActions,
                )
            }
        }
    }
}

internal expect fun platformTheaterRoomViewModelFactory(
    application: LegacyApplication,
    sessionId: String,
): ViewModelProvider.Factory
