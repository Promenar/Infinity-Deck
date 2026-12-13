package com.promenar.infinity.data.library.ask

import com.promenar.infinity.data.local.db.runInDatabaseTransaction
import com.promenar.infinity.data.local.db.InfinityDatabase
import com.promenar.infinity.domain.library.CitationSource
import com.promenar.infinity.domain.library.CitedDocument
import com.promenar.infinity.domain.library.DocumentCitation
import com.promenar.infinity.domain.library.KnowledgeCitationRepository
import com.promenar.infinity.startup.StartupWriteBarrier
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.util.UUID

class RoomKnowledgeCitationRepository(private val database: InfinityDatabase) : KnowledgeCitationRepository {
    private val dao get() = database.knowledgeCitationDao()

    override fun observeForDocument(documentId: String, limit: Int): Flow<List<DocumentCitation>> =
        dao.observeForDocument(documentId, limit.coerceAtLeast(0)).map { rows ->
            rows.map { row ->
                DocumentCitation(row.documentId, row.chunkIndex, CitationSource.valueOf(row.sourceKind),
                    row.sessionId, row.sessionTitle, row.messageId, row.label, row.askQuery, row.agentName, row.citedAt)
            }
        }

    override fun observeRecentDocuments(limit: Int): Flow<List<CitedDocument>> =
        dao.observeRecent(limit.coerceAtLeast(0)).map { rows -> rows.map(CitedDocumentRow::toDomain) }

    override fun observeTopDocuments(limit: Int): Flow<List<CitedDocument>> =
        dao.observeTop(limit.coerceAtLeast(0)).map { rows -> rows.map(CitedDocumentRow::toDomain) }

    suspend fun replaceChat(messageId: String, citations: List<KnowledgeCitationEntity>) {
        StartupWriteBarrier.requireWritable()
        database.runInDatabaseTransaction {
            dao.deleteForMessage(messageId)
            val existing = citations.filter { dao.activeDocumentExists(it.documentId) }
            if (existing.isNotEmpty()) dao.insertAll(existing)
        }
    }

    /** 删除消息前保存其对话引用，供撤销删除时放回。 */
    suspend fun snapshotChat(messageIds: Collection<String>): List<KnowledgeCitationEntity> =
        if (messageIds.isEmpty()) emptyList() else messageIds.chunked(SQL_IN_CHUNK).flatMap { dao.forMessages(it) }

    /** 撤销删除：消息已重新写入后放回引用；文档已删除或消息未恢复的引用跳过。 */
    suspend fun restoreChat(citations: List<KnowledgeCitationEntity>) {
        if (citations.isEmpty()) return
        StartupWriteBarrier.requireWritable()
        database.runInDatabaseTransaction {
            val restorable = citations.filter { row ->
                val message = row.messageId
                val session = row.sessionId
                message != null && session != null && dao.messageExists(message, session) && dao.activeDocumentExists(row.documentId)
            }
            if (restorable.isNotEmpty()) dao.insertMissing(restorable)
        }
    }

    suspend fun recordAsk(citations: List<KnowledgeCitationEntity>) {
        StartupWriteBarrier.requireWritable()
        database.runInDatabaseTransaction {
            val existing = citations.filter { dao.activeDocumentExists(it.documentId) }
            if (existing.isNotEmpty()) dao.insertAll(existing)
        }
    }
}

private fun CitedDocumentRow.toDomain() = CitedDocument(
    documentId, name, count, lastCitedAt, lastSessionTitle, lastAgentName,
)

private const val SQL_IN_CHUNK = 500

internal fun citationId(): String = UUID.randomUUID().toString()
