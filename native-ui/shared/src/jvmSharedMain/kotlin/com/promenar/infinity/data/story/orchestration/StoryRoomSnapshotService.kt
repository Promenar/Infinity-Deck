package com.promenar.infinity.data.story.orchestration

import com.promenar.infinity.data.local.db.runInDatabaseTransaction
import com.promenar.infinity.data.story.external.StoryExternalKnowledgeService
import com.promenar.infinity.data.story.external.StoryExternalMountDiagnostic
import com.promenar.infinity.data.local.db.InfinityDatabase
import com.promenar.infinity.data.local.db.entity.MessageEntity
import com.promenar.infinity.data.local.db.entity.SessionEntity
import com.promenar.infinity.data.story.access.*
import com.promenar.infinity.data.story.catalog.*
import com.promenar.infinity.data.story.context.StoryDiceLogItem
import com.promenar.infinity.data.story.context.StoryDiceProjection
import com.promenar.infinity.data.story.relation.StoryRelationEdge
import com.promenar.infinity.data.story.relation.StoryRelationService
import com.promenar.infinity.data.story.context.StoryContextBudgetResolver
import com.promenar.infinity.data.story.context.StoryContextBudgetSummary
import com.promenar.infinity.data.story.context.StoryContextUsageEstimator
import com.promenar.infinity.data.story.context.StoryContextUsageSummary
import com.promenar.infinity.data.story.graph.StoryGraphProjection
import com.promenar.infinity.data.story.lore.StoryLoreEmbeddingService
import com.promenar.infinity.data.story.lore.StoryLoreIndexStatus
import com.promenar.infinity.data.story.retrieval.StoryArtifactKind
import com.promenar.infinity.data.story.retrieval.StoryRetrievalService
import com.promenar.infinity.data.story.retrieval.StorySummary
import com.promenar.infinity.data.story.graph.StoryGraphService
import com.promenar.infinity.data.story.lore.LorebookCodec
import com.promenar.infinity.data.story.lore.LorebookFormat
import com.promenar.infinity.data.story.lore.StoryJson
import com.promenar.infinity.data.story.state.*
import com.promenar.infinity.data.story.storage.*
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import kotlinx.serialization.json.*
import java.io.File
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference

data class StoryRoomOverviewItem(
    val sessionId: String,
    val title: String,
    val participants: List<StoryParticipantPreview>,
    val perspectiveMode: String,
    val spoilerLocked: Boolean,
    val messagePreview: String?,
    val updatedAt: Long,
    val schedulingMode: String = "MANUAL",
    val hasGuestAgent: Boolean = false,
    val lorebooks: List<StoryRoomLorebookInfo> = emptyList(),
    val presentCount: Int = participants.size,
    val absentCount: Int = 0,
    val roomModelId: String? = null,
    val backdropMedia: List<StoryRoomBackdropItem> = emptyList(),
    val isGenerating: Boolean = false,
    val activeStage: StoryLiveStage? = null,
    val activeRetryAttempt: Int = 0,
    val activeRetryMaxAttempts: Int = 0,
    val participationMode: StoryParticipationMode = StoryParticipationMode.ROLEPLAY,
)

data class StoryRoomLorebookInfo(
    val bindingId: String,
    val sourceLorebookId: String?,
    val title: String,
    val entryCount: Int = 0,
    val bindingRevision: Long = 1L,
    val sourceExists: Boolean = false,
    val indexedEntryCount: Int = 0,
    val semanticStatus: StoryBackgroundStageState = StoryBackgroundStageState.IDLE,
    val semanticError: String? = null,
)

data class StoryParticipantPreview(
    val id: String, val name: String, val kind: String,
    val avatarPath: String?, val avatarIcon: String?, val avatarColor: String?,
)

data class StorySpeechOverride(val speechModelId: String?, val voiceId: String?)

sealed interface StoryTimelineItem {
    val createdAt: Long

    data class Visible(
        val messageId: String,
        val parentMessageId: String?,
        val authorKind: String,
        val participantId: String?,
        val authorName: String,
        val avatarPath: String?,
        val avatarIcon: String?,
        val avatarColor: String?,
        val content: String,
        val privateAudienceNames: List<String>?,
        override val createdAt: Long,
        val diceRolls: List<StoryDiceRollEntity>,
        val speechOverride: StorySpeechOverride?,
        val siblingMessageIds: List<String>,
        val canReroll: Boolean,
        val hiddenDiceCount: Int = 0,
        val presenceEvents: List<StoryPresenceEvent> = emptyList(),
        val expressionMood: String? = null,
        val orderedBranchMessageIds: List<String> = emptyList(),
        val branchIndex: Int = 0,
        val branchCount: Int = 1,
        val retrievalTrace: StoryRetrievalTrace? = null,
        val canDelete: Boolean = false,
        val canEdit: Boolean = false,
        val canRegenerate: Boolean = canReroll,
        val canSettleWorldEffects: Boolean = false,
        val syncGroupId: String? = null,
        val syncSegments: List<StorySyncSegmentSnapshot> = emptyList(),
        val sourceIntent: String? = null,
        val sourceChoiceLabel: String? = null,
    ) : StoryTimelineItem

    data class HiddenPrivateEvent(
        val participantNames: List<String>,
        override val createdAt: Long,
        val hiddenDiceCount: Int = 0,
    ) : StoryTimelineItem
}

data class StoryRoomSnapshot(
    val room: StoryRoomEntity,
    val session: SessionEntity,
    val participants: List<SessionParticipantEntity>,
    val lorebooks: List<SessionLorebookEntity>,
    val timeline: List<StoryTimelineItem>,
    val stateBoard: StoryProjectedStateBoard,
    val graph: StoryGraphProjection,
    val hasStoryTurns: Boolean = false,
    val lorebookInfos: List<StoryRoomLorebookInfo> = emptyList(),
    val actorMoods: Map<String, String> = emptyMap(),
    val effectivePortraitDisplayMode: StoryPortraitDisplayMode = StoryPortraitDisplayMode.AMBIENT,
    val roomConfig: StoryRoomConfig = StoryRoomConfig(),
    val scenario: StoryRoomScenario = StoryRoomScenario(),
    val contextBudget: StoryContextBudgetSummary = StoryContextBudgetResolver.resolve(null),
    val quickChoiceItems: List<StoryQuickChoice> = emptyList(),
    val quickChoices: List<String> = quickChoiceItems.map { it.label },
    val activeSummary: StorySummary? = null,
    val externalMountDiagnostics: List<StoryExternalMountDiagnostic> = emptyList(),
    val totalTimelineCount: Int = timeline.size,
    val hasOlderTimeline: Boolean = false,
    val contextUsage: StoryContextUsageSummary = StoryContextUsageSummary(
        0, contextBudget.modelContextLength, roomConfig.autoCompactionThreshold,
        roomConfig.keepRecentMessages, roomConfig.ragTopK, false, emptyList(),
    ),
    val diceLog: List<StoryDiceLogItem> = emptyList(),
    val hiddenDiceCount: Int = 0,
    val bookmarks: List<StoryChapterBookmarkItem> = emptyList(),
    val relations: List<StoryRelationEdge> = emptyList(),
    val studioSessionId: String? = room.studioSessionId,
    val studioSessionTitle: String? = null,
    val studioAgentId: String? = null,
    val studioConfig: StoryRoomStudioConfig = roomConfig.studio,
    val scenes: List<SessionSceneAssetEntity> = emptyList(),
    val activeSceneBindingId: String? = room.activeSceneBindingId,
    val stageMediaByAnchor: Map<String, List<StoryStageMediaPayload>> = emptyMap(),
    val allStageMedia: List<StoryStageMediaPayload> = emptyList(),
    val mediaSuggestionsByAnchor: Map<String, StoryMediaSuggestionPayload> = emptyMap(),
    val participationMode: StoryParticipationMode = roomConfig.participationMode,
    val narrativeStyle: StoryNarrativeStyle = roomConfig.narrativeStyle,
    val isDirectorParticipation: Boolean = participationMode == StoryParticipationMode.DIRECTOR,
    val sceneCastMap: Map<String, List<String>> = roomConfig.sceneCastMap,
    val castProposalsByAnchor: Map<String, List<StoryCastProposalPayload>> = emptyMap(),
    val activeSceneViewId: String? = null,
    val effectiveSceneBackdropMode: StorySceneBackdropMode = roomConfig.sceneBackdropModeOverride ?: StorySceneBackdropMode.FULLSCREEN,
    val effectiveSceneScrimLevel: StorySceneScrimLevel = roomConfig.sceneScrimLevelOverride ?: StorySceneScrimLevel.BALANCED,
    val effectiveOpaquePortraitScenePolicy: StoryOpaquePortraitScenePolicy =
        roomConfig.opaquePortraitScenePolicyOverride ?: StoryOpaquePortraitScenePolicy.SCENE_FIRST,
    val activeSceneImageExists: Boolean = false,
)

