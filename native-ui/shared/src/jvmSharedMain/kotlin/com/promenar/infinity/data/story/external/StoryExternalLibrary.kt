package com.promenar.infinity.data.story.external

import com.promenar.infinity.data.local.db.withReadSql
import com.promenar.infinity.data.local.db.InfinityDatabase
import com.promenar.infinity.data.local.db.SINGLE_SESSION_PREDICATE
import com.promenar.infinity.data.local.db.dao.ACTIVE_KG_EVIDENCE
import com.promenar.infinity.data.local.db.dao.SINGLE_VECTOR_DOMAIN
import com.promenar.infinity.data.rag.SUPPORTED_DOCUMENT_REFERENCE_MIME_TYPES
import com.promenar.infinity.data.rag.KgCollectionArticle
import com.promenar.infinity.data.rag.KgCollectionOrder
import com.promenar.infinity.data.rag.RetrievalScopeResolver
import java.nio.ByteBuffer
import java.security.MessageDigest

data class StoryExternalCollectionCandidate(
    val id: String, val kind: String, val title: String, val documentCount: Int,
    val vectorizedCount: Int, val nodeCount: Int, val edgeCount: Int,
)
data class StoryExternalChapterItem(val docId: String, val title: String, val ordinal: Int)
data class StoryExternalFileCandidate(
    val uuid: String, val name: String, val isDirectory: Boolean, val parentUuid: String?,
    val mimeType: String?, val vectorized: Boolean, val kgExtracted: Boolean,
)
data class StoryExternalEntityCandidate(val nodeId: String, val name: String, val type: String, val evidenceCount: Int)
data class StoryExternalMountDiagnostic(
    val id: String, val kind: String, val title: String, val available: Boolean, val statusMessage: String,
    val cutoffDocId: String? = null, val cutoffTitle: String? = null,
    val cutoffOrdinal: Int? = null, val totalChapters: Int? = null,
)

internal data class StoryLibraryCollection(val id: String, val kind: String, val title: String)

internal class StoryExternalLibrary(private val db: InfinityDatabase) {
    private val order = KgCollectionOrder(db)

    private companion object {
        const val BATCH = 900
        const val COLLECTIONS = "SELECT id,kind,title FROM kg_collections WHERE kind IN ('work','shared') AND id NOT LIKE 'session:%'"
        const val LIBRARY_ROOTS = "SELECT workspace_root_uuid FROM sessions WHERE agent_id='${RetrievalScopeResolver.KNOWLEDGE_BASE_AGENT_ID}' " +
            "AND $SINGLE_SESSION_PREDICATE AND workspace_root_uuid!=''"
        const val DIRECT_EVIDENCE = "$ACTIVE_KG_EVIDENCE AND p.message_id IS NULL AND p.source_type!='jit'"
        const val FILES = "SELECT uuid,name,is_directory,parent_uuid,mime_type,vectorized_at IS NOT NULL,kg_extracted_at IS NOT NULL " +
            "FROM workspace_files WHERE in_recycle_bin=0 AND workspace_root_uuid IN ($LIBRARY_ROOTS)"
    }

    suspend fun collections(ids: Collection<String>? = null): List<StoryLibraryCollection> {
        suspend fun select(filter: String, args: List<String>, limit: String = "") =
            db.withReadSql("$COLLECTIONS $filter ORDER BY title,id $limit", args.toTypedArray()) { rows ->
                buildList {
                    while (rows.step()) add(StoryLibraryCollection(rows.getString(0), rows.getString(1), rows.getString(2)))
                }
            }
        return if (ids == null) select("", emptyList(), "LIMIT 500")
        else ids.distinct().chunked(BATCH).flatMap { select("AND id IN (${markers(it.size)})", it) }
    }

    suspend fun listFiles(): List<StoryExternalFileCandidate> = selectFiles("", emptyList(), "LIMIT 5000")

    suspend fun files(ids: Collection<String>): List<StoryExternalFileCandidate> =
        ids.distinct().chunked(BATCH).flatMap { selectFiles("AND uuid IN (${markers(it.size)})", it) }

