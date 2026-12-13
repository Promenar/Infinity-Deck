package com.promenar.infinity.ui.common

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.promenar.infinity.data.model.ConversationScope
import com.promenar.infinity.data.model.DocumentScope
import com.promenar.infinity.resources.Res
import com.promenar.infinity.resources.document_scope_all
import com.promenar.infinity.resources.document_scope_all_desc
import com.promenar.infinity.resources.document_scope_workspace
import com.promenar.infinity.resources.graph_scope_agent
import com.promenar.infinity.resources.graph_scope_agent_desc
import com.promenar.infinity.resources.graph_scope_all_agents
import com.promenar.infinity.resources.graph_scope_all_agents_desc
import com.promenar.infinity.resources.graph_scope_session
import com.promenar.infinity.resources.graph_scope_session_desc
import com.promenar.infinity.resources.memory_scope_agent
import com.promenar.infinity.resources.memory_scope_agent_desc
import com.promenar.infinity.resources.memory_scope_all_agents
import com.promenar.infinity.resources.memory_scope_all_agents_desc
import com.promenar.infinity.resources.memory_scope_row_documents
import com.promenar.infinity.resources.memory_scope_row_graph
import com.promenar.infinity.resources.memory_scope_row_memory
import com.promenar.infinity.resources.memory_scope_session
import com.promenar.infinity.resources.memory_scope_session_desc
import com.promenar.infinity.resources.settings_ia_doc_scope_kb
import com.promenar.infinity.resources.settings_ia_doc_scope_kb_desc
import com.promenar.infinity.resources.settings_ia_doc_scope_workspace_desc
import com.promenar.infinity.resources.settings_ia_scope_above_cap
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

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

private fun ConversationScope.descriptionResource(resource: ScopeResource): StringResource = when (resource) {
    ScopeResource.Graph -> when (this) {
        ConversationScope.SESSION -> Res.string.graph_scope_session_desc
        ConversationScope.AGENT -> Res.string.graph_scope_agent_desc
        ConversationScope.ALL_AGENTS -> Res.string.graph_scope_all_agents_desc
    }
    else -> when (this) {
        ConversationScope.SESSION -> Res.string.memory_scope_session_desc
        ConversationScope.AGENT -> Res.string.memory_scope_agent_desc
        ConversationScope.ALL_AGENTS -> Res.string.memory_scope_all_agents_desc
    }
}

internal fun DocumentScope.labelResource(): StringResource = when (this) {
    DocumentScope.WORKSPACE -> Res.string.document_scope_workspace
    DocumentScope.KNOWLEDGE_BASE -> Res.string.settings_ia_doc_scope_kb
    DocumentScope.ALL_INDEXED -> Res.string.document_scope_all
}

private fun DocumentScope.descriptionResource(): StringResource = when (this) {
    DocumentScope.WORKSPACE -> Res.string.settings_ia_doc_scope_workspace_desc
    DocumentScope.KNOWLEDGE_BASE -> Res.string.settings_ia_doc_scope_kb_desc
    DocumentScope.ALL_INDEXED -> Res.string.document_scope_all_desc
}

internal fun scopeLabelResource(resource: ScopeResource, ordinal: Int): StringResource =
    if (resource == ScopeResource.Documents) DocumentScope.entries[ordinal].labelResource()
    else ConversationScope.entries[ordinal].labelResource(resource)

/** 档位选择面板中的一项；[ordinal] 对应两种范围枚举的声明顺序。 */
internal data class ScopeChoice(val label: StringResource, val description: StringResource, val ordinal: Int)

internal fun scopeChoices(resource: ScopeResource): List<ScopeChoice> = if (resource == ScopeResource.Documents) {
    DocumentScope.entries.map { ScopeChoice(it.labelResource(), it.descriptionResource(), it.ordinal) }
} else {
    ConversationScope.entries.map { ScopeChoice(it.labelResource(resource), it.descriptionResource(resource), it.ordinal) }
}

/**
 * 档位单选面板，选中即关闭。超过 [maxOrdinal] 的档位保留在列表中但不可选，并注明原因，
 * 让用户知道更大的范围存在、由智能体设置限制，可去调高（S7）。
 */
@Composable
internal fun ScopePickerSheet(
    show: Boolean,
    title: String,
    resource: ScopeResource,
    selectedOrdinal: Int,
    onSelect: (Int) -> Unit,
    onDismiss: () -> Unit,
    maxOrdinal: Int = Int.MAX_VALUE,
    testTagPrefix: String = "scope_${resource.name.lowercase()}",
) {
    InfinityBottomSheet(show = show, onDismiss = onDismiss, title = title, scrollContent = true) {
        ScopeChoiceList(resource, selectedOrdinal, { onSelect(it); onDismiss() }, maxOrdinal, testTagPrefix)
    }
}

@Composable
internal fun ScopeChoiceList(
    resource: ScopeResource,
    selectedOrdinal: Int,
    onSelect: (Int) -> Unit,
    maxOrdinal: Int = Int.MAX_VALUE,
    testTagPrefix: String = "scope_${resource.name.lowercase()}",
) {
    scopeChoices(resource).forEach { choice ->
        val allowed = choice.ordinal <= maxOrdinal
        val selected = choice.ordinal == selectedOrdinal
        InfinitySettingsItem(
            horizontalPadding = 0.dp,
            title = stringResource(choice.label),
            subtitle = stringResource(if (allowed) choice.description else Res.string.settings_ia_scope_above_cap),
            subtitleMaxLines = 1,
            role = Role.RadioButton,
            selected = selected,
            enabled = allowed,
            modifier = Modifier.testTag("${testTagPrefix}_${choice.ordinal}"),
            onClick = { onSelect(choice.ordinal) },
            trailingContent = {
                Box(Modifier.size(20.dp), contentAlignment = Alignment.Center) {
                    if (selected) Icon(Icons.Rounded.Check, null, Modifier.size(20.dp), MaterialTheme.colorScheme.primary)
                }
            },
        )
    }
}
