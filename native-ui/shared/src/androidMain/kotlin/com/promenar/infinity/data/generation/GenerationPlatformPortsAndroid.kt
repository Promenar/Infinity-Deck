package com.promenar.infinity.data.generation

import com.promenar.infinity.data.knowledge.KnowledgeAccessPlanner
import com.promenar.infinity.data.knowledge.KnowledgeCatalogSource
import com.promenar.infinity.data.knowledge.KnowledgeCitationScope
import com.promenar.infinity.data.knowledge.KnowledgeTurnState
import com.promenar.infinity.data.knowledge.knowledgeTurnId
import com.promenar.infinity.data.knowledge.mergeKnowledgeUsage
import com.promenar.infinity.data.knowledge.parseKnowledgeAccessArguments
import com.promenar.infinity.data.library.ask.ChatCitationRecorder
import com.promenar.infinity.data.library.ask.completedCitationMessages
import com.promenar.infinity.data.local.inference.LocalSessionModelBridge
import com.promenar.infinity.data.model.RagOptions
import com.promenar.infinity.data.model.RagReference
import com.promenar.infinity.data.model.RagUsage
import com.promenar.infinity.data.model.Session
import com.promenar.infinity.data.model.json
import com.promenar.infinity.data.rag.MemoryManager
import com.promenar.infinity.data.skills.SkillCatalog
import com.promenar.infinity.data.skills.SkillWorkspace
import com.promenar.infinity.data.workspace.SessionWorkspace
import com.promenar.infinity.domain.ports.GenerationMemoryPort
import com.promenar.infinity.ui.chat.manager.toSkillPromptEntry
import com.promenar.infinity.ui.chat.manager.skills.SlashSkillActivation
import kotlin.coroutines.EmptyCoroutineContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.JsonObject

internal actual fun platformActiveGenerationModel() = LocalSessionModelBridge.currentActiveModelInfo()

internal fun MemoryManager.generationPort(): GenerationMemoryPort = generationMemoryPort { this }

internal fun generationMemoryPort(currentMemory: () -> MemoryManager): GenerationMemoryPort = object : GenerationMemoryPort {
    override val canEmbed get() = currentMemory().canEmbed

    override suspend fun addTurnToMemory(sessionId: String, user: String, assistant: String, userId: String, assistantId: String): Int =
        currentMemory().addTurnToMemory(sessionId, user, assistant, userId, assistantId)
}

internal fun SkillCatalog.generationPort(): GenerationSkillCatalog = object : GenerationSkillCatalog {
    override val revision: Long get() = this@generationPort.revision.value

    override suspend fun scan(workspace: SessionWorkspace.Directory?): GenerationSkillSnapshot {
        val skills = this@generationPort.scan(workspace?.let { SkillWorkspace(it.workspace.id, it.root) }).skills
        return GenerationSkillSnapshot(
            skills.map { it.toSkillPromptEntry() },
            { text -> SlashSkillActivation.resolve(text, skills) { readDocument(it) } },
            { text -> SlashSkillActivation.resolveAll(text, skills) { readDocument(it) } },
        )
    }
}

internal fun generationKnowledgePort(
    catalog: KnowledgeCatalogSource?,
    planner: KnowledgeAccessPlanner?,
    turns: KnowledgeTurnState?,
    recorder: ChatCitationRecorder?,
): GenerationKnowledgePort? {
    if (catalog == null && planner == null && turns == null && recorder == null) return null
    return object : GenerationKnowledgePort {
        override val recordsCitations = recorder != null
        override suspend fun renderCatalog(session: Session, options: RagOptions): String =
            catalog?.snapshot(session, options)?.let {
                com.promenar.infinity.data.knowledge.renderKnowledgeCatalog(it, knowledgeMountAvailable = planner != null)
            }.orEmpty()

        override suspend fun approvalTarget(sessionId: String, arguments: JsonObject?): String? {
            val (base, mode) = parseKnowledgeAccessArguments(arguments) ?: return null
            return planner?.preview(sessionId, base, mode)?.let { json.encodeToString(it) }
        }

        override fun seed(session: Session, turnId: String, references: List<RagReference>) {
            turns?.seed(session, turnId, references)
        }

        override fun citationContext(sessionId: String, turnId: String) =
            turns?.let { KnowledgeCitationScope { id -> it.citation(sessionId, turnId, id) } } ?: EmptyCoroutineContext

        override fun isDenied(sessionId: String, turnId: String) = turns?.isDenied(sessionId, turnId) == true

        override fun combinedUsage(automatic: RagUsage?, sessionId: String, turnId: String) =
            mergeKnowledgeUsage(automatic, turns?.usage(sessionId, turnId))

        override suspend fun recordTurn(
            session: Session, created: Set<String>, retained: Set<String>, replaced: Set<String>,
            turnId: String, assistantId: String, response: String, references: List<RagReference>,
        ) {
            val target = recorder ?: return
            completedCitationMessages(session, created, retained, replaced, turnId).forEach { message ->
                val ownerTurn = knowledgeTurnId(session, message.id)
                turns?.seed(session, ownerTurn)
                target.record(session, message.id, if (message.id == assistantId) response else message.content,
                    turns?.citationMapping(session.id, ownerTurn).orEmpty(), references)
            }
        }
    }
}

internal actual fun platformGenerationDiagnostics(): Boolean = com.promenar.infinity.BuildConfig.DEBUG
