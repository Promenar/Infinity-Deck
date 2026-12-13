package com.promenar.infinity.data.story.retrieval

import androidx.room.withTransaction
import com.promenar.infinity.data.local.db.InfinityDatabase
import com.promenar.infinity.data.local.db.entity.MessageEntity
import com.promenar.infinity.data.story.access.*
import com.promenar.infinity.data.story.catalog.storyId
import com.promenar.infinity.data.story.storage.StoryArtifactEntity
import com.promenar.infinity.data.story.storage.StoryArtifactSourceEntity
import com.promenar.infinity.data.rag.kgSha256
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonPrimitive

internal enum class StoryArtifactKind { MEMORY, STATE, SUMMARY, GRAPH, PRESENCE_SNAPSHOT, SUBJECTIVE_MEMORY, QUICK_CHOICES, RETRIEVAL_TRACE, CHAPTER_BOOKMARK, RELATION_SNAPSHOT }

@Serializable
internal data class StorySourceStamp(val id: String, val fingerprint: String)

@Serializable
internal data class ArtifactEnvelope<T>(val sources: List<StorySourceStamp>, val payload: T)

internal data class ProjectedArtifact<T>(
    val row: StoryArtifactEntity,
    val sources: List<StorySourceStamp>,
    val payload: T,
)

internal class StoryArtifactStore(
    private val db: InfinityDatabase,
    private val clock: () -> Long,
) {
    private val dao = db.storyArtifactDao()
    private val access = StoryAccessPolicy(db)
    private val rooms = db.storyRoomDao()

    suspend inline fun <reified T> save(
        scope: StoryScope,
        kind: StoryArtifactKind,
        scopeKey: String,
        itemKey: String,
        sourceIds: List<String>,
        payload: T,
        visibleTo: List<String>? = null,
        embedding: ByteArray? = null,
        embeddingModelKey: String? = null,
    ) = db.withTransaction {
        access.requireCurrent(scope)
        val sources = sourceIds.map { requireNotNull(scope.messagesById[it]) { "来源不在剧场活跃消息链" } }
        require(sources.isNotEmpty() && sourceIds.distinct().size == sourceIds.size)
        require(sourceIds.zipWithNext().all { (a, b) -> scope.chainOrder.getValue(a) < scope.chainOrder.getValue(b) })
        require(sources.all { scope.allows(it.visibleToJson) && scope.knows(it) }) { "派生产物含有当前阶段无权读取的来源" }
        require(sources.all { rooms.getMessage(scope.sessionId, it.id)?.stamp() == it.stamp() }) {
            "派生产物来源已变化，请重建作用域"
        }
        val explicit = scope.access.normalize(visibleTo)?.toSet()
        val stage = scope.outputAudience?.toSet()?.plus(scope.speaker.key)
        val constraints = sources.mapNotNull { scope.access.decode(it.visibleToJson) } + listOfNotNull(explicit, stage)
        val audience = if (constraints.isEmpty()) null else constraints.reduce { a, b -> a intersect b }
        require(audience == null || audience.isNotEmpty()) { "派生产物没有共同受众" }
        val acl = scope.access.encode(audience)
        val storageScope = if (kind == StoryArtifactKind.SUMMARY) scopeKey else storyFingerprint(scopeKey, acl)
        val anchor = sources.last().id
        val encoded = Json.encodeToString(ArtifactEnvelope(sources.map { it.stamp() }, payload))

        // 事务内按 WP1 唯一键替换，重试及同键并发写入保持单份记录。
        val candidates = dao.getArtifacts(scope.sessionId, kind.name)
        val existing = candidates.firstOrNull {
            it.anchorMessageId == anchor && it.scopeKey == storageScope && it.itemKey == itemKey
        }
        val now = clock()
        val previousStateWrite = if (kind == StoryArtifactKind.STATE) candidates.maxOfOrNull { it.createdAt } else null
        val orderedAt = if (previousStateWrite != null && previousStateWrite >= now) Math.addExact(previousStateWrite, 1) else now
        if (existing != null) dao.deleteArtifact(scope.sessionId, existing.id)
        val row = StoryArtifactEntity(
            existing?.id ?: storyId(), scope.sessionId, anchor, kind.name, storageScope, itemKey, acl,
            encoded, embedding, embeddingModelKey, orderedAt,
        )
        dao.insertArtifact(row, sources.mapIndexed { index, message ->
            StoryArtifactSourceEntity(row.id, scope.sessionId, message.id, index)
        })
    }

    suspend inline fun <reified T> read(
        scope: StoryScope,
        kind: StoryArtifactKind,
        scopeKey: String? = null,
    ): List<ProjectedArtifact<T>> = db.withTransaction {
        access.requireCurrent(scope)
        val liveStamps = mutableMapOf<String, StorySourceStamp?>()
        dao.getArtifacts(scope.sessionId, kind.name).mapNotNull { row ->
            if (row.sessionId != scope.sessionId || row.anchorMessageId !in scope.activeAncestorIds ||
                (scopeKey != null && row.scopeKey != scopeKey) || !scope.allows(row.visibleToJson)
            ) return@mapNotNull null

            val links = allSourceLinks(row.id)
            if (links.isEmpty() || links.last().messageId != row.anchorMessageId) return@mapNotNull null
            val stamps = ArrayList<StorySourceStamp>(links.size)
            var previous = -1
            for ((index, link) in links.withIndex()) {
                val message = scope.messagesById[link.messageId] ?: return@mapNotNull null
                val position = scope.chainOrder.getValue(link.messageId)
                if (link.sessionId != scope.sessionId || link.artifactId != row.id || link.ordinal != index ||
                    position <= previous || !scope.allows(message.visibleToJson) || !scope.knows(message)
                ) return@mapNotNull null
                val stamp = liveStamps.getOrPut(link.messageId) { rooms.getMessage(scope.sessionId, link.messageId)?.stamp() }
                    ?: return@mapNotNull null
                if (stamp != message.stamp()) return@mapNotNull null
                previous = position
                stamps += stamp
            }
            val envelope = runCatching { Json.decodeFromString<ArtifactEnvelope<T>>(row.payloadJson) }.getOrNull()
                ?: return@mapNotNull null
            if (envelope.sources != stamps) return@mapNotNull null
            ProjectedArtifact(row, stamps, envelope.payload)
        }
    }

    // WP1 的 DAO 按房间过滤链接。此处必须检查完整集合，才能识别错误挂接的异房间来源。
    @Suppress("DEPRECATION")
    private fun allSourceLinks(artifactId: String): List<StoryArtifactSourceEntity> = db.query(
        "SELECT artifact_id, session_id, message_id, ordinal FROM story_artifact_sources WHERE artifact_id = ? ORDER BY ordinal",
        arrayOf(artifactId),
    ).use { cursor ->
        buildList {
            while (cursor.moveToNext()) {
                add(StoryArtifactSourceEntity(cursor.getString(0), cursor.getString(1), cursor.getString(2), cursor.getInt(3)))
            }
        }
    }
}

internal fun MessageEntity.stamp() = StorySourceStamp(id, storyFingerprint(
    id, storyAuthorKind, storyParticipantId, visibleToJson, content,
))

internal fun storyFingerprint(vararg values: String?): String =
    kgSha256(JsonArray(values.map { JsonPrimitive(it) }).toString())
