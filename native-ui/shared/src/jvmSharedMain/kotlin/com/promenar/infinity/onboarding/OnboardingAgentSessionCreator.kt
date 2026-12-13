package com.promenar.infinity.onboarding

import com.promenar.infinity.data.model.LoopStatus
import com.promenar.infinity.data.model.Session
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext

data class OnboardingAgentSession(
    val agentId: String,
    val sessionId: String,
)

/** 创建首次引导 Agent 与 Session；任一后续步骤失败时按相反顺序清理持久层和内存态。 */
internal suspend fun createOnboardingAgentSession(
    modelId: String,
    createAgent: suspend () -> String,
    newSessionId: () -> String,
    createSession: suspend (Session) -> Unit,
    deleteSession: suspend (String) -> Unit,
    deleteAgent: suspend (String) -> Unit,
    upsertSessionInMemory: (Session) -> Unit,
    removeSessionInMemory: (String) -> Unit,
    recordCheckpoint: (String, String) -> Boolean,
    loadSession: suspend (String) -> Session? = { null },
): OnboardingAgentSession {
    var agentId: String? = null
    val sessionId = newSessionId()
    var sessionCreationAttempted = false
    try {
        val createdAgentId = createAgent()
        agentId = createdAgentId
        val session = Session(
            id = sessionId,
            agentId = createdAgentId,
            modelId = modelId,
            executionMode = "semi",
            loopStatus = LoopStatus.COMPLETED,
        )
        sessionCreationAttempted = true
        createSession(session)
        upsertSessionInMemory(loadSession(sessionId) ?: session)
        check(recordCheckpoint(createdAgentId, sessionId)) { "首次引导检查点写入失败" }
        return OnboardingAgentSession(createdAgentId, sessionId)
    } catch (error: Throwable) {
        withContext(NonCancellable) {
            runCatching { removeSessionInMemory(sessionId) }
            if (sessionCreationAttempted) runCatching { deleteSession(sessionId) }
            agentId?.let { createdAgentId -> runCatching { deleteAgent(createdAgentId) } }
        }
        throw error
    }
}
