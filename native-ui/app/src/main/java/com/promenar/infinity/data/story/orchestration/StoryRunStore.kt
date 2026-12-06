package com.promenar.infinity.data.story.orchestration

import androidx.room.withTransaction
import com.promenar.infinity.data.local.db.InfinityDatabase
import com.promenar.infinity.data.local.db.entity.MessageEntity
import com.promenar.infinity.data.story.access.StoryAccessPolicy
import com.promenar.infinity.data.story.access.StoryReader
import com.promenar.infinity.data.story.access.StoryScope
import com.promenar.infinity.data.story.catalog.StoryPresenceBaseline
import com.promenar.infinity.data.story.catalog.playerSnapshot
import com.promenar.infinity.data.story.retrieval.StoryArtifactKind
import com.promenar.infinity.data.story.catalog.snapshot
import com.promenar.infinity.data.story.catalog.storyId
import com.promenar.infinity.data.story.catalog.storySnapshotJson
import com.promenar.infinity.data.story.state.StoryFieldAcl
import com.promenar.infinity.data.story.state.StoryVisibility
import com.promenar.infinity.data.story.state.StoryStateBoardEnvelope
import com.promenar.infinity.data.story.storage.*
import java.util.concurrent.atomic.AtomicLong
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.serialization.json.Json

