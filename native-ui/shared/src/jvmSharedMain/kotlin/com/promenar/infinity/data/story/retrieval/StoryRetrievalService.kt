package com.promenar.infinity.data.story.retrieval

import com.promenar.infinity.data.local.db.runInDatabaseTransaction
import com.promenar.infinity.data.local.db.InfinityDatabase
import com.promenar.infinity.data.rag.VectorStore
import com.promenar.infinity.data.story.access.StoryAccessPolicy
import com.promenar.infinity.data.story.access.StoryScope
import com.promenar.infinity.data.story.access.StoryReader
import com.promenar.infinity.data.story.catalog.playerSnapshot
import com.promenar.infinity.data.story.access.key
import com.promenar.infinity.data.story.access.speechAuthorName
import com.promenar.infinity.data.story.orchestration.stripStorySpeechPrefixes
import java.nio.ByteBuffer
import java.text.Normalizer
import java.util.Locale
import kotlinx.serialization.Serializable

data class StoryMemoryHit(val text: String, val score: Double, val semanticUsed: Boolean = false, val playerVisible: Boolean = true)

@Serializable
data class StoryStateMemory(val subjectId: String, val attribute: String, val value: String)

data class StorySummary(val text: String, val coveredMessageIds: List<String>)

class StoryRetrievalService(private val db: InfinityDatabase, clock: () -> Long = System::currentTimeMillis) {
    private val artifacts = StoryArtifactStore(db, clock)
    private val access = StoryAccessPolicy(db)

    suspend fun storeMemory(
        scope: StoryScope, itemKey: String, sourceIds: List<String>, text: String,
        visibleTo: List<String>? = null, embedding: FloatArray? = null, embeddingModelKey: String? = null,
    ) {
        require(itemKey.isNotBlank() && text.isNotBlank())
        require((embedding == null) == (embeddingModelKey == null))
        artifacts.save(
            scope, StoryArtifactKind.MEMORY, stageKey(scope), itemKey, sourceIds, text,
            visibleTo, embedding?.toStoryBlob(), embeddingModelKey,
        )
    }

    suspend fun storeSubjectiveMemory(
        scope: StoryScope, actorId: String, itemKey: String, sourceIds: List<String>, text: String,
        embedding: FloatArray? = null, embeddingModelKey: String? = null,
    ) {
        require(scope.speaker == StoryReader.Character(actorId) || scope.speaker == StoryReader.Gm) {
            "当前席位无权写入角色独有记忆"
        }
        require(scope.participants[actorId]?.kind == "CHARACTER" && text.isNotBlank()) { "角色记忆参数无效" }
        require((embedding == null) == (embeddingModelKey == null)) { "角色记忆向量缺少模型身份" }
        artifacts.save(scope, StoryArtifactKind.SUBJECTIVE_MEMORY, stageKey(scope), itemKey, sourceIds, text,
            listOf(actorId, "GM"), embedding?.toStoryBlob(), embeddingModelKey)
    }

    suspend fun searchMemory(
        scope: StoryScope, query: String, topK: Int = 5,
        queryEmbedding: FloatArray? = null, embeddingModelKey: String? = null,
    ): List<StoryMemoryHit> {
        require(topK >= 0)
        if (topK == 0) return emptyList()
        val terms = words(query)
        val useVectors = scope.room.playerSnapshot().roomConfig.ragEnabled
        return (artifacts.read<String>(scope, StoryArtifactKind.MEMORY) +
            artifacts.read<String>(scope, StoryArtifactKind.SUBJECTIVE_MEMORY)).mapNotNull { artifact ->
            // 来源已通过分支及 ACL 校验。只有来源署名一致时才剥离记忆中的署名。
            val author = artifact.sources.map { scope.speechAuthorName(scope.messagesById.getValue(it.id)) }
                .distinct().singleOrNull()
            val body = stripStorySpeechPrefixes(artifact.payload, author)
            if (body.isBlank()) return@mapNotNull null
            val lexical = if (terms.isEmpty()) 0.0 else {
                val text = normalize(body)
                0.50 * terms.count { it in text }.toDouble() / terms.size
            }
            val semantic = if (useVectors && embeddingModelKey != null && artifact.row.embeddingModelKey == embeddingModelKey) {
                storyCosine(queryEmbedding, artifact.row.embedding) ?: 0.0
            } else 0.0
            val score = maxOf(lexical, semantic)
            if (score <= 0.0) null else RankedMemory(
                StoryMemoryHit(body, score, semantic > 0 && semantic >= lexical,
                    scope.access.isVisibleToReader(artifact.row.visibleToJson, StoryReader.Player)), scope.chainOrder.getValue(artifact.row.anchorMessageId),
                artifact.row.itemKey,
            )
        }.sortedWith(compareByDescending<RankedMemory> { it.hit.score }
            .thenByDescending { it.position }.thenBy { it.itemKey }.thenBy { it.hit.text })
            .take(topK).map { it.hit }
    }

