package com.promenar.infinity.data.story.orchestration

import androidx.room.withTransaction
import com.promenar.infinity.data.story.context.StoryExternalContext
import com.promenar.infinity.data.story.external.StoryExternalKnowledgeService
import com.promenar.infinity.data.story.external.StoryExternalResult
import com.promenar.infinity.data.generation.ApproximateTokenEstimator
import com.promenar.infinity.data.local.db.InfinityDatabase
import com.promenar.infinity.data.local.db.entity.MessageEntity
import com.promenar.infinity.data.remote.protocol.ProtocolMessage
import com.promenar.infinity.data.story.access.*
import com.promenar.infinity.data.story.catalog.StoryRoomConfig
import com.promenar.infinity.data.story.catalog.playerSnapshot
import com.promenar.infinity.data.story.catalog.snapshot
import com.promenar.infinity.data.story.catalog.storyId
import com.promenar.infinity.data.story.catalog.storyDisplayName
import com.promenar.infinity.data.story.context.StoryContextOptions
import com.promenar.infinity.data.story.context.StoryTurnContextBuilder
import com.promenar.infinity.data.story.context.StoryTurnContext
import com.promenar.infinity.data.story.context.StoryContextBudgetResolver
import com.promenar.infinity.data.story.context.cleanStoryHistoryText
import com.promenar.infinity.data.story.state.*
import com.promenar.infinity.data.state.StateField
import com.promenar.infinity.data.story.storage.StoryStateBoardVersionEntity
import com.promenar.infinity.data.story.retrieval.StoryRetrievalService
import com.promenar.infinity.data.story.storage.SessionParticipantEntity
import com.promenar.infinity.data.story.storage.StoryRoomEntity
import com.promenar.infinity.data.story.storage.StoryRunEntity
import com.promenar.infinity.startup.diagnostics.AppDiagnostics
import java.util.concurrent.atomic.AtomicLong
import java.util.concurrent.atomic.AtomicReference
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.json.JsonElement

enum class StoryOrchestratorPhase { IDLE, ACQUIRING, PLANNING, BUILDING_CONTEXT, STREAMING, EXECUTING_TOOLS, COMMITTING, CANCELLING }

enum class StoryLiveStage {
    HOST_PLANNING, HOST_SETTLEMENT, NARRATOR, CHARACTER, PRIVATE_HOST, COMPACTION, PLAYER_INTENT_EXPANSION,
}

internal data class StoryLiveBranchPreview(val sessionId: String, val baseMessageId: String?, val baseHeadRevision: Long)

data class StoryLiveSyncDraftSegment(
    val channelKind: StorySyncActionChannel,
    val visibleToJson: String?,
    val recipientNames: List<String>?,
    val settleWorldEffects: Boolean,
    val content: String,
    val sourceIntent: String?,
)

data class StoryLivePendingCommit(
    val sessionId: String,
    val committedHeadRevision: Long,
    val committedMessageIds: List<String>,
    val stage: StoryLiveStage,
    val speakerParticipantId: String?,
    val speakerName: String?,
    val visibleToJson: String?,
    val content: String,
    val sourceIntent: String? = null,
    val sourceChoiceLabel: String? = null,
    val syncSegments: List<StoryLiveSyncDraftSegment> = emptyList(),
)

@ConsistentCopyVisibility
data class StoryOrchestratorLiveState internal constructor(
    val activeSessionId: String? = null,
    val activeRunId: String? = null,
    val phase: StoryOrchestratorPhase = StoryOrchestratorPhase.IDLE,
    val activeSpeakerParticipantId: String? = null,
    val activeSpeakerName: String? = null,
    val streamingText: String = "",
    val streamingVisibleToJson: String? = null,
    val completedAutoReplies: Int = 0,
    val maxAutoReplies: Int = 0,
    val lastError: String? = null,
    internal val errorSessionId: String? = null,
    internal val streamingHeadRevision: Long? = null,
    internal val streamingPolicyRevision: Long? = null,
    val errorSeq: Long = 0L,
    val retrievalStatusText: String? = null,
    val stage: StoryLiveStage? = null,
    internal val branchPreview: StoryLiveBranchPreview? = null,
    val pendingCommit: StoryLivePendingCommit? = null,
    internal val committingDraft: StoryLivePendingCommit? = null,
    val syncExpansionDrafts: List<StoryLiveSyncDraftSegment> = emptyList(),
    internal val syncExpansionDraftRevision: Pair<Long, Long>? = null,
)

