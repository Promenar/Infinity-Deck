package com.promenar.infinity.ui.common

import androidx.annotation.StringRes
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.promenar.infinity.R
import com.promenar.infinity.data.agent.GlobalMemoryPolicy
import com.promenar.infinity.data.model.ActiveMemoryMode
import com.promenar.infinity.data.model.ConversationScope

/** Android 尚未迁移页面使用的 `@StringRes Int` 选项兼容模型；跨端代码请改用 [PermissionChoiceItem]。 */
internal data class PermissionChoice<T>(
    val value: T,
    @StringRes val labelRes: Int,
    @StringRes val descriptionRes: Int,
    val enabled: Boolean = true,
    @StringRes val disabledReason: Int? = null,
)

/** Android `@StringRes Int` 选项列表兼容重载。 */
@JvmName("PermissionChoiceListAndroid")
@Composable
internal fun <T> PermissionChoiceList(
    choices: List<PermissionChoice<T>>,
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
            title = stringResource(choice.labelRes),
            subtitle = stringResource(if (choice.enabled) choice.descriptionRes else choice.disabledReason ?: choice.descriptionRes),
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

internal val globalMemoryChoices = listOf(
    PermissionChoice(GlobalMemoryPolicy.FORBID, R.string.perm_global_forbid, R.string.perm_global_forbid_desc),
    PermissionChoice(GlobalMemoryPolicy.ALLOW_DEFAULT_OFF, R.string.perm_global_allow_off, R.string.perm_global_allow_off_desc),
    PermissionChoice(GlobalMemoryPolicy.ALLOW_DEFAULT_ON, R.string.perm_global_allow_on, R.string.perm_global_allow_on_desc),
)

internal fun reachChoices(cap: ConversationScope = ConversationScope.ALL_AGENTS) = listOf(
    PermissionChoice(ConversationScope.AGENT, R.string.perm_reach_agent, R.string.perm_reach_agent_desc),
    PermissionChoice(
        ConversationScope.ALL_AGENTS, R.string.perm_reach_all, R.string.perm_reach_all_desc,
        enabled = cap == ConversationScope.ALL_AGENTS, disabledReason = R.string.memory_scope_above_cap,
    ),
)

internal val activeMemoryChoices = listOf(
    PermissionChoice(ActiveMemoryMode.SHARED, R.string.perm_active_shared, R.string.perm_active_shared_desc),
    PermissionChoice(ActiveMemoryMode.ISOLATED, R.string.perm_active_isolated, R.string.perm_active_isolated_desc),
)

@StringRes
internal fun globalMemoryLabel(policy: GlobalMemoryPolicy): Int =
    globalMemoryChoices.first { it.value == policy }.labelRes

@StringRes
internal fun reachLabel(scope: ConversationScope): Int =
    if (scope == ConversationScope.ALL_AGENTS) R.string.perm_reach_all else R.string.perm_reach_agent

@StringRes
internal fun activeMemoryLabel(mode: ActiveMemoryMode): Int =
    if (mode == ActiveMemoryMode.ISOLATED) R.string.perm_active_isolated else R.string.perm_active_shared
