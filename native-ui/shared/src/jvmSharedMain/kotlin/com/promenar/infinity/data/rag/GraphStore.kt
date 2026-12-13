package com.promenar.infinity.data.rag

import com.promenar.infinity.data.local.db.runInDatabaseTransaction
import com.promenar.infinity.data.local.db.KgIdentity
import com.promenar.infinity.data.local.db.InfinityDatabase
import com.promenar.infinity.data.local.db.executeBoundSql
import com.promenar.infinity.data.local.db.withReadSql
import com.promenar.infinity.data.local.db.entity.*
import kotlinx.serialization.json.*
import java.util.UUID

/** 实体身份按图谱隔离；业务唯一约束与 Room 事务共同保证并发幂等。 */
class GraphStore(internal val database: InfinityDatabase) {
    suspend fun getGraphSubgraph(request: GraphSubgraphRequest = GraphSubgraphRequest()): GraphSubgraph =
        GraphSubgraphStore(database).load(request)

    suspend fun searchGraphEntities(request: GraphEntitySearchRequest): List<KgNode> =
        GraphSubgraphStore(database).search(request)

    /** 按最近证据时间返回最多 1,000 个会话。 */
    suspend fun getSessionOptions(collectionId: String? = null): List<KgSessionOption> = KgSessionGraphStore(database).getSessionOptions(collectionId)

    /** 返回最早的完整轮次前缀，最多 400 轮、20,000 条实体出现记录。 */
    suspend fun getSessionTurns(sessionId: String): List<KgSessionTurn> = KgSessionGraphStore(database).getSessionTurns(sessionId)

    /** 两类来源分别限额，硬上限各 100 条；非正限额返回空来源。 */
    suspend fun getEntitySources(nodeId: String, limit: Int = 20): KgEntitySources =
        KgSessionGraphStore(database).getEntitySources(nodeId, limit)

    private val nodes get() = database.kgNodeDao()
    private val edges get() = database.kgEdgeDao()
    private val evidence get() = database.kgEvidenceDao()
    private val collections get() = KgCollectionRepository(database)

    suspend fun upsertNode(name: String, type: String = "concept", metadata: String? = null,
        scope: KgScope? = null, sourceType: String = "full", collectionId: String): String = database.runInDatabaseTransaction {
        require(collections.collectionExists(collectionId)) { "图谱不存在" }
        val id = putNode(collectionId, name, type, metadata, source(scope, null, sourceType))
        KgTimelineStore(database).recompute(collectionId)
        id
    }

    private suspend fun putNode(collectionId: String, name: String, type: String, metadata: String?, source: KgSource): String {
        val normalized = KgIdentity.normalize(name)
        val normalizedType = KgIdentity.normalize(type).ifBlank { "concept" }
        require(normalized.isNotBlank() && normalized.length <= 512 && normalizedType.length <= 512) { "实体身份无效" }
        val now = System.currentTimeMillis()
        val exact = nodes.findIdentity(collectionId, normalized, normalizedType)
        val incomingAliases = declaredAliases(metadata).map(KgIdentity::normalize).toSet()
        val aliasMatches = nodes.getByCollection(collectionId).filter { candidate ->
            candidate.id != exact?.id &&
            candidate.type == normalizedType &&
                (normalized in declaredAliases(candidate.metadata).map(KgIdentity::normalize) || candidate.normalizedName in incomingAliases)
        }
        val aliasMatch = if (exact == null) aliasMatches.singleOrNull() else null
        if (exact == null && aliasMatch == null) nodes.insert(KgNodeEntity(UUID.randomUUID().toString(), KgIdentity.display(name), normalizedType, metadata,
            now, now, normalized, collectionId))
        val stored = exact ?: aliasMatch ?: requireNotNull(nodes.findIdentity(collectionId, normalized, normalizedType))
        val mergedMetadata = mergeMetadata(stored.metadata, metadata, extraAlias = name.takeIf { normalized != stored.normalizedName })
        nodes.update(stored.copy(metadata = mergedMetadata, updatedAt = now))
        aliasMatches.filter { it.id != stored.id }.forEach {
            KgEntityResolutionStore(database).linkAlias(collectionId, stored.id, it.id)
        }
        addEvidence(source, nodeId = stored.id)
        return stored.id
    }

