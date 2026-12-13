package com.promenar.infinity.ui.common

import androidx.annotation.StringRes
import com.promenar.infinity.R
import com.promenar.infinity.data.model.ConversationScope
import com.promenar.infinity.data.model.DocumentScope

/** Android 尚未迁移页面（如 RagTracePresentation）使用的 `@StringRes Int` 兼容映射。 */
@StringRes
internal fun ConversationScope.labelRes(resource: ScopeResource): Int = when (resource) {
    ScopeResource.Graph -> when (this) {
        ConversationScope.SESSION -> R.string.graph_scope_session
        ConversationScope.AGENT -> R.string.graph_scope_agent
        ConversationScope.ALL_AGENTS -> R.string.graph_scope_all_agents
    }
    else -> when (this) {
        ConversationScope.SESSION -> R.string.memory_scope_session
        ConversationScope.AGENT -> R.string.memory_scope_agent
        ConversationScope.ALL_AGENTS -> R.string.memory_scope_all_agents
    }
}

@StringRes
internal fun DocumentScope.labelRes(): Int = when (this) {
    DocumentScope.WORKSPACE -> R.string.document_scope_workspace
    DocumentScope.KNOWLEDGE_BASE -> R.string.settings_ia_doc_scope_kb
    DocumentScope.ALL_INDEXED -> R.string.document_scope_all
}

@StringRes
internal fun scopeLabelRes(resource: ScopeResource, ordinal: Int): Int =
    if (resource == ScopeResource.Documents) DocumentScope.entries[ordinal].labelRes()
    else ConversationScope.entries[ordinal].labelRes(resource)
