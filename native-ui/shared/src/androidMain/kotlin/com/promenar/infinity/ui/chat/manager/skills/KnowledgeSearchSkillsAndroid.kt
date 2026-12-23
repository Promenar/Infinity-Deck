package com.promenar.infinity.ui.chat.manager.skills

import com.promenar.infinity.data.agent.AgentRetrievalConfig
import com.promenar.infinity.data.agent.AgentRetrievalMode
import com.promenar.infinity.data.agent.KnowledgeFileAccess
import com.promenar.infinity.data.knowledge.*
import com.promenar.infinity.data.model.*
import com.promenar.infinity.data.rag.*
import com.promenar.infinity.domain.storage.ExternalFolderException
import com.promenar.infinity.domain.tool.ToolRisk
import com.promenar.infinity.ui.chat.manager.KgProvider
import com.promenar.infinity.ui.chat.manager.RagProvider
import com.promenar.infinity.ui.chat.manager.registry.SkillDefinition
import com.promenar.infinity.ui.chat.manager.registry.SkillExecutionContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.*
import kotlin.coroutines.cancellation.CancellationException


fun KnowledgeSearchSkill(
    loadSession: suspend (String) -> Session?,
    loadConfig: suspend (String) -> AgentRetrievalConfig?,
    catalog: KnowledgeCatalogSource,
    rag: RagProvider,
    kg: KgProvider?,
    turns: KnowledgeTurnState,
    knowledgeAccessAvailable: suspend (Session) -> Boolean = { true },
): KnowledgeSearchSkill = KnowledgeSearchSkill(loadSession, loadConfig, { session, reference ->
    catalog.documentLocation(session, reference)?.let {
        KnowledgeToolLocation(KnowledgeToolLocationKind.valueOf(it.kind.name), it.path)
    }
}, rag, kg, turns.forKnowledgeTool(), knowledgeAccessAvailable)

fun RequestKnowledgeAccessSkill(
    planner: KnowledgeAccessPlanner,
    loadSession: suspend (String) -> Session?,
    loadConfig: suspend (String) -> AgentRetrievalConfig?,
    turns: KnowledgeTurnState,
): RequestKnowledgeAccessSkill = RequestKnowledgeAccessSkill({ id, base, mode, receipt ->
    val approved = json.decodeFromString<KnowledgeAccessPreview>(receipt)
    require(approved.sessionId == id && approved.knowledgeBase == base && approved.accessMode == mode) { "审批目标与申请不一致" }
    if (!approved.allowed) throw ExternalFolderException("ACCESS_DENIED", approved.reason ?: "文档范围不允许挂载")
    planner.mount(approved)
}, loadSession, loadConfig, turns.forKnowledgeTool())

private fun KnowledgeTurnState.forKnowledgeTool(): KnowledgeToolTurns = object : KnowledgeToolTurns {
    override fun seed(session: Session, turnId: String) = this@forKnowledgeTool.seed(session, turnId)
    override fun consume(sessionId: String, turnId: String, callId: String) = this@forKnowledgeTool.consume(sessionId, turnId, callId)
    override fun citation(sessionId: String, turnId: String, id: String) = this@forKnowledgeTool.citation(sessionId, turnId, id)
    override fun isInjected(sessionId: String, turnId: String, id: String) = this@forKnowledgeTool.isInjected(sessionId, turnId, id)
    override fun isDenied(sessionId: String, turnId: String) = this@forKnowledgeTool.isDenied(sessionId, turnId)
    override fun addUsage(sessionId: String, turnId: String, usage: RagUsage?) = this@forKnowledgeTool.addUsage(sessionId, turnId, usage)
}
