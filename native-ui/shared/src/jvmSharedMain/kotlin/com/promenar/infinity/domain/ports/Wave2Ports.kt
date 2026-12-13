package com.promenar.infinity.domain.ports

import com.promenar.infinity.data.chat.queue.PanelMessageOrigin
import com.promenar.infinity.data.local.db.entity.CustomSkillEntity
import com.promenar.infinity.data.model.RagReference
import com.promenar.infinity.data.model.Session
import com.promenar.infinity.data.remote.mcp.McpTool
import com.promenar.infinity.domain.schedule.ScheduledTaskController
import kotlinx.coroutines.flow.Flow
import kotlinx.serialization.json.JsonElement

interface SessionCanvasCleaner {
    suspend fun deleteSession(sessionId: String)
    suspend fun copySession(sourceSessionId: String, targetSessionId: String, messageIdMap: Map<String, String>)
}

interface PanelSendBridge {
    suspend fun delivered(sessionId: String, origin: PanelMessageOrigin)
    suspend fun withdrawn(sessionId: String, origin: PanelMessageOrigin)
}

interface QueueReviewNotifier : PanelSendBridge {
    /** 捕获所属投递批次，避免延迟撤回影响新投递。 */
    fun captureWithdrawal(sessionId: String, origin: PanelMessageOrigin): suspend () -> Unit =
        { withdrawn(sessionId, origin) }
}

fun interface WorkspaceIndexCleaner {
    suspend fun clear(workspaceRootUuid: String, fileUuid: String, deleteTags: Boolean)
}

fun interface MemorySearchPort {
    suspend fun searchMemory(session: Session, query: String): List<RagReference>
}

interface LongTermMemoryPort {
    suspend fun isEnabled(session: Session): Boolean
    suspend fun isEnabled(sessionId: String): Boolean
    suspend fun ownerForSession(sessionId: String): String? = null
}

interface SkillCatalogPort {
    fun getAllCustomSkills(): Flow<List<CustomSkillEntity>>
}

interface McpClientPort {
    suspend fun listTools(): List<McpTool>
    suspend fun callTool(name: String, arguments: JsonElement, headerParameters: Set<String>): JsonElement
}

/** 定时任务沿用 Wave 1 的共享控制契约。 */
interface ScheduledTaskPort : ScheduledTaskController {
    suspend fun create(sessionId: String, args: com.promenar.infinity.domain.schedule.ScheduleCreateArgs): com.promenar.infinity.domain.schedule.ScheduleCreateResult
    suspend fun list(sessionId: String): List<com.promenar.infinity.domain.schedule.ScheduledTask>
    suspend fun pauseForSession(sessionId: String, id: String)
    suspend fun resumeForSession(sessionId: String, id: String)
    suspend fun deleteForSessionTask(sessionId: String, id: String)
}

/** 消息编辑与恢复后的记忆维护。 */
interface ConversationMemoryPort {
    suspend fun onMessagesRemoved(sessionId: String)
    suspend fun onMessagesRestored(sessionId: String)

    /**
     * 返回记忆随编辑改变的各轮新状态（键为该轮最后一条助手消息）：编辑助手消息时重写该轮，
     * 编辑用户消息时该轮记忆被移除。未改变记忆时为空。
     */
    suspend fun onMessageEdited(sessionId: String, messageId: String): Map<String, com.promenar.infinity.data.model.TurnMemoryState>
    suspend fun purgeExpired()

    /** 只从记忆中移除一轮（以该轮最后一条助手消息定位），消息保留。返回删除的片段数。 */
    suspend fun removeTurn(sessionId: String, assistantMessageId: String): Int

    /** 按当前消息内容重新写入一轮记忆，替换该轮已有片段。返回写入的片段数。 */
    suspend fun rewriteTurn(sessionId: String, assistantMessageId: String): Int

    /** 一轮当前在记忆中的片段数。 */
    suspend fun turnChunkCount(sessionId: String, assistantMessageId: String): Int
}

/** 本轮生成需要的记忆写入能力。 */
interface GenerationMemoryPort {
    val canEmbed: Boolean
    suspend fun addTurnToMemory(sessionId: String, user: String, assistant: String, userId: String, assistantId: String): Int
}

fun interface GenerationExtractionPort {
    suspend fun schedule(sessionId: String, assistantId: String, userId: String)
}