    suspend fun createEdge(sourceId: String, targetId: String, relation: String, docId: String? = null,
        weight: Double = 1.0, scope: KgScope? = null, sourceType: String = "full", collectionId: String): String = database.runInDatabaseTransaction {
        require(collections.collectionExists(collectionId)) { "图谱不存在" }
        putEdge(collectionId, sourceId, targetId, relation, weight, source(scope, docId, sourceType))
    }

    private suspend fun putEdge(collectionId: String, sourceId: String, targetId: String, relation: String, weight: Double, source: KgSource): String {
        val sourceNode = nodes.getRawById(sourceId)
        val targetNode = nodes.getRawById(targetId)
        require(sourceNode?.collectionId == collectionId && targetNode?.collectionId == collectionId) { "关系端点必须属于同一图谱" }
        val normalized = KgIdentity.normalize(relation)
        require(normalized.isNotBlank() && normalized.length <= 512 && weight.isFinite() && weight in 0.0..1.0) { "关系或权重无效" }
        edges.insert(KgEdgeEntity(UUID.randomUUID().toString(), sourceId, targetId, KgIdentity.display(relation), weight,
            System.currentTimeMillis(), normalized, collectionId))
        val stored = requireNotNull(edges.findIdentity(collectionId, sourceId, targetId, normalized))
        if (weight > stored.weight) edges.update(stored.copy(weight = weight))
        addEvidence(source, edgeId = stored.id, weight = weight)
        // 关系本身也证明两个端点存在，不能沿用其它来源的单一节点归属。
        addEvidence(source, nodeId = sourceId)
        addEvidence(source, nodeId = targetId)
        return stored.id
    }

    /** 调用方必须持有候选提交的 hash/epoch 与活动任务准入；内部仍保证整图原子写入。 */
    suspend fun commitCandidate(candidate: DocumentIndexCandidate, source: KgSource) = database.runInDatabaseTransaction {
        if (candidate.nodes.isEmpty() && candidate.edges.isEmpty()) return@runInDatabaseTransaction
        val collectionId = collections.resolveDocumentForWrite(requireNotNull(source.docId) { "文档图谱缺少文档 ID" })
        val mapping = candidate.nodes.associate { it.id to putNode(collectionId, it.name, it.type, it.metadata, source) }
        candidate.edges.forEach { edge ->
            val storedEdge = putEdge(collectionId, requireNotNull(mapping[edge.sourceId]) { "候选关系缺少源节点" },
                requireNotNull(mapping[edge.targetId]) { "候选关系缺少目标节点" }, edge.relation, edge.weight, source)
            candidate.edgeMentions[edge.id]?.let { mention ->
                val evidenceId = evidenceId(source, edgeId = storedEdge)
                val parts = listOf(storedEdge, evidenceId, mention.windowIndex.toString(), mention.charStart.toString(),
                    mention.charEnd.toString(), mention.kind, mention.family.orEmpty(), mention.quote.orEmpty(), mention.flashback.toString())
                val id = kgSha256(Json.encodeToString(ListSerializer(), parts))
                database.executeBoundSql("INSERT OR IGNORE INTO kg_edge_mentions(id,edge_id,evidence_id,doc_id,window_index,char_start,char_end,kind,family,quote,task_id,content_hash,position_coarse,flashback) VALUES(?,?,?,?,?,?,?,?,?,?,?,?,?,?)",
                    arrayOf<Any?>(id, storedEdge, evidenceId, source.docId, mention.windowIndex, mention.charStart,
                        mention.charEnd, mention.kind, mention.family, mention.quote, source.taskId, source.contentHash,
                        if (mention.positionCoarse) 1 else 0, if (mention.flashback) 1 else 0))
            }
        }
        KgTimelineStore(database).recompute(collectionId)
    }

