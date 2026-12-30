package com.promenar.infinity.ui.chat

import com.promenar.infinity.resources.Res
import com.promenar.infinity.resources.chat_step_summary_separator
import com.promenar.infinity.resources.ks_graph_lock_agent
import com.promenar.infinity.resources.memory_scope_capped
import com.promenar.infinity.resources.memory_scope_feature_off
import com.promenar.infinity.resources.memory_scope_reach_sessions
import com.promenar.infinity.resources.memory_scope_row_documents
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
import com.promenar.infinity.resources.perm_reach_heading
import com.promenar.infinity.resources.rag_trace_reach_agents
import com.promenar.infinity.resources.settings_ia_scope_footer
import com.promenar.infinity.resources.settings_ia_scope_footer_link
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ExpandLess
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
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.promenar.infinity.data.agent.AgentMemoryPolicy
import com.promenar.infinity.data.agent.GlobalMemoryPolicy
import com.promenar.infinity.data.model.ActiveMemoryMode
import com.promenar.infinity.data.model.ConversationScope
import com.promenar.infinity.data.model.RagOptions
import com.promenar.infinity.data.rag.ConversationReachStats
import com.promenar.infinity.data.rag.KgCollectionSummary
import com.promenar.infinity.ui.common.CollectionCheckList
import com.promenar.infinity.ui.common.InfinityDropdownMenu
import com.promenar.infinity.ui.common.InfinityMenuItem
import com.promenar.infinity.ui.common.InfinityScrollingLine
import com.promenar.infinity.ui.common.InfinitySettingsItem
import com.promenar.infinity.ui.common.InfinitySettingsSection
import com.promenar.infinity.ui.common.InfinityValueRow
import com.promenar.infinity.ui.common.PermissionHeading
import com.promenar.infinity.ui.common.SettingsToggle
import com.promenar.infinity.ui.common.activeMemoryChoiceItems
import com.promenar.infinity.ui.common.infinityMenuHost
import com.promenar.infinity.ui.common.reachChoiceItems
import com.promenar.infinity.ui.common.reachLabelResource
import com.promenar.infinity.ui.theme.InfinityMotion
import com.promenar.infinity.ui.theme.InfinitySpacing
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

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
    /** 由外层会话设置面板提供的单弹层子页入口；为 null 时资料合集原地展开，不叠加第二层弹层。 */
    onOpenDocuments: (() -> Unit)? = null,
) {
    var reachMenuOpen by remember { mutableStateOf(false) }
    var docsExpanded by remember { mutableStateOf(false) }
    var activeMemoryMenuOpen by remember { mutableStateOf(false) }
    val forbidden = policy.globalMemory == GlobalMemoryPolicy.FORBID
    val globalOn = ragOptions.globalMemoryEnabled && !forbidden
    val effectiveReach = policy.clamp(ragOptions).memoryScope ?: ConversationScope.SESSION
    val allowed = policy.allowedCollectionIds?.toSet()
    val available = collections.filter { allowed == null || it.id in allowed }
    val selected = ragOptions.selectedCollectionIds
    InfinitySettingsSection(
        ordinal = 3,
        bottomSpacing = 17.dp,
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
        // 全局记忆改为原地开关 + 紧贴下拉选单，彻底消除会话设置弹层内的二级底部弹层。
        SettingsToggle(
            title = stringResource(Res.string.perm_global_memory),
            description = when {
                !memoryEnabled -> stringResource(Res.string.memory_scope_feature_off)
                forbidden -> stringResource(Res.string.perm_global_forbidden)
                !globalOn -> reachText ?: stringResource(Res.string.perm_global_toggle_desc)
                else -> stringResource(Res.string.perm_global_toggle_desc)
            },
            checked = memoryEnabled && globalOn,
            enabled = memoryEnabled && !forbidden,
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
        AnimatedVisibility(
            visible = memoryEnabled && globalOn,
            enter = InfinityMotion.expandIn,
            exit = InfinityMotion.shrinkOut,
        ) {
            val selectedScope = ragOptions.globalMemoryScope.coerceAtLeast(ConversationScope.AGENT)
            val reachLabel = stringResource(reachLabelResource(effectiveReach))
            val reachMenuActive = reachMenuOpen && memoryEnabled && globalOn
            val reachChoices = reachChoiceItems(policy.memoryCap)
            InfinitySettingsItem(
                title = stringResource(Res.string.perm_reach_heading),
                subtitle = if (ragOptions.globalMemoryScope > effectiveReach) {
                    stringResource(Res.string.memory_scope_capped, reachLabel)
                } else {
                    reachText
                },
                onClick = { reachMenuOpen = true },
                modifier = Modifier
                    .infinityMenuHost(active = reachMenuActive)
                    .semantics { stateDescription = reachLabel }
                    .testTag("session_scope_memory"),
                trailingContent = {
                    Box {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            InfinityScrollingLine(Modifier.widthIn(max = 160.dp)) {
                                Text(
                                    text = reachLabel,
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
                            expanded = reachMenuActive,
                            onDismissRequest = { reachMenuOpen = false },
                            alignToAnchorEnd = true,
                        ) {
                            reachChoices.forEachIndexed { index, choice ->
                                InfinityMenuItem(
                                    text = {
                                        Text(
                                            text = stringResource(choice.label),
                                            maxLines = 1,
                                            softWrap = false,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    },
                                    enabled = choice.enabled,
                                    selected = choice.value == selectedScope,
                                    modifier = Modifier.testTag("session_scope_reach_$index"),
                                    onClick = {
                                        reachMenuOpen = false
                                        onRagOptionsChange { current ->
                                            current.copy(
                                                globalMemoryScope = choice.value,
                                                memoryScope = if (current.globalMemoryEnabled) choice.value else ConversationScope.SESSION,
                                            )
                                        }
                                    },
                                )
                            }
                        }
                    }
                },
            )
        }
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
        if (onOpenDocuments != null) {
            InfinityValueRow(
                title = stringResource(Res.string.memory_scope_row_documents),
                value = docsValue,
                subtitle = if (ragOptions.enableDocs && restricted) stringResource(Res.string.ks_graph_lock_agent) else null,
                enabled = ragOptions.enableDocs,
                onClick = onOpenDocuments,
                modifier = Modifier.testTag("session_scope_documents"),
            )
        } else {
            InfinitySettingsItem(
                title = stringResource(Res.string.memory_scope_row_documents),
                subtitle = if (ragOptions.enableDocs && restricted) stringResource(Res.string.ks_graph_lock_agent) else null,
                enabled = ragOptions.enableDocs,
                onClick = { docsExpanded = !docsExpanded },
                modifier = Modifier
                    .semantics { stateDescription = docsValue }
                    .testTag("session_scope_documents"),
                trailingContent = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        InfinityScrollingLine(Modifier.widthIn(max = 160.dp)) {
                            Text(
                                text = docsValue,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                softWrap = false,
                            )
                        }
                        Icon(
                            imageVector = if (docsExpanded && ragOptions.enableDocs) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                },
            )
            AnimatedVisibility(
                visible = docsExpanded && ragOptions.enableDocs,
                enter = InfinityMotion.expandIn,
                exit = InfinityMotion.shrinkOut,
            ) {
                SessionDocumentsPickerContent(
                    ragOptions = ragOptions,
                    policy = policy,
                    collections = collections,
                    onRagOptionsChange = onRagOptionsChange,
                    modifier = Modifier.padding(horizontal = InfinitySpacing.RowHorizontal, vertical = InfinitySpacing.Small),
                )
            }
        }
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
}

/** 会话资料范围编辑正文：全部允许开关 + 合集勾选列表；供单弹层子页与原地折叠复用。 */
@Composable
internal fun SessionDocumentsPickerContent(
    ragOptions: RagOptions,
    policy: AgentMemoryPolicy,
    collections: List<KgCollectionSummary>,
    onRagOptionsChange: ((RagOptions) -> RagOptions) -> Unit,
    modifier: Modifier = Modifier,
) {
    val allowed = policy.allowedCollectionIds?.toSet()
    val available = collections.filter { allowed == null || it.id in allowed }
    val selected = ragOptions.selectedCollectionIds
    Column(modifier = modifier.fillMaxWidth()) {
        SettingsToggle(
            title = stringResource(Res.string.perm_default_all),
            description = stringResource(Res.string.perm_default_all_desc),
            checked = selected == null,
            enabled = ragOptions.enableDocs,
            onCheckedChange = { all ->
                onRagOptionsChange {
                    it.copy(selectedCollectionIds = if (all) null else available.map(KgCollectionSummary::id))
                }
            },
            modifier = Modifier.testTag("session_scope_docs_all"),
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
}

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
