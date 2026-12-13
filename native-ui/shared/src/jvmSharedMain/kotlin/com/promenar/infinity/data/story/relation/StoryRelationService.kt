package com.promenar.infinity.data.story.relation

import com.promenar.infinity.data.local.db.runInDatabaseTransaction
import com.promenar.infinity.data.local.db.InfinityDatabase
import com.promenar.infinity.data.story.access.*
import com.promenar.infinity.data.story.context.hasPrivateHostContext
import com.promenar.infinity.data.story.catalog.*
import com.promenar.infinity.data.story.retrieval.StoryArtifactKind
import com.promenar.infinity.data.story.state.StoryStateFieldVisibility
import com.promenar.infinity.data.story.storage.StoryArtifactEntity

class StoryRelationService(
    private val db: InfinityDatabase,
    private val clock: () -> Long = System::currentTimeMillis,
) {
    private val rooms = db.storyRoomDao()
    private val artifacts = db.storyArtifactDao()
    private val access = StoryAccessPolicy(db)

    suspend fun read(scope: StoryScope, forContext: Boolean = false, hostPhase: Boolean = false): List<StoryRelationEdge> = db.runInDatabaseTransaction {
        access.requireCurrent(scope, verifyHistory = true)
        val reader = if (forContext) scope.speaker else scope.viewer
        val privileged = reader == StoryReader.Director || (reader == StoryReader.Gm &&
            (!forContext || scope.hasPrivateHostContext(hostPhase)))
        val row = artifacts.getArtifacts(scope.sessionId, StoryArtifactKind.RELATION_SNAPSHOT.name)
            .filter { it.anchorMessageId in scope.activeAncestorIds }
            .filter { row ->
                val anchor = scope.messagesById[row.anchorMessageId] ?: return@filter false
                if (privileged) scope.access.isVisibleToReader(anchor.visibleToJson, reader) &&
                    scope.access.isVisibleToReader(row.visibleToJson, reader)
                else scope.knows(anchor, reader) && scope.access.isVisibleToReader(anchor.visibleToJson, reader) &&
                    scope.access.isVisibleToReader(row.visibleToJson, reader) &&
                    (!forContext || (scope.allows(anchor.visibleToJson) && scope.allows(row.visibleToJson)))
            }.maxWithOrNull(compareBy<StoryArtifactEntity> { scope.chainOrder[it.anchorMessageId] ?: -1 }
                .thenBy { it.createdAt }.thenBy { it.id }) ?: return@runInDatabaseTransaction emptyList()
        val payload = runCatching { storySnapshotJson.decodeFromString<StoryRelationSnapshotPayload>(row.payloadJson) }.getOrNull()
            ?: return@runInDatabaseTransaction emptyList()
        val legal = scope.participants.values.filter { it.kind == "CHARACTER" }.mapTo(hashSetOf()) { it.id } + STORY_RELATION_PLAYER_ID
        payload.edges.mapNotNull { runCatching { it.normalized() }.getOrNull() }
            .filter { it.fromId in legal && it.toId in legal && visible(it, reader) }
            .filter { !forContext || privileged || it.visibility == StoryStateFieldVisibility.PUBLIC ||
                scope.allows(edgeAudience(scope, it)) }
    }

    private fun visible(edge: StoryRelationEdge, reader: StoryReader): Boolean {
        if (reader == StoryReader.Director || reader == StoryReader.Gm) return true
        return when (edge.visibility) {
            StoryStateFieldVisibility.PUBLIC -> true
            StoryStateFieldVisibility.GM_ONLY -> false
            StoryStateFieldVisibility.PLAYER_PRIVATE -> reader == StoryReader.Player
            StoryStateFieldVisibility.ACTOR_PLAYER -> reader == StoryReader.Player ||
                reader == StoryReader.Character(edge.fromId)
            StoryStateFieldVisibility.ACTOR_SECRET -> reader == StoryReader.Character(edge.fromId)
        }
    }

    private fun edgeAudience(scope: StoryScope, edge: StoryRelationEdge): String? = scope.access.encode(when (edge.visibility) {
        StoryStateFieldVisibility.PUBLIC -> null
        StoryStateFieldVisibility.GM_ONLY -> listOf("GM")
        StoryStateFieldVisibility.PLAYER_PRIVATE -> listOf("PLAYER", "GM")
        StoryStateFieldVisibility.ACTOR_PLAYER -> listOf(edge.fromId, "PLAYER", "GM")
        StoryStateFieldVisibility.ACTOR_SECRET -> listOf(edge.fromId, "GM")
    })

    suspend fun format(scope: StoryScope, hostPhase: Boolean = false): String {
        val edges = read(scope, forContext = true, hostPhase = hostPhase)
        if (edges.isEmpty()) return ""
        val privileged = scope.speaker == StoryReader.Director || scope.hasPrivateHostContext(hostPhase)
        fun name(id: String) = if (id == STORY_RELATION_PLAYER_ID) scope.room.playerSnapshot().name
            else scope.participants[id]?.storyDisplayName ?: "演员"
        val lines = edges.map { edge ->
            val visibility = if (privileged && edge.visibility != StoryStateFieldVisibility.PUBLIC) "[暗关系:${edge.visibility}] " else ""
            "$visibility${name(edge.fromId)} → ${name(edge.toId)}：${edge.label}（${edge.attitude}）" +
                edge.note?.let { " · $it" }.orEmpty()
        }
        return ("## 双向关系\n" + lines.joinToString("\n")).take(2500)
    }

    suspend fun saveInitialRelations(sessionId: String, edges: List<StoryRelationEdge>) = db.runInDatabaseTransaction {
        requireNotNull(rooms.getRoom(sessionId)) { "剧场房间不存在" }
        val initial = artifacts.getStateVersions(sessionId).firstOrNull { it.source == "INITIAL" &&
            rooms.getMessage(sessionId, it.anchorMessageId)?.parentMessageId == null }
        val anchor = requireNotNull(initial) { "剧场开场锚点不存在" }.anchorMessageId
        save(sessionId, anchor, edges)
    }

    suspend fun merge(sessionId: String, anchorMessageId: String, update: StoryRelationUpdate) = db.runInDatabaseTransaction {
        requireNotNull(rooms.getRoom(sessionId)) { "剧场房间不存在" }
        val ids = ancestors(sessionId, anchorMessageId)
        val order = ids.withIndex().associate { it.value to it.index }
        val previous = artifacts.getArtifacts(sessionId, StoryArtifactKind.RELATION_SNAPSHOT.name)
            .filter { it.anchorMessageId in order }.maxByOrNull { order.getValue(it.anchorMessageId) }
            ?.let { storySnapshotJson.decodeFromString<StoryRelationSnapshotPayload>(it.payloadJson).edges }.orEmpty()
        val legal = legalIds(sessionId)
        update.remove.forEach { require(it.fromId in legal && it.toId in legal && it.fromId != it.toId) { "移除的关系标识无效" } }
        val removed = update.remove.mapTo(hashSetOf()) { it.fromId to it.toId }
        val edges = previous.filterNot { (it.fromId to it.toId) in removed }.associateBy { it.fromId to it.toId }.toMutableMap()
        update.upsert.forEach { raw -> val edge = raw.normalized(); edges[edge.fromId to edge.toId] = edge }
        save(sessionId, anchorMessageId, edges.values.toList())
    }

    private suspend fun ancestors(sessionId: String, anchorMessageId: String): List<String> {
        val ids = linkedSetOf<String>()
        var current: String? = anchorMessageId
        while (current != null) {
            require(ids.add(current)) { "剧场分支存在循环" }
            current = requireNotNull(rooms.getMessage(sessionId, current)) { "关系锚点须属于当前房间" }.parentMessageId
        }
        return ids.toList().asReversed()
    }

    private suspend fun legalIds(sessionId: String) = rooms.getParticipants(sessionId)
        .filter { it.kind == "CHARACTER" }.mapTo(hashSetOf()) { it.id } + STORY_RELATION_PLAYER_ID

    private suspend fun save(sessionId: String, anchorMessageId: String, edges: List<StoryRelationEdge>) {
        val room = requireNotNull(rooms.getRoom(sessionId)) { "剧场房间不存在" }
        requireNotNull(rooms.getMessage(sessionId, anchorMessageId)) { "关系锚点须属于当前房间" }
        require(edges.size <= 512) { "单房关系最多 512 条" }
        val legal = legalIds(sessionId)
        val normalized = edges.map { it.normalized().also { edge ->
            require(edge.fromId in legal && edge.toId in legal) { "关系参与者须为当前房间的角色席位或玩家" }
        } }
        require(normalized.distinctBy { it.fromId to it.toId }.size == normalized.size) { "关系方向不能重复" }
        val payload = storySnapshotJson.encodeToString(StoryRelationSnapshotPayload(normalized))
        val existing = artifacts.getArtifacts(sessionId, StoryArtifactKind.RELATION_SNAPSHOT.name)
            .singleOrNull { it.anchorMessageId == anchorMessageId && it.scopeKey == "RELATIONS" && it.itemKey == "snapshot" }
        if (existing != null) check(artifacts.updateUserArtifactPayload(sessionId, existing.id, payload) == 1)
        else artifacts.insertArtifact(StoryArtifactEntity(storyId(), sessionId, anchorMessageId,
            StoryArtifactKind.RELATION_SNAPSHOT.name, "RELATIONS", "snapshot", payloadJson = payload, createdAt = clock()))
        check(rooms.updateRoom(room.copy(policyRevision = Math.addExact(room.policyRevision, 1), updatedAt = clock())) == 1)
    }
}