    /**
     * 以一轮会话图谱抽取结果替换该轮已有证据。所属助手消息已不存在（抽取期间被删除）时不写入并返回 false。
     */
    suspend fun replaceTurn(sessionId: String, messageId: String, contentHash: String, graph: ValidatedGraph, expectedCollectionId: String? = null): Boolean =
        database.runInDatabaseTransaction {
            val message = database.messageDao().getById(messageId)
            if (message == null || message.sessionId != sessionId) return@runInDatabaseTransaction false
            val binding = collections.readBinding(sessionId)
            if (!binding.writable || (expectedCollectionId != null && expectedCollectionId != binding.collectionId)) return@runInDatabaseTransaction false
            collections.ensureSessionCollectionIfNeeded(sessionId, binding.collectionId)
            val previous = evidence.evidenceForMessageInCollection(messageId, binding.collectionId)
            previous.map { it.id }.chunked(400).forEach { evidence.deleteByIds(it) }
            val source = KgSource("session", sessionId = sessionId, contentHash = contentHash, messageId = messageId)
            val ids = graph.nodes.associate { ValidatedGraph.identity(it.name, it.type) to putNode(binding.collectionId, it.name, it.type, it.metadata, source) }
            graph.edges.forEach { edge ->
                val from = requireNotNull(graph.resolveEndpoint(edge.source, edge.sourceType))
                val to = requireNotNull(graph.resolveEndpoint(edge.target, edge.targetType))
                putEdge(binding.collectionId, ids.getValue(ValidatedGraph.identity(from.name, from.type)),
                    ids.getValue(ValidatedGraph.identity(to.name, to.type)), edge.relation, edge.weight, source)
            }
            evidence.collectAffected(previous)
            KgTimelineStore(database).recompute(binding.collectionId)
            true
        }

    suspend fun captureJitSources(results: List<SearchResult>): List<KgJitSource> = database.runInDatabaseTransaction {
        results.groupBy { it.docId }.map { (docId, chunks) ->
            if (docId == null) KgJitSource(null, kgSha256(chunks.joinToString("\u0000") { it.content }), null)
            else {
                val file = database.fileEntryDao().findActiveByUuid(docId)?.takeUnless { it.inRecycleBin || it.isDirectory }
                // 无法核验文档版本时只返回即时结果，不把未知来源写成会话知识。
                val matches = file != null && chunks.all { chunk ->
                    val expected = chunk.documentContentHash ?: documentContentHashFromVectorMetadata(chunk.metadata)
                    if (expected != null) expected == file.hash else {
                        val vector = database.vectorDao().getById(chunk.id)
                        vector?.docId == docId && vector.content == chunk.content &&
                            (vector.updatedAt ?: vector.createdAt) >= file.updatedAt
                    }
                }
                KgJitSource(docId, file?.hash.orEmpty(), file?.updatedAt?.takeIf { matches })
            }
        }
    }

    /** 缓存与证据在同一事务内提交，删除、回收或版本变化后的后台结果不得重新落库。 */
    suspend fun persistJit(result: MicroGraphResult, sources: List<KgJitSource>, sessionId: String,
        cache: KgJitCacheEntity, collectionId: String): Boolean = database.runInDatabaseTransaction {
        val binding = collections.readBinding(sessionId)
        if (!binding.writable || binding.collectionId != collectionId) return@runInDatabaseTransaction false
        collections.ensureSessionCollectionIfNeeded(sessionId, collectionId)
        if (sources.isEmpty()) return@runInDatabaseTransaction false
        for (source in sources) {
            val docId = source.docId ?: continue
            val file = database.fileEntryDao().findActiveByUuid(docId)
            if (source.epoch == null || file == null || file.inRecycleBin || file.hash != source.contentHash || file.updatedAt != source.epoch) {
                return@runInDatabaseTransaction false
            }
        }
        database.kgJitCacheDao().deleteExpired(System.currentTimeMillis())
        database.kgJitCacheDao().insert(cache)
        evidence.insertCacheSources(sources.mapNotNull { source ->
            source.docId?.let { KgJitCacheSourceEntity(cache.cacheKey, it, source.contentHash) }
        })
        sources.forEach { input ->
            val source = KgSource("jit", input.docId, sessionId, input.contentHash, cache.cacheKey, input.docId != null)
            val graph = ValidatedGraph.from(result.nodes, result.edges)
            val ids = graph.nodes.associate { ValidatedGraph.identity(it.name, it.type) to putNode(collectionId, it.name, it.type, it.metadata, source) }
            graph.edges.forEach { edge ->
                val from = requireNotNull(graph.resolveEndpoint(edge.source, edge.sourceType))
                val to = requireNotNull(graph.resolveEndpoint(edge.target, edge.targetType))
                putEdge(collectionId, ids.getValue(ValidatedGraph.identity(from.name, from.type)),
                    ids.getValue(ValidatedGraph.identity(to.name, to.type)), edge.relation, edge.weight, source)
            }
        }
        true
    }