    private suspend fun selectFiles(filter: String, ids: List<String>, limit: String = ""): List<StoryExternalFileCandidate> {
        val types = SUPPORTED_DOCUMENT_REFERENCE_MIME_TYPES.toList()
        val sql = "$FILES AND (is_directory=1 OR mime_type IN (${markers(types.size)})) $filter ORDER BY name,uuid $limit"
        return db.withReadSql(sql, (types + ids).toTypedArray()) { c ->
            buildList {
                while (c.step()) {
                    add(StoryExternalFileCandidate(c.getString(0), c.getString(1), c.getInt(2) != 0,
                        c.getNullableString(3), c.getNullableString(4), c.getInt(5) != 0, c.getInt(6) != 0))
                }
            }
        }
    }

    suspend fun chapters(collectionId: String): List<KgCollectionArticle> {
        val ordered = order.list(collectionId)
        val live = files(ordered.map { it.docId }).filterNot { it.isDirectory }.mapTo(hashSetOf()) { it.uuid }
        return ordered.filter { it.docId in live }.mapIndexed { index, row -> row.copy(ordinal = index + 1) }
    }

    suspend fun descendantDocuments(folders: Collection<String>): Set<String> {
        val types = SUPPORTED_DOCUMENT_REFERENCE_MIME_TYPES.toList()
        return folders.distinct().chunked(BATCH).flatMapTo(linkedSetOf()) { ids ->
            val sql = """WITH RECURSIVE tree(id,root) AS (
                SELECT uuid,workspace_root_uuid FROM workspace_files WHERE uuid IN (${markers(ids.size)})
                    AND workspace_root_uuid IN ($LIBRARY_ROOTS) AND is_directory=1 AND in_recycle_bin=0
                UNION SELECT w.uuid,w.workspace_root_uuid FROM workspace_files w JOIN tree t ON w.parent_uuid=t.id
                    AND w.workspace_root_uuid=t.root WHERE w.in_recycle_bin=0)
                SELECT w.uuid FROM tree t JOIN workspace_files w ON w.uuid=t.id
                    WHERE w.is_directory=0 AND w.mime_type IN (${markers(types.size)}) ORDER BY w.uuid"""
            db.withReadSql(sql, (ids + types).toTypedArray()) { c ->
                buildList { while (c.step()) add(c.getString(0)) }
            }
        }
    }

    suspend fun candidate(collection: StoryLibraryCollection, files: List<StoryExternalFileCandidate>): StoryExternalCollectionCandidate {
        val nodes = hashSetOf<String>()
        val edges = hashSetOf<String>()
        files.map { it.uuid }.chunked(BATCH).forEach { ids ->
            val sql = """SELECT DISTINCT n.id,e.id,e.source_id,e.target_id FROM kg_evidence p
                LEFT JOIN kg_nodes n ON n.id=p.node_id AND n.collection_id=?
                LEFT JOIN kg_edges e ON e.id=p.edge_id AND e.collection_id=?
                WHERE (n.id IS NOT NULL OR e.id IS NOT NULL) AND p.doc_id IN (${markers(ids.size)})
                AND $DIRECT_EVIDENCE"""
            db.withReadSql(sql, (listOf(collection.id, collection.id) + ids).toTypedArray()) { c ->
                while (c.step()) {
                    if (!c.isNull(0)) nodes += c.getString(0)
                    if (!c.isNull(1)) {
                        edges += c.getString(1)
                        nodes += c.getString(2)
                        nodes += c.getString(3)
                    }
                }
            }
        }
        return StoryExternalCollectionCandidate(collection.id, collection.kind, collection.title,
            files.size, files.count { it.vectorized }, nodes.size, edges.size)
    }