internal class StoryRunStore(
    private val db: InfinityDatabase,
    private val access: StoryAccessPolicy,
    private val clock: () -> Long,
) {
    val rooms = db.storyRoomDao()
    val artifacts = db.storyArtifactDao()

    suspend fun acquire(sessionId: String, key: String, kind: String, target: String?) = db.withTransaction {
        rooms.getRunByRequestKey(sessionId, key)?.let { return@withTransaction Reservation(it, false) }
        val room = room(sessionId)
        if (rooms.getActiveRuns().isNotEmpty()) throw StoryRunBusyException()
        val maxFence = rooms.getMaxRunFence()
        val fence = lastFence.updateAndGet { Math.addExact(maxOf(it, maxFence), 1) }
        val now = clock()
        Reservation(StoryRunEntity(
            id = storyId(), sessionId = sessionId, requestKey = key, requestJson = "{}",
            kind = kind, status = "RUNNING", activeSlot = SLOT, ownerToken = storyId(), fence = fence,
            expectedHeadRevision = room.headRevision, expectedPolicyRevision = room.policyRevision,
            baseMessageId = room.activeHeadMessageId, targetMessageId = target, checkpointJson = "{}",
            createdAt = now, updatedAt = now,
        ).also { rooms.insertRun(it) }, true)
    }

    /** 调用方在同一写事务内检查繁忙状态并修改房间。 */
    suspend fun isRoomBusy(sessionId: String): Boolean = rooms.getActiveRuns().any { it.sessionId == sessionId }

    suspend fun recover() = db.withTransaction {
        rooms.getActiveRuns().forEach { rooms.updateRun(it.finished("CANCELLED")) }
    }

    suspend fun finish(lease: StoryRunEntity, status: String): StoryRunEntity = db.withTransaction {
        val persisted = rooms.getRun(lease.sessionId, lease.id)
        if (persisted != null && persisted.ownedBy(lease)) {
            persisted.finished(status).also { check(rooms.updateRun(it) == 1) }
        } else persisted ?: lease.finished(status)
    }

    suspend fun room(sessionId: String): StoryRoomEntity =
        checkNotNull(rooms.getRoom(sessionId)) { "剧场房间不存在" }

    /** 只在新步骤开始前接纳策略更新，生成期间的更新由提交围栏拒绝。 */
    suspend fun prepare(lease: StoryRunEntity, acceptNewPolicy: Boolean): StoryRunEntity = db.withTransaction {
        val current = checked(lease, checkPolicy = !acceptNewPolicy)
        val room = room(lease.sessionId)
        if (current.expectedPolicyRevision == room.policyRevision) current else {
            current.copy(expectedPolicyRevision = room.policyRevision, updatedAt = clock()).also {
                check(rooms.updateRun(it) == 1)
            }
        }
    }

    suspend fun scopeFromParent(scope: StoryScope, parentId: String?): StoryScope {
        if (parentId == scope.activeHeadMessageId) return scope
        val size = parentId?.let {
            checkNotNull(scope.chainOrder[it]) { "重说基点须属于活跃分支" } + 1
        } ?: 0
        // 保留真实活跃头及其修订供 requireCurrent 校验，只把父节点前缀交给投影器。
        val chain = scope.activeChain.take(size)
        val cast = castForBranch(scope.sessionId, chain, scope.participants.values.toList())
        return StoryScope(scope.room, chain, cast, scope.viewer, scope.speaker, scope.outputAudience,
            scope.access, storedParticipants = scope.storedParticipants, presenceByMessage = scope.presenceByMessage)
    }

    suspend fun boardFor(scope: StoryScope): StoryStateBoardEnvelope =
        StoryStateBoardHistory.restore(scope, artifacts.getStateVersions(scope.sessionId))

    suspend fun requireFresh(
        lease: StoryRunEntity, scope: StoryScope, replacement: MessageEntity?,
        verifyExternalEvidence: suspend () -> Unit = {},
    ) = db.withTransaction {
        checked(lease)
        verifyScope(scope, replacement)
        verifyExternalEvidence()
    }

    private suspend fun verifyScope(scope: StoryScope, replacement: MessageEntity?) {
        access.requireCurrent(scope, verifyHistory = true)
        check(rooms.getParticipants(scope.sessionId).associateBy { it.id } == scope.storedParticipants) {
            "剧场席位或授权已变化"
        }
        if (replacement != null) {
            check(rooms.getMessage(scope.sessionId, replacement.id) == replacement) { "待重说的发言已变化" }
        }
    }

    suspend fun commit(
        lease: StoryRunEntity,
        message: MessageEntity,
        actor: SessionParticipantEntity? = null,
        buffer: StoryToolBuffer? = null,
        scope: StoryScope? = null,
        replacement: MessageEntity? = null,
        retrievalTrace: StoryRetrievalTraceViews? = null,
        verifyExternalEvidence: suspend () -> Unit = {},
    ): StoryRunEntity = db.withTransaction {
        val persisted = checked(lease)
        val room = room(lease.sessionId)
        if (scope != null) verifyScope(scope, replacement)
        if (actor != null) {
            val authorizedSeat = if (replacement != null) scope?.participants?.get(actor.id)
                else rooms.getParticipants(lease.sessionId).firstOrNull { it.id == actor.id }
            check(authorizedSeat == actor && actor.isAvailable()) { "发言席位已变化" }
        }
        verifyExternalEvidence()
        currentCoroutineContext().ensureActive()
        rooms.insertMessage(message)
        val present = (scope?.participants?.values ?: rooms.getParticipants(message.sessionId)).filter { it.isAvailable() }
        artifacts.insertArtifact(message.presenceSnapshot(present))
        retrievalTrace?.let {
            saveTurnArtifact(message, StoryArtifactKind.RETRIEVAL_TRACE, Json.encodeToString(it))
        }
        if (message.storyAuthorKind == "GM" && message.visibleToJson == null &&
            room.playerSnapshot().roomConfig.quickChoicesEnabled && !buffer?.quickChoices.isNullOrEmpty()
        ) {
            saveTurnArtifact(message, StoryArtifactKind.QUICK_CHOICES, Json.encodeToString(buffer!!.quickChoices))
        }
        // v40 的模型身份固定在消息行，语音模型、音色与步骤身份固定在关联提交行。
        artifacts.insertTurnCommit(StoryTurnCommitEntity(
            message.id, message.sessionId, lease.id, persisted.committedSteps,
            actor?.speechModelId, actor?.voiceId, message.createdAt,
        ))
        buffer?.expressionMood?.let { mood ->
            val participantId = requireNotNull(actor?.id)
            check(message.storyParticipantId == participantId)
            artifacts.insertArtifact(StoryArtifactEntity(
                id = storyId(), sessionId = message.sessionId, anchorMessageId = message.id,
                kind = EXPRESSION_EVENT_KIND, scopeKey = if (message.visibleToJson == null) "PUBLIC" else "PRIVATE",
                itemKey = "expression:$participantId", visibleToJson = message.visibleToJson,
                payloadJson = Json.encodeToString(StoryExpressionEvent(participantId, mood)), createdAt = message.createdAt,
            ))
        }
        buffer?.dice.orEmpty().forEach { die ->
            artifacts.insertDiceRoll(StoryDiceRollEntity(
                storyId(), message.sessionId, message.id, die.callKey, requireNotNull(message.storyAuthorKind),
                message.storyParticipantId, die.inputJson, die.resultJson, die.visibleToJson, message.createdAt,
            ))
        }
        if (buffer != null && (replacement != null || buffer.board != buffer.initialBoard)) {
            artifacts.insertStateVersion(StoryStateBoardVersionEntity(
                storyId(), message.sessionId, message.id, "TURN",
                Json.encodeToString(buffer.board), message.createdAt,
            ))
        }
        if (replacement != null && scope != null) {
            saveBranchCast(scope.storedParticipants, scope.participants.values, message.createdAt)
        }
        val changes = buffer?.presenceChanges.orEmpty()
        val nextRoom = if (changes.isEmpty()) room else {
            applyPresenceChanges(message, actor, changes)
            room.copy(policyRevision = Math.addExact(room.policyRevision, 1))
        }
        if (message.storyAuthorKind == "PLAYER") consumeChoices(message.sessionId, room.activeHeadMessageId)
        val next = moveHead(nextRoom, message)
        persisted.copy(
            expectedHeadRevision = next.headRevision, expectedPolicyRevision = next.policyRevision,
            committedSteps = persisted.committedSteps + 1,
            updatedAt = next.updatedAt,
        ).also {
            check(rooms.updateRun(it) == 1)
            currentCoroutineContext().ensureActive()
        }
    }

    private suspend fun saveTurnArtifact(message: MessageEntity, kind: StoryArtifactKind, payload: String) {
        artifacts.insertArtifact(StoryArtifactEntity(
            id = storyId(), sessionId = message.sessionId, anchorMessageId = message.id, kind = kind.name,
            scopeKey = "TURN", itemKey = kind.name, visibleToJson = message.visibleToJson,
            payloadJson = payload, createdAt = message.createdAt,
        ))
    }

    private suspend fun applyPresenceChanges(
        message: MessageEntity, actor: SessionParticipantEntity?, changes: List<StoryPendingPresenceChange>,
    ) {
        val cast = rooms.getParticipants(message.sessionId)
        check(message.visibleToJson == null && message.storyAuthorKind == "GM" &&
            actor != null && presentGm(cast)?.id == actor.id && message.storyParticipantId == actor.id) {
            "只有在场主持人可以在公开阶段更新席位"
        }
        val byId = cast.associateBy { it.id }
        changes.forEach { change ->
            val seat = checkNotNull(byId[change.participantId]) { "目标席位不存在" }
            val old = seat.snapshot()
            check(seat.kind == "CHARACTER" && !old.retired && change.note.length <= 160) { "目标席位或暂离备注无效" }
            val note = change.note.takeUnless { change.present }.orEmpty()
            val eventId = storyId()
            val next = old.copy(
                absenceNote = note,
                absenceUpdatedBy = if (change.present) null else "GM",
                presenceBaseline = old.presenceBaseline ?: StoryPresenceBaseline(
                    seat.presence == "PRESENT", old.absenceNote, old.absenceUpdatedBy,
                ),
                presenceNoteArtifactId = eventId.takeUnless { change.present },
            )
            rooms.saveParticipant(seat.copy(
                presence = if (change.present) "PRESENT" else "ABSENT",
                characterSnapshotJson = storySnapshotJson.encodeToString(next),
                updatedAt = message.createdAt,
            ))
            val event = StoryPresenceEvent(seat.id, seat.displayName, change.present, note, actor.displayName)
            artifacts.insertArtifact(StoryArtifactEntity(
                id = eventId, sessionId = message.sessionId, anchorMessageId = message.id,
                kind = "PRESENCE_EVENT", scopeKey = "PUBLIC", itemKey = "presence:${seat.id}",
                payloadJson = event.encodeForBranch(old.presenceRevision), createdAt = message.createdAt,
            ))
        }
    }

    suspend fun switchHead(sessionId: String, targetId: String): StoryRoomEntity = db.withTransaction {
        val room = room(sessionId)
        val target = requireNotNull(rooms.getMessage(sessionId, targetId)) { "分支消息须属于当前房间" }
        val chain = ancestry(target)
        val cast = rooms.getParticipants(sessionId)
        val projected = castForBranch(sessionId, chain, cast)
        saveBranchCast(cast.associateBy { it.id }, projected, clock())
        moveHead(room, target)
    }

    private suspend fun ancestry(target: MessageEntity): List<MessageEntity> {
        val chain = mutableListOf(target)
        val visited = mutableSetOf(target.id)
        var parent = target.parentMessageId
        while (parent != null) {
            require(visited.add(parent)) { "剧场分支存在循环" }
            val previous = requireNotNull(rooms.getMessage(target.sessionId, parent)) { "剧场分支缺失祖先" }
            chain += previous
            parent = previous.parentMessageId
        }
        return chain.asReversed()
    }

    private suspend fun castForBranch(
        sessionId: String, chain: List<MessageEntity>, cast: List<SessionParticipantEntity>,
    ): List<SessionParticipantEntity> {
        if (cast.none { it.snapshot().presenceBaseline != null }) return cast
        val history = StoryPresenceHistory(chain, artifacts.getArtifacts(sessionId, "PRESENCE_EVENT"))
        return cast.map { history.projectSeat(it, chain.lastOrNull()?.id) }
    }

    private suspend fun saveBranchCast(
        current: Map<String, SessionParticipantEntity>, projected: Collection<SessionParticipantEntity>, updatedAt: Long,
    ) {
        projected.filter { it != current[it.id] }.forEach { rooms.saveParticipant(it.copy(updatedAt = updatedAt)) }
    }

    suspend fun applyManualBoard(sessionId: String, envelope: StoryStateBoardEnvelope): StoryStateBoardVersionEntity =
        db.withTransaction {
            require(envelope.version == StoryStateBoardEnvelope.VERSION)
            val scope = access.openScope(sessionId, StoryReader.Player, StoryReader.Player)
            val room = scope.room
            fun validateAcl(acl: StoryFieldAcl) {
                require(acl.visibility == StoryVisibility.SECRET || acl.visibleTo == null)
                scope.access.encode(acl.visibleTo)
            }
            envelope.shared.fieldAcl.values.forEach(::validateAcl)
            require(envelope.cards.map { it.id }.distinct().size == envelope.cards.size)
            envelope.cards.forEach { card ->
                require(card.ownerId in scope.participants)
                validateAcl(StoryFieldAcl(card.visibility, card.visibleTo))
                card.fieldAcl.values.forEach(::validateAcl)
            }
            val now = clock()
            val head = scope.activeChain.lastOrNull()
            // 状态编辑的公共字段须锚定公开节点，私聊正文与受众原样保留。
            val anchor = if (head == null || head.visibleToJson != null) {
                MessageEntity(storyId(), sessionId, "user", "", status = "completed",
                    parentMessageId = head?.id, createdAt = now, storyAuthorKind = "NARRATOR")
                    .also { rooms.insertMessage(it) }
            } else head
            val old = artifacts.getStateVersion(sessionId, anchor.id)
            val version = StoryStateBoardVersionEntity(old?.id ?: storyId(), sessionId, anchor.id,
                "MANUAL", Json.encodeToString(envelope), now)
            if (old == null) artifacts.insertStateVersion(version) else check(artifacts.updateStateVersion(version) == 1)
            val revision = if (anchor.id == head?.id) room.headRevision else Math.addExact(room.headRevision, 1)
            val updated = room.copy(activeHeadMessageId = anchor.id, headRevision = revision,
                policyRevision = Math.addExact(room.policyRevision, 1), updatedAt = now)
            check(rooms.updateRoom(updated) == 1)
            check(rooms.updateSessionSummary(sessionId, publicPreview(sessionId, anchor), now) == 1)
            version
        }

    private suspend fun consumeChoices(sessionId: String, head: String?) {
        if (head == null) return
        artifacts.getArtifacts(sessionId, StoryArtifactKind.QUICK_CHOICES.name)
            .filter { it.anchorMessageId == head }.forEach { artifacts.deleteArtifact(sessionId, it.id) }
    }

    private suspend fun moveHead(room: StoryRoomEntity, message: MessageEntity): StoryRoomEntity {
        val now = clock()
        val next = room.copy(activeHeadMessageId = message.id, headRevision = Math.addExact(room.headRevision, 1), updatedAt = now)
        check(rooms.updateRoom(next) == 1)
        check(rooms.updateSessionSummary(room.sessionId, publicPreview(room.sessionId, message), now) == 1)
        return next
    }

    private suspend fun publicPreview(sessionId: String, tip: MessageEntity): String? {
        var current: MessageEntity? = tip
        val visited = mutableSetOf<String>()
        while (current != null && visited.add(current.id)) {
            if (current.visibleToJson == null && current.content.isNotBlank()) return current.content
            current = current.parentMessageId?.let { rooms.getMessage(sessionId, it) }
        }
        return null
    }

    private suspend fun checked(lease: StoryRunEntity, checkPolicy: Boolean = true): StoryRunEntity {
        val run = rooms.getRun(lease.sessionId, lease.id)
        val room = room(lease.sessionId)
        check(run != null && run.ownedBy(lease) &&
            run.expectedHeadRevision == lease.expectedHeadRevision &&
            run.expectedPolicyRevision == lease.expectedPolicyRevision &&
            room.headRevision == run.expectedHeadRevision &&
            (!checkPolicy || room.policyRevision == run.expectedPolicyRevision)) { "剧场分支、授权或运行凭据已变化" }
        return run
    }

    private fun StoryRunEntity.ownedBy(lease: StoryRunEntity) =
        activeSlot == SLOT && status == "RUNNING" && ownerToken != null &&
            ownerToken == lease.ownerToken && fence == lease.fence

    private fun StoryRunEntity.finished(status: String) =
        copy(status = status, activeSlot = null, ownerToken = null, checkpointJson = "{}", updatedAt = clock())

    data class Reservation(val run: StoryRunEntity, val acquired: Boolean)

    companion object {
        private const val SLOT = "THEATER_GLOBAL"
        private val lastFence = AtomicLong()
    }
}

internal fun StoryStateBoardVersionEntity.decodeBoard(): StoryStateBoardEnvelope? =
    runCatching { Json.decodeFromString<StoryStateBoardEnvelope>(snapshotJson) }
        .getOrNull()?.takeIf { it.version == StoryStateBoardEnvelope.VERSION }

class StoryRunBusyException : IllegalStateException("已有剧场正在生成")

internal fun MessageEntity.presenceSnapshot(present: Collection<SessionParticipantEntity>) = StoryArtifactEntity(
    id = storyId(), sessionId = sessionId, anchorMessageId = id,
    kind = StoryArtifactKind.PRESENCE_SNAPSHOT.name, scopeKey = "TURN", itemKey = "在场席位",
    visibleToJson = visibleToJson, payloadJson = Json.encodeToString(present.map { it.id }.distinct().sorted()), createdAt = createdAt,
)