    suspend fun updateNode(id: String, updates: KgNodeUpdate) = database.runInDatabaseTransaction {
        val current = nodes.getById(id) ?: return@runInDatabaseTransaction
        require(collections.collectionExists(current.collectionId)) { "图谱不存在" }
        val name = KgIdentity.display(updates.name ?: current.name)
        val type = KgIdentity.normalize(updates.type ?: current.type)
        require(name.isNotBlank() && name.length <= 512 && type.isNotBlank() && type.length <= 512)
        val target = nodes.findIdentity(current.collectionId, KgIdentity.normalize(name), type)
        if (target != null && target.id != id) mergeInto(id, target)
        else nodes.update(current.copy(name = name, type = type, normalizedName = KgIdentity.normalize(name), updatedAt = System.currentTimeMillis()))
        KgTimelineStore(database).recompute(current.collectionId)
    }

    suspend fun mergeNodes(sourceId: String, targetName: String) = database.runInDatabaseTransaction {
        val source = nodes.getById(sourceId) ?: return@runInDatabaseTransaction
        require(collections.collectionExists(source.collectionId)) { "图谱不存在" }
        val target = nodes.findIdentity(source.collectionId, KgIdentity.normalize(targetName), source.type)
            ?: throw IllegalArgumentException("目标实体不存在或类型不一致")
        if (sourceId != target.id) mergeInto(sourceId, target)
        KgTimelineStore(database).recompute(source.collectionId)
    }

    private suspend fun mergeInto(sourceId: String, target: KgNodeEntity) {
        require(nodes.getRawById(sourceId)?.collectionId == target.collectionId) { "不能跨图谱合并实体" }
        evidence.getForNode(sourceId).forEach { copyEvidence(it, nodeId = target.id) }
        edges.getRawByNodeId(sourceId).forEach { edge ->
            val source = if (edge.sourceId == sourceId) target.id else edge.sourceId
            val destination = if (edge.targetId == sourceId) target.id else edge.targetId
            val existing = edges.findIdentity(edge.collectionId, source, destination, edge.normalizedRelation)
            if (existing == null || existing.id == edge.id) edges.update(edge.copy(sourceId = source, targetId = destination))
            else {
                evidence.getForEdges(listOf(edge.id)).forEach { copyEvidence(it, edgeId = existing.id) }
                edges.update(existing.copy(weight = maxOf(existing.weight, edge.weight)))
                edges.deleteById(edge.id)
            }
        }
        val original = nodes.getRawById(sourceId)
        nodes.update(target.copy(metadata = mergeMetadata(target.metadata, original?.metadata), updatedAt = System.currentTimeMillis()))
        nodes.deleteById(sourceId)
    }

