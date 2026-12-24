package com.promenar.infinity.data.story.orchestration

import com.promenar.infinity.data.local.db.runInDatabaseTransaction
import com.promenar.infinity.data.story.context.StoryExternalContext
import com.promenar.infinity.data.story.external.StoryExternalKnowledgeService
import com.promenar.infinity.data.story.external.StoryExternalResult
import com.promenar.infinity.data.generation.ApproximateTokenEstimator
import com.promenar.infinity.data.local.db.InfinityDatabase
import com.promenar.infinity.data.local.db.entity.MessageEntity
import com.promenar.infinity.data.remote.protocol.ProtocolMessage
import com.promenar.infinity.data.story.access.*
import com.promenar.infinity.data.story.catalog.StoryActorKind
import com.promenar.infinity.data.story.catalog.StoryCastProposalKind
import com.promenar.infinity.data.story.catalog.StoryCastProposalPayload
import com.promenar.infinity.data.story.catalog.StoryCastProposalStatus
import com.promenar.infinity.data.story.catalog.StoryParticipantDraft
import com.promenar.infinity.data.story.catalog.StoryParticipantPatch
import com.promenar.infinity.data.story.catalog.isActiveOnBranch
import com.promenar.infinity.data.story.catalog.portraitManifest
import com.promenar.infinity.data.story.catalog.soulProfile
import com.promenar.infinity.data.story.lore.StoryJson
import com.promenar.infinity.data.story.lore.storyObject
import com.promenar.infinity.data.story.lore.storyString
import com.promenar.infinity.data.story.storage.CharacterCardEntity
import com.promenar.infinity.data.story.catalog.StoryRoomManager
import com.promenar.infinity.data.story.catalog.StoryMood
import com.promenar.infinity.data.story.catalog.StoryPortraitAsset
import com.promenar.infinity.data.story.relation.StoryRelationService
import com.promenar.infinity.data.story.relation.StoryRelationUpdate
import com.promenar.infinity.data.story.catalog.StoryRoomConfig
import com.promenar.infinity.data.story.catalog.isDirectorParticipation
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
import kotlin.coroutines.AbstractCoroutineContextElement
import kotlin.coroutines.CoroutineContext
import java.util.concurrent.atomic.AtomicLong
import java.util.concurrent.atomic.AtomicReference
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.json.Json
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

data class StoryRecoverableFailure(
    val sessionId: String,
    val errorMessage: String,
    val stage: StoryLiveStage?,
    val speakerName: String?,
    val failureCode: String?,
    val headRevision: Long,
    val inputAlreadyCommitted: Boolean,
    internal val visibleToJson: String?,
    internal val policyRevision: Long,
    internal val errorSeq: Long,
)

data class StoryInputSubmission(
    val inputAlreadyCommitted: Boolean,
    val errorMessage: String?,
    val retryAvailable: Boolean = false,
    val reportedLive: Boolean = false,
)

