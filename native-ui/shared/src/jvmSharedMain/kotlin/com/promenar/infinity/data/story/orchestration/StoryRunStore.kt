package com.promenar.infinity.data.story.orchestration

import com.promenar.infinity.data.local.db.runInDatabaseTransaction
import com.promenar.infinity.data.local.db.executeBoundSql
import com.promenar.infinity.data.local.db.InfinityDatabase
import com.promenar.infinity.data.local.db.entity.MessageEntity
import com.promenar.infinity.data.story.agent.workspaceVirtualPath
import com.promenar.infinity.data.story.access.StoryAccessPolicy
import com.promenar.infinity.data.story.access.StoryPresenceWitnesses
import com.promenar.infinity.data.story.access.StoryReader
import com.promenar.infinity.data.story.access.StoryScope
import com.promenar.infinity.data.story.access.allowsDirector
import kotlinx.serialization.Serializable
import com.promenar.infinity.data.story.catalog.StoryCastProposalCodec
import com.promenar.infinity.data.story.catalog.StoryCastProposalPayload
import com.promenar.infinity.data.story.catalog.StoryCastProposalStatus
import com.promenar.infinity.data.story.catalog.sameChangeTarget
import com.promenar.infinity.data.story.catalog.StoryRoomScenario
import com.promenar.infinity.data.story.catalog.StoryStageMediaPayload
import com.promenar.infinity.data.story.catalog.StoryStageMediaCodec
import com.promenar.infinity.data.story.catalog.StoryMediaSuggestionPayload
import com.promenar.infinity.data.story.catalog.StoryMediaSuggestionCodec
import com.promenar.infinity.data.story.catalog.StorySceneChangeEvent
import com.promenar.infinity.data.story.catalog.manifest
import com.promenar.infinity.data.story.catalog.StoryStudioTriggerMode
import com.promenar.infinity.data.story.catalog.StoryPresenceBaseline
import com.promenar.infinity.data.story.catalog.isManualStateAnchor
import com.promenar.infinity.data.story.catalog.isDirectorParticipation
import com.promenar.infinity.data.story.catalog.playerSnapshot
import com.promenar.infinity.data.story.retrieval.*
import com.promenar.infinity.data.story.relation.*
import com.promenar.infinity.data.story.catalog.snapshot
import com.promenar.infinity.data.story.catalog.storyDisplayName
import com.promenar.infinity.data.story.catalog.storyId
import com.promenar.infinity.data.story.catalog.storySnapshotJson
import com.promenar.infinity.data.story.state.*
import com.promenar.infinity.data.state.StateField
import com.promenar.infinity.data.story.storage.*
import java.util.concurrent.atomic.AtomicLong
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement

internal class StoryRunStore(
    private val db: InfinityDatabase,
    private val access: StoryAccessPolicy,
    private val clock: () -> Long,
) {
    val rooms = db.storyRoomDao()
    val artifacts = db.storyArtifactDao()

    suspend fun upsertStageMediaArtifact(
        sessionId: String, anchorMessageId: String, payload: StoryStageMediaPayload,
    ): StoryStageMediaPayload = db.runInDatabaseTransaction {
        val room = room(sessionId)
        require(payload.id.isNotBlank()) { "舞台媒体标识不能为空" }
        val old = artifacts.getArtifacts(sessionId, StoryArtifactKind.STAGE_MEDIA.name).firstOrNull { it.itemKey == payload.id }
        val previous = old?.let { StoryStageMediaCodec.decode(it.payloadJson) }
        require(room.studioSessionId == payload.studioSessionId || previous?.studioSessionId == payload.studioSessionId) {
            "舞台媒体必须来自房间画室"
        }
        val now = clock()
        val saved = payload.copy(
            mediaPath = payload.mediaPath?.let(::workspaceVirtualPath),
            posterPath = payload.posterPath?.let(::workspaceVirtualPath),
            createdAt = previous?.createdAt ?: payload.createdAt.takeIf { it > 0 } ?: now,
            updatedAt = now,
        )
        putStudioArtifact(sessionId, anchorMessageId, StoryArtifactKind.STAGE_MEDIA, saved.id,
            StoryStageMediaCodec.encode(saved), saved.createdAt)
        saved
    }

    suspend fun selectStageMediaCandidate(sessionId: String, mediaId: String): StoryStageMediaPayload = db.runInDatabaseTransaction {
        val rows = artifacts.getArtifacts(sessionId, StoryArtifactKind.STAGE_MEDIA.name)
        val target = requireNotNull(rows.firstOrNull { it.itemKey == mediaId }) { "舞台媒体不存在" }
        val anchor = visibleMessage(sessionId, target.anchorMessageId, currentViewer(room(sessionId)))
        requireStudioArtifactVisible(sessionId, target)
        val selected = requireNotNull(StoryStageMediaCodec.decode(target.payloadJson)) { "舞台媒体数据无效" }
        val now = clock()
        for (row in rows.filter { it.anchorMessageId == anchor.id }) {
            requireStudioArtifactVisible(sessionId, row)
            val payload = StoryStageMediaCodec.decode(row.payloadJson) ?: continue
            val isSelected = row.id == target.id
            if (payload.selected != isSelected) updateStudioArtifact(row,
                StoryStageMediaCodec.encode(payload.copy(selected = isSelected, updatedAt = now)))
        }
        selected.copy(selected = true, updatedAt = if (selected.selected) selected.updatedAt else now)
    }

    suspend fun deleteStageMediaArtifact(sessionId: String, mediaId: String): Int = db.runInDatabaseTransaction {
        val row = artifacts.getArtifacts(sessionId, StoryArtifactKind.STAGE_MEDIA.name).firstOrNull { it.itemKey == mediaId }
            ?: return@runInDatabaseTransaction 0
        requireStudioArtifactVisible(sessionId, row)
        artifacts.deleteArtifact(sessionId, row.id)
    }

    suspend fun upsertMediaSuggestionArtifact(
        sessionId: String, anchorMessageId: String, payload: StoryMediaSuggestionPayload,
    ): StoryMediaSuggestionPayload = db.runInDatabaseTransaction {
        require(payload.id.isNotBlank()) { "主持人建议标识不能为空" }
        val previous = artifacts.getArtifacts(sessionId, StoryArtifactKind.MEDIA_SUGGESTION.name)
            .firstOrNull { it.itemKey == payload.id }?.let { StoryMediaSuggestionCodec.decode(it.payloadJson) }
        val saved = payload.copy(createdAt = previous?.createdAt ?: payload.createdAt.takeIf { it > 0 } ?: clock())
        putStudioArtifact(sessionId, anchorMessageId, StoryArtifactKind.MEDIA_SUGGESTION, saved.id,
            StoryMediaSuggestionCodec.encode(saved), saved.createdAt)
        saved
    }

    suspend fun dismissMediaSuggestionArtifact(sessionId: String, suggestionId: String): StoryMediaSuggestionPayload =
        db.runInDatabaseTransaction {
            val row = requireNotNull(artifacts.getArtifacts(sessionId, StoryArtifactKind.MEDIA_SUGGESTION.name)
                .firstOrNull { it.itemKey == suggestionId }) { "主持人建议不存在" }
            val anchor = rooms.getMessage(sessionId, row.anchorMessageId)
            if (anchor?.isPublicSilentHostAnchor() == true) {
                val scope = access.openScope(sessionId, currentViewer(room(sessionId)), StoryReader.Player)
                require(anchor.id in scope.activeAncestorIds && row.visibleToJson == null &&
                    scope.knows(anchor, scope.viewer) && artifacts.getTurnCommit(sessionId, anchor.id) != null) {
                    "主持人建议不在当前可见分支"
                }
            } else requireStudioArtifactVisible(sessionId, row)
            val payload = requireNotNull(StoryMediaSuggestionCodec.decode(row.payloadJson)) { "主持人建议数据无效" }
            payload.copy(dismissed = true).also { updateStudioArtifact(row, StoryMediaSuggestionCodec.encode(it)) }
        }

    internal suspend fun upsertCastProposalArtifact(
        sessionId: String, anchorMessageId: String, payload: StoryCastProposalPayload,
        priorAttemptAnchors: Set<String> = emptySet(),
    ): StoryCastProposalPayload = db.runInDatabaseTransaction {
        require(payload.id.isNotBlank()) { "角色变动提案标识不能为空" }
        val anchor = requireNotNull(rooms.getMessage(sessionId, anchorMessageId)) { "角色变动提案的消息不存在或跨房间" }
        require(anchor.visibleToJson == null) { "角色变动提案须锚定公开消息" }
        val previous = getCastProposalArtifact(sessionId, payload.id)
        if (previous?.first?.anchorMessageId != anchorMessageId) {
            val runId = artifacts.getTurnCommit(sessionId, anchorMessageId)?.runId
            val sameRunAnchors = runId?.let { artifacts.getRunCommits(sessionId, it).mapTo(hashSetOf()) { commit -> commit.messageId } }
                .orEmpty() + anchorMessageId
            val duplicate = artifacts.getArtifacts(sessionId, StoryArtifactKind.CAST_PROPOSAL.name).asSequence()
                .filter { it.anchorMessageId in sameRunAnchors || it.anchorMessageId in priorAttemptAnchors }
                .mapNotNull { row ->
                    StoryCastProposalCodec.decode(row.payloadJson)?.takeIf {
                        row.anchorMessageId in sameRunAnchors || it.status == StoryCastProposalStatus.PENDING
                    }
                }.firstOrNull { it.sameChangeTarget(payload) }
            // 同一运行可在多个公开消息上结算；重试也可能沿同一玩家输入继续。
            if (duplicate != null && (previous == null || previous.second.id == duplicate.id)) {
                return@runInDatabaseTransaction duplicate
            }
        }
        if (previous != null) {
            require(previous.first.anchorMessageId == anchorMessageId) { "角色变动提案不能跨消息移动" }
            if (previous.second.status != StoryCastProposalStatus.PENDING || previous.second.appliedParticipantId != null) {
                return@runInDatabaseTransaction previous.second
            }
        }
        val now = clock()
        val saved = payload.copy(createdAt = previous?.second?.createdAt ?: payload.createdAt.takeIf { it > 0 } ?: now,
            updatedAt = payload.updatedAt.takeIf { it > 0 } ?: now)
        if (previous == null) {
            val id = storyId()
            artifacts.insertArtifact(StoryArtifactEntity(
                id, sessionId, anchorMessageId, StoryArtifactKind.CAST_PROPOSAL.name, "CAST_PROPOSAL", saved.id,
                visibleToJson = null, payloadJson = StoryCastProposalCodec.encode(saved), createdAt = saved.createdAt,
            ), listOf(StoryArtifactSourceEntity(id, sessionId, anchorMessageId, 0)))
        } else {
            updateStudioArtifact(previous.first, StoryCastProposalCodec.encode(saved))
        }
        saved
    }

    internal suspend fun getCastProposalArtifact(
        sessionId: String, proposalId: String,
    ): Pair<StoryArtifactEntity, StoryCastProposalPayload>? {
        val row = artifacts.getArtifacts(sessionId, StoryArtifactKind.CAST_PROPOSAL.name)
            .firstOrNull { it.scopeKey == "CAST_PROPOSAL" && it.itemKey == proposalId } ?: return null
        val payload = StoryCastProposalCodec.decode(row.payloadJson)?.takeIf { it.id == proposalId } ?: return null
        return row to payload
    }

    internal suspend fun requirePendingCastProposal(
        sessionId: String, proposalId: String,
    ): Pair<StoryArtifactEntity, StoryCastProposalPayload> {
        val (row, payload) = requireNotNull(getCastProposalArtifact(sessionId, proposalId)) { "角色变动提案不存在" }
        require(payload.status == StoryCastProposalStatus.PENDING) { "角色变动提案已处理" }
        val scope = access.openScope(sessionId, currentViewer(room(sessionId)), StoryReader.Player)
        val anchor = scope.messagesById[row.anchorMessageId]
        require(anchor != null && anchor.visibleToJson == null && row.visibleToJson == null &&
            scope.knows(anchor, scope.viewer)) { "角色变动提案不在当前可见分支" }
        return row to payload
    }

    internal suspend fun updateCastProposalStatus(
        sessionId: String, proposalId: String, status: StoryCastProposalStatus, appliedParticipantId: String? = null,
    ): StoryCastProposalPayload = db.runInDatabaseTransaction {
        val (row, payload) = requirePendingCastProposal(sessionId, proposalId)
        val now = clock()
        val saved = payload.copy(status = status, appliedParticipantId = appliedParticipantId ?: payload.appliedParticipantId,
            updatedAt = maxOf(now, payload.updatedAt + 1))
        updateStudioArtifact(row, StoryCastProposalCodec.encode(saved))
        val room = room(sessionId)
        check(rooms.updateRoom(room.copy(updatedAt = maxOf(room.updatedAt, now))) == 1)
        saved
    }

    private suspend fun putStudioArtifact(
        sessionId: String, anchorMessageId: String, kind: StoryArtifactKind, itemId: String, payload: String, createdAt: Long,
    ) {
        // 后台任务回执可能在用户切换视角后到达，继续沿用锚点的持久化可见范围。
        val anchor = requireNotNull(rooms.getMessage(sessionId, anchorMessageId)) { "舞台产物的消息不存在或跨房间" }
        val previous = artifacts.getArtifacts(sessionId, kind.name).firstOrNull { it.itemKey == itemId }
        if (previous != null) {
            require(previous.anchorMessageId == anchorMessageId) { "舞台产物不能跨消息移动" }
            updateStudioArtifact(previous, payload)
        } else {
            artifacts.insertArtifact(StoryArtifactEntity(
                storyId(), sessionId, anchorMessageId, kind.name, "STUDIO", itemId,
                visibleToJson = anchor.visibleToJson, payloadJson = payload, createdAt = createdAt,
            ))
        }
    }

    private suspend fun requireStudioArtifactVisible(sessionId: String, row: StoryArtifactEntity) {
        val viewer = currentViewer(room(sessionId))
        val scope = access.openScope(sessionId, viewer, StoryReader.Player)
        visibleMessage(scope, row.anchorMessageId)
        require(scope.access.isVisibleToReader(row.visibleToJson, viewer)) { "当前视角不可操作该舞台产物" }
    }

    private suspend fun updateStudioArtifact(row: StoryArtifactEntity, payload: String) {
        db.executeBoundSql(
            "UPDATE story_artifacts SET payload_json = ? WHERE session_id = ? AND id = ? AND kind = ?",
            arrayOf(payload, row.sessionId, row.id, row.kind),
        )
    }

    suspend fun editStateRule(sessionId: String, viewer: StoryReader, edit: (StoryStateBoardEnvelope) -> StoryStateBoardEnvelope): StoryStateBoardVersionEntity = db.runInDatabaseTransaction {
        require(viewer == StoryReader.Director) { "微规则管理仅允许导演模式" }
        val scope = access.openScope(sessionId, viewer, StoryReader.Player)
        val before = boardFor(scope)
        val after = edit(before)
        StoryStateRuleEngine.requireValidRules(after)
        saveManualBoard(scope, after.copy(revision = Math.addExact(before.revision, 1),
            commitMeta = StoryStateBoardHistory.commitMeta(before, after, StoryStateCommitType.HOST_SETTLEMENT)), independentAnchor = true)
    }

    suspend fun updateRelations(sessionId: String, update: StoryRelationUpdate, viewer: StoryReader) = db.runInDatabaseTransaction {
        require(viewer == StoryReader.Director || viewer == StoryReader.Player) { "关系管理仅允许玩家或导演" }
        val scope = access.openScope(sessionId, viewer, StoryReader.Player)
        require(!scope.room.spoilerLocked) { "防剧透锁定时不能手动修改关系" }
        val legal = scope.participants.values.filter { it.kind == "CHARACTER" && !it.snapshot().retired }.mapTo(hashSetOf()) { it.id } + "PLAYER"
        require(update.upsert.isNotEmpty() || update.remove.isNotEmpty()) { "关系变更不能为空" }
        update.upsert.forEach { edge ->
            require(edge.attitude in -100..100 && edge.fromId in legal && edge.toId in legal)
            edge.normalized()
        }
        update.remove.forEach { require(it.fromId in legal && it.toId in legal && it.fromId != it.toId) }
        val service = StoryRelationService(db, clock)
        if (viewer != StoryReader.Director) {
            require(update.upsert.none { it.visibility in setOf(StoryStateFieldVisibility.GM_ONLY, StoryStateFieldVisibility.ACTOR_SECRET) }) { "无权写入私密关系" }
            // 根据原始快照核验方向，防止覆盖或删除玩家看不到的旧边。
            val previous = artifacts.getArtifacts(sessionId, StoryArtifactKind.RELATION_SNAPSHOT.name)
                .filter { it.anchorMessageId in scope.activeAncestorIds }
                .maxByOrNull { scope.chainOrder.getValue(it.anchorMessageId) }
                ?.let { storySnapshotJson.decodeFromString<StoryRelationSnapshotPayload>(it.payloadJson).edges }.orEmpty()
            val touched = update.upsert.map { it.fromId to it.toId } + update.remove.map { it.fromId to it.toId }
            val visible = service.read(scope).mapTo(hashSetOf()) { it.fromId to it.toId }
            require(previous.none { (it.fromId to it.toId) in touched && (it.fromId to it.toId) !in visible }) { "关系不可用或当前视角无权操作" }
        }
        access.requireCurrent(scope, verifyHistory = true)
        preserveRelationBoundaries(scope)
        service.merge(sessionId, requireNotNull(scope.activeHeadMessageId), update)
    }

    private suspend fun rawRelations(scope: StoryScope): StoryRelationSnapshotPayload =
        artifacts.getArtifacts(scope.sessionId, StoryArtifactKind.RELATION_SNAPSHOT.name)
            .filter { it.anchorMessageId in scope.activeAncestorIds }
            .maxByOrNull { scope.chainOrder.getValue(it.anchorMessageId) }
            ?.let { storySnapshotJson.decodeFromString<StoryRelationSnapshotPayload>(it.payloadJson) }
            ?: StoryRelationSnapshotPayload()

    /** 当前头仍可直接合并；已有子分支先冻结继承值，避免追溯改写历史。 */
    private suspend fun preserveRelationBoundaries(scope: StoryScope) {
        val head = requireNotNull(scope.activeChain.lastOrNull()) { "房间缺少关系锚点" }
        val before = rawRelations(scope)
        if (head.parentMessageId == null && initialRelationBaseline(db, scope.sessionId, head.id) == null) {
            val id = storyId()
            artifacts.insertArtifact(StoryArtifactEntity(id, scope.sessionId, head.id, StoryArtifactKind.STATE.name,
                "INITIAL_RELATION_BASELINE", "baseline", visibleToJson = "[\"GM\"]",
                payloadJson = storySnapshotJson.encodeToString(before), createdAt = clock()),
                listOf(StoryArtifactSourceEntity(id, scope.sessionId, head.id, 0)))
        }
        val snapshots = artifacts.getArtifacts(scope.sessionId, StoryArtifactKind.RELATION_SNAPSHOT.name)
            .associateBy { it.anchorMessageId }
        val children = rooms.getMessages(scope.sessionId).groupBy { it.parentMessageId }
        val pending = ArrayDeque<Pair<MessageEntity, StoryRelationSnapshotPayload>>()
        children[head.id].orEmpty().forEach { pending.addLast(it to before) }
        val visited = hashSetOf(head.id)
        while (pending.isNotEmpty()) {
            val (message, inherited) = pending.removeFirst()
            check(visited.add(message.id)) { "剧场关系分支存在循环" }
            val existing = snapshots[message.id]
            val frozen = existing?.let { storySnapshotJson.decodeFromString<StoryRelationSnapshotPayload>(it.payloadJson) } ?: inherited
            if (existing == null) artifacts.insertArtifact(StoryArtifactEntity(storyId(), scope.sessionId, message.id,
                StoryArtifactKind.RELATION_SNAPSHOT.name, "RELATIONS", "snapshot",
                payloadJson = storySnapshotJson.encodeToString(frozen), createdAt = clock()))
            // 私聊锚点可能对某个读者不可见，后代也保留快照，避免越过边界读取被改写的祖先。
            children[message.id].orEmpty().forEach { pending.addLast(it to frozen) }
        }
    }

    suspend fun listChapterBookmarks(sessionId: String, viewer: StoryReader): List<StoryChapterBookmarkItem> = db.runInDatabaseTransaction {
        val scope = access.openScope(sessionId, viewer, StoryReader.Player)
        if (scope.room.spoilerLocked) return@runInDatabaseTransaction emptyList()
        artifacts.getArtifacts(sessionId, StoryArtifactKind.CHAPTER_BOOKMARK.name).mapNotNull { row ->
            val anchor = rooms.getMessage(sessionId, row.anchorMessageId) ?: return@mapNotNull null
            if (!isVisible(scope, anchor) || !scope.access.isVisibleToReader(row.visibleToJson, viewer)) return@mapNotNull null
            val payload = runCatching { storySnapshotJson.decodeFromString<StoryChapterBookmarkPayload>(row.payloadJson) }.getOrNull()
                ?: return@mapNotNull null
            row.toChapterBookmark(payload, scope.activeAncestorIds, scope.activeHeadMessageId)
        }
    }

    suspend fun latestRuleSummary(scope: StoryScope): String {
        require(scope.speaker == StoryReader.Gm)
        val backstage = access.withSpeaker(scope, StoryReader.Gm, listOf("GM"))
        return StoryArtifactStore(db, clock).read<String>(backstage, StoryArtifactKind.STATE, "STATE_RULE_RECEIPT")
            .maxWithOrNull(compareBy<ProjectedArtifact<String>> { scope.chainOrder[it.row.anchorMessageId] ?: -1 }
                .thenBy { it.row.createdAt })?.payload.orEmpty()
    }

    suspend fun createChapterBookmark(
        sessionId: String, anchorMessageId: String, title: String, note: String? = null, createdBy: String = "USER",
    ): StoryChapterBookmarkItem = db.runInDatabaseTransaction {
        val room = room(sessionId)
        val viewer = currentViewer(room)
        val anchor = visibleMessage(sessionId, anchorMessageId, viewer)
        val payload = StoryChapterBookmarkPayload(
            bookmarkTitle(title), bookmarkNote(note), createdBy.trim().also {
                require(it.length in 1..80) { "存档点创建者须为 1～80 字" }
            }, room.playerSnapshot().scenario, anchor.content.take(180),
            relationSnapshot = rawRelations(scopeAtMessage(access.openScope(sessionId, viewer, StoryReader.Player), anchor)),
        )
        val id = storyId()
        val row = StoryArtifactEntity(id, sessionId, anchor.id, StoryArtifactKind.CHAPTER_BOOKMARK.name,
            "BOOKMARK", id, visibleToJson = anchor.visibleToJson,
            payloadJson = storySnapshotJson.encodeToString(payload), createdAt = clock())
        artifacts.insertArtifact(row)
        bumpBookmarkPolicy(room)
        val scope = access.openScope(sessionId, viewer, StoryReader.Player)
        row.toChapterBookmark(payload, scope.activeAncestorIds, scope.activeHeadMessageId)
    }

    suspend fun renameChapterBookmark(
        sessionId: String, bookmarkId: String, title: String, note: String? = null,
    ): Unit = db.runInDatabaseTransaction {
        val room = room(sessionId)
        val row = requireBookmark(sessionId, bookmarkId)
        visibleMessage(sessionId, row.anchorMessageId, currentViewer(room))
        val payload = storySnapshotJson.decodeFromString<StoryChapterBookmarkPayload>(row.payloadJson)
            .copy(title = bookmarkTitle(title), note = bookmarkNote(note))
        check(artifacts.updateUserArtifactPayload(sessionId, bookmarkId, storySnapshotJson.encodeToString(payload)) == 1)
        bumpBookmarkPolicy(room)
    }

    suspend fun deleteChapterBookmark(sessionId: String, bookmarkId: String): Unit = db.runInDatabaseTransaction {
        val room = room(sessionId)
        val row = requireBookmark(sessionId, bookmarkId)
        visibleMessage(sessionId, row.anchorMessageId, currentViewer(room))
        check(artifacts.deleteArtifact(sessionId, row.id) == 1)
        bumpBookmarkPolicy(room)
    }

    suspend fun restoreChapterBookmark(sessionId: String, bookmarkId: String): Unit = db.runInDatabaseTransaction {
        room(sessionId)
        check(!isRoomBusy(sessionId)) { "剧场运行中，不能恢复章节存档点" }
        val row = requireBookmark(sessionId, bookmarkId)
        val payload = storySnapshotJson.decodeFromString<StoryChapterBookmarkPayload>(row.payloadJson)
        // 切头沿用完整分支、同步回合和访问控制校验；剧本机密只在持久层恢复。
        switchHead(sessionId, row.anchorMessageId)
        payload.relationSnapshot?.let { snapshot ->
            val scope = access.openScope(sessionId, currentViewer(room(sessionId)), StoryReader.Player)
            val before = rawRelations(scope)
            if (before != snapshot) {
                preserveRelationBoundaries(scope)
                StoryRelationService(db, clock).merge(sessionId, row.anchorMessageId,
                    StoryRelationUpdate(snapshot.edges, before.edges.map { StoryRelationKey(it.fromId, it.toId) }))
            }
        }
        val switched = room(sessionId)
        val player = switched.playerSnapshot().copy(scenario = payload.scenarioSnapshot)
        check(rooms.updateRoom(switched.copy(
            playerSnapshotJson = storySnapshotJson.encodeToString(player),
            policyRevision = Math.addExact(switched.policyRevision, 1), updatedAt = clock(),
        )) == 1)
    }

    private suspend fun requireBookmark(sessionId: String, bookmarkId: String): StoryArtifactEntity =
        requireNotNull(artifacts.getArtifact(sessionId, bookmarkId)?.takeIf {
            it.kind == StoryArtifactKind.CHAPTER_BOOKMARK.name && rooms.getMessage(sessionId, it.anchorMessageId) != null
        }) { "章节存档点不存在或不属于当前房间" }

    private fun currentViewer(room: StoryRoomEntity): StoryReader =
        if (room.perspectiveMode == "DIRECTOR" && room.allowsDirector()) StoryReader.Director else StoryReader.Player

    private suspend fun bumpBookmarkPolicy(room: StoryRoomEntity) {
        check(rooms.updateRoom(room.copy(policyRevision = Math.addExact(room.policyRevision, 1), updatedAt = clock())) == 1)
    }

    private fun bookmarkTitle(value: String) = value.trim().also {
        require(it.length in 1..120) { "章节标题须为 1～120 字" }
    }

    private fun bookmarkNote(value: String?) = value?.trim()?.takeIf(String::isNotEmpty)?.also {
        require(it.length <= 1000) { "章节备注最多 1000 字" }
    }

    suspend fun acquire(
        sessionId: String, key: String, kind: String, target: String?, validate: suspend () -> Unit = {},
    ) = db.runInDatabaseTransaction {
        rooms.getRunByRequestKey(sessionId, key)?.let { return@runInDatabaseTransaction Reservation(it, false) }
        val room = room(sessionId)
        if (rooms.getActiveRuns().isNotEmpty()) throw StoryRunBusyException()
        validate()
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

    suspend fun recover() = db.runInDatabaseTransaction {
        rooms.getActiveRuns().forEach { rooms.updateRun(it.finished("CANCELLED")) }
    }

    suspend fun finish(lease: StoryRunEntity, status: String): StoryRunEntity = db.runInDatabaseTransaction {
        val persisted = rooms.getRun(lease.sessionId, lease.id)
        if (persisted != null && persisted.ownedBy(lease)) {
            persisted.finished(status).also { check(rooms.updateRun(it) == 1) }
        } else persisted ?: lease.finished(status)
    }

    suspend fun room(sessionId: String): StoryRoomEntity =
        checkNotNull(rooms.getRoom(sessionId)) { "剧场房间不存在" }

    /** 只在新步骤开始前接纳策略更新，生成期间的更新由提交围栏拒绝。 */
    suspend fun prepare(lease: StoryRunEntity, acceptNewPolicy: Boolean): StoryRunEntity = db.runInDatabaseTransaction {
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
        return access.onBranch(scope, chain, cast)
    }

    suspend fun scopeAtMessage(scope: StoryScope, target: MessageEntity): StoryScope {
        if (target.id in scope.activeAncestorIds) return scopeFromParent(scope, target.id)
        val chain = ancestry(target)
        return access.onBranch(scope, chain, castForBranch(scope.sessionId, chain, scope.storedParticipants.values.toList()))
    }

    suspend fun visibleMessage(sessionId: String, messageId: String, viewer: StoryReader): MessageEntity =
        visibleMessage(access.openScope(sessionId, viewer, StoryReader.Player), messageId)

    private suspend fun visibleMessage(scope: StoryScope, messageId: String): MessageEntity {
        val target = rooms.getMessage(scope.sessionId, messageId)
        require(target != null && isVisible(scope, target)) { "剧场消息不存在或当前视角不可操作" }
        return target
    }

    private suspend fun isVisible(scope: StoryScope, message: MessageEntity): Boolean =
        (message.storyAuthorKind != "GM" || message.content.isNotBlank()) && scope.access.isVisibleToReader(message.visibleToJson, scope.viewer) &&
            scopeAtMessage(scope, message).knows(message, scope.viewer)

    suspend fun syncTarget(sessionId: String, messageId: String, viewer: StoryReader): List<MessageEntity> {
        val scope = access.openScope(sessionId, viewer, StoryReader.Player)
        val target = visibleMessage(scope, messageId)
        val group = StorySyncGroups(rooms.getMessages(sessionId)).requireComplete(target)
        if (group != null) {
            requireSyncMutationAccess(scope, group)
            requireNonInitial(group.root)
            return group.messages
        }
        require(target.storyAuthorKind == "PLAYER") { "仅可操作同步回合或玩家消息" }
        requireNonInitial(target)
        return listOf(target)
    }

    suspend fun matchesCommittedSyncInput(
        run: StoryRunEntity, base: StoryScope, actions: List<StorySyncActionInput>,
    ): Boolean {
        if (run.kind !in syncStoryRunKinds) return false
        val inputs = artifacts.getRunCommits(run.sessionId, run.id).mapNotNull { commit ->
            rooms.getMessage(run.sessionId, commit.messageId)?.takeIf { StorySyncTurnCodec.isTagged(it.turnContext) }
        }
        if (inputs.isEmpty()) return false
        val group = StorySyncGroups(inputs).requireComplete(inputs.first())
        val hostId = base.storedParticipants.values.singleOrNull { it.kind == "GM" }?.id
        require(group != null && group.messages.size == actions.size &&
            group.messages.zip(actions).all { (row, action) ->
                val content = if (action.channel == StorySyncActionChannel.NARRATOR) action.content else action.content.trim()
                val audience = action.audience?.map { if (it == hostId) "GM" else it }?.plus("PLAYER")
                val meta = StorySyncTurnCodec.decode(row.turnContext)
                val expanded = action.shouldExpand(audience)
                row.syncChannel == action.channel && (meta?.sourceIntent != null) == expanded &&
                    (meta?.sourceIntent ?: row.content) == content &&
                    row.visibleToJson == base.access.encode(audience) &&
                    meta?.settleWorldEffects == action.settleWorldEffects
            }) { "请求标识已用于其他同步内容" }
        return true
    }

    suspend fun requireSyncBoundary(scope: StoryScope) {
        val head = scope.activeChain.lastOrNull() ?: return
        if (!StorySyncTurnCodec.isTagged(head.turnContext)) return
        val group = StorySyncGroups(rooms.getMessages(scope.sessionId)).requireComplete(head)
        require(head.id == group?.tail?.id) { "同步回合分支数据无效" }
    }

    private suspend fun requireSyncMutationAccess(scope: StoryScope, group: StorySyncGroup) {
        // 局部视角统一使用只读权限，控件状态与操作结果均不暴露其它轨道。
        require(scope.viewer in setOf(StoryReader.Player, StoryReader.Director) &&
            group.messages.all { isVisible(scope, it) }) { "剧场消息不存在或当前视角不可操作" }
    }

    suspend fun projectRun(run: StoryRunEntity, viewer: StoryReader): StoryRunEntity = db.runInDatabaseTransaction {
        val base = run.baseMessageId ?: return@runInDatabaseTransaction run
        try {
            visibleMessage(run.sessionId, base, viewer)
            run
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: IllegalArgumentException) {
            run.copy(baseMessageId = null)
        }
    }

    suspend fun requireNonInitial(message: MessageEntity) {
        require(!message.isManualStateAnchor()) { "请在导演模式管理状态字段" }
        require(message.parentMessageId != null &&
            artifacts.getStateVersion(message.sessionId, message.id)?.source != "INITIAL") { "开场锚点不可修改" }
    }

    suspend fun editedMessage(target: MessageEntity, content: String): Pair<MessageEntity, StoryScope> {
        require(content.isNotBlank()) { "剧场消息不能为空" }
        requireNonInitial(target)
        require(!StorySyncTurnCodec.isSyncMessage(target.turnContext)) { "请使用同步回合编辑" }
        require(target.storyAuthorKind in editableStoryAuthors) { "当前消息类型不可编辑" }
        val parent = checkNotNull(rooms.getMessage(target.sessionId, checkNotNull(target.parentMessageId)))
        val base = access.openScope(target.sessionId, StoryReader.Player, StoryReader.Player)
        val branch = scopeAtMessage(base, parent)
        return MessageEntity(
            storyId(), target.sessionId, target.role, content, status = "completed",
            parentMessageId = parent.id, createdAt = clock(), storyAuthorKind = target.storyAuthorKind,
            storyParticipantId = target.storyParticipantId, visibleToJson = target.visibleToJson,
            turnContext = target.turnContext.takeIf(StorySyncTurnCodec::isReply),
        ) to branch
    }

    suspend fun editMessage(
        sessionId: String, messageId: String, content: String, viewer: StoryReader,
    ): Pair<MessageEntity, StoryRoomEntity> = db.runInDatabaseTransaction {
        val target = visibleMessage(sessionId, messageId, viewer)
        val (message, branch) = editedMessage(target, content)
        rooms.insertMessage(message)
        savePresenceSnapshot(message, branch.participants.values, editedFrom = target.id)
        saveBranchCast(branch.storedParticipants, branch.participants.values, message.createdAt)
        message to moveHead(branch.room, message)
    }

    suspend fun deleteMessage(sessionId: String, messageId: String, viewer: StoryReader): StoryMessageDeleteResult =
        db.runInDatabaseTransaction {
            val scope = access.openScope(sessionId, viewer, StoryReader.Player)
            val selected = visibleMessage(scope, messageId)
            val all = rooms.getMessages(sessionId)
            val groups = StorySyncGroups(all)
            val group = groups.requireComplete(selected)
            if (group != null) requireSyncMutationAccess(scope, group)
            val target = group?.root ?: selected
            requireNonInitial(target)
            val room = scope.room
            val subtree = rooms.getSubtreeIds(sessionId, target.id).toHashSet()
            val affectedGroups = all.asSequence().filter { it.id in subtree }
                .mapNotNull(groups::requireComplete).distinctBy { it.id }
            for (affected in affectedGroups) requireSyncMutationAccess(scope, affected)
            require(artifacts.getStateVersions(sessionId).none { it.source == "INITIAL" && it.anchorMessageId in subtree }) {
                "开场锚点不可修改"
            }
            val retreat = room.activeHeadMessageId in subtree
            val tip = (if (retreat) target.parentMessageId else room.activeHeadMessageId)
                ?.let { checkNotNull(rooms.getMessage(sessionId, it)) }
            if (retreat) restoreCastAfterHeadRetreat(sessionId, tip)
            // 先查源再级联，避免仍锚定存活节点的摘要失去来源后被误用。
            artifacts.deleteDerivedArtifactsForSubtree(sessionId, target.id)
            val visibleTip = tip?.id?.takeIf { isVisible(scope, tip) }
            val next = moveHead(room, tip)
            check(rooms.deleteMessage(sessionId, target.id) == 1)
            StoryMessageDeleteResult(visibleTip, next.headRevision)
        }

    /** 调用方在删除子树的事务中，将席位投影到仍然存活的活跃链。 */
    suspend fun restoreCastAfterHeadRetreat(sessionId: String, tip: MessageEntity?) {
        val cast = rooms.getParticipants(sessionId)
        val branch = castForBranch(sessionId, tip?.let { ancestry(it) }.orEmpty(), cast)
        saveBranchCast(cast.associateBy { it.id }, branch, clock())
    }

    suspend fun boardFor(scope: StoryScope): StoryStateBoardEnvelope {
        val versions = artifacts.getStateVersions(scope.sessionId)
        return restoreBoardWithRules(scope, versions)
    }

    private fun restoreBoardWithRules(scope: StoryScope, versions: List<StoryStateBoardVersionEntity>): StoryStateBoardEnvelope {
        val byAnchor = versions.associateBy { it.anchorMessageId }
        val ruleVersion = scope.activeChain.asReversed().firstNotNullOfOrNull { message ->
            if (message.visibleToJson != null || message.id in scope.excludedStageMessageIds) null
            else byAnchor[message.id]?.decodeBoard()
        }
        return StoryStateBoardHistory.restore(scope, versions).copy(rules = ruleVersion?.rules.orEmpty())
    }

    suspend fun requireFresh(
        lease: StoryRunEntity, scope: StoryScope, replacement: MessageEntity?,
        verifyExternalEvidence: suspend () -> Unit = {},
    ) = db.runInDatabaseTransaction {
        checked(lease)
        verifyScope(scope, replacement)
        verifyExternalEvidence()
    }

    private suspend fun verifyScope(scope: StoryScope, replacement: MessageEntity?) {
        access.requireCurrent(scope, verifyHistory = true)
        if (rooms.getParticipants(scope.sessionId).associateBy { it.id } != scope.storedParticipants) {
            throw StoryRunStale("剧场席位或授权已变化")
        }
        if (replacement != null && rooms.getMessage(scope.sessionId, replacement.id) != replacement) {
            throw StoryRunStale("待重说的发言已变化")
        }
    }

    suspend fun commitSyncInputs(
        lease: StoryRunEntity, messages: List<MessageEntity>, scope: StoryScope,
    ): StoryRunEntity = db.runInDatabaseTransaction {
        val persisted = checked(lease)
        verifyScope(scope, replacement = null)
        val room = scope.room
        val first = messages.first()
        check(first.parentMessageId == scope.activeHeadMessageId)
        val present = scope.participants.values.filter { it.isAvailable() }
        for ((index, message) in messages.withIndex()) {
            rooms.insertMessage(message)
            artifacts.insertArtifact(message.presenceSnapshot(present))
            artifacts.insertTurnCommit(StoryTurnCommitEntity(
                message.id, message.sessionId, lease.id, persisted.committedSteps + index,
                null, null, message.createdAt,
            ))
        }
        if (first.parentMessageId != room.activeHeadMessageId) {
            saveBranchCast(scope.storedParticipants, scope.participants.values, first.createdAt)
        }
        val tail = messages.last()
        val next = moveHead(room, tail)
        persisted.copy(
            expectedHeadRevision = next.headRevision,
            committedSteps = persisted.committedSteps + messages.size,
            updatedAt = next.updatedAt,
        ).also {
            check(rooms.updateRun(it) == 1)
            currentCoroutineContext().ensureActive()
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
        settlement: StoryWorldSettlement? = null,
        editedFrom: String? = null,
        triggeringPublicInputs: List<String> = emptyList(),
        verifyExternalEvidence: suspend () -> Unit = {},
    ): StoryRunEntity = db.runInDatabaseTransaction {
        val persisted = checked(lease)
        val room = room(lease.sessionId)
        if (scope != null) verifyScope(scope, replacement)
        val branch = scope?.takeIf { replacement != null || it.activeHeadMessageId != room.activeHeadMessageId }
        if (scope != null) check(message.parentMessageId == scope.activeHeadMessageId)
        if (actor != null) {
            val authorizedSeat = if (branch != null) branch.participants[actor.id]
                else rooms.getParticipants(lease.sessionId).firstOrNull { it.id == actor.id }
            check(authorizedSeat == actor && actor.isAvailable()) { "发言席位已变化" }
        }
        verifyExternalEvidence()
        currentCoroutineContext().ensureActive()
        rooms.insertMessage(message)
        val cast = (scope?.participants?.values ?: rooms.getParticipants(message.sessionId)).toList()
        val changes = buffer?.presenceChanges.orEmpty()
        val captured = if (message.visibleToJson == null && changes.isNotEmpty()) cast + buffer!!.effectiveCast(cast) else cast
        savePresenceSnapshot(message, captured, editedFrom)
        settlement?.let { saveSettlement(message, it) }
        retrievalTrace?.let {
            saveTurnArtifact(message, StoryArtifactKind.RETRIEVAL_TRACE, Json.encodeToString(it))
        }
        if (actor?.kind == "GM" && message.visibleToJson == null && !room.isDirectorParticipation() &&
            room.playerSnapshot().roomConfig.quickChoicesEnabled && !buffer?.quickChoices.isNullOrEmpty()
        ) {
            saveTurnArtifact(message, StoryArtifactKind.QUICK_CHOICES, StoryQuickChoiceCodec.encode(buffer!!.quickChoices))
        }
        // v40 的模型身份固定在消息行，语音模型、音色与步骤身份固定在关联提交行。
        artifacts.insertTurnCommit(StoryTurnCommitEntity(
            message.id, message.sessionId, lease.id, persisted.committedSteps,
            actor?.speechModelId.takeIf { actor?.id == message.storyParticipantId },
            actor?.voiceId.takeIf { actor?.id == message.storyParticipantId }, message.createdAt,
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
                storyId(), message.sessionId, message.id, die.callKey, actor?.kind ?: requireNotNull(message.storyAuthorKind),
                actor?.id ?: message.storyParticipantId, die.inputJson, die.resultJson, die.visibleToJson, message.createdAt,
            ))
        }
        if (buffer != null && (replacement != null || buffer.board != buffer.initialBoard)) {
            if (buffer.crossLaneHostSettlement) {
                check(actor?.kind == "GM" && scope?.speaker == StoryReader.Gm && scope.outputAudience == null &&
                    message.visibleToJson == null && message.storyAuthorKind in setOf("GM", "NARRATOR")) {
                    "跨域状态变更须由幕后主持结算提交"
                }
            }
            val before = if (scope == null || scope.excludedStageMessageIds.isEmpty()) buffer.initialBoard
                else boardFor(access.excludingStageMessages(scope, emptySet()))
            val board = if (scope == null || scope.excludedStageMessageIds.isEmpty()) buffer.board
                else StoryStateBoardHistory.mergeTrackChanges(before, buffer.initialBoard, buffer.board).copy(rules = buffer.board.rules)
            val type = when {
                message.visibleToJson != null -> StoryStateCommitType.PRIVATE_TURN
                buffer.crossLaneHostSettlement -> StoryStateCommitType.HOST_SETTLEMENT
                else -> StoryStateCommitType.PUBLIC_TURN
            }
            val meta = StoryStateBoardHistory.commitMeta(before, board, type)
            artifacts.insertStateVersion(StoryStateBoardVersionEntity(
                storyId(), message.sessionId, message.id, "TURN",
                storySnapshotJson.encodeToString(board.copy(commitMeta = meta)), message.createdAt,
            ))
        }
        if (branch != null) saveBranchCast(branch.storedParticipants, branch.participants.values, message.createdAt)
        val nextRoom = if (changes.isEmpty()) room else {
            applyPresenceChanges(message, actor, changes)
            if (room.playerSnapshot().roomConfig.presenceIsolationEnabled && triggeringPublicInputs.isNotEmpty()) {
                val entrants = changes.asSequence().filter { it.present }.map { it.participantId }
                    .filter { scope?.participants?.get(it)?.presence == "ABSENT" }.toSet()
                if (entrants.isNotEmpty()) addTriggerWitnesses(checkNotNull(scope), message.id, triggeringPublicInputs, entrants)
            }
            room.copy(policyRevision = Math.addExact(room.policyRevision, 1))
        }
        var next = moveHead(nextRoom, message)
        if (buffer != null && buffer.relationUpdates.isNotEmpty()) {
            check(actor?.kind == "GM" && scope?.speaker == StoryReader.Gm && scope.outputAudience == null && message.visibleToJson == null)
            for (update in buffer.relationUpdates) StoryRelationService(db, clock).merge(message.sessionId, message.id, update)
            next = room(message.sessionId)
        }
        if (buffer?.ruleReceiptRequired == true) {
            check(buffer!!.crossLaneHostSettlement && actor?.kind == "GM" && message.visibleToJson == null)
            val id = storyId()
            artifacts.insertArtifact(StoryArtifactEntity(id, message.sessionId, message.id, StoryArtifactKind.STATE.name,
                "STATE_RULE_RECEIPT", "summary", visibleToJson = "[\"GM\"]",
                payloadJson = Json.encodeToString(ArtifactEnvelope(listOf(message.stamp()), buffer.ruleGmSummary)), createdAt = message.createdAt),
                listOf(StoryArtifactSourceEntity(id, message.sessionId, message.id, 0)))
        }
        if (buffer != null && (buffer.mediaSuggestion != null || buffer.activeSceneBindingId != null)) {
            check(actor?.kind == "GM" && scope?.speaker == StoryReader.Gm &&
                scope.outputAudience == null && message.visibleToJson == null)
            val scenes = db.storySceneAssetDao().listRoomScenes(lease.sessionId).associateBy { it.id }
            buffer.mediaSuggestion?.let { suggestion ->
                check(room.playerSnapshot().roomConfig.studio.triggerMode == StoryStudioTriggerMode.HOST_SUGGEST)
                check(suggestion.sceneBindingId == null || suggestion.sceneBindingId in scenes)
                val present = buffer.effectiveCast(cast).activeCharacterSeats().filter { it.isAvailable() }.mapTo(hashSetOf()) { it.id }
                upsertMediaSuggestionArtifact(lease.sessionId, message.id,
                    suggestion.copy(participantIds = suggestion.participantIds.filter { it in present }))
            }
            buffer.activeSceneBindingId?.let { bindingId ->
                val scene = checkNotNull(scenes[bindingId])
                val view = buffer.activeSceneViewId
                check(view == null || scene.manifest().supportsView(view))
                db.recordStorySceneChange(room, message, StorySceneChangeEvent(bindingId, view, updatedBy = "GM"), message.createdAt)
                check(rooms.updateActiveSceneBindingId(lease.sessionId, bindingId, message.createdAt) == 1)
                next = room(lease.sessionId)
            }
        }
        if (buffer != null && buffer.castProposals.isNotEmpty()) {
            check(actor?.kind == "GM" && scope?.speaker == StoryReader.Gm &&
                scope.outputAudience == null && message.visibleToJson == null)
            check(room.playerSnapshot().roomConfig.hostCastProposalsEnabled)
            val chain = checkNotNull(scope).activeChain
            val lastPublicInput = chain.indexOfLast { it.role == "user" && it.visibleToJson == null }
            val priorAttemptAnchors = if (lastPublicInput < 0) emptySet() else
                chain.drop(lastPublicInput + 1).mapTo(hashSetOf()) { it.id }
            buffer.castProposals.forEach { proposal ->
                upsertCastProposalArtifact(lease.sessionId, message.id, proposal, priorAttemptAnchors)
            }
        }
        persisted.copy(
            expectedHeadRevision = next.headRevision, expectedPolicyRevision = next.policyRevision,
            committedSteps = persisted.committedSteps + 1,
            updatedAt = next.updatedAt,
        ).also {
            check(rooms.updateRun(it) == 1)
            currentCoroutineContext().ensureActive()
        }
    }

    suspend fun worldSettlement(
        sessionId: String, source: MessageEntity, tip: MessageEntity? = null, replyRunId: String? = null,
        resumedRunIds: Set<String> = emptySet(),
    ): StoryWorldSettlement {
        require(!StorySyncTurnCodec.isSyncMessage(source.turnContext)) {
            "同步回合的世界效果须整组处理"
        }
        val sourceCommit = artifacts.getTurnCommit(sessionId, source.id)
        val sourceKind = sourceCommit?.runId?.let { rooms.getRun(sessionId, it)?.kind }
        require(sourceKind !in syncStoryRunKinds) { "同步回合的世界效果须整组处理" }
        val base = access.openScope(sessionId, StoryReader.Player, StoryReader.Player)
        require(source.visibleToJson != null && base.access.isVisibleToReader(source.visibleToJson, StoryReader.Player)) {
            "剧场消息不存在或当前视角不可操作"
        }
        val branch = when {
            tip != null -> scopeAtMessage(base, tip)
            source.id in base.activeAncestorIds -> base
            else -> scopeAtMessage(base, source)
        }
        require(presentGm(branch.participants.values) != null) { "结算需要在场主持人" }
        val audience = base.access.decode(source.visibleToJson)
        fun sharesAudience(message: MessageEntity): Boolean =
            message.visibleToJson != null && base.access.isVisibleToReader(message.visibleToJson, StoryReader.Player) &&
                base.access.decode(message.visibleToJson) == audience

        suspend fun runIdOf(message: MessageEntity): String? =
            if (sharesAudience(message)) artifacts.getTurnCommit(sessionId, message.id)?.runId else null

        suspend fun regenerationTarget(runId: String?): String? =
            runId?.let { rooms.getRun(sessionId, it) }
                ?.takeIf { it.kind == "REGENERATE_PLAYER" }?.targetMessageId

        val index = branch.chainOrder.getValue(source.id)
        val sourceRun = runIdOf(source)
        val nextReplyRun = branch.activeChain.getOrNull(index + 1)
            ?.takeUnless { it.storyAuthorKind == "PLAYER" }?.let { runIdOf(it) }
        val runId = replyRunId ?: if (source.storyAuthorKind == "PLAYER" &&
            regenerationTarget(nextReplyRun) == source.id
        ) nextReplyRun else sourceRun
        val regenerateFrom = regenerationTarget(runId)
        val exchangeRuns = resumedRunIds + listOfNotNull(runId)
        var start = index
        while (start > 0 && branch.activeChain[start].storyAuthorKind != "PLAYER") {
            val previous = branch.activeChain[start - 1]
            val sameRun = runIdOf(previous) in exchangeRuns
            val fromEditedBranch = previous.id == regenerateFrom && previous.storyAuthorKind == "PLAYER" &&
                sharesAudience(previous)
            if (!sameRun && !fromEditedBranch) break
            start--
        }
        var end = index + 1
        while (end < branch.activeChain.size && branch.activeChain[end].storyAuthorKind != "PLAYER" &&
            runIdOf(branch.activeChain[end]) in exchangeRuns) end++
        val exchange = branch.activeChain.subList(start, end)
        val origin = exchange.first().id
        require(artifacts.getArtifacts(sessionId, WORLD_SETTLEMENT_KIND).none { row ->
            if (row.anchorMessageId !in branch.activeAncestorIds || (row.itemKey != origin && replyRunId != null)) false else {
                val sources = artifacts.getArtifactSources(sessionId, row.id).map { it.messageId }
                when {
                    replyRunId == null -> row.itemKey == origin || source.id in sources
                    else -> sources == exchange.map { it.id }
                }
            }
        }) {
            "此私聊已结算世界效果"
        }
        return StoryWorldSettlement(origin, exchange, branch.activeChain.last())
    }

    private suspend fun saveSettlement(message: MessageEntity, settlement: StoryWorldSettlement) {
        check(message.storyAuthorKind == "NARRATOR" && message.role == "assistant" && message.visibleToJson == null)
        val id = storyId()
        artifacts.insertArtifact(StoryArtifactEntity(
            id, message.sessionId, message.id, WORLD_SETTLEMENT_KIND, "INTERNAL",
            settlement.originMessageId, visibleToJson = settlement.artifactAudienceJson, payloadJson = "{}", createdAt = message.createdAt,
        ), settlement.exchange.mapIndexed { index, source ->
            StoryArtifactSourceEntity(id, message.sessionId, source.id, index)
        })
    }

    private suspend fun savePresenceSnapshot(
        message: MessageEntity, cast: Collection<SessionParticipantEntity>, editedFrom: String? = null,
    ) {
        val inherited = if (editedFrom == null) null else artifacts.getWindowArtifacts(
            message.sessionId, StoryArtifactKind.PRESENCE_SNAPSHOT.name, listOf(editedFrom),
        ).firstOrNull()
        val snapshot = message.presenceSnapshot(cast.filter { it.isAvailable() })
        artifacts.insertArtifact(if (inherited == null) snapshot else snapshot.copy(payloadJson = inherited.payloadJson))
    }

    private suspend fun addTriggerWitnesses(
        scope: StoryScope, planningAnchorId: String, inputIds: List<String>, entrants: Set<String>,
    ) {
        // 仅更新调用方标记的本回合公开输入，且必须属于本次规划读取的分支。
        val publicInputs = inputIds.filter { id ->
            val row = scope.messagesById[id] ?: return@filter false
            row.storyAuthorKind in setOf("PLAYER", "NARRATOR") && row.role == "user" && row.visibleToJson == null
        }
        if (publicInputs.isEmpty()) return
        val snapshots = artifacts.getWindowArtifacts(scope.sessionId, StoryArtifactKind.PRESENCE_SNAPSHOT.name, publicInputs)
        for (snapshot in snapshots.filter { it.visibleToJson == null }) {
            val witnesses = StoryPresenceWitnesses.decode(snapshot.payloadJson)
            val added = entrants - witnesses.present
            if (added.isEmpty()) continue
            val updated = witnesses.copy(planning = witnesses.planning + (planningAnchorId to added.toSortedSet()))
            check(artifacts.updatePresenceSnapshot(scope.sessionId, snapshot.id, Json.encodeToString(updated)) == 1)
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
        check(message.visibleToJson == null && actor != null && presentGm(cast)?.id == actor.id &&
            (message.storyAuthorKind == "GM" && message.storyParticipantId == actor.id ||
                message.storyAuthorKind == "NARRATOR" && message.role == "assistant" && message.storyParticipantId == null)) {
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
            val event = StoryPresenceEvent(seat.id, seat.displayName, change.present, note, actor.storyDisplayName)
            artifacts.insertArtifact(StoryArtifactEntity(
                id = eventId, sessionId = message.sessionId, anchorMessageId = message.id,
                kind = "PRESENCE_EVENT",
                scopeKey = if (message.storyAuthorKind == "NARRATOR") STORY_SETTLEMENT_PRESENCE else "PUBLIC",
                itemKey = "presence:${seat.id}",
                payloadJson = event.encodeForBranch(old.presenceRevision), createdAt = message.createdAt,
            ))
        }
    }

    suspend fun switchHead(sessionId: String, targetId: String): StoryRoomEntity =
        switchHead(sessionId, targetId, followBranch = false)

    suspend fun switchToBranch(sessionId: String, targetMessageId: String): StoryRoomEntity =
        switchHead(sessionId, targetMessageId, followBranch = true)

    private suspend fun switchHead(
        sessionId: String, targetId: String, followBranch: Boolean,
    ): StoryRoomEntity = db.runInDatabaseTransaction {
        val room = room(sessionId)
        val viewer = if (room.perspectiveMode == "DIRECTOR" && room.allowsDirector()) StoryReader.Director
            else StoryReader.Player
        val scope = access.openScope(sessionId, viewer, StoryReader.Player)
        val selected = visibleMessage(scope, targetId)
        val all = rooms.getMessagesInInsertionOrder(sessionId)
        val groups = StorySyncGroups(all)
        val group = groups.requireComplete(selected)
        val requiredGroups = mutableSetOf<StorySyncGroup>()
        if (group != null) requiredGroups += group
        if (followBranch) {
            if (StorySyncTurnCodec.isReply(selected.turnContext)) {
                requiredGroups += requireNotNull(groups.replyGroup(selected)) { "剧场消息不存在或当前视角不可操作" }
            }
            val parentId = (group?.root ?: selected).parentMessageId
            val parent = parentId?.let { rooms.getMessage(sessionId, it) }
            if (parent != null && StorySyncTurnCodec.isSyncMessage(parent.turnContext)) {
                requiredGroups += requireNotNull(groups.continuationGroup(parent)) { "剧场消息不存在或当前视角不可操作" }
            }
        }
        for (required in requiredGroups) requireSyncMutationAccess(scope, required)
        val entry = group?.tail ?: selected
        val target = if (followBranch || group != null) {
            val committedHostAnchors = all.filter { it.isPublicSilentHostAnchor() }.map { it.id }
                .chunked(STORY_WINDOW_QUERY_BATCH_SIZE).flatMap { artifacts.getWindowTurnCommits(sessionId, it) }
                .mapTo(hashSetOf()) { it.messageId }
            StoryBranchHeadResolver(scope, groups, all, committedHostAnchors)
                .resolve(entry, preferRecentConversation = followBranch)
        } else entry
        val chain = ancestry(target)
        for ((index, row) in chain.withIndex()) {
            if (followBranch && StorySyncTurnCodec.isReply(row.turnContext)) {
                require(groups.replyGroup(row) != null) { "同步回合分支数据无效" }
            }
            val rowGroup = groups.requireComplete(row) ?: continue
            val meta = checkNotNull(StorySyncTurnCodec.decode(row.turnContext))
            if (row.id != rowGroup.tail.id) {
                require(chain.getOrNull(index + 1)?.id == rowGroup.messages[meta.order + 1].id) {
                    "同步回合分支数据无效"
                }
            }
        }
        val cast = rooms.getParticipants(sessionId)
        val projected = castForBranch(sessionId, chain, cast)
        saveBranchCast(cast.associateBy { it.id }, projected, clock())
        if (followBranch && target.id == room.activeHeadMessageId && target.id != entry.id) {
            return@runInDatabaseTransaction room
        }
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
        val history = if (cast.any { it.kind != "GM" && it.snapshot().presenceBaseline != null }) {
            StoryPresenceHistory(chain, artifacts.getArtifacts(sessionId, "PRESENCE_EVENT"))
        } else null
        val headId = chain.lastOrNull()?.id
        val presenceCast = cast.map { seat ->
            when {
                seat.kind == "GM" && !seat.snapshot().retired -> seat.copy(presence = "PRESENT")
                history != null -> history.projectSeat(seat, headId)
                else -> seat
            }
        }
        if (cast.none { it.kind != "GM" && it.snapshot().archiveBaseline != null }) return presenceCast
        val archiveHistory = StoryCastArchiveHistory(chain, artifacts.getArtifacts(sessionId, StoryArtifactKind.CAST_ARCHIVE_EVENT.name))
        return presenceCast.map { seat ->
            if (seat.kind == "GM") seat else archiveHistory.projectSeat(seat, headId)
        }
    }

    private suspend fun saveBranchCast(
        current: Map<String, SessionParticipantEntity>, projected: Collection<SessionParticipantEntity>, updatedAt: Long,
    ) {
        projected.filter { it != current[it.id] }.forEach { rooms.saveParticipant(it.copy(updatedAt = updatedAt)) }
    }

    suspend fun applyManualBoard(sessionId: String, envelope: StoryStateBoardEnvelope): StoryStateBoardVersionEntity =
        db.runInDatabaseTransaction {
            require(envelope.version == StoryStateBoardEnvelope.VERSION) { "当前状态板版本不受支持" }
            val scope = access.openScope(sessionId, StoryReader.Director, StoryReader.Player)
            fun validateAcl(acl: StoryFieldAcl) {
                require(acl.visibility == StoryVisibility.SECRET || acl.visibleTo == null) { "公开字段不能设置受众" }
                scope.access.encode(acl.visibleTo)
            }
            envelope.shared.fieldAcl.values.forEach(::validateAcl)
            require(envelope.cards.map { it.id }.distinct().size == envelope.cards.size) { "状态卡标识重复" }
            envelope.cards.forEach { card ->
                require(if (card.isPlayerCard()) card.hasPlayerCardLock() else card.ownerId in scope.participants) {
                    "状态卡归属或主角卡权限无效"
                }
                validateAcl(StoryFieldAcl(card.visibility, card.visibleTo))
                card.fieldAcl.values.forEach(::validateAcl)
            }
            val before = boardFor(scope)
            val playerTarget = StoryStateTarget.Card(STORY_PLAYER_CARD_ID)
            val playerAcl = requireNotNull(playerTarget.fieldAcl(StoryStateFieldVisibility.PLAYER_PRIVATE))
            val gmAcl = requireNotNull(playerTarget.fieldAcl(StoryStateFieldVisibility.GM_ONLY))
            val withPlayerAcl = envelope.copy(cards = envelope.cards.map { card ->
                if (!card.hasPlayerCardLock()) return@map card
                val fields = card.board.fields.associate { field ->
                    val acl = card.fieldAcl[field.key] ?: playerAcl
                    require(acl == playerAcl || acl == gmAcl) { "主角卡字段仅支持主角私有或仅主持人可见" }
                    field.key to acl
                }
                card.copy(fieldAcl = fields)
            })
            val proposed = StoryStateBoardHistory.run { withPlayerAcl.withCurrentCast(scope) }
            val board = StoryManualStateFields.applyNarrowing(proposed, before.fieldNarrowing)
            saveManualBoard(scope, board.copy(commitMeta = null, revision = Math.addExact(before.revision, 1)))
        }

    suspend fun moveSharedFieldsToPlayer(
        sessionId: String, fieldIds: List<String>, viewer: StoryReader,
    ): StoryStateBoardVersionEntity = checkNotNull(migrateStateFields(
        sessionId, StoryStateTarget.Shared, fieldIds, StoryStateTarget.Card(STORY_PLAYER_CARD_ID),
        StoryStateFieldVisibility.PLAYER_PRIVATE, viewer, expectedRevision = null, dryRun = false,
    ))

    suspend fun updateManualStateFieldVisibility(
        sessionId: String, sourceTarget: StoryStateTarget, fieldId: String, destTarget: StoryStateTarget,
        visibility: StoryStateFieldVisibility, viewer: StoryReader,
    ): StoryStateBoardVersionEntity {
        checkManualFieldViewer(viewer, directorOnly = true)
        return checkNotNull(migrateStateFields(sessionId, sourceTarget, listOf(fieldId), destTarget,
            visibility, viewer, expectedRevision = null, dryRun = false))
    }

    suspend fun migrateStateFields(
        sessionId: String, source: StoryStateTarget, fieldIds: List<String>, destination: StoryStateTarget,
        visibility: StoryStateFieldVisibility, viewer: StoryReader, expectedRevision: Long?, dryRun: Boolean,
        narrowNpcPublicOnly: Boolean = false,
    ): StoryStateBoardVersionEntity? = db.runInDatabaseTransaction {
        val playerMove = source == StoryStateTarget.Shared && destination == StoryStateTarget.Card(STORY_PLAYER_CARD_ID) &&
            visibility == StoryStateFieldVisibility.PLAYER_PRIVATE
        val npcNarrowing = source.isNpcActorPlayerNarrowing(destination, visibility)
        require(!narrowNpcPublicOnly || npcNarrowing) { "目标状态板不可用" }
        checkManualFieldViewer(viewer, directorOnly = !playerMove && !npcNarrowing)
        val scope = access.openScope(sessionId, viewer, StoryReader.Player)
        require(expectedRevision == null || expectedRevision == scope.room.stateBoardEditRevision()) { "状态板已变化，请重新检查和预览" }
        val versions = artifacts.getStateVersions(sessionId)
        val before = restoreBoardWithRules(scope, versions)
        val edited = when {
            playerMove -> StoryManualStateFields.moveToPlayer(before, fieldIds)
            npcNarrowing && (viewer == StoryReader.Player || narrowNpcPublicOnly) -> {
                requireStateDestination(scope, before, destination)
                StoryManualStateFields.narrowNpcPublicToActorPlayer(before, source, fieldIds)
            }
            else -> {
                require(fieldIds.isNotEmpty() && fieldIds.distinct().size == fieldIds.size) { "请选择不重复的状态字段" }
                requireStateDestination(scope, before, destination)
                fieldIds.fold(before) { board, id ->
                    StoryManualStateFields.changeVisibility(board, source, id, destination, visibility)
                }
            }
        }
        if (dryRun) return@runInDatabaseTransaction null
        saveManualFieldEdit(scope, before, edited, versions, source, fieldIds, destination)
    }

    suspend fun addManualStateField(
        sessionId: String, target: StoryStateTarget, field: StateField, visibility: StoryStateFieldVisibility, viewer: StoryReader,
    ): StoryStateBoardVersionEntity = editManualFields(sessionId, viewer) { scope, board, _ ->
        requireStateDestination(scope, board, target)
        StoryManualStateFields.add(board, target, field, visibility, clock())
    }

    suspend fun updateManualStateField(
        sessionId: String, sourceTarget: StoryStateTarget, fieldId: String, label: String, value: JsonElement,
        unit: String?, destTarget: StoryStateTarget? = null, visibility: StoryStateFieldVisibility? = null, viewer: StoryReader,
        destIndex: Int? = null,
    ): StoryStateBoardVersionEntity = editManualFields(sessionId, viewer, sourceTarget, fieldId, destTarget) { scope, board, _ ->
        if (destTarget != null || visibility != null) requireStateDestination(scope, board, destTarget ?: sourceTarget)
        StoryManualStateFields.update(board, sourceTarget, fieldId, label, value, unit, destTarget, visibility, destIndex, clock())
    }

    suspend fun deleteManualStateField(
        sessionId: String, sourceTarget: StoryStateTarget, fieldId: String, viewer: StoryReader,
    ): StoryStateBoardVersionEntity = editManualFields(sessionId, viewer) { _, board, versions ->
        StoryManualStateFields.remove(board, sourceTarget, fieldId, versions.asSequence().mapNotNull { it.decodeBoard() })
    }

    suspend fun reorderOrMoveManualStateField(
        sessionId: String, sourceTarget: StoryStateTarget, fieldId: String, destTarget: StoryStateTarget,
        targetIndex: Int, visibility: StoryStateFieldVisibility? = null, viewer: StoryReader,
    ): StoryStateBoardVersionEntity = editManualFields(sessionId, viewer, sourceTarget, fieldId, destTarget) { scope, board, _ ->
        requireStateDestination(scope, board, destTarget)
        StoryManualStateFields.reorderOrMove(board, sourceTarget, fieldId, destTarget, targetIndex, visibility)
    }

    private fun requireStateDestination(scope: StoryScope, board: StoryStateBoardEnvelope, target: StoryStateTarget) {
        val owner = StoryManualStateFields.run { board.ownerTarget(target) }
        require(owner !is StoryStateTarget.Card || owner.participantId == STORY_PLAYER_OWNER_ID ||
            scope.participants[owner.participantId]?.let { it.kind == "CHARACTER" && !it.snapshot().retired } == true) {
            "目标须为公共状态板、主角卡或有效角色卡"
        }
    }

    private fun checkManualFieldViewer(viewer: StoryReader, directorOnly: Boolean) {
        require(viewer == StoryReader.Director || (!directorOnly && viewer == StoryReader.Player)) {
            "仅导演模式支持管理状态字段"
        }
    }

    private suspend fun editManualFields(
        sessionId: String, viewer: StoryReader,
        source: StoryStateTarget? = null, id: String? = null, destination: StoryStateTarget? = null,
        edit: (StoryScope, StoryStateBoardEnvelope, List<StoryStateBoardVersionEntity>) -> StoryStateBoardEnvelope,
    ): StoryStateBoardVersionEntity = db.runInDatabaseTransaction {
        checkManualFieldViewer(viewer, directorOnly = true)
        val scope = access.openScope(sessionId, viewer, StoryReader.Player)
        val versions = artifacts.getStateVersions(sessionId)
        val before = restoreBoardWithRules(scope, versions)
        saveManualFieldEdit(scope, before, edit(scope, before, versions), versions, source, listOfNotNull(id), destination)
    }

    private suspend fun saveManualFieldEdit(
        scope: StoryScope, before: StoryStateBoardEnvelope, edited: StoryStateBoardEnvelope,
        versions: List<StoryStateBoardVersionEntity>,
        source: StoryStateTarget?, fieldIds: List<String>, destination: StoryStateTarget?,
    ): StoryStateBoardVersionEntity {
        val moves = if (source != null && destination != null) fieldIds.mapNotNull { id ->
            StoryManualStateFields.describeMove(before, source, id, destination)
        } else emptyList()
        val rules = if (edited.fieldNarrowing != before.fieldNarrowing) {
            val origins = StoryStateBoardHistory.branchFieldMoves(scope, versions)
            StoryManualStateFields.followMoves(edited.fieldNarrowing, origins, reverse = true)
        } else edited.fieldNarrowing
        val meta = StoryStateBoardHistory.commitMeta(before, edited, StoryStateCommitType.MANUAL_MIGRATION)
        return saveManualBoard(scope, edited.copy(
            revision = Math.addExact(before.revision, 1), commitMeta = meta.copy(fieldMoves = moves), fieldNarrowing = rules,
        ), independentAnchor = true)
    }

    private suspend fun saveManualBoard(
        scope: StoryScope, board: StoryStateBoardEnvelope, independentAnchor: Boolean = false,
    ): StoryStateBoardVersionEntity {
        val room = scope.room
        val sessionId = scope.sessionId
        val now = clock()
        val head = scope.activeChain.lastOrNull()
        // 字段编辑使用独立公开锚点，保留同回合原始结算。
        val draftAnchor = head?.storyAuthorKind == "NARRATOR" && head.parentMessageId == null &&
            rooms.getMessages(sessionId).size == 1
        val previous = head?.let { artifacts.getStateVersion(sessionId, it.id) }
        val needsNewAnchor = independentAnchor ||
            (!draftAnchor && (board.commitMeta != null || previous?.decodeBoard()?.commitMeta != null))
        val anchor = if (head == null || head.visibleToJson != null || needsNewAnchor) {
            MessageEntity(storyId(), sessionId, "user", "", status = "completed",
                parentMessageId = head?.id, createdAt = now, storyAuthorKind = "NARRATOR")
                .also { rooms.insertMessage(it) }
        } else head
        val old = previous.takeIf { anchor.id == head?.id }
        val version = StoryStateBoardVersionEntity(old?.id ?: storyId(), sessionId, anchor.id,
            "MANUAL", storySnapshotJson.encodeToString(board), now)
        if (old == null) artifacts.insertStateVersion(version) else check(artifacts.updateStateVersion(version) == 1)
        val revision = if (anchor.id == head?.id) room.headRevision else Math.addExact(room.headRevision, 1)
        val snapshot = room.playerSnapshot()
        val updated = room.copy(
            activeHeadMessageId = anchor.id, headRevision = revision,
            policyRevision = Math.addExact(room.policyRevision, 1), updatedAt = now,
            playerSnapshotJson = storySnapshotJson.encodeToString(snapshot.copy(stateFieldNarrowing = board.fieldNarrowing)),
        )
        check(rooms.updateRoom(updated) == 1)
        check(rooms.updateSessionSummary(sessionId, publicPreview(sessionId, anchor), now) == 1)
        if (scope.viewer == StoryReader.Director) return version
        val projected = projectStoryStateBoard(scope, board)
        fun StoryBoardPartition.visible(
            fields: List<StoryProjectedField>, card: StoryActorStateCard? = null,
        ): StoryBoardPartition {
            val identifiers = fields.mapTo(hashSetOf()) { it.id to it.key }
            val cardAcl = card?.let { StoryFieldAcl(it.visibility, it.visibleTo) } ?: PublicStoryField
            val npcCard = card?.let { scope.participants[it.ownerId]?.kind == "CHARACTER" } == true
            val visible = this.board.fields.filter {
                val acl = acl(it.key).within(cardAcl)
                val permitted = if (npcCard) {
                    card.visibility == StoryVisibility.PUBLIC && (acl == PublicStoryField || acl.isActorPlayer(card.ownerId))
                } else {
                    runCatching { scope.access.isVisibleToReader(acl.audienceJson(scope), StoryReader.Player) }.getOrDefault(false)
                }
                permitted && (stableId(it.key) to displayKey(it.key)) in identifiers
            }
            val used = hashSetOf<String>()
            val keys = visible.associate { field ->
                val physical = StoryStateBoardExecutor.allocateKey(displayKey(field.key), used)
                used += physical
                field.key to physical
            }
            return copy(
                board = this.board.copy(
                    fields = visible.map { it.copy(key = keys.getValue(it.key)) },
                    manualKeys = this.board.manualKeys.mapNotNull(keys::get),
                    manualRevisions = this.board.manualRevisions.mapNotNull { (key, revision) ->
                        keys[key]?.let { it to revision }
                    }.toMap(),
                ),
                fieldAcl = keys.entries.associate { (original, projected) ->
                    val acl = when {
                        card?.hasPlayerCardLock() == true -> requireNotNull(StoryStateTarget.Card(STORY_PLAYER_CARD_ID)
                            .fieldAcl(StoryStateFieldVisibility.PLAYER_PRIVATE))
                        acl(original) == PublicStoryField -> PublicStoryField
                        else -> StoryFieldAcl(StoryVisibility.SECRET, listOf("PLAYER"))
                    }
                    projected to acl
                },
                fieldIds = keys.entries.associate { (original, projected) -> projected to stableId(original) },
                fieldKeys = keys.entries.associate { (original, projected) -> projected to displayKey(original) },
            )
        }
        val cards = projected.cards.map { visible ->
            val original = board.cards.single { it.id == visible.id }
            val safe = if (original.hasPlayerCardLock()) original else original.copy(visibleTo = null)
            safe.withPartition(original.toPartition().visible(visible.partition.fields, original))
        }
        val safeBoard = board.copy(
            shared = board.shared.visible(projected.shared.fields), cards = cards,
            fieldNarrowing = emptyList(), commitMeta = board.commitMeta?.let { StoryStateCommitMeta(it.type, emptyList()) },
        )
        return version.copy(snapshotJson = storySnapshotJson.encodeToString(safeBoard))
    }

    private suspend fun moveHead(room: StoryRoomEntity, message: MessageEntity?): StoryRoomEntity {
        val now = clock()
        val next = room.copy(activeHeadMessageId = message?.id, headRevision = Math.addExact(room.headRevision, 1), updatedAt = now)
        check(rooms.updateRoom(next) == 1)
        check(rooms.updateSessionSummary(room.sessionId, message?.let { publicPreview(room.sessionId, it) }, now) == 1)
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
        val room = rooms.getRoom(lease.sessionId) ?: throw StoryRunStale("剧场房间不存在")
        if (run == null || !run.ownedBy(lease) ||
            run.expectedHeadRevision != lease.expectedHeadRevision ||
            run.expectedPolicyRevision != lease.expectedPolicyRevision ||
            room.headRevision != run.expectedHeadRevision ||
            (checkPolicy && room.policyRevision != run.expectedPolicyRevision)
        ) throw StoryRunStale("剧场分支、授权或运行凭据已变化")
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

internal class StoryRunStale(message: String) : IllegalStateException(message)

internal fun StoryStateBoardVersionEntity.decodeBoard(): StoryStateBoardEnvelope? =
    runCatching { storySnapshotJson.decodeFromString<StoryStateBoardEnvelope>(snapshotJson) }
        .getOrNull()?.takeIf { it.version == StoryStateBoardEnvelope.VERSION }

internal fun StoryRoomEntity.stateBoardEditRevision(): Long = Math.addExact(headRevision, policyRevision)

internal val editableStoryAuthors = setOf("PLAYER", "DIRECTOR", "NARRATOR", "GM", "CHARACTER")

data class StoryMessageDeleteResult(val activeHeadMessageId: String?, val headRevision: Long)

class StoryRunBusyException : IllegalStateException("已有剧场正在生成")

internal fun MessageEntity.presenceSnapshot(present: Collection<SessionParticipantEntity>) = StoryArtifactEntity(
    id = storyId(), sessionId = sessionId, anchorMessageId = id,
    kind = StoryArtifactKind.PRESENCE_SNAPSHOT.name, scopeKey = "TURN", itemKey = "在场席位",
    visibleToJson = visibleToJson, payloadJson = Json.encodeToString(present.map { it.id }.distinct().sorted()), createdAt = createdAt,
)

@Serializable
internal data class StoryChapterBookmarkPayload(
    val title: String,
    val note: String? = null,
    val createdBy: String = "USER",
    val scenarioSnapshot: StoryRoomScenario = StoryRoomScenario(),
    val messagePreview: String = "",
    val relationSnapshot: StoryRelationSnapshotPayload? = null,
)

/** 对外模型只携带展示元数据，禁止附带原始剧本快照。 */
data class StoryChapterBookmarkItem(
    val id: String,
    val anchorMessageId: String,
    val title: String,
    val note: String? = null,
    val createdBy: String = "USER",
    val messagePreview: String = "",
    val actLabel: String = "",
    val createdAt: Long = 0,
    val isOnActiveBranch: Boolean = false,
    val isCurrentHead: Boolean = false,
)

internal fun StoryArtifactEntity.toChapterBookmark(
    payload: StoryChapterBookmarkPayload, ancestorIds: Set<String>, headId: String?,
) = StoryChapterBookmarkItem(id, anchorMessageId, payload.title, payload.note, payload.createdBy,
    payload.messagePreview, payload.scenarioSnapshot.currentAct, createdAt,
    anchorMessageId in ancestorIds, anchorMessageId == headId)

/** 开场关系基线仅供克隆与重置，独立命名空间不进入状态记忆和玩家投影。 */
internal suspend fun initialRelationBaseline(db: InfinityDatabase, sessionId: String, openingId: String): StoryRelationSnapshotPayload? =
    db.storyArtifactDao().getArtifacts(sessionId, StoryArtifactKind.STATE.name)
        .singleOrNull { it.anchorMessageId == openingId && it.scopeKey == "INITIAL_RELATION_BASELINE" && it.visibleToJson == "[\"GM\"]" }
        ?.let { storySnapshotJson.decodeFromString<StoryRelationSnapshotPayload>(it.payloadJson) }
