package com.promenar.infinity.ui.chat

import com.promenar.infinity.resources.Res
import com.promenar.infinity.resources.chat_step_summary_separator
import com.promenar.infinity.resources.ks_graph_lock_agent
import com.promenar.infinity.resources.memory_scope_capped
import com.promenar.infinity.resources.memory_scope_feature_off
import com.promenar.infinity.resources.memory_scope_reach_sessions
import com.promenar.infinity.resources.memory_scope_row_documents
import com.promenar.infinity.resources.memory_scope_row_memory
import com.promenar.infinity.resources.memory_scope_section
import com.promenar.infinity.resources.perm_active_memory
import com.promenar.infinity.resources.perm_collections_pick_heading
import com.promenar.infinity.resources.perm_default_all
import com.promenar.infinity.resources.perm_default_all_desc
import com.promenar.infinity.resources.perm_docs_value_all
import com.promenar.infinity.resources.perm_docs_value_count
import com.promenar.infinity.resources.perm_docs_value_none
import com.promenar.infinity.resources.perm_global_forbidden
import com.promenar.infinity.resources.perm_global_memory
import com.promenar.infinity.resources.perm_global_toggle_desc
import com.promenar.infinity.resources.perm_global_value
import com.promenar.infinity.resources.perm_reach_heading
import com.promenar.infinity.resources.perm_session_only
import com.promenar.infinity.resources.rag_trace_reach_agents
import com.promenar.infinity.resources.settings_ia_scope_footer
import com.promenar.infinity.resources.settings_ia_scope_footer_link
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Hub
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextOverflow
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.promenar.infinity.data.agent.AgentMemoryPolicy
import com.promenar.infinity.data.agent.GlobalMemoryPolicy
import com.promenar.infinity.data.model.ActiveMemoryMode
import com.promenar.infinity.data.model.ConversationScope
import com.promenar.infinity.data.model.RagOptions
import com.promenar.infinity.data.rag.ConversationReachStats
import com.promenar.infinity.data.rag.KgCollectionSummary
import com.promenar.infinity.ui.common.CollectionCheckList
import com.promenar.infinity.ui.common.InfinityBottomSheet
import com.promenar.infinity.ui.common.InfinityDropdownMenu
import com.promenar.infinity.ui.common.InfinityMenuItem
import com.promenar.infinity.ui.common.InfinityScrollingLine
import com.promenar.infinity.ui.common.InfinitySettingsItem
import com.promenar.infinity.ui.common.InfinitySettingsSection
import com.promenar.infinity.ui.common.InfinityValueRow
import com.promenar.infinity.ui.common.PermissionChoiceItem
import com.promenar.infinity.ui.common.PermissionChoiceList
import com.promenar.infinity.ui.common.PermissionHeading
import com.promenar.infinity.ui.common.SettingsToggle
import com.promenar.infinity.ui.common.activeMemoryChoiceItems
import com.promenar.infinity.ui.common.infinityMenuHost
import com.promenar.infinity.ui.common.reachChoiceItems
import com.promenar.infinity.ui.common.reachLabelResource

/**
 * 会话的检索范围：对话记忆（默认只读本会话，开启全局记忆后可读其它会话）、资料（工作区加勾选的资料合集）
 * 与主动记忆模式。选择受智能体限制：超出时按智能体执行并注明原因，保存的选择不被改写。
 */
