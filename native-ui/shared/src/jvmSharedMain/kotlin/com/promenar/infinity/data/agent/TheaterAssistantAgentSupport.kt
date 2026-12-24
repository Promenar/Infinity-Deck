package com.promenar.infinity.data.agent

import com.promenar.infinity.data.agent.PresetAgents.THEATER_ASSISTANT_ID
import com.promenar.infinity.data.local.db.InfinityDatabase
import com.promenar.infinity.data.local.db.THEATER_SESSION_MODE
import com.promenar.infinity.data.local.db.dao.AgentDao
import com.promenar.infinity.data.local.db.entity.AgentEntity
import com.promenar.infinity.data.local.db.entity.SessionEntity
import com.promenar.infinity.data.local.db.runInDatabaseTransaction
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

// DAO 的插入采用 REPLACE，串行化同一进程内的激活调用，避免重复创建覆盖现有设置。
private val activationLock = Mutex()

/** 在应用入口统一事务化激活，防止修复工具设置时覆盖同时写入的用户配置。 */
suspend fun ensureTheaterAssistantAgent(
    database: InfinityDatabase,
    now: Long = System.currentTimeMillis(),
): AgentEntity = activationLock.withLock {
    database.runInDatabaseTransaction { ensureTheaterAssistantRow(database.agentDao(), now) }
}

suspend fun ensureTheaterAssistantAgent(
    agentDao: AgentDao,
    now: Long = System.currentTimeMillis(),
): AgentEntity = activationLock.withLock {
    ensureTheaterAssistantRow(agentDao, now)
}

private suspend fun ensureTheaterAssistantRow(agentDao: AgentDao, now: Long): AgentEntity {
    val existing = agentDao.getById(THEATER_ASSISTANT_ID)
    return when {
        existing == null -> AgentEntity(
            id = THEATER_ASSISTANT_ID,
            name = PresetAgents.fallbackName(THEATER_ASSISTANT_ID),
            description = PresetAgents.fallbackDescription(THEATER_ASSISTANT_ID),
            systemPrompt = PresetAgentPrompts.forAgentId(THEATER_ASSISTANT_ID),
            icon = "sym:theaters",
            color = "#5B8DEF",
            toolsEnabledByDefault = true,
            executionMode = "semi",
            createdAt = now,
        ).also { agentDao.insert(it) }
        existing.toolsEnabledByDefault -> existing
        else -> existing.copy(toolsEnabledByDefault = true).also { agentDao.update(it) }
    }
}

fun shouldShowAgentInDirectory(agentId: String, activeOrdinarySessionCount: Int): Boolean =
    !PresetAgents.isHiddenUntilActive(agentId) || activeOrdinarySessionCount > 0

fun filterVisibleAgentsForDirectory(agents: List<AgentEntity>, sessions: List<SessionEntity>): List<AgentEntity> {
    val count = sessions.theaterAssistantDirectorySessionCount()
    return agents.filter { shouldShowAgentInDirectory(it.id, count) }
}

internal fun List<SessionEntity>.theaterAssistantDirectorySessionCount(): Int = count {
    PresetAgents.isTheaterAssistant(it.agentId) &&
        it.sessionMode != THEATER_SESSION_MODE &&
        it.parentSessionId == null &&
        !it.id.startsWith("sa_")
}
