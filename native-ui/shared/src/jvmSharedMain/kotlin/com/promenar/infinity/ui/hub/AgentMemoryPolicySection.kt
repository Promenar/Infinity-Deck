package com.promenar.infinity.ui.hub

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ExpandMore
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
import androidx.compose.ui.unit.dp
import com.promenar.infinity.data.agent.AgentMemoryPolicy
import com.promenar.infinity.data.agent.GlobalMemoryPolicy
import com.promenar.infinity.data.model.ConversationScope
import com.promenar.infinity.data.rag.KgCollectionSummary
import com.promenar.infinity.resources.Res
import com.promenar.infinity.resources.agent_memory_section
import com.promenar.infinity.resources.agent_scope_footer
import com.promenar.infinity.resources.agent_scope_footer_link
import com.promenar.infinity.resources.perm_active_memory
import com.promenar.infinity.resources.perm_collections
import com.promenar.infinity.resources.perm_collections_all
import com.promenar.infinity.resources.perm_collections_all_desc
import com.promenar.infinity.resources.perm_collections_count
import com.promenar.infinity.resources.perm_collections_default_heading
import com.promenar.infinity.resources.perm_collections_pick_heading
import com.promenar.infinity.resources.perm_default_all
import com.promenar.infinity.resources.perm_default_all_desc
import com.promenar.infinity.resources.perm_default_none
import com.promenar.infinity.resources.perm_default_none_desc
import com.promenar.infinity.resources.perm_default_value
import com.promenar.infinity.resources.perm_global_heading
import com.promenar.infinity.resources.perm_global_memory
import com.promenar.infinity.resources.perm_reach_heading
import com.promenar.infinity.resources.perm_reach_value
import com.promenar.infinity.ui.common.CollectionCheckList
import com.promenar.infinity.ui.common.InfinityBottomSheet
import com.promenar.infinity.ui.common.InfinityDropdownMenu
import com.promenar.infinity.ui.common.InfinityMenuItem
import com.promenar.infinity.ui.common.InfinitySettingsItem
import com.promenar.infinity.ui.common.InfinitySettingsSection
import com.promenar.infinity.ui.common.InfinityValueRow
import com.promenar.infinity.ui.common.PermissionChoiceItem
import com.promenar.infinity.ui.common.PermissionChoiceList
import com.promenar.infinity.ui.common.PermissionHeading
import com.promenar.infinity.ui.common.SettingsToggle
import com.promenar.infinity.ui.common.activeMemoryChoiceItems
import com.promenar.infinity.ui.common.activeMemoryLabelResource
import com.promenar.infinity.ui.common.globalMemoryChoiceItems
import com.promenar.infinity.ui.common.globalMemoryLabelResource
import com.promenar.infinity.ui.common.infinityMenuHost
import com.promenar.infinity.ui.common.reachChoiceItems
import com.promenar.infinity.ui.common.reachLabelResource
import com.promenar.infinity.ui.theme.InfinityMotion
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/**
 * 智能体检索权限：全局记忆（三档与可达上限）、主动记忆默认模式与可用资料。会话创建时继承，
 * 之后在这里的允许范围内调整；收紧时会话按上限执行、保存的选择不变，放宽后自动恢复。
 */
