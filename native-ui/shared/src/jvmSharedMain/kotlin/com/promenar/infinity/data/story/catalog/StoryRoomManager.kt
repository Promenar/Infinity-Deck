package com.promenar.infinity.data.story.catalog

import com.promenar.infinity.data.files.isSystemSession
import com.promenar.infinity.data.local.db.isInPlatformDatabaseTransaction
import com.promenar.infinity.data.local.db.runInDatabaseTransaction
import com.promenar.infinity.data.local.db.InfinityDatabase
import com.promenar.infinity.data.local.db.THEATER_SENTINEL_AGENT_ID
import com.promenar.infinity.data.local.db.THEATER_SESSION_MODE
import com.promenar.infinity.data.local.db.entity.MessageEntity
import com.promenar.infinity.data.local.db.entity.SessionEntity
import com.promenar.infinity.data.session.RemoteSessionDeletionCleanup
import com.promenar.infinity.data.session.RoomSessionDeletionTransaction
import com.promenar.infinity.data.state.StateBoard
import com.promenar.infinity.data.state.StateBoardEngine
import com.promenar.infinity.data.state.StateField
import com.promenar.infinity.data.story.access.StoryAccessPolicy
import com.promenar.infinity.data.story.access.StoryReader
import com.promenar.infinity.data.story.access.allowsDirector
import com.promenar.infinity.data.story.external.StoryExternalKnowledgeService
import com.promenar.infinity.data.story.orchestration.STORY_CAST_ARCHIVE_SCOPE
import com.promenar.infinity.data.story.orchestration.StorySceneHistory
import com.promenar.infinity.data.story.orchestration.recordStorySceneChange
import com.promenar.infinity.data.story.orchestration.resolveStoryScene
import com.promenar.infinity.data.story.orchestration.castArchiveItemKey
import com.promenar.infinity.data.story.orchestration.initialRelationBaseline
import com.promenar.infinity.data.story.orchestration.presenceSnapshot
import com.promenar.infinity.data.story.orchestration.recordMessageOperation
import com.promenar.infinity.data.story.orchestration.operationFailure
import kotlinx.serialization.json.*
import com.promenar.infinity.data.story.access.StoryPresenceWitnesses
import com.promenar.infinity.data.story.graph.StoryGraphService
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import com.promenar.infinity.data.story.state.*
import com.promenar.infinity.data.story.relation.*
import com.promenar.infinity.data.story.retrieval.StoryArtifactKind
import com.promenar.infinity.data.story.storage.*
import com.promenar.infinity.utils.InfinityLogger

