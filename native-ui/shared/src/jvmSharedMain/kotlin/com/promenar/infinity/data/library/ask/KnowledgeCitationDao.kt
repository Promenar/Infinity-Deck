package com.promenar.infinity.data.library.ask

import androidx.room.ColumnInfo
import androidx.room.Dao
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import com.promenar.infinity.data.local.db.entity.FileEntry
import com.promenar.infinity.data.local.db.entity.MessageEntity
import com.promenar.infinity.data.local.db.entity.SessionEntity
import com.promenar.infinity.data.memory.LongTermMemoryEntity
import kotlinx.coroutines.flow.Flow

@Entity(
    tableName = "knowledge_citations",
    foreignKeys = [
        ForeignKey(entity = FileEntry::class, parentColumns = ["uuid"], childColumns = ["document_id"], onDelete = ForeignKey.CASCADE),
        ForeignKey(entity = SessionEntity::class, parentColumns = ["id"], childColumns = ["session_id"], onDelete = ForeignKey.CASCADE),
        ForeignKey(entity = MessageEntity::class, parentColumns = ["id"], childColumns = ["message_id"], onDelete = ForeignKey.CASCADE),
    ],
    indices = [Index("document_id", "cited_at"), Index("session_id"), Index("message_id")],
)
data class KnowledgeCitationEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "document_id") val documentId: String,
    @ColumnInfo(name = "chunk_index") val chunkIndex: Int?,
    @ColumnInfo(name = "vector_id") val vectorId: String?,
    @ColumnInfo(name = "source_kind") val sourceKind: String,
    @ColumnInfo(name = "session_id") val sessionId: String?,
    @ColumnInfo(name = "message_id") val messageId: String?,
    @ColumnInfo(name = "ask_query") val askQuery: String?,
    val label: String,
    @ColumnInfo(name = "cited_at") val citedAt: Long,
)

@Entity(
    tableName = "memory_embedding_cache",
    foreignKeys = [ForeignKey(entity = LongTermMemoryEntity::class, parentColumns = ["id"],
        childColumns = ["memory_id"], onDelete = ForeignKey.CASCADE)],
)
data class MemoryEmbeddingEntity(
    @PrimaryKey @ColumnInfo(name = "memory_id") val memoryId: String,
    @ColumnInfo(name = "content_hash") val contentHash: String,
    @ColumnInfo(name = "model_id") val modelId: String,
    val embedding: ByteArray,
)

data class CitationRow(
    val documentId: String,
    val chunkIndex: Int?,
    val sourceKind: String,
    val sessionId: String?,
    val sessionTitle: String?,
    val messageId: String?,
    val label: String,
    val askQuery: String?,
    val agentName: String?,
    val citedAt: Long,
)

data class CitedDocumentRow(
    val documentId: String,
    val name: String,
    val count: Int,
    val lastCitedAt: Long,
    val lastSessionTitle: String?,
    val lastAgentName: String?,
)

@Dao
interface KnowledgeCitationDao {
    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertAll(citations: List<KnowledgeCitationEntity>)

    @Query("DELETE FROM knowledge_citations WHERE message_id = :messageId AND source_kind = 'CHAT'")
    suspend fun deleteForMessage(messageId: String)

    @Query("SELECT * FROM knowledge_citations WHERE session_id = :sessionId AND source_kind = 'CHAT'")
    suspend fun forSession(sessionId: String): List<KnowledgeCitationEntity>

    @Query("SELECT * FROM knowledge_citations WHERE message_id IN (:messageIds) AND source_kind = 'CHAT'")
    suspend fun forMessages(messageIds: List<String>): List<KnowledgeCitationEntity>

    @Query("SELECT EXISTS(SELECT 1 FROM messages WHERE id = :messageId AND session_id = :sessionId)")
    suspend fun messageExists(messageId: String, sessionId: String): Boolean

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertMissing(citations: List<KnowledgeCitationEntity>)

    @Query("SELECT EXISTS(SELECT 1 FROM workspace_files WHERE uuid = :id AND in_recycle_bin = 0)")
    suspend fun activeDocumentExists(id: String): Boolean

    @Query("""SELECT c.document_id AS documentId, c.chunk_index AS chunkIndex, c.source_kind AS sourceKind,
        c.session_id AS sessionId, s.title AS sessionTitle, c.message_id AS messageId, c.label AS label,
        c.ask_query AS askQuery, a.name AS agentName, c.cited_at AS citedAt
        FROM knowledge_citations c JOIN workspace_files f ON f.uuid = c.document_id
        LEFT JOIN sessions s ON s.id = c.session_id LEFT JOIN agents a ON a.id = s.agent_id
        WHERE c.document_id = :documentId AND f.in_recycle_bin = 0
        ORDER BY c.cited_at DESC, c.id DESC LIMIT :limit""")
    fun observeForDocument(documentId: String, limit: Int): Flow<List<CitationRow>>

    @Query("""SELECT c.document_id AS documentId, f.name AS name, COUNT(*) AS count,
        MAX(c.cited_at) AS lastCitedAt,
        (SELECT s.title FROM knowledge_citations latest LEFT JOIN sessions s ON s.id = latest.session_id
            WHERE latest.document_id = c.document_id ORDER BY latest.cited_at DESC, latest.id DESC LIMIT 1) AS lastSessionTitle,
        (SELECT a.name FROM knowledge_citations latest LEFT JOIN sessions s ON s.id = latest.session_id
            LEFT JOIN agents a ON a.id = s.agent_id
            WHERE latest.document_id = c.document_id ORDER BY latest.cited_at DESC, latest.id DESC LIMIT 1) AS lastAgentName
        FROM knowledge_citations c JOIN workspace_files f ON f.uuid = c.document_id
        WHERE f.in_recycle_bin = 0 GROUP BY c.document_id, f.name
        ORDER BY lastCitedAt DESC, c.document_id ASC LIMIT :limit""")
    fun observeRecent(limit: Int): Flow<List<CitedDocumentRow>>

    @Query("""SELECT c.document_id AS documentId, f.name AS name, COUNT(*) AS count,
        MAX(c.cited_at) AS lastCitedAt,
        (SELECT s.title FROM knowledge_citations latest LEFT JOIN sessions s ON s.id = latest.session_id
            WHERE latest.document_id = c.document_id ORDER BY latest.cited_at DESC, latest.id DESC LIMIT 1) AS lastSessionTitle,
        (SELECT a.name FROM knowledge_citations latest LEFT JOIN sessions s ON s.id = latest.session_id
            LEFT JOIN agents a ON a.id = s.agent_id
            WHERE latest.document_id = c.document_id ORDER BY latest.cited_at DESC, latest.id DESC LIMIT 1) AS lastAgentName
        FROM knowledge_citations c JOIN workspace_files f ON f.uuid = c.document_id
        WHERE f.in_recycle_bin = 0 GROUP BY c.document_id, f.name
        ORDER BY count DESC, lastCitedAt DESC, c.document_id ASC LIMIT :limit""")
    fun observeTop(limit: Int): Flow<List<CitedDocumentRow>>

    @Query("SELECT * FROM memory_embedding_cache WHERE memory_id IN (:ids)")
    suspend fun embeddings(ids: List<String>): List<MemoryEmbeddingEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveEmbeddings(rows: List<MemoryEmbeddingEntity>)
}
