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
typealias ScheduledTaskPort = ScheduledTaskController
