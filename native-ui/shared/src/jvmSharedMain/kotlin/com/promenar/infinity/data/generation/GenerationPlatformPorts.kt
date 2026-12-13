package com.promenar.infinity.data.generation

import com.promenar.infinity.data.model.Message
import com.promenar.infinity.data.model.MessageRole
import com.promenar.infinity.data.model.ModelInfo
import com.promenar.infinity.data.model.RagOptions
import com.promenar.infinity.data.model.RagReference
import com.promenar.infinity.data.model.RagUsage
import com.promenar.infinity.data.model.Session
import com.promenar.infinity.data.workspace.SessionWorkspace
import com.promenar.infinity.ui.chat.manager.SkillPromptEntry
import com.promenar.infinity.ui.chat.manager.skills.RequestedSkill
import kotlin.coroutines.CoroutineContext
import kotlin.coroutines.EmptyCoroutineContext
import kotlinx.serialization.json.JsonObject

internal interface GenerationSkillCatalog {
    val revision: Long
    suspend fun scan(workspace: SessionWorkspace.Directory?): GenerationSkillSnapshot
}

internal data class GenerationSkillSnapshot(
    val entries: List<SkillPromptEntry> = emptyList(),
    val requested: suspend (String) -> RequestedSkill? = { null },
    val requestedAll: suspend (String) -> List<RequestedSkill> = { emptyList() },
)

internal interface GenerationKnowledgePort {
    val recordsCitations: Boolean get() = false
    suspend fun renderCatalog(session: Session, options: RagOptions): String = ""
    suspend fun approvalTarget(sessionId: String, arguments: JsonObject?): String? = null
    fun seed(session: Session, turnId: String, references: List<RagReference> = emptyList()) {}
    fun citationContext(sessionId: String, turnId: String): CoroutineContext = EmptyCoroutineContext
    fun isDenied(sessionId: String, turnId: String): Boolean = false
    fun combinedUsage(automatic: RagUsage?, sessionId: String, turnId: String): RagUsage? = automatic
    suspend fun recordTurn(
        session: Session, created: Set<String>, retained: Set<String>, replaced: Set<String>,
        turnId: String, assistantId: String, response: String, references: List<RagReference>,
    ) {}
}

internal expect fun platformActiveGenerationModel(): ModelInfo?

internal fun generationTurnId(session: Session, assistantMessageId: String? = null): String {
    val end = assistantMessageId?.let { id -> session.messages.indexOfFirst { it.id == id }.takeIf { it >= 0 } }
        ?: session.messages.size
    val parentId = session.messages.getOrNull(end)?.takeIf { it.role == MessageRole.ASSISTANT }?.parentMessageId
    if (parentId != null && session.messages.take(end).any { it.id == parentId && it.role == MessageRole.USER }) {
        return parentId
    }
    return session.messages.take(end).lastOrNull { it.role == MessageRole.USER }?.id
        ?: session.messages.lastOrNull { it.role == MessageRole.USER }?.id
        ?: assistantMessageId ?: "session:${session.id}"
}


internal expect fun platformGenerationDiagnostics(): Boolean