internal data class StoryRoomSnapshotWindow(val limit: Int, val snapshot: StoryRoomSnapshot?)

class StoryRoomSnapshotService(
    private val db: InfinityDatabase,
    private val access: StoryAccessPolicy = StoryAccessPolicy(db),
    private val graph: StoryGraphService = StoryGraphService(db),
    private val liveState: Flow<StoryOrchestratorLiveState> = flowOf(StoryOrchestratorLiveState()),
    private val defaultModels: Flow<StoryDefaultModels> = flowOf(StoryDefaultModels()),
    private val loreIndex: StoryLoreEmbeddingService? = null,
    private val gateway: StoryLlmGateway? = null,
    private val modelChanges: Flow<Long> = flowOf(0L),
    private val externalKnowledgeService: StoryExternalKnowledgeService = StoryExternalKnowledgeService(db),
    private val catalog: StoryCatalogRepository? = null,
) {
    private val rooms = db.storyRoomDao()
    private val cards = db.characterCardDao()
    private val lorebookDao = db.lorebookDao()
    private val artifacts = db.storyArtifactDao()
    private val store = StoryRunStore(db, access, System::currentTimeMillis)
    private val retrieval = StoryRetrievalService(db)
    private val diceProjection = StoryDiceProjection(db)
    private val relationService = StoryRelationService(db)
    private val contextUsage = StoryContextUsageEstimator(db, access, graph)
    private val fingerprint = StoryRoomSnapshotFingerprint(db)
    private val indexStatus = loreIndex?.status ?: flowOf(emptyMap())
    private val emptyGraph = StoryGraphProjection(emptyList(), emptyList(), emptyList())
    private val maintenanceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val portraitBackfillScheduled = AtomicBoolean(false)
    private val activePortraitBackfill = AtomicReference<Job?>(null)
    private data class WindowKey(val sessionId: String, val viewer: StoryReader, val limit: Int)
    private val snapshotCache = LinkedHashMap<WindowKey, CachedSnapshot>(6, 0.75f, true)
    private fun cachedWindow(key: WindowKey): CachedSnapshot? = synchronized(snapshotCache) { snapshotCache[key] }
    private fun cacheWindow(key: WindowKey, value: CachedSnapshot?): Unit = synchronized(snapshotCache) {
        if (value == null) snapshotCache.remove(key) else snapshotCache[key] = value
        if (snapshotCache.size > 6) snapshotCache.remove(snapshotCache.keys.first())
    }

    private fun schedulePortraitBackfill() {
        val repo = catalog ?: return
        if (!portraitBackfillScheduled.compareAndSet(false, true)) return
        val job = maintenanceScope.launch {
            try {
                repo.ensureRoomPortraitsBackfilled()
            } catch (cancelled: CancellationException) {
                portraitBackfillScheduled.set(false)
                throw cancelled
            } catch (_: Exception) {
                portraitBackfillScheduled.set(false)
            }
        }
        activePortraitBackfill.set(job)
    }

    private fun scheduleLoreIndex(sessionId: String) {
        val index = loreIndex ?: return
        maintenanceScope.launch {
            runCatching { index.ensureIndexed(sessionId) }
        }
    }

    internal suspend fun awaitPortraitBackfillForTesting() {
        activePortraitBackfill.get()?.join()
    }

    fun observeRoomsOverview(): Flow<List<StoryRoomOverviewItem>> =
        db.invalidationTracker.createFlow(
            "story_rooms", "sessions", "session_participants", "session_lorebooks", "lorebooks", "messages", "character_cards", "session_scene_assets", "story_artifacts",
        )
            .combine(indexStatus) { _, indexes ->
                db.runInDatabaseTransaction {
                    // 单一失效信号触发整份事务快照，避免合并多个异步表值时混入上一次授权。
                    val sessions = rooms.listTheaterSessions()
                    val cardPortraits = mutableMapOf<String, StoryPortraitManifest>()
                    sessions.mapNotNull { session ->
                        val room = rooms.getRoom(session.id) ?: return@mapNotNull null
                        val viewer = if (room.perspectiveMode == "DIRECTOR" && room.allowsDirector()) {
                            StoryReader.Director
                        } else StoryReader.Player
                        val scope = access.openScope(session.id, viewer, StoryReader.Player)
                        val scenes = db.storySceneAssetDao().listRoomScenes(session.id)
                        val activeScene = db.resolveStoryScene(scope, scenes)
                        val cast = scope.participants.values.filter { it.isActiveOnBranch() }.map { it.withoutHostProfile() }
                        val availableCast = cast.filter { it.presence == "PRESENT" }
                        val bindings = rooms.getLorebookBindings(session.id).mapNotNull { it.forViewer(scope) }
                        val missingCards = cast.mapNotNull { it.characterCardId }.distinct().filterNot(cardPortraits::containsKey)
                        val loadedCards = missingCards.chunked(500).flatMap { cards.getByIds(it) }.associateBy { it.id }
                        missingCards.forEach { id ->
                            cardPortraits[id] = loadedCards[id]?.portraitManifest() ?: StoryPortraitManifest()
                        }
                        StoryRoomOverviewItem(session.id, session.title, availableCast
                            .map { actor ->
                                val snapshot = actor.snapshot()
                                StoryParticipantPreview(actor.id, actor.displayName, actor.kind, actor.avatarPath,
                                    snapshot.avatarIcon, snapshot.avatarColor)
                            }, room.perspectiveMode, room.spoilerLocked && !room.allowsDirector(),
                            visiblePreview(scope)?.take(180), maxOf(room.updatedAt, session.updatedAt),
                            schedulingMode = room.schedulingMode,
                            hasGuestAgent = availableCast.any { it.sourceAgentId != null },
                            lorebooks = bindings.mapNotNull { it.info(indexes[session.id]?.get(it.id), viewer) },
                            presentCount = availableCast.size,
                            absentCount = cast.count { it.presence == "ABSENT" },
                            roomModelId = session.modelId?.takeIf(String::isNotBlank),
                            participationMode = room.participationMode(),
                            backdropMedia = resolveStoryRoomBackdrop(scope, scenes, activeScene.sceneBindingId, activeScene.viewId) { cardId ->
                                cardPortraits[cardId]
                            },
                        )
                    }
                }
            }.combine(
                liveState.map { live ->
                    val publicStage = live.stage.takeIf { live.stageAudienceJson == null }
                    val publicRetryAttempt = live.retryAttempt.takeIf { live.stageAudienceJson == null } ?: 0
                    val publicRetryMax = live.retryMaxAttempts.takeIf { live.stageAudienceJson == null } ?: 0
                    OverviewLiveActivity(
                        sessionId = live.activeSessionId,
                        stage = publicStage,
                        retryAttempt = publicRetryAttempt,
                        retryMaxAttempts = publicRetryMax,
                    )
                }.distinctUntilChanged(),
            ) { overview, activity ->
                overview.map { item ->
                    val active = item.sessionId == activity.sessionId
                    item.copy(
                        isGenerating = active,
                        activeStage = if (active) activity.stage else null,
                        activeRetryAttempt = if (active) activity.retryAttempt else 0,
                        activeRetryMaxAttempts = if (active) activity.retryMaxAttempts else 0,
                    )
                }
            }.onStart { schedulePortraitBackfill() }.distinctUntilChanged().flowOn(Dispatchers.IO)

    fun observeRoomSnapshot(sessionId: String, viewer: StoryReader): Flow<StoryRoomSnapshot?> =
        observeRoomSnapshot(sessionId, viewer, flowOf(Int.MAX_VALUE))

    fun observeRoomSnapshot(
        sessionId: String, viewer: StoryReader, timelineWindowLimit: Flow<Int>,
    ): Flow<StoryRoomSnapshot?> =
        observeRoomSnapshotWindow(sessionId, viewer, timelineWindowLimit, progressive = false)
            .map { it.snapshot }.distinctUntilChanged()

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    internal fun observeRoomSnapshotWindow(
        sessionId: String,
        viewer: StoryReader,
        timelineLimit: Flow<Int>,
        progressive: Boolean = false,
    ): Flow<StoryRoomSnapshotWindow> = flow {
        // 当前订阅可复用不同窗口的上下文估算；跨订阅按房间、视角和窗口严格隔离。
        val previousRef = AtomicReference<CachedSnapshot?>(null)
        val signals = db.invalidationTracker.createFlow(
            "story_rooms", "sessions", "session_participants", "session_lorebooks", "lorebooks", "messages",
            "session_scene_assets", "story_turn_commits", "story_dice_rolls", "story_state_board_versions", "story_artifacts", "story_artifact_sources",
            "workspace_files", "kg_collections", "kg_collection_members", "kg_folder_settings",
            "vectors", "kg_evidence", "kg_edge_mentions", "kg_nodes", "kg_edges",
        )
        val inputsFlow = combine(
            signals.combine(liveState.map { it.branchPreview?.takeIf { p -> p.sessionId == sessionId } }
                .distinctUntilChanged()) { _, preview -> preview },
            defaultModels.distinctUntilChanged(),
            modelChanges.onEach { scheduleLoreIndex(sessionId) },
            indexStatus.map { it[sessionId].orEmpty() }.distinctUntilChanged(),
            timelineLimit.map { it.coerceAtLeast(0) }.distinctUntilChanged(),
        ) { preview, defaults, modelRevision, indexes, limit ->
            SnapshotInputs(defaults, indexes, limit, modelRevision, preview)
        }
        if (!progressive) {
            inputsFlow.collect { inputs ->
                val windowKey = WindowKey(sessionId, viewer, inputs.limit)
                val cachedCandidate = cachedWindow(windowKey) ?: previousRef.get()
                val next = db.runInDatabaseTransaction {
                    val room = rooms.getRoom(sessionId) ?: return@runInDatabaseTransaction null
                    val session = rooms.getSession(sessionId) ?: return@runInDatabaseTransaction null
                    val cast = rooms.getParticipants(sessionId)
                    if (!canView(room, cast, viewer)) return@runInDatabaseTransaction null

                    // 提交后的头修订在同一事务内使预览失效，运行态清除稍晚到达时也直接投影新分支。
                    val preview = inputs.branchPreview?.takeIf { it.baseHeadRevision == room.headRevision }
                    val currentInputs = inputs.copy(branchPreview = preview)
                    val contextLength = gateway?.let { it.modelContextLength(it.resolveModelId(session.modelId)) }
                    val rawExternal = room.playerSnapshot().roomConfig.externalKnowledge
                    val mounts = rawExternal.takeIf { it.enabled && (viewer == StoryReader.Director || !room.spoilerLocked) }
                    val cached = cachedCandidate
                    val roomFingerprint = if (cached != null) fingerprint.roomRows(sessionId, rawExternal.takeIf { it.enabled }) else null
                    fun key(rows: String) = SnapshotKey(room, session, cast, viewer, currentInputs, contextLength, rows)
                    val candidateKey = roomFingerprint?.let(::key)
                    if (cached != null && cached.key == candidateKey &&
                        cached.windowFingerprint == fingerprint.windowRows(sessionId, cached.anchors)
                    ) return@runInDatabaseTransaction cached

                    val baseScope = access.openScope(sessionId, viewer, StoryReader.Player)
                    val effectiveScope = if (preview != null &&
                        (preview.baseMessageId == null || preview.baseMessageId in baseScope.activeAncestorIds)
                    ) store.scopeFromParent(baseScope, preview.baseMessageId) else baseScope
                    val cachedUsage = cached?.snapshot?.contextUsage?.takeIf {
                        cached.key.copy(inputs = cached.key.inputs.copy(limit = inputs.limit)) == candidateKey
                    }
                    val (snapshot, anchors) = projectSnapshot(effectiveScope, baseScope, session, currentInputs,
                        contextLength, mounts, cachedUsage, includeL1 = true)
                    CachedSnapshot(key(roomFingerprint ?: fingerprint.roomRows(sessionId, rawExternal.takeIf { it.enabled })),
                        fingerprint.windowRows(sessionId, anchors), anchors, snapshot)
                }
                previousRef.set(next)
                cacheWindow(windowKey, next)
                emit(StoryRoomSnapshotWindow(inputs.limit, next?.snapshot))
            }
        } else {
            emitAll(inputsFlow.transformLatest { inputs ->
                val windowKey = WindowKey(sessionId, viewer, inputs.limit)
                val cachedCandidate = cachedWindow(windowKey) ?: previousRef.get()
                val l0Outcome = db.runInDatabaseTransaction {
                    val room = rooms.getRoom(sessionId) ?: return@runInDatabaseTransaction L0Outcome.Gone
                    val session = rooms.getSession(sessionId) ?: return@runInDatabaseTransaction L0Outcome.Gone
                    val cast = rooms.getParticipants(sessionId)
                    if (!canView(room, cast, viewer)) return@runInDatabaseTransaction L0Outcome.Gone

                    val preview = inputs.branchPreview?.takeIf { it.baseHeadRevision == room.headRevision }
                    val currentInputs = inputs.copy(branchPreview = preview)
                    val contextLength = gateway?.let { it.modelContextLength(it.resolveModelId(session.modelId)) }
                    val rawExternal = room.playerSnapshot().roomConfig.externalKnowledge
                    val mounts = rawExternal.takeIf { it.enabled && (viewer == StoryReader.Director || !room.spoilerLocked) }
                    val cached = cachedCandidate
                    val roomFingerprint = if (cached != null) fingerprint.roomRows(sessionId, rawExternal.takeIf { it.enabled }) else null
                    fun key(rows: String) = SnapshotKey(room, session, cast, viewer, currentInputs, contextLength, rows)
                    val candidateKey = roomFingerprint?.let(::key)
                    if (cached != null && cached.key == candidateKey &&
                        cached.windowFingerprint == fingerprint.windowRows(sessionId, cached.anchors)
                    ) return@runInDatabaseTransaction L0Outcome.CacheHit(cached)

                    val baseScope = access.openScope(sessionId, viewer, StoryReader.Player)
                    val effectiveScope = if (preview != null &&
                        (preview.baseMessageId == null || preview.baseMessageId in baseScope.activeAncestorIds)
                    ) store.scopeFromParent(baseScope, preview.baseMessageId) else baseScope
                    val cachedUsage = cached?.snapshot?.contextUsage?.takeIf {
                        cached.key.copy(inputs = cached.key.inputs.copy(limit = inputs.limit)) == candidateKey
                    }
                    // L0 优先投影核心舞台（当前场景/立绘/窗口消息/状态板），跳过重型 10 表指纹、图谱、外部挂载与上下文用量估算。
                    val (l0Snapshot, anchors) = projectSnapshot(effectiveScope, baseScope, session, currentInputs,
                        contextLength, mounts, cachedUsage, includeL1 = false)
                    L0Outcome.CoreReady(
                        room = room,
                        session = session,
                        cast = cast,
                        effectiveScope = effectiveScope,
                        currentInputs = currentInputs,
                        contextLength = contextLength,
                        rawExternal = rawExternal,
                        mounts = mounts,
                        snapshot = l0Snapshot,
                        anchors = anchors,
                        cachedUsage = cachedUsage,
                        roomFingerprint = roomFingerprint,
                    )
                }
                when (l0Outcome) {
                    L0Outcome.Gone -> {
                        previousRef.set(null)
                        cacheWindow(windowKey, null)
                        emit(StoryRoomSnapshotWindow(inputs.limit, null))
                    }
                    is L0Outcome.CacheHit -> {
                        previousRef.set(l0Outcome.cached)
                        cacheWindow(windowKey, l0Outcome.cached)
                        emit(StoryRoomSnapshotWindow(inputs.limit, l0Outcome.cached.snapshot))
                    }
                    is L0Outcome.CoreReady -> {
                        emit(StoryRoomSnapshotWindow(inputs.limit, l0Outcome.snapshot))
                        // L1 异步补齐重型上下文用量、10 表指纹、图谱与外部挂载诊断；若期间房间变更由 transformLatest 自动取消。
                        val director = viewer == StoryReader.Director
                        val enriched = db.runInDatabaseTransaction {
                            val liveRoom = rooms.getRoom(sessionId) ?: return@runInDatabaseTransaction null
                            if (liveRoom.headRevision != l0Outcome.room.headRevision ||
                                liveRoom.policyRevision != l0Outcome.room.policyRevision
                            ) return@runInDatabaseTransaction null
                            val l1Graph = if (l0Outcome.snapshot.roomConfig.graphEnabled) {
                                projectGraph(l0Outcome.effectiveScope)
                            } else emptyGraph
                            val l1Mounts = l0Outcome.mounts?.let {
                                externalKnowledgeService.inspectRoomMounts(it, director, l0Outcome.effectiveScope.room.spoilerLocked)
                            }.orEmpty()
                            val l1Usage = l0Outcome.cachedUsage ?: contextUsage.estimate(
                                access.withSpeaker(l0Outcome.effectiveScope, StoryReader.Player, null),
                                l0Outcome.session.modelId,
                                gateway,
                            )
                            val fullSnapshot = l0Outcome.snapshot.copy(
                                graph = l1Graph,
                                externalMountDiagnostics = l1Mounts,
                                contextUsage = l1Usage,
                            )
                            val rowsFingerprint = l0Outcome.roomFingerprint
                                ?: fingerprint.roomRows(sessionId, l0Outcome.rawExternal.takeIf { it.enabled })
                            val fullKey = SnapshotKey(
                                l0Outcome.room, l0Outcome.session, l0Outcome.cast, viewer,
                                l0Outcome.currentInputs, l0Outcome.contextLength, rowsFingerprint,
                            )
                            CachedSnapshot(
                                fullKey,
                                fingerprint.windowRows(sessionId, l0Outcome.anchors),
                                l0Outcome.anchors,
                                fullSnapshot,
                            )
                        }
                        if (enriched != null) {
                            previousRef.set(enriched)
                            cacheWindow(windowKey, enriched)
                            emit(StoryRoomSnapshotWindow(inputs.limit, enriched.snapshot))
                        }
                    }
                }
            })
        }
    }.onStart {
        schedulePortraitBackfill()
        scheduleLoreIndex(sessionId)
    }.distinctUntilChanged().flowOn(Dispatchers.IO)

    private sealed interface L0Outcome {
        data object Gone : L0Outcome
        data class CacheHit(val cached: CachedSnapshot) : L0Outcome
        data class CoreReady(
            val room: StoryRoomEntity,
            val session: SessionEntity,
            val cast: List<SessionParticipantEntity>,
            val effectiveScope: StoryScope,
            val currentInputs: SnapshotInputs,
            val contextLength: Int?,
            val rawExternal: StoryExternalKnowledgeConfig,
            val mounts: StoryExternalKnowledgeConfig?,
            val snapshot: StoryRoomSnapshot,
            val anchors: StoryRoomWindowAnchors,
            val cachedUsage: StoryContextUsageSummary?,
            val roomFingerprint: String?,
        ) : L0Outcome
    }

    private suspend fun projectSnapshot(
        scope: StoryScope,
        baseScope: StoryScope,
        session: SessionEntity,
        inputs: SnapshotInputs,
        contextLength: Int?,
        mounts: StoryExternalKnowledgeConfig?,
        cachedUsage: StoryContextUsageSummary?,
        includeL1: Boolean = true,
    ): Pair<StoryRoomSnapshot, StoryRoomWindowAnchors> {
        val sessionId = scope.sessionId
        val viewer = scope.viewer
        val all = rooms.getMessages(sessionId)
        val initialAnchors = artifacts.getStateVersions(sessionId)
            .filter { it.source == "INITIAL" }.mapTo(hashSetOf()) { it.anchorMessageId }
        fun canRead(branch: StoryScope, row: MessageEntity) =
            branch.knows(row, viewer) && branch.access.isVisibleToReader(row.visibleToJson, viewer)
        val readable = all.filter { canRead(scope, it) }
        val readableIds = readable.mapTo(hashSetOf()) { it.id }
        val visibleIds = readable.filter { it.content.isNotBlank() }
            .mapTo(hashSetOf()) { it.id }
        val rowsById = all.associateBy { it.id }
        val groups = StorySyncGroups(all)
        val readableGroupRows = mutableMapOf<String, List<MessageEntity>>()
        fun readableRows(group: StorySyncGroup): List<MessageEntity> = readableGroupRows.getOrPut(group.id) {
            val touchesActive = group.messages.any { it.id in scope.activeAncestorIds }
            group.messages.filter { it.id in readableIds && (!touchesActive || it.id in scope.activeAncestorIds) }
        }
        fun visibleRows(group: StorySyncGroup) = readableRows(group).filter { it.id in visibleIds }
        fun representative(message: MessageEntity): MessageEntity? {
            val group = groups[message]
            return if (group == null) message.takeIf { it.id in visibleIds } else visibleRows(group).firstOrNull()
        }

        val visibleParents = mutableMapOf<String, String?>()
        fun visibleParent(message: MessageEntity): String? {
            var parent = (groups[message]?.root ?: message).parentMessageId
            val skipped = mutableSetOf<String>()
            while (parent != null) {
                if (parent in visibleParents) {
                    parent = visibleParents[parent]
                    break
                }
                if (!skipped.add(parent)) return null
                val row = rowsById[parent] ?: return null
                val visible = representative(row)
                if (visible != null) {
                    parent = visible.id
                    break
                }
                parent = (groups[row]?.root ?: row).parentMessageId
            }
            // 不缓存可见代表本身，后续调用仍需要解析其父级。
            val resolved = parent
            skipped.forEach { id ->
                if (rowsById[id]?.let(::representative) == null) visibleParents[id] = resolved
            }
            return resolved
        }

        val representatives = all.mapNotNull(::representative).distinctBy { it.id }
        fun branchParent(message: MessageEntity) = (groups[message]?.root ?: message).parentMessageId
        // 时间线可跨过隐藏节点显示公开内容，分叉入口须共享实际父节点。
        val siblings = representatives.groupBy(::branchParent)
        val candidates = scope.activeChain.mapNotNull { row ->
            if (groups[row] == null) row.takeIf { scope.isTimelineCandidate(it, it.id in visibleIds) } else representative(row)
        }.distinctBy { it.id }
        val window = candidates.takeLast(inputs.limit)
        fun windowMembers(message: MessageEntity): List<MessageEntity> =
            groups[message]?.let(::visibleRows) ?: listOf(message)
        val windowMemberRows = window.flatMap(::windowMembers)
        val effectTargets = mutableMapOf<String, String>()
        val windowSet = windowMemberRows.mapTo(hashSetOf()) { it.id }
        val pendingEffects = mutableListOf<String>()
        var lastPublic: String? = null
        for (message in scope.activeChain) {
            if (message.visibleToJson != null) continue
            if (message.content.isBlank() && message.storyAuthorKind == "GM") pendingEffects += message.id
            if (message.id in visibleIds) {
                if (message.id in windowSet) pendingEffects.forEach { effectTargets[it] = message.id }
                pendingEffects.clear()
                lastPublic = message.id
            }
        }
        lastPublic?.takeIf { it in windowSet }?.let { target -> pendingEffects.forEach { effectTargets[it] = target } }
        val anchors = StoryRoomWindowAnchors(
            windowMemberRows.map { it.id } + effectTargets.keys,
            windowMemberRows.mapNotNull { it.id.takeIf(visibleIds::contains) },
        )
        val rolls = anchors.timeline.chunked(STORY_WINDOW_QUERY_BATCH_SIZE)
            .flatMap { artifacts.getWindowDiceRolls(sessionId, it) }
            .filterNot { viewer == StoryReader.Player && it.visibleToJson != null && it.anchorMessageId in effectTargets }
            .groupBy { effectTargets[it.anchorMessageId] ?: it.anchorMessageId }
        val commits = anchors.visible.chunked(STORY_WINDOW_QUERY_BATCH_SIZE)
            .flatMap { artifacts.getWindowTurnCommits(sessionId, it) }.associateBy { it.messageId }
        val traceByMessage = anchors.visible.chunked(STORY_WINDOW_QUERY_BATCH_SIZE)
            .flatMap { artifacts.getWindowArtifacts(sessionId, StoryArtifactKind.RETRIEVAL_TRACE.name, it) }
            .filter { scope.access.isVisibleToReader(it.visibleToJson, viewer) }
            .mapNotNull { row -> runCatching {
                row.anchorMessageId to Json.decodeFromString<StoryRetrievalTraceViews>(row.payloadJson)
            }.getOrNull() }.toMap()

        val windowIds = anchors.timeline.toHashSet()
        val presenceArtifacts = artifacts.getArtifacts(sessionId, "PRESENCE_EVENT")
        val presenceHistory = StoryPresenceHistory(scope.activeChain, presenceArtifacts)
        val presenceEvents = presenceArtifacts.filter {
            it.anchorMessageId in windowIds && it.isPublicHostPresence(rowsById[it.anchorMessageId])
        }.groupBy({ effectTargets[it.anchorMessageId] ?: it.anchorMessageId }, { row ->
            row.decodePresenceEvent()?.copy(operatorName = STORY_HOST_DISPLAY_NAME)
        })
        val expressionHistory = StoryExpressionHistory(scope.activeChain,
            artifacts.getArtifacts(sessionId, EXPRESSION_EVENT_KIND), scope.access, viewer)
        val player = scope.room.playerSnapshot()
        val director = viewer == StoryReader.Director
        val rawExternal = player.roomConfig.externalKnowledge
        val config = player.roomConfig.copy(externalKnowledge = rawExternal.forViewer(director, scope.room.spoilerLocked))
        val backstage = director || viewer == StoryReader.Gm
        val canOperateSync = viewer == StoryReader.Player || director
        fun seesWholeGroup(group: StorySyncGroup) = canOperateSync && visibleRows(group).size == group.messages.size
        fun readsWholeGroup(group: StorySyncGroup) = canOperateSync && readableRows(group).size == group.messages.size
        fun canSwitch(message: MessageEntity): Boolean = when {
            StorySyncTurnCodec.isTagged(message.turnContext) -> groups[message]?.let(::readsWholeGroup) == true
            StorySyncTurnCodec.isReply(message.turnContext) -> groups.replyGroup(message)?.let(::readsWholeGroup) == true
            else -> true
        }
        val timeline = window.map { message ->
            val group = groups[message]
            val members = windowMembers(message)
            val parent = visibleParent(message)
            val branchParentId = branchParent(message)
            val branchParent = rowsById[branchParentId]
            val parentAllowsBranch = branchParent == null || !StorySyncTurnCodec.isSyncMessage(branchParent.turnContext) ||
                groups.continuationGroup(branchParent)?.let(::readsWholeGroup) == true
            val canSwitchMessage = parentAllowsBranch && canSwitch(message)
            val branches = siblings[branchParentId].orEmpty().filter { sibling ->
                sibling.id == message.id || (canSwitchMessage && canSwitch(sibling))
            }
            val item = timelineItem(
                scope, message, visibleIds, parent, branches,
                members.flatMap { rolls[it.id].orEmpty() },
                commits[message.id], members.flatMap { presenceEvents[it.id].orEmpty() }.filterNotNull().sortedBy { it.participantId },
                presenceHistory, inputs.defaults.speechModelId,
                message.storyParticipantId?.let { expressionHistory.moodAtMessage(message.id, it) },
                traceByMessage[message.id]?.let {
                    (if (backstage) it.directorTrace else it.publicTrace)
                        .forExternalViewer(rawExternal.enabled, backstage)
                },
                initialAnchor = (group?.root?.id ?: message.id) in initialAnchors,
                branchSortAnchor = { groups[it]?.root ?: it },
            )
            if (group != null && item is StoryTimelineItem.Visible) {
                val author = members.firstOrNull { it.storyAuthorKind == "PLAYER" } ?: message
                val canManage = seesWholeGroup(group) && group.root.parentMessageId != null && group.root.id !in initialAnchors
                val segments = members.map { row ->
                    val meta = checkNotNull(StorySyncTurnCodec.decode(row.turnContext))
                    val audience = scope.access.decode(row.visibleToJson)?.filterNot { it == "PLAYER" }?.sorted()
                    StorySyncSegmentSnapshot(row.id, checkNotNull(row.syncChannel), row.content, audience,
                        audience?.mapNotNull(scope::audienceDisplayName), meta.settleWorldEffects, meta.sourceIntent)
                }
                item.copy(
                    authorKind = checkNotNull(author.storyAuthorKind),
                    authorName = scope.authorDisplayName(author),
                    avatarPath = scope.room.playerAvatarPath.takeIf { author.storyAuthorKind == "PLAYER" },
                    content = segments.joinToString("\n\n") { it.content },
                    privateAudienceNames = segments.singleOrNull()?.audienceNames,
                    canReroll = false, canDelete = canManage, canEdit = canManage,
                    canRegenerate = canManage && members.any { it.storyAuthorKind == "PLAYER" },
                    canSettleWorldEffects = false,
                    syncGroupId = if (group.id == group.root.id && message.id != group.root.id) message.id else group.id,
                    syncSegments = segments,
                )
            } else item
        }
        val scenario = if (director) player.scenario else player.scenario.publicView()
        val rawHead = scope.activeChain.lastOrNull()
        val projectedHead = rawHead?.let { head ->
            val group = groups[head]
            when {
                group != null -> representative(head)?.id ?: visibleParent(head)
                head.id in visibleIds -> head.id
                StorySyncTurnCodec.isReply(head.turnContext) -> visibleParent(head)
                head.isManualStateAnchor() -> visibleParent(head)
                head.storyAuthorKind == "GM" && head.visibleToJson == null && head.content.isBlank() -> visibleParent(head)
                else -> null
            }
        }
        val presentedRoom = if (director) {
            if (scope !== baseScope || rawHead != null && groups[rawHead] != null) {
                scope.room.copy(activeHeadMessageId = projectedHead)
            } else scope.room
        }
        else scope.room.copy(
            activeHeadMessageId = projectedHead,
            headRevision = projectedHeadRevision(baseScope, viewer, baseScope.activeChain, groups, scope.headRevision),
            playerSnapshotJson = storySnapshotJson.encodeToString(player.copy(secretNotes = "", scenario = scenario, roomConfig = config)),
        )
        // 只在可读分支上沿用旧建议。当前分支上已有玩家行动时，不越过该行动向前查找。
        val head = scope.activeChain.lastOrNull { !it.isManualStateAnchor() && canRead(scope, it) }
        val choices = if (!scope.room.isDirectorParticipation() && config.quickChoicesEnabled && head != null && head.visibleToJson == null) {
            val byAnchor = artifacts.getArtifacts(sessionId, StoryArtifactKind.QUICK_CHOICES.name)
                .filter { it.visibleToJson == null }.groupBy { it.anchorMessageId }
            val candidate = scope.activeChain.asReversed().asSequence()
                .takeWhile { it.storyAuthorKind != "PLAYER" || !canRead(scope, it) }
                .filter { it.visibleToJson == null && it.storyAuthorKind in setOf("GM", "NARRATOR") && canRead(scope, it) }
                .firstNotNullOfOrNull { anchor -> byAnchor[anchor.id]?.firstOrNull() }
            candidate?.let { row ->
                // 旧建议也可能在后续公开锚点显示。该路径上的可见玩家子分支仍算已使用。
                val index = scope.chainOrder.getValue(row.anchorMessageId)
                val shownAt = scope.activeChain.drop(index).filter { it.visibleToJson == null && canRead(scope, it) }
                    .mapTo(hashSetOf()) { representative(it)?.id ?: visibleParent(it) }
                val used = representatives.any { it.storyAuthorKind == "PLAYER" && visibleParent(it) in shownAt }
                row.takeUnless { used }?.let { StoryQuickChoiceCodec.decode(it.payloadJson) }
            }.orEmpty()
        } else emptyList()
        val activeSummary = runCatching { retrieval.findSummary(scope) }.getOrNull()
        val bindings = rooms.getLorebookBindings(sessionId).mapNotNull { it.forViewer(scope) }
        val diceLog = diceProjection.project(scope)
        val bookmarks = artifacts.getArtifacts(sessionId, StoryArtifactKind.CHAPTER_BOOKMARK.name).mapNotNull { row ->
            val anchor = rooms.getMessage(sessionId, row.anchorMessageId) ?: return@mapNotNull null
            val branch = store.scopeAtMessage(scope, anchor)
            if (!canRead(branch, anchor) || !scope.access.isVisibleToReader(row.visibleToJson, viewer)) return@mapNotNull null
            val payload = runCatching { storySnapshotJson.decodeFromString<StoryChapterBookmarkPayload>(row.payloadJson) }.getOrNull()
                ?: return@mapNotNull null
            row.toChapterBookmark(payload, scope.activeAncestorIds, scope.activeHeadMessageId)
        }
        val studio = scope.room.studioSessionId?.let { db.sessionDao().getById(it) }
        val scenes = db.storySceneAssetDao().listRoomScenes(sessionId)
        // 舞台产物仅投影当前分支可读的消息锚点及对应可见范围。
        fun visibleMedia(row: StoryArtifactEntity): Boolean =
            row.anchorMessageId in scope.activeAncestorIds && row.anchorMessageId in readableIds &&
                scope.access.isVisibleToReader(row.visibleToJson, viewer)
        val stageMedia = artifacts.getArtifacts(sessionId, StoryArtifactKind.STAGE_MEDIA.name)
            .filter(::visibleMedia).mapNotNull { row ->
                StoryStageMediaCodec.decode(row.payloadJson)?.let { row.anchorMessageId to it }
            }.sortedWith(compareByDescending<Pair<String, StoryStageMediaPayload>> { it.second.createdAt }.thenBy { it.second.id })
        val suggestions = artifacts.getArtifacts(sessionId, StoryArtifactKind.MEDIA_SUGGESTION.name)
            .filter(::visibleMedia).mapNotNull { row ->
                val anchor = rowsById[row.anchorMessageId] ?: return@mapNotNull null
                val displayId = if (anchor.isPublicSilentHostAnchor()) {
                    effectTargets[anchor.id] ?: return@mapNotNull null
                } else anchor.id
                StoryMediaSuggestionCodec.decode(row.payloadJson)?.let { displayId to it }
            }.distinctBy { it.first }.toMap()
        val castProposals = artifacts.getArtifacts(sessionId, StoryArtifactKind.CAST_PROPOSAL.name)
            .filter { row ->
                row.anchorMessageId in scope.activeAncestorIds &&
                    scope.access.isVisibleToReader(row.visibleToJson, viewer) &&
                    (row.anchorMessageId in readableIds || row.anchorMessageId in effectTargets)
            }.mapNotNull { row ->
                StoryCastProposalCodec.decode(row.payloadJson)?.let { (effectTargets[row.anchorMessageId] ?: row.anchorMessageId) to it }
            }.groupBy({ it.first }, { it.second }).mapValues { (_, proposals) ->
                proposals.sortedWith(compareBy<StoryCastProposalPayload> { it.createdAt }.thenBy { it.id })
            }
        val cast = scope.participants.values
        val projectedCast = if (cast.any { it.snapshot().archiveBaseline != null }) {
            val archiveHistory = StoryCastArchiveHistory(scope.activeChain,
                artifacts.getArtifacts(sessionId, StoryArtifactKind.CAST_ARCHIVE_EVENT.name))
            cast.map { archiveHistory.projectSeat(it, scope.activeChain.lastOrNull()?.id) }
        } else cast.toList()
        val activeScene = db.resolveStoryScene(scope, scenes)
        val activeSceneImagePath = scenes.firstOrNull { it.id == activeScene.sceneBindingId }
            ?.manifest()?.resolveImagePath(activeScene.viewId)?.takeIf(String::isNotBlank)
        val activeSceneImageExists = activeSceneImagePath?.let { File(it).isFile } == true
        val resolvedContextBudget = StoryContextBudgetResolver.resolve(contextLength,
            config.contextBudgetPreset, config.ragEnabled && config.ragTopK > 0, rawExternal.enabled && config.ragTopK > 0)
        val snapshot = StoryRoomSnapshot(presentedRoom, session.copy(lastMessage = visiblePreview(scope)),
            projectedCast.map { it.forViewer(viewer) }, bindings,
            timeline, projectBoard(scope), if (includeL1 && config.graphEnabled) projectGraph(scope) else emptyGraph,
            hasStoryTurns = hasStartedStoryTurns(all.filter { row ->
                if (groups[row] != null || StorySyncTurnCodec.isReply(row.turnContext)) representative(row) != null else true
            }),
            lorebookInfos = bindings.mapNotNull {
                it.info(inputs.indexes[it.id].takeIf { _ -> config.ragEnabled }, viewer)
            },
            actorMoods = expressionHistory.latestMoods().filterKeys { scope.participants[it]?.kind != "GM" },
            effectivePortraitDisplayMode = scope.room.portraitDisplayModeOverride() ?: inputs.defaults.portraitDisplayMode,
            roomConfig = config,
            scenario = scenario,
            contextBudget = resolvedContextBudget,
            quickChoiceItems = choices,
            activeSummary = activeSummary,
            externalMountDiagnostics = if (includeL1) {
                mounts?.let {
                    externalKnowledgeService.inspectRoomMounts(it, director, scope.room.spoilerLocked)
                }.orEmpty()
            } else emptyList(),
            totalTimelineCount = candidates.size,
            hasOlderTimeline = candidates.size > window.size,
            diceLog = diceLog.items,
            hiddenDiceCount = diceLog.hiddenDiceCount,
            bookmarks = bookmarks,
            relations = relationService.read(scope),
            studioSessionId = studio?.id,
            studioSessionTitle = studio?.title,
            studioAgentId = studio?.agentId,
            studioConfig = config.studio,
            scenes = scenes,
            activeSceneBindingId = activeScene.sceneBindingId,
            activeSceneViewId = activeScene.viewId,
            effectiveSceneBackdropMode = config.sceneBackdropModeOverride ?: inputs.defaults.sceneBackdropMode,
            effectiveSceneScrimLevel = config.sceneScrimLevelOverride ?: inputs.defaults.sceneScrimLevel,
            effectiveOpaquePortraitScenePolicy = config.opaquePortraitScenePolicyOverride ?: inputs.defaults.opaquePortraitScenePolicy,
            activeSceneImageExists = activeSceneImageExists,
            stageMediaByAnchor = stageMedia.groupBy({ it.first }, { it.second }),
            allStageMedia = stageMedia.map { it.second },
            mediaSuggestionsByAnchor = suggestions,
            castProposalsByAnchor = castProposals,
            contextUsage = if (includeL1) {
                cachedUsage ?: contextUsage.estimate(
                    access.withSpeaker(scope, StoryReader.Player, null), session.modelId, gateway,
                )
            } else {
                cachedUsage ?: StoryContextUsageSummary(
                    0, resolvedContextBudget.modelContextLength, config.autoCompactionThreshold,
                    config.keepRecentMessages, config.ragTopK, false, emptyList(),
                )
            },
        )
        return snapshot to anchors
    }

    private data class SnapshotInputs(
        val defaults: StoryDefaultModels,
        val indexes: Map<String, StoryLoreIndexStatus>,
        val limit: Int,
        val modelRevision: Long,
        val branchPreview: StoryLiveBranchPreview?,
    )

    private data class SnapshotKey(
        val room: StoryRoomEntity,
        val session: SessionEntity,
        val cast: List<SessionParticipantEntity>,
        val viewer: StoryReader,
        val inputs: SnapshotInputs,
        val contextLength: Int?,
        val roomFingerprint: String,
    )

    private data class CachedSnapshot(
        val key: SnapshotKey,
        val windowFingerprint: String,
        val anchors: StoryRoomWindowAnchors,
        val snapshot: StoryRoomSnapshot,
    )

    fun observeLiveState(sessionId: String, viewer: StoryReader): Flow<StoryOrchestratorLiveState> =
        combine(liveState, db.invalidationTracker.createFlow("story_rooms", "session_participants", "messages", "story_artifacts")) { observed, _ ->
            db.runInDatabaseTransaction {
                val live = (liveState as? StateFlow)?.value ?: observed
                val ownsRun = live.activeSessionId == sessionId
                val ownsError = live.errorSessionId == sessionId
                val pending = live.pendingCommit?.takeIf { it.sessionId == sessionId }
                val failure = live.recoverableFailures[sessionId]
                    ?: live.recoverableFailure?.takeIf { it.sessionId == sessionId }
                if (!ownsRun && !ownsError && pending == null && failure == null) {
                    return@runInDatabaseTransaction StoryOrchestratorLiveState()
                }
                val scope = viewerScope(sessionId, viewer) ?: return@runInDatabaseTransaction StoryOrchestratorLiveState()
                val committedDraft = live.committingDraft?.takeIf { ownsRun && it.sessionId == sessionId }
                    ?.forViewer(scope, viewer)
                val allowedError = ownsError && scope.access.isVisibleToReader(live.errorAudienceJson, viewer)
                val allowedRetry = ownsRun && scope.access.isVisibleToReader(live.stageAudienceJson, viewer)
                val isOperator = viewer == StoryReader.Player || viewer == StoryReader.Director
                val recoverable = failure?.takeIf {
                    val readyToRetry = !ownsRun || (allowedError && it.errorSeq == live.errorSeq)
                    readyToRetry && isOperator && it.headRevision == scope.headRevision && it.policyRevision == scope.policyRevision &&
                        scope.access.isVisibleToReader(it.visibleToJson, viewer)
                }?.let {
                    val chain = scope.activeChain
                    it.copy(
                        speakerName = it.speakerName.takeIf { _ -> viewer == StoryReader.Director || it.visibleToJson == null },
                        headRevision = projectedHeadRevision(scope, viewer, chain, StorySyncGroups(chain), it.headRevision),
                        visibleToJson = null,
                    )
                }
                val projected = (if (ownsRun) live else StoryOrchestratorLiveState()).copy(
                    lastError = live.lastError.takeIf { allowedError },
                    errorSessionId = live.errorSessionId.takeIf { allowedError },
                    errorSeq = if (allowedError) live.errorSeq else 0L,
                    recoverableFailure = recoverable,
                    recoverableFailures = emptyMap(),
                    errorAudienceJson = null,
                    stageAudienceJson = null,
                    retryAttempt = live.retryAttempt.takeIf { allowedRetry } ?: 0,
                    retryMaxAttempts = live.retryMaxAttempts.takeIf { allowedRetry } ?: 0,
                    retryFailureCode = live.retryFailureCode.takeIf { allowedRetry },
                    inputAlreadyCommitted = ownsRun && isOperator && live.inputAlreadyCommitted,
                    branchPreview = null,
                    pendingCommit = committedDraft ?: pending?.forViewer(scope, viewer),
                    committingDraft = null,
                    syncExpansionDrafts = if (ownsRun && live.syncExpansionDraftRevision == (scope.headRevision to scope.policyRevision)) {
                        live.syncExpansionDrafts.filter { scope.access.isVisibleToReader(it.visibleToJson, viewer) }
                    } else emptyList(),
                    syncExpansionDraftRevision = null,
                )
                val current = projected.streamingHeadRevision == null ||
                    (projected.streamingHeadRevision == scope.headRevision && projected.streamingPolicyRevision == scope.policyRevision)
                if (committedDraft == null && current && scope.access.isVisibleToReader(projected.streamingVisibleToJson, viewer)) {
                    // 有新正文时由流式气泡接手，后续生成失败仍可回到尚未确认的已提交正文。
                    projected.copy(
                        pendingCommit = projected.pendingCommit?.takeUnless {
                            projected.streamingText.isNotBlank() && it.coveredBy(projected.streamingVisibleToJson)
                        },
                        streamingHeadRevision = null, streamingPolicyRevision = null,
                    )
                } else {
                    projected.copy(
                        activeSpeakerParticipantId = null, activeSpeakerName = null, streamingText = "", streamingVisibleToJson = null,
                        stage = null, streamingHeadRevision = null, streamingPolicyRevision = null,
                        retryAttempt = 0, retryMaxAttempts = 0, retryFailureCode = null,
                    )
                }
            }
        }.distinctUntilChanged().flowOn(Dispatchers.IO)

    private fun StoryLivePendingCommit.coveredBy(audience: String?): Boolean =
        audience == null || if (syncSegments.isEmpty()) visibleToJson == audience
        else syncSegments.all { it.visibleToJson == audience }

    private fun StoryLivePendingCommit.forViewer(scope: StoryScope, viewer: StoryReader): StoryLivePendingCommit? {
        if (committedHeadRevision > scope.headRevision) return null
        val tail = committedMessageIds.lastOrNull()?.let(scope.chainOrder::get) ?: return null
        fun canRead(id: String, audience: String?): Boolean {
            val row = scope.messagesById[id] ?: return false
            return row.visibleToJson == audience && scope.knows(row, viewer) &&
                scope.access.isVisibleToReader(audience, viewer)
        }
        val visible = if (syncSegments.isEmpty()) {
            val id = committedMessageIds.singleOrNull() ?: return null
            takeIf { canRead(id, visibleToJson) } ?: return null
        } else {
            val readable = committedMessageIds.zip(syncSegments).filter { (id, segment) -> canRead(id, segment.visibleToJson) }
            if (readable.isEmpty()) return null
            copy(committedMessageIds = readable.map { it.first }, syncSegments = readable.map { it.second })
        }
        val prefix = scope.activeChain.take(tail + 1)
        val revision = projectedHeadRevision(scope, viewer, prefix, StorySyncGroups(prefix), committedHeadRevision)
        return visible.copy(committedHeadRevision = revision)
    }

    private fun projectedHeadRevision(
        scope: StoryScope, viewer: StoryReader, chain: List<MessageEntity>, groups: StorySyncGroups, revision: Long,
    ): Long {
        if (viewer == StoryReader.Director) return revision
        val ids = chain.mapTo(hashSetOf()) { it.id }
        fun readable(row: MessageEntity) = row.content.isNotBlank() && scope.knows(row, viewer) &&
            scope.access.isVisibleToReader(row.visibleToJson, viewer)
        val hidden = chain.count { row ->
            val group = groups[row]
            if (group == null) StorySyncTurnCodec.isReply(row.turnContext) && !readable(row)
            else row.id == group.root.id && group.messages.none { it.id in ids && readable(it) }
        }
        return (revision - hidden).coerceAtLeast(0)
    }

    private suspend fun viewerScope(sessionId: String, viewer: StoryReader): StoryScope? {
        val room = rooms.getRoom(sessionId) ?: return null
        val cast = rooms.getParticipants(sessionId)
        return if (canView(room, cast, viewer)) access.openScope(sessionId, viewer, StoryReader.Player) else null
    }

    private fun canView(room: StoryRoomEntity, cast: List<SessionParticipantEntity>, viewer: StoryReader): Boolean =
        when (viewer) {
            StoryReader.Director -> room.perspectiveMode == "DIRECTOR" && room.allowsDirector()
            StoryReader.Gm -> presentGm(cast) != null
            StoryReader.Player -> true
            is StoryReader.Character -> cast.any { it.id == viewer.participantId && it.kind == "CHARACTER" && it.isAvailable() }
        }

    private fun StoryScope.isTimelineCandidate(message: MessageEntity, visible: Boolean): Boolean {
        if (message.content.isBlank() || !knows(message, viewer)) return false
        if (visible) return true
        if (viewer != StoryReader.Player || (message.storyAuthorKind != "GM" && message.storyAuthorKind != "CHARACTER")) return false
        return try {
            access.decode(message.visibleToJson)
            true
        } catch (_: IllegalArgumentException) {
            false
        }
    }

    private fun visiblePreview(scope: StoryScope) = scope.activeChain.lastOrNull {
        it.content.isNotBlank() && scope.knows(it, scope.viewer) && scope.access.isVisibleToReader(it.visibleToJson, scope.viewer)
    }?.content

    private suspend fun timelineItem(
        scope: StoryScope, message: MessageEntity, visibleIds: Set<String>, visibleParentId: String?,
        siblings: List<MessageEntity>, rolls: List<StoryDiceRollEntity>, commit: StoryTurnCommitEntity?,
        presenceEvents: List<StoryPresenceEvent>, presenceHistory: StoryPresenceHistory, theaterSpeechModelId: String?,
        expressionMood: String?,
        retrievalTrace: StoryRetrievalTrace?,
        initialAnchor: Boolean,
        branchSortAnchor: (MessageEntity) -> MessageEntity,
    ): StoryTimelineItem {
        val author = scope.authorDisplayName(message)
        val names = scope.access.decode(message.visibleToJson)?.mapNotNull(scope::audienceDisplayName)?.distinct()
        val projectedDice = rolls.mapNotNull { access.projectDice(scope, it) }
        val hiddenDiceCount = projectedDice.count { it is StoryDiceUi.Hidden }
        if (message.id !in visibleIds) {
            return StoryTimelineItem.HiddenPrivateEvent((listOf(author) + names.orEmpty()).distinct(), message.createdAt, hiddenDiceCount)
        }

        val actor = scope.participants[message.storyParticipantId]?.withoutHostProfile()
        val snapshot = actor?.snapshot()
        val dice = projectedDice.mapNotNull { (it as? StoryDiceUi.Visible)?.roll }
        val speechModelId = commit?.speechModelId?.takeIf(String::isNotBlank)
            ?: theaterSpeechModelId?.takeIf(String::isNotBlank)
        val speechOverride = if (speechModelId != null || commit?.voiceId != null) {
            StorySpeechOverride(speechModelId, commit?.voiceId)
        } else null
        val orderedBranches = siblings.asSequence().filter { it.id in visibleIds && it.content.isNotBlank() }
            .sortedWith(compareBy({ branchSortAnchor(it).createdAt }, { branchSortAnchor(it).id }))
            .map { it.id }.toList()
        val syncMessage = StorySyncTurnCodec.isSyncMessage(message.turnContext)
        val canModify = message.parentMessageId != null && !initialAnchor && !StorySyncTurnCodec.isTagged(message.turnContext)
        val canReroll = !syncMessage && if (message.storyAuthorKind == "NARRATOR") {
            canModify && message.role == "assistant" && message.visibleToJson == null
        } else actor != null && presenceHistory.isAvailableAt(actor, message.parentMessageId) &&
            (actor.kind != "GM" || message.visibleToJson != null || canModify)
        val intent = message.turnContext.takeIf { message.storyAuthorKind == "PLAYER" }?.let(StoryPlayerIntentCodec::decode)
        return StoryTimelineItem.Visible(
            message.id, visibleParentId, requireNotNull(message.storyAuthorKind),
            actor?.id, author, actor?.avatarPath ?: scope.room.playerAvatarPath.takeIf { message.storyAuthorKind == "PLAYER" },
            snapshot?.avatarIcon, snapshot?.avatarColor, message.content,
            names.takeUnless { message.storyAuthorKind == "DIRECTOR" }, message.createdAt,
            dice, speechOverride,
            orderedBranches.filterNot { it == message.id },
            canReroll,
            hiddenDiceCount = hiddenDiceCount,
            presenceEvents = presenceEvents,
            expressionMood = expressionMood.takeUnless { actor?.kind == "GM" },
            orderedBranchMessageIds = orderedBranches,
            branchIndex = orderedBranches.indexOf(message.id).coerceAtLeast(0),
            branchCount = orderedBranches.size.coerceAtLeast(1),
            retrievalTrace = retrievalTrace,
            canDelete = canModify,
            canEdit = canModify && !syncMessage && message.storyAuthorKind in editableStoryAuthors,
            canRegenerate = (message.storyAuthorKind == "PLAYER" && !syncMessage) ||
                (message.storyAuthorKind == "DIRECTOR" && canModify && !syncMessage) || canReroll,
            canSettleWorldEffects = message.visibleToJson != null && !syncMessage &&
                message.storyAuthorKind in setOf("PLAYER", "CHARACTER", "GM") && scope.gmSeat != null &&
                scope.access.isVisibleToReader(message.visibleToJson, StoryReader.Player),
            sourceIntent = intent?.intent,
            sourceChoiceLabel = intent?.choiceLabel,
        )
    }

    private suspend fun projectBoard(scope: StoryScope): StoryProjectedStateBoard {
        val board = store.boardFor(scope)
        return projectStoryStateBoard(scope, if (scope.room.isDirectorParticipation()) {
            board.copy(cards = board.cards.filterNot { it.isPlayerCard() })
        } else board)
    }

    private suspend fun projectGraph(scope: StoryScope): StoryGraphProjection {
        val graphAudiences = artifacts.getArtifacts(scope.sessionId, "GRAPH")
            .filter { it.anchorMessageId in scope.activeAncestorIds }.map { it.visibleToJson }
        val lanes = listOf(null) + (scope.activeChain.map { it.visibleToJson } + graphAudiences).mapNotNull {
            if (scope.access.isVisibleToReader(it, scope.viewer)) {
                runCatching { scope.access.decode(it)?.sorted() }.getOrNull()
            } else null
        }.distinct()
        val projections = lanes.mapNotNull { audience ->
            val speaker = when {
                audience == null -> (scope.viewer as? StoryReader.Character) ?: StoryReader.Player
                scope.viewer != StoryReader.Director -> scope.viewer.takeIf { it.key in audience }
                else -> audience.firstOrNull()?.let {
                    when (it) {
                        "PLAYER" -> StoryReader.Player
                        "GM" -> StoryReader.Gm
                        else -> StoryReader.Character(it)
                    }
                }
            } ?: return@mapNotNull null
            val stage = if (scope.viewer is StoryReader.Character) access.openScope(scope.sessionId, scope.viewer, speaker, audience)
            else StoryScope(scope.room, scope.activeChain, scope.participants.values.toList(),
                scope.viewer, speaker, audience, scope.access)
            graph.query(stage, stage.stageMessages().takeLast(24).joinToString("\n") { it.content.take(1000) })
        }
        return StoryGraphProjection(projections.flatMap { it.nodes }.distinct(),
            projections.flatMap { it.edges }.distinct(), projections.flatMap { it.paths }.distinct())
    }

    private fun SessionParticipantEntity.forViewer(viewer: StoryReader): SessionParticipantEntity {
        if (kind == "GM") return withoutHostProfile()
        if (viewer == StoryReader.Director) return this
        val display = snapshot().copy(
            systemPrompt = "", postHistoryInstructions = "", presenceRevision = 0, presenceBaseline = null,
            presenceNoteArtifactId = null,
        )
        return copy(secretNotes = "", promptOverride = null, characterSnapshotJson = storySnapshotJson.encodeToString(display))
    }

    private suspend fun SessionLorebookEntity.info(index: StoryLoreIndexStatus?, viewer: StoryReader): StoryRoomLorebookInfo? {
        val book = runCatching { LorebookCodec.decode(bookSnapshotJson) }.getOrNull() ?: return null
        val current = index?.takeIf { it.revision == bindingRevision }
        val visibleEntries = book.entries.filter { it.enabled && it.content.isNotBlank() }
        val indexed = visibleEntries.count { it.id in current?.indexedEntryIds.orEmpty() }
        val semantic = when {
            current == null || visibleEntries.isEmpty() -> StoryBackgroundStageState.IDLE
            viewer == StoryReader.Director -> current.stage.state
            indexed == visibleEntries.size -> StoryBackgroundStageState.SUCCESS
            current.stage.state == StoryBackgroundStageState.UNCONFIGURED -> StoryBackgroundStageState.UNCONFIGURED
            current.stage.state == StoryBackgroundStageState.FAILED && visibleEntries.any { it.id in current.failedEntryIds } ->
                StoryBackgroundStageState.FAILED
            else -> StoryBackgroundStageState.IDLE
        }
        return StoryRoomLorebookInfo(
            id, sourceLorebookId, book.name?.takeIf(String::isNotBlank) ?: "未命名世界书",
            book.entries.size, bindingRevision, sourceLorebookId?.let { lorebookDao.getById(it) } != null,
            indexed, semantic, current?.stage?.lastError.takeIf { semantic == StoryBackgroundStageState.FAILED },
        )
    }

    private val emptyJson = JsonObject(emptyMap())

    private fun SessionLorebookEntity.forViewer(scope: StoryScope): SessionLorebookEntity? {
        if (scope.viewer == StoryReader.Director) return this
        return runCatching {
            val book = LorebookCodec.decode(bookSnapshotJson)
            val acl = StoryJson.decode(entryAclMapJson).jsonObject
            val entries = book.entries.filter { entry ->
                val encoded = acl[entry.id]
                when (encoded) {
                    JsonNull -> entry.visibleRoles == null
                    is JsonArray -> entry.visibleRoles != null && scope.access.isVisibleToReader(encoded.toString(), scope.viewer)
                    else -> false
                }
            }.map { it.copy(visibleRoles = null, rawSpecJson = emptyJson, rawExtensionsJson = emptyJson) }
            copy(bookSnapshotJson = LorebookCodec.encode(book.copy(entries = entries, rawSpecJson = emptyJson,
                rawExtensionsJson = emptyJson, rawEnvelopeJson = emptyJson),
                LorebookFormat.WORLD_INFO_OBJECT),
                entryAclMapJson = JsonObject(entries.associate { it.id to JsonNull }).toString())
        }.getOrNull()
    }
}


