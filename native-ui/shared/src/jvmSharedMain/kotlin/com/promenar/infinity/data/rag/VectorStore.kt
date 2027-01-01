package com.promenar.infinity.data.rag

import com.promenar.infinity.data.local.db.dao.KgEdgeDao
import com.promenar.infinity.data.local.db.dao.KgNodeDao
import com.promenar.infinity.data.local.db.dao.VectorDao
import com.promenar.infinity.data.local.db.dao.VectorEmbeddingProjection
import com.promenar.infinity.data.local.db.entity.VectorEntity
import com.promenar.infinity.data.local.db.InfinityDatabase
import com.promenar.infinity.data.local.db.runInDatabaseTransaction
import com.promenar.infinity.utils.InfinityLogger
import java.nio.ByteBuffer
import java.util.PriorityQueue
import java.util.UUID

class VectorStore(
    private val vectorDao: VectorDao,
    private val kgNodeDao: KgNodeDao,
    private val kgEdgeDao: KgEdgeDao,
    private val kgEvidenceDao: com.promenar.infinity.data.local.db.dao.KgEvidenceDao,
    private val database: InfinityDatabase? = null,
) {
    private fun toBlob(embedding: FloatArray): ByteArray {
        val buffer = ByteBuffer.allocate(embedding.size * 4)
        buffer.asFloatBuffer().put(embedding)
        return buffer.array()
    }

    private fun fromBlob(blob: ByteArray): FloatArray {
        val buffer = ByteBuffer.wrap(blob)
        val floatBuffer = buffer.asFloatBuffer()
        val result = FloatArray(floatBuffer.remaining())
        floatBuffer.get(result)
        return result
    }

    suspend fun addVectors(vectors: List<VectorRecord>) {
        val entities = vectors.map { vec ->
            VectorEntity(
                id = vec.id,
                docId = vec.docId,
                sessionId = vec.sessionId,
                content = vec.content,
                embedding = toBlob(vec.embedding),
                metadata = vec.metadata,
                startMessageId = vec.startMessageId,
                endMessageId = vec.endMessageId,
                createdAt = vec.createdAt
            )
        }
        vectorDao.insertAll(entities)
    }

    suspend fun addVectorRecords(
        vectors: List<NewVectorRecord>
    ) {
        val now = System.currentTimeMillis()
        val entities = vectors.map { vec ->
            VectorEntity(
                id = UUID.randomUUID().toString(),
                docId = vec.docId,
                sessionId = vec.sessionId,
                content = vec.content,
                embedding = toBlob(vec.embedding),
                metadata = vec.metadata,
                startMessageId = vec.startMessageId,
                endMessageId = vec.endMessageId,
                createdAt = now
            )
        }
        vectorDao.insertAll(entities)
    }

    data class NewVectorRecord(
        val docId: String? = null,
        val sessionId: String? = null,
        val content: String,
        val embedding: FloatArray,
        val metadata: String? = null,
        val startMessageId: String? = null,
        val endMessageId: String? = null
    )

    data class SearchFilter(
        val docId: String? = null,
        val docIds: List<String>? = null,
        val sessionId: String? = null,
        val type: String? = null
    )

    suspend fun search(
        queryEmbedding: FloatArray,
        limit: Int = 5,
        threshold: Float = 0.7f,
        filter: SearchFilter = SearchFilter(),
        onWarning: ((String) -> Unit)? = null
    ): List<SearchResult> {
        val projections = when {
            filter.docIds != null && filter.docIds.isNotEmpty() -> {
                filter.docIds.chunked(400).flatMap { batch ->
                    if (filter.type != null) {
                        vectorDao.getEmbeddingsByTypeAndDocIds(filter.type, batch)
                    } else {
                        vectorDao.getEmbeddingsByDocIds(batch)
                    }
                }.distinctBy { it.id }
            }
            filter.docId != null -> vectorDao.getEmbeddingsByDocId(filter.docId)
            filter.sessionId != null && filter.type != null -> vectorDao.getEmbeddingsBySessionIdAndType(filter.sessionId, filter.type)
            filter.sessionId != null -> vectorDao.getEmbeddingsBySessionId(filter.sessionId)
            filter.type != null -> vectorDao.getEmbeddingsByType(filter.type)
            else -> vectorDao.getAllEmbeddings()
        }

        return searchTwoStage(queryEmbedding, projections, threshold, limit, onWarning)
    }

    /** 按检索范围读取对话记忆或摘要后做相似度排序；[rowFilter] 在相似度过滤与截断之前筛选行。 */
    suspend fun searchConversation(
        queryEmbedding: FloatArray,
        reach: ConversationReach,
        type: String,
        limit: Int,
        threshold: Float,
        onWarning: ((String) -> Unit)? = null,
        rowFilter: ((VectorEntity) -> Boolean)? = null,
        excludedMessageIds: Set<String> = emptySet(),
    ): List<SearchResult> {
        if (rowFilter != null) {
            val rows = vectorDao.conversationRows(reach, type, excludedMessageIds).filter(rowFilter)
            return searchInMemory(queryEmbedding, rows, threshold, limit, onWarning)
        }
        val raw = when (reach) {
            is ConversationReach.Session -> vectorDao.getConversationEmbeddingsBySession(type, reach.sessionId)
            is ConversationReach.Agent -> vectorDao.getConversationEmbeddingsByAgent(type, reach.agentId)
            is ConversationReach.SharedAgents -> vectorDao.getConversationEmbeddingsBySharedAgents(
                type, reach.agentId, reach.privateAgentIds.toList(),
            )
        }
        val projections = if (excludedMessageIds.isEmpty()) {
            raw.map { VectorEmbeddingProjection(it.id, it.embedding) }
        } else {
            raw.mapNotNull { row ->
                val excluded = row.startMessageId?.let(excludedMessageIds::contains) == true ||
                    row.endMessageId?.let(excludedMessageIds::contains) == true
                if (excluded) null else VectorEmbeddingProjection(row.id, row.embedding)
            }
        }
        return searchTwoStage(queryEmbedding, projections, threshold, limit, onWarning)
    }

    /** 按范围读取一类对话行，计算与查询向量同维度的可见行的相似度。 */
    suspend fun conversationRowsScored(
        queryEmbedding: FloatArray,
        reach: ConversationReach,
        type: String,
        excludedMessageIds: Set<String> = emptySet(),
    ): List<Pair<VectorEntity, Float>> {
        val queryMag = magnitude(queryEmbedding)
        val expectedBytes = queryEmbedding.size * 4
        return vectorDao.conversationRows(reach, type, excludedMessageIds).mapNotNull { row ->
            if (row.embedding.size == expectedBytes) {
                row to cosineSimilarityFromBlob(queryEmbedding, queryMag, row.embedding)
            } else null
        }
    }

    suspend fun searchDocuments(
        queryEmbedding: FloatArray,
        reach: DocumentReach,
        limit: Int,
        threshold: Float,
        onWarning: ((String) -> Unit)? = null,
    ): List<SearchResult> {
        val projections = when (reach) {
            DocumentReach.All -> vectorDao.getAllDocumentEmbeddings()
            is DocumentReach.Scoped -> {
                if (reach.workspaceRootUuids.isEmpty() && reach.documentIds.isEmpty()) {
                    emptyList()
                } else {
                    val roots = reach.workspaceRootUuids.toList()
                    reach.documentIds.chunked(400).ifEmpty { listOf(emptyList()) }
                        .flatMap { batch -> vectorDao.getDocumentEmbeddingsInScope(roots, batch) }
                        .distinctBy { it.id }
                }
            }
        }
        return searchTwoStage(queryEmbedding, projections, threshold, limit, onWarning)
    }

    private data class ScoredVectorId(val id: String, val similarity: Float)
    private data class ScoredEntity(val entity: VectorEntity, val similarity: Float)

    /**
     * 两阶段向量检索：阶段一仅在只读 [ByteBuffer] 上计算点积并维护 Top-K 小顶堆（零每行 FloatArray 分配、不拉正文与元数据），
     * 阶段二仅按 Top-K ID 批量回表取完整 [VectorEntity]。
     */
    private suspend fun searchTwoStage(
        queryEmbedding: FloatArray,
        projections: List<VectorEmbeddingProjection>,
        threshold: Float,
        limit: Int,
        onWarning: ((String) -> Unit)? = null,
    ): List<SearchResult> {
        val queryDim = queryEmbedding.size
        val expectedBytes = queryDim * 4
        val queryMag = magnitude(queryEmbedding)
        val topK = if (limit > 0) {
            PriorityQueue<ScoredVectorId>(limit + 1, compareBy<ScoredVectorId> { it.similarity })
        } else null
        var dimensionMismatchCount = 0
        var belowThresholdCount = 0
        var matchedCount = 0

        for (row in projections) {
            if (row.embedding.size != expectedBytes) {
                dimensionMismatchCount++
                continue
            }
            val similarity = cosineSimilarityFromBlob(queryEmbedding, queryMag, row.embedding)
            if (similarity >= threshold) {
                matchedCount++
                if (topK != null) {
                    if (topK.size < limit) {
                        topK.add(ScoredVectorId(row.id, similarity))
                    } else if (similarity > topK.peek().similarity) {
                        topK.poll()
                        topK.add(ScoredVectorId(row.id, similarity))
                    }
                }
            } else {
                belowThresholdCount++
            }
        }

        if (dimensionMismatchCount > 0 || belowThresholdCount > 0 || matchedCount == 0) {
            val storedDim = projections.firstOrNull()?.embedding?.let { it.size / 4 }
            logSearchDiagnostics(
                loadedRows = projections.size,
                queryDim = queryDim,
                storedDim = storedDim,
                threshold = threshold,
                dimensionMismatchCount = dimensionMismatchCount,
                belowThresholdCount = belowThresholdCount,
                candidateCount = matchedCount,
                onWarning = onWarning,
            )
        }

        if (topK == null || topK.isEmpty()) return emptyList()
        val ordered = ArrayList<ScoredVectorId>(topK.size)
        while (topK.isNotEmpty()) ordered.add(topK.poll())
        ordered.reverse()
        val entitiesById = ordered.map { it.id }.chunked(900)
            .flatMap { batch -> vectorDao.getByIds(batch) }
            .associateBy { it.id }
        return ordered.mapNotNull { scored ->
            val row = entitiesById[scored.id] ?: return@mapNotNull null
            SearchResult(
                id = row.id,
                docId = row.docId,
                sessionId = row.sessionId,
                content = row.content,
                embedding = fromBlob(row.embedding),
                metadata = row.metadata,
                startMessageId = row.startMessageId,
                endMessageId = row.endMessageId,
                createdAt = row.createdAt,
                similarity = scored.similarity,
                fileUuid = row.fileUuid,
            )
        }
    }

    private fun searchInMemory(
        queryEmbedding: FloatArray,
        rows: List<VectorEntity>,
        threshold: Float,
        limit: Int,
        onWarning: ((String) -> Unit)? = null
    ): List<SearchResult> {
        val queryDim = queryEmbedding.size
        val expectedBytes = queryDim * 4
        val queryMag = magnitude(queryEmbedding)
        val topK = if (limit > 0) {
            PriorityQueue<ScoredEntity>(limit + 1, compareBy<ScoredEntity> { it.similarity })
        } else null
        var dimensionMismatchCount = 0
        var belowThresholdCount = 0
        var matchedCount = 0

        for (row in rows) {
            if (row.embedding.size != expectedBytes) {
                dimensionMismatchCount++
                continue
            }
            val similarity = cosineSimilarityFromBlob(queryEmbedding, queryMag, row.embedding)
            if (similarity >= threshold) {
                matchedCount++
                if (topK != null) {
                    if (topK.size < limit) {
                        topK.add(ScoredEntity(row, similarity))
                    } else if (similarity > topK.peek().similarity) {
                        topK.poll()
                        topK.add(ScoredEntity(row, similarity))
                    }
                }
            } else {
                belowThresholdCount++
            }
        }

        // P0 诊断增强: 记录完整的过滤统计，帮助定位 "0 results" 根因
        if (dimensionMismatchCount > 0 || belowThresholdCount > 0 || matchedCount == 0) {
            val storedDim = rows.firstOrNull()?.embedding?.let { it.size / 4 }
            logSearchDiagnostics(
                loadedRows = rows.size,
                queryDim = queryDim,
                storedDim = storedDim,
                threshold = threshold,
                dimensionMismatchCount = dimensionMismatchCount,
                belowThresholdCount = belowThresholdCount,
                candidateCount = matchedCount,
                onWarning = onWarning,
            )
        }

        if (topK == null || topK.isEmpty()) return emptyList()
        val ordered = ArrayList<ScoredEntity>(topK.size)
        while (topK.isNotEmpty()) ordered.add(topK.poll())
        ordered.reverse()
        return ordered.map { (row, similarity) ->
            SearchResult(
                id = row.id,
                docId = row.docId,
                sessionId = row.sessionId,
                content = row.content,
                embedding = fromBlob(row.embedding),
                metadata = row.metadata,
                startMessageId = row.startMessageId,
                endMessageId = row.endMessageId,
                createdAt = row.createdAt,
                similarity = similarity,
                fileUuid = row.fileUuid,
            )
        }
    }

    private fun logSearchDiagnostics(
        loadedRows: Int,
        queryDim: Int,
        storedDim: Int?,
        threshold: Float,
        dimensionMismatchCount: Int,
        belowThresholdCount: Int,
        candidateCount: Int,
        onWarning: ((String) -> Unit)?,
    ) {
        val sb = StringBuilder()
        sb.append("[VectorStore] searchInMemory: loaded=$loadedRows rows")
        sb.append(", queryDim=$queryDim")
        sb.append(", storedDim=${storedDim ?: "N/A"}")
        sb.append(", threshold=$threshold")
        sb.append(", dimMismatch=$dimensionMismatchCount")
        sb.append(", belowThreshold=$belowThresholdCount")
        sb.append(", candidates=$candidateCount")
        if (dimensionMismatchCount > 0) {
            sb.append(" ⚠️ DIM_MISMATCH — stored v${storedDim} vs query v${queryDim} — 模型切换? 需要重新向量化!")
        }
        if (belowThresholdCount > 0 && loadedRows > 0) {
            sb.append(" ⚠️ BELOW_THRESHOLD — $belowThresholdCount rows below cutoff $threshold")
        }
        if (candidateCount == 0 && loadedRows == 0) {
            sb.append(" ⚠️ EMPTY_TABLE — DB has 0 matching rows for this filter")
        }
        val msg = sb.toString()
        InfinityLogger.log(msg)
        onWarning?.invoke(msg)
    }

    /** 直接在只读 ByteBuffer 视图上计算余弦相似度，零每行 FloatArray 堆分配。 */
    private fun cosineSimilarityFromBlob(
        queryEmbedding: FloatArray,
        queryMag: Float,
        blob: ByteArray,
    ): Float {
        if (queryMag == 0f || blob.size != queryEmbedding.size * 4) return 0f
        val floatBuffer = ByteBuffer.wrap(blob).asFloatBuffer()
        var dot = 0f
        var magB = 0f
        for (i in queryEmbedding.indices) {
            val b = floatBuffer.get(i)
            dot += queryEmbedding[i] * b
            magB += b * b
        }
        val normB = kotlin.math.sqrt(magB)
        if (normB == 0f) return 0f
        return dot / (queryMag * normB)
    }

    private fun magnitude(vec: FloatArray): Float {
        var sum = 0f
        for (v in vec) sum += v * v
        return kotlin.math.sqrt(sum)
    }

    suspend fun deleteDocumentVectors(docId: String) {
        vectorDao.deleteByDocId(docId)
    }

    suspend fun clearSessionMemory(sessionId: String) {
        vectorDao.deleteBySessionId(sessionId)
    }

    suspend fun clearAllVectors() {
        vectorDao.deleteAll()
    }

    suspend fun getKnowledgeGraphStats(): Pair<Int, Int> {
        return Pair(kgNodeDao.getCount(), kgEdgeDao.getCount())
    }

    suspend fun pruneOrphanSessions(activeSessionIds: List<String>) {
        suspend fun prune() {
            val affected = database?.let { GraphStore(it).collectionsForEvidence(kgEvidenceDao.orphanSessionEvidence(activeSessionIds)) }.orEmpty()
            if (activeSessionIds.isEmpty()) vectorDao.deleteAllMemoryVectors()
            else vectorDao.deleteOrphanBySessionIds(activeSessionIds)
            kgEvidenceDao.pruneSessions(activeSessionIds)
            database?.let { db -> affected.forEach { KgTimelineStore(db).recompute(it) } }
        }
        if (database == null) prune() else database.runInDatabaseTransaction { prune() }
    }

    suspend fun pruneOrphanDocumentKG(activeDocIds: List<String>): Pair<Int, Int> {
        val db = database ?: return kgEvidenceDao.pruneDocuments(activeDocIds)
        return db.runInDatabaseTransaction {
            val docs = kgEvidenceDao.orphanWorkspaceDocumentIds(activeDocIds)
            val affected = KgCollectionRepository(db).collectionIdsForDocuments(docs)
            val result = kgEvidenceDao.pruneDocuments(activeDocIds)
            affected.forEach { KgTimelineStore(db).recompute(it) }
            result
        }
    }

    // ── P0 诊断方法: 支持 MemoryManager 精准定位 "0 results" 根因 ──

    /** vectors 表总行数 */
    suspend fun getTotalVectorCount(): Int = vectorDao.getCount()

    /** 指定 session 下的向量数量 */
    suspend fun getSessionVectorCount(sessionId: String): Int {
        return try {
            vectorDao.getBySessionId(sessionId).size
        } catch (_: Exception) { -1 }
    }

    /** 获取第一条存储向量的维度，用于跨检查询向量是否匹配（LIMIT 1 零全表扫描）。 */
    suspend fun getFirstStoredDimension(): Int? {
        return try {
            val blob = vectorDao.getFirstActiveEmbedding() ?: return null
            blob.size / 4
        } catch (_: Exception) { null }
    }

    companion object {
        fun cosineSimilarity(vecA: FloatArray, vecB: FloatArray): Float {
            if (vecA.size != vecB.size) return 0f
            var dot = 0f
            var magA = 0f
            var magB = 0f
            for (i in vecA.indices) {
                dot += vecA[i] * vecB[i]
                magA += vecA[i] * vecA[i]
                magB += vecB[i] * vecB[i]
            }
            magA = kotlin.math.sqrt(magA)
            magB = kotlin.math.sqrt(magB)
            if (magA == 0f || magB == 0f) return 0f
            return dot / (magA * magB)
        }
    }
}
