package com.promenar.infinity.desktop

import com.promenar.infinity.data.generation.GenerationKnowledgePort
import com.promenar.infinity.data.knowledge.KnowledgeAccessPlanner
import com.promenar.infinity.data.knowledge.KnowledgeCatalogSource
import com.promenar.infinity.data.knowledge.KnowledgeCitationScope
import com.promenar.infinity.data.knowledge.KnowledgeTurnState
import com.promenar.infinity.data.knowledge.knowledgeTurnId
import com.promenar.infinity.data.knowledge.mergeKnowledgeUsage
import com.promenar.infinity.data.knowledge.renderKnowledgeCatalog
import com.promenar.infinity.data.knowledge.parseKnowledgeAccessArguments
import com.promenar.infinity.data.library.ask.ChatCitationRecorder
import com.promenar.infinity.data.library.ask.RoomKnowledgeCitationRepository
import com.promenar.infinity.data.library.ask.completedCitationMessages
import com.promenar.infinity.data.local.db.InfinityDatabase
import com.promenar.infinity.data.model.RagOptions
import com.promenar.infinity.data.model.RagReference
import com.promenar.infinity.data.model.RagUsage
import com.promenar.infinity.data.model.Session
import com.promenar.infinity.data.model.json
import com.promenar.infinity.data.rag.ConversationMemoryLifecycle
import com.promenar.infinity.data.rag.MemoryManager
import com.promenar.infinity.domain.ports.ConversationMemoryPort
import com.promenar.infinity.domain.ports.GenerationMemoryPort
import com.promenar.infinity.ui.chat.manager.skills.KnowledgeToolTurns
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.JsonObject

internal class DesktopConversationMemoryPort(private val lifecycle: ConversationMemoryLifecycle) : ConversationMemoryPort {
    override suspend fun onMessagesRemoved(sessionId: String) = lifecycle.onMessagesRemoved(sessionId)
    override suspend fun onMessagesRestored(sessionId: String) = lifecycle.onMessagesRestored(sessionId)
    override suspend fun onMessageEdited(sessionId: String, messageId: String) = lifecycle.onMessageEdited(sessionId, messageId)
    override suspend fun purgeExpired() = lifecycle.purgeExpired()
    override suspend fun removeTurn(sessionId: String, assistantMessageId: String) = lifecycle.removeTurn(sessionId, assistantMessageId)
    override suspend fun rewriteTurn(sessionId: String, assistantMessageId: String) = lifecycle.rewriteTurn(sessionId, assistantMessageId)
    override suspend fun turnChunkCount(sessionId: String, assistantMessageId: String) = lifecycle.turnChunkCount(sessionId, assistantMessageId)
}

internal class DesktopGenerationMemory(private val currentMemory: () -> MemoryManager) : GenerationMemoryPort {
    override val canEmbed get() = currentMemory().canEmbed

    override suspend fun addTurnToMemory(sessionId: String, user: String, assistant: String, userId: String, assistantId: String) =
        currentMemory().addTurnToMemory(sessionId, user, assistant, userId, assistantId)
}

internal class DesktopKnowledgeToolTurns(private val turns: KnowledgeTurnState) : KnowledgeToolTurns {
    override fun seed(session: Session, turnId: String) = turns.seed(session, turnId)
    override fun consume(sessionId: String, turnId: String, callId: String) = turns.consume(sessionId, turnId, callId)
    override fun citation(sessionId: String, turnId: String, id: String) = turns.citation(sessionId, turnId, id)
    override fun isInjected(sessionId: String, turnId: String, id: String) = turns.isInjected(sessionId, turnId, id)
    override fun isDenied(sessionId: String, turnId: String) = turns.isDenied(sessionId, turnId)
    override fun addUsage(sessionId: String, turnId: String, usage: RagUsage?) = turns.addUsage(sessionId, turnId, usage)
}

internal class DesktopGenerationKnowledge(
    database: InfinityDatabase,
    private val catalog: KnowledgeCatalogSource,
    private val turns: KnowledgeTurnState,
    private val planner: KnowledgeAccessPlanner?,
) : GenerationKnowledgePort {
    private val recorder = ChatCitationRecorder(RoomKnowledgeCitationRepository(database))

    override val recordsCitations = true
    override suspend fun renderCatalog(session: Session, options: RagOptions): String =
        renderKnowledgeCatalog(catalog.snapshot(session, options), knowledgeMountAvailable = planner != null)

    override suspend fun approvalTarget(sessionId: String, arguments: JsonObject?): String? {
        val (base, mode) = parseKnowledgeAccessArguments(arguments) ?: return null
        return planner?.preview(sessionId, base, mode)?.let { json.encodeToString(it) }
    }

    override fun seed(session: Session, turnId: String, references: List<RagReference>) {
        turns.seed(session, turnId, references)
    }

    override fun citationContext(sessionId: String, turnId: String) =
        KnowledgeCitationScope { id -> turns.citation(sessionId, turnId, id) }

    override fun isDenied(sessionId: String, turnId: String) = turns.isDenied(sessionId, turnId)

    override fun combinedUsage(automatic: RagUsage?, sessionId: String, turnId: String) =
        mergeKnowledgeUsage(automatic, turns.usage(sessionId, turnId))

    override suspend fun recordTurn(
        session: Session, created: Set<String>, retained: Set<String>, replaced: Set<String>,
        turnId: String, assistantId: String, response: String, references: List<RagReference>,
    ) {
        completedCitationMessages(session, created, retained, replaced, turnId).forEach { message ->
            val ownerTurn = knowledgeTurnId(session, message.id)
            turns.seed(session, ownerTurn)
            recorder.record(session, message.id, if (message.id == assistantId) response else message.content,
                turns.citationMapping(session.id, ownerTurn), references)
        }
    }
}
