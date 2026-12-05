package com.promenar.infinity.data.story.catalog

import androidx.room.withTransaction
import com.promenar.infinity.data.local.db.InfinityDatabase
import com.promenar.infinity.data.local.db.THEATER_SENTINEL_AGENT_ID
import com.promenar.infinity.data.local.db.THEATER_SESSION_MODE
import com.promenar.infinity.data.local.db.entity.MessageEntity
import com.promenar.infinity.data.local.db.entity.SessionEntity
import com.promenar.infinity.data.state.StateBoard
import com.promenar.infinity.data.story.access.allowsDirector
import com.promenar.infinity.data.story.state.StoryActorStateCard
import com.promenar.infinity.data.story.state.StoryStateBoardEnvelope
import com.promenar.infinity.data.story.storage.*

class StoryRoomManager(
    private val db: InfinityDatabase,
    private val catalog: StoryCatalogRepository,
    private val clock: () -> Long = System::currentTimeMillis,
) {
    private val rooms = db.storyRoomDao()
    private val artifacts = db.storyArtifactDao()

    suspend fun createRoom(draft: StoryRoomDraft): StoryRoomEntity = db.withTransaction {
        require(draft.title.isNotBlank())
        require(draft.lorebookIds.distinct().size == draft.lorebookIds.size) { "房间世界书不能重复绑定" }
        val id = storyId()
        val now = clock()
        val player = if (draft.playerPersonaId == null) catalog.getDefaultPersona()
        else requireNotNull(catalog.getPersona(draft.playerPersonaId)) { "玩家人设不存在" }
        val participants = draft.participants.mapIndexed { index, actor -> participant(id, storyId(), index, actor, now) }
        validateCast(participants, draft.scheduling, draft.maxAutoReplies)
        val room = StoryRoomEntity(
            id, player?.id, player?.avatarPath,
            storySnapshotJson.encodeToString(StoryPlayerSnapshot(player?.name ?: "玩家", player?.description.orEmpty(), player?.secretNotes.orEmpty())),
            draft.perspective.name, spoilerLocked = draft.spoilerLocked,
            schedulingMode = draft.scheduling.name, maxAutoReplies = draft.maxAutoReplies,
            allowBackstageActions = draft.allowBackstageActions, allowSelfStateWrite = draft.allowSelfStateWrite,
            createdAt = now, updatedAt = now,
        )
        require(room.perspectiveMode != "DIRECTOR" || room.allowsDirector()) { "硬核锁定房间须从玩家视角开始" }
        val opening = draft.opening?.takeIf(String::isNotBlank)
        rooms.createRoom(SessionEntity(
            id, THEATER_SENTINEL_AGENT_ID, draft.title, lastMessage = opening,
            createdAt = now, updatedAt = now, sessionMode = THEATER_SESSION_MODE,
        ), room)
        participants.forEach { rooms.saveParticipant(it) }
        draft.lorebookIds.forEachIndexed { index, bookId -> catalog.createBinding(id, bookId, index) }

        // WP1 的状态快照必须锚定消息。空旁白只作为无开场白房间的初始锚点。
        val anchor = MessageEntity(
            storyId(), id, "user", opening.orEmpty(), status = "completed", createdAt = now, storyAuthorKind = "NARRATOR",
        )
        rooms.insertMessage(anchor)
        if (opening != null) artifacts.insertTurnCommit(StoryTurnCommitEntity(anchor.id, id, createdAt = now))
        val initial = StoryStateBoardEnvelope(cards = participants.map {
            StoryActorStateCard(id = it.id, ownerId = it.id, board = StateBoard(it.displayName, emptyList()))
        })
        artifacts.insertStateVersion(StoryStateBoardVersionEntity(
            storyId(), id, anchor.id, "INITIAL", storySnapshotJson.encodeToString(initial), now,
        ))
        room.copy(activeHeadMessageId = anchor.id, headRevision = 1).also { rooms.updateRoom(it) }
    }

    suspend fun getCast(sessionId: String): List<SessionParticipantEntity> =
        rooms.getParticipants(sessionId).filterNot { it.snapshot().retired }

    suspend fun addParticipant(sessionId: String, actor: StoryParticipantDraft): SessionParticipantEntity = db.withTransaction {
        val room = requireRoom(sessionId)
        val all = rooms.getParticipants(sessionId)
        val order = (all.maxOfOrNull { it.sortIndex } ?: -1) + 1
        val newActor = participant(sessionId, storyId(), order, actor, clock())
        validateCast(all.filterNot { it.snapshot().retired } + newActor, room.scheduling(), room.maxAutoReplies)
        rooms.saveParticipant(newActor)
        rooms.updateRoom(room.withPolicyChange(clock()))
        newActor
    }

    suspend fun editParticipant(sessionId: String, id: String, actor: StoryParticipantDraft): SessionParticipantEntity =
        changeParticipant(sessionId, id) { previous ->
            require(actor.kind.name == previous.kind) { "席位类型不可修改" }
            require(actor.characterCardId == null || actor.characterCardId == previous.characterCardId) { "席位来源角色卡不可修改" }
            require(actor.sourceAgentId == null || actor.sourceAgentId == previous.sourceAgentId) { "席位来源智能体不可修改" }
            require(actor.name.isNotBlank())
            previous.copy(
                displayName = actor.name, avatarPath = actor.avatarPath,
                characterSnapshotJson = storySnapshotJson.encodeToString(actor.snapshot()),
                secretNotes = actor.secretNotes, promptOverride = actor.prompt,
                modelId = actor.modelId, samplingJson = actor.samplingJson, speechModelId = actor.speechModelId, voiceId = actor.voiceId,
            )
        }

    suspend fun setParticipantPresence(sessionId: String, id: String, present: Boolean): SessionParticipantEntity =
        changeParticipant(sessionId, id) { it.copy(presence = if (present) "PRESENT" else "ABSENT") }

    /** 保留离开的席位行用于历史归因和 ACL，移除后的席位不能重新入场。 */
    suspend fun removeParticipant(sessionId: String, id: String): SessionParticipantEntity =
        changeParticipant(sessionId, id) {
            it.copy(presence = "ABSENT", characterSnapshotJson = storySnapshotJson.encodeToString(it.snapshot().copy(retired = true)))
        }

    private suspend fun changeParticipant(
        sessionId: String, id: String, change: (SessionParticipantEntity) -> SessionParticipantEntity,
    ): SessionParticipantEntity = db.withTransaction {
        val room = requireRoom(sessionId)
        val cast = getCast(sessionId)
        val old = cast.first { it.id == id }
        val next = change(old)
        if (next == old) return@withTransaction old
        val now = clock()
        val updated = next.copy(updatedAt = now)
        val remaining = cast.map { if (it.id == id) updated else it }.filterNot { it.snapshot().retired }
        validateCast(remaining, room.scheduling(), room.maxAutoReplies)
        rooms.saveParticipant(updated)
        rooms.updateRoom(room.withPolicyChange(now))
        updated
    }

    suspend fun updateSettings(
        sessionId: String,
        scheduling: StoryScheduling? = null,
        maxAutoReplies: Int? = null,
        allowBackstageActions: Boolean? = null,
        allowSelfStateWrite: Boolean? = null,
    ): StoryRoomEntity = changeRoom(sessionId) { room ->
        val next = room.copy(
            schedulingMode = scheduling?.name ?: room.schedulingMode,
            maxAutoReplies = maxAutoReplies ?: room.maxAutoReplies,
            allowBackstageActions = allowBackstageActions ?: room.allowBackstageActions,
            allowSelfStateWrite = allowSelfStateWrite ?: room.allowSelfStateWrite,
        )
        validateCast(getCast(sessionId), next.scheduling(), next.maxAutoReplies)
        next
    }

    suspend fun setPerspective(sessionId: String, perspective: StoryPerspective): StoryRoomEntity = changeRoom(sessionId) {
        require(perspective != StoryPerspective.DIRECTOR || it.allowsDirector()) { "导演视角处于锁定状态" }
        it.copy(perspectiveMode = perspective.name)
    }

    suspend fun setSpoilerLock(sessionId: String, locked: Boolean): StoryRoomEntity = changeRoom(sessionId) {
        require(locked || it.allowsDirector()) { "请先显式解锁房间" }
        it.copy(
            spoilerLocked = locked,
            perspectiveMode = if (locked && !it.spoilerLocked) StoryPerspective.PLAYER.name else it.perspectiveMode,
            unlockedAt = if (locked && !it.spoilerLocked) null else it.unlockedAt,
        )
    }

    suspend fun unlockSpoilers(sessionId: String): StoryRoomEntity = changeRoom(sessionId) {
        it.copy(unlockedAt = it.unlockedAt ?: clock())
    }

    suspend fun concludeAndUnlock(sessionId: String): StoryRoomEntity = changeRoom(sessionId) {
        val now = clock()
        it.copy(concludedAt = it.concludedAt ?: now, unlockedAt = it.unlockedAt ?: now)
    }

    private suspend fun changeRoom(
        sessionId: String, change: suspend (StoryRoomEntity) -> StoryRoomEntity,
    ): StoryRoomEntity = db.withTransaction {
        val room = requireRoom(sessionId)
        val next = change(room)
        if (next == room) room else next.withPolicyChange(clock()).also { rooms.updateRoom(it) }
    }

    suspend fun deleteRoom(sessionId: String): Int = db.withTransaction {
        val room = rooms.getRoom(sessionId) ?: return@withTransaction 0
        rooms.updateRoom(room.copy(activeHeadMessageId = null, headRevision = room.headRevision + 1, updatedAt = clock()))
        rooms.deleteRoom(sessionId)
    }

    private suspend fun requireRoom(id: String) = requireNotNull(rooms.getRoom(id)) { "剧场房间不存在" }

    private suspend fun participant(
        sessionId: String, id: String, order: Int, actor: StoryParticipantDraft, now: Long,
    ): SessionParticipantEntity {
        require(actor.name.isNotBlank())
        val cardId = actor.characterCardId?.takeIf { catalog.getCharacter(it) != null }
        val agentId = actor.sourceAgentId?.takeIf { db.agentDao().getById(it) != null }
        return SessionParticipantEntity(
            id, sessionId, actor.kind.name, cardId, agentId, actor.name, actor.avatarPath,
            storySnapshotJson.encodeToString(actor.snapshot()), secretNotes = actor.secretNotes,
            modelId = actor.modelId, samplingJson = actor.samplingJson,
            speechModelId = actor.speechModelId, voiceId = actor.voiceId, sortIndex = order, createdAt = now, updatedAt = now,
        )
    }

    private fun validateCast(cast: List<SessionParticipantEntity>, scheduling: StoryScheduling, maxAutoReplies: Int) {
        require(cast.size in 1..12) { "剧场须有 1 至 12 名演员" }
        require(maxAutoReplies in 1..8) { "自动接力上限须为 1 至 8" }
        val gmCount = cast.count { it.kind == "GM" && it.presence == "PRESENT" }
        require(gmCount <= 1) { "剧场最多有一名在场 GM" }
        require(scheduling != StoryScheduling.GM_LED || gmCount == 1) { "GM 控场模式需要在场 GM" }
    }

    private fun StoryRoomEntity.scheduling() = StoryScheduling.valueOf(schedulingMode)
}