    private suspend fun copyEvidence(row: KgEvidenceEntity, nodeId: String? = null, edgeId: String? = null) {
        val source = KgSource(row.sourceType, row.docId, row.sessionId, row.contentHash, row.taskId, row.workspaceDocument, row.messageId)
        addEvidence(source, nodeId, edgeId, row.createdAt, row.weight)
        if (edgeId != null && row.edgeId != null) {
            val nextEvidence = evidenceId(source, edgeId = edgeId)
            val mentions = database.withReadSql(
                "SELECT doc_id,window_index,char_start,char_end,kind,family,quote,task_id,content_hash,position_coarse,flashback FROM kg_edge_mentions WHERE evidence_id=?",
                arrayOf(row.id),
            ) { cursor ->
                buildList {
                    while (cursor.step()) {
                        val parts = listOf(edgeId, nextEvidence, cursor.getInt(1).toString(), cursor.getInt(2).toString(),
                            cursor.getInt(3).toString(), cursor.getString(4), cursor.getNullableString(5).orEmpty(),
                            cursor.getNullableString(6).orEmpty(), (cursor.getInt(10) != 0).toString())
                        add(arrayOf<Any?>(kgSha256(Json.encodeToString(ListSerializer(), parts)), edgeId, nextEvidence, cursor.getString(0),
                                cursor.getInt(1), cursor.getInt(2), cursor.getInt(3), cursor.getString(4), cursor.getNullableString(5),
                                cursor.getNullableString(6), cursor.getString(7), cursor.getString(8), cursor.getInt(9), cursor.getInt(10)))
                    }
                }
            }
            for (args in mentions) {
                database.executeBoundSql(
                    "INSERT OR IGNORE INTO kg_edge_mentions(id,edge_id,evidence_id,doc_id,window_index,char_start,char_end,kind,family,quote,task_id,content_hash,position_coarse,flashback) VALUES(?,?,?,?,?,?,?,?,?,?,?,?,?,?)",
                    args,
                )
            }
        }
    }

    /** 只移动已有证据，并保留身份与元数据；调用方在同一事务中删除旧证据。 */
    internal suspend fun relocateEvidence(row: KgEvidenceEntity, collectionId: String) {
        suspend fun relocateNode(originalId: String): String {
            val original = requireNotNull(nodes.getRawById(originalId))
            nodes.insert(original.copy(id = UUID.randomUUID().toString(), collectionId = collectionId))
            val target = requireNotNull(nodes.findIdentity(collectionId, original.normalizedName, original.type))
            nodes.update(target.copy(metadata = mergeMetadata(target.metadata, original.metadata)))
            return target.id
        }
        val node = row.nodeId
        if (node != null) {
            copyEvidence(row, nodeId = relocateNode(node))
        } else {
            val edge = requireNotNull(edges.getRawById(requireNotNull(row.edgeId)))
            val source = relocateNode(edge.sourceId)
            val target = relocateNode(edge.targetId)
            edges.insert(edge.copy(id = UUID.randomUUID().toString(), collectionId = collectionId, sourceId = source, targetId = target))
            val stored = requireNotNull(edges.findIdentity(collectionId, source, target, edge.normalizedRelation))
            if (edge.weight > stored.weight) edges.update(stored.copy(weight = edge.weight))
            copyEvidence(row, edgeId = stored.id)
        }
    }

    suspend fun deleteNode(id: String) = database.runInDatabaseTransaction {
        val collectionId = nodes.getRawById(id)?.collectionId
        val attached = edges.getRawByNodeId(id)
        val affected = evidence.getForNode(id) + attached.map { it.id }.chunked(400).flatMap { evidence.getForEdges(it) }
        attached.forEach { edges.deleteById(it.id) }
        nodes.deleteById(id)
        evidence.collectNodes()
        affected.mapNotNull { it.docId }.distinct().forEach { evidence.collectDocumentMember(it) }
        evidence.collectEmptyCollections()
        collectionId?.let { KgTimelineStore(database).recompute(it) }
        Unit
    }

    suspend fun updateEdge(id: String, updates: KgEdgeUpdate) = database.runInDatabaseTransaction {
        val current = edges.getById(id) ?: return@runInDatabaseTransaction
        require(collections.collectionExists(current.collectionId)) { "图谱不存在" }
        val relation = KgIdentity.display(updates.relation ?: current.relation)
        val weight = updates.weight ?: current.weight
        require(relation.isNotBlank() && relation.length <= 512 && weight.isFinite() && weight in 0.0..1.0)
        // 手动编辑作用于这条关系当前全部来源；重新归一关系时逐条保留来源置信度。
        if (updates.weight != null) evidence.setEdgeWeights(id, weight)
        val target = edges.findIdentity(current.collectionId, current.sourceId, current.targetId, KgIdentity.normalize(relation))
        if (target != null && target.id != id) {
            evidence.getForEdges(listOf(id)).forEach { copyEvidence(it, edgeId = target.id) }
            edges.update(target.copy(weight = maxOf(target.weight, weight)))
            edges.deleteById(id)
        } else edges.update(current.copy(relation = relation, normalizedRelation = KgIdentity.normalize(relation), weight = weight))
        KgTimelineStore(database).recompute(current.collectionId)
    }