    suspend fun characters(collectionId: String, docIds: Set<String>, limit: Int): List<StoryExternalEntityCandidate> =
        docIds.chunked(BATCH).flatMap { batch ->
            // 目录仅统计具有直接文档证据的实体，避免聚合跨章节的即时抽取。
            val sql = """SELECT n.id,n.name,n.type,COUNT(DISTINCT p.id)
                FROM kg_nodes n JOIN kg_evidence p ON p.node_id=n.id
                WHERE n.collection_id=? AND p.doc_id IN (${markers(batch.size)})
                  AND $DIRECT_EVIDENCE GROUP BY n.id,n.name,n.type"""
            db.withReadSql(sql, (listOf(collectionId) + batch).toTypedArray()) { c ->
                buildList {
                    while (c.step()) add(StoryExternalEntityCandidate(c.getString(0), c.getString(1), c.getString(2), c.getInt(3)))
                }
            }
        }.groupBy { it.nodeId }.values.map { rows -> rows.first().copy(evidenceCount = rows.sumOf { it.evidenceCount }) }
            .sortedWith(compareByDescending<StoryExternalEntityCandidate> { it.evidenceCount }.thenBy { it.name }.thenBy { it.nodeId })
            .take(limit)

    suspend fun evidenceFingerprint(docIds: Set<String>, vectorIds: Set<String>, graph: Boolean): String {
        val digest = StorySourceDigest()
        suspend fun addRows(label: String, ids: Set<String>, select: (String) -> String) {
            digest.add(label)
            ids.sorted().chunked(BATCH).forEach { batch ->
                db.withReadSql(select(markers(batch.size)), batch.toTypedArray()) { c ->
                    while (c.step()) {
                        digest.add(c.columnCount.toString())
                        repeat(c.columnCount) { index -> digest.add(c.getNullableString(index)) }
                    }
                }
            }
            digest.add(null)
        }
        addRows("文件", docIds) { bound ->
            "SELECT uuid,hash,vector_version,kg_version,in_recycle_bin FROM workspace_files WHERE uuid IN ($bound) ORDER BY uuid"
        }
        addRows("片段", vectorIds) { bound ->
            "SELECT id,doc_id,file_uuid,session_id,version,content,metadata FROM vectors " +
                "WHERE id IN ($bound) AND stale=0 AND $SINGLE_VECTOR_DOMAIN ORDER BY id"
        }
        if (graph) {
            addRows("图谱证据", docIds) { bound ->
                """SELECT p.id,p.doc_id,p.task_id,p.content_hash,p.weight,p.node_id,p.edge_id,
                    n.collection_id,n.name,n.type,e.collection_id,e.relation,
                    s.collection_id,s.name,s.type,t.collection_id,t.name,t.type
                    FROM kg_evidence p
                    LEFT JOIN kg_nodes n ON n.id=p.node_id LEFT JOIN kg_edges e ON e.id=p.edge_id
                    LEFT JOIN kg_nodes s ON s.id=e.source_id LEFT JOIN kg_nodes t ON t.id=e.target_id
                    WHERE p.doc_id IN ($bound) AND $DIRECT_EVIDENCE ORDER BY p.id"""
            }
            addRows("图谱事件", docIds) { bound ->
                """SELECT m.id,m.evidence_id,m.doc_id,m.window_index,m.char_start,m.kind,m.family,m.flashback
                    FROM kg_edge_mentions m JOIN kg_evidence p ON p.id=m.evidence_id
                    WHERE m.doc_id IN ($bound) AND $DIRECT_EVIDENCE ORDER BY m.id"""
            }
        }
        return digest.finish()
    }

    private fun markers(count: Int) = List(count) { "?" }.joinToString()
}

internal fun orderFingerprint(chapters: List<KgCollectionArticle>): String =
    StorySourceDigest().apply { chapters.forEach { add(it.docId) } }.finish()

private class StorySourceDigest {
    private val digest = MessageDigest.getInstance("SHA-256")
    private val size = ByteBuffer.allocate(Int.SIZE_BYTES)

    fun add(value: String?) {
        val bytes = value?.toByteArray(Charsets.UTF_8)
        digest.update(size.putInt(0, bytes?.size ?: -1).array())
        if (bytes != null) digest.update(bytes)
    }

    fun finish(): String = digest.digest().joinToString("") { "%02x".format(it) }
}
