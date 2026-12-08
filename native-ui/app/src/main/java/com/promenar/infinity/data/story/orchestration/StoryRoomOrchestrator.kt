package com.promenar.infinity.data.story.orchestration

import androidx.room.withTransaction
import com.promenar.infinity.data.story.context.StoryExternalContext
import com.promenar.infinity.data.story.external.StoryExternalKnowledgeService
import com.promenar.infinity.data.story.external.StoryExternalResult
import com.promenar.infinity.data.story.external.estimateExternalTokens
import com.promenar.infinity.data.local.db.InfinityDatabase
import com.promenar.infinity.data.local.db.entity.MessageEntity
import com.promenar.infinity.data.remote.protocol.ProtocolMessage
import com.promenar.infinity.data.story.access.*
import com.promenar.infinity.data.story.catalog.playerSnapshot
import com.promenar.infinity.data.story.catalog.snapshot
import com.promenar.infinity.data.story.catalog.storyId
import com.promenar.infinity.data.story.catalog.storyDisplayName
import com.promenar.infinity.data.story.context.StoryContextOptions
import com.promenar.infinity.data.story.context.StoryTurnContextBuilder
import com.promenar.infinity.data.story.context.StoryTurnContext
import com.promenar.infinity.data.story.context.StoryContextBudgetResolver
import com.promenar.infinity.data.story.state.StoryStateBoardEnvelope
import com.promenar.infinity.data.story.storage.SessionParticipantEntity
import com.promenar.infinity.data.story.storage.StoryRunEntity
import com.promenar.infinity.startup.diagnostics.AppDiagnostics
import java.util.concurrent.atomic.AtomicLong
import java.util.concurrent.atomic.AtomicReference
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

enum class StoryOrchestratorPhase { IDLE, ACQUIRING, PLANNING, BUILDING_CONTEXT, STREAMING, EXECUTING_TOOLS, COMMITTING, CANCELLING }