    suspend fun clearGraphForDoc(docId: String, preserveOrder: Boolean = false) = database.runInDatabaseTransaction {
        val affected = collections.collectionIdsForDocuments(listOf(docId))
        val saved = if (!preserveOrder) null else database.withReadSql(
            "SELECT c.id,c.kind,c.title,c.root_ref,c.created_at,m.order_key,m.order_source FROM kg_collection_members m " +
                "JOIN kg_collections c ON c.id=m.collection_id WHERE m.doc_id=?", arrayOf(docId),
        ) { cursor ->
            if (!cursor.step()) null else arrayOf<Any?>(cursor.getString(0), cursor.getString(1), cursor.getString(2),
                if (cursor.isNull(3)) null else cursor.getString(3), cursor.getLong(4),
                if (cursor.isNull(5)) null else cursor.getString(5), if (cursor.isNull(6)) null else cursor.getString(6))
        }
        evidence.clearDocument(docId)
        if (saved != null) {
            database.executeBoundSql("INSERT OR IGNORE INTO kg_collections(id,kind,title,root_ref,created_at) VALUES(?,?,?,?,?)", saved.copyOfRange(0, 5))
            database.executeBoundSql("INSERT OR IGNORE INTO kg_collection_members(doc_id,collection_id,order_key,order_source) VALUES(?,?,?,?)",
                arrayOf<Any?>(docId, saved[0], saved[5], saved[6]))
        }
        affected.forEach { KgTimelineStore(database).recompute(it) }
    }

    internal suspend fun collectionsForEvidence(rows: List<KgEvidenceEntity>): Set<String> {
        val edgeCollections = rows.mapNotNull { it.edgeId }.distinct().mapNotNull { edges.getRawById(it)?.collectionId }
        val nodeCollections = rows.mapNotNull { it.nodeId }.distinct().mapNotNull { nodes.getRawById(it)?.collectionId }
        return (edgeCollections + nodeCollections).toSet()
    }

    suspend fun recomputeSessionGraph(sessionId: String) = database.runInDatabaseTransaction {
        collectionsForEvidence(evidence.affectedBySession(sessionId)).forEach { KgTimelineStore(database).recompute(it) }
    }

    suspend fun clearSessionGraph(sessionId: String) = database.runInDatabaseTransaction {
        val affected = collectionsForEvidence(evidence.affectedBySession(sessionId))
        evidence.clearSession(sessionId)
        affected.forEach { KgTimelineStore(database).recompute(it) }
    }

    suspend fun clearMessageGraph(messageId: String): Pair<Int, Int> = database.runInDatabaseTransaction {
        val affected = collectionsForEvidence(evidence.affectedByMessage(messageId))
        val result = evidence.clearMessage(messageId)
        affected.forEach { KgTimelineStore(database).recompute(it) }
        result
    }

    suspend fun clearSessionMemoryJit(sessionId: String): Pair<Int, Int> = database.runInDatabaseTransaction {
        val affected = collectionsForEvidence(evidence.affectedBySessionMemoryJit(sessionId))
        val result = evidence.clearSessionMemoryJit(sessionId)
        affected.forEach { KgTimelineStore(database).recompute(it) }
        result
    }

