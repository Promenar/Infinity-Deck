package com.promenar.infinity.data.story.catalog

import androidx.room.withTransaction
import com.promenar.infinity.data.local.db.InfinityDatabase
import com.promenar.infinity.data.local.db.THEATER_SENTINEL_AGENT_ID
import com.promenar.infinity.data.local.db.THEATER_SESSION_MODE
import com.promenar.infinity.data.local.db.entity.MessageEntity
import com.promenar.infinity.data.local.db.entity.SessionEntity
import com.promenar.infinity.data.state.StateBoard
import com.promenar.infinity.data.state.StateBoardEngine
import com.promenar.infinity.data.state.StateField
import com.promenar.infinity.data.story.access.allowsDirector
import com.promenar.infinity.data.story.external.StoryExternalKnowledgeService
import com.promenar.infinity.data.story.orchestration.presenceSnapshot
import com.promenar.infinity.data.story.orchestration.recordMessageOperation
import com.promenar.infinity.data.story.orchestration.operationFailure
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import com.promenar.infinity.data.story.state.*
import com.promenar.infinity.data.story.storage.*

class StoryRoomManager(
    private val db: InfinityDatabase,
    private val catalog: StoryCatalogRepository,
    private val clock: () -> Long = System::currentTimeMillis,
    private val onRoomDeleted: suspend (String) -> Unit = {},
    private val onRoomDeletionFinished: (String) -> Unit = {},
    private val externalKnowledgeService: StoryExternalKnowledgeService = StoryExternalKnowledgeService(db),
) {
    private val rooms = db.storyRoomDao()
    private val artifacts = db.storyArtifactDao()
    private val deletion = Mutex()

    suspend fun createRoom(draft: StoryRoomDraft): StoryRoomEntity = catalog.changePortraitReferences {
        require(draft.title.isNotBlank())
        if (draft.lorebookIds.distinct().size != draft.lorebookIds.size) {
            throw StoryRoomValidationException("/lorebook_ids", "房间世界书不能重复绑定")
        }
        val requestedConfig = (draft.roomConfig ?: StoryRoomConfig()).normalized()
        val roomConfig = requestedConfig.copy(externalKnowledge = externalKnowledgeService.validate(requestedConfig.externalKnowledge))
        val id = storyId()
        val now = clock()
        val inline = draft.inlinePlayerPersona
        catalog.validateAvatarPath(inline?.avatarPath)
        val player = when {
            inline == null -> resolvePersona(draft.playerPersonaId)
            inline.saveToLibrary -> catalog.savePersona(PlayerPersonaEntity(
                storyId(), inline.name, inline.avatarPath, inline.description, inline.secretNotes,
                createdAt = now, updatedAt = now,
            ))
            else -> null
        }
        val participants = draft.participants.mapIndexed { index, actor ->
            participant(id, storyId(), index, actor, now, "/participants/$index").withHostModel(roomConfig.hostModelId)
        }
        validateCast(participants, draft.scheduling, draft.maxAutoReplies)
        val hostModel = roomConfig.hostModelId ?: participants.singleOrNull { it.kind == "GM" }?.modelId
        val playerSnapshot = (inline?.let { StoryPlayerSnapshot(it.name, it.description, it.secretNotes) }
            ?: player.toSnapshot()).copy(
            roomConfig = roomConfig.copy(hostModelId = hostModel),
            scenario = draft.scenario ?: StoryRoomScenario(),
        )
        val room = StoryRoomEntity(
            id, player?.id, inline?.avatarPath ?: player?.avatarPath,
            storySnapshotJson.encodeToString(playerSnapshot),
            draft.perspective.name, spoilerLocked = draft.spoilerLocked,
            schedulingMode = draft.scheduling.name, maxAutoReplies = draft.maxAutoReplies,
            allowBackstageActions = draft.allowBackstageActions, allowSelfStateWrite = draft.allowSelfStateWrite,
            createdAt = now, updatedAt = now,
        )
        if (room.perspectiveMode == "DIRECTOR" && !room.allowsDirector()) {
            throw StoryRoomValidationException("/perspective", "硬核锁定房间须从玩家视角开始", JsonPrimitive("PLAYER"))
        }
        val opening = draft.opening?.takeIf(String::isNotBlank)
        rooms.createRoom(SessionEntity(
            id, THEATER_SENTINEL_AGENT_ID, draft.title, lastMessage = opening,
            modelId = draft.modelId?.takeIf(String::isNotBlank),
            createdAt = now, updatedAt = now, sessionMode = THEATER_SESSION_MODE,
        ), room)
        participants.forEach { rooms.saveParticipant(it) }
        draft.lorebookIds.forEachIndexed { index, bookId -> catalog.createBinding(id, bookId, index) }

        // WP1 的状态快照必须锚定消息。空旁白只作为无开场白房间的初始锚点。
        val anchor = MessageEntity(
            storyId(), id, "user", opening.orEmpty(), status = "completed", createdAt = now, storyAuthorKind = "NARRATOR",
        )
        rooms.insertMessage(anchor)
        if (opening != null) {
            artifacts.insertTurnCommit(StoryTurnCommitEntity(anchor.id, id, createdAt = now))
            artifacts.insertArtifact(anchor.presenceSnapshot(participants.filter { it.presence == "PRESENT" }))
        }
        val initial = buildInitialState(draft.initialState, participants, now)
        artifacts.insertStateVersion(StoryStateBoardVersionEntity(
            storyId(), id, anchor.id, "INITIAL", storySnapshotJson.encodeToString(initial), now,
        ))
        room.copy(activeHeadMessageId = anchor.id, headRevision = 1).also { rooms.updateRoom(it) }
    }.also { if (draft.lorebookIds.isNotEmpty()) catalog.loreIndex?.ensureIndexed(it.sessionId) }

    suspend fun getCast(sessionId: String): List<SessionParticipantEntity> =
        rooms.getParticipants(sessionId).filterNot { it.snapshot().retired }

    suspend fun addParticipant(sessionId: String, actor: StoryParticipantDraft): SessionParticipantEntity = db.withTransaction {
        val room = requireRoom(sessionId)
        val snapshot = room.playerSnapshot()
        val config = snapshot.roomConfig
        val all = rooms.getParticipants(sessionId)
        val order = (all.maxOfOrNull { it.sortIndex } ?: -1) + 1
        val newActor = participant(sessionId, storyId(), order, actor, clock(), "/participant")
            .withHostModel(config.hostModelId)
        validateCast(all.filterNot { it.snapshot().retired } + newActor, room.scheduling(), room.maxAutoReplies)
        rooms.saveParticipant(newActor)
        refreshDraftOpeningPresence(room)
        val updated = if (newActor.kind == "GM" && newActor.modelId != config.hostModelId) {
            room.withConfig(snapshot, config.copy(hostModelId = newActor.modelId))
        } else room
        savePolicyChange(updated, clock())
        newActor
    }

    suspend fun editParticipant(sessionId: String, id: String, actor: StoryParticipantDraft): SessionParticipantEntity =
        changeParticipant(sessionId, id, syncHostModel = true) { _, previous ->
            require(actor.kind.name == previous.kind) { "席位类型不可修改" }
            if (actor.kind == StoryActorKind.GM) {
                actor.validateHost("/participant")
                // 清理呈现通过投影完成，保留历史存储行及其资源引用。
                return@changeParticipant previous.copy(
                    modelId = actor.modelId?.trim()?.takeIf(String::isNotEmpty), samplingJson = actor.samplingJson,
                    speechModelId = actor.speechModelId, voiceId = actor.voiceId, presence = "PRESENT",
                )
            }
            require(actor.characterCardId == null || actor.characterCardId == previous.characterCardId) { "席位来源角色卡不可修改" }
            require(actor.sourceAgentId == null || actor.sourceAgentId == previous.sourceAgentId) { "席位来源智能体不可修改" }
            require(actor.name.isNotBlank())
            val oldSnapshot = previous.snapshot()
            if (actor.avatarPath != previous.avatarPath) catalog.releaseAvatar(previous.avatarPath)
            previous.copy(
                displayName = actor.name, avatarPath = actor.avatarPath,
                characterSnapshotJson = storySnapshotJson.encodeToString(actor.snapshot().copy(
                    absenceNote = oldSnapshot.absenceNote, absenceUpdatedBy = oldSnapshot.absenceUpdatedBy,
                    presenceRevision = oldSnapshot.presenceRevision, presenceBaseline = oldSnapshot.presenceBaseline,
                    presenceNoteArtifactId = oldSnapshot.presenceNoteArtifactId,
                    portraitManifest = oldSnapshot.portraitManifest,
                    roomPortraitOverride = oldSnapshot.roomPortraitOverride,
                    roomPortraitOverrideLabel = oldSnapshot.roomPortraitOverrideLabel,
                )),
                secretNotes = actor.secretNotes, promptOverride = actor.prompt,
                modelId = actor.modelId, samplingJson = actor.samplingJson, speechModelId = actor.speechModelId, voiceId = actor.voiceId,
            )
        }

    suspend fun updateParticipant(
        sessionId: String,
        participantId: String,
        patch: StoryParticipantPatch,
        writeBackToLibrary: Boolean = false,
    ): SessionParticipantEntity = updateParticipantInRoom(sessionId, participantId, patch, writeBackToLibrary)

    suspend fun updateParticipantInRoom(
        sessionId: String,
        participantId: String,
        patch: StoryParticipantPatch,
        writeBackToLibrary: Boolean = false,
    ): SessionParticipantEntity = catalog.changePortraitReferences { removed ->
        val displayName = patch.displayName?.trim()
        var writeBackPortrait: StoryPortraitAsset? = null
        val updated = changeParticipant(sessionId, participantId, syncHostModel = patch.updateModelId) { room, previous ->
            if (previous.kind == "GM") {
                patch.validateHost(writeBackToLibrary)
                // 技术更新兼容旧房间，保留历史列，读取时统一投影主持人。
                return@changeParticipant previous.copy(
                    modelId = if (patch.updateModelId) patch.modelId?.trim()?.takeIf(String::isNotEmpty) else previous.modelId,
                    samplingJson = if (patch.updateSamplingJson) patch.samplingJson else previous.samplingJson,
                    speechModelId = if (patch.updateSpeechModelId) patch.speechModelId?.takeIf(String::isNotBlank) else previous.speechModelId,
                    voiceId = if (patch.updateVoiceId) patch.voiceId?.takeIf(String::isNotBlank) else previous.voiceId,
                    presence = "PRESENT",
                )
            }
            require(displayName == null || displayName.isNotEmpty()) { "席位名称不能为空" }
            val nextAvatar = if (patch.updateAvatarPath) patch.avatarPath?.takeIf(String::isNotBlank) else previous.avatarPath
            if (nextAvatar != previous.avatarPath) {
                catalog.validateAvatarPath(nextAvatar)
                catalog.releaseAvatar(previous.avatarPath)
            }
            val old = previous.snapshot()
            val editedProfile = old.copy(
                description = patch.description ?: old.description,
                personality = patch.personality ?: old.personality,
                scenario = patch.scenario ?: old.scenario,
                messageExamples = patch.messageExamples ?: old.messageExamples,
                postHistoryInstructions = patch.postHistoryInstructions ?: old.postHistoryInstructions,
                systemPrompt = patch.systemPrompt ?: old.systemPrompt,
            )
            val edited = if (!patch.updateRoomPortraitOverride) editedProfile else {
                val asset = patch.roomPortraitOverride
                writeBackPortrait = asset?.takeIf { writeBackToLibrary && previous.characterCardId != null }
                val next = if (writeBackPortrait != null) {
                    editedProfile.copy(
                        portraitManifest = previous.effectivePortraitManifest().copy(default = asset),
                        roomPortraitOverride = null, roomPortraitOverrideLabel = null,
                    )
                } else {
                    editedProfile.copy(roomPortraitOverride = asset,
                        roomPortraitOverrideLabel = patch.roomPortraitOverrideLabel.takeIf { asset != null })
                }
                val oldPaths = previous.portraitPaths()
                val newPaths = next.portraitManifest?.allPaths().orEmpty() + next.roomPortraitOverride?.paths().orEmpty()
                catalog.validatePortraitPaths(newPaths - oldPaths)
                removed += oldPaths - newPaths
                next
            }
            val presence = when (patch.present) {
                true -> "PRESENT"
                false -> {
                    require(patch.absenceUpdatedBy in setOf("USER", "GM")) { "暂离操作者无效" }
                    "ABSENT"
                }
                null -> previous.presence
            }
            val changesAbsence = patch.present != null || (presence == "ABSENT" && patch.absenceNote != null)
            val snapshot = if (changesAbsence) {
                val note = if (presence == "PRESENT") "" else (patch.absenceNote ?: old.absenceNote).trim().take(160)
                val updatedBy = when (patch.present) {
                    true -> null
                    false -> patch.absenceUpdatedBy
                    null -> old.absenceUpdatedBy
                }
                val inheritedNote = old.presenceNoteArtifactId.takeIf {
                    previous.presence == "ABSENT" && presence == "ABSENT" &&
                        note == old.absenceNote.trim().take(160)
                }
                edited.copy(
                    absenceNote = note,
                    absenceUpdatedBy = updatedBy,
                    // 手动设置的在场状态对全房生效，沿用或原样提交的 GM 备注仍关联原分支。
                    presenceRevision = Math.addExact(room.policyRevision, 1),
                    presenceBaseline = inheritedNote?.let {
                        StoryPresenceBaseline(false, old.presenceBaseline?.note.orEmpty(), updatedBy, it)
                    },
                    presenceNoteArtifactId = inheritedNote,
                )
            } else edited
            previous.copy(
                displayName = displayName ?: previous.displayName,
                avatarPath = nextAvatar,
                characterSnapshotJson = if (snapshot == old) previous.characterSnapshotJson else storySnapshotJson.encodeToString(snapshot),
                secretNotes = patch.secretNotes ?: previous.secretNotes,
                promptOverride = patch.systemPrompt ?: previous.promptOverride,
                modelId = if (patch.updateModelId) patch.modelId?.takeIf(String::isNotBlank) else previous.modelId,
                samplingJson = if (patch.updateSamplingJson) patch.samplingJson else previous.samplingJson,
                speechModelId = if (patch.updateSpeechModelId) patch.speechModelId?.takeIf(String::isNotBlank) else previous.speechModelId,
                voiceId = if (patch.updateVoiceId) patch.voiceId?.takeIf(String::isNotBlank) else previous.voiceId,
                presence = presence,
            )
        }
        if (writeBackToLibrary) {
            updated.characterCardId?.let { catalog.getCharacter(it) }?.let { card ->
                val next = card.copy(
                    name = displayName ?: card.name,
                    avatarPath = updated.avatarPath,
                    description = patch.description ?: card.description,
                    personality = patch.personality ?: card.personality,
                    scenario = patch.scenario ?: card.scenario,
                    messageExamples = patch.messageExamples ?: card.messageExamples,
                    postHistoryInstructions = patch.postHistoryInstructions ?: card.postHistoryInstructions,
                    systemPrompt = patch.systemPrompt ?: card.systemPrompt,
                    secretNotes = patch.secretNotes ?: card.secretNotes,
                    modelId = if (patch.updateModelId) updated.modelId else card.modelId,
                    samplingJson = if (patch.updateSamplingJson) updated.samplingJson else card.samplingJson,
                    speechModelId = if (patch.updateSpeechModelId) updated.speechModelId else card.speechModelId,
                    voiceId = if (patch.updateVoiceId) updated.voiceId else card.voiceId,
                )
                val portrait = writeBackPortrait
                val nextCard = if (portrait == null) next else {
                    val manifest = card.readPortraitManifest()
                    val replacement = manifest.copy(default = portrait)
                    catalog.validatePortraitPaths(replacement.allPaths() - manifest.allPaths())
                    removed += manifest.allPaths() - replacement.allPaths()
                    next.withPortraitManifest(replacement)
                }
                if (nextCard != card) catalog.saveCharacterWithAvatar(nextCard, card.avatarPath, updated.id)
            }
        }
        updated
    }

    suspend fun setParticipantPresence(
        sessionId: String,
        id: String,
        present: Boolean,
        note: String = "",
        updatedBy: String = "USER",
    ): SessionParticipantEntity = updateParticipantInRoom(
        sessionId, id, StoryParticipantPatch(present = present, absenceNote = note, absenceUpdatedBy = updatedBy),
    )

    internal suspend fun setDraftParticipantPresence(
        sessionId: String, id: String, present: Boolean, note: String,
    ): SessionParticipantEntity = catalog.changePortraitReferences {
        val room = requireRoom(sessionId)
        requireDraftRoom(room)
        val seat = getCast(sessionId).firstOrNull { it.id == id }
            ?: throw StoryRoomValidationException("/participant_id", "席位不存在或已移除")
        validateDraftPresence(seat.kind == "GM", present, note, "/present", "/note", allowNoteWhenPresent = true)
        setParticipantPresence(sessionId, id, present, note)
    }

    internal suspend fun requireDraftRoom(room: StoryRoomEntity) {
        if (room.spoilerLocked || room.concludedAt != null || hasStartedStoryTurns(rooms.getMessages(room.sessionId))) {
            throw StoryRoomValidationException("/room_id", "房间已开演、结束或启用防剧透锁，请使用 theater_admin 中适用的审批操作",
                phaseConflict = true)
        }
    }

    /** 保留已移除席位的行，用于历史归因与访问控制。 */
    suspend fun removeParticipant(sessionId: String, id: String): SessionParticipantEntity =
        changeParticipant(sessionId, id) { _, previous ->
            require(!hasStartedStoryTurns(rooms.getMessages(sessionId))) {
                "剧情已展开，不能移除已有演员；可将角色设为暂离"
            }
            previous.copy(presence = "ABSENT",
                characterSnapshotJson = storySnapshotJson.encodeToString(previous.snapshot().copy(retired = true)))
        }

    private suspend fun changeParticipant(
        sessionId: String,
        id: String,
        syncHostModel: Boolean = false,
        change: suspend (StoryRoomEntity, SessionParticipantEntity) -> SessionParticipantEntity,
    ): SessionParticipantEntity = catalog.changePortraitReferences {
        val room = requireRoom(sessionId)
        val cast = getCast(sessionId)
        val old = cast.find { it.id == id }
            ?: throw StoryRoomValidationException("/participant_id", "席位不存在或已移除")
        val next = change(room, old)
        val remaining = cast.map { if (it.id == id) next else it }.filterNot { it.snapshot().retired }
        validateCast(remaining, room.scheduling(), room.maxAutoReplies)
        val updatedRoom = if (old.kind == "GM" && syncHostModel) {
            val snapshot = room.playerSnapshot()
            if (snapshot.roomConfig.hostModelId == next.modelId) room
            else room.withConfig(snapshot, snapshot.roomConfig.copy(hostModelId = next.modelId))
        } else room
        if (next == old && updatedRoom == room) return@changePortraitReferences old
        val now = clock()
        val updated = if (next == old) old else next.copy(updatedAt = now).also { rooms.saveParticipant(it) }
        if (old.presence != updated.presence || old.snapshot().retired != updated.snapshot().retired) {
            refreshDraftOpeningPresence(room)
        }
        savePolicyChange(updatedRoom, now)
        updated
    }

    internal suspend fun updateDraftOpening(sessionId: String, opening: String): StoryRoomEntity = db.withTransaction {
        val room = requireRoom(sessionId)
        val anchor = rooms.getMessages(sessionId).filterNot { it.isManualStateAnchor() }.singleOrNull()
        require(anchor?.storyAuthorKind == "NARRATOR" && anchor.parentMessageId == null) {
            "开场白只能在草稿房间修改"
        }
        val text = opening.takeIf(String::isNotBlank).orEmpty()
        val now = clock()
        val updated = anchor.copy(content = text)
        if (text != anchor.content) check(db.messageDao().update(updated) == 1)
        if (text.isBlank()) {
            artifacts.deleteTurnCommit(sessionId, anchor.id)
        } else if (artifacts.getTurnCommit(sessionId, anchor.id) == null) {
            artifacts.insertTurnCommit(StoryTurnCommitEntity(anchor.id, sessionId, createdAt = now))
        }
        refreshOpeningPresence(updated)
        if (text == anchor.content) return@withTransaction room
        check(rooms.updateSessionSummary(sessionId, text.takeIf(String::isNotBlank), now) == 1)
        savePolicyChange(room.copy(headRevision = Math.addExact(room.headRevision, 1)), now)
    }

    private suspend fun refreshDraftOpeningPresence(room: StoryRoomEntity) {
        val anchor = rooms.getMessages(room.sessionId).filterNot { it.isManualStateAnchor() }.singleOrNull() ?: return
        if (anchor.parentMessageId == null &&
            anchor.storyAuthorKind == "NARRATOR" && anchor.content.isNotBlank()) refreshOpeningPresence(anchor)
    }

    private suspend fun refreshOpeningPresence(anchor: MessageEntity) {
        val sessionId = anchor.sessionId
        artifacts.getWindowArtifacts(sessionId, "PRESENCE_SNAPSHOT", listOf(anchor.id))
            .forEach { artifacts.deleteArtifact(sessionId, it.id) }
        if (anchor.content.isNotBlank()) {
            artifacts.insertArtifact(anchor.presenceSnapshot(getCast(sessionId).filter { it.presence == "PRESENT" }))
        }
    }

    internal suspend fun updateDraftInitialState(sessionId: String, draft: StoryInitialStateDraft): StoryRoomEntity =
        db.withTransaction {
            val room = requireRoom(sessionId)
            requireDraftRoom(room)
            val messages = rooms.getMessages(sessionId)
            if (messages.any { it.isManualStateAnchor() }) {
                throw StoryRoomValidationException("/initial_state", "已有手动状态，不能覆盖初始状态", phaseConflict = true)
            }
            val anchor = messages.singleOrNull()
            if (anchor?.storyAuthorKind != "NARRATOR" || anchor.parentMessageId != null ||
                anchor.visibleToJson != null || anchor.id != room.activeHeadMessageId) {
                throw StoryRoomValidationException("/initial_state", "初始状态只能在草稿房间修改", phaseConflict = true)
            }
            val previous = artifacts.getStateVersion(sessionId, anchor.id)
            if (previous != null && previous.source != "INITIAL") {
                throw StoryRoomValidationException("/initial_state", "初始锚点已有手动状态，不能覆盖", phaseConflict = true)
            }
            val now = clock()
            val snapshotJson = storySnapshotJson.encodeToString(buildInitialState(draft, getCast(sessionId), now))
            if (previous?.snapshotJson == snapshotJson) return@withTransaction room
            if (previous == null) {
                artifacts.insertStateVersion(StoryStateBoardVersionEntity(
                    storyId(), sessionId, anchor.id, "INITIAL", snapshotJson, now,
                ))
            } else {
                check(artifacts.updateStateVersion(previous.copy(snapshotJson = snapshotJson)) == 1)
            }
            savePolicyChange(room, now)
        }

    private fun buildInitialState(
        draft: StoryInitialStateDraft?,
        participants: List<SessionParticipantEntity>,
        now: Long,
    ): StoryStateBoardEnvelope {
        val sharedTitle = draft?.sharedTitle ?: "公共状态"
        require(sharedTitle.isNotBlank() && sharedTitle.length <= StateBoardEngine.MAX_TITLE) { "公共状态板标题无效" }
        fun define(title: String, fields: List<StateField>) =
            if (fields.isEmpty()) StateBoard(title, fields) else StateBoardEngine.define(null, title, fields, now)

        val cardsByActor = mutableMapOf<String, StoryInitialStateCardDraft>()
        for ((cardIndex, card) in draft?.cards.orEmpty().withIndex()) {
            val name = card.actorName
            val index = card.participantIndex
            val path = "/initial_state/cards/$cardIndex/" + if (name != null) "actor_name" else "participant_index"
            val example = if (name != null) JsonPrimitive("演员名称") else JsonPrimitive(0)
            if ((name == null) == (index == null)) {
                throw StoryRoomValidationException(path, "角色状态卡须指定一个演员名称或席位索引", example)
            }
            val actor = if (index != null) participants.getOrNull(index)
            else participants.singleOrNull { it.displayName == name }
            if (actor == null) throw StoryRoomValidationException(path, "角色状态卡须匹配唯一席位", example)
            if (actor.kind == "GM") throw StoryRoomValidationException(path, "戏外主持人没有初始状态卡", example)
            if (cardsByActor.put(actor.id, card) != null) {
                throw StoryRoomValidationException(path, "同一席位只能定义一张初始状态卡", example)
            }
            if (card.fields.isNotEmpty() && actor.displayName.length > StateBoardEngine.MAX_TITLE) {
                throw StoryRoomValidationException(path, "定义角色状态卡时，席位名称最多 80 字", example)
            }
        }

        fun initialPartition(
            target: StoryStateTarget, title: String, fields: List<StateField>,
            visibilityByKey: Map<String, StoryStateFieldVisibility>,
        ): StoryBoardPartition {
            require(title.isNotBlank() && title.length <= StateBoardEngine.MAX_TITLE) { "状态板标题须为 1～80 字" }
            val fieldAcl = fields.associate { field ->
                val visibility = visibilityByKey[field.key] ?: target.defaultFieldVisibility()
                field.key to requireNotNull(target.fieldAcl(visibility)) { "目标状态板不支持该字段可见域" }
            }
            val secrets = fieldAcl.filterValues { it != PublicStoryField }
            return StoryBoardPartition(define(title, fields), secrets, secrets.mapValues { "secret-${storyId()}" })
        }

        val player = initialPartition(StoryStateTarget.Card(STORY_PLAYER_CARD_ID), draft?.playerTitle ?: "主角状态",
            draft?.playerFields.orEmpty(), draft?.playerFieldVisibility.orEmpty())
        return StoryStateBoardEnvelope(
            shared = StoryBoardPartition(define(sharedTitle, draft?.sharedFields.orEmpty())),
            cards = listOf(storyPlayerStateCard(player.board).withPartition(player)) +
                participants.filter { it.kind == "CHARACTER" }.map { seat ->
                    val card = cardsByActor[seat.id]
                    val title = if (card == null) seat.displayName.take(StateBoardEngine.MAX_TITLE) else seat.displayName
                    val partition = initialPartition(StoryStateTarget.Card(seat.id), title,
                        card?.fields.orEmpty(), card?.fieldVisibility.orEmpty())
                    StoryActorStateCard(seat.id, seat.id, board = partition.board).withPartition(partition)
                },
        )
    }

    suspend fun renameRoom(sessionId: String, title: String) {
        val nested = db.inTransaction()
        try {
            val revision = db.withTransaction {
                val room = requireRoom(sessionId)
                val trimmed = title.trim()
                if (trimmed.codePointCount(0, trimmed.length) !in 1..120) {
                    throw StoryRoomValidationException("/title", "房间名称须为 1～120 字", JsonPrimitive("剧场房间"))
                }
                checkNotNull(rooms.getSession(sessionId)) { "剧场房间不存在" }
                db.sessionDao().updateTitle(sessionId, trimmed, clock())
                room.headRevision
            }
            if (!nested) recordMessageOperation(sessionId, "RENAME_ROOM", "COMPLETED", revision)
        } catch (failure: Exception) {
            if (!nested) recordMessageOperation(sessionId, "RENAME_ROOM", operationFailure(failure), null)
            throw failure
        }
    }

    suspend fun updateRoomModel(sessionId: String, modelId: String?): StoryRoomEntity = db.withTransaction {
        val room = requireRoom(sessionId)
        val now = clock()
        check(rooms.updateSessionModel(sessionId, modelId?.takeIf(String::isNotBlank), now) == 1)
        savePolicyChange(room, now)
    }

    suspend fun switchRoomPlayerPersona(sessionId: String, personaId: String?): StoryRoomEntity = catalog.changePortraitReferences {
        val room = requireRoom(sessionId)
        val persona = resolvePersona(personaId)
        val old = room.playerSnapshot()
        val profile = persona.toSnapshot()
        if (room.playerAvatarPath != persona?.avatarPath) catalog.releaseAvatar(room.playerAvatarPath)
        savePolicyChange(room.copy(
            sourcePlayerPersonaId = persona?.id,
            playerAvatarPath = persona?.avatarPath,
            playerSnapshotJson = storySnapshotJson.encodeToString(
                old.copy(name = profile.name, description = profile.description, secretNotes = profile.secretNotes),
            ),
        ), clock())
    }

    suspend fun updateRoomPlayerPersona(
        sessionId: String,
        name: String,
        description: String,
        secretNotes: String? = null,
        writeBackToLibrary: Boolean = false,
    ): StoryRoomEntity = catalog.changePortraitReferences {
        require(name.isNotBlank()) { "玩家人设名称不能为空" }
        val room = requireRoom(sessionId)
        val old = room.playerSnapshot()
        val snapshot = old.copy(name = name, description = description, secretNotes = secretNotes ?: old.secretNotes)
        if (writeBackToLibrary) {
            room.sourcePlayerPersonaId?.let { catalog.getPersona(it) }?.let { persona ->
                catalog.savePersona(persona.copy(
                    name = name, description = description, secretNotes = secretNotes ?: persona.secretNotes,
                ))
            }
        }
        savePolicyChange(room.copy(playerSnapshotJson = storySnapshotJson.encodeToString(snapshot)), clock())
    }

    private suspend fun resolvePersona(personaId: String?) = if (personaId == null) catalog.getDefaultPersona()
    else requireNotNull(catalog.getPersona(personaId)) { "玩家人设不存在" }

    private fun PlayerPersonaEntity?.toSnapshot() = StoryPlayerSnapshot(
        this?.name ?: "玩家", this?.description.orEmpty(), this?.secretNotes.orEmpty(),
    )

    private suspend fun savePolicyChange(room: StoryRoomEntity, now: Long): StoryRoomEntity =
        room.withPolicyChange(now).also { check(rooms.updateRoom(it) == 1) }

    private fun StoryRoomEntity.withConfig(snapshot: StoryPlayerSnapshot, config: StoryRoomConfig): StoryRoomEntity =
        copy(playerSnapshotJson = storySnapshotJson.encodeToString(snapshot.copy(roomConfig = config)))

    private fun SessionParticipantEntity.withHostModel(modelId: String?): SessionParticipantEntity =
        if (kind == "GM" && modelId != null) copy(modelId = modelId) else this

    suspend fun updateExternalKnowledge(
        sessionId: String, config: StoryExternalKnowledgeConfig, isDirectorView: Boolean,
    ): StoryRoomEntity = updateRoomConfig(sessionId, externalKnowledge = config, isDirectorView = isDirectorView)

    suspend fun updateRoomConfig(
        sessionId: String,
        budgetPreset: StoryContextBudgetPreset? = null,
        ragEnabled: Boolean? = null,
        graphEnabled: Boolean? = null,
        quickChoicesEnabled: Boolean? = null,
        presenceIsolationEnabled: Boolean? = null,
        externalKnowledge: StoryExternalKnowledgeConfig? = null,
        isDirectorView: Boolean = false,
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
    ): StoryRoomEntity {
        val nested = db.inTransaction()
        val (room, ragChanged, changed) = try {
            db.withTransaction {
                val room = requireRoom(sessionId)
                val snapshot = room.playerSnapshot()
                val old = snapshot.roomConfig
                val external = if (externalKnowledge == null || externalKnowledge == old.externalKnowledge) old.externalKnowledge else {
                    require(room.canChangeExternalKnowledge(isDirectorView)) {
                        "防剧透锁定时玩家不能修改外部资料挂载"
                    }
                    externalKnowledgeService.validate(externalKnowledge, old.externalKnowledge)
                }
                val config = old.copy(
                    contextBudgetPreset = budgetPreset ?: old.contextBudgetPreset,
                    ragEnabled = ragEnabled ?: old.ragEnabled,
                    graphEnabled = graphEnabled ?: old.graphEnabled,
                    quickChoicesEnabled = quickChoicesEnabled ?: old.quickChoicesEnabled,
                    presenceIsolationEnabled = presenceIsolationEnabled ?: old.presenceIsolationEnabled,
                    externalKnowledge = external,
                    ragTopK = ragTopK ?: old.ragTopK,
                    autoCompactionThreshold = autoCompactionThreshold ?: old.autoCompactionThreshold,
                    keepRecentMessages = keepRecentMessages ?: old.keepRecentMessages,
                    characterWordTarget = characterWordTarget ?: old.characterWordTarget,
                    narratorWordTarget = narratorWordTarget ?: old.narratorWordTarget,
                    narratorModelId = if (clearNarratorModel) null else narratorModelId ?: old.narratorModelId,
                    hostModelId = if (clearHostModel) null else hostModelId ?: old.hostModelId,
                    intentExpanderModelId = if (clearIntentExpanderModel) null else intentExpanderModelId ?: old.intentExpanderModelId,
                    playerIntentWordTarget = playerIntentWordTarget ?: old.playerIntentWordTarget,
                    playerIntentPov = playerIntentPov ?: old.playerIntentPov,
                    defaultInputMode = defaultInputMode ?: old.defaultInputMode,
                ).normalized()
                val now = clock()
                val changedHosts = if (clearHostModel || hostModelId != null) {
                    rooms.getParticipants(sessionId).filter { it.kind == "GM" && it.modelId != config.hostModelId }
                } else emptyList()
                changedHosts.forEach { rooms.saveParticipant(it.copy(modelId = config.hostModelId, updatedAt = now)) }
                if (config == old && changedHosts.isEmpty()) Triple(room, false, false) else {
                    val updated = savePolicyChange(room.withConfig(snapshot, config), now)
                    Triple(updated, (config.ragEnabled && config.ragTopK > 0) != (old.ragEnabled && old.ragTopK > 0), true)
                }
            }
        } catch (failure: Exception) {
            if (!nested) recordMessageOperation(sessionId, "UPDATE_ROOM_CONFIG", operationFailure(failure), null)
            throw failure
        }
        if (!nested && changed) recordMessageOperation(sessionId, "UPDATE_ROOM_CONFIG", "COMPLETED", room.headRevision)
        if (ragChanged) {
            if (room.playerSnapshot().roomConfig.let { it.ragEnabled && it.ragTopK > 0 }) catalog.loreIndex?.ensureIndexed(sessionId, restart = true)
            else catalog.loreIndex?.cancelSession(sessionId)
        }
        return room
    }

    suspend fun updateRoomScenario(sessionId: String, scenario: StoryRoomScenario, isDirectorView: Boolean): StoryRoomEntity =
        changeRoom(sessionId) { room ->
            val snapshot = room.playerSnapshot()
            val old = snapshot.scenario
            val updated = if (isDirectorView || room.allowsDirector()) scenario else scenario.copy(
                hiddenTruth = old.hiddenTruth, worldTimeline = old.worldTimeline, privateObjective = old.privateObjective,
            )
            if (updated == old) room else room.copy(playerSnapshotJson = storySnapshotJson.encodeToString(snapshot.copy(scenario = updated)))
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
        require(perspective != StoryPerspective.DIRECTOR || it.allowsDirector()) { "导演模式处于锁定状态" }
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
        if (next == room) room else savePolicyChange(next, clock())
    }

    suspend fun deleteRoom(sessionId: String): Int = deletion.withLock {
        if (rooms.getRoom(sessionId) == null) return@withLock 0
        try {
            catalog.loreIndex?.beginRoomDeletion(sessionId)
            onRoomDeleted(sessionId)
            catalog.changePortraitReferences { removed ->
                val room = rooms.getRoom(sessionId) ?: return@changePortraitReferences 0
                catalog.releaseAvatar(room.playerAvatarPath)
                rooms.getParticipants(sessionId).forEach {
                    removed += it.portraitPaths()
                    catalog.releaseAvatar(it.avatarPath)
                }
                rooms.updateRoom(room.copy(activeHeadMessageId = null, headRevision = room.headRevision + 1, updatedAt = clock()))
                rooms.deleteRoom(sessionId)
            }
        } finally {
            withContext(NonCancellable) {
                try {
                    onRoomDeletionFinished(sessionId)
                } finally {
                    catalog.loreIndex?.endRoomDeletion(sessionId)
                }
            }
        }
    }

    private suspend fun requireRoom(id: String) = requireNotNull(rooms.getRoom(id)) { "剧场房间不存在" }

    private suspend fun participant(
        sessionId: String, id: String, order: Int, actor: StoryParticipantDraft, now: Long, path: String,
    ): SessionParticipantEntity {
        if (actor.kind == StoryActorKind.GM) {
            actor.validateHost(path)
            return SessionParticipantEntity(
                id, sessionId, actor.kind.name, null, null, STORY_HOST_DISPLAY_NAME, null,
                storySnapshotJson.encodeToString(StoryActorSnapshot()), presence = "PRESENT",
                modelId = actor.modelId?.trim()?.takeIf(String::isNotEmpty), samplingJson = actor.samplingJson,
                speechModelId = actor.speechModelId,
                voiceId = actor.voiceId, sortIndex = order, createdAt = now, updatedAt = now,
            )
        }
        require(actor.name.isNotBlank())
        validateDraftPresence(false, actor.present, actor.absenceNote,
            "$path/present", "$path/absence_note")
        val snapshot = actor.snapshot().copy(
            absenceNote = if (actor.present) "" else actor.absenceNote.trim(),
            absenceUpdatedBy = if (actor.present) null else "USER",
        )
        val existing = actor.characterCardId?.let { catalog.getCharacter(it) }
        val manifest = if (existing == null) {
            actor.portraitManifest.also { catalog.validatePortraitPaths(it?.allPaths().orEmpty()) }
        } else catalog.availablePortraits(existing.portraitManifest())
        val card = if (actor.saveToLibrary && actor.characterCardId == null) {
            catalog.validateAvatarPath(actor.avatarPath)
            catalog.saveCharacterRow(actor.toCharacterCard(now).let { row ->
                if (manifest == null) row else row.withPortraitManifest(manifest)
            })
        } else existing
        val agentId = actor.sourceAgentId?.takeIf { db.agentDao().getById(it) != null }
        return SessionParticipantEntity(
            id, sessionId, actor.kind.name, card?.id, agentId, actor.name, actor.avatarPath,
            storySnapshotJson.encodeToString(snapshot.copy(portraitManifest = manifest)), secretNotes = actor.secretNotes,
            presence = if (actor.present) "PRESENT" else "ABSENT",
            modelId = actor.modelId, samplingJson = actor.samplingJson,
            speechModelId = actor.speechModelId, voiceId = actor.voiceId, sortIndex = order, createdAt = now, updatedAt = now,
        )
    }

    private fun validateDraftPresence(
        gm: Boolean, present: Boolean, note: String, presentPath: String, notePath: String,
        allowNoteWhenPresent: Boolean = false,
    ) {
        if (!present && gm) {
            throw StoryRoomValidationException(presentPath, "主持人（GM）席位不可设为暂离", JsonPrimitive(true))
        }
        if (note.length > 160) {
            throw StoryRoomValidationException(notePath, "缺席备注最多 160 字", JsonPrimitive("暂离大厅"))
        }
        if (present && !allowNoteWhenPresent && note.isNotBlank()) {
            throw StoryRoomValidationException(notePath, "在场角色的缺席备注须为空", JsonPrimitive(""))
        }
    }

    private fun validateCast(cast: List<SessionParticipantEntity>, scheduling: StoryScheduling, maxAutoReplies: Int) {
        if (cast.size !in 1..12) throw StoryRoomValidationException("/participants", "剧场须有 1 至 12 名演员")
        if (cast.none { it.presence == "PRESENT" }) {
            throw StoryRoomValidationException("/participants", "剧场至少需保留 1 名在场演员")
        }
        if (maxAutoReplies !in 1..8) {
            throw StoryRoomValidationException("/max_auto_replies", "自动接力上限须为 1 至 8", JsonPrimitive(3))
        }
        val gmCount = cast.count { it.kind == "GM" && it.presence == "PRESENT" }
        if (gmCount > 1) throw StoryRoomValidationException("/participants", "剧场最多有一名在场主持人")
        if (scheduling == StoryScheduling.GM_LED && gmCount != 1) {
            throw StoryRoomValidationException("/scheduling", "主持人控场模式需要在场主持人", JsonPrimitive("MANUAL"))
        }
    }

    private fun StoryRoomEntity.scheduling() = StoryScheduling.valueOf(schedulingMode)
}

internal class StoryRoomValidationException(
    val path: String,
    val reason: String,
    val example: kotlinx.serialization.json.JsonElement? = null,
    val phaseConflict: Boolean = false,
) : IllegalArgumentException(reason)