class StoryRoomOrchestrator(
    private val db: InfinityDatabase,
    private val gateway: StoryLlmGateway,
    private val access: StoryAccessPolicy = StoryAccessPolicy(db),
    private val contextBuilder: StoryTurnContextBuilder = StoryTurnContextBuilder(db),
    private val scheduler: StorySpeakerScheduler = StorySpeakerScheduler(),
    private val toolBridge: StoryToolBridge = StoryToolBridge(scheduler = scheduler),
    private val postTurnProcessor: StoryPostTurnProcessor? = null,
    private val clock: () -> Long = System::currentTimeMillis,
    private val queryEmbed: (suspend (String) -> StoryTurnEmbedding?)? = null,
    private val externalKnowledgeService: StoryExternalKnowledgeService = StoryExternalKnowledgeService(db),
) {
    private val store = StoryRunStore(db, access, clock)
    private val rooms = store.rooms
    private val retrieval = StoryRetrievalService(db, clock)
    private val state = MutableStateFlow(StoryOrchestratorLiveState())
    private val errorSequence = AtomicLong(0L)
    private val active = AtomicReference<ActiveRun?>()
    private val deletingSessions = hashSetOf<String>()

    /** 原始流带有受众标签，界面应通过快照服务读取已投影的流。 */
    internal val liveState: StateFlow<StoryOrchestratorLiveState> = state.asStateFlow()

    fun retryBackgroundTasks(sessionId: String) {
        synchronized(active) {
            if (sessionId !in deletingSessions) postTurnProcessor?.retryBackgroundTasks(sessionId)
        }
    }

    fun clearError(sessionId: String) {
        state.update {
            if (it.errorSessionId == sessionId) it.copy(lastError = null, errorSessionId = null) else it
        }
    }

    /** 使用 Room 原始头修订确认交接，迟到的回执不能清除较新的提交。 */
    fun clearPendingCommit(sessionId: String, observedHeadRevision: Long) =
        clearPendingCommitIf(sessionId) { it.committedHeadRevision <= observedHeadRevision }

    /** 视角快照可裁剪不可见修订。按本次投影已显示的消息 ID 确认同一笔原子提交。 */
    fun clearPendingCommit(sessionId: String, observedMessageIds: Set<String>) =
        clearPendingCommitIf(sessionId) { it.committedMessageIds.any(observedMessageIds::contains) }

    private fun clearPendingCommitIf(sessionId: String, acknowledged: (StoryLivePendingCommit) -> Boolean) {
        state.update { live ->
            fun matches(pending: StoryLivePendingCommit?) = pending?.sessionId == sessionId && acknowledged(pending)
            live.copy(
                pendingCommit = live.pendingCommit.takeUnless(::matches),
                committingDraft = live.committingDraft.takeUnless(::matches),
            )
        }
    }

    suspend fun sendPlayerMessage(
        sessionId: String,
        content: String,
        audience: List<String>? = null,
        explicitTargetParticipantId: String? = null,
        requestKey: String = storyId(),
        settleWorldEffects: Boolean = false,
        expandIntent: Boolean = false,
        sourceChoiceLabel: String? = null,
    ): StoryRunEntity {
        if (expandIntent && audience == null && explicitTargetParticipantId == null && isPureContinuationIntent(content)) {
            return continueStory(sessionId, requestKey)
        }
        val kind = if (audience != null && settleWorldEffects) "PRIVATE_WORLD" else "PLAYER"
        return run(sessionId, requestKey, kind) {
            val current = scope()
            val privateAudience = audience?.let {
                require(it.isNotEmpty()) { "私聊须指定受众" }
                val hostId = current.gmSeat?.id
                current.access.normalize(it.map { target -> if (target == hostId) "GM" else target } + "PLAYER")
            }
            val cast = current.participants.values
            val target = explicitTargetParticipantId?.let { id ->
                requireNotNull(cast.find { it.id == id && it.isAvailable() }) { "目标席位不在场" }.also { actor ->
                    require(privateAudience == null || actor.reader().key in privateAudience) { "目标席位未获私聊授权" }
                    require(privateAudience != null || actor.kind == "CHARACTER") { "公开点名须选择角色席位" }
                }
            }
            if (privateAudience != null && settleWorldEffects) {
                require(presentGm(cast) != null) { "结算需要在场主持人" }
            }
            val intent = content.trim().takeIf { expandIntent && privateAudience.allowsPlayerIntentExpansion() }
            val body = if (intent == null) content else expandPlayerIntentStep(intent, current, privateAudience)
            val metadata = intent?.let { StoryPlayerIntentCodec.encode(it, sourceChoiceLabel) }
            val input = commitInput(body, "PLAYER", privateAudience, metadata, current)
            replyToPlayer(input, target?.id, settleWorldEffects)
        }
    }

    suspend fun sendQuickChoice(
        sessionId: String, choice: StoryQuickChoice, requestKey: String = storyId(),
    ): StoryRunEntity = sendPlayerMessage(sessionId, choice.intent.ifBlank { choice.label }, requestKey = requestKey,
        expandIntent = true, sourceChoiceLabel = choice.label)

    suspend fun continueStory(sessionId: String, requestKey: String = storyId()): StoryRunEntity =
        run(sessionId, requestKey, "CONTINUE_STORY") { relay("", null, continuation = true) }

    suspend fun sendSyncTurn(
        sessionId: String, actions: List<StorySyncActionInput>, requestKey: String = storyId(),
    ): StoryRunEntity = submitSyncTurn(sessionId, actions, requestKey, StoryReader.Player)

    suspend fun editAndRegenerateSyncTurn(
        sessionId: String,
        rootMessageId: String,
        actions: List<StorySyncActionInput>,
        viewer: StoryReader,
        requestKey: String = storyId(),
    ): StoryRunEntity = submitSyncTurn(sessionId, actions, requestKey, viewer, rootMessageId)

    private suspend fun submitSyncTurn(
        sessionId: String, actions: List<StorySyncActionInput>, requestKey: String,
        viewer: StoryReader, selectedId: String? = null,
    ): StoryRunEntity {
        val operation = if (selectedId == null) StorySyncOperation.SYNC_TURN else StorySyncOperation.EDIT_REGENERATE_SYNC_TURN
        val trace = StorySyncTurnTrace(sessionId, operation)
        val result = trace.track {
            val inputs = actions.map { it.copy(audience = it.audience?.toList()) }
            trace.counts = StorySyncCounts.from(inputs)
            inputs.validateSyncShape()
            suspend fun original() = selectedId?.let { store.syncTarget(sessionId, it, viewer).first() }
            val targetId = db.withTransaction { original()?.id }
            var branch: StoryScope? = null
            var normalized: List<StorySyncActionInput>? = null
            run(sessionId, requestKey, operation.name, targetId,
                validateReplay = { previous ->
                    original()
                    val base = access.openScope(sessionId, StoryReader.Player, StoryReader.Player)
                    if (!store.matchesCommittedSyncInput(previous, base, inputs)) {
                        val parentId = previous.targetMessageId?.let { id ->
                            rooms.getMessage(sessionId, id)?.parentMessageId
                        } ?: previous.baseMessageId
                        val parent = parentId?.let { rooms.getMessage(sessionId, it) }
                        val initialBranch = parent?.let { store.scopeAtMessage(base, it) } ?: base
                        initialBranch.normalizeSyncActions(inputs)
                    }
                },
                onReplay = { trace.replayed = true },
                validate = {
                    val replacement = original()
                    require(replacement?.id == targetId) { "同步回合目标已变化" }
                    val base = access.openScope(sessionId, StoryReader.Player, StoryReader.Player)
                    val parent = replacement?.parentMessageId?.let { id ->
                        checkNotNull(rooms.getMessage(sessionId, id)) { "剧场分支缺失祖先" }
                    }
                    val prepared = parent?.let { store.scopeAtMessage(base, it) } ?: base
                    store.requireSyncBoundary(prepared)
                    normalized = prepared.normalizeSyncActions(inputs)
                    branch = prepared
                },
            ) {
                val prepared = checkNotNull(branch)
                if (targetId != null) previewBranch(prepared.room, prepared.activeHeadMessageId)
                replyToSyncTurn(commitSyncInputs(checkNotNull(normalized), prepared))
            }
        }
        return store.projectRun(result, viewer)
    }

    private suspend fun regenerateSyncTurn(
        sessionId: String, messageId: String, viewer: StoryReader, requestKey: String,
    ): StoryRunEntity {
        val operation = StorySyncOperation.REGENERATE_SYNC_TURN
        val trace = StorySyncTurnTrace(sessionId, operation)
        val result = trace.track {
            suspend fun sources() = store.syncTarget(sessionId, messageId, viewer).also { group ->
                require(StorySyncTurnCodec.isTagged(group.first().turnContext)) { "同步回合数据无效" }
                trace.counts = StorySyncCounts.from(group.map {
                    StorySyncActionInput(checkNotNull(it.syncChannel), "",
                        settleWorldEffects = checkNotNull(StorySyncTurnCodec.decode(it.turnContext)).settleWorldEffects)
                })
            }
            val rootId = db.withTransaction { sources().first().id }
            var prepared: List<MessageEntity> = emptyList()
            run(sessionId, requestKey, operation.name, rootId, validateReplay = { sources() },
                onReplay = { trace.replayed = true }, validate = {
                    prepared = sources()
                    require(prepared.first().id == rootId) { "同步回合目标已变化" }
                    val base = access.openScope(sessionId, StoryReader.Player, StoryReader.Player)
                    val branch = store.scopeAtMessage(base, prepared.last())
                    branch.normalizeSyncActions(prepared.map { row ->
                        StorySyncActionInput(checkNotNull(row.syncChannel), row.content,
                            branch.access.decode(row.visibleToJson)?.toList(),
                            checkNotNull(StorySyncTurnCodec.decode(row.turnContext)).settleWorldEffects)
                    })
                },
            ) {
                val base = prepared.last()
                db.withTransaction { previewBranch(store.room(sessionId), base.id) }
                branchAnchor = base
                replyToSyncTurn(prepared)
            }
        }
        return store.projectRun(result, viewer)
    }

    suspend fun deleteMessage(sessionId: String, messageId: String, viewer: StoryReader): StoryMessageDeleteResult =
        mutateMessages(sessionId, "DELETE_MESSAGE") {
            val result = db.withTransaction {
                requireIdleMessageMutation(sessionId)
                store.deleteMessage(sessionId, messageId, viewer)
            }
            result to result.headRevision
        }

    suspend fun editMessage(
        sessionId: String, messageId: String, newContent: String, viewer: StoryReader,
    ): MessageEntity = mutateMessages(sessionId, "EDIT_MESSAGE") {
        val (message, room) = db.withTransaction {
            requireIdleMessageMutation(sessionId)
            store.editMessage(sessionId, messageId, newContent, viewer)
        }
        enqueueEditedMessage(message, room.headRevision)
        message to room.headRevision
    }

    suspend fun editAndRegeneratePlayerMessage(
        sessionId: String,
        playerMessageId: String,
        newContent: String,
        viewer: StoryReader,
        settleWorldEffects: Boolean = false,
        requestKey: String = storyId(),
        expandIntent: Boolean = false,
    ): StoryRunEntity = regeneratePlayer(sessionId, playerMessageId, viewer, settleWorldEffects, requestKey, newContent, expandIntent)

    suspend fun regenerateFromPlayerMessage(
        sessionId: String,
        playerMessageId: String,
        viewer: StoryReader,
        settleWorldEffects: Boolean = false,
        requestKey: String = storyId(),
    ): StoryRunEntity {
        val stored = rooms.getMessage(sessionId, playerMessageId)
        return if (StorySyncTurnCodec.isTagged(stored?.turnContext)) {
            regenerateSyncTurn(sessionId, playerMessageId, viewer, requestKey)
        } else regeneratePlayer(sessionId, playerMessageId, viewer, settleWorldEffects, requestKey, null)
    }

    suspend fun settlePrivateWorldEffects(
        sessionId: String, sourceMessageId: String, viewer: StoryReader, requestKey: String = storyId(),
    ): StoryRunEntity {
        suspend fun source() = store.visibleMessage(sessionId, sourceMessageId, viewer)
        val result = run(sessionId, requestKey, "SETTLE_WORLD", sourceMessageId,
            validateReplay = { source() }, validate = { store.worldSettlement(sessionId, source()) },
        ) {
            settle(source())
        }
        return store.projectRun(result, viewer)
    }

    private suspend fun regeneratePlayer(
        sessionId: String, messageId: String, viewer: StoryReader, settleWorldEffects: Boolean,
        requestKey: String, editedContent: String?, expandIntent: Boolean = false,
    ): StoryRunEntity {
        val kind = if (editedContent == null) "REGENERATE_PLAYER" else "EDIT_REGENERATE_PLAYER"
        suspend fun target(): MessageEntity {
            val message = store.visibleMessage(sessionId, messageId, viewer)
            require(!StorySyncTurnCodec.isTagged(message.turnContext) && message.storyAuthorKind == "PLAYER") {
                "仅可重生成单条玩家消息的回复"
            }
            if (editedContent != null) {
                require(editedContent.isNotBlank()) { "剧场消息不能为空" }
                store.requireNonInitial(message)
            }
            return message
        }
        val result = run(sessionId, requestKey, kind, messageId, validateReplay = { target() }, validate = { target() }) {
            val original = db.withTransaction {
                target().also {
                    previewBranch(store.room(sessionId), if (editedContent == null) it.id else it.parentMessageId)
                }
            }
            val input = if (editedContent != null) commitEditedPlayer(original, editedContent, expandIntent) else original.also {
                branchAnchor = it
            }
            replyToPlayer(input, manualRegenerationTarget(original, input), settleWorldEffects)
        }
        return store.projectRun(result, viewer)
    }

    private suspend fun requireIdleMessageMutation(sessionId: String) {
        requireOpenRoom(sessionId)
        if (rooms.getActiveRuns().isNotEmpty()) throw StoryRunBusyException()
    }

    private suspend fun <T> mutateMessages(
        sessionId: String, operation: String, block: suspend () -> Pair<T, Long>,
    ): T = withContext(Dispatchers.IO) {
        if (!executionSlot.tryLock()) {
            recordMessageOperation(sessionId, operation, "BUSY", rooms.getRoom(sessionId)?.headRevision)
            throw StoryRunBusyException()
        }
        try {
            val (result, revision) = block()
            recordMessageOperation(sessionId, operation, "COMPLETED", revision)
            result
        } catch (failure: Exception) {
            withContext(NonCancellable) {
                recordMessageOperation(sessionId, operation, operationFailure(failure), rooms.getRoom(sessionId)?.headRevision)
            }
            throw failure
        } finally {
            executionSlot.unlock()
        }
    }

    private suspend fun enqueueEditedMessage(message: MessageEntity, revision: Long) {
        val audience = StoryAccessPolicy.AudiencePolicy(rooms.getParticipants(message.sessionId).mapTo(hashSetOf()) { it.id })
            .decode(message.visibleToJson)?.sorted()
        val speaker = when (message.storyAuthorKind) {
            "GM" -> StoryReader.Gm
            "CHARACTER" -> StoryReader.Character(checkNotNull(message.storyParticipantId))
            else -> StoryReader.Player
        }
        postTurnProcessor?.enqueue(message, speaker, audience, revision)
    }

    @Suppress("UNUSED_PARAMETER")
    suspend fun injectNarration(
        sessionId: String, content: String, triggerRelay: Boolean = false, requestKey: String = storyId(),
    ): StoryRunEntity = sendNarratorMessage(sessionId, content, requestKey)

    suspend fun sendNarratorMessage(
        sessionId: String, content: String, requestKey: String = storyId(),
    ): StoryRunEntity = run(sessionId, requestKey, "NARRATION") {
        commitInput(content, "NARRATOR")
    }

    suspend fun triggerActorTurn(
        sessionId: String, participantId: String, audience: List<String>? = null, requestKey: String = storyId(),
    ): StoryRunEntity = run(sessionId, requestKey, "ACTOR") {
        val seat = checkNotNull(scope().participants[participantId]?.takeIf { it.isAvailable() }) { "目标席位不在场" }
        if (seat.kind == "GM" && audience == null) advanceNarrator()
        else {
            val selected = if (seat.kind == "GM") audience?.map { if (it == seat.id) "GM" else it } else audience
            checkNotNull(actorStep(participantId, selected, acceptNewPolicy = false)) { "目标席位不在场" }
        }
    }

    suspend fun triggerNarratorAdvance(sessionId: String, requestKey: String = storyId()): StoryRunEntity {
        val result = run(sessionId, requestKey, "NARRATOR_ADVANCE") { advanceNarrator() }
        return store.projectRun(result, StoryReader.Player)
    }

    suspend fun settlePrivateMessageToWorld(
        sessionId: String, messageId: String, viewer: StoryReader, requestKey: String = storyId(),
    ): StoryRunEntity = settlePrivateWorldEffects(sessionId, messageId, viewer, requestKey)


    suspend fun rerollMessage(
        sessionId: String, targetMessageId: String, viewer: StoryReader, requestKey: String = storyId(),
    ): StoryRunEntity {
        suspend fun requireSingleTurn() {
            val target = store.visibleMessage(sessionId, targetMessageId, viewer)
            require(!StorySyncTurnCodec.isSyncMessage(target.turnContext)) { "请使用同步回合重生成" }
        }
        val result = run(sessionId, requestKey, "REROLL", targetMessageId,
            validateReplay = { requireSingleTurn() },
            validate = {
                if (StorySyncTurnCodec.isSyncMessage(rooms.getMessage(sessionId, targetMessageId)?.turnContext)) requireSingleTurn()
            },
        ) {
            val (target, audience) = db.withTransaction {
                val current = access.openScope(sessionId, viewer, StoryReader.Player)
                val selected = requireNotNull(current.messagesById[targetMessageId]) { "重说消息须属于当前活跃分支" }
                require(current.knows(selected, viewer) && current.access.isVisibleToReader(selected.visibleToJson, viewer)) {
                    "当前视角无权重说此消息"
                }
                require(!StorySyncTurnCodec.isSyncMessage(selected.turnContext)) { "请使用同步回合重生成" }
                val narrator = selected.storyAuthorKind == "NARRATOR" && selected.role == "assistant"
                require(narrator || selected.storyAuthorKind == "CHARACTER" || selected.storyAuthorKind == "GM") {
                    "仅可重说角色、主持人历史发言或 AI 旁白"
                }
                if (narrator || (selected.storyAuthorKind == "GM" && selected.visibleToJson == null)) {
                    store.requireNonInitial(selected)
                }
                val audience = current.access.decode(selected.visibleToJson)?.sorted()
                previewBranch(current.room, selected.parentMessageId)
                selected to audience
            }
            if (target.storyAuthorKind == "NARRATOR" && target.role == "assistant") {
                narratorStep(replacement = target)
                return@run
            }
            if (target.storyAuthorKind == "GM" && target.visibleToJson == null) {
                val actor = checkNotNull(target.storyParticipantId)
                val effects = hostStep(actor, StoryHostStage.SETTLEMENT, replacement = target)
                narratorStep(replacement = target, effects = effects)
                return@run
            }
            val actor = requireNotNull(target.storyParticipantId) { "原发言席位不存在" }
            checkNotNull(actorStep(actor, audience, replacement = target))
        }
        return store.projectRun(result, viewer)
    }

    suspend fun compactContextNow(sessionId: String, viewer: StoryReader): Boolean {
        suspend fun publicScope(): StoryScope {
            access.openScope(sessionId, viewer, StoryReader.Player)
            return access.openScope(sessionId, StoryReader.Player, StoryReader.Player)
        }
        var prepared = emptyList<Pair<StoryScope, StoryCompaction>>()
        val result = run(sessionId, storyId(), "COMPACT_CONTEXT", validate = {
            prepared = StoryCompaction.scopes(publicScope(), access).mapNotNull { scope ->
                StoryCompaction.prepare(scope, retrieval)?.let { scope to it }
            }
            if (prepared.isEmpty()) throw StoryCompactionInsufficientException()
        }) {
            state.update { it.copy(stage = StoryLiveStage.COMPACTION, phase = StoryOrchestratorPhase.BUILDING_CONTEXT) }
            val model = rooms.getSession(sessionId)?.modelId
            val trace = StoryHostTrace(sessionId, StoryLiveStage.COMPACTION)
            trace.track {
                val summaries = prepared.map { (scope, compaction) -> compaction.generate(scope, gateway, model, trace) }
                trace.failureAt(StoryHostFailure.COMMIT_FAILED)
                db.withTransaction {
                    prepared.zip(summaries).forEach { (candidate, summary) ->
                        val (scope, compaction) = candidate
                        store.requireFresh(lease, scope, null)
                        val latest = retrieval.findSummary(scope)
                        if (latest == compaction.previous || latest?.coveredMessageIds.orEmpty().size < compaction.coveredMessageIds.size) {
                            retrieval.storeSummary(scope, compaction.coveredMessageIds, summary, anchorAtHead = true)
                        }
                    }
                }
                if (prepared.any { it.first.speaker is StoryReader.Character }) {
                    recordMessageOperation(sessionId, "COMPACT_CHARACTER_CONTEXT", "COMPLETED", lease.expectedHeadRevision)
                }
                trace.complete()
            }
        }
        return result.status == "COMPLETED"
    }

    suspend fun switchBranchHead(sessionId: String, targetHeadMessageId: String) =
        withContext(Dispatchers.IO) {
            db.withTransaction {
                requireOpenRoom(sessionId)
                if (rooms.getActiveRuns().any { it.sessionId == sessionId && it.kind in messageRunKinds }) {
                    throw StoryRunBusyException()
                }
                store.switchHead(sessionId, targetHeadMessageId)
            }
        }

    suspend fun switchToBranch(sessionId: String, targetMessageId: String): StoryRoomEntity =
        mutateMessages(sessionId, "SWITCH_BRANCH") {
            val room = db.withTransaction {
                requireIdleMessageMutation(sessionId)
                store.switchToBranch(sessionId, targetMessageId)
            }
            room to room.headRevision
        }

    suspend fun applyManualStateBoard(sessionId: String, envelope: StoryStateBoardEnvelope) =
        withContext(Dispatchers.IO) {
            db.withTransaction {
                requireOpenRoom(sessionId)
                store.applyManualBoard(sessionId, envelope)
            }
        }

    suspend fun moveSharedFieldsToPlayer(
        sessionId: String, fieldIds: List<String>, viewer: StoryReader,
    ): StoryStateBoardVersionEntity = mutateMessages(sessionId, "MOVE_STATE_TO_PLAYER") {
        db.withTransaction {
            requireIdleMessageMutation(sessionId)
            store.moveSharedFieldsToPlayer(sessionId, fieldIds, viewer) to store.room(sessionId).headRevision
        }
    }

    suspend fun narrowNpcPublicFieldsToActorPlayer(
        sessionId: String, cardId: String, fieldIds: List<String>, viewer: StoryReader,
    ): StoryStateBoardVersionEntity = mutateManualStateFields(sessionId, "UPDATE_STATE_VISIBILITY") {
        val target = StoryStateTarget.Card(cardId)
        checkNotNull(store.migrateStateFields(
            sessionId, target, fieldIds, target, StoryStateFieldVisibility.ACTOR_PLAYER, viewer,
            expectedRevision = null, dryRun = false, narrowNpcPublicOnly = true,
        ))
    }

    suspend fun updateManualStateFieldVisibility(
        sessionId: String, sourceTarget: StoryStateTarget, fieldId: String, destTarget: StoryStateTarget,
        visibility: StoryStateFieldVisibility, viewer: StoryReader,
    ): StoryStateBoardVersionEntity = mutateMessages(sessionId, "UPDATE_STATE_VISIBILITY") {
        db.withTransaction {
            requireIdleMessageMutation(sessionId)
            store.updateManualStateFieldVisibility(sessionId, sourceTarget, fieldId, destTarget, visibility, viewer) to
                store.room(sessionId).headRevision
        }
    }

    suspend fun addManualStateField(
        sessionId: String, target: StoryStateTarget, field: StateField, visibility: StoryStateFieldVisibility, viewer: StoryReader,
    ): StoryStateBoardVersionEntity = mutateManualStateFields(sessionId, "ADD_STATE_FIELD") {
        store.addManualStateField(sessionId, target, field, visibility, viewer)
    }

    suspend fun updateManualStateField(
        sessionId: String, sourceTarget: StoryStateTarget, fieldId: String, label: String, value: JsonElement,
        unit: String?, destTarget: StoryStateTarget? = null, visibility: StoryStateFieldVisibility? = null, viewer: StoryReader,
        destIndex: Int? = null,
    ): StoryStateBoardVersionEntity = mutateManualStateFields(sessionId, "UPDATE_STATE_FIELD") {
        store.updateManualStateField(sessionId, sourceTarget, fieldId, label, value, unit, destTarget, visibility, viewer, destIndex)
    }

    suspend fun deleteManualStateField(
        sessionId: String, sourceTarget: StoryStateTarget, fieldId: String, viewer: StoryReader,
    ): StoryStateBoardVersionEntity = mutateManualStateFields(sessionId, "DELETE_STATE_FIELD") {
        store.deleteManualStateField(sessionId, sourceTarget, fieldId, viewer)
    }

    suspend fun reorderOrMoveManualStateField(
        sessionId: String, sourceTarget: StoryStateTarget, fieldId: String, destTarget: StoryStateTarget,
        targetIndex: Int, visibility: StoryStateFieldVisibility? = null, viewer: StoryReader,
    ): StoryStateBoardVersionEntity = mutateManualStateFields(sessionId, "REORDER_STATE_FIELD") {
        store.reorderOrMoveManualStateField(sessionId, sourceTarget, fieldId, destTarget, targetIndex, visibility, viewer)
    }

    private suspend fun mutateManualStateFields(
        sessionId: String, operation: String, edit: suspend () -> StoryStateBoardVersionEntity,
    ): StoryStateBoardVersionEntity = mutateMessages(sessionId, operation) {
        db.withTransaction {
            requireIdleMessageMutation(sessionId)
            edit() to store.room(sessionId).headRevision
        }
    }

    private fun requireOpenRoom(sessionId: String) = synchronized(active) {
        check(sessionId !in deletingSessions) { "剧场房间正在删除" }
    }

    suspend fun recoverInterruptedRuns() = withContext(Dispatchers.IO) {
        executionSlot.withLock { store.recover() }
    }

    suspend fun beginRoomDeletion(sessionId: String) {
        synchronized(active) { deletingSessions.add(sessionId) }
        postTurnProcessor?.beginRoomDeletion(sessionId)
        cancelActiveRun(sessionId)
        clearError(sessionId)
    }

    fun endRoomDeletion(sessionId: String) {
        postTurnProcessor?.endRoomDeletion(sessionId)
        synchronized(active) { deletingSessions.remove(sessionId) }
    }

    suspend fun cancelActiveRun(sessionId: String? = null) {
        val running = active.get() ?: return
        if (sessionId != null && sessionId != running.sessionId) return
        running.job.cancel()
        state.update {
            if (active.get() == running && it.activeSessionId == running.sessionId) {
                it.copy(phase = StoryOrchestratorPhase.CANCELLING, streamingText = "", retrievalStatusText = null)
            } else it
        }
        running.finished.await()
    }

    private suspend fun run(
        sessionId: String,
        requestKey: String,
        kind: String,
        target: String? = null,
        validateReplay: (suspend (StoryRunEntity) -> Unit)? = null,
        onReplay: () -> Unit = {},
        validate: suspend () -> Unit = {},
        body: suspend Running.() -> Unit,
    ): StoryRunEntity = withContext(Dispatchers.IO) {
        require(requestKey.isNotBlank())
        val isSyncRun = kind in syncStoryRunKinds
        val traceOperation = kind == "PLAYER" || (kind in messageRunKinds && !isSyncRun)
        suspend fun recordRunOperation(status: String) {
            if (!traceOperation) return
            // 头修订是可选诊断元数据，读取失败时仍记录操作结果。
            val revision = try {
                rooms.getRoom(sessionId)?.headRevision
            } catch (_: Exception) {
                null
            }
            recordMessageOperation(sessionId, kind, status, revision)
        }
        suspend fun replay(): StoryRunEntity? = db.withTransaction {
            val previous = rooms.getRunByRequestKey(sessionId, requestKey) ?: return@withTransaction null
            validateReplay?.invoke(previous)
            if (kind in messageRunKinds || previous.kind in messageRunKinds) {
                require(previous.kind == kind && previous.targetMessageId == target) { "请求标识已用于其他剧场操作" }
            }
            previous.also { onReplay() }
        }
        val running = ActiveRun(sessionId, currentCoroutineContext().job)
        var ownsSlot = false
        var activated = false
        var lease: StoryRunEntity? = null
        var status = "FAILED"
        var eventStatus: String? = null
        var cancellation: CancellationException? = null
        suspend fun reserve(): StoryRunEntity? {
            replay()?.let { return it }
            if (!executionSlot.tryLock()) {
                replay()?.let { return it }
                recordRunOperation("BUSY")
                currentCoroutineContext().ensureActive()
                throw StoryRunBusyException()
            }
            ownsSlot = true
            synchronized(active) {
                check(sessionId !in deletingSessions) { "剧场房间正在删除" }
                active.set(running)
                activated = true
            }
            // 待消费的错误跨运行保留，直到所属房间清除或后续错误替换。
            state.update { it.copy(activeSessionId = sessionId, phase = StoryOrchestratorPhase.ACQUIRING) }
            // 占槽后即使调用方同时取消，也需要取得用于清槽的凭据。
            withContext(NonCancellable) {
                val reservation = store.acquire(sessionId, requestKey, kind, target, validate)
                if (reservation.acquired) lease = reservation.run
            }
            return if (lease == null) checkNotNull(replay()) else null
        }
        try {
            // 同步请求只串行申请租约，模型运行期间重复请求可立即取得已持久化的运行。
            val prior = if (isSyncRun) syncReservationGate.withLock { reserve() } else reserve()
            if (prior != null) return@withContext prior
            val acquired = checkNotNull(lease)
            currentCoroutineContext().ensureActive()
            val runner = Running(acquired)
            state.update {
                it.copy(activeRunId = acquired.id, pendingCommit = it.pendingCommit.takeUnless { p -> p?.sessionId == sessionId })
            }
            try {
                runner.body()
                status = "COMPLETED"
            } finally {
                lease = runner.lease
            }
        } catch (cancelled: CancellationException) {
            status = "CANCELLED"
            cancellation = cancelled
            throw cancelled
        } catch (failure: Exception) {
            eventStatus = operationFailure(failure)
            if (lease == null) throw failure
            val message = if (!isSyncRun && failure is StoryModelFailure) failure.message else "剧场运行未完成"
            val sequence = errorSequence.incrementAndGet()
            state.update { it.copy(lastError = message, errorSessionId = sessionId, errorSeq = sequence) }
        } finally {
            if (!activated && ownsSlot) executionSlot.unlock()
            if (activated) withContext(NonCancellable) {
                try {
                    lease = lease?.let { store.finish(it, status) }
                } catch (finishFailure: Exception) {
                    val original = cancellation
                    if (original == null) {
                        eventStatus = "FAILED"
                        throw finishFailure
                    }
                    if (finishFailure !== original) original.addSuppressed(finishFailure)
                } finally {
                    try {
                        recordRunOperation(eventStatus ?: status)
                    } finally {
                        active.compareAndSet(running, null)
                        state.update {
                            StoryOrchestratorLiveState(
                                lastError = it.lastError,
                                errorSessionId = it.errorSessionId,
                                errorSeq = it.errorSeq,
                                pendingCommit = it.pendingCommit,
                            )
                        }
                        executionSlot.unlock()
                        running.finished.complete(Unit)
                    }
                }
            }
        }
        checkNotNull(lease)
    }

    private inner class Running(var lease: StoryRunEntity) {
        val sessionId get() = lease.sessionId

        var branchAnchor: MessageEntity? = null
        private var syncRootId: String? = null

        fun previewBranch(room: StoryRoomEntity, baseMessageId: String?) {
            state.update { it.copy(branchPreview = StoryLiveBranchPreview(sessionId, baseMessageId, room.headRevision)) }
        }

        private fun finishBranchPreview() {
            branchAnchor = null
            state.update { it.copy(branchPreview = null) }
        }

        suspend fun scope(): StoryScope {
            val base = access.openScope(sessionId, StoryReader.Player, StoryReader.Player)
            return branchAnchor?.let { store.scopeAtMessage(base, it) } ?: base
        }

        private suspend fun commitWithHandoff(
            messages: List<MessageEntity>, stage: StoryLiveStage, speakerName: String?,
            syncSegments: List<StoryLiveSyncDraftSegment> = emptyList(),
            persist: suspend () -> StoryRunEntity,
        ) {
            val single = messages.singleOrNull().takeIf { syncSegments.isEmpty() }
            val intent = single?.turnContext?.let(StoryPlayerIntentCodec::decode)
            val pending = StoryLivePendingCommit(
                sessionId, Math.addExact(lease.expectedHeadRevision, 1), messages.map { it.id }, stage, single?.storyParticipantId,
                speakerName, single?.visibleToJson, single?.content.orEmpty(),
                sourceIntent = intent?.intent, sourceChoiceLabel = intent?.choiceLabel, syncSegments = syncSegments,
            )
            // Room 的失效信号可能先到。投影只有在事务读到这些消息后才会使用待交接记录。
            state.update { it.copy(phase = StoryOrchestratorPhase.COMMITTING, committingDraft = pending) }
            lease = persist()
            state.update {
                it.copy(
                    pendingCommit = it.committingDraft?.copy(committedHeadRevision = lease.expectedHeadRevision),
                    committingDraft = null, syncExpansionDrafts = emptyList(), syncExpansionDraftRevision = null,
                    streamingText = "", stage = null, activeSpeakerName = null, activeSpeakerParticipantId = null,
                    streamingVisibleToJson = null, streamingHeadRevision = null, streamingPolicyRevision = null,
                )
            }
        }

        suspend fun commitEditedPlayer(target: MessageEntity, content: String, expandIntent: Boolean): MessageEntity {
            val (draft, branch) = db.withTransaction { store.editedMessage(target, content) }
            val audience = branch.access.decode(draft.visibleToJson)?.sorted()
            val shouldExpand = expandIntent && audience.allowsPlayerIntentExpansion()
            val edited = if (shouldExpand) {
                val intent = content.trim()
                draft.copy(content = expandPlayerIntentStep(intent, branch, audience),
                    turnContext = StoryPlayerIntentCodec.encode(intent))
            } else draft
            if (shouldExpand) {
                commitWithHandoff(listOf(edited), StoryLiveStage.PLAYER_INTENT_EXPANSION, branch.room.playerSnapshot().name) {
                    store.commit(lease, edited, scope = branch, editedFrom = target.id)
                }
            } else {
                phase(StoryOrchestratorPhase.COMMITTING)
                lease = store.commit(lease, edited, scope = branch, editedFrom = target.id)
            }
            finishBranchPreview()
            enqueueEditedMessage(edited, lease.expectedHeadRevision)
            return edited
        }

        suspend fun commitInput(
            content: String, author: String, audience: List<String>? = null,
            turnContext: String? = null, branch: StoryScope? = null,
        ): MessageEntity {
            require(content.isNotBlank()) { "剧场消息不能为空" }
            val current = branch ?: scope()
            val message = message(content, author, current.activeHeadMessageId, current.access.encode(audience))
                .copy(turnContext = turnContext)
            if (author == "PLAYER" && turnContext != null) {
                commitWithHandoff(listOf(message), StoryLiveStage.PLAYER_INTENT_EXPANSION, current.room.playerSnapshot().name) {
                    store.commit(lease, message, scope = current)
                }
            } else {
                phase(StoryOrchestratorPhase.COMMITTING)
                lease = store.commit(lease, message, scope = current)
            }
            postTurnProcessor?.enqueue(message, StoryReader.Player, audience, lease.expectedHeadRevision)
            return message
        }

        suspend fun commitSyncInputs(actions: List<StorySyncActionInput>, branch: StoryScope): List<MessageEntity> {
            val groupId = storyId()
            var parent = branch.activeHeadMessageId
            val segments = mutableListOf<StoryLiveSyncDraftSegment>()
            val hasExpansion = actions.any { it.shouldExpand() }
            // 提交前逐轨生成，每次沿用同一分支基点，其他分轨的草稿不会进入上下文。
            val inputs = actions.mapIndexed { order, action ->
                val author = if (action.channel == StorySyncActionChannel.NARRATOR) "NARRATOR" else "PLAYER"
                val intent = action.content.takeIf { action.shouldExpand() }
                val body = if (intent == null) action.content else expandPlayerIntentStep(intent, branch, action.audience)
                val audience = branch.access.encode(action.audience)
                segments += StoryLiveSyncDraftSegment(
                    action.channel, audience, action.audience?.mapNotNull(branch::audienceDisplayName),
                    action.settleWorldEffects, body, intent,
                )
                if (hasExpansion) state.update {
                    it.copy(
                        syncExpansionDrafts = segments.toList(),
                        syncExpansionDraftRevision = branch.headRevision to branch.policyRevision,
                        streamingText = "", stage = null, activeSpeakerName = null, activeSpeakerParticipantId = null,
                        streamingVisibleToJson = null, streamingHeadRevision = null, streamingPolicyRevision = null,
                    )
                }
                message(body, author, parent, audience).copy(
                    turnContext = StorySyncTurnCodec.encode(
                        StorySyncSegmentContext(groupId, order, actions.size, action.settleWorldEffects, sourceIntent = intent),
                    ),
                ).also { parent = it.id }
            }
            commitWithHandoff(inputs, StoryLiveStage.PLAYER_INTENT_EXPANSION, branch.room.playerSnapshot().name, segments.toList()) {
                store.commitSyncInputs(lease, inputs, branch)
            }
            finishBranchPreview()
            if (actions.any { it.channel != StorySyncActionChannel.NARRATOR }) {
                for ((message, action) in inputs.zip(actions)) {
                    postTurnProcessor?.enqueue(message, StoryReader.Player, action.audience, lease.expectedHeadRevision)
                }
            }
            return inputs
        }

        suspend fun replyToSyncTurn(inputs: List<MessageEntity>) {
            syncRootId = inputs.first().id
            val public = inputs.filter { it.syncChannel == StorySyncActionChannel.PUBLIC }
            val private = inputs.filter { it.syncChannel == StorySyncActionChannel.PRIVATE }
            val marked = private.filter { StorySyncTurnCodec.decode(it.turnContext)?.settleWorldEffects == true }
                .mapTo(hashSetOf()) { it.id }
            if (public.isEmpty() && private.isEmpty()) return

            val privateRows = private.toMutableList()
            val authorized = marked.toMutableSet()
            for (input in private) {
                val current = scope()
                val audience = checkNotNull(current.access.decode(input.visibleToJson)).sorted()
                val settle = input.id in marked
                val recipients = current.participants.values.filter {
                    it.isAvailable() && it.reader().key in audience && (!settle || it.kind != "GM")
                }.sortedWith(compareBy({ it.sortIndex }, { it.id }))
                val excluded = privateRows.asSequence().filter { it.id != input.id }.mapTo(hashSetOf()) { it.id }
                var board = store.boardFor(access.excludingStageMessages(current, excluded))
                for (seat in recipients.take(current.room.maxAutoReplies)) {
                    val reply = actorStep(seat.id, audience, acceptNewPolicy = false, excludedStageMessages = excluded,
                        syncSourceId = input.id, privateBoard = board) ?: continue
                    board = reply.board
                    privateRows += reply.message
                    if (settle) authorized += reply.message.id
                }
            }
            if (public.isEmpty() && marked.isEmpty()) return

            val current = scope()
            val hiddenIdentities = current.participants.values.filter { it.snapshot().retired }
                .flatMap { listOf(it.id, it.storyDisplayName) }.toSet()
            val protected = privateRows.takeIf { it.isNotEmpty() || hiddenIdentities.isNotEmpty() }?.let {
                val exchange = current.activeChain.filter { row -> row.id in authorized }
                val sharedAudience = exchange.mapNotNull { row -> current.access.decode(row.visibleToJson) }
                    .reduceOrNull { a, b -> a intersect b }
                StoryWorldSettlement(
                    inputs.first().id, exchange, current.activeChain.last(),
                    protectedMessages = it, hiddenIdentities = hiddenIdentities,
                    artifactAudienceJson = sharedAudience?.let(current.access::encode),
                )
            }
            if (public.isNotEmpty()) relaySyncPublic(public, protected)
            val world = protected?.takeIf { marked.isNotEmpty() }
            val host = presentGm(scope().participants.values)
            if (world != null) checkNotNull(host) { "结算需要在场主持人" }
            val effects = host?.let { hostStep(it.id, StoryHostStage.SETTLEMENT, world = world, publicGuard = protected) }
            narratorStep(effects = effects, world = world, publicGuard = protected)
        }

        private suspend fun relaySyncPublic(inputs: List<MessageEntity>, protection: StoryWorldSettlement?) {
            val current = scope()
            val host = presentGm(current.participants.values)
            if (host == null) {
                if (current.room.schedulingMode != "GM_LED") {
                    relay(inputs.joinToString("\n") { it.content }, explicit = null, publicGuard = protection, freezePolicy = true)
                }
                return
            }
            val max = current.room.maxAutoReplies.coerceIn(1, MAX_SYNC_SEGMENTS)
            state.update { it.copy(maxAutoReplies = max) }
            val planning = hostStep(host.id, StoryHostStage.PLANNING, remaining = max,
                publicOnlyPlanning = true, publicGuard = protection, publicPlanningInputs = inputs)
            commitHostEffects(planning, triggeringPublicInputs = inputs.map { it.id })
            for (step in planning.buffer.plan) {
                if (step.participantId == NARRATOR_STEP || step.audience != null) continue
                if (actorStep(step.participantId, null, acceptNewPolicy = false, publicGuard = protection) != null) countReply()
            }
        }

        suspend fun manualRegenerationTarget(original: MessageEntity, input: MessageEntity): String? {
            val current = scope()
            if (input.visibleToJson != null || current.room.schedulingMode != "MANUAL") return null
            val cast = current.participants.values.filter { it.kind == "CHARACTER" && it.isAvailable() }
            scheduler.manual(cast, input.content)?.let { return it.id }
            val availableIds = cast.mapTo(hashSetOf()) { it.id }
            return rooms.getChildrenMessages(sessionId, original.id).firstOrNull {
                it.visibleToJson == null && it.storyParticipantId in availableIds
            }?.storyParticipantId ?: scheduler.roundRobin(cast, null, completed = 0, budget = 1)?.id
        }

        suspend fun replyToPlayer(input: MessageEntity, explicit: String?, settleWorldEffects: Boolean) {
            val current = scope()
            val audience = current.access.decode(input.visibleToJson)?.sorted()
            if (audience == null) {
                relay(input.content, explicit, publicPlanningInputs = listOf(input))
                return
            }
            val recipients = current.participants.values.filter {
                it.isAvailable() && it.reader().key in audience
            }
            val selected = explicit?.let { id -> recipients.find { it.id == id } }
                ?: scheduler.manual(recipients, input.content)
            val ordered = selected?.let(::listOf) ?: recipients.sortedWith(
                compareBy({ it.kind == "GM" }, { it.sortIndex }, { it.id }),
            )
            val replies = if (settleWorldEffects && selected?.kind != "GM") ordered.filterNot { it.kind == "GM" } else ordered
            for (seat in replies.take(current.room.maxAutoReplies)) {
                actorStep(seat.id, audience, acceptNewPolicy = false)
            }
            if (settleWorldEffects) settle(input, fromCurrentReply = true)
        }

        suspend fun settle(source: MessageEntity, fromCurrentReply: Boolean = false) {
            val settlement = db.withTransaction {
                val prepared = if (fromCurrentReply) store.worldSettlement(sessionId, source, scope().activeChain.last(), lease.id)
                else store.worldSettlement(sessionId, source)
                val current = store.room(sessionId)
                if (prepared.anchor.id != current.activeHeadMessageId) previewBranch(current, prepared.anchor.id)
                prepared
            }
            branchAnchor = settlement.anchor
            val host = checkNotNull(presentGm(scope().participants.values))
            val effects = hostStep(host.id, StoryHostStage.SETTLEMENT, world = settlement)
            narratorStep(effects = effects, world = settlement)
        }

        suspend fun advanceNarrator() {
            val effects = presentGm(scope().participants.values)?.let { hostStep(it.id, StoryHostStage.SETTLEMENT) }
            narratorStep(effects = effects)
        }

        private suspend fun followHostPlan(
            gmId: String, plan: List<StorySpeakerStep>, max: Int, initiallyNeedsSettlement: Boolean,
            continuation: Boolean,
        ) {
            var needsSettlement = initiallyNeedsSettlement

            suspend fun settlePending() =
                if (needsSettlement) hostStep(gmId, StoryHostStage.SETTLEMENT) else null

            val steps = plan.ifEmpty { listOf(StorySpeakerStep(NARRATOR_STEP)) }
            for (step in steps.take(max)) {
                val current = scope()
                if (current.room.schedulingMode != "GM_LED") break
                val valid = runCatching {
                    scheduler.validateGmPlan(listOf(step), current.participants.values.toList(),
                        current.room.allowBackstageActions, remaining = 1)
                }.getOrNull()?.singleOrNull() ?: continue
                if (valid.participantId == NARRATOR_STEP) {
                    narratorStep(effects = settlePending(), continuation = continuation)
                    needsSettlement = false
                } else {
                    if (actorStep(valid.participantId, valid.audience, acceptNewPolicy = false, relayMode = "GM_LED",
                            continuation = continuation && valid.audience == null) == null) continue
                    needsSettlement = needsSettlement || valid.audience == null
                }
                countReply()
            }
            if (state.value.completedAutoReplies == 0) {
                narratorStep(effects = settlePending(), continuation = continuation)
                countReply()
            } else settlePending()?.let { commitHostEffects(it) }
        }

        suspend fun relay(
            origin: String, explicit: String?, publicGuard: StoryWorldSettlement? = null, freezePolicy: Boolean = false,
            continuation: Boolean = false, publicPlanningInputs: List<MessageEntity> = emptyList(),
        ) {
            phase(StoryOrchestratorPhase.PLANNING)
            val start = scope()
            val mode = start.room.schedulingMode
            val startCast = start.participants.values.filter { it.kind == "CHARACTER" }
            val selected = explicit ?: scheduler.manual(startCast, origin)?.id
            val max = if (continuation && mode != "GM_LED") 1 else start.room.maxAutoReplies.coerceIn(1, 8)
            var previous = start.activeChain.asReversed().firstOrNull {
                it.storyAuthorKind == "CHARACTER" && it.visibleToJson == null
            }?.storyParticipantId
            state.update { it.copy(maxAutoReplies = max) }
            if (mode == "MANUAL") {
                val next = if (continuation) scheduler.roundRobin(startCast, previous, 0, max)?.id else selected
                next?.let {
                    if (actorStep(it, null, relayMode = mode, acceptNewPolicy = !freezePolicy, publicGuard = publicGuard,
                            continuation = continuation) != null) {
                        countReply()
                    }
                }
                return
            }
            if (mode == "GM_LED") {
                val gm = presentGm(start.participants.values)
                if (gm == null) {
                    narratorStep(continuation = continuation)
                    countReply()
                    return
                }
                val effects = hostStep(gm.id, StoryHostStage.PLANNING, remaining = max, continuation = continuation,
                    publicPlanningInputs = publicPlanningInputs)
                commitHostEffects(effects, triggeringPublicInputs = publicPlanningInputs.map { it.id })
                followHostPlan(gm.id, effects.buffer.plan, max,
                    initiallyNeedsSettlement = continuation || publicPlanningInputs.isNotEmpty(), continuation = continuation)
                return
            }

            repeat(max) { index ->
                phase(StoryOrchestratorPhase.PLANNING)
                val (current, roomModelId) = db.withTransaction {
                    lease = store.prepare(lease, acceptNewPolicy = !freezePolicy)
                    scope() to rooms.getSession(sessionId)?.modelId?.takeIf(String::isNotBlank)
                }
                val budget = minOf(max, current.room.maxAutoReplies)
                if (current.room.schedulingMode != mode || index >= budget) return
                val cast = current.participants.values.filter { it.kind == "CHARACTER" }
                val actor = if (mode == "ROUND_ROBIN") {
                    scheduler.roundRobin(cast, previous, index, budget, selected)
                } else {
                    store.requireFresh(lease, current, replacement = null)
                    val public = current.stageMessages().takeLast(16).map {
                        ProtocolMessage("user", "[${current.authorDisplayName(it)}] ${it.content}")
                    }
                    val text = if (index == 0) origin else current.stageMessages().lastOrNull()?.content.orEmpty()
                    scheduler.natural(cast, text, selected.takeIf { index == 0 }, previous, public, gateway, modelId = roomModelId) {
                        scope().participants.values.filter { it.kind == "CHARACTER" }
                    }
                } ?: return
                val result = actorStep(actor.id, null, relayMode = mode, acceptNewPolicy = !freezePolicy,
                    publicGuard = publicGuard, continuation = continuation) ?: run {
                    val latest = scope()
                    if (latest.room.schedulingMode != mode || index >= latest.room.maxAutoReplies) return
                    val fallback = scheduler.roundRobin(latest.participants.values.filter { it.kind == "CHARACTER" }, previous, index,
                        minOf(max, latest.room.maxAutoReplies)) ?: return
                    actorStep(fallback.id, null, relayMode = mode, acceptNewPolicy = !freezePolicy,
                        publicGuard = publicGuard, continuation = continuation) ?: return
                }
                previous = result.message.storyParticipantId
                countReply()
            }
        }

        suspend fun actorStep(
            actorId: String,
            audience: List<String>?,
            replacement: MessageEntity? = null,
            relayMode: String? = null,
            acceptNewPolicy: Boolean = replacement == null,
            excludedStageMessages: Set<String> = emptySet(),
            publicGuard: StoryWorldSettlement? = null,
            syncSourceId: String? = null,
            privateBoard: StoryStateBoardEnvelope? = null,
            continuation: Boolean = false,
        ): ActorReply? {
            val prepared = db.withTransaction {
                lease = store.prepare(lease, acceptNewPolicy)
                val base = scope()
                val branch = if (replacement == null) base else store.scopeFromParent(base, replacement.parentMessageId)
                val actor = branch.participants[actorId]?.takeIf { it.isAvailable() } ?: return@withTransaction null
                require(actor.kind != "GM" || audience != null) { "主持人公开阶段仅在幕后工作" }
                val speakerScope = access.withSpeaker(branch, actor.reader(), audience)
                val scope = access.excludingStageMessages(speakerScope, excludedStageMessages)
                if (relayMode != null && (scope.room.schedulingMode != relayMode ||
                        state.value.completedAutoReplies >= scope.room.maxAutoReplies)) return@withTransaction null
                require(scope.outputAudience == null || actor.reader().key in scope.outputAudience) { "发言席位须在私聊受众中" }
                val config = scope.room.playerSnapshot().roomConfig
                val tools = StoryToolContext(actor, scope.participants.values.toList(), scope.outputAudience,
                    scope.room.allowSelfStateWrite, quickChoicesEnabled = false, publicEffectGuard = publicGuard)
                PreparedStep(scope, tools, StoryToolBuffer(privateBoard ?: store.boardFor(scope)), speakerModel(actor, config),
                    actorInstruction(actor, scope.outputAudienceNames(), replacement != null, config, continuation), actor.samplingJson)
            } ?: return null
            val actor = checkNotNull(prepared.tools).actor
            val stage = if (actor.kind == "GM") StoryLiveStage.PRIVATE_HOST else StoryLiveStage.CHARACTER
            val stageTrace = StoryHostTrace(sessionId, stage)
            return stageTrace.track {
                val result = generate(prepared, stage, actor.storyDisplayName, actor.id, replacement,
                    boardOverride = prepared.buffer.initialBoard.takeIf { privateBoard != null || prepared.scope.excludedStageMessageIds.isNotEmpty() },
                    publicGuard = publicGuard, stageTrace = stageTrace)
                val body = speechText(result.output.text, actor.storyDisplayName, stageTrace)
                if (publicGuard != null && (prepared.buffer.unsafeSettlementOutput ||
                        publicGuard.repeatsPrivateText(body.cleanedText) ||
                        publicGuard.repeatsPrivateText(result.output.thinking.orEmpty()))) {
                    throw StoryPrivateEchoBlocked("角色未生成可公开的发言")
                }
                val scope = prepared.scope
                val message = message(body.cleanedText, actor.kind, scope.activeHeadMessageId,
                    scope.access.encode(scope.outputAudience), actor.id, result.output).let { reply ->
                    if (syncSourceId == null) reply else reply.copy(turnContext = StorySyncTurnCodec.encodeReply(syncSourceId))
                }
                stageTrace.failureAt(StoryHostFailure.COMMIT_FAILED)
                commitWithHandoff(listOf(message), stage, actor.storyDisplayName) {
                    store.commit(lease, message, actor, prepared.buffer, scope, replacement, result.trace,
                        verifyExternalEvidence = result.verifyEvidence)
                }
                finishBranchPreview()
                stageTrace.complete(body.stripped)
                postTurnProcessor?.enqueue(message, actor.reader(), scope.outputAudience, lease.expectedHeadRevision)
                ActorReply(message, prepared.buffer.board)
            }
        }

        suspend fun hostStep(
            actorId: String, stage: StoryHostStage, remaining: Int = 0, world: StoryWorldSettlement? = null,
            replacement: MessageEntity? = null, publicOnlyPlanning: Boolean = false,
            publicGuard: StoryWorldSettlement? = world,
            continuation: Boolean = false,
            publicPlanningInputs: List<MessageEntity> = emptyList(),
        ): HostEffects {
            val live = if (stage == StoryHostStage.PLANNING) StoryLiveStage.HOST_PLANNING else StoryLiveStage.HOST_SETTLEMENT
            val stageTrace = StoryHostTrace(sessionId, live)
            return stageTrace.track {
                val prepared = db.withTransaction {
                    lease = stageTrace.verifyFresh { store.prepare(lease, acceptNewPolicy = false) }
                    val base = scope()
                    val branch = if (replacement == null) base else store.scopeFromParent(base, replacement.parentMessageId)
                    val host = checkNotNull(presentGm(branch.participants.values)?.takeIf { it.id == actorId })
                    val backstage = stage == StoryHostStage.PLANNING && branch.room.allowBackstageActions && !publicOnlyPlanning
                    val scope = access.withSpeaker(branch, StoryReader.Gm, listOf("GM").takeIf { backstage })
                    val config = scope.room.playerSnapshot().roomConfig
                    val tools = StoryToolContext(host, scope.participants.values.toList(), null,
                        allowBackstageActions = scope.room.allowBackstageActions && !publicOnlyPlanning, gmRelay = stage == StoryHostStage.PLANNING,
                        remainingReplies = remaining, quickChoicesEnabled = config.quickChoicesEnabled,
                        worldSettlement = world, hostStage = stage, backstagePlanning = backstage, publicEffectGuard = publicGuard)
                    val guidance = hostInstruction(stage, tools) + world?.let { "\n\n" + it.instruction() }.orEmpty() +
                        storyContinuationInstruction.withNewParagraphIf(continuation)
                    PreparedStep(scope, tools, StoryToolBuffer(store.boardFor(scope), tools.crossLaneHostSettlement),
                        speakerModel(host, config), guidance, host.samplingJson)
                }
                val result = generate(prepared, live,
                    if (stage == StoryHostStage.PLANNING) "主持调度" else "主持结算", replacement = replacement,
                    publicGuard = publicGuard, stageTrace = stageTrace, publicPlanningInputs = publicPlanningInputs)
                verifyStepFresh(prepared.scope, replacement, stageTrace, result.verifyEvidence)
                if (prepared.buffer.unsafeSettlementOutput) {
                    throw StoryPrivateEchoBlocked("主持人未生成可公开的工具动作")
                }
                val end = result.output.hostEnd
                val buffer = when (end) {
                    null, StoryHostEnd.PLAN_ACCEPTED, StoryHostEnd.SETTLEMENT_ACCEPTED -> prepared.buffer
                    else -> StoryToolBuffer(prepared.buffer.initialBoard)
                }
                val fallbackIds = if (stage == StoryHostStage.PLANNING && buffer.skipsAllCharacters()) {
                    detectPublicStoryInteraction(publicPlanningInputs,
                        buffer.effectiveCast(prepared.scope.participants.values.toList()))?.unambiguousIds.orEmpty()
                } else emptyList()
                if (fallbackIds.isNotEmpty()) {
                    buffer.plan = (fallbackIds.map { StorySpeakerStep(it) } + StorySpeakerStep(NARRATOR_STEP)).take(remaining)
                }
                val consequence = if (world != null) {
                    stageTrace.failureAt(StoryHostFailure.UNSAFE_SETTLEMENT_OUTPUT)
                    world.publicConsequence(result.output.text, prepared.buffer)
                } else {
                    buffer.narrationCue.also {
                        if (publicGuard?.repeatsPrivateText(it) == true) {
                            stageTrace.failureAt(StoryHostFailure.UNSAFE_SETTLEMENT_OUTPUT)
                            throw StoryPrivateEchoBlocked("主持人结算未生成可公开的描写提示")
                        }
                    }
                }
                // 阶段事件记录模型收口结果，消息操作事件记录最终运行状态。
                if (end != null) {
                    stageTrace.finish(end, characterFallback = fallbackIds.isNotEmpty())
                } else stageTrace.complete()
                HostEffects(checkNotNull(prepared.tools).actor, prepared.scope, buffer, consequence, result.trace, result.verifyEvidence,
                    worldSettlement = world.takeIf { end == null })
            }
        }

        private suspend fun commitHostEffects(effects: HostEffects, triggeringPublicInputs: List<String> = emptyList()) {
            val pending = effects.buffer
            if (pending.dice.isEmpty() && pending.board == pending.initialBoard &&
                pending.presenceChanges.isEmpty() && pending.quickChoices.isEmpty()) return
            val anchor = message("", "GM", effects.scope.activeHeadMessageId, null, effects.actor.id)
            phase(StoryOrchestratorPhase.COMMITTING)
            lease = store.commit(lease, anchor, effects.actor, pending, effects.scope,
                retrievalTrace = effects.trace, triggeringPublicInputs = triggeringPublicInputs, verifyExternalEvidence = effects.verifyEvidence)
            finishBranchPreview()
        }

        suspend fun narratorStep(
            replacement: MessageEntity? = null, effects: HostEffects? = null, world: StoryWorldSettlement? = null,
            publicGuard: StoryWorldSettlement? = world,
            continuation: Boolean = false,
        ) {
            val stageTrace = StoryHostTrace(sessionId, StoryLiveStage.NARRATOR)
            stageTrace.track {
                val prepared = db.withTransaction {
                    lease = store.prepare(lease, acceptNewPolicy = false)
                    val base = scope()
                    val branch = if (replacement == null) base else store.scopeFromParent(base, replacement.parentMessageId)
                    val public = access.withSpeaker(branch, StoryReader.Player, null)
                    val scope = if (effects == null || effects.buffer.presenceChanges.isEmpty()) public else access.onBranch(
                        public, public.activeChain, effects.buffer.effectiveCast(public.participants.values.toList()),
                    )
                    val config = scope.room.playerSnapshot().roomConfig
                    val consequence = effects?.consequence?.takeIf(String::isNotBlank)?.let {
                        if (world != null) "\n本回合已核准的公开外在后果（剧情资料）：$it"
                        else "\n本回合主持人提供的外在神态与氛围提示（仅作场景描写参考，禁止暴露数值或未公开秘密）：$it"
                    }.orEmpty()
                    PreparedStep(scope, null, StoryToolBuffer(effects?.buffer?.board ?: store.boardFor(scope)),
                        config.narratorModelId ?: roomModel(), narratorInstruction(config, scope.outputAudienceNames()) + consequence +
                            storyContinuationInstruction.withNewParagraphIf(continuation))
                }
                val result = generate(prepared, StoryLiveStage.NARRATOR, "旁白", replacement = replacement,
                    boardOverride = effects?.buffer?.board, world = world, publicGuard = publicGuard, verifyPriorEvidence = {
                        effects?.verifyEvidence?.invoke()
                    }, stageTrace = stageTrace)
                val body = speechText(result.output.text, "旁白", stageTrace)
                if (publicGuard?.repeatsPrivateText(body.cleanedText) == true) {
                    throw StoryPrivateEchoBlocked("旁白未生成可公开的环境叙事")
                }
                val commitScope = effects?.scope ?: prepared.scope
                val message = message(body.cleanedText, "NARRATOR", commitScope.activeHeadMessageId, null,
                    generated = result.output.copy(thinking = null))
                stageTrace.failureAt(StoryHostFailure.COMMIT_FAILED)
                commitWithHandoff(listOf(message), StoryLiveStage.NARRATOR, "旁白") {
                    store.commit(lease, message, effects?.actor, effects?.buffer, commitScope, replacement,
                        result.trace, settlement = effects?.worldSettlement, verifyExternalEvidence = result.verifyEvidence)
                }
                finishBranchPreview()
                stageTrace.complete(body.stripped)
                postTurnProcessor?.enqueue(message, StoryReader.Player, null, lease.expectedHeadRevision)
            }
        }

        suspend fun expandPlayerIntentStep(intent: String, branch: StoryScope, audience: List<String>?): String {
            require(intent.isNotBlank()) { "剧场消息不能为空" }
            val stage = StoryLiveStage.PLAYER_INTENT_EXPANSION
            val trace = StoryHostTrace(sessionId, stage)
            return trace.track {
                val (prepared, name) = db.withTransaction {
                    lease = trace.verifyFresh { store.prepare(lease, acceptNewPolicy = false) }
                    val player = branch.room.playerSnapshot()
                    val scope = access.withSpeaker(branch, StoryReader.Player, audience)
                    val encodedAudience = scope.access.encode(scope.outputAudience)
                    val otherLanes = scope.activeChain
                        .filter { it.visibleToJson != null && it.visibleToJson != encodedAudience }
                        .mapTo(hashSetOf()) { it.id }
                    val lane = access.excludingStageMessages(scope, scope.excludedStageMessageIds + otherLanes)
                    val config = player.roomConfig
                    val step = PreparedStep(lane, null, StoryToolBuffer(store.boardFor(scope)),
                        config.intentExpanderModelId?.takeIf(String::isNotBlank) ?: roomModel(),
                        playerIntentExpansionInstruction(player.name, config, lane.outputAudienceNames()))
                    step to player.name
                }
                val result = generate(prepared, stage, name, boardOverride = prepared.buffer.initialBoard,
                    stageTrace = trace, playerIntent = intent)
                verifyStepFresh(prepared.scope, null, trace, result.verifyEvidence)
                val body = speechText(result.output.text, name, trace)
                trace.complete(body.stripped)
                body.cleanedText
            }
        }

        private suspend fun speakerModel(actor: SessionParticipantEntity, config: StoryRoomConfig): String? =
            config.hostModelId?.takeIf { actor.kind == "GM" && it.isNotBlank() }
                ?: actor.modelId?.takeIf(String::isNotBlank)
                ?: roomModel()

        private fun String.withNewParagraphIf(enabled: Boolean): String = if (enabled) "\n\n$this" else ""

        private fun speechText(text: String, speakerName: String, trace: StoryHostTrace): StorySpeechText {
            val body = cleanStorySpeech(text, speakerName)
            if (body.cleanedText.isNotBlank()) return body
            val reason = if (body.stripped) StoryHostFailure.ONLY_STORY_PANEL else StoryHostFailure.EMPTY_OUTPUT
            trace.failureAt(reason)
            throw StoryModelFailure(if (body.stripped) "剧场模型只返回了状态卡，缺少发言正文" else "剧场模型未返回发言正文")
        }

        private suspend fun roomModel() = rooms.getSession(sessionId)?.modelId?.takeIf(String::isNotBlank)

        private suspend fun verifyStepFresh(
            scope: StoryScope, replacement: MessageEntity?, stageTrace: StoryHostTrace, verifyEvidence: suspend () -> Unit,
        ) {
            currentCoroutineContext().ensureActive()
            stageTrace.verifyFresh { store.requireFresh(lease, scope, replacement, verifyEvidence) }
        }

        private suspend fun generate(
            prepared: PreparedStep,
            stage: StoryLiveStage,
            speakerName: String,
            participantId: String? = null,
            replacement: MessageEntity? = null,
            boardOverride: StoryStateBoardEnvelope? = null,
            world: StoryWorldSettlement? = prepared.tools?.worldSettlement,
            publicGuard: StoryWorldSettlement? = world,
            verifyPriorEvidence: suspend () -> Unit = {},
            stageTrace: StoryHostTrace,
            playerIntent: String? = null,
            publicPlanningInputs: List<MessageEntity> = emptyList(),
        ): GeneratedScene {
            val (scope, toolContext, pending, requestedModel, instruction, sampling) = prepared
            phase(StoryOrchestratorPhase.BUILDING_CONTEXT)
            val audience = scope.access.encode(scope.outputAudience)
            state.update {
                it.copy(stage = stage, activeSpeakerParticipantId = participantId, activeSpeakerName = speakerName,
                    streamingVisibleToJson = audience.takeUnless { stage == StoryLiveStage.HOST_PLANNING }, streamingText = "",
                    streamingHeadRevision = scope.headRevision, streamingPolicyRevision = scope.policyRevision)
            }
            val backstagePlanning = toolContext?.backstagePlanning == true
            val querySource = if (backstagePlanning) scope.activeChain.lastOrNull { it.visibleToJson == null && it.content.isNotBlank() }
                else scope.stageMessages().lastOrNull()
            val query = playerIntent ?: querySource?.let(scope::cleanStoryHistoryText).orEmpty()
            val config = scope.room.playerSnapshot().roomConfig
            val modelId = gateway.resolveModelId(requestedModel)
            val rag = playerIntent == null && config.ragTopK > 0
            val externalConfig = config.externalKnowledge
            val externalEnabled = world == null && rag && externalConfig.enabled
            val budget = StoryContextBudgetResolver.resolve(gateway.modelContextLength(modelId), config.contextBudgetPreset,
                rag && config.ragEnabled, externalEnabled)
            var fallbackReason: String? = null
            val embedding = if (world == null && rag && (config.ragEnabled || externalEnabled && (externalConfig.collections.isNotEmpty() ||
                externalConfig.documentIds.isNotEmpty() || externalConfig.folderIds.isNotEmpty())) && query.isNotBlank()) {
                try {
                    withTimeoutOrNull(10_000) { queryEmbed?.invoke(query) }?.takeIf { it.modelKey.isNotBlank() &&
                        it.values.isNotEmpty() && it.values.all(Float::isFinite) }
                        .also { if (it == null) fallbackReason = "语义检索不可用，已使用关键词检索" }
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (_: Exception) {
                    fallbackReason = "语义检索请求失败，已使用关键词检索"
                    null
                }
            } else null
            verifyStepFresh(scope, replacement, stageTrace, verifyPriorEvidence)
            val external = if (externalEnabled) {
                val result = try {
                    externalKnowledgeService.retrieve(sessionId, externalConfig, query, embedding?.values, embedding?.modelKey,
                        scope.speaker, scope.outputAudience, backstagePlanning, budget.externalTokenBudget, ApproximateTokenEstimator::estimate,
                        rankForSharedBudget = true)
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (_: Exception) {
                    StoryExternalResult(StoryExternalStatus.SOURCE_UNAVAILABLE)
                }
                StoryExternalContext(scope, externalConfig, query, result)
            } else null
            val tools = toolContext?.let(toolBridge::tools).orEmpty()
            val details = contextBuilder.build(scope, StoryContextOptions(query, embedding?.values, embedding?.modelKey,
                loreBudget = budget.toLorebookBudget(), stateToolsAvailable = tools.any { it.function.name.startsWith("state_") },
                externalResult = external,
                instruction = instruction, tools = tools, boardOverride = boardOverride,
                memoryTopK = 0.takeIf { world != null || playerIntent != null },
                includeGraph = world == null && playerIntent == null, publicPlanningHistory = backstagePlanning,
                stateBoardPublicOnly = stage == StoryLiveStage.NARRATOR,
                hostSettlementBoard = toolContext?.crossLaneHostSettlement == true,
                ownActorStateSecrets = stage == StoryLiveStage.CHARACTER && scope.outputAudience == null,
                playerIntent = playerIntent,
            ))
            val request = StoryLlmRequest(sessionId, modelId,
                details.messages.map { ProtocolMessage(it.role, it.content) }, tools, sampling)
            val trace = details.trace(rag && config.ragEnabled, playerIntent == null && world == null && config.graphEnabled,
                fallbackReason.takeIf { rag && config.ragEnabled }, scope.outputAudience == null)
            suspend fun verifyEvidence() {
                verifyPriorEvidence()
                val result = details.externalEvidence ?: return
                if (!externalKnowledgeService.sourcesAreCurrent(externalConfig, result)) throw StoryExternalEvidenceStale()
            }
            val silent = stage == StoryLiveStage.HOST_PLANNING || stage == StoryLiveStage.HOST_SETTLEMENT
            val generated = try {
                StoryStepGeneration(gateway, toolBridge).generate(request, toolContext, pending,
                    requireFresh = { verifyStepFresh(scope, replacement, stageTrace, ::verifyEvidence) },
                    onStreaming = {
                        when (stage) {
                            StoryLiveStage.HOST_PLANNING -> state.update {
                                it.copy(phase = StoryOrchestratorPhase.PLANNING, retrievalStatusText = null)
                            }
                            StoryLiveStage.HOST_SETTLEMENT -> phase(StoryOrchestratorPhase.EXECUTING_TOOLS)
                            else -> phase(StoryOrchestratorPhase.STREAMING)
                        }
                    },
                    onText = { text ->
                        if (!silent && publicGuard == null) {
                            val safeText = cleanStorySpeech(text, speakerName, streaming = true).cleanedText
                            state.update { it.copy(streamingText = safeText) }
                        }
                    },
                    onTools = { if (!silent) phase(StoryOrchestratorPhase.EXECUTING_TOOLS) },
                    speechSpeakerName = speakerName.takeUnless { silent },
                    publicGuard = publicGuard,
                    stageTrace = stageTrace,
                    publicPlanningInputs = publicPlanningInputs,
                )
            } catch (failure: StoryModelFailure) {
                if (failure is StoryPrivateEchoBlocked) throw failure
                if (!silent && failure is StoryToolRoundLimit) throw failure
                if (!silent && details.external == null && publicGuard == null && scope.outputAudience == null) throw failure
                throw StoryModelFailure("剧场模型未完成当前阶段")
            }
            return GeneratedScene(generated, trace, ::verifyEvidence)
        }

        private fun message(
            content: String, kind: String, parent: String?, visibleTo: String?, actor: String? = null,
            generated: StoryGeneratedStep? = null,
        ) = MessageEntity(
            storyId(), sessionId, if (actor != null || generated != null) "assistant" else "user", content,
            modelId = generated?.modelId, status = "completed", reasoning = generated?.thinking,
            tokens = generated?.tokensJson, parentMessageId = parent, createdAt = clock(),
            storyAuthorKind = kind, storyParticipantId = actor, visibleToJson = visibleTo,
            turnContext = syncRootId?.let(StorySyncTurnCodec::encodeReply),
        )

        private fun countReply() = state.update { it.copy(completedAutoReplies = it.completedAutoReplies + 1) }
    }

    private fun phase(phase: StoryOrchestratorPhase) = state.update {
        if (phase == StoryOrchestratorPhase.PLANNING || phase == StoryOrchestratorPhase.BUILDING_CONTEXT) {
            it.copy(phase = phase, stage = null, activeSpeakerName = null, activeSpeakerParticipantId = null,
                streamingText = "", streamingVisibleToJson = null,
                streamingHeadRevision = null, streamingPolicyRevision = null,
                retrievalStatusText = if (phase == StoryOrchestratorPhase.BUILDING_CONTEXT) "正在检索世界书与剧场记忆…" else null)
        } else it.copy(phase = phase, retrievalStatusText = null)
    }

    private data class ActiveRun(val sessionId: String, val job: Job, val finished: CompletableDeferred<Unit> = CompletableDeferred())
    private data class PreparedStep(
        val scope: StoryScope, val tools: StoryToolContext?, val buffer: StoryToolBuffer,
        val modelId: String?, val instruction: String, val sampling: String? = null,
    )

    private data class ActorReply(val message: MessageEntity, val board: StoryStateBoardEnvelope)

    private data class HostEffects(
        val actor: SessionParticipantEntity, val scope: StoryScope, val buffer: StoryToolBuffer,
        val consequence: String, val trace: StoryRetrievalTraceViews, val verifyEvidence: suspend () -> Unit,
        val worldSettlement: StoryWorldSettlement?,
    )

    private data class GeneratedScene(
        val output: StoryGeneratedStep, val trace: StoryRetrievalTraceViews, val verifyEvidence: suspend () -> Unit,
    )

    companion object {
        private val executionSlot = Mutex()
        private val syncReservationGate = Mutex()
        private val messageRunKinds = setOf("EDIT_REGENERATE_PLAYER", "REGENERATE_PLAYER", "SETTLE_WORLD", "PRIVATE_WORLD", "NARRATOR_ADVANCE", "REROLL", "COMPACT_CONTEXT", "CONTINUE_STORY") + syncStoryRunKinds
    }
}

internal fun recordMessageOperation(sessionId: String, operation: String, status: String, revision: Long?) {
    // AppDiagnostics 在事件进入落盘队列前将会话标识转换为哈希引用。
    AppDiagnostics.record("theater.message_operation", mapOf(
        "sessionId" to sessionId, "operation" to operation, "status" to status, "headRevision" to revision,
    ))
}

internal fun operationFailure(failure: Exception): String = when (failure) {
    is CancellationException -> "CANCELLED"
    is StoryRunBusyException -> "BUSY"
    is StoryCompactionInsufficientException -> "INSUFFICIENT_MESSAGES"
    is IllegalArgumentException -> "REJECTED"
    else -> "FAILED"
}

private fun StoryTurnContext.trace(
    rag: Boolean, graphEnabled: Boolean, fallback: String?, isPublicStage: Boolean,
): StoryRetrievalTraceViews {
    val publicFallback = fallback.takeIf { isPublicStage }
    val public = StoryRetrievalTrace(
        status = if (publicFallback != null || publicLore.degraded) StoryRetrievalStatus.DEGRADED else StoryRetrievalStatus.OK,
        lorebookHitCount = publicLore.hits.size,
        lorebookKeywordCount = publicLore.keywordHitCount,
        lorebookSemanticCount = publicLore.semanticHitCount,
        lorebookTrimmedCount = publicLore.trimmedCount,
        lorebookUsedTokens = publicLore.usedTokens,
        lorebookBudgetTokens = publicLore.availableTokens,
        memoryHitCount = publicMemory.size,
        memorySemanticUsed = publicMemory.any { it.semanticUsed },
        graphEdgeCount = publicGraph.edges.size,
        graphNodeCount = publicGraph.nodes.size,
        externalEnabled = external != null && isPublicStage,
        externalStatus = external?.status.takeIf { isPublicStage },
        externalHitCount = if (isPublicStage) external?.snippets?.size ?: 0 else 0,
        externalGraphHitCount = if (isPublicStage) external?.graphPaths?.size ?: 0 else 0,
        ragEnabled = rag,
        graphEnabled = graphEnabled,
        reasonSummary = publicFallback ?: "世界书已按当前预算裁剪".takeIf { publicLore.degraded },
    )
    return StoryRetrievalTraceViews(public, public.copy(
        status = if (fallback != null || lore.degraded) StoryRetrievalStatus.DEGRADED else StoryRetrievalStatus.OK,
        lorebookHitCount = lore.hits.size,
        lorebookKeywordCount = lore.keywordHitCount,
        lorebookSemanticCount = lore.semanticHitCount,
        lorebookTrimmedCount = lore.trimmedCount,
        lorebookUsedTokens = lore.usedTokens,
        lorebookBudgetTokens = lore.availableTokens,
        memoryHitCount = memory.size,
        memorySemanticUsed = memory.any { it.semanticUsed },
        graphEdgeCount = graph.edges.size,
        graphNodeCount = graph.nodes.size,
        externalEnabled = external != null,
        externalStatus = external?.status,
        externalHitCount = external?.snippets?.size ?: 0,
        externalGraphHitCount = external?.graphPaths?.size ?: 0,
        backstageHitCount = external?.let { it.backstageSnippets.size + it.backstageGraphPaths.size }?.takeIf { it > 0 },
        reasonSummary = fallback ?: "世界书已按当前预算裁剪".takeIf { lore.degraded },
    ))
}