data class StoryOrchestratorLiveState(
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

    suspend fun sendPlayerMessage(
        sessionId: String,
        content: String,
        audience: List<String>? = null,
        explicitTargetParticipantId: String? = null,
        requestKey: String = storyId(),
        settleWorldEffects: Boolean = false,
    ): StoryRunEntity = run(sessionId, requestKey, if (audience != null && settleWorldEffects) "PRIVATE_WORLD" else "PLAYER") {
        val current = scope()
        val privateAudience = audience?.let {
            require(it.isNotEmpty()) { "私聊须指定受众" }
            current.access.normalize(it + "PLAYER")
        }
        val cast = current.participants.values
        val target = explicitTargetParticipantId?.let { id ->
            requireNotNull(cast.find { it.id == id && it.isAvailable() }) { "目标席位不在场" }.also { actor ->
                require(privateAudience == null || actor.reader().key in privateAudience) { "目标席位未获私聊授权" }
            }
        }
        if (privateAudience != null && settleWorldEffects) {
            require(presentGm(cast) != null) { "结算需要在场主持人" }
        }
        val input = commitInput(content, "PLAYER", privateAudience)
        replyToPlayer(input, target?.id, settleWorldEffects)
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
    ): StoryRunEntity = regeneratePlayer(sessionId, playerMessageId, viewer, settleWorldEffects, requestKey, newContent)

    suspend fun regenerateFromPlayerMessage(
        sessionId: String,
        playerMessageId: String,
        viewer: StoryReader,
        settleWorldEffects: Boolean = false,
        requestKey: String = storyId(),
    ): StoryRunEntity = regeneratePlayer(sessionId, playerMessageId, viewer, settleWorldEffects, requestKey, null)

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
        requestKey: String, editedContent: String?,
    ): StoryRunEntity {
        val kind = if (editedContent == null) "REGENERATE_PLAYER" else "EDIT_REGENERATE_PLAYER"
        suspend fun target(): MessageEntity {
            val message = store.visibleMessage(sessionId, messageId, viewer)
            require(message.storyAuthorKind == "PLAYER") { "仅可重生成玩家消息的回复" }
            if (editedContent != null) {
                require(editedContent.isNotBlank()) { "剧场消息不能为空" }
                store.requireNonInitial(message)
            }
            return message
        }
        val result = run(sessionId, requestKey, kind, messageId, validateReplay = { target() }, validate = { target() }) {
            val original = target()
            val input = if (editedContent != null) commitEditedPlayer(original, editedContent) else original.also {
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

    suspend fun injectNarration(
        sessionId: String, content: String, triggerRelay: Boolean = false, requestKey: String = storyId(),
    ): StoryRunEntity = run(sessionId, requestKey, "NARRATION") {
        commitInput(content, "NARRATOR")
        if (triggerRelay) relay(content, explicit = null, fromPlayer = false)
    }

    suspend fun triggerActorTurn(
        sessionId: String, participantId: String, audience: List<String>? = null, requestKey: String = storyId(),
    ): StoryRunEntity = run(sessionId, requestKey, "ACTOR") {
        checkNotNull(actorStep(participantId, audience, acceptNewPolicy = false)) { "目标席位不在场" }
    }

    suspend fun rerollMessage(
        sessionId: String, targetMessageId: String, viewer: StoryReader, requestKey: String = storyId(),
    ): StoryRunEntity = run(sessionId, requestKey, "REROLL", targetMessageId) {
        val current = access.openScope(sessionId, viewer, StoryReader.Player)
        val target = requireNotNull(current.messagesById[targetMessageId]) { "重说消息须属于当前活跃分支" }
        require(current.knows(target, viewer) && current.access.isVisibleToReader(target.visibleToJson, viewer)) {
            "当前视角无权重说此消息"
        }
        require(target.storyAuthorKind == "GM" || target.storyAuthorKind == "CHARACTER") { "仅可重说演员发言" }
        val actor = requireNotNull(target.storyParticipantId) { "原发言席位不存在" }
        val audience = current.access.decode(target.visibleToJson)?.sorted()
        checkNotNull(actorStep(actor, audience, replacement = target))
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

    suspend fun applyManualStateBoard(sessionId: String, envelope: StoryStateBoardEnvelope) =
        withContext(Dispatchers.IO) {
            db.withTransaction {
                requireOpenRoom(sessionId)
                store.applyManualBoard(sessionId, envelope)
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
        validateReplay: (suspend () -> Unit)? = null,
        validate: suspend () -> Unit = {},
        body: suspend Running.() -> Unit,
    ): StoryRunEntity = withContext(Dispatchers.IO) {
        require(requestKey.isNotBlank())
        suspend fun replay(): StoryRunEntity? = db.withTransaction {
            val previous = rooms.getRunByRequestKey(sessionId, requestKey) ?: return@withTransaction null
            validateReplay?.invoke()
            if (kind in messageRunKinds || previous.kind in messageRunKinds) {
                require(previous.kind == kind && previous.targetMessageId == target) { "请求标识已用于其他剧场操作" }
            }
            previous
        }
        replay()?.let { return@withContext it }
        if (!executionSlot.tryLock()) {
            replay()?.let { return@withContext it }
            if (kind in messageRunKinds) recordMessageOperation(sessionId, kind, "BUSY", rooms.getRoom(sessionId)?.headRevision)
            throw StoryRunBusyException()
        }
        val running = ActiveRun(sessionId, currentCoroutineContext().job)
        val accepted = synchronized(active) {
            if (sessionId in deletingSessions) false else {
                active.set(running)
                true
            }
        }
        if (!accepted) {
            executionSlot.unlock()
            error("剧场房间正在删除")
        }
        // 待消费的错误跨运行保留，直到所属房间清除或后续错误替换。
        state.update { it.copy(activeSessionId = sessionId, phase = StoryOrchestratorPhase.ACQUIRING) }
        var lease: StoryRunEntity? = null
        var status = "FAILED"
        var eventStatus: String? = null
        try {
            // 保证占槽成功后，即使调用方同时取消，也能取得用于清槽的凭据。
            withContext(NonCancellable) {
                val reservation = store.acquire(sessionId, requestKey, kind, target, validate)
                if (reservation.acquired) lease = reservation.run
            }
            val acquired = lease ?: return@withContext checkNotNull(replay())
            currentCoroutineContext().ensureActive()
            val runner = Running(acquired)
            state.update { it.copy(activeRunId = acquired.id) }
            try {
                runner.body()
                status = "COMPLETED"
            } finally {
                lease = runner.lease
            }
        } catch (cancelled: CancellationException) {
            status = "CANCELLED"
            throw cancelled
        } catch (failure: Exception) {
            eventStatus = operationFailure(failure)
            if (lease == null) throw failure
            val message = if (failure is StoryModelFailure) failure.message else "剧场运行未完成"
            val sequence = errorSequence.incrementAndGet()
            state.update { it.copy(lastError = message, errorSessionId = sessionId, errorSeq = sequence) }
        } finally {
            withContext(NonCancellable) {
                try {
                    lease = lease?.let { store.finish(it, status) }
                    if (kind in messageRunKinds) {
                        recordMessageOperation(sessionId, kind, eventStatus ?: status, rooms.getRoom(sessionId)?.headRevision)
                    }
                } finally {
                    active.compareAndSet(running, null)
                    state.update {
                        StoryOrchestratorLiveState(
                            lastError = it.lastError,
                            errorSessionId = it.errorSessionId,
                            errorSeq = it.errorSeq,
                        )
                    }
                    executionSlot.unlock()
                    running.finished.complete(Unit)
                }
            }
        }
        checkNotNull(lease)
    }

    private inner class Running(var lease: StoryRunEntity) {
        val sessionId get() = lease.sessionId

        var branchAnchor: MessageEntity? = null

        suspend fun scope(): StoryScope {
            val base = access.openScope(sessionId, StoryReader.Player, StoryReader.Player)
            return branchAnchor?.let { store.scopeAtMessage(base, it) } ?: base
        }

        suspend fun commitEditedPlayer(target: MessageEntity, content: String): MessageEntity {
            val edited = db.withTransaction {
                val (message, branch) = store.editedMessage(target, content)
                phase(StoryOrchestratorPhase.COMMITTING)
                lease = store.commit(lease, message, scope = branch)
                message
            }
            enqueueEditedMessage(edited, lease.expectedHeadRevision)
            return edited
        }

        suspend fun commitInput(content: String, author: String, audience: List<String>? = null): MessageEntity {
            require(content.isNotBlank()) { "剧场消息不能为空" }
            val current = scope()
            phase(StoryOrchestratorPhase.COMMITTING)
            val message = message(content, author, current.activeHeadMessageId, current.access.encode(audience))
            lease = store.commit(lease, message)
            postTurnProcessor?.enqueue(message, StoryReader.Player, audience, lease.expectedHeadRevision)
            return message
        }

        suspend fun manualRegenerationTarget(original: MessageEntity, input: MessageEntity): String? {
            val current = scope()
            if (input.visibleToJson != null || current.room.schedulingMode != "MANUAL") return null
            val cast = current.participants.values.filter { it.isAvailable() }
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
                relay(input.content, explicit, fromPlayer = true)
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
            val replies = if (settleWorldEffects) ordered.filterNot { it.kind == "GM" } else ordered
            for (seat in replies.take(current.room.maxAutoReplies)) {
                actorStep(seat.id, audience, acceptNewPolicy = false)
            }
            if (settleWorldEffects) settle(input, fromCurrentReply = true)
        }

        suspend fun settle(source: MessageEntity, fromCurrentReply: Boolean = false) {
            val settlement = db.withTransaction {
                if (fromCurrentReply) store.worldSettlement(sessionId, source, scope().activeChain.last(), lease.id)
                else store.worldSettlement(sessionId, source)
            }
            branchAnchor = settlement.anchor
            val current = scope()
            val host = checkNotNull(presentGm(current.participants.values))
            val gmLed = current.room.schedulingMode == "GM_LED"
            val max = current.room.maxAutoReplies
            state.update { it.copy(maxAutoReplies = max) }
            val result = checkNotNull(actorStep(host.id, null, gmRelay = gmLed, remaining = max - 1,
                relayMode = current.room.schedulingMode, acceptNewPolicy = false, worldSettlement = settlement))
            countReply()
            if (gmLed) followHostPlan(result.plan, max, allowPrivate = false)
        }

        private suspend fun followHostPlan(plan: List<StorySpeakerStep>, max: Int, allowPrivate: Boolean) {
            for (step in plan) {
                val current = scope()
                if (current.room.schedulingMode != "GM_LED" ||
                    (step.audience != null && (!allowPrivate || !current.room.allowBackstageActions)) ||
                    state.value.completedAutoReplies >= minOf(max, current.room.maxAutoReplies)
                ) break
                val valid = runCatching {
                    scheduler.validateGmPlan(listOf(step), current.participants.values.toList(),
                        allowPrivate && current.room.allowBackstageActions, remaining = 1)
                }.getOrNull()?.singleOrNull() ?: break
                if (actorStep(valid.participantId, valid.audience, acceptNewPolicy = false, relayMode = "GM_LED") == null) break
                countReply()
            }
        }

        suspend fun relay(origin: String, explicit: String?, fromPlayer: Boolean) {
            phase(StoryOrchestratorPhase.PLANNING)
            val start = scope()
            val mode = start.room.schedulingMode
            val startCast = start.participants.values.toList()
            val selected = explicit ?: scheduler.manual(startCast, origin)?.id
            val max = start.room.maxAutoReplies.coerceIn(1, 8)
            state.update { it.copy(maxAutoReplies = max) }
            if (mode == "MANUAL") {
                selected?.let { if (actorStep(it, null, relayMode = mode) != null) countReply() }
                return
            }
            if (mode == "GM_LED") {
                val gm = presentGm(startCast) ?: return
                if (fromPlayer && start.room.allowBackstageActions) {
                    actorStep(gm.id, listOf("GM"), gmJudgment = true, relayMode = mode)
                }
                val result = actorStep(gm.id, null, gmRelay = true, remaining = max - 1, relayMode = mode) ?: return
                countReply()
                followHostPlan(result.plan, max, allowPrivate = true)
                return
            }

            var previous = start.activeChain.asReversed().firstOrNull {
                it.storyAuthorKind in setOf("GM", "CHARACTER") && it.visibleToJson == null
            }?.storyParticipantId
            repeat(max) { index ->
                phase(StoryOrchestratorPhase.PLANNING)
                val (current, roomModelId) = db.withTransaction {
                    lease = store.prepare(lease, acceptNewPolicy = true)
                    scope() to rooms.getSession(sessionId)?.modelId?.takeIf(String::isNotBlank)
                }
                val budget = minOf(max, current.room.maxAutoReplies)
                if (current.room.schedulingMode != mode || index >= budget) return
                val cast = current.participants.values.toList()
                val actor = if (mode == "ROUND_ROBIN") {
                    scheduler.roundRobin(cast, previous, index, budget, selected)
                } else {
                    store.requireFresh(lease, current, replacement = null)
                    val public = current.stageMessages().takeLast(16).map {
                        ProtocolMessage("user", "[${current.authorDisplayName(it)}] ${it.content}")
                    }
                    val text = if (index == 0) origin else current.stageMessages().lastOrNull()?.content.orEmpty()
                    scheduler.natural(cast, text, selected.takeIf { index == 0 }, previous, public, gateway, modelId = roomModelId) {
                        scope().participants.values.toList()
                    }
                } ?: return
                val result = actorStep(actor.id, null, relayMode = mode) ?: run {
                    val latest = scope()
                    if (latest.room.schedulingMode != mode || index >= latest.room.maxAutoReplies) return
                    val fallback = scheduler.roundRobin(latest.participants.values.toList(), previous, index,
                        minOf(max, latest.room.maxAutoReplies)) ?: return
                    actorStep(fallback.id, null, relayMode = mode) ?: return
                }
                previous = result.actorId
                countReply()
            }
        }

        suspend fun actorStep(
            actorId: String,
            audience: List<String>?,
            replacement: MessageEntity? = null,
            gmJudgment: Boolean = false,
            gmRelay: Boolean = false,
            remaining: Int = 0,
            relayMode: String? = null,
            acceptNewPolicy: Boolean = replacement == null,
            worldSettlement: StoryWorldSettlement? = null,
        ): ActorResult? {
            phase(StoryOrchestratorPhase.BUILDING_CONTEXT)
            val prepared = db.withTransaction {
                lease = store.prepare(lease, acceptNewPolicy)
                val base = scope()
                val branch = if (replacement == null) base else store.scopeFromParent(base, replacement.parentMessageId)
                val actor = branch.participants[actorId]?.takeIf { it.isAvailable() } ?: return@withTransaction null
                val speaker = actor.reader()
                val scope = access.withSpeaker(branch, speaker, audience)
                access.requireCurrent(scope, verifyHistory = true)
                val query = scope.stageMessages().lastOrNull()?.content.orEmpty()
                if (gmJudgment && !scope.room.allowBackstageActions) return@withTransaction null
                if (relayMode != null && (scope.room.schedulingMode != relayMode ||
                        state.value.completedAutoReplies >= scope.room.maxAutoReplies)) return@withTransaction null
                require(scope.outputAudience == null || speaker.key in scope.outputAudience) { "发言席位须在私聊受众中" }
                val effectiveCast = scope.participants.values.toList()
                val roomModelId = rooms.getSession(sessionId)?.modelId?.takeIf(String::isNotBlank)
                val config = scope.room.playerSnapshot().roomConfig
                val toolContext = StoryToolContext(actor, effectiveCast, scope.outputAudience, scope.room.allowSelfStateWrite,
                    scope.room.allowBackstageActions && worldSettlement == null,
                    gmRelay, minOf(remaining, scope.room.maxAutoReplies - 1),
                    quickChoicesEnabled = config.quickChoicesEnabled, worldSettlement = worldSettlement)
                val tools = toolBridge.tools(toolContext)
                val instruction = when {
                    gmJudgment -> "当前是仅主持人可见的幕后判定阶段，对玩家不可见。禁止撰写公开剧情叙事正文。" +
                        "仅在需要暗骰时调用 roll_dice（secret=true），或在维护仅主持人可见的状态字段时调用 " +
                        "state_define / state_update。无需暗骰或维护幕后状态时直接返回空文本。" +
                        "工具执行完毕后返回空文本或不超过 40 字的幕后记录。"
                    gmRelay -> {
                        val candidates = JsonArray(effectiveCast.filter { it.kind == "CHARACTER" && it.isAvailable() }.map {
                            buildJsonObject {
                                put("participant_id", it.id)
                                put("name", it.displayName)
                            }
                        })
                        "当前为公开叙事阶段。需要角色接力时调用 propose_next_speakers。" +
                            "剩余名额为 ${toolContext.remainingReplies}，在场候选：$candidates"
                    }
                    replacement != null -> "从当前剧情位置重新生成 ${actor.storyDisplayName} 的一条发言。"
                    else -> "以 ${actor.storyDisplayName} 的身份推进当前剧情，只生成该席位的一条发言。"
                }
                val guidance = if (toolContext.canManagePresence) {
                    val roster = JsonArray(effectiveCast.filter { it.kind == "CHARACTER" && !it.snapshot().retired }.map {
                        buildJsonObject {
                            put("participant_id", it.id)
                            put("name", it.displayName)
                            put("presence", it.presence)
                            put("note", it.snapshot().absenceNote)
                        }
                    })
                    buildString {
                        appendLine(instruction)
                        append("剧情需要角色首次入场、暂离或回归时，调用 set_actor_presence。")
                        if (toolContext.canPropose) {
                            append("将未入场角色设为 PRESENT 后，可在同回合调用 propose_next_speakers 安排其发言。")
                        }
                        append("角色席位：$roster")
                    }
                } else instruction
                val modelId = actor.modelId?.takeIf(String::isNotBlank) ?: roomModelId
                PreparedActor(actor, scope, toolContext, StoryToolBuffer(store.boardFor(scope)),
                    StoryLlmRequest(sessionId, modelId, listOf(ProtocolMessage("system", guidance)), tools, actor.samplingJson), query)
            } ?: return null
            val (actor, scope, toolContext, pending, baseRequest, query) = prepared
            val config = scope.room.playerSnapshot().roomConfig
            val modelId = gateway.resolveModelId(baseRequest.modelId)
            val budget = StoryContextBudgetResolver.resolve(gateway.modelContextLength(modelId), config.contextBudgetPreset,
                config.ragEnabled, config.externalKnowledge.enabled)
            var fallbackReason: String? = null
            val externalConfig = config.externalKnowledge
            val externalCanSearch = budget.externalTokenBudget > 0 &&
                (externalConfig.collections.isNotEmpty() || externalConfig.folderIds.isNotEmpty() || externalConfig.documentIds.isNotEmpty())
            val embedding = if ((config.ragEnabled || externalCanSearch) && query.isNotBlank()) {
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
            store.requireFresh(lease, scope, replacement)
            val external = if (externalConfig.enabled) {
                val result = try {
                    externalKnowledgeService.retrieve(sessionId, externalConfig, query, embedding?.values, embedding?.modelKey,
                        scope.speaker, scope.outputAudience, gmJudgment && scope.room.allowBackstageActions,
                        budget.externalTokenBudget, ::estimateExternalTokens)
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (_: Exception) {
                    StoryExternalResult(StoryExternalStatus.SOURCE_UNAVAILABLE)
                }
                StoryExternalContext(scope, externalConfig, query, result)
            } else null
            val details = contextBuilder.build(scope, StoryContextOptions(query, embedding?.values, embedding?.modelKey,
                loreBudget = budget.toLorebookBudget(), stateToolsAvailable = baseRequest.tools.isNotEmpty(),
                includeGraph = config.graphEnabled, externalResult = external))
            val request = baseRequest.copy(modelId = modelId,
                messages = baseRequest.messages + listOfNotNull(worldSettlement?.let { ProtocolMessage("system", it.instruction()) }) +
                    details.messages.map { ProtocolMessage(it.role, it.content) })
            val trace = details.trace(config.ragEnabled, config.graphEnabled, fallbackReason.takeIf { config.ragEnabled }, scope.outputAudience == null)
            val visibleTo = scope.access.encode(scope.outputAudience)
            state.update {
                it.copy(activeSpeakerParticipantId = actor.id, activeSpeakerName = actor.storyDisplayName,
                    streamingVisibleToJson = visibleTo, streamingText = "",
                    streamingHeadRevision = scope.headRevision, streamingPolicyRevision = scope.policyRevision)
            }
            val backstage = details.external?.hasBackstage == true
            suspend fun verifyExternalEvidence() {
                val result = details.external ?: return
                check(externalKnowledgeService.sourcesAreCurrent(externalConfig, result)) { "外部资料已变化，请重试当前回合" }
            }
            val generated = try {
                StoryStepGeneration(gateway, toolBridge).generate(request, toolContext, pending,
                    requireFresh = { store.requireFresh(lease, scope, replacement, ::verifyExternalEvidence) },
                    onStreaming = { phase(StoryOrchestratorPhase.STREAMING) },
                    onText = { text -> if (!backstage && worldSettlement == null) state.update { it.copy(streamingText = text) } },
                    onTools = { phase(StoryOrchestratorPhase.EXECUTING_TOOLS) },
                )
            } catch (failure: StoryModelFailure) {
                if (details.external == null && worldSettlement == null && scope.outputAudience == null) throw failure
                throw StoryModelFailure("剧场模型未完成发言")
            }
            val hasPresenceChanges = pending.presenceChanges.isNotEmpty()
            val effects = pending.dice.isNotEmpty() || pending.board != pending.initialBoard ||
                hasPresenceChanges || pending.expressionMood != null
            if (gmJudgment && !effects) return ActorResult(actor.id, emptyList())
            val content = when {
                backstage -> "主持人私密判定"
                worldSettlement?.repeatsPrivateText(generated.text) == true ->
                    throw StoryModelFailure("主持人结算未生成可公开正文")
                generated.text.isNotBlank() -> generated.text
                worldSettlement != null -> "主持人完成了世界效果结算"
                gmJudgment -> "主持人私密判定"
                hasPresenceChanges -> "主持人更新了席位状态"
                else -> throw StoryModelFailure("剧场模型未返回发言")
            }
            val parent = if (replacement != null) replacement.parentMessageId else scope.activeHeadMessageId
            val output = if (backstage || worldSettlement != null) generated.copy(text = "", thinking = null) else generated
            val message = message(content, actor.kind, parent, visibleTo, actor.id, output)
            phase(StoryOrchestratorPhase.COMMITTING)
            lease = store.commit(lease, message, actor, pending, scope, replacement, trace,
                settlement = worldSettlement, verifyExternalEvidence = ::verifyExternalEvidence)
            branchAnchor = null
            postTurnProcessor?.enqueue(message, actor.reader(), scope.outputAudience, lease.expectedHeadRevision)
            phase(StoryOrchestratorPhase.PLANNING)
            return ActorResult(actor.id, pending.plan)
        }

        private fun message(
            content: String, kind: String, parent: String?, visibleTo: String?, actor: String? = null,
            generated: StoryGeneratedStep? = null,
        ) = MessageEntity(
            storyId(), sessionId, if (actor == null) "user" else "assistant", content,
            modelId = generated?.modelId, status = "completed", reasoning = generated?.thinking,
            tokens = generated?.tokensJson, parentMessageId = parent, createdAt = clock(),
            storyAuthorKind = kind, storyParticipantId = actor, visibleToJson = visibleTo,
        )

        private fun countReply() = state.update { it.copy(completedAutoReplies = it.completedAutoReplies + 1) }
    }

    private fun phase(phase: StoryOrchestratorPhase) = state.update {
        if (phase == StoryOrchestratorPhase.PLANNING || phase == StoryOrchestratorPhase.BUILDING_CONTEXT) {
            it.copy(phase = phase, activeSpeakerName = null, activeSpeakerParticipantId = null,
                streamingText = "", streamingVisibleToJson = null,
                streamingHeadRevision = null, streamingPolicyRevision = null,
                retrievalStatusText = if (phase == StoryOrchestratorPhase.BUILDING_CONTEXT) "正在检索世界书与剧场记忆…" else null)
        } else it.copy(phase = phase, retrievalStatusText = null)
    }

    private data class ActiveRun(val sessionId: String, val job: Job, val finished: CompletableDeferred<Unit> = CompletableDeferred())
    private data class ActorResult(val actorId: String, val plan: List<StorySpeakerStep>)
    private data class PreparedActor(
        val actor: SessionParticipantEntity, val scope: StoryScope, val toolContext: StoryToolContext,
        val pending: StoryToolBuffer, val request: StoryLlmRequest, val query: String,
    )

    companion object {
        private val executionSlot = Mutex()
        private val messageRunKinds = setOf("EDIT_REGENERATE_PLAYER", "REGENERATE_PLAYER", "SETTLE_WORLD", "PRIVATE_WORLD")
    }
}

private fun recordMessageOperation(sessionId: String, operation: String, status: String, revision: Long?) {
    // AppDiagnostics 在事件进入落盘队列前将会话标识转换为哈希引用。
    AppDiagnostics.record("theater.message_operation", mapOf(
        "sessionId" to sessionId, "operation" to operation, "status" to status, "headRevision" to revision,
    ))
}

private fun operationFailure(failure: Exception): String = when (failure) {
    is CancellationException -> "CANCELLED"
    is StoryRunBusyException -> "BUSY"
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
        lorebookBudgetTokens = lore.availableTokens,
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
