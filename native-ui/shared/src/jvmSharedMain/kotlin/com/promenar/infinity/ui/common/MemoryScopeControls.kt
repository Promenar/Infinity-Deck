package com.promenar.infinity.ui.common

import com.promenar.infinity.data.model.ConversationScope
import com.promenar.infinity.data.model.DocumentScope
import com.promenar.infinity.resources.Res
import com.promenar.infinity.resources.document_scope_all
import com.promenar.infinity.resources.document_scope_workspace
import com.promenar.infinity.resources.graph_scope_agent
import com.promenar.infinity.resources.graph_scope_all_agents
import com.promenar.infinity.resources.graph_scope_session
import com.promenar.infinity.resources.memory_scope_agent
import com.promenar.infinity.resources.memory_scope_all_agents
import com.promenar.infinity.resources.memory_scope_row_documents
import com.promenar.infinity.resources.memory_scope_row_graph
import com.promenar.infinity.resources.memory_scope_row_memory
import com.promenar.infinity.resources.memory_scope_session
import com.promenar.infinity.resources.settings_ia_doc_scope_kb
import org.jetbrains.compose.resources.StringResource

/** 可设置范围的三类资源；对话记忆与图谱共用 [ConversationScope]，文案不同。 */
internal enum class ScopeResource(val titleResource: StringResource) {
    Memory(Res.string.memory_scope_row_memory),
    Graph(Res.string.memory_scope_row_graph),
    Documents(Res.string.memory_scope_row_documents),
}

internal fun ConversationScope.labelResource(resource: ScopeResource): StringResource = when (resource) {
    ScopeResource.Graph -> when (this) {
        ConversationScope.SESSION -> Res.string.graph_scope_session
        ConversationScope.AGENT -> Res.string.graph_scope_agent
        ConversationScope.ALL_AGENTS -> Res.string.graph_scope_all_agents
    }
    else -> when (this) {
        ConversationScope.SESSION -> Res.string.memory_scope_session
        ConversationScope.AGENT -> Res.string.memory_scope_agent
        ConversationScope.ALL_AGENTS -> Res.string.memory_scope_all_agents
    }
}

internal fun DocumentScope.labelResource(): StringResource = when (this) {
    DocumentScope.WORKSPACE -> Res.string.document_scope_workspace
    DocumentScope.KNOWLEDGE_BASE -> Res.string.settings_ia_doc_scope_kb
    DocumentScope.ALL_INDEXED -> Res.string.document_scope_all
}

internal fun scopeLabelResource(resource: ScopeResource, ordinal: Int): StringResource =
    if (resource == ScopeResource.Documents) DocumentScope.entries[ordinal].labelResource()
    else ConversationScope.entries[ordinal].labelResource(resource)
