package com.promenar.infinity.ui.common

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.promenar.infinity.data.agent.GlobalMemoryPolicy
import com.promenar.infinity.data.model.ActiveMemoryMode
import com.promenar.infinity.data.model.ConversationScope
import com.promenar.infinity.data.rag.KgCollectionSummary
import com.promenar.infinity.resources.Res
import com.promenar.infinity.resources.kg_spaces_shared_collection_title
import com.promenar.infinity.resources.ks_graph_lock_agent
import com.promenar.infinity.resources.ks_graph_page_option_meta
import com.promenar.infinity.resources.memory_scope_above_cap
import com.promenar.infinity.resources.perm_active_isolated
import com.promenar.infinity.resources.perm_active_isolated_desc
import com.promenar.infinity.resources.perm_active_shared
import com.promenar.infinity.resources.perm_active_shared_desc
import com.promenar.infinity.resources.perm_collections_empty
import com.promenar.infinity.resources.perm_global_allow_off
import com.promenar.infinity.resources.perm_global_allow_off_desc
import com.promenar.infinity.resources.perm_global_allow_on
import com.promenar.infinity.resources.perm_global_allow_on_desc
import com.promenar.infinity.resources.perm_global_forbid
import com.promenar.infinity.resources.perm_global_forbid_desc
import com.promenar.infinity.resources.perm_reach_agent
import com.promenar.infinity.resources.perm_reach_agent_desc
import com.promenar.infinity.resources.perm_reach_all
import com.promenar.infinity.resources.perm_reach_all_desc
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/** 单选项：标签、说明与是否可选；不可选时以 [disabledReason] 取代说明。 */
internal data class PermissionChoiceItem<T>(
    val value: T,
    val label: StringResource,
    val description: StringResource,
    val enabled: Boolean = true,
    val disabledReason: StringResource? = null,
)

/** 面板中的单选列表，与范围选择列表同一样式。 */
@Composable
internal fun <T> PermissionChoiceList(
    choices: List<PermissionChoiceItem<T>>,
    selected: T,
    onSelect: (T) -> Unit,
    testTagPrefix: String,
    enabled: Boolean = true,
) {
    choices.forEachIndexed { index, choice ->
        val isSelected = choice.value == selected
        val allowed = enabled && choice.enabled
        InfinitySettingsItem(
            horizontalPadding = 0.dp,
            title = stringResource(choice.label),
            subtitle = stringResource(if (choice.enabled) choice.description else choice.disabledReason ?: choice.description),
            subtitleMaxLines = 1,
            role = Role.RadioButton,
            selected = isSelected,
            enabled = allowed,
            modifier = Modifier.testTag("${testTagPrefix}_$index"),
            onClick = { onSelect(choice.value) },
            trailingContent = {
                Box(Modifier.size(20.dp), contentAlignment = Alignment.Center) {
                    if (isSelected) Icon(Icons.Rounded.Check, null, Modifier.size(20.dp), MaterialTheme.colorScheme.primary)
                }
            },
        )
    }
}

/** 面板内的小标题。 */
@Composable
internal fun PermissionHeading(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(top = 12.dp, bottom = 4.dp),
    )
}

/** 默认资料合集标题解析（与知识图谱页保持同一命名规则，避免 ui/common 反向依赖 ui/rag）。 */
internal fun defaultCollectionTitle(collection: KgCollectionSummary, sharedTitle: String): String =
    if (collection.kind == "shared") sharedTitle else collection.title.ifBlank { collection.rootRef.orEmpty().substringAfterLast('/') }

/** 资料合集勾选列表；[locked] 中的合集保留在列表里、停用并写明受智能体限制。 */
@Composable
internal fun CollectionCheckList(
    collections: List<KgCollectionSummary>,
    checked: Set<String>,
    onToggle: (String, Boolean) -> Unit,
    testTagPrefix: String,
    locked: Set<String> = emptySet(),
    enabled: Boolean = true,
    titleResolver: (KgCollectionSummary, String) -> String = ::defaultCollectionTitle,
) {
    val sharedTitle = stringResource(Res.string.kg_spaces_shared_collection_title)
    if (collections.isEmpty()) {
        Text(
            stringResource(Res.string.perm_collections_empty),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(vertical = 12.dp),
        )
        return
    }
    collections.forEach { collection ->
        val isLocked = collection.id in locked
        val isChecked = collection.id in checked && !isLocked
        InfinitySettingsItem(
            horizontalPadding = 0.dp,
            title = titleResolver(collection, sharedTitle),
            subtitle = if (isLocked) stringResource(Res.string.ks_graph_lock_agent)
            else stringResource(Res.string.ks_graph_page_option_meta, collection.documentCount, collection.nodeCount),
            role = Role.Checkbox,
            selected = isChecked,
            enabled = enabled && !isLocked,
            modifier = Modifier.testTag("${testTagPrefix}_${collection.id}"),
            onClick = { onToggle(collection.id, !isChecked) },
            trailingContent = { Checkbox(checked = isChecked, onCheckedChange = null, enabled = enabled && !isLocked) },
        )
    }
}

internal val globalMemoryChoiceItems = listOf(
    PermissionChoiceItem(GlobalMemoryPolicy.FORBID, Res.string.perm_global_forbid, Res.string.perm_global_forbid_desc),
    PermissionChoiceItem(GlobalMemoryPolicy.ALLOW_DEFAULT_OFF, Res.string.perm_global_allow_off, Res.string.perm_global_allow_off_desc),
    PermissionChoiceItem(GlobalMemoryPolicy.ALLOW_DEFAULT_ON, Res.string.perm_global_allow_on, Res.string.perm_global_allow_on_desc),
)

/** 全局记忆的两种范围；[cap] 为智能体上限，超出部分停用。 */
internal fun reachChoiceItems(cap: ConversationScope = ConversationScope.ALL_AGENTS) = listOf(
    PermissionChoiceItem(ConversationScope.AGENT, Res.string.perm_reach_agent, Res.string.perm_reach_agent_desc),
    PermissionChoiceItem(
        ConversationScope.ALL_AGENTS, Res.string.perm_reach_all, Res.string.perm_reach_all_desc,
        enabled = cap == ConversationScope.ALL_AGENTS, disabledReason = Res.string.memory_scope_above_cap,
    ),
)

internal val activeMemoryChoiceItems = listOf(
    PermissionChoiceItem(ActiveMemoryMode.SHARED, Res.string.perm_active_shared, Res.string.perm_active_shared_desc),
    PermissionChoiceItem(ActiveMemoryMode.ISOLATED, Res.string.perm_active_isolated, Res.string.perm_active_isolated_desc),
)

internal fun globalMemoryLabelResource(policy: GlobalMemoryPolicy): StringResource =
    globalMemoryChoiceItems.first { it.value == policy }.label

internal fun reachLabelResource(scope: ConversationScope): StringResource =
    if (scope == ConversationScope.ALL_AGENTS) Res.string.perm_reach_all else Res.string.perm_reach_agent

internal fun activeMemoryLabelResource(mode: ActiveMemoryMode): StringResource =
    if (mode == ActiveMemoryMode.ISOLATED) Res.string.perm_active_isolated else Res.string.perm_active_shared