    suspend fun storeState(
        scope: StoryScope, subjectId: String, attribute: String, value: String,
        sourceIds: List<String>, visibleTo: List<String>? = null,
        commitMessageId: String = requireNotNull(scope.activeHeadMessageId),
    ) {
        require(subjectId.isNotBlank() && attribute.isNotBlank())
        val sources = (sourceIds + commitMessageId).distinct()
        require(sources.all { it in scope.activeAncestorIds })
        val ordered = sources.sortedBy(scope.chainOrder::getValue)
        require(ordered.last() == commitMessageId) { "状态记忆须以本次提交消息为锚点" }
        val state = StoryStateMemory(subjectId, attribute, value)
        artifacts.save(
            scope, StoryArtifactKind.STATE, stageKey(scope), storyFingerprint(subjectId, attribute),
            ordered, state, visibleTo,
        )
    }

    suspend fun latestState(scope: StoryScope): List<StoryStateMemory> =
        artifacts.read<StoryStateMemory>(scope, StoryArtifactKind.STATE)
            .sortedWith(compareByDescending<ProjectedArtifact<StoryStateMemory>> { scope.chainOrder.getValue(it.row.anchorMessageId) }
                .thenByDescending { it.row.createdAt }.thenBy { it.payload.value })
            .map { it.payload }.distinctBy { it.subjectId to it.attribute }
            .sortedWith(compareBy({ it.subjectId }, { it.attribute }))

    suspend fun storeSummary(
        scope: StoryScope, coveredMessageIds: List<String>, text: String, anchorAtHead: Boolean = false,
    ): Unit = db.runInDatabaseTransaction {
        access.requireCurrent(scope, verifyHistory = true)
        require(text.isNotBlank() && coveredMessageIds.isNotEmpty())
        val visible = scope.stageMessages()
        require(visible.take(coveredMessageIds.size).map { it.id } == coveredMessageIds) {
            "摘要须覆盖当前阶段可见消息的有序前缀"
        }
        val history = visible.map { it.stamp() }
        val branchHead = requireNotNull(scope.activeHeadMessageId)
        // 分支头仅作身份校验，正文的来源及指纹仍只包含阶段可见消息。
        val historyKey = storyFingerprint(branchHead, *history.map { it.fingerprint }.toTypedArray())
        val anchor = scope.activeChain.lastOrNull { scope.allows(it.visibleToJson) && scope.knows(it) }?.id
        val sources = if (anchorAtHead && anchor != null) (coveredMessageIds + anchor).distinct() else coveredMessageIds
        artifacts.save(
            scope, StoryArtifactKind.SUMMARY, summaryKey(scope), historyKey, sources,
            SummaryPayload(text, branchHead, history, coveredMessageIds.size),
        )
    }

    suspend fun findSummary(scope: StoryScope): StorySummary? = db.runInDatabaseTransaction {
        access.requireCurrent(scope, verifyHistory = true)
        val current = scope.stageMessages().map { it.stamp() }
        artifacts.read<SummaryPayload>(scope, StoryArtifactKind.SUMMARY)
            .filter { it.row.scopeKey == summaryKey(scope) ||
                (scope.outputAudience == null && it.row.scopeKey == publicSummaryKey(scope)) }
            .filter { it.payload.branchHead in scope.activeAncestorIds &&
                current.take(it.payload.generationHistory.size) == it.payload.generationHistory &&
                current.take(it.coveredSize) == it.sources.take(it.coveredSize) }
            .maxWithOrNull(compareBy<ProjectedArtifact<SummaryPayload>> { it.coveredSize }
                .thenBy { scope.chainOrder.getValue(it.payload.branchHead) })
            ?.let { StorySummary(it.payload.text, it.sources.take(it.coveredSize).map { source -> source.id }) }
    }

    @Serializable
    private data class SummaryPayload(
        val text: String, val branchHead: String, val generationHistory: List<StorySourceStamp>,
        val coveredCount: Int? = null,
    )
    private val ProjectedArtifact<SummaryPayload>.coveredSize get() = payload.coveredCount ?: sources.size
    private data class RankedMemory(val hit: StoryMemoryHit, val position: Int, val itemKey: String)

    private fun stageKey(scope: StoryScope) = storyFingerprint(scope.speaker.key, scope.audienceKey)
    private fun summaryKey(scope: StoryScope) = storyFingerprint(stageKey(scope), scope.viewer.key, scope.policyRevision.toString())

    private fun publicSummaryKey(scope: StoryScope) =
        storyFingerprint(storyFingerprint("PLAYER", "PUBLIC"), "PLAYER", scope.policyRevision.toString())

    private fun words(text: String) = normalize(text).split(Regex("[^\\p{L}\\p{N}]+")).filter(String::isNotBlank).toSet()
    private fun normalize(text: String) = Normalizer.normalize(text, Normalizer.Form.NFKC).lowercase(Locale.ROOT)
}

internal fun FloatArray.toStoryBlob(): ByteArray {
    require(isNotEmpty() && all { it.isFinite() })
    return ByteBuffer.allocate(size * Float.SIZE_BYTES).also { it.asFloatBuffer().put(this) }.array()
}

internal fun storyCosine(query: FloatArray?, blob: ByteArray?): Double? {
    if (query == null || query.isEmpty() || blob == null || blob.size.toLong() != query.size.toLong() * Float.SIZE_BYTES) return null
    val vector = FloatArray(query.size)
    ByteBuffer.wrap(blob).asFloatBuffer().get(vector)
    return VectorStore.cosineSimilarity(query, vector).toDouble().takeIf(Double::isFinite)?.coerceIn(-1.0, 1.0)
}