    suspend fun purgeOrphanTurns(): Pair<Int, Int> = database.runInDatabaseTransaction {
        val affected = collectionsForEvidence(evidence.orphanTurnEvidence())
        val result = evidence.purgeOrphanTurns()
        affected.forEach { KgTimelineStore(database).recompute(it) }
        result
    }
    suspend fun deleteEdge(id: String) = database.runInDatabaseTransaction {
        val collectionId = edges.getRawById(id)?.collectionId
        val affected = evidence.getForEdges(listOf(id))
        edges.deleteById(id)
        evidence.collectNodes()
        affected.mapNotNull { it.docId }.distinct().forEach { evidence.collectDocumentMember(it) }
        evidence.collectEmptyCollections()
        collectionId?.let { KgTimelineStore(database).recompute(it) }
        Unit
    }
    suspend fun getAllNodes(): List<KgNode> = database.runInDatabaseTransaction {
        val rows = nodes.getAll()
        val mappings = rows.map { it.collectionId }.distinct().associateWith { KgEntityResolutionStore(database).canonicalIds(it) }
        val byId = rows.associateBy { it.id }
        rows.map { row -> (mappings[row.collectionId]?.get(row.id)?.let(byId::get) ?: row).toModel() }.distinctBy { it.id }
    }
    suspend fun getEdgesForNode(nodeId: String): List<KgEdge> = database.runInDatabaseTransaction {
        val node = nodes.getRawById(nodeId) ?: return@runInDatabaseTransaction emptyList()
        val canonical = KgEntityResolutionStore(database).canonicalIds(node.collectionId)
        val root = canonical[nodeId] ?: nodeId
        val ids = canonical.filterValues { it == root }.keys.ifEmpty { setOf(nodeId) }
        val rows = ids.flatMap { edges.getByNodeId(it) }.distinctBy { it.id }
        mergeResolvedEdges(modelEdges(rows), canonical)
    }

    suspend fun getGraphData(docIds: List<String>? = null, sessionId: String? = null): GraphData = database.runInDatabaseTransaction {
        val boundCollection = sessionId?.let { collections.readBinding(it).collectionId }
        val selectedEdges = when {
            docIds != null -> docIds.distinct().chunked(400).flatMap { edges.getByDocIds(it) }
                .distinctBy { it.id }.filter { boundCollection == null || it.collectionId == boundCollection }
            boundCollection != null -> edges.getByCollection(boundCollection)
            else -> edges.getAll()
        }
        val selectedNodes = when {
            docIds != null -> docIds.distinct().chunked(400).flatMap { nodes.getByDocIds(it) }
                .distinctBy { it.id }.filter { boundCollection == null || it.collectionId == boundCollection }
            boundCollection != null -> nodes.getByCollection(boundCollection)
            else -> nodes.getAll()
        }
        val mappings = (selectedNodes.map { it.collectionId } + selectedEdges.map { it.collectionId }).distinct()
            .associateWith { KgEntityResolutionStore(database).canonicalIds(it) }
        val allNodes = selectedNodes.associateBy { it.id }
        val mappedNodes = selectedNodes.map { node ->
            val id = mappings[node.collectionId]?.get(node.id) ?: node.id
            (allNodes[id] ?: nodes.getRawById(id) ?: node).toModel()
        }.distinctBy { it.id }
        val edgeCollections = selectedEdges.associate { it.id to it.collectionId }
        val canonical = mappings.values.flatMap { it.entries }.associate { it.key to it.value }
        GraphData(mappedNodes, mergeResolvedEdges(modelEdges(selectedEdges, docIds), canonical, edgeCollections))
    }

    private fun mergeResolvedEdges(rows: List<KgEdge>, canonical: Map<String, String>, collections: Map<String, String> = emptyMap()): List<KgEdge> =
        rows.map { it.copy(sourceId = canonical[it.sourceId] ?: it.sourceId, targetId = canonical[it.targetId] ?: it.targetId) }
            .groupBy { listOf(collections[it.id].orEmpty(), it.sourceId, it.targetId, KgIdentity.normalize(it.relation)) }
            .values.map { group ->
                val documents = group.flatMap { it.documentIds }.distinct().sorted()
                group.first().copy(weight = group.maxOf { it.weight }, docId = documents.singleOrNull(), documentIds = documents)
            }

    suspend fun getDocumentOptions(): List<KgDocumentOption> = database.runInDatabaseTransaction {
        edges.getActiveDocumentOptions().map { KgDocumentOption(it.docId, it.title) }
    }