class StoryRoomManager(
    private val db: InfinityDatabase,
    private val catalog: StoryCatalogRepository,
    private val clock: () -> Long = System::currentTimeMillis,
    private val onRoomDeleted: suspend (String) -> Unit = {},
    private val onRoomDeletionFinished: (String) -> Unit = {},
    private val externalKnowledgeService: StoryExternalKnowledgeService = StoryExternalKnowledgeService(db),
    private val graph: StoryGraphService = StoryGraphService(db),
    private val studioWorkspaceDeletion: StoryStudioWorkspaceDeletion? = null,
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
        val director = roomConfig.participationMode == StoryParticipationMode.DIRECTOR
        val inline = draft.inlinePlayerPersona.takeUnless { director }
        catalog.validateAvatarPath(inline?.avatarPath)
        val player = when {
            director -> null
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
        validateCast(participants.filter { it.isActiveOnBranch() }, draft.scheduling, draft.maxAutoReplies)
        val hostModel = roomConfig.hostModelId ?: participants.singleOrNull { it.kind == "GM" }?.modelId
        val profile = if (director) StoryPlayerSnapshot(name = "", description = "", secretNotes = "")
            else inline?.let { StoryPlayerSnapshot(it.name, it.description, it.secretNotes) } ?: player.toSnapshot()
        val playerSnapshot = profile.copy(
            roomConfig = roomConfig.copy(hostModelId = hostModel),
            scenario = draft.scenario ?: StoryRoomScenario(),
        )
        val room = StoryRoomEntity(
            id, player?.id, inline?.avatarPath ?: player?.avatarPath,
            storySnapshotJson.encodeToString(playerSnapshot),
            if (director) StoryPerspective.DIRECTOR.name else draft.perspective.name,
            spoilerLocked = !director && draft.spoilerLocked,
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
        rooms.updateRoom(room.copy(activeHeadMessageId = anchor.id, headRevision = 1))
        if (draft.sceneAssetIds.isNotEmpty() || draft.activeSceneAssetId != null) {
            catalog.initializeRoomScenes(id, draft)
        }
        if (draft.initialRelations.isNotEmpty()) StoryRelationService(db, clock).saveInitialRelations(id,
            buildInitialRelations(draft.initialRelations, participants))
        requireRoom(id)
    }.also { if (draft.lorebookIds.isNotEmpty()) catalog.loreIndex?.ensureIndexed(it.sessionId) }

    suspend fun cloneRoomAsDraft(
        sourceSessionId: String, newTitle: String? = null, includePortraitOverrides: Boolean = true,
        viewerIsDirector: Boolean = false,
    ): StoryRoomEntity = catalog.changePortraitReferences {
        val source = requireRoom(sourceSessionId)
        require(!source.spoilerLocked || viewerIsDirector) { "防剧透锁定房间仅导演可克隆为草稿" }
        val sourceSession = requireNotNull(rooms.getSession(sourceSessionId)) { "剧场会话不存在" }
        val initial = requireInitialState(sourceSessionId)
        val opening = requireNotNull(rooms.getMessage(sourceSessionId, initial.anchorMessageId))
        val title = newTitle?.trim() ?: sourceSession.title.take(116) + "（副本）"
        require(title.codePointCount(0, title.length) in 1..120) { "房间名称须为 1～120 字" }
        val now = clock()
        val id = storyId()
        val cast = openingCast(sourceSessionId, opening.id).filterNot { it.snapshot().retired }
        val seatIds = cast.associate { it.id to storyId() }
        val sourceScenes = db.storySceneAssetDao().listRoomScenes(sourceSessionId)
        val sceneBindingIdMap = sourceScenes.associate { it.id to storyId() }
        val anchorId = storyId()
        val sourcePlayer = source.playerSnapshot()
        val characterIds = cast.filter { it.kind == "CHARACTER" }.mapTo(hashSetOf()) { it.id }
        val sceneCastMap = sourcePlayer.roomConfig.sceneCastMap.mapNotNull { (sceneId, participantIds) ->
            val scene = sceneBindingIdMap[sceneId] ?: return@mapNotNull null
            val participants = participantIds.filter { it in characterIds }.mapNotNull(seatIds::get).distinct()
            if (participants.isEmpty()) null else scene to participants
        }.toMap()
        val player = sourcePlayer.copy(stateFieldNarrowing = null,
            roomConfig = sourcePlayer.roomConfig.copy(sceneCastMap = sceneCastMap))
        val draft = source.copy(
            sessionId = id, playerSnapshotJson = storySnapshotJson.encodeToString(player),
            spoilerLocked = false, concludedAt = null, unlockedAt = null,
            studioSessionId = null, activeSceneBindingId = null,
            activeHeadMessageId = null, headRevision = 0, policyRevision = 0, createdAt = now, updatedAt = now,
        )
        rooms.createRoom(SessionEntity(id, THEATER_SENTINEL_AGENT_ID, title, lastMessage = opening.content,
            modelId = sourceSession.modelId, createdAt = now, updatedAt = now, sessionMode = THEATER_SESSION_MODE), draft)
        cast.forEach { seat ->
            val snapshot = seat.snapshot().let { if (includePortraitOverrides) it else it.copy(
                roomPortraitOverride = null, roomPortraitOverrideManifest = null, roomPortraitOverrideLabel = null,
            ) }
            rooms.saveParticipant(seat.copy(id = seatIds.getValue(seat.id), sessionId = id,
                characterSnapshotJson = storySnapshotJson.encodeToString(snapshot), createdAt = now, updatedAt = now))
        }
        rooms.getLorebookBindings(sourceSessionId).forEach { binding ->
            rooms.saveLorebookBinding(binding.copy(id = storyId(), sessionId = id,
                entryAclMapJson = remapSeatReferences(storySnapshotJson.parseToJsonElement(binding.entryAclMapJson), seatIds).toString(),
                createdAt = now, updatedAt = now))
        }
        sourceScenes.forEach { scene ->
            db.storySceneAssetDao().insertRoomScene(
                scene.copy(id = sceneBindingIdMap.getValue(scene.id), sessionId = id, createdAt = now, updatedAt = now),
            )
        }
        val sourceScope = StoryAccessPolicy(db).openScope(sourceSessionId, StoryReader.Player, StoryReader.Player)
        val activeScene = db.resolveStoryScene(sourceScope, sourceScenes)
        val clonedActiveSceneId = activeScene.sceneBindingId?.let(sceneBindingIdMap::get)
        val anchor = MessageEntity(anchorId, id, opening.role, opening.content, status = "completed",
            images = opening.images, userImages = opening.userImages, createdAt = now, storyAuthorKind = "NARRATOR")
        rooms.insertMessage(anchor)
        if (clonedActiveSceneId != null && activeScene.viewId != null) {
            db.recordStorySceneChange(draft, anchor, activeScene.copy(sceneBindingId = clonedActiveSceneId), now)
        }
        if (opening.content.isNotBlank()) artifacts.insertTurnCommit(StoryTurnCommitEntity(anchorId, id, createdAt = now))
        val board = storySnapshotJson.decodeFromString<StoryStateBoardEnvelope>(initial.snapshotJson)
        val includedBoard = board.copy(cards = board.cards.filter { it.ownerId == STORY_PLAYER_OWNER_ID || it.ownerId in seatIds },
            fieldNarrowing = emptyList())
        artifacts.insertStateVersion(initial.copy(id = storyId(), sessionId = id, anchorMessageId = anchorId,
            snapshotJson = remapSeatReferences(storySnapshotJson.encodeToJsonElement(includedBoard), seatIds).toString(), createdAt = now))
        val clonedCast = rooms.getParticipants(id)
        artifacts.insertArtifact(anchor.presenceSnapshot(clonedCast.filter { it.presence == "PRESENT" }))
        artifacts.getArtifacts(sourceSessionId, "RELATION_SNAPSHOT")
            .filter { it.anchorMessageId == opening.id }.forEach { relation ->
                val payload = initialRelationBaseline(db, sourceSessionId, opening.id)
                    ?: storySnapshotJson.decodeFromString<StoryRelationSnapshotPayload>(relation.payloadJson)
                val copied = payload.copy(edges = payload.edges.filter {
                    (it.fromId == "PLAYER" || it.fromId in seatIds) && (it.toId == "PLAYER" || it.toId in seatIds)
                })
                artifacts.insertArtifact(relation.copy(id = storyId(), sessionId = id, anchorMessageId = anchorId,
                    visibleToJson = relation.visibleToJson?.let { remapSeatReferences(storySnapshotJson.parseToJsonElement(it), seatIds).toString() },
                    payloadJson = remapSeatReferences(storySnapshotJson.encodeToJsonElement(copied), seatIds).toString(), createdAt = now))
            }
        draft.copy(activeHeadMessageId = anchorId, headRevision = 1, activeSceneBindingId = clonedActiveSceneId)
            .also { check(rooms.updateRoom(it) == 1) }
    }.also { if (rooms.getLorebookBindings(it.sessionId).isNotEmpty()) catalog.loreIndex?.ensureIndexed(it.sessionId) }

    suspend fun resetRoomToDraft(sessionId: String, allowWhenSpoilerLocked: Boolean = false): StoryRoomEntity {
        val restored = db.runInDatabaseTransaction {
            val room = requireRoom(sessionId)
            require(rooms.getActiveRuns().none { it.sessionId == sessionId }) { "剧场运行中，不能重置为草稿" }
            require(!room.spoilerLocked || allowWhenSpoilerLocked) { "防剧透锁定房间不能重置为草稿" }
            val initial = requireInitialState(sessionId)
            val opening = requireNotNull(rooms.getMessage(sessionId, initial.anchorMessageId))
            val cast = openingCast(sessionId, opening.id)
            val initialRelations = initialRelationBaseline(db, sessionId, opening.id)
            val initialScene = openingScene(room, opening, db.storySceneAssetDao().listRoomScenes(sessionId))
            val now = clock()
            rooms.deleteMessagesExceptOpening(sessionId, opening.id)
            // 运行记录只依赖房间外键，不能依靠消息级联删除。
            rooms.deleteRoomRuns(sessionId)
            artifacts.deleteRoomDiceRolls(sessionId)
            artifacts.deleteTrialArtifacts(sessionId, opening.id)
            artifacts.deleteTrialStateVersions(sessionId, opening.id)
            cast.forEach { rooms.saveParticipant(it.copy(updatedAt = now)) }
            val snapshot = room.playerSnapshot().copy(stateFieldNarrowing = null)
            val draft = room.copy(activeHeadMessageId = opening.id, activeSceneBindingId = initialScene.sceneBindingId,
                playerSnapshotJson = storySnapshotJson.encodeToString(snapshot), concludedAt = null,
                spoilerLocked = room.spoilerLocked, unlockedAt = null,
                headRevision = Math.addExact(room.headRevision, 1), policyRevision = Math.addExact(room.policyRevision, 1), updatedAt = now)
            check(rooms.updateRoom(draft) == 1)
            if (initialScene.viewId != null) db.recordStorySceneChange(draft, opening, initialScene, now)
            check(rooms.updateSessionSummary(sessionId, opening.content.takeIf(String::isNotBlank), now) == 1)
            rooms.updateSessionDraft(sessionId, null)
            if (initialRelations != null) StoryRelationService(db, clock).saveInitialRelations(sessionId, initialRelations.edges)
            requireRoom(sessionId)
        }
        graph.evictSession(sessionId)
        return restored
    }

    private suspend fun openingScene(
        room: StoryRoomEntity, opening: MessageEntity, scenes: List<SessionSceneAssetEntity>,
    ): StorySceneChangeEvent = StorySceneHistory(listOf(opening.id),
        artifacts.getWindowArtifacts(room.sessionId, StoryArtifactKind.SCENE_CHANGE_EVENT.name, listOf(opening.id)),
    ).resolve(scenes, room.activeSceneBindingId)

    private suspend fun requireInitialState(sessionId: String): StoryStateBoardVersionEntity =
        requireNotNull(artifacts.getStateVersions(sessionId).firstOrNull { it.source == "INITIAL" &&
            rooms.getMessage(sessionId, it.anchorMessageId)?.parentMessageId == null }) { "剧场开场状态快照不存在" }

    private suspend fun openingCast(sessionId: String, openingId: String): List<SessionParticipantEntity> {
        val witnesses = artifacts.getArtifacts(sessionId, "PRESENCE_SNAPSHOT")
            .firstOrNull { it.anchorMessageId == openingId && it.visibleToJson == null }
            ?.let { StoryPresenceWitnesses.decode(it.payloadJson).present }
        return rooms.getParticipants(sessionId).map { seat ->
            val old = seat.snapshot()
            val baseline = old.presenceBaseline
            val present = !old.retired && (seat.kind == "GM" || (baseline?.present ?: witnesses?.contains(seat.id) ?: (seat.presence == "PRESENT")))
            val next = old.copy(
                presenceBaseline = null, presenceRevision = 0, presenceNoteArtifactId = null,
                absenceNote = if (present) "" else baseline?.note ?: old.absenceNote,
                absenceUpdatedBy = if (present) null else baseline?.updatedBy ?: old.absenceUpdatedBy,
            )
            seat.copy(presence = if (present) "PRESENT" else "ABSENT", characterSnapshotJson = storySnapshotJson.encodeToString(next))
        }
    }

    suspend fun getCast(sessionId: String): List<SessionParticipantEntity> =
        rooms.getParticipants(sessionId).filterNot { it.snapshot().retired }

    suspend fun updateSceneCast(sessionId: String, sceneBindingId: String, participantIds: List<String>): StoryRoomEntity =
        db.runInDatabaseTransaction {
            val room = requireRoom(sessionId)
            require(db.storySceneAssetDao().getRoomScene(sceneBindingId)?.sessionId == sessionId) {
                "场景未绑定到当前房间"
            }
            val characters = getCast(sessionId).filter { it.kind == "CHARACTER" }.mapTo(hashSetOf()) { it.id }
            require(participantIds.all { it in characters }) { "场景关联演员须为当前房间未移除的角色席位" }
            val snapshot = room.playerSnapshot()
            val config = snapshot.roomConfig
            val castMap = if (participantIds.isEmpty()) config.sceneCastMap - sceneBindingId
                else config.sceneCastMap + (sceneBindingId to participantIds.distinct())
            savePolicyChange(room.withConfig(snapshot, config.copy(sceneCastMap = castMap)), clock())
        }

    suspend fun setActiveScene(
        sessionId: String, bindingId: String?, syncCast: Boolean = true, viewId: String? = null,
    ): StoryRoomEntity = catalog.setActiveRoomScene(sessionId, bindingId, viewId = viewId, updatedBy = "USER", syncCast = syncCast)

    suspend fun updateScenePresentation(
        sessionId: String,
        sceneBackdropModeOverride: StorySceneBackdropMode?,
        sceneScrimLevelOverride: StorySceneScrimLevel?,
        opaquePortraitScenePolicyOverride: StoryOpaquePortraitScenePolicy?,
    ): StoryRoomEntity = changeRoom(sessionId) { room ->
        val snapshot = room.playerSnapshot()
        val config = snapshot.roomConfig.copy(
            sceneBackdropModeOverride = sceneBackdropModeOverride,
            sceneScrimLevelOverride = sceneScrimLevelOverride,
            opaquePortraitScenePolicyOverride = opaquePortraitScenePolicyOverride,
        )
        if (config == snapshot.roomConfig) room else room.withConfig(snapshot, config)
    }

    suspend fun addParticipant(
        sessionId: String,
        actor: StoryParticipantDraft,
        anchorJoinToCurrentBranch: Boolean = false,
    ): SessionParticipantEntity = db.runInDatabaseTransaction {
        val room = requireRoom(sessionId)
        val snapshot = room.playerSnapshot()
        val config = snapshot.roomConfig
        val all = rooms.getParticipants(sessionId)
        val order = (all.maxOfOrNull { it.sortIndex } ?: -1) + 1
        val now = clock()
        val initialActor = participant(sessionId, storyId(), order, actor, now, "/participant")
            .withHostModel(config.hostModelId)
        validateCast(all.filter { it.isActiveOnBranch() } + initialActor, room.scheduling(), room.maxAutoReplies)
        val anchor = room.activeHeadMessageId
        val newActor = if (anchorJoinToCurrentBranch && initialActor.kind == "CHARACTER" && anchor != null &&
            hasStartedStoryTurns(rooms.getMessages(sessionId))) {
            val old = initialActor.snapshot()
            val artifactId = saveCastArchiveEvent(sessionId, anchor,
                StoryCastArchiveEvent(initialActor.id, initialActor.displayName, archived = false,
                    archiveRevision = old.archiveRevision), now)
            initialActor.copy(characterSnapshotJson = storySnapshotJson.encodeToString(old.copy(
                archiveBaseline = StoryCastArchiveBaseline(archived = true,
                    preArchivePresence = initialActor.presence, notYetJoined = true),
                archiveArtifactId = artifactId,
            )))
        } else initialActor
        rooms.saveParticipant(newActor)
        catalog.refreshDraftOpeningPresence(room)
        val updated = if (newActor.kind == "GM" && newActor.modelId != config.hostModelId) {
            room.withConfig(snapshot, config.copy(hostModelId = newActor.modelId))
        } else room
        savePolicyChange(updated, clock())
        newActor
    }

    suspend fun archiveParticipant(
        sessionId: String,
        participantId: String,
        reason: String = "",
        updatedBy: String = "USER",
        anchorMessageId: String? = null,
    ): SessionParticipantEntity = changeCastArchive(sessionId, participantId, archived = true,
        reason = reason, updatedBy = updatedBy, anchorMessageId = anchorMessageId)

    suspend fun unarchiveParticipant(
        sessionId: String,
        participantId: String,
        updatedBy: String = "USER",
        anchorMessageId: String? = null,
    ): SessionParticipantEntity = changeCastArchive(sessionId, participantId, archived = false,
        reason = "", updatedBy = updatedBy, anchorMessageId = anchorMessageId)

    private suspend fun changeCastArchive(
        sessionId: String,
        participantId: String,
        archived: Boolean,
        reason: String,
        updatedBy: String,
        anchorMessageId: String?,
    ): SessionParticipantEntity = db.runInDatabaseTransaction {
        require(updatedBy in setOf("USER", "GM")) { "归档操作者无效" }
        val room = requireRoom(sessionId)
        val cast = rooms.getParticipants(sessionId)
        val seat = cast.firstOrNull { it.id == participantId && !it.snapshot().retired }
            ?: throw StoryRoomValidationException("/participant_id", "席位不存在或已移除")
        require(seat.kind == "CHARACTER") { "主持人席位不可退场归档或恢复" }
        val active = cast.filter { it.isActiveOnBranch() }
        if (archived) {
            require(seat.isActiveOnBranch()) { "角色已归档或尚未加入当前分支" }
            require(active.any { it.id != participantId && it.kind == "CHARACTER" && it.presence == "PRESENT" }) {
                "剧场至少需保留 1 名在场活跃角色"
            }
        } else {
            require(!seat.isActiveOnBranch()) { "角色已在当前分支活跃" }
            require(active.size < 12) { "活跃卡司已达 12 人上限，请先将其他角色退场归档" }
        }
        val anchor = anchorMessageId ?: room.activeHeadMessageId
        require(anchor == null || rooms.getMessage(sessionId, anchor) != null) { "归档锚点消息不存在或不属于当前房间" }
        val now = clock()
        val old = seat.snapshot()
        val trimmedReason = reason.trim().take(160)
        val baseline = old.archiveBaseline ?: StoryCastArchiveBaseline(
            archived = false, preArchivePresence = if (archived) seat.presence else "PRESENT",
        )
        val snapshot = old.copy(
            archived = archived,
            archivedReason = trimmedReason,
            archivedUpdatedBy = updatedBy.takeIf { archived },
            notYetJoinedOnBranch = false,
            absenceNote = if (archived) old.absenceNote else "",
            absenceUpdatedBy = if (archived) old.absenceUpdatedBy else null,
            archiveBaseline = baseline,
        )
        val candidate = seat.copy(
            presence = if (archived) "ABSENT" else "PRESENT",
            characterSnapshotJson = storySnapshotJson.encodeToString(snapshot),
            updatedAt = now,
        )
        val nextCast = cast.map { if (it.id == participantId) candidate else it }.filter { it.isActiveOnBranch() }
        validateCast(nextCast, room.scheduling(), room.maxAutoReplies)
        val artifactId = anchor?.let {
            saveCastArchiveEvent(sessionId, it, StoryCastArchiveEvent(
                participantId, seat.displayName, archived, trimmedReason, updatedBy, old.archiveRevision,
            ), now)
        }
        val updated = candidate.copy(
            characterSnapshotJson = storySnapshotJson.encodeToString(snapshot.copy(archiveArtifactId = artifactId)),
        )
        rooms.saveParticipant(updated)
        catalog.refreshDraftOpeningPresence(room)
        savePolicyChange(room, now)
        updated
    }

    private suspend fun saveCastArchiveEvent(
        sessionId: String, anchorMessageId: String, event: StoryCastArchiveEvent, now: Long,
    ): String {
        val kind = StoryArtifactKind.CAST_ARCHIVE_EVENT.name
        val itemKey = castArchiveItemKey(event.participantId)
        val previous = artifacts.getWindowArtifacts(sessionId, kind, listOf(anchorMessageId))
            .firstOrNull { it.scopeKey == STORY_CAST_ARCHIVE_SCOPE && it.itemKey == itemKey }
        val id = previous?.id ?: storyId()
        // 同一锚点只保留最新操作，复用产物标识和来源关系。
        if (previous != null) check(artifacts.deleteArtifact(sessionId, id) == 1)
        artifacts.insertArtifact(StoryArtifactEntity(
            id = id, sessionId = sessionId, anchorMessageId = anchorMessageId,
            kind = kind, scopeKey = STORY_CAST_ARCHIVE_SCOPE, itemKey = itemKey,
            payloadJson = StoryCastArchiveEventCodec.encode(event), createdAt = now,
        ), listOf(StoryArtifactSourceEntity(id, sessionId, anchorMessageId, 0)))
        return id
    }

    suspend fun saveRoomActorToLibrary(sessionId: String, participantId: String): CharacterCardEntity =
        catalog.changePortraitReferences {
            val room = requireRoom(sessionId)
            val seat = getCast(sessionId).firstOrNull { it.id == participantId }
                ?: throw StoryRoomValidationException("/participant_id", "席位不存在或已移除")
            require(seat.kind == "CHARACTER") { "主持人席位不可存入角色库" }
            seat.characterCardId?.let { catalog.getCharacter(it) }?.let { return@changePortraitReferences it }

            val now = clock()
            val profile = seat.profile()
            val card = catalog.saveCharacterRow(CharacterCardEntity(
                id = storyId(), name = seat.displayName, avatarPath = seat.avatarPath,
                description = profile.description, personality = profile.personality, scenario = profile.scenario,
                messageExamples = profile.messageExamples, systemPrompt = profile.systemPrompt,
                postHistoryInstructions = profile.postHistoryInstructions, secretNotes = seat.secretNotes,
                modelId = seat.modelId, samplingJson = seat.samplingJson,
                speechModelId = seat.speechModelId, voiceId = seat.voiceId,
                createdAt = now, updatedAt = now,
            ).withPortraitManifest(seat.effectivePortraitManifest())
                .withSoulProfile(StoryCharacterSoulProfile(profile.appearance, profile.speechStyle, profile.mannerisms, profile.boundaries)))
            rooms.saveParticipant(seat.copy(characterCardId = card.id, updatedAt = now))
            savePolicyChange(room, now)
            card
        }

    suspend fun applyRoomProfileProposal(
        sessionId: String, participantId: String, changes: List<StoryCastProfileFieldChange>,
    ): SessionParticipantEntity = catalog.changePortraitReferences {
        val seat = getCast(sessionId).firstOrNull { it.id == participantId }
            ?: throw StoryRoomValidationException("/participant_id", "席位不存在或已移除")
        require(seat.kind == "CHARACTER") { "主持人席位不支持角色人设提案" }
        require(previewStoryCastProfileChanges(seat, changes).isNotEmpty()) { "提案没有有效的人设变更" }
        updateParticipantInRoom(sessionId, participantId, buildStoryCastProfilePatch(seat, changes), writeBackToLibrary = false)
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
                    archived = oldSnapshot.archived,
                    archivedReason = oldSnapshot.archivedReason,
                    archivedUpdatedBy = oldSnapshot.archivedUpdatedBy,
                    notYetJoinedOnBranch = oldSnapshot.notYetJoinedOnBranch,
                    archiveRevision = oldSnapshot.archiveRevision,
                    archiveBaseline = oldSnapshot.archiveBaseline,
                    archiveArtifactId = oldSnapshot.archiveArtifactId,
                    portraitManifest = oldSnapshot.portraitManifest,
                    roomPortraitOverride = oldSnapshot.roomPortraitOverride,
                    roomPortraitOverrideLabel = oldSnapshot.roomPortraitOverrideLabel,
                    roomPortraitOverrideManifest = oldSnapshot.roomPortraitOverrideManifest,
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
            require(patch.present != true || previous.isActiveOnBranch()) { "请先恢复归档或尚未加入分支的角色" }
            val editedProfile = old.copy(
                appearance = patch.appearance?.trim() ?: old.appearance,
                speechStyle = patch.speechStyle?.trim() ?: old.speechStyle,
                mannerisms = patch.mannerisms?.trim() ?: old.mannerisms,
                boundaries = patch.boundaries?.trim() ?: old.boundaries,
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
                        roomPortraitOverride = null, roomPortraitOverrideLabel = null, roomPortraitOverrideManifest = null,
                    )
                } else {
                    editedProfile.copy(roomPortraitOverride = asset,
                        roomPortraitOverrideManifest = asset?.let { (old.effectivePortraitOverrideManifest() ?: StoryPortraitManifest()).copy(default = it) },
                        roomPortraitOverrideLabel = patch.roomPortraitOverrideLabel.takeIf { asset != null })
                }
                val oldPaths = previous.portraitPaths()
                val newPaths = next.portraitPaths()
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
                val withProfile = if (listOf(patch.appearance, patch.speechStyle, patch.mannerisms, patch.boundaries).all { it == null }) next
                    else next.withSoulProfile(patch.applySoulPatch(card.soulProfile()))
                val portrait = writeBackPortrait
                val nextCard = if (portrait == null) withProfile else {
                    val manifest = card.readPortraitManifest()
                    val replacement = manifest.copy(default = portrait)
                    catalog.validatePortraitPaths(replacement.allPaths() - manifest.allPaths())
                    removed += manifest.allPaths() - replacement.allPaths()
                    withProfile.withPortraitManifest(replacement)
                }
                if (nextCard != card) catalog.saveCharacterWithAvatar(nextCard, card.avatarPath, updated.id)
            }
        }
        updated
    }

    suspend fun setRoomPortraitOverride(
        sessionId: String, seatId: String, mood: StoryMood? = null,
        asset: StoryPortraitAsset, label: String? = null,
    ): SessionParticipantEntity = editRoomPortraitOverride(sessionId, seatId, mood, asset, label)

    suspend fun clearRoomPortraitOverride(
        sessionId: String, seatId: String, mood: StoryMood? = null,
    ): SessionParticipantEntity = editRoomPortraitOverride(sessionId, seatId, mood, null, null)

    private suspend fun editRoomPortraitOverride(
        sessionId: String, seatId: String, mood: StoryMood?, asset: StoryPortraitAsset?, label: String?,
    ): SessionParticipantEntity = catalog.changePortraitReferences { removed ->
        changeParticipant(sessionId, seatId) { _, seat ->
            require(seat.kind != "GM") { "主持人席位不支持房间立绘覆盖" }
            require(label == null || label.length <= 120) { "立绘标签最多 120 字" }
            val old = seat.snapshot()
            val pack = old.effectivePortraitOverrideManifest() ?: StoryPortraitManifest()
            val edited = when {
                mood == null && asset == null -> null
                mood == null -> pack.copy(default = asset)
                asset == null -> pack.copy(expressions = pack.expressions - mood.key)
                else -> pack.copy(expressions = pack.expressions + (mood.key to asset))
            }?.takeIf { it.default != null || it.expressions.isNotEmpty() }
            val next = old.copy(
                roomPortraitOverrideManifest = edited, roomPortraitOverride = edited?.default,
                roomPortraitOverrideLabel = if (edited == null) null else label?.trim() ?: old.roomPortraitOverrideLabel,
            )
            val oldPaths = seat.portraitPaths()
            val nextPaths = next.portraitPaths()
            catalog.validatePortraitPaths(nextPaths - oldPaths)
            removed += oldPaths - nextPaths
            seat.copy(characterSnapshotJson = storySnapshotJson.encodeToString(next))
        }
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
        val remaining = cast.map { if (it.id == id) next else it }.filter { it.isActiveOnBranch() }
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
            catalog.refreshDraftOpeningPresence(room)
        }
        savePolicyChange(updatedRoom, now)
        updated
    }

    internal suspend fun updateDraftOpening(sessionId: String, opening: String): StoryRoomEntity = db.runInDatabaseTransaction {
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
        catalog.refreshOpeningPresence(updated)
        if (text == anchor.content) return@runInDatabaseTransaction room
        check(rooms.updateSessionSummary(sessionId, text.takeIf(String::isNotBlank), now) == 1)
        savePolicyChange(room.copy(headRevision = Math.addExact(room.headRevision, 1)), now)
    }

    internal suspend fun updateDraftInitialState(sessionId: String, draft: StoryInitialStateDraft): StoryRoomEntity =
        db.runInDatabaseTransaction {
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
            if (previous?.snapshotJson == snapshotJson) return@runInDatabaseTransaction room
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
        val envelope = StoryStateBoardEnvelope(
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
        val rules = draft?.rules.orEmpty().map { raw ->
            try {
                parseStoryStateRule(raw.definition) { ref ->
                    val id = resolveInitialActor(ref, participants, allowShared = true)
                    if (id == "shared") StoryStateTarget.Shared else StoryStateTarget.Card(id)
                }
            } catch (_: IllegalArgumentException) {
                throw StoryRoomValidationException("/initial_state/rules", "规则目标、来源或模板参数无效")
            }
        }
        val result = envelope.copy(rules = rules)
        try { StoryStateRuleEngine.requireValidRules(result) } catch (_: IllegalArgumentException) {
            throw StoryRoomValidationException("/initial_state/rules", "规则须满足字段类型、可见域、无环无级联及容量约束")
        }
        return result
    }

    private fun buildInitialRelations(draft: List<StoryInitialRelationDraft>, cast: List<SessionParticipantEntity>): List<StoryRelationEdge> = try {
        require(draft.size <= 512)
        draft.map {
            require(it.attitude in -100..100)
            StoryRelationEdge(resolveInitialActor(it.from, cast), resolveInitialActor(it.to, cast),
                it.label, it.attitude, it.note, it.visibility).normalized()
        }.also { require(it.distinctBy { edge -> edge.fromId to edge.toId }.size == it.size) }
    } catch (_: IllegalArgumentException) {
        throw StoryRoomValidationException("/initial_relations", "初始关系须使用有效唯一席位、合法可见域及 -100..100 的态度")
    }

    internal suspend fun updateDraftInitialRelations(sessionId: String, relations: List<StoryInitialRelationDraft>): StoryRoomEntity = db.runInDatabaseTransaction {
        val room = requireRoom(sessionId)
        requireDraftRoom(room)
        StoryRelationService(db, clock).saveInitialRelations(sessionId, buildInitialRelations(relations, getCast(sessionId)))
        artifacts.getArtifacts(sessionId, "STATE").filter { it.scopeKey == "INITIAL_RELATION_BASELINE" }.forEach {
            artifacts.deleteArtifact(sessionId, it.id)
        }
        requireRoom(sessionId)
    }

    suspend fun renameRoom(sessionId: String, title: String) {
        val nested = db.isInPlatformDatabaseTransaction()
        try {
            val revision = db.runInDatabaseTransaction {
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

    suspend fun updateRoomModel(sessionId: String, modelId: String?): StoryRoomEntity = db.runInDatabaseTransaction {
        val room = requireRoom(sessionId)
        val now = clock()
        check(rooms.updateSessionModel(sessionId, modelId?.takeIf(String::isNotBlank), now) == 1)
        savePolicyChange(room, now)
    }

    suspend fun switchRoomPlayerPersona(sessionId: String, personaId: String?): StoryRoomEntity = catalog.changePortraitReferences {
        val room = requireRoom(sessionId)
        require(!room.isDirectorParticipation()) { "导演模式不绑定玩家人设" }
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
        require(!room.isDirectorParticipation()) { "导演模式不使用玩家人设" }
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
        participationMode: StoryParticipationMode? = null,
        narrativeStyle: StoryNarrativeStyle? = null,
        hostCastProposalsEnabled: Boolean? = null,
    ): StoryRoomEntity {
        val nested = db.isInPlatformDatabaseTransaction()
        val (room, ragChanged, changed) = try {
            val update: suspend () -> Triple<StoryRoomEntity, Boolean, Boolean> = {
                val room = requireRoom(sessionId)
                val snapshot = room.playerSnapshot()
                val old = snapshot.roomConfig
                val modeChanged = participationMode != null && participationMode != old.participationMode
                if (modeChanged) {
                    require(room.concludedAt == null && !hasStartedStoryTurns(rooms.getMessages(sessionId))) {
                        "房间已开演或结束，不能更改参与模式"
                    }
                }
                // 玩家侧配置投影不含仅主持参考，编辑公开挂载时保留这两组原始引用。
                val directorParticipation = (participationMode ?: old.participationMode) == StoryParticipationMode.DIRECTOR
                val requestedExternal = if (externalKnowledge != null && !isDirectorView && !directorParticipation) externalKnowledge.copy(
                    gmOnlyDocumentIds = old.externalKnowledge.gmOnlyDocumentIds,
                    gmOnlyFolderIds = old.externalKnowledge.gmOnlyFolderIds,
                ) else externalKnowledge
                val external = if (requestedExternal == null || requestedExternal == old.externalKnowledge) old.externalKnowledge else {
                    require(room.canChangeExternalKnowledge(isDirectorView)) {
                        "防剧透锁定时玩家不能修改外部资料挂载"
                    }
                    externalKnowledgeService.validate(requestedExternal, old.externalKnowledge)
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
                    participationMode = participationMode ?: old.participationMode,
                    narrativeStyle = narrativeStyle ?: old.narrativeStyle,
                    hostCastProposalsEnabled = hostCastProposalsEnabled ?: old.hostCastProposalsEnabled,
                ).normalized()
                val now = clock()
                val changedHosts = if (clearHostModel || hostModelId != null) {
                    rooms.getParticipants(sessionId).filter { it.kind == "GM" && it.modelId != config.hostModelId }
                } else emptyList()
                changedHosts.forEach { rooms.saveParticipant(it.copy(modelId = config.hostModelId, updatedAt = now)) }
                if (config == old && changedHosts.isEmpty()) Triple(room, false, false) else {
                    val configured = if (modeChanged && config.participationMode == StoryParticipationMode.DIRECTOR) {
                        catalog.releaseAvatar(room.playerAvatarPath)
                        room.copy(sourcePlayerPersonaId = null, playerAvatarPath = null,
                            perspectiveMode = StoryPerspective.DIRECTOR.name, spoilerLocked = false, unlockedAt = null)
                            .withConfig(snapshot.copy(name = "", description = "", secretNotes = ""), config)
                    } else {
                        val profile = if (modeChanged && snapshot.name.isBlank()) snapshot.copy(name = StoryPlayerSnapshot().name)
                            else snapshot
                        room.withConfig(profile, config)
                    }
                    val updated = savePolicyChange(configured, now)
                    Triple(updated, (config.ragEnabled && config.ragTopK > 0) != (old.ragEnabled && old.ragTopK > 0), true)
                }
            }
            if (participationMode == StoryParticipationMode.DIRECTOR) catalog.changePortraitReferences { update() }
            else db.runInDatabaseTransaction { update() }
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
        validateCast(getCast(sessionId).filter { it.isActiveOnBranch() }, next.scheduling(), next.maxAutoReplies)
        next
    }

    suspend fun setPerspective(sessionId: String, perspective: StoryPerspective): StoryRoomEntity = changeRoom(sessionId) {
        require(!it.isDirectorParticipation() || perspective != StoryPerspective.PLAYER) {
            "导演模式固定为全局导演视角，不支持切换为玩家视角"
        }
        require(perspective != StoryPerspective.DIRECTOR || it.allowsDirector()) { "导演模式处于锁定状态" }
        it.copy(perspectiveMode = perspective.name)
    }

    suspend fun setSpoilerLock(sessionId: String, locked: Boolean): StoryRoomEntity = changeRoom(sessionId) {
        require(!locked || !it.isDirectorParticipation()) { "导演模式不支持防剧透锁定" }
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
    ): StoryRoomEntity = db.runInDatabaseTransaction {
        val room = requireRoom(sessionId)
        val next = change(room)
        if (next == room) room else savePolicyChange(next, clock())
    }

    suspend fun canDeleteBoundStudioSession(roomSessionId: String): Boolean = db.runInDatabaseTransaction {
        val studio = rooms.getRoom(roomSessionId)?.let { exclusiveStudio(it) } ?: return@runInDatabaseTransaction false
        isStudioDatabaseOnly(db, studio) || studioWorkspaceDeletion != null
    }

    suspend fun deleteRoom(sessionId: String, deleteStudioSession: Boolean = false): Int = deletion.withLock {
        val original = rooms.getRoom(sessionId) ?: return@withLock 0
        try {
            catalog.loreIndex?.beginRoomDeletion(sessionId)
            onRoomDeleted(sessionId)
            val studio = if (deleteStudioSession && original.studioSessionId != null) db.runInDatabaseTransaction {
                rooms.getRoom(sessionId)?.takeIf { it.studioSessionId == original.studioSessionId }?.let { exclusiveStudio(it) }
            } else null
            val workspaceDeletion = studioWorkspaceDeletion
            if (studio != null && workspaceDeletion != null) {
                workspaceDeletion.delete(studio.id) { target, operationId ->
                    deleteRoomAndStudio(sessionId, studio.id) { current ->
                        if (target == null) {
                            workspaceDeletion.prepareDatabaseOnly(current.id)
                            RoomSessionDeletionTransaction(db).deleteRemoteInTransaction(current.id)
                        } else {
                            // 根此时已被暂存，物理路径缺失是正常状态；复查数据库认领及共享关系。
                            check(current.workspaceRootUuid == target.workspaceRootUuid) { "画室工作区绑定已变化，请重试删除" }
                            verifyExclusiveStudioRoot(db, target)
                            RoomSessionDeletionTransaction(db).delete(target, checkNotNull(operationId))
                            RemoteSessionDeletionCleanup(db).record(current.id)
                        }
                    }
                }
            } else deleteRoomAndStudio(sessionId, studio?.id) { current ->
                check(isStudioDatabaseOnly(db, current)) { "画室私有工作区删除服务尚未接入" }
                RoomSessionDeletionTransaction(db).deleteRemoteInTransaction(current.id)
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

    private suspend fun deleteRoomAndStudio(
        sessionId: String, studioSessionId: String?, deleteStudio: suspend (SessionEntity) -> Unit,
    ): Int {
        var deletionApplied = false
        return try {
            catalog.changePortraitReferences { removed ->
                val room = rooms.getRoom(sessionId)
                if (room == null && studioSessionId == null) return@changePortraitReferences 0
                checkNotNull(room) { "剧场房间已变化，请重试删除" }
                // 在同一写事务中复查绑定，避免暂存期间出现共享关系后仍提交删除。
                val studio = studioSessionId?.let { expected ->
                    check(room.studioSessionId == expected) { "画室绑定已变化，请重试删除" }
                    checkNotNull(exclusiveStudio(room)) { "画室已变化或被其他房间引用，请重试删除" }
                }
                catalog.releaseAvatar(room.playerAvatarPath)
                rooms.getParticipants(sessionId).forEach {
                    removed += it.portraitPaths()
                    catalog.releaseAvatar(it.avatarPath)
                }
                val sceneDao = db.storySceneAssetDao()
                sceneDao.listRoomScenes(sessionId).forEach { removed += it.manifest().allPaths() }
                rooms.updateRoom(room.copy(activeHeadMessageId = null, headRevision = room.headRevision + 1, updatedAt = clock()))
                val deleted = rooms.deleteRoom(sessionId)
                check(deleted == 1) { "剧场房间删除目标已变化" }
                // 先解除房间的媒体和画室引用，再删除画室；任一操作失败均回滚整个事务。
                if (studio != null) deleteStudio(studio)
                deletionApplied = true
                deleted
            }
        } catch (failure: Exception) {
            // 媒体回收在主事务之后运行。若提交已完成，必须继续完成根 journal 与向量屏障。
            val committed = deletionApplied && runCatching {
                !db.sessionDao().existsById(sessionId) &&
                    (studioSessionId == null || !db.sessionDao().existsById(studioSessionId))
            }.getOrDefault(false)
            if (!committed) throw failure
            InfinityLogger.logError("StoryRoomManager.deleteRoom.mediaCleanup:$sessionId", failure)
            1
        }
    }

    private suspend fun exclusiveStudio(room: StoryRoomEntity): SessionEntity? {
        val studioId = room.studioSessionId?.takeIf { it.isNotBlank() && it != "theater_asset_workshop" } ?: return null
        if (rooms.listRoomsByStudioSessionId(studioId).any { it.sessionId != room.sessionId }) return null
        return db.sessionDao().getById(studioId)?.takeUnless {
            isSystemSession(it) || it.sessionMode.equals(THEATER_SESSION_MODE, ignoreCase = true) ||
                it.sessionMode.equals("system", ignoreCase = true) ||
                it.title.trim().lowercase() in setOf("全局资产工坊", "公共资产工坊", "剧场资产工坊", "theater asset workshop")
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

    private fun validateCast(activeCast: List<SessionParticipantEntity>, scheduling: StoryScheduling, maxAutoReplies: Int) {
        if (activeCast.size !in 1..12) throw StoryRoomValidationException("/participants", "剧场须有 1 至 12 名演员")
        if (activeCast.none { it.presence == "PRESENT" }) {
            throw StoryRoomValidationException("/participants", "剧场至少需保留 1 名在场演员")
        }
        if (maxAutoReplies !in 1..8) {
            throw StoryRoomValidationException("/max_auto_replies", "自动接力上限须为 1 至 8", JsonPrimitive(3))
        }
        val gmCount = activeCast.count { it.kind == "GM" && it.presence == "PRESENT" }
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

/** 仅替换完整标识及对象键，保留包含旧标识的普通正文。 */
internal fun remapSeatReferences(value: JsonElement, ids: Map<String, String>): JsonElement = when (value) {
    is JsonObject -> JsonObject(value.map { (key, child) -> (ids[key] ?: key) to remapSeatReferences(child, ids) }.toMap())
    is JsonArray -> JsonArray(value.map { remapSeatReferences(it, ids) })
    is JsonPrimitive -> if (value.isString && value.content in ids) JsonPrimitive(ids.getValue(value.content)) else value
}