private class StoryInputReceipt : AbstractCoroutineContextElement(Key) {
    var committed = false
    var errorMessage: String? = null
    var retryAvailable = false
    var reportedLive = false
    companion object Key : CoroutineContext.Key<StoryInputReceipt>
}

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
    val activeRoomTitle: String? = null,
    val inputAlreadyCommitted: Boolean = false,
    val retryAttempt: Int = 0,
    val retryMaxAttempts: Int = 0,
    val retryFailureCode: String? = null,
    val recoverableFailure: StoryRecoverableFailure? = null,
    internal val recoverableFailures: Map<String, StoryRecoverableFailure> = emptyMap(),
    internal val errorAudienceJson: String? = null,
    internal val stageAudienceJson: String? = null,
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
    private val applicationScope: CoroutineScope? = null,
    private val trackForeground: (() -> Unit)? = null,
    private val retryDelay: suspend (Long) -> Unit = { delay(it) },
    private val defaultHostModelId: () -> String? = { null },
    private val roomManager: StoryRoomManager? = null,
) {
    private val store = StoryRunStore(db, access, clock)
    private val rooms = store.rooms
    private val retrieval = StoryRetrievalService(db, clock)
    private val state = MutableStateFlow(StoryOrchestratorLiveState())
    private val errorSequence = AtomicLong(0L)
    private val active = AtomicReference<ActiveRun?>()
    private val deletingSessions = hashSetOf<String>()
    private val failedTurns = mutableMapOf<String, StoryFailedTurnRecovery>()
    private val stepGeneration = StoryStepGeneration(gateway, toolBridge, retryDelay)

    /** 原始流带有受众标签，界面应通过快照服务读取已投影的流。 */
    internal val liveState: StateFlow<StoryOrchestratorLiveState> = state.asStateFlow()

    /** 等待者离开页面仅取消等待。运行的显式停止由 cancelActiveRun 负责。 */
    suspend fun <T> runInApplication(action: suspend StoryRoomOrchestrator.() -> T): T {
        currentCoroutineContext().ensureActive()
        return if (applicationScope == null) action()
        else applicationScope.async { action(this@StoryRoomOrchestrator) }.await()
    }

    suspend fun submitInputInApplication(
        action: suspend StoryRoomOrchestrator.() -> StoryRunEntity,
    ): StoryInputSubmission = runInApplication {
        val receipt = StoryInputReceipt()
        withContext(receipt) {
            try {
                val result = action()
                StoryInputSubmission(
                    receipt.committed, receipt.errorMessage.takeIf { result.status == "FAILED" },
                    receipt.retryAvailable, receipt.reportedLive,
                )
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (failure: Exception) {
                StoryInputSubmission(
                    receipt.committed, failure.message ?: "剧场运行未完成", receipt.retryAvailable, receipt.reportedLive,
                )
            }
        }
    }

    fun dismissFailedTurn(sessionId: String) = synchronized(active) {
        failedTurns.remove(sessionId)
        state.update { live ->
            val failures = live.recoverableFailures - sessionId
            val ownsError = live.errorSessionId == sessionId
            live.copy(
                recoverableFailures = failures,
                recoverableFailure = failures.values.maxByOrNull { it.errorSeq },
                lastError = live.lastError.takeUnless { ownsError },
                errorSessionId = live.errorSessionId.takeUnless { ownsError },
                errorAudienceJson = live.errorAudienceJson.takeUnless { ownsError },
            )
        }
    }

    suspend fun retryFailedTurn(sessionId: String, requestKey: String = storyId()): StoryRunEntity {
        val recovery = synchronized(active) { failedTurns[sessionId] } ?: error("没有可恢复的剧场回合")
        return run(sessionId, requestKey, recovery.kind, recovery.target, recovery = recovery,
            validate = recovery.validate, body = recovery.steps.first())
    }

    fun retryBackgroundTasks(sessionId: String) {
        synchronized(active) {
            if (sessionId !in deletingSessions) postTurnProcessor?.retryBackgroundTasks(sessionId)
        }
    }

    fun clearError(sessionId: String) {
        state.update {
            if (it.errorSessionId == sessionId) it.copy(lastError = null, errorSessionId = null, errorAudienceJson = null)
            else it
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
            if (audience != null) markFailureAudience(listOf("PLAYER"))
            val current = scope()
            val privateAudience = audience?.let {
                require(it.isNotEmpty()) { "私聊须指定受众" }
                val hostId = current.gmSeat?.id
                current.access.normalize(it.map { target -> if (target == hostId) "GM" else target } + "PLAYER")
            }
            markFailureAudience(privateAudience)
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
            next { replyToPlayer(input, target?.id, settleWorldEffects) }
            enqueueInput(input, privateAudience)
        }
    }

    suspend fun sendQuickChoice(
        sessionId: String, choice: StoryQuickChoice, requestKey: String = storyId(),
    ): StoryRunEntity = sendPlayerMessage(sessionId, choice.intent.ifBlank { choice.label }, requestKey = requestKey,
        expandIntent = true, sourceChoiceLabel = choice.label)

    suspend fun sendDirectorCue(
        sessionId: String, content: String, requestKey: String = storyId(),
    ): StoryRunEntity {
        suspend fun validateCue() {
            require(store.room(sessionId).isDirectorParticipation()) { "仅导演模式房间支持发送导演指令" }
            require(content.isNotBlank()) { "剧场消息不能为空" }
        }
        return run(sessionId, requestKey, "DIRECTOR", validateReplay = { validateCue() }, validate = { validateCue() }) {
            val current = scope()
            markFailureAudience(listOf("GM"))
            val input = commitInput(content, "DIRECTOR", listOf("GM"), branch = current)
            next { relay(content, explicit = null, publicPlanningInputs = listOf(input), directorCue = content) }
        }
    }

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
            val targetId = db.runInDatabaseTransaction { original()?.id }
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
                val actions = checkNotNull(normalized)
                val inputs = commitSyncInputs(actions, prepared)
                next { replyToSyncTurn(inputs) }
                if (actions.any { it.channel != StorySyncActionChannel.NARRATOR }) {
                    for ((message, action) in inputs.zip(actions)) enqueueInput(message, action.audience)
                }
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
            val rootId = db.runInDatabaseTransaction { sources().first().id }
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
                db.runInDatabaseTransaction { previewBranch(store.room(sessionId), base.id) }
                branchAnchor = base
                replyToSyncTurn(prepared)
            }
        }
        return store.projectRun(result, viewer)
    }

    suspend fun deleteMessage(sessionId: String, messageId: String, viewer: StoryReader): StoryMessageDeleteResult =
        mutateMessages(sessionId, "DELETE_MESSAGE") {
            val result = db.runInDatabaseTransaction {
                requireIdleMessageMutation(sessionId)
                store.deleteMessage(sessionId, messageId, viewer)
            }
            result to result.headRevision
        }

    suspend fun editMessage(
        sessionId: String, messageId: String, newContent: String, viewer: StoryReader,
    ): MessageEntity = mutateMessages(sessionId, "EDIT_MESSAGE") {
        val (message, room) = db.runInDatabaseTransaction {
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
            require(!StorySyncTurnCodec.isTagged(message.turnContext) && message.storyAuthorKind in setOf("PLAYER", "DIRECTOR")) {
                "仅可重生成单条玩家消息或导演指令的回复"
            }
            if (message.storyAuthorKind == "DIRECTOR") {
                require(store.room(sessionId).isDirectorParticipation()) { "仅导演模式房间支持发送导演指令" }
            }
            if (editedContent != null) {
                require(editedContent.isNotBlank()) { "剧场消息不能为空" }
                store.requireNonInitial(message)
            }
            return message
        }
        val result = run(sessionId, requestKey, kind, messageId, validateReplay = { target() }, validate = { target() }) {
            val original = db.runInDatabaseTransaction {
                target().also {
                    previewBranch(store.room(sessionId), if (editedContent == null) it.id else it.parentMessageId)
                }
            }
            val input = if (editedContent != null) commitEditedPlayer(original, editedContent, expandIntent) else original.also {
                branchAnchor = it
            }
            if (input.storyAuthorKind == "DIRECTOR") {
                next { relay(input.content, explicit = null, publicPlanningInputs = listOf(input), directorCue = input.content) }
            } else {
                next { replyToPlayer(input, manualRegenerationTarget(original, input), settleWorldEffects) }
            }
            if (editedContent != null) enqueueEditedMessage(input, lease.expectedHeadRevision)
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
            dismissFailedTurn(sessionId)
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
        if (message.storyAuthorKind == "DIRECTOR") return
        val audience = StoryAccessPolicy.AudiencePolicy(rooms.getParticipants(message.sessionId).mapTo(hashSetOf()) { it.id })
            .decode(message.visibleToJson)?.sorted()
        val speaker = when (message.storyAuthorKind) {
            "GM" -> StoryReader.Gm
            "CHARACTER" -> StoryReader.Character(checkNotNull(message.storyParticipantId))
            else -> StoryReader.Player
        }
        postTurnProcessor?.enqueue(message, speaker, audience, revision)
    }

    suspend fun injectNarration(
        sessionId: String, content: String, triggerRelay: Boolean = false, requestKey: String = storyId(),
    ): StoryRunEntity = run(sessionId, requestKey, "NARRATION") {
        val input = commitInput(content, "NARRATOR")
        if (triggerRelay) next { relay(content, explicit = null, publicPlanningInputs = listOf(input)) }
        enqueueInput(input, audience = null)
    }

    suspend fun sendNarratorMessage(
        sessionId: String, content: String, requestKey: String = storyId(),
    ): StoryRunEntity = injectNarration(sessionId, content, requestKey = requestKey)

    suspend fun triggerActorTurn(
        sessionId: String, participantId: String, audience: List<String>? = null, requestKey: String = storyId(),
    ): StoryRunEntity = run(sessionId, requestKey, "ACTOR") {
        if (audience != null) markFailureAudience(listOf("PLAYER"))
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
            val (target, audience) = db.runInDatabaseTransaction {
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
                next { narratorStep(replacement = target, effects = effects) }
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
                db.runInDatabaseTransaction {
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
            db.runInDatabaseTransaction {
                requireOpenRoom(sessionId)
                if (rooms.getActiveRuns().any { it.sessionId == sessionId && it.kind in messageRunKinds }) {
                    throw StoryRunBusyException()
                }
                store.switchHead(sessionId, targetHeadMessageId)
            }.also { dismissFailedTurn(sessionId) }
        }

    suspend fun switchToBranch(sessionId: String, targetMessageId: String): StoryRoomEntity =
        mutateMessages(sessionId, "SWITCH_BRANCH") {
            val room = db.runInDatabaseTransaction {
                requireIdleMessageMutation(sessionId)
                store.switchToBranch(sessionId, targetMessageId)
            }
            room to room.headRevision
        }

    suspend fun applyManualStateBoard(sessionId: String, envelope: StoryStateBoardEnvelope) =
        withContext(Dispatchers.IO) {
            db.runInDatabaseTransaction {
                requireOpenRoom(sessionId)
                store.applyManualBoard(sessionId, envelope)
            }
        }

    suspend fun moveSharedFieldsToPlayer(
        sessionId: String, fieldIds: List<String>, viewer: StoryReader,
    ): StoryStateBoardVersionEntity = mutateMessages(sessionId, "MOVE_STATE_TO_PLAYER") {
        db.runInDatabaseTransaction {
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
        db.runInDatabaseTransaction {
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

    suspend fun upsertStateRule(sessionId: String, rule: StoryStateRule, viewer: StoryReader): StoryStateBoardVersionEntity =
        mutateManualStateFields(sessionId, "UPSERT_STATE_RULE") {
            store.editStateRule(sessionId, viewer) { StoryStateRuleEngine.addOrUpdateRule(it, rule) }
        }

    suspend fun removeStateRule(sessionId: String, ruleId: String, viewer: StoryReader): StoryStateBoardVersionEntity =
        mutateManualStateFields(sessionId, "REMOVE_STATE_RULE") {
            store.editStateRule(sessionId, viewer) {
                require(it.rules.any { rule -> rule.id == ruleId }) { "规则不存在" }
                StoryStateRuleEngine.removeRule(it, ruleId)
            }
        }

    suspend fun updateRelations(sessionId: String, update: StoryRelationUpdate, viewer: StoryReader): Unit =
        mutateRoomData(sessionId, "UPDATE_RELATIONS") { store.updateRelations(sessionId, update, viewer) }

    suspend fun createChapterBookmark(sessionId: String, anchorMessageId: String, title: String, note: String? = null,
        createdBy: String = "USER"): StoryChapterBookmarkItem = mutateRoomData(sessionId, "CREATE_CHAPTER_BOOKMARK") {
        store.createChapterBookmark(sessionId, anchorMessageId, title, note, createdBy)
    }

    suspend fun renameChapterBookmark(sessionId: String, bookmarkId: String, title: String, note: String? = null): Unit =
        mutateRoomData(sessionId, "RENAME_CHAPTER_BOOKMARK") { store.renameChapterBookmark(sessionId, bookmarkId, title, note) }

    suspend fun deleteChapterBookmark(sessionId: String, bookmarkId: String): Unit =
        mutateRoomData(sessionId, "DELETE_CHAPTER_BOOKMARK") { store.deleteChapterBookmark(sessionId, bookmarkId) }

    suspend fun restoreChapterBookmark(sessionId: String, bookmarkId: String): Unit =
        mutateRoomData(sessionId, "RESTORE_CHAPTER_BOOKMARK") { store.restoreChapterBookmark(sessionId, bookmarkId) }

    suspend fun setRoomPortraitOverride(sessionId: String, seatId: String, mood: StoryMood? = null,
        asset: StoryPortraitAsset, label: String? = null): Unit = mutateManagerData(sessionId, "SET_PORTRAIT_OVERRIDE") {
        requireRoomManager().setRoomPortraitOverride(sessionId, seatId, mood, asset, label)
        Unit
    }

    suspend fun clearRoomPortraitOverride(sessionId: String, seatId: String, mood: StoryMood? = null): Unit =
        mutateManagerData(sessionId, "CLEAR_PORTRAIT_OVERRIDE") {
            requireRoomManager().clearRoomPortraitOverride(sessionId, seatId, mood)
            Unit
        }

    suspend fun cloneRoomAsDraft(sourceSessionId: String, newTitle: String? = null, includePortraitOverrides: Boolean = true,
        viewerIsDirector: Boolean = false): StoryRoomEntity = mutateManagerData(sourceSessionId, "CLONE_AS_DRAFT") {
        val room = store.room(sourceSessionId)
        require(!viewerIsDirector || (room.perspectiveMode == "DIRECTOR" && room.allowsDirector())) { "当前房间未启用导演模式" }
        requireRoomManager().cloneRoomAsDraft(sourceSessionId, newTitle, includePortraitOverrides, viewerIsDirector)
    }

    suspend fun resetRoomToDraft(sessionId: String, allowWhenSpoilerLocked: Boolean = false): StoryRoomEntity =
        mutateManagerData(sessionId, "RESET_TO_DRAFT") {
            requireRoomManager().resetRoomToDraft(sessionId, allowWhenSpoilerLocked)
        }

    suspend fun confirmCastProposal(
        sessionId: String, proposalId: String, overrideDraft: StoryParticipantDraft? = null, saveToLibrary: Boolean = false,
    ): StoryCastProposalPayload = mutateManagerData(sessionId, "CONFIRM_CAST_PROPOSAL") {
        val manager = requireRoomManager()
        val (_, proposal) = store.requirePendingCastProposal(sessionId, proposalId)
        suspend fun activeTarget(): SessionParticipantEntity {
            return requireNotNull(manager.getCast(sessionId).activeCharacterSeats()
                .firstOrNull { it.id == proposal.targetParticipantId }) { "目标角色已退场或尚未加入当前分支" }
        }
        when (proposal.kind) {
            StoryCastProposalKind.ADD_FROM_LIBRARY -> db.runInDatabaseTransaction {
                val card = requireNotNull(proposal.characterCardId?.let { db.characterCardDao().getById(it) }) {
                    "角色库中的角色卡已删除"
                }
                require(manager.getCast(sessionId).activeCharacterSeats().none { it.characterCardId == card.id }) {
                    "该角色卡已在当前分支活跃"
                }
                val seat = manager.addParticipant(sessionId, card.toCastProposalDraft(), anchorJoinToCurrentBranch = true)
                store.updateCastProposalStatus(sessionId, proposalId, StoryCastProposalStatus.APPLIED, seat.id)
            }
            StoryCastProposalKind.CREATE_ROOM_ACTOR -> {
                val created = db.runInDatabaseTransaction {
                    // 入库采用独立媒体引用事务，先保存席位标识，失败后可重试同一席位。
                    proposal.appliedParticipantId?.let { existingId ->
                        require(manager.getCast(sessionId).activeCharacterSeats().any { it.id == existingId }) {
                            "提案已创建的角色不在当前分支"
                        }
                        return@runInDatabaseTransaction proposal
                    }
                    val requested = overrideDraft ?: StoryParticipantDraft(
                        name = proposal.actorName, description = proposal.description, personality = proposal.personality,
                        scenario = proposal.scenario, messageExamples = proposal.messageExamples,
                    )
                    val draft = requested.copy(
                        kind = StoryActorKind.CHARACTER, characterCardId = null, sourceAgentId = null, saveToLibrary = false,
                        appearance = requested.appearance.ifBlank { proposal.appearance },
                        speechStyle = requested.speechStyle.ifBlank { proposal.speechStyle },
                        mannerisms = requested.mannerisms.ifBlank { proposal.mannerisms },
                        boundaries = requested.boundaries.ifBlank { proposal.boundaries },
                    )
                    require(manager.getCast(sessionId).none {
                        (it.kind == "GM" || it.isActiveOnBranch()) && it.displayName.trim().equals(draft.name.trim(), ignoreCase = true)
                    }) { "角色名称不能与活跃角色或主持人重名" }
                    val seat = manager.addParticipant(sessionId, draft.copy(name = draft.name.trim()), anchorJoinToCurrentBranch = true)
                    store.updateCastProposalStatus(sessionId, proposalId,
                        if (saveToLibrary) StoryCastProposalStatus.PENDING else StoryCastProposalStatus.APPLIED, seat.id)
                }
                if (created.status == StoryCastProposalStatus.APPLIED) created
                else withContext(NonCancellable) {
                    val seatId = requireNotNull(created.appliedParticipantId) { "提案已创建的角色席位不存在" }
                    if (saveToLibrary) manager.saveRoomActorToLibrary(sessionId, seatId)
                    store.updateCastProposalStatus(sessionId, proposalId, StoryCastProposalStatus.APPLIED, seatId)
                }
            }
            StoryCastProposalKind.ARCHIVE_ACTOR -> db.runInDatabaseTransaction {
                manager.archiveParticipant(sessionId, activeTarget().id, reason = proposal.reason, updatedBy = "GM")
                store.updateCastProposalStatus(sessionId, proposalId, StoryCastProposalStatus.APPLIED)
            }
            StoryCastProposalKind.UPDATE_ACTOR_PROFILE -> withContext(NonCancellable) {
                manager.applyRoomProfileProposal(sessionId, activeTarget().id, proposal.profileChanges)
                store.updateCastProposalStatus(sessionId, proposalId, StoryCastProposalStatus.APPLIED)
            }
        }
    }

    suspend fun dismissCastProposal(sessionId: String, proposalId: String): StoryCastProposalPayload =
        mutateRoomData(sessionId, "DISMISS_CAST_PROPOSAL") {
            store.updateCastProposalStatus(sessionId, proposalId, StoryCastProposalStatus.DISMISSED)
        }

    suspend fun markCastProposalAbsentInstead(sessionId: String, proposalId: String): StoryCastProposalPayload =
        mutateManagerData(sessionId, "CAST_PROPOSAL_ABSENT_INSTEAD") {
            val (_, proposal) = store.requirePendingCastProposal(sessionId, proposalId)
            require(proposal.kind == StoryCastProposalKind.ARCHIVE_ACTOR) { "仅退场归档提案支持改为暂离" }
            val manager = requireRoomManager()
            val seat = requireNotNull(manager.getCast(sessionId).activeCharacterSeats()
                .firstOrNull { it.id == proposal.targetParticipantId }) { "目标角色已退场或尚未加入当前分支" }
            withContext(NonCancellable) {
                manager.updateParticipantInRoom(sessionId, seat.id,
                    StoryParticipantPatch(present = false, absenceNote = proposal.reason, absenceUpdatedBy = "GM"))
                store.updateCastProposalStatus(sessionId, proposalId, StoryCastProposalStatus.DISMISSED)
            }
        }

    // 沿用角色库转席位草稿的字段映射，保留卡片完整人设及媒体引用。
    private fun CharacterCardEntity.toCastProposalDraft(): StoryParticipantDraft {
        val raw = StoryJson.decode(rawSpecJson).storyObject()
        val soul = soulProfile()
        return StoryParticipantDraft(
            appearance = soul.appearance, speechStyle = soul.speechStyle,
            mannerisms = soul.mannerisms, boundaries = soul.boundaries,
            name = name, characterCardId = id, avatarPath = avatarPath,
            description = description, personality = personality, scenario = scenario,
            messageExamples = messageExamples, postHistoryInstructions = postHistoryInstructions,
            prompt = systemPrompt, secretNotes = secretNotes, modelId = modelId,
            samplingJson = samplingJson, speechModelId = speechModelId, voiceId = voiceId,
            avatarIcon = raw?.get("avatarIcon").storyString(), avatarColor = raw?.get("avatarColor").storyString(),
            portraitManifest = portraitManifest(),
        )
    }

    private fun requireRoomManager(): StoryRoomManager = checkNotNull(roomManager) { "当前编排服务未配置房间管理器" }

    /** 媒体管理器自行开启外层引用事务，编排锁覆盖空闲校验和完整操作。 */
    private suspend fun <T> mutateManagerData(sessionId: String, operation: String, edit: suspend () -> T): T =
        mutateMessages(sessionId, operation) {
            requireIdleMessageMutation(sessionId)
            val result = edit()
            result to store.room(sessionId).headRevision
        }

    private suspend fun <T> mutateRoomData(sessionId: String, operation: String, edit: suspend () -> T): T =
        mutateMessages(sessionId, operation) {
            db.runInDatabaseTransaction {
                requireIdleMessageMutation(sessionId)
                val result = edit()
                result to store.room(sessionId).headRevision
            }
        }

    private suspend fun mutateManualStateFields(
        sessionId: String, operation: String, edit: suspend () -> StoryStateBoardVersionEntity,
    ): StoryStateBoardVersionEntity = mutateMessages(sessionId, operation) {
        db.runInDatabaseTransaction {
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
        dismissFailedTurn(sessionId)
    }

    fun endRoomDeletion(sessionId: String) {
        postTurnProcessor?.endRoomDeletion(sessionId)
        synchronized(active) { deletingSessions.remove(sessionId) }
    }

    suspend fun cancelActiveRun(sessionId: String? = null) =
        cancelRun(sessionId, expectedRunId = null)

    internal suspend fun cancelActiveRunIfCurrent(expectedRunId: String) =
        cancelRun(sessionId = null, expectedRunId = expectedRunId)

    private suspend fun cancelRun(sessionId: String?, expectedRunId: String?) {
        val running = synchronized(active) {
            val current = active.get() ?: return
            if (sessionId != null && sessionId != current.sessionId) return
            if (expectedRunId != null && expectedRunId != current.runId) return
            current.stopRequested = true
            current
        }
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
        recovery: StoryFailedTurnRecovery? = null,
        body: suspend Running.() -> Unit,
    ): StoryRunEntity = withContext(Dispatchers.IO) {
        require(requestKey.isNotBlank())
        val isSyncRun = kind in syncStoryRunKinds
        val traceOperation = recovery != null || kind == "PLAYER" || (kind in messageRunKinds && !isSyncRun)
        val operation = if (recovery == null) kind else "RETRY_FAILED_TURN"
        suspend fun recordRunOperation(status: String) {
            if (!traceOperation) return
            // 头修订是可选诊断元数据，读取失败时仍记录操作结果。
            val revision = try {
                rooms.getRoom(sessionId)?.headRevision
            } catch (_: Exception) {
                null
            }
            recordMessageOperation(sessionId, operation, status, revision)
        }
        suspend fun validateRecovery() {
            if (recovery == null) return
            val room = rooms.getRoom(sessionId)
            synchronized(active) {
                check(failedTurns[sessionId] === recovery) { "剧场回合恢复点已变化" }
                if (room?.headRevision != recovery.summary.headRevision ||
                    room.policyRevision != recovery.summary.policyRevision
                ) {
                    dismissFailedTurn(sessionId)
                    error("剧场分支或授权已变化，无法恢复该回合")
                }
            }
        }
        suspend fun replay(): StoryRunEntity? = db.runInDatabaseTransaction {
            validateRecovery()
            val previous = rooms.getRunByRequestKey(sessionId, requestKey) ?: return@runInDatabaseTransaction null
            require(recovery == null || previous.id !in recovery.replyRunIds) { "恢复回合须使用新的请求标识" }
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
        var initialHeadRevision: Long? = null
        var executor: Running? = null
        val receipt = currentCoroutineContext()[StoryInputReceipt]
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
            state.update { it.copy(activeSessionId = sessionId, phase = StoryOrchestratorPhase.ACQUIRING) }
            // 占槽后即使调用方同时取消，也需要取得用于清槽的凭据。
            withContext(NonCancellable) {
                val reservation = store.acquire(sessionId, requestKey, kind, target) {
                    validateRecovery()
                    validate()
                }
                if (reservation.acquired) {
                    lease = reservation.run
                    initialHeadRevision = reservation.run.expectedHeadRevision
                    if (recovery == null) dismissFailedTurn(sessionId) else clearError(sessionId)
                }
            }
            return if (lease == null) checkNotNull(replay()) else null
        }
        try {
            // 同步请求只串行申请租约，模型运行期间重复请求可立即取得已持久化的运行。
            val prior = if (isSyncRun) syncReservationGate.withLock { reserve() } else reserve()
            if (prior != null) return@withContext prior
            val acquired = checkNotNull(lease)
            currentCoroutineContext().ensureActive()
            val runner = Running(acquired, receipt, recovery, body)
            executor = runner
            running.runId = acquired.id
            val roomTitle = rooms.getSession(sessionId)?.title
            state.update {
                it.copy(activeRunId = acquired.id, activeRoomTitle = roomTitle,
                    inputAlreadyCommitted = runner.inputCommitted, branchPreview = recovery?.branchPreview,
                    completedAutoReplies = recovery?.completedReplies ?: 0, maxAutoReplies = recovery?.maxReplies ?: 0,
                    pendingCommit = it.pendingCommit.takeUnless { p -> p?.sessionId == sessionId })
            }
            try {
                trackForeground?.invoke()
                runner.execute()
                status = "COMPLETED"
                if (recovery != null) dismissFailedTurn(sessionId)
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
            val sequence = errorSequence.incrementAndGet()
            val live = state.value
            val runner = executor
            val code = (failure as? StoryModelFailure)?.failureCode
            val protocolFailure = failure is StoryStreamContractFailure || (failure as? StoryTransportFailure)?.event?.protocolViolation == true
            val message = when {
                code != null -> storyStreamFailureMessage(code)
                protocolFailure -> "剧场模型返回了不完整或无效的响应"
                !isSyncRun && failure is StoryModelFailure && live.streamingVisibleToJson == null -> failure.message
                else -> "剧场运行未完成"
            } ?: "剧场运行未完成"
            receipt?.errorMessage = message
            receipt?.reportedLive = true
            val summary = StoryRecoverableFailure(
                sessionId, message, live.stage, live.activeSpeakerName, code?.name ?: "STREAM_PROTOCOL".takeIf { protocolFailure },
                checkNotNull(lease).expectedHeadRevision,
                runner?.inputCommitted == true, live.stageAudienceJson,
                checkNotNull(lease).expectedPolicyRevision, sequence,
            )
            synchronized(active) {
                val remaining = runner?.retrySteps().orEmpty()
                if (remaining.isNotEmpty() && failure !is StoryRunStale && sessionId !in deletingSessions &&
                    (recovery == null || failedTurns[sessionId] === recovery)
                ) {
                    receipt?.retryAvailable = true
                    failedTurns[sessionId] = StoryFailedTurnRecovery(
                        summary, kind, target, remaining, if (runner?.atInitialStep == true) validate else skipRecoveryValidation,
                        runner?.branchAnchor, live.branchPreview, runner?.syncRootId, runner?.replyRunIds.orEmpty(),
                        live.completedAutoReplies, live.maxAutoReplies,
                    )
                } else {
                    failedTurns.remove(sessionId)
                }
                val summaries = failedTurns.mapValues { it.value.summary }
                state.update {
                    it.copy(lastError = message, errorSessionId = sessionId, errorSeq = sequence,
                        errorAudienceJson = summary.visibleToJson,
                        recoverableFailures = summaries, recoverableFailure = summaries.values.maxByOrNull { it.errorSeq })
                }
            }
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
                        synchronized(active) {
                            active.compareAndSet(running, null)
                            val stopped = lease
                            if (running.stopRequested && receipt != null && recovery == null &&
                                stopped != null && (stopped.status == "CANCELLED" || stopped.status == "FAILED") &&
                                stopped.expectedHeadRevision == initialHeadRevision && sessionId !in failedTurns
                            ) {
                                // 以收尾事务后的头修订确认输入未提交，包括失败后才收到停止请求的情况。
                                retainStoppedInput(stopped, kind, target, validate, body)
                            }
                            state.update {
                                StoryOrchestratorLiveState(
                                    lastError = it.lastError,
                                    errorSessionId = it.errorSessionId,
                                    errorSeq = it.errorSeq,
                                    pendingCommit = it.pendingCommit,
                                    recoverableFailures = it.recoverableFailures,
                                    recoverableFailure = it.recoverableFailure,
                                    errorAudienceJson = it.errorAudienceJson,
                                )
                            }
                        }
                        executionSlot.unlock()
                        running.finished.complete(Unit)
                    }
                }
            }
        }
        checkNotNull(lease)
    }

    private fun retainStoppedInput(
        lease: StoryRunEntity, kind: String, target: String?, validate: suspend () -> Unit,
        body: suspend Running.() -> Unit,
    ) = synchronized(active) {
        val sessionId = lease.sessionId
        if (sessionId in deletingSessions) return@synchronized
        val summary = StoryRecoverableFailure(
            sessionId, "剧场生成已停止，输入尚未提交", null, null, null, lease.expectedHeadRevision,
            false, Json.encodeToString(listOf("PLAYER")), lease.expectedPolicyRevision, errorSequence.incrementAndGet(),
        )
        failedTurns[sessionId] = StoryFailedTurnRecovery(
            summary, kind, target, listOf(body), validate, null, null, null, setOf(lease.id), 0, 0,
        )
        state.update {
            it.copy(recoverableFailure = summary, recoverableFailures = it.recoverableFailures + (sessionId to summary))
        }
    }

    private inner class Running(
        var lease: StoryRunEntity,
        private val receipt: StoryInputReceipt?,
        private val recovery: StoryFailedTurnRecovery?,
        body: suspend Running.() -> Unit,
    ) {
        val sessionId get() = lease.sessionId
        var branchAnchor = recovery?.branchAnchor
        var syncRootId = recovery?.syncRootId
            private set
        val replyRunIds = recovery?.replyRunIds.orEmpty() + lease.id
        var inputCommitted = recovery?.summary?.inputAlreadyCommitted == true
            private set
        var atInitialStep = recovery == null || recovery.validate !== skipRecoveryValidation
            private set
        // 每个易失败步骤至多包含一次持久化。步骤用当前 Running 执行，恢复后始终使用新租约。
        private val steps = ArrayDeque(recovery?.steps ?: listOf(body))
        private var failedSteps = emptyList<suspend Running.() -> Unit>()

        fun next(step: suspend Running.() -> Unit) {
            steps.addFirst(step)
        }

        suspend fun execute() {
            while (steps.isNotEmpty()) {
                currentCoroutineContext().ensureActive()
                val step = steps.removeFirst()
                val remaining = steps.toList()
                val before = lease.expectedHeadRevision
                try {
                    step()
                } catch (failure: Exception) {
                    // 头修订变化说明本步骤已提交，禁止重新运行这一步。
                    val committed = before != lease.expectedHeadRevision
                    failedSteps = if (committed) steps.toList() else listOf(step) + remaining
                    if (committed) atInitialStep = false
                    throw failure
                }
                atInitialStep = false
            }
        }

        fun retrySteps() = failedSteps

        fun markFailureAudience(audience: List<String>?) {
            state.update { it.copy(stageAudienceJson = audience?.let { readers -> Json.encodeToString(readers) }) }
        }

        private suspend fun prepare(acceptNewPolicy: Boolean) =
            store.prepare(lease, acceptNewPolicy && recovery == null)

        fun enqueueInput(message: MessageEntity, audience: List<String>?) {
            postTurnProcessor?.enqueue(message, StoryReader.Player, audience, lease.expectedHeadRevision)
        }

        private fun markInputCommitted() {
            inputCommitted = true
            receipt?.committed = true
            state.update { it.copy(inputAlreadyCommitted = true) }
        }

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
                    streamingVisibleToJson = null, streamingHeadRevision = null, streamingPolicyRevision = null, stageAudienceJson = null,
                )
            }
        }

        suspend fun commitEditedPlayer(target: MessageEntity, content: String, expandIntent: Boolean): MessageEntity {
            state.update { it.copy(stageAudienceJson = target.visibleToJson) }
            val (draft, branch) = db.runInDatabaseTransaction { store.editedMessage(target, content) }
            val audience = branch.access.decode(draft.visibleToJson)?.sorted()
            val shouldExpand = target.storyAuthorKind == "PLAYER" && expandIntent && audience.allowsPlayerIntentExpansion()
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
            markInputCommitted()
            finishBranchPreview()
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
            markInputCommitted()
            return message
        }

        suspend fun commitSyncInputs(actions: List<StorySyncActionInput>, branch: StoryScope): List<MessageEntity> {
            val groupId = storyId()
            val failureAudience = listOf("PLAYER").takeIf { actions.any { it.channel == StorySyncActionChannel.PRIVATE } }
            markFailureAudience(failureAudience)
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
                        streamingVisibleToJson = null, streamingHeadRevision = null, streamingPolicyRevision = null, stageAudienceJson = null,
                    )
                }
                message(body, author, parent, audience).copy(
                    turnContext = StorySyncTurnCodec.encode(
                        StorySyncSegmentContext(groupId, order, actions.size, action.settleWorldEffects, sourceIntent = intent),
                    ),
                ).also { parent = it.id }
            }
            markFailureAudience(failureAudience)
            commitWithHandoff(inputs, StoryLiveStage.PLAYER_INTENT_EXPANSION, branch.room.playerSnapshot().name, segments.toList()) {
                store.commitSyncInputs(lease, inputs, branch)
            }
            markInputCommitted()
            finishBranchPreview()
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
            next { finishSyncTurn(inputs, public, privateRows, authorized, marked.isNotEmpty()) }
            for (input in private.asReversed()) next {
                state.update { it.copy(stageAudienceJson = input.visibleToJson) }
                val current = scope()
                val audience = checkNotNull(current.access.decode(input.visibleToJson)).sorted()
                val settle = input.id in marked
                val recipients = current.participants.values.filter {
                    it.isAvailable() && it.reader().key in audience && (!settle || it.kind != "GM")
                }.sortedWith(compareBy({ it.sortIndex }, { it.id }))
                val excluded = privateRows.asSequence().filter { it.id != input.id }.mapTo(hashSetOf()) { it.id }
                var board = store.boardFor(access.excludingStageMessages(current, excluded))
                for (seat in recipients.take(current.room.maxAutoReplies).asReversed()) next {
                    val reply = actorStep(seat.id, audience, acceptNewPolicy = false, excludedStageMessages = excluded,
                        syncSourceId = input.id, privateBoard = board)
                    if (reply != null) {
                        board = reply.board
                        privateRows += reply.message
                        if (settle) authorized += reply.message.id
                    }
                }
            }
        }

        private suspend fun finishSyncTurn(
            inputs: List<MessageEntity>, public: List<MessageEntity>, privateRows: List<MessageEntity>,
            authorized: Set<String>, needsWorldSettlement: Boolean,
        ) {
            if (public.isEmpty() && !needsWorldSettlement) return
            val current = scope()
            val hiddenIdentities = current.participants.values.filter { it.snapshot().retired }
                .flatMap { listOf(it.id, it.storyDisplayName) }.toSet()
            val protection = privateRows.takeIf { it.isNotEmpty() || hiddenIdentities.isNotEmpty() }?.let {
                val exchange = current.activeChain.filter { row -> row.id in authorized }
                val sharedAudience = exchange.mapNotNull { row -> current.access.decode(row.visibleToJson) }
                    .reduceOrNull { a, b -> a intersect b }
                StoryWorldSettlement(
                    inputs.first().id, exchange, current.activeChain.last(),
                    protectedMessages = it.toList(), hiddenIdentities = hiddenIdentities,
                    artifactAudienceJson = sharedAudience?.let(current.access::encode),
                )
            }
            next {
                val world = protection?.takeIf { needsWorldSettlement }
                val host = presentGm(scope().participants.values)
                if (world != null) checkNotNull(host) { "结算需要在场主持人" }
                val effects = host?.let { hostStep(it.id, StoryHostStage.SETTLEMENT, world = world, publicGuard = protection) }
                next { narratorStep(effects = effects, world = world, publicGuard = protection) }
            }
            if (public.isNotEmpty()) next { relaySyncPublic(public, protection) }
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
            for (step in planning.buffer.plan.asReversed()) {
                if (step.participantId == NARRATOR_STEP || step.audience != null) continue
                next {
                    if (actorStep(step.participantId, null, acceptNewPolicy = false, publicGuard = protection) != null) countReply()
                }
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
            state.update { it.copy(stageAudienceJson = input.visibleToJson) }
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
            if (settleWorldEffects) next { settle(input, fromCurrentReply = true) }
            for (seat in replies.take(current.room.maxAutoReplies).asReversed()) next {
                actorStep(seat.id, audience, acceptNewPolicy = false)
            }
        }

        suspend fun settle(source: MessageEntity, fromCurrentReply: Boolean = false) {
            state.update { it.copy(stageAudienceJson = source.visibleToJson) }
            val settlement = db.runInDatabaseTransaction {
                val prepared = if (fromCurrentReply) store.worldSettlement(
                    sessionId, source, scope().activeChain.last(), replyRunIds.first(), replyRunIds,
                )
                else store.worldSettlement(sessionId, source)
                val current = store.room(sessionId)
                if (prepared.anchor.id != current.activeHeadMessageId) previewBranch(current, prepared.anchor.id)
                prepared
            }
            branchAnchor = settlement.anchor
            val host = checkNotNull(presentGm(scope().participants.values))
            val effects = hostStep(host.id, StoryHostStage.SETTLEMENT, world = settlement)
            next { narratorStep(effects = effects, world = settlement) }
        }

        suspend fun advanceNarrator() {
            val effects = presentGm(scope().participants.values)?.let { hostStep(it.id, StoryHostStage.SETTLEMENT) }
            next { narratorStep(effects = effects) }
        }

        private fun followHostPlan(
            gmId: String, plan: List<StorySpeakerStep>, max: Int, initiallyNeedsSettlement: Boolean,
            continuation: Boolean, directorCue: String? = null,
        ) {
            var needsSettlement = initiallyNeedsSettlement
            var stopped = false
            next {
                val effects = if (needsSettlement) hostStep(gmId, StoryHostStage.SETTLEMENT, directorCue = directorCue) else null
                if (state.value.completedAutoReplies == 0) {
                    next {
                        narratorStep(effects = effects, continuation = continuation)
                        countReply()
                    }
                } else if (effects != null) next { commitHostEffects(effects) }
            }

            val steps = plan.ifEmpty { listOf(StorySpeakerStep(NARRATOR_STEP)) }
            for (step in steps.take(max).asReversed()) next {
                if (stopped) return@next
                val current = scope()
                if (current.room.schedulingMode != "GM_LED") {
                    stopped = true
                    return@next
                }
                val valid = runCatching {
                    scheduler.validateGmPlan(listOf(step), current.participants.values.toList(),
                        current.room.allowBackstageActions, remaining = 1)
                }.getOrNull()?.singleOrNull() ?: return@next
                if (valid.participantId == NARRATOR_STEP) {
                    val effects = if (needsSettlement) hostStep(gmId, StoryHostStage.SETTLEMENT, directorCue = directorCue) else null
                    next {
                        narratorStep(effects = effects, continuation = continuation)
                        needsSettlement = false
                        countReply()
                    }
                } else if (actorStep(valid.participantId, valid.audience, acceptNewPolicy = false, relayMode = "GM_LED",
                        continuation = continuation && valid.audience == null) != null
                ) {
                    needsSettlement = needsSettlement || valid.audience == null
                    countReply()
                }
            }
        }

        suspend fun relay(
            origin: String, explicit: String?, publicGuard: StoryWorldSettlement? = null, freezePolicy: Boolean = false,
            continuation: Boolean = false, publicPlanningInputs: List<MessageEntity> = emptyList(), directorCue: String? = null,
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
                    publicPlanningInputs = publicPlanningInputs, directorCue = directorCue)
                commitHostEffects(effects, triggeringPublicInputs = publicPlanningInputs.map { it.id })
                followHostPlan(gm.id, effects.buffer.plan, max,
                    initiallyNeedsSettlement = continuation || publicPlanningInputs.isNotEmpty(), continuation = continuation,
                    directorCue = directorCue)
                return
            }

            var stopped = false
            for (index in (0 until max).reversed()) next {
                if (stopped) return@next
                phase(StoryOrchestratorPhase.PLANNING)
                val (current, roomModelId) = db.runInDatabaseTransaction {
                    lease = prepare(acceptNewPolicy = !freezePolicy)
                    scope() to rooms.getSession(sessionId)?.modelId?.takeIf(String::isNotBlank)
                }
                val budget = minOf(max, current.room.maxAutoReplies)
                if (current.room.schedulingMode != mode || index >= budget) {
                    stopped = true
                    return@next
                }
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
                }
                if (actor == null) {
                    stopped = true
                    return@next
                }
                next {
                    val result = actorStep(actor.id, null, relayMode = mode, acceptNewPolicy = !freezePolicy,
                        publicGuard = publicGuard, continuation = continuation) ?: run {
                        val latest = scope()
                        if (latest.room.schedulingMode != mode || index >= latest.room.maxAutoReplies) return@run null
                        val fallback = scheduler.roundRobin(latest.participants.values.filter { it.kind == "CHARACTER" }, previous, index,
                            minOf(max, latest.room.maxAutoReplies)) ?: return@run null
                        actorStep(fallback.id, null, relayMode = mode, acceptNewPolicy = !freezePolicy,
                            publicGuard = publicGuard, continuation = continuation)
                    }
                    if (result == null) stopped = true else {
                        previous = result.message.storyParticipantId
                        countReply()
                    }
                }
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
            state.update {
                it.copy(stageAudienceJson = audience?.let { Json.encodeToString(it) }, stage = null,
                    activeSpeakerName = null, activeSpeakerParticipantId = null)
            }
            val prepared = db.runInDatabaseTransaction {
                lease = prepare(acceptNewPolicy)
                val base = scope()
                val branch = if (replacement == null) base else store.scopeFromParent(base, replacement.parentMessageId)
                val actor = branch.participants[actorId]?.takeIf { it.isAvailable() } ?: return@runInDatabaseTransaction null
                require(actor.kind != "GM" || audience != null) { "主持人公开阶段仅在幕后工作" }
                val speakerScope = access.withSpeaker(branch, actor.reader(), audience)
                val scope = access.excludingStageMessages(speakerScope, excludedStageMessages)
                if (relayMode != null && (scope.room.schedulingMode != relayMode ||
                        state.value.completedAutoReplies >= scope.room.maxAutoReplies)) return@runInDatabaseTransaction null
                require(scope.outputAudience == null || actor.reader().key in scope.outputAudience) { "发言席位须在私聊受众中" }
                val config = scope.room.playerSnapshot().roomConfig
                val scenes = db.storySceneAssetDao().listRoomScenes(sessionId)
                val activeScene = db.resolveStoryScene(scope, scenes)
                val tools = StoryToolContext(actor, scope.participants.values.toList(), scope.outputAudience,
                    scope.room.allowSelfStateWrite, quickChoicesEnabled = false, publicEffectGuard = publicGuard,
                    studioTriggerMode = config.studio.triggerMode,
                    boundScenes = scenes,
                    activeSceneBindingId = activeScene.sceneBindingId, activeSceneViewId = activeScene.viewId,
                    isDirectorParticipation = scope.room.isDirectorParticipation(), narrativeStyle = config.narrativeStyle,
                    sceneCastMap = config.sceneCastMap)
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
            directorCue: String? = null,
        ): HostEffects {
            val live = if (stage == StoryHostStage.PLANNING) StoryLiveStage.HOST_PLANNING else StoryLiveStage.HOST_SETTLEMENT
            val stageTrace = StoryHostTrace(sessionId, live)
            return stageTrace.track {
                val prepared = db.runInDatabaseTransaction {
                    lease = stageTrace.verifyFresh { prepare(acceptNewPolicy = false) }
                    val base = scope()
                    val branch = if (replacement == null) base else store.scopeFromParent(base, replacement.parentMessageId)
                    val host = checkNotNull(presentGm(branch.participants.values)?.takeIf { it.id == actorId })
                    val directorParticipation = branch.room.isDirectorParticipation()
                    val backstage = stage == StoryHostStage.PLANNING &&
                        (directorParticipation || branch.room.allowBackstageActions && !publicOnlyPlanning)
                    val scope = access.withSpeaker(branch, StoryReader.Gm, listOf("GM").takeIf { backstage })
                    val config = scope.room.playerSnapshot().roomConfig
                    val libraryCandidates = if (stage == StoryHostStage.SETTLEMENT && world == null && config.hostCastProposalsEnabled) {
                        val activeCardIds = scope.participants.values.toList().activeCharacterSeats().mapNotNullTo(hashSetOf()) { it.characterCardId }
                        db.characterCardDao().getAll().filter { it.id !in activeCardIds }
                            .sortedByDescending { it.updatedAt }.take(24).map { card ->
                                StoryLibraryCandidate(card.id, card.name,
                                    card.descriptionShort.ifBlank { card.description.lineSequence().firstOrNull().orEmpty() }.trim().take(80))
                            }
                    } else emptyList()
                    val scenes = db.storySceneAssetDao().listRoomScenes(sessionId)
                    val activeScene = db.resolveStoryScene(scope, scenes)
                    val tools = StoryToolContext(host, scope.participants.values.toList(), null,
                        allowBackstageActions = scope.room.allowBackstageActions && !publicOnlyPlanning, gmRelay = stage == StoryHostStage.PLANNING,
                        remainingReplies = remaining, quickChoicesEnabled = config.quickChoicesEnabled && !directorParticipation,
                        worldSettlement = world, hostStage = stage, backstagePlanning = backstage, publicEffectGuard = publicGuard,
                        relationEdges = if (stage == StoryHostStage.SETTLEMENT) StoryRelationService(db, clock).read(scope, forContext = true, hostPhase = true) else emptyList(),
                        studioTriggerMode = config.studio.triggerMode,
                        boundScenes = scenes,
                        activeSceneBindingId = activeScene.sceneBindingId, activeSceneViewId = activeScene.viewId,
                        isDirectorParticipation = directorParticipation, narrativeStyle = config.narrativeStyle,
                        sceneCastMap = config.sceneCastMap, hostCastProposalsEnabled = config.hostCastProposalsEnabled,
                        libraryCandidates = libraryCandidates)
                    val cue = directorCue ?: branch.activeChain.lastOrNull {
                        it.role == "user" && it.content.isNotBlank()
                    }?.takeIf { it.storyAuthorKind == "DIRECTOR" }?.content
                    val guidance = hostInstruction(stage, tools) + world?.let { "\n\n" + it.instruction() }.orEmpty() +
                        storyContinuationInstruction.withNewParagraphIf(continuation) +
                        (if (stage == StoryHostStage.SETTLEMENT && world == null) store.latestRuleSummary(scope).takeIf(String::isNotBlank)
                            ?.let { "\n\n上一轮声明式微规则执行摘要（仅主持人参考）：\n$it" }.orEmpty() else "") +
                        cue?.takeIf { directorParticipation && it.isNotBlank() }?.let {
                            "\n\n## 本轮导演指令（仅作执导安排，不向角色转述原文）\n$it"
                        }.orEmpty()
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
                if (stage == StoryHostStage.SETTLEMENT && world == null &&
                    end in setOf(null, StoryHostEnd.SETTLEMENT_ACCEPTED)) {
                    val rules = StoryStateRuleEngine.applyRules(buffer.board, clock(), isPublicTurn = true,
                        presentActorIds = buffer.effectiveCast(prepared.scope.participants.values.toList())
                            .filter { it.kind == "CHARACTER" && it.isAvailable() }.mapTo(hashSetOf()) { it.id },
                        skipFieldKeys = buffer.explicitlyEditedFields)
                    buffer.ruleReceiptRequired = rules.appliedChanges.isNotEmpty() || store.latestRuleSummary(prepared.scope).isNotBlank()
                    if (rules.appliedChanges.isNotEmpty()) {
                        if (publicGuard?.repeatsPrivateText(rules.publicSummary) == true) {
                            throw StoryPrivateEchoBlocked("规则摘要未通过公开检查")
                        }
                        buffer.board = rules.nextEnvelope
                        buffer.rulePublicSummary = rules.publicSummary
                        buffer.ruleGmSummary = rules.gmSummary
                    }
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
                pending.presenceChanges.isEmpty() && pending.quickChoices.isEmpty() && pending.relationUpdates.isEmpty() &&
                !pending.ruleReceiptRequired && pending.mediaSuggestion == null && pending.activeSceneBindingId == null &&
                pending.castProposals.isEmpty()) return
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
                val prepared = db.runInDatabaseTransaction {
                    lease = prepare(acceptNewPolicy = false)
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
                            effects?.buffer?.rulePublicSummary?.takeIf(String::isNotBlank)?.let {
                                "\n本回合确定性规则的公开结果（场景资料，仅作叙事参考）：$it"
                            }.orEmpty() +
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
                val (prepared, name) = db.runInDatabaseTransaction {
                    lease = trace.verifyFresh { prepare(acceptNewPolicy = false) }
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

        private suspend fun speakerModel(actor: SessionParticipantEntity, config: StoryRoomConfig): String? {
            val seatModelId = actor.modelId?.takeIf(String::isNotBlank)
            val preferredModelId = if (actor.kind == "GM") {
                config.hostModelId?.takeIf(String::isNotBlank)
                    ?: seatModelId
                    ?: defaultHostModelId()?.takeIf(String::isNotBlank)
            } else {
                seatModelId
            }
            return preferredModelId ?: roomModel()
        }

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
                    stageAudienceJson = audience,
                    streamingVisibleToJson = audience.takeUnless { stage == StoryLiveStage.HOST_PLANNING }, streamingText = "",
                    streamingHeadRevision = scope.headRevision, streamingPolicyRevision = scope.policyRevision)
            }
            val backstagePlanning = toolContext?.backstagePlanning == true
            val querySource = if (backstagePlanning && !scope.room.isDirectorParticipation()) {
                scope.activeChain.lastOrNull { it.visibleToJson == null && it.content.isNotBlank() }
            } else scope.stageMessages().lastOrNull()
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
                externalConfig.documentIds.isNotEmpty() || externalConfig.folderIds.isNotEmpty() ||
                externalConfig.gmOnlyDocumentIds.isNotEmpty() || externalConfig.gmOnlyFolderIds.isNotEmpty())) && query.isNotBlank()) {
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
                includeGraph = world == null && playerIntent == null,
                publicPlanningHistory = backstagePlanning && !scope.room.isDirectorParticipation(),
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
                stepGeneration.generate(request, toolContext, pending,
                    requireFresh = { verifyStepFresh(scope, replacement, stageTrace, ::verifyEvidence) },
                    onStreaming = {
                        state.update { it.copy(retryAttempt = 0, retryMaxAttempts = 0, retryFailureCode = null) }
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
                    onRetry = { attempt, max, code ->
                        state.update { it.copy(retryAttempt = attempt, retryMaxAttempts = max, retryFailureCode = code) }
                    },
                )
            } catch (failure: StoryModelFailure) {
                if (failure is StoryPrivateEchoBlocked) throw failure
                if (!silent && failure is StoryToolRoundLimit) throw failure
                if (!silent && details.external == null && publicGuard == null && scope.outputAudience == null) throw failure
                throw StoryModelFailure("剧场模型未完成当前阶段", failure.failureCode)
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
                streamingHeadRevision = null, streamingPolicyRevision = null, stageAudienceJson = null,
                retrievalStatusText = if (phase == StoryOrchestratorPhase.BUILDING_CONTEXT) "正在检索世界书与剧场记忆…" else null)
        } else it.copy(phase = phase, retrievalStatusText = null)
    }

    private data class ActiveRun(val sessionId: String, val job: Job, val finished: CompletableDeferred<Unit> = CompletableDeferred()) {
        @Volatile var runId: String? = null
        // 仅在 active 的同步区内读写，与运行收尾的摘除原子协调。
        var stopRequested = false
    }

    private data class StoryFailedTurnRecovery(
        val summary: StoryRecoverableFailure,
        val kind: String,
        val target: String?,
        val steps: List<suspend Running.() -> Unit>,
        val validate: suspend () -> Unit,
        val branchAnchor: MessageEntity?,
        val branchPreview: StoryLiveBranchPreview?,
        val syncRootId: String?,
        val replyRunIds: Set<String>,
        val completedReplies: Int,
        val maxReplies: Int,
    )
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
        private val skipRecoveryValidation: suspend () -> Unit = {}
        private val executionSlot = Mutex()
        private val syncReservationGate = Mutex()
        private val messageRunKinds = setOf("DIRECTOR", "EDIT_REGENERATE_PLAYER", "REGENERATE_PLAYER", "SETTLE_WORLD", "PRIVATE_WORLD", "NARRATOR_ADVANCE", "REROLL", "COMPACT_CONTEXT", "CONTINUE_STORY") + syncStoryRunKinds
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