    private suspend fun modelEdges(rows: List<KgEdgeEntity>, docIds: List<String>? = null, sessionId: String? = null): List<KgEdge> {
        val sources = rows.chunked(400).flatMap { evidence.getActiveForEdges(it.map { edge -> edge.id }) }.groupBy { it.edgeId }
        return rows.map { edge ->
            val selected = sources[edge.id].orEmpty().filter { (docIds == null || it.docId in docIds) && (sessionId == null || it.sessionId == sessionId) }
            KgEdge(edge.id, edge.sourceId, edge.targetId, edge.relation, selected.mapNotNull { it.weight }.maxOrNull() ?: edge.weight,
                selected.mapNotNull { it.docId }.distinct().singleOrNull(),
                if (selected.any { it.sourceType == "document" }) "full" else selected.firstOrNull()?.sourceType ?: "legacy", edge.createdAt,
                selected.mapNotNull { it.docId }.distinct().sorted())
        }
    }

    private suspend fun addEvidence(source: KgSource, nodeId: String? = null, edgeId: String? = null, createdAt: Long = System.currentTimeMillis(), weight: Double? = null) {
        require((nodeId == null) != (edgeId == null))
        val id = evidenceId(source, nodeId, edgeId)
        evidence.insert(KgEvidenceEntity(id, nodeId, edgeId, source.type, source.docId, source.sessionId,
            source.contentHash, source.taskId, createdAt, source.workspaceDocument, weight, source.messageId))
        if (weight != null) evidence.increaseWeight(id, weight)
    }

    private fun evidenceId(source: KgSource, nodeId: String? = null, edgeId: String? = null): String {
        val parts = listOf(nodeId.orEmpty(), edgeId.orEmpty(), source.type, source.docId.orEmpty(),
            source.sessionId.orEmpty(), source.contentHash, source.taskId) + listOfNotNull(source.messageId)
        return kgSha256(Json.encodeToString(ListSerializer(), parts))
    }

    private fun source(scope: KgScope?, docId: String?, type: String): KgSource {
        val document = docId ?: scope?.docId
        return KgSource(when { type == "jit" -> "jit"; document != null -> "document"; scope?.sessionId != null -> "session"; else -> "legacy" },
            document, scope?.sessionId, scope?.contentHash.orEmpty(), scope?.taskId.orEmpty(), scope?.workspaceDocument ?: false,
            scope?.messageId.takeIf { document == null })
    }

    private fun declaredAliases(metadata: String?): List<String> = runCatching {
        (Json.parseToJsonElement(metadata.orEmpty()).jsonObject["aliases"] as? JsonArray)
            ?.mapNotNull { (it as? JsonPrimitive)?.contentOrNull } ?: emptyList()
    }.getOrDefault(emptyList())

    private fun mergeMetadata(old: String?, added: String?, extraAlias: String? = null): String {
        fun parse(value: String?) = runCatching { Json.parseToJsonElement(value.orEmpty()).jsonObject }.getOrDefault(JsonObject(emptyMap()))
        val merged = (parse(old) + parse(added)).toMutableMap()
        val aliases = (declaredAliases(old) + declaredAliases(added) + listOfNotNull(extraAlias)).distinctBy(KgIdentity::normalize)
        if (aliases.isNotEmpty()) merged["aliases"] = JsonArray(aliases.map(::JsonPrimitive))
        return JsonObject(merged).toString()
    }

    private fun KgNodeEntity.toModel() = KgNode(id, name, type, metadata, "full", createdAt)
    private fun ListSerializer() = kotlinx.serialization.builtins.ListSerializer(kotlinx.serialization.serializer<String>())
}

data class KgDocumentOption(val docId: String, val title: String)
data class KgSource(val type: String, val docId: String? = null, val sessionId: String? = null,
    val contentHash: String = "", val taskId: String = "", val workspaceDocument: Boolean = false,
    /** 会话证据所属轮次的助手消息；消息删除后证据不可见。 */
    val messageId: String? = null)
data class KgJitSource(val docId: String?, val contentHash: String, val epoch: Long?)
data class KgScope(val sessionId: String? = null, val agentId: String? = null, val messageId: String? = null,
    val docId: String? = null, val contentHash: String = "", val taskId: String = "", val workspaceDocument: Boolean = false)
data class KgNodeUpdate(val name: String? = null, val type: String? = null)
data class KgEdgeUpdate(val relation: String? = null, val weight: Double? = null)
data class GraphData(val nodes: List<KgNode>, val edges: List<KgEdge>)