@Composable
internal fun SessionScopeSection(
    ragOptions: RagOptions,
    policy: AgentMemoryPolicy,
    onRagOptionsChange: ((RagOptions) -> RagOptions) -> Unit,
    reachStats: Map<ConversationScope, ConversationReachStats> = emptyMap(),
    /** 页脚“智能体设置”的去向（S7）；为 null 时页脚是纯文字。 */
    onOpenAgentSettings: (() -> Unit)? = null,
    collections: List<KgCollectionSummary> = emptyList(),
) {
    var editing by remember { mutableStateOf<SessionPermission?>(null) }
    var activeMemoryMenuOpen by remember { mutableStateOf(false) }
    val forbidden = policy.globalMemory == GlobalMemoryPolicy.FORBID
    val globalOn = ragOptions.globalMemoryEnabled && !forbidden
    val effectiveReach = policy.clamp(ragOptions).memoryScope ?: ConversationScope.SESSION
    val allowed = policy.allowedCollectionIds?.toSet()
    val available = collections.filter { allowed == null || it.id in allowed }
    val selected = ragOptions.selectedCollectionIds
    InfinitySettingsSection(
        title = stringResource(Res.string.memory_scope_section),
        linkedFooter = scopeFooter(onOpenAgentSettings),
    ) {
        val memoryEnabled = ragOptions.enableMemory
        val reachStatsEntry = reachStats[effectiveReach]
        val reachText = if (reachStatsEntry != null) {
            listOfNotNull(
                pluralStringResource(Res.plurals.memory_scope_reach_sessions, reachStatsEntry.sessionCount, reachStatsEntry.sessionCount),
                if (effectiveReach == ConversationScope.ALL_AGENTS) {
                    pluralStringResource(Res.plurals.rag_trace_reach_agents, reachStatsEntry.agentCount, reachStatsEntry.agentCount)
                } else null,
            ).joinToString(stringResource(Res.string.chat_step_summary_separator))
        } else {
            null
        }
        InfinityValueRow(
            title = stringResource(Res.string.memory_scope_row_memory),
            value = when {
                !memoryEnabled -> stringResource(Res.string.memory_scope_feature_off)
                globalOn -> stringResource(Res.string.perm_global_value, stringResource(reachLabelResource(effectiveReach)))
                else -> stringResource(Res.string.perm_session_only)
            },
            subtitle = when {
                !memoryEnabled -> null
                forbidden && ragOptions.globalMemoryEnabled -> stringResource(Res.string.perm_global_forbidden)
                globalOn && ragOptions.globalMemoryScope > effectiveReach ->
                    stringResource(Res.string.memory_scope_capped, stringResource(reachLabelResource(effectiveReach)))
                else -> reachText
            },
            enabled = memoryEnabled,
            onClick = { editing = SessionPermission.Memory },
            modifier = Modifier.testTag("session_scope_memory"),
        )
        val restricted = selected.orEmpty().any { allowed != null && it !in allowed }
        val docsValue = when {
            !ragOptions.enableDocs -> stringResource(Res.string.memory_scope_feature_off)
            selected == null && allowed == null -> stringResource(Res.string.perm_docs_value_all)
            else -> {
                val count = (selected?.filter { id -> available.any { it.id == id } } ?: available.map { it.id }).size
                if (count == 0) stringResource(Res.string.perm_docs_value_none)
                else pluralStringResource(Res.plurals.perm_docs_value_count, count, count)
            }
        }
        InfinityValueRow(
            title = stringResource(Res.string.memory_scope_row_documents),
            value = docsValue,
            subtitle = if (ragOptions.enableDocs && restricted) stringResource(Res.string.ks_graph_lock_agent) else null,
            enabled = ragOptions.enableDocs,
            onClick = { editing = SessionPermission.Documents },
            modifier = Modifier.testTag("session_scope_documents"),
        )
        val activeMode = ragOptions.activeMemoryMode ?: policy.activeMemoryDefault
        val activeChoice = activeMemoryChoiceItems.firstOrNull { it.value == activeMode } ?: activeMemoryChoiceItems.first()
        val activeModeLabel = stringResource(activeChoice.label)
        // 在会话设置弹层内采用行尾贴合下拉选单切换主动记忆模式，消除弹层套弹层。
        InfinitySettingsItem(
            title = stringResource(Res.string.perm_active_memory),
            subtitle = stringResource(activeChoice.description),
            onClick = { activeMemoryMenuOpen = true },
            modifier = Modifier
                .infinityMenuHost(active = activeMemoryMenuOpen)
                .semantics { stateDescription = activeModeLabel }
                .testTag("session_scope_active_memory"),
            trailingContent = {
                Box {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        InfinityScrollingLine(Modifier.widthIn(max = 160.dp)) {
                            Text(
                                text = activeModeLabel,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                softWrap = false,
                            )
                        }
                        Icon(
                            imageVector = Icons.Rounded.ExpandMore,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                    InfinityDropdownMenu(
                        expanded = activeMemoryMenuOpen,
                        onDismissRequest = { activeMemoryMenuOpen = false },
                        alignToAnchorEnd = true,
                    ) {
                        activeMemoryChoiceItems.forEachIndexed { index, choice ->
                            val label = stringResource(choice.label)
                            InfinityMenuItem(
                                leadingIcon = {
                                    Icon(
                                        imageVector = if (choice.value == ActiveMemoryMode.ISOLATED) {
                                            Icons.Rounded.Lock
                                        } else {
                                            Icons.Rounded.Hub
                                        },
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp),
                                    )
                                },
                                text = {
                                    Text(
                                        text = label,
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                },
                                selected = choice.value == activeMode,
                                modifier = Modifier.testTag("session_scope_active_$index"),
                                onClick = {
                                    activeMemoryMenuOpen = false
                                    onRagOptionsChange { it.copy(activeMemoryMode = choice.value) }
                                },
                            )
                        }
                    }
                }
            },
        )
    }
    when (editing) {
        SessionPermission.Memory -> InfinityBottomSheet(
            show = true, onDismiss = { editing = null }, title = stringResource(Res.string.memory_scope_row_memory), scrollContent = true,
        ) {
            SettingsToggle(
                title = stringResource(Res.string.perm_global_memory),
                description = stringResource(if (forbidden) Res.string.perm_global_forbidden else Res.string.perm_global_toggle_desc),
                checked = globalOn,
                enabled = !forbidden,
                onCheckedChange = { on ->
                    onRagOptionsChange { current ->
                        current.copy(
                            globalMemoryEnabled = on,
                            memoryScope = if (on) current.globalMemoryScope.coerceAtLeast(ConversationScope.AGENT) else ConversationScope.SESSION,
                        )
                    }
                },
                modifier = Modifier.testTag("session_scope_global_memory"),
            )
            PermissionHeading(stringResource(Res.string.perm_reach_heading))
            PermissionChoiceList(
                choices = reachChoiceItems(policy.memoryCap),
                selected = ragOptions.globalMemoryScope.coerceAtLeast(ConversationScope.AGENT),
                onSelect = { scope ->
                    onRagOptionsChange { current ->
                        current.copy(globalMemoryScope = scope, memoryScope = if (current.globalMemoryEnabled) scope else ConversationScope.SESSION)
                    }
                },
                testTagPrefix = "session_scope_reach",
                enabled = globalOn,
            )
        }
        SessionPermission.Documents -> InfinityBottomSheet(
            show = true, onDismiss = { editing = null }, title = stringResource(Res.string.memory_scope_row_documents), scrollContent = true,
        ) {
            PermissionChoiceList(
                choices = listOf(PermissionChoiceItem(true, Res.string.perm_default_all, Res.string.perm_default_all_desc)),
                selected = selected == null,
                onSelect = { onRagOptionsChange { it.copy(selectedCollectionIds = null) } },
                testTagPrefix = "session_scope_docs_all",
                enabled = ragOptions.enableDocs,
            )
            PermissionHeading(stringResource(Res.string.perm_collections_pick_heading))
            CollectionCheckList(
                collections = collections,
                checked = (selected ?: available.map { it.id }).toSet(),
                locked = collections.filter { allowed != null && it.id !in allowed }.mapTo(mutableSetOf()) { it.id },
                onToggle = { id, on ->
                    onRagOptionsChange { current ->
                        val base = current.selectedCollectionIds ?: available.map { it.id }
                        current.copy(selectedCollectionIds = if (on) (base + id).distinct() else base - id)
                    }
                },
                testTagPrefix = "session_scope_collection",
                enabled = ragOptions.enableDocs,
            )
        }
        null -> Unit
    }
}

private enum class SessionPermission { Memory, Documents }

/** 范围页脚：“智能体设置”可点时带下划线链接色。 */
@Composable
private fun scopeFooter(onOpenAgentSettings: (() -> Unit)?): AnnotatedString {
    val linkText = stringResource(Res.string.settings_ia_scope_footer_link)
    val full = stringResource(Res.string.settings_ia_scope_footer, linkText)
    val linkColor = MaterialTheme.colorScheme.primary
    return remember(full, linkText, onOpenAgentSettings, linkColor) {
        buildAnnotatedString {
            append(full)
            val start = full.indexOf(linkText)
            if (onOpenAgentSettings != null && start >= 0) {
                addLink(
                    LinkAnnotation.Clickable(
                        tag = "agent_settings",
                        styles = TextLinkStyles(SpanStyle(color = linkColor, textDecoration = TextDecoration.Underline)),
                        linkInteractionListener = { onOpenAgentSettings() },
                    ),
                    start,
                    start + linkText.length,
                )
            }
        }
    }
}