@Composable
internal fun AgentScopeSection(
    policy: AgentMemoryPolicy,
    onPolicyChange: ((AgentMemoryPolicy) -> AgentMemoryPolicy) -> Unit,
    onOpenKnowledgeSettings: (() -> Unit)? = null,
    collections: List<KgCollectionSummary> = emptyList(),
) {
    var editing by remember { mutableStateOf<AgentPermission?>(null) }
    var activeMemoryMenuOpen by remember { mutableStateOf(false) }
    val activeChoice = activeMemoryChoiceItems.firstOrNull { it.value == policy.activeMemoryDefault }
    val activeMemoryLabel = stringResource(activeMemoryLabelResource(policy.activeMemoryDefault))
    InfinitySettingsSection(
        title = stringResource(Res.string.agent_memory_section),
        linkedFooter = agentScopeFooter(onOpenKnowledgeSettings),
    ) {
        InfinityValueRow(
            title = stringResource(Res.string.perm_global_memory),
            value = stringResource(globalMemoryLabelResource(policy.globalMemory)),
            subtitle = if (policy.globalMemory == GlobalMemoryPolicy.FORBID) null
            else stringResource(Res.string.perm_reach_value, stringResource(reachLabelResource(policy.memoryCap))),
            onClick = { editing = AgentPermission.GlobalMemory },
            modifier = Modifier.testTag("agent_perm_global_memory"),
        )
        InfinitySettingsItem(
            title = stringResource(Res.string.perm_active_memory),
            subtitle = activeChoice?.description?.let { stringResource(it) },
            onClick = { activeMemoryMenuOpen = true },
            modifier = Modifier
                .semantics { stateDescription = activeMemoryLabel }
                .infinityMenuHost(active = activeMemoryMenuOpen)
                .testTag("agent_perm_active_memory"),
            trailingContent = {
                Box {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Text(
                            text = activeMemoryLabel,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            softWrap = false,
                        )
                        Icon(
                            imageVector = Icons.Rounded.ExpandMore,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    InfinityDropdownMenu(
                        expanded = activeMemoryMenuOpen,
                        onDismissRequest = { activeMemoryMenuOpen = false },
                        alignToAnchorEnd = true,
                    ) {
                        activeMemoryChoiceItems.forEachIndexed { index, item ->
                            val selected = item.value == policy.activeMemoryDefault
                            InfinityMenuItem(
                                text = { Text(stringResource(item.label), maxLines = 1, softWrap = false) },
                                selected = selected,
                                onClick = {
                                    onPolicyChange { it.copy(activeMemoryDefault = item.value) }
                                    activeMemoryMenuOpen = false
                                },
                                modifier = Modifier.testTag("agent_perm_active_$index"),
                            )
                        }
                    }
                }
            },
        )
        val allowed = policy.allowedCollectionIds
        InfinityValueRow(
            title = stringResource(Res.string.perm_collections),
            value = if (allowed == null) stringResource(Res.string.perm_collections_all)
            else pluralStringResource(Res.plurals.perm_collections_count, allowed.size, allowed.size),
            subtitle = stringResource(
                Res.string.perm_default_value,
                stringResource(if (policy.defaultCollectionIds?.isEmpty() == true) Res.string.perm_default_none else Res.string.perm_default_all),
            ),
            onClick = { editing = AgentPermission.Collections },
            modifier = Modifier.testTag("agent_perm_collections"),
        )
    }
    when (editing) {
        AgentPermission.GlobalMemory -> InfinityBottomSheet(
            show = true,
            onDismiss = { editing = null },
            title = stringResource(Res.string.perm_global_memory),
            scrollContent = true,
        ) {
            PermissionHeading(stringResource(Res.string.perm_global_heading))
            PermissionChoiceList(
                choices = globalMemoryChoiceItems,
                selected = policy.globalMemory,
                onSelect = { value -> onPolicyChange { it.copy(globalMemory = value) } },
                testTagPrefix = "agent_perm_global",
            )
            PermissionHeading(stringResource(Res.string.perm_reach_heading))
            PermissionChoiceList(
                choices = reachChoiceItems(),
                selected = if (policy.memoryCap == ConversationScope.ALL_AGENTS) ConversationScope.ALL_AGENTS else ConversationScope.AGENT,
                // 新会话的全局记忆范围取上限。
                onSelect = { value -> onPolicyChange { it.copy(memoryCap = value, memoryDefault = value).normalized() } },
                testTagPrefix = "agent_perm_reach",
                enabled = policy.globalMemory != GlobalMemoryPolicy.FORBID,
            )
        }
        AgentPermission.Collections -> InfinityBottomSheet(
            show = true,
            onDismiss = { editing = null },
            title = stringResource(Res.string.perm_collections),
            scrollContent = true,
        ) {
            val allowed = policy.allowedCollectionIds
            SettingsToggle(
                title = stringResource(Res.string.perm_collections_all),
                description = stringResource(Res.string.perm_collections_all_desc),
                checked = allowed == null,
                onCheckedChange = { all ->
                    onPolicyChange { it.copy(allowedCollectionIds = if (all) null else collections.map(KgCollectionSummary::id)) }
                },
                modifier = Modifier.testTag("agent_perm_collections_all"),
            )
            AnimatedVisibility(visible = allowed != null, enter = InfinityMotion.expandIn, exit = InfinityMotion.shrinkOut) {
                Column {
                    PermissionHeading(stringResource(Res.string.perm_collections_pick_heading))
                    CollectionCheckList(
                        collections = collections,
                        checked = allowed.orEmpty().toSet(),
                        onToggle = { id, on ->
                            onPolicyChange { current ->
                                val ids = current.allowedCollectionIds.orEmpty()
                                current.copy(allowedCollectionIds = if (on) (ids + id).distinct() else ids - id)
                            }
                        },
                        testTagPrefix = "agent_perm_collection",
                    )
                }
            }
            PermissionHeading(stringResource(Res.string.perm_collections_default_heading))
            PermissionChoiceList(
                choices = listOf(
                    PermissionChoiceItem(false, Res.string.perm_default_all, Res.string.perm_default_all_desc),
                    PermissionChoiceItem(true, Res.string.perm_default_none, Res.string.perm_default_none_desc),
                ),
                selected = policy.defaultCollectionIds?.isEmpty() == true,
                onSelect = { none -> onPolicyChange { it.copy(defaultCollectionIds = if (none) emptyList() else null) } },
                testTagPrefix = "agent_perm_default",
            )
        }
        null -> Unit
    }
}

private enum class AgentPermission { GlobalMemory, Collections }

/** 页脚中的“知识库设置”可点；没有跳转时只显示文字。 */
@Composable
private fun agentScopeFooter(onOpenKnowledgeSettings: (() -> Unit)?): AnnotatedString {
    val linkText = stringResource(Res.string.agent_scope_footer_link)
    val full = stringResource(Res.string.agent_scope_footer, linkText)
    val linkColor = MaterialTheme.colorScheme.primary
    return remember(full, linkText, onOpenKnowledgeSettings, linkColor) {
        buildAnnotatedString {
            append(full)
            val start = full.indexOf(linkText)
            if (onOpenKnowledgeSettings != null && start >= 0) {
                addLink(
                    LinkAnnotation.Clickable(
                        tag = "knowledge_settings",
                        styles = TextLinkStyles(SpanStyle(color = linkColor, textDecoration = TextDecoration.Underline)),
                        linkInteractionListener = { onOpenKnowledgeSettings() },
                    ),
                    start,
                    start + linkText.length,
                )
            }
        }
    }
}