private data class OverviewLiveActivity(
    val sessionId: String?,
    val stage: StoryLiveStage?,
    val retryAttempt: Int,
    val retryMaxAttempts: Int,
)

internal fun projectStoryStateBoard(scope: StoryScope, board: StoryStateBoardEnvelope): StoryProjectedStateBoard {
    val viewer = when (val reader = scope.viewer) {
        StoryReader.Director -> StoryStateViewer.DIRECTOR
        StoryReader.Gm -> StoryStateViewer.GM
        StoryReader.Player -> StoryStateViewer.PLAYER
        is StoryReader.Character -> StoryStateViewer.CHARACTER(reader.participantId)
    }
    fun permits(acl: StoryFieldAcl): Boolean =
        runCatching { scope.access.isVisibleToReader(acl.audienceJson(scope), scope.viewer) }.getOrDefault(false)
    val gmIds = scope.participants.values.filter { it.kind == "GM" }.mapTo(hashSetOf()) { it.id }
    val npcIds = scope.participants.values.filter { it.kind == "CHARACTER" }.mapTo(hashSetOf()) { it.id }
    if (viewer == StoryStateViewer.GM) {
        return StoryStateBoardProjector.projectForViewer(filterBoardForStage(board, ::permits), viewer, gmIds, npcIds)
    }
    fun normalize(acl: StoryFieldAcl): StoryFieldAcl =
        if (permits(acl)) acl else StoryFieldAcl(StoryVisibility.SECRET)
    fun StoryBoardPartition.normalized() = copy(fieldAcl = this.board.fields.associate { it.key to normalize(acl(it.key)) })
    val normalized = board.copy(shared = board.shared.normalized(), cards = board.cards.map {
        val acl = normalize(StoryFieldAcl(it.visibility, it.visibleTo))
        it.copy(visibility = acl.visibility, visibleTo = acl.visibleTo).withPartition(it.toPartition().normalized())
    })
    return StoryStateBoardProjector.projectForViewer(normalized, viewer, gmIds, npcIds)
}
