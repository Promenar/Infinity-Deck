package com.promenar.infinity.data.memory

import com.promenar.infinity.data.local.db.runInDatabaseTransaction
import com.promenar.infinity.data.local.db.InfinityDatabase
import com.promenar.infinity.data.sync.realtime.SyncDomain
import com.promenar.infinity.data.sync.realtime.domain.ENTITY_DELETE
import com.promenar.infinity.data.sync.realtime.domain.hasSyncTombstone
import com.promenar.infinity.startup.StartupWriteBarrier
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

class RoomLongTermMemoryRepository(
    private val database: InfinityDatabase,
    private val now: () -> Long = System::currentTimeMillis,
) : LongTermMemoryRepository {
    private val dao get() = database.longTermMemoryDao()

    override fun observeAll(): Flow<List<LongTermMemory>> = dao.observeAll()
        .map { rows -> rows.map { it.toDomain() } }.flowOn(Dispatchers.IO)
    override suspend fun getAll(): List<LongTermMemory> = withContext(Dispatchers.IO) { dao.getAll().map { it.toDomain() } }
    override suspend fun get(id: String): LongTermMemory? = withContext(Dispatchers.IO) { dao.get(id)?.toDomain() }

    override suspend fun deleteForOwner(id: String, ownerSessionId: String?): LongTermMemory? = withContext(Dispatchers.IO) {
        StartupWriteBarrier.requireWritable()
        database.runInDatabaseTransaction {
            dao.get(id)?.takeIf { !it.paused && it.ownerSessionId == ownerSessionId }?.toDomain()?.also { dao.delete(id) }
        }
    }

    override suspend fun manage(before: List<LongTermMemory>, after: List<LongTermMemory>) {
        applyManaged(before, after)
    }

    override suspend fun restoreManaged(records: List<LongTermMemory>): Map<String, String> =
        applyManaged(emptyList(), records)

    private suspend fun applyManaged(
        before: List<LongTermMemory>,
        after: List<LongTermMemory>,
    ): Map<String, String> = withContext(Dispatchers.IO) {
        StartupWriteBarrier.requireWritable()
        database.runInDatabaseTransaction {
            val expected = before.associateBy { it.id }
            val changes = after.associateBy { it.id }
            val current = dao.getAll().associate { it.id to it.toDomain() }
            // 新增和撤销删除也需确认编号仍为空，不能覆盖同步或工具刚写入的记录。
            if (expected.size != before.size || changes.size != after.size ||
                (expected.keys + changes.keys).any { current[it] != expected[it] }) {
                throw LongTermMemoryException(LongTermMemoryFailure.CONFLICT)
            }
            val remaining = current - expected.keys
            // 离线合并后可能已有超额数据，允许原位编辑与减量清理。
            if (remaining.size + changes.size > maxOf(current.size, LongTermMemoryValidation.MAX_MEMORIES)) {
                throw LongTermMemoryException(LongTermMemoryFailure.LIMIT_REACHED)
            }
            val finalRows = remaining + changes
            for (row in changes.values) {
                validateSnapshot(row)
                val old = expected[row.id]
                if (old != null && (row.createdAt != old.createdAt || row.sourceAgentId != old.sourceAgentId ||
                    row.sourceSessionId != old.sourceSessionId || row.sourceMessageId != old.sourceMessageId)) {
                    throw LongTermMemoryException(LongTermMemoryFailure.CONFLICT)
                }
                if (finalRows.values.any { it.id != row.id && it.ownerSessionId == row.ownerSessionId &&
                        it.title.trim().equals(row.title, ignoreCase = true) }) {
                    throw LongTermMemoryException(LongTermMemoryFailure.DUPLICATE_TITLE)
                }
            }
            val reserved = (current.keys + changes.keys).toMutableSet()
            val ids = changes.keys.associateWith { id ->
                if (id in expected) id else insertionId(id, reserved).also { reserved.add(it) }
            }
            for (id in expected.keys - changes.keys) dao.delete(id)
            for (row in changes.values) {
                if (expected[row.id] != row) dao.upsert(row.copy(id = ids.getValue(row.id)).toEntity())
            }
            ids
        }
    }

    override suspend fun save(kind: LongTermMemoryKind, title: String, content: String, id: String?, source: LongTermMemorySource?): LongTermMemoryWrite = withContext(Dispatchers.IO) {
        val (cleanTitle, cleanContent) = LongTermMemoryValidation.validate(title, content)
        StartupWriteBarrier.requireWritable()
        database.runInDatabaseTransaction {
            val rows = dao.getAll()
            // 管理入口按记录 ID 编辑；工具入口始终提供 source 并限定归属。
            val owner = if (source == null && id != null) rows.firstOrNull { it.id == id }?.ownerSessionId else source?.ownerSessionId
            val visible = rows.filter { it.ownerSessionId == owner }
            val previous = if (id != null) {
                visible.firstOrNull { it.id == id } ?: throw LongTermMemoryException(LongTermMemoryFailure.NOT_FOUND)
            } else visible.firstOrNull { it.title.trim().equals(cleanTitle, ignoreCase = true) }
            if (source != null && previous?.paused == true) {
                throw LongTermMemoryException(LongTermMemoryFailure.NOT_FOUND)
            }
            if (visible.any { it.id != previous?.id && it.title.trim().equals(cleanTitle, ignoreCase = true) }) {
                throw LongTermMemoryException(LongTermMemoryFailure.DUPLICATE_TITLE)
            }
            if (previous == null) requireCapacity(rows.size)
            val memory = LongTermMemory(
                id = previous?.id ?: insertionId(null, rows.mapTo(hashSetOf()) { it.id }),
                kind = kind, title = cleanTitle, content = cleanContent,
                sourceAgentId = if (source == null) previous?.sourceAgentId else source.agentId,
                sourceSessionId = if (source == null) previous?.sourceSessionId else source.sessionId,
                sourceMessageId = if (source == null) previous?.sourceMessageId else source.messageId,
                createdAt = previous?.createdAt ?: now(), updatedAt = now(),
                ownerSessionId = owner, paused = previous?.paused ?: false,
            )
            dao.upsert(memory.toEntity())
            LongTermMemoryWrite(memory, previous?.toDomain())
        }
    }

    override suspend fun delete(id: String): LongTermMemory? = withContext(Dispatchers.IO) {
        StartupWriteBarrier.requireWritable()
        database.runInDatabaseTransaction { dao.get(id)?.toDomain()?.also { dao.delete(id) } }
    }

    override suspend fun restore(memory: LongTermMemory) = withContext(Dispatchers.IO) {
        validateSnapshot(memory)
        StartupWriteBarrier.requireWritable()
        database.runInDatabaseTransaction {
            val rows = dao.getAll()
            val current = rows.firstOrNull { it.id == memory.id }
            if (current == null) requireCapacity(rows.size)
            if (current != null && (current.paused || current.ownerSessionId != memory.ownerSessionId)) {
                throw LongTermMemoryException(LongTermMemoryFailure.CONFLICT)
            }
            if (rows.any { it.id != memory.id && it.ownerSessionId == memory.ownerSessionId &&
                    it.title.trim().equals(memory.title, ignoreCase = true) }) {
                throw LongTermMemoryException(LongTermMemoryFailure.DUPLICATE_TITLE)
            }
            val id = current?.id ?: insertionId(memory.id, rows.mapTo(hashSetOf()) { it.id })
            dao.upsert(memory.copy(id = id).toEntity())
        }
    }

    /** 在写事务内保留未封存编号。同步墓碑不可复用，也不能覆盖库内或同批的其他编号。 */
    private suspend fun insertionId(original: String?, reserved: Set<String>): String {
        if (original != null) {
            if (!isSealed(original)) return original
            val successor = restoredMemoryId(original)
            if (successor in reserved || isSealed(successor)) {
                throw LongTermMemoryException(LongTermMemoryFailure.CONFLICT)
            }
            return successor
        }
        while (true) {
            val id = UUID.randomUUID().toString()
            if (id !in reserved && !isSealed(id)) return id
        }
    }

    private suspend fun isSealed(id: String): Boolean =
        database.hasSyncTombstone(SyncDomain.CONFIGURATION, "memory:$id", ENTITY_DELETE)

    private fun validateSnapshot(memory: LongTermMemory) {
        LongTermMemoryValidation.validateId(memory.id)
        val (title, content) = LongTermMemoryValidation.validate(memory.title, memory.content)
        if (title != memory.title || content != memory.content) throw LongTermMemoryException(LongTermMemoryFailure.INVALID_RESTORE)
    }

    private fun requireCapacity(count: Int) {
        if (count >= LongTermMemoryValidation.MAX_MEMORIES) throw LongTermMemoryException(LongTermMemoryFailure.LIMIT_REACHED)
    }
}
