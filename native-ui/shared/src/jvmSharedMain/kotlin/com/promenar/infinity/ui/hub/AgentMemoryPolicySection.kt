package com.promenar.infinity.ui.hub

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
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
import androidx.compose.ui.text.style.TextOverflow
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
import com.promenar.infinity.resources.perm_default_none
import com.promenar.infinity.resources.perm_default_value
import com.promenar.infinity.resources.perm_global_memory
import com.promenar.infinity.resources.perm_reach_heading
import com.promenar.infinity.ui.common.CollectionCheckList
import com.promenar.infinity.ui.common.InfinityBottomSheet
import com.promenar.infinity.ui.common.InfinityDropdownMenu
import com.promenar.infinity.ui.common.InfinityMenuItem
import com.promenar.infinity.ui.common.InfinityScrollingLine
import com.promenar.infinity.ui.common.InfinitySegment
import com.promenar.infinity.ui.common.InfinitySegmentedControl
import com.promenar.infinity.ui.common.InfinitySettingsItem
import com.promenar.infinity.ui.common.InfinitySettingsSection
import com.promenar.infinity.ui.common.InfinityValueRow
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
    var editingCollections by remember { mutableStateOf(false) }
    var globalMemoryMenuOpen by remember { mutableStateOf(false) }
    var reachMenuOpen by remember { mutableStateOf(false) }
    var activeMemoryMenuOpen by remember { mutableStateOf(false) }
    val globalChoice = globalMemoryChoiceItems.firstOrNull { it.value == policy.globalMemory }
    val globalMemoryLabel = stringResource(globalMemoryLabelResource(policy.globalMemory))
    val effectiveReach = if (policy.memoryCap == ConversationScope.ALL_AGENTS) {
        ConversationScope.ALL_AGENTS
    } else {
        ConversationScope.AGENT
    }
    val reachChoices = remember { reachChoiceItems() }
    val reachChoice = reachChoices.firstOrNull { it.value == effectiveReach }
    val reachLabel = stringResource(reachLabelResource(effectiveReach))
    val activeChoice = activeMemoryChoiceItems.firstOrNull { it.value == policy.activeMemoryDefault }
    val activeMemoryLabel = stringResource(activeMemoryLabelResource(policy.activeMemoryDefault))
    InfinitySettingsSection(
        title = stringResource(Res.string.agent_memory_section),
        ordinal = 2,
        linkedFooter = agentScopeFooter(onOpenKnowledgeSettings),
    ) {
        // 全局记忆 3 项闭合单选采用行尾紧贴下拉选单，对齐紧邻的主动记忆行。
        InfinitySettingsItem(
            title = stringResource(Res.string.perm_global_memory),
            subtitle = globalChoice?.description?.let { stringResource(it) },
            onClick = { globalMemoryMenuOpen = true },
            modifier = Modifier
                .semantics { stateDescription = globalMemoryLabel }
                .infinityMenuHost(active = globalMemoryMenuOpen)
                .testTag("agent_perm_global_memory"),
            trailingContent = {
                Box {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        InfinityScrollingLine(Modifier.widthIn(max = 160.dp)) {
                            Text(
                                text = globalMemoryLabel,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                softWrap = false,
                            )
                        }
                        Icon(
                            imageVector = Icons.Rounded.ExpandMore,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    InfinityDropdownMenu(
                        expanded = globalMemoryMenuOpen,
                        onDismissRequest = { globalMemoryMenuOpen = false },
                        alignToAnchorEnd = true,
                    ) {
                        globalMemoryChoiceItems.forEachIndexed { index, item ->
                            InfinityMenuItem(
                                text = {
                                    Text(
                                        text = stringResource(item.label),
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                },
                                selected = item.value == policy.globalMemory,
                                onClick = {
                                    onPolicyChange { it.copy(globalMemory = item.value) }
                                    globalMemoryMenuOpen = false
                                },
                                modifier = Modifier.testTag("agent_perm_global_$index"),
                            )
                        }
                    }
                }
            },
        )
        AnimatedVisibility(
            visible = policy.globalMemory != GlobalMemoryPolicy.FORBID,
            enter = InfinityMotion.expandIn,
            exit = InfinityMotion.shrinkOut,
        ) {
            InfinitySettingsItem(
                title = stringResource(Res.string.perm_reach_heading),
                subtitle = reachChoice?.description?.let { stringResource(it) },
                onClick = { reachMenuOpen = true },
                modifier = Modifier
                    .semantics { stateDescription = reachLabel }
                    .infinityMenuHost(active = reachMenuOpen)
                    .testTag("agent_perm_reach"),
                trailingContent = {
                    Box {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(2.dp),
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
                                modifier = Modifier.size(18.dp),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        InfinityDropdownMenu(
                            expanded = reachMenuOpen,
                            onDismissRequest = { reachMenuOpen = false },
                            alignToAnchorEnd = true,
                        ) {
                            reachChoices.forEachIndexed { index, item ->
                                InfinityMenuItem(
                                    text = {
                                        Text(
                                            text = stringResource(item.label),
                                            maxLines = 1,
                                            softWrap = false,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    },
                                    selected = item.value == effectiveReach,
                                    onClick = {
                                        // 新会话的全局记忆范围取上限。
                                        onPolicyChange { it.copy(memoryCap = item.value, memoryDefault = item.value).normalized() }
                                        reachMenuOpen = false
                                    },
                                    modifier = Modifier.testTag("agent_perm_reach_$index"),
                                )
                            }
                        }
                    }
                },
            )
        }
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
                                text = { Text(stringResource(item.label), maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis) },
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
            onClick = { editingCollections = true },
            modifier = Modifier.testTag("agent_perm_collections"),
        )
    }
    if (editingCollections) {
        InfinityBottomSheet(
            show = true,
            onDismiss = { editingCollections = false },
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
            InfinitySegmentedControl(
                segments = listOf(
                    InfinitySegment(false, stringResource(Res.string.perm_default_all), tag = "agent_perm_default_0"),
                    InfinitySegment(true, stringResource(Res.string.perm_default_none), tag = "agent_perm_default_1"),
                ),
                selected = policy.defaultCollectionIds?.isEmpty() == true,
                onSelect = { none -> onPolicyChange { it.copy(defaultCollectionIds = if (none) emptyList() else null) } },
                fillWidth = true,
                modifier = Modifier.padding(top = 4.dp),
            )
        }
    }
}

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
