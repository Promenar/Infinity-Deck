package com.promenar.infinity.data.memory

import java.util.Locale
import kotlinx.coroutines.flow.Flow

enum class LongTermMemoryKind {
    USER, FEEDBACK, PROJECT, REFERENCE;

    val storageValue: String get() = name.lowercase(Locale.ROOT)

    companion object {
        fun fromStorage(value: String): LongTermMemoryKind = entries.firstOrNull { it.storageValue == value }
            ?: throw LongTermMemoryException(LongTermMemoryFailure.INVALID_KIND)
    }
}

data class LongTermMemory(
    val id: String,
    val kind: LongTermMemoryKind,
    val title: String,
    val content: String,
    val sourceAgentId: String?,
    val sourceSessionId: String?,
    val sourceMessageId: String?,
    val createdAt: Long,
    val updatedAt: Long,
    val ownerSessionId: String? = null,
    val paused: Boolean = false,
)

/** 已同步的删除仅有一个稳定的恢复编号，旧撤销入口不可重放为多份记忆。 */
internal fun restoredMemoryId(id: String): String =
    java.util.UUID.nameUUIDFromBytes("infinity:memory:restore:$id".toByteArray()).toString()

data class LongTermMemoryWrite(val memory: LongTermMemory, val previous: LongTermMemory?)
data class LongTermMemorySource(val agentId: String?, val sessionId: String?, val messageId: String?, val ownerSessionId: String? = null)

interface LongTermMemoryRepository {
    fun observeAll(): Flow<List<LongTermMemory>>
    suspend fun getAll(): List<LongTermMemory>
    suspend fun get(id: String): LongTermMemory?
    suspend fun getAllForOwner(ownerSessionId: String?): List<LongTermMemory> = getAll().filter { !it.paused && it.ownerSessionId == ownerSessionId }
    suspend fun getForOwner(id: String, ownerSessionId: String?): LongTermMemory? = get(id)?.takeIf { !it.paused && it.ownerSessionId == ownerSessionId }
    suspend fun deleteForOwner(id: String, ownerSessionId: String?): LongTermMemory? =
        getForOwner(id, ownerSessionId)?.let { delete(id) }
    /** 管理页按受影响行的完整快照原子写入，互换两组快照即可撤销。 */
    suspend fun manage(before: List<LongTermMemory>, after: List<LongTermMemory>): Unit =
        throw UnsupportedOperationException()
    /** 新增或撤销删除后，返回原编号到实际落库编号的完整映射。 */
    suspend fun restoreManaged(records: List<LongTermMemory>): Map<String, String> {
        manage(emptyList(), records)
        return records.associate { it.id to it.id }
    }
    suspend fun save(
        kind: LongTermMemoryKind,
        title: String,
        content: String,
        id: String? = null,
        source: LongTermMemorySource? = null,
    ): LongTermMemoryWrite
    suspend fun delete(id: String): LongTermMemory?
    suspend fun restore(memory: LongTermMemory)
}
