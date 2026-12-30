package com.promenar.infinity.ui.chat

import com.promenar.infinity.resources.Res
import com.promenar.infinity.resources.chat_step_summary_separator
import com.promenar.infinity.resources.common_btn_cancel
import com.promenar.infinity.resources.ks_graph_bound
import com.promenar.infinity.resources.ks_graph_current
import com.promenar.infinity.resources.ks_graph_documents
import com.promenar.infinity.resources.ks_graph_entities
import com.promenar.infinity.resources.ks_graph_group_collection
import com.promenar.infinity.resources.ks_graph_group_header_collection
import com.promenar.infinity.resources.ks_graph_group_header_other
import com.promenar.infinity.resources.ks_graph_group_header_own
import com.promenar.infinity.resources.ks_graph_group_header_shared
import com.promenar.infinity.resources.ks_graph_group_other
import com.promenar.infinity.resources.ks_graph_group_own
import com.promenar.infinity.resources.ks_graph_group_shared
import com.promenar.infinity.resources.ks_graph_hint_merge
import com.promenar.infinity.resources.ks_graph_hint_read_only
import com.promenar.infinity.resources.ks_graph_lock_agent
import com.promenar.infinity.resources.ks_graph_lock_global
import com.promenar.infinity.resources.ks_graph_lock_reach
import com.promenar.infinity.resources.ks_graph_mode_read_only
import com.promenar.infinity.resources.ks_graph_mode_read_write
import com.promenar.infinity.resources.ks_graph_rebind
import com.promenar.infinity.resources.ks_graph_rebind_adds_docs
import com.promenar.infinity.resources.ks_graph_rebind_confirm
import com.promenar.infinity.resources.ks_graph_rebind_desc
import com.promenar.infinity.resources.ks_graph_retract
import com.promenar.infinity.resources.ks_graph_retract_confirm
import com.promenar.infinity.resources.ks_graph_retract_count
import com.promenar.infinity.resources.ks_graph_retract_message
import com.promenar.infinity.resources.ks_graph_retract_none
import com.promenar.infinity.resources.ks_graph_retract_title
import com.promenar.infinity.resources.ks_graph_section
import com.promenar.infinity.resources.memory_scope_feature_off
import com.promenar.infinity.resources.session_graph_queue_summary
import com.promenar.infinity.resources.session_graph_queue_title
import androidx.compose.foundation.layout.PaddingValues
import com.promenar.infinity.ui.common.InfinitySegment
import com.promenar.infinity.ui.common.InfinitySegmentedControl
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Hub
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.promenar.infinity.data.rag.SessionGraphQueueStatus
import com.promenar.infinity.ui.common.InfinityButton
import com.promenar.infinity.ui.common.InfinityButtonSize
import com.promenar.infinity.ui.common.InfinityButtonVariant
import com.promenar.infinity.ui.common.InfinityConfirmDialog
import com.promenar.infinity.ui.common.InfinitySettingsItem
import com.promenar.infinity.ui.common.InfinitySettingsRowLayout
import com.promenar.infinity.ui.common.InfinitySettingsSection
import com.promenar.infinity.ui.common.InfinityValueRow
import com.promenar.infinity.ui.theme.InfinityMotion
import com.promenar.infinity.ui.theme.InfinitySpacing
import com.promenar.infinity.ui.theme.forReading
import com.promenar.infinity.ui.theme.keepCjkTailTogether

/** 可绑定图谱的分组，决定改绑面板中的分组顺序与副标题写法。 */
internal enum class GraphGroup { Session, Collection, Shared, OtherSession }

/** 图谱不可选的原因；保留在列表中并写明原因，用户才知道它存在、去哪里放开。 */
internal enum class GraphLock { AgentRestricted, NeedsGlobalMemory, OutOfReach }

internal data class GraphChoice(
    val id: String,
    val group: GraphGroup,
    val title: String,
    /** 作品图谱为文件夹路径，会话图谱为所属智能体；可为空。 */
    val detail: String? = null,
    val documents: Int = 0,
    val entities: Int = 0,
    val lock: GraphLock? = null,
)

/** 会话当前的图谱绑定；[contribution] 为本会话写入非本会话图谱的实体与关系数，无写入时为空。 */
internal data class SessionGraphBindingUi(
    val current: GraphChoice,
    val readOnly: Boolean,
    val contribution: Pair<Int, Int>? = null,
)

/**
 * 会话设置中的“知识图谱”分区：一个会话恰好绑定一张图谱。显示当前图谱、只读或读写，
 * 可改绑到其它图谱；读写绑定到非本会话图谱时可整体撤回本会话写入的内容。
 */
@Composable
internal fun SessionGraphBindingSection(
    enabled: Boolean,
    binding: SessionGraphBindingUi?,
    choices: List<GraphChoice>,
    onRebind: (GraphChoice) -> Unit,
    onReadOnlyChange: (Boolean) -> Unit,
    onRetract: () -> Unit,
    graphQueue: SessionGraphQueueStatus? = null,
    /** 由会话设置面板注入的单弹层改绑子页入口；为 null 时原地展开，不叠加第二层弹层。 */
    onOpenRebind: (() -> Unit)? = null,
) {
    var inlinePicking by rememberSaveable { mutableStateOf(false) }
    var confirmRetract by rememberSaveable { mutableStateOf(false) }
    val footer = when {
        !enabled || binding == null -> null
        binding.readOnly -> stringResource(Res.string.ks_graph_hint_read_only)
        binding.current.group == GraphGroup.Session -> null
        else -> stringResource(Res.string.ks_graph_hint_merge, binding.current.title)
    }
    InfinitySettingsSection(
        ordinal = 4,
        bottomSpacing = 17.dp,
        title = stringResource(Res.string.ks_graph_section),
        footer = footer,
    ) {
        if (!enabled || binding == null) {
            InfinityValueRow(
                title = stringResource(Res.string.ks_graph_bound),
                value = stringResource(Res.string.memory_scope_feature_off),
                enabled = false,
                onClick = {},
                modifier = Modifier.testTag("session_graph_binding_off"),
            )
            return@InfinitySettingsSection
        }
        AnimatedContent(
            targetState = binding.current,
            transitionSpec = { InfinityMotion.fadeThrough() },
            contentKey = { it.id },
            label = "graphBinding",
        ) { current ->
            InfinitySettingsRowLayout(
                title = current.title,
                subtitle = graphSubtitle(current),
                icon = Icons.Rounded.Hub,
                singleLineTitle = true,
                modifier = Modifier.testTag("session_graph_binding_current"),
                trailingContent = {
                    InfinityButton(
                        text = stringResource(Res.string.ks_graph_rebind),
                        onClick = {
                            if (onOpenRebind != null) onOpenRebind() else inlinePicking = !inlinePicking
                        },
                        variant = InfinityButtonVariant.Surface,
                        size = InfinityButtonSize.Compact,
                        modifier = Modifier.testTag("session_graph_rebind"),
                    )
                },
            )
        }
        AnimatedVisibility(
            visible = onOpenRebind == null && inlinePicking,
            enter = InfinityMotion.expandIn,
            exit = InfinityMotion.shrinkOut,
        ) {
            GraphRebindContent(
                current = binding.current,
                choices = choices,
                onConfirm = { onRebind(it); inlinePicking = false },
                onDismiss = { inlinePicking = false },
                modifier = Modifier.padding(horizontal = InfinitySpacing.RowHorizontal, vertical = InfinitySpacing.Small),
            )
        }
        ReadModeRow(readOnly = binding.readOnly, onChange = onReadOnlyChange)
        AnimatedVisibility(
            visible = !binding.readOnly && binding.current.group != GraphGroup.Session,
            enter = InfinityMotion.expandIn,
            exit = InfinityMotion.shrinkOut,
        ) {
            val (entities, relations) = binding.contribution ?: (0 to 0)
            InfinitySettingsItem(
                title = stringResource(Res.string.ks_graph_retract),
                subtitle = if (binding.contribution == null) stringResource(Res.string.ks_graph_retract_none)
                else stringResource(Res.string.ks_graph_retract_count, entities, relations),
                enabled = binding.contribution != null,
                showChevron = true,
                onClick = { confirmRetract = true },
                modifier = Modifier.testTag("session_graph_retract"),
            )
        }
        if (graphQueue != null && !binding.readOnly && (graphQueue.pending > 0 || graphQueue.failed > 0)) {
            InfinitySettingsRowLayout(
                title = stringResource(Res.string.session_graph_queue_title),
                subtitle = stringResource(Res.string.session_graph_queue_summary, graphQueue.pending, graphQueue.failed),
                modifier = Modifier.testTag("session_graph_queue"),
            )
        }
    }
    if (confirmRetract && binding != null) {
        val (entities, relations) = binding.contribution ?: (0 to 0)
        InfinityConfirmDialog(
            title = stringResource(Res.string.ks_graph_retract_title),
            message = stringResource(Res.string.ks_graph_retract_message, binding.current.title, entities, relations),
            confirmText = stringResource(Res.string.ks_graph_retract_confirm),
            isDestructive = true,
            onConfirm = { confirmRetract = false; onRetract() },
            onCancel = { confirmRetract = false },
        )
    }
}

@Composable
private fun ReadModeRow(readOnly: Boolean, onChange: (Boolean) -> Unit) {
    val options = listOf(true to Res.string.ks_graph_mode_read_only, false to Res.string.ks_graph_mode_read_write)
    InfinitySegmentedControl(
        segments = options.map { (value, label) ->
            InfinitySegment(value, stringResource(label), tag = if (value) "session_graph_mode_ro" else "session_graph_mode_rw")
        },
        selected = readOnly,
        onSelect = { if (it != readOnly) onChange(it) },
        fillWidth = true,
        contentPadding = PaddingValues(horizontal = InfinitySpacing.RowHorizontal, vertical = 4.dp),
        modifier = Modifier.testTag("session_graph_mode"),
    )
}

/** 副标题：分组名、篇数（作品与通用知识）与实体数。 */
@Composable
internal fun graphSubtitle(choice: GraphChoice): String {
    val parts = buildList {
        add(when (choice.group) {
            GraphGroup.Session -> stringResource(Res.string.ks_graph_group_own)
            GraphGroup.Collection -> choice.detail ?: stringResource(Res.string.ks_graph_group_collection)
            GraphGroup.Shared -> stringResource(Res.string.ks_graph_group_shared)
            GraphGroup.OtherSession -> choice.detail ?: stringResource(Res.string.ks_graph_group_other)
        })
        if (choice.group == GraphGroup.Collection || choice.group == GraphGroup.Shared) {
            add(pluralStringResource(Res.plurals.ks_graph_documents, choice.documents, choice.documents))
        }
        add(pluralStringResource(Res.plurals.ks_graph_entities, choice.entities, choice.entities))
    }
    return parts.joinToString(stringResource(Res.string.chat_step_summary_separator))
}

/**
 * 改绑正文：按本会话、资料合集、通用知识、其它会话分组；先选再确认。
 * 嵌入会话设置面板的单弹层子页或原地展开区，严禁叠加第二层底部弹层。
 */
@Composable
internal fun GraphRebindContent(
    current: GraphChoice,
    choices: List<GraphChoice>,
    onConfirm: (GraphChoice) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var pendingId by rememberSaveable(current.id) { mutableStateOf(current.id) }
    val pending = remember(pendingId, choices) { choices.firstOrNull { it.id == pendingId } ?: current }
    Column(modifier = modifier.fillMaxWidth()) {
        Text(
            stringResource(Res.string.ks_graph_rebind_desc).keepCjkTailTogether(),
            style = MaterialTheme.typography.bodyMedium.forReading(),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(bottom = 4.dp),
        )
        GraphGroup.entries.forEach { group ->
            val items = choices.filter { it.group == group }
            if (items.isEmpty()) return@forEach
            Text(
                stringResource(groupLabel(group)),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(top = 16.dp, bottom = 4.dp),
            )
            items.forEach { choice ->
                val locked = choice.lock != null
                InfinitySettingsItem(
                    horizontalPadding = 0.dp,
                    title = choice.title,
                    subtitle = choice.lock?.let { stringResource(lockLabel(it)) } ?: graphSubtitle(choice),
                    role = Role.RadioButton,
                    selected = choice.id == pendingId,
                    enabled = !locked,
                    onClick = { pendingId = choice.id },
                    modifier = Modifier.testTag("graph_choice_${choice.id}"),
                    trailingContent = if (choice.id == current.id) {
                        {
                            Text(
                                stringResource(Res.string.ks_graph_current),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary,
                                maxLines = 1,
                                softWrap = false,
                            )
                        }
                    } else null,
                )
            }
        }
        AnimatedVisibility(
            visible = pending.group == GraphGroup.Collection && pending.id != current.id,
            enter = InfinityMotion.expandIn,
            exit = InfinityMotion.shrinkOut,
        ) {
            Text(
                stringResource(Res.string.ks_graph_rebind_adds_docs, pending.title).keepCjkTailTogether(),
                style = MaterialTheme.typography.bodySmall.forReading(),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 12.dp),
            )
        }
        Row(
            Modifier.fillMaxWidth().padding(top = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            InfinityButton(
                text = stringResource(Res.string.common_btn_cancel),
                onClick = onDismiss,
                variant = InfinityButtonVariant.Surface,
                size = InfinityButtonSize.Standard,
            )
            InfinityButton(
                text = stringResource(Res.string.ks_graph_rebind_confirm),
                onClick = { onConfirm(pending) },
                variant = InfinityButtonVariant.Primary,
                size = InfinityButtonSize.Standard,
                enabled = pending.id != current.id && pending.lock == null,
                icon = Icons.Rounded.Hub,
                modifier = Modifier.testTag("graph_rebind_confirm"),
            )
        }
    }
}

private fun groupLabel(group: GraphGroup) = when (group) {
    GraphGroup.Session -> Res.string.ks_graph_group_header_own
    GraphGroup.Collection -> Res.string.ks_graph_group_header_collection
    GraphGroup.Shared -> Res.string.ks_graph_group_header_shared
    GraphGroup.OtherSession -> Res.string.ks_graph_group_header_other
}

private fun lockLabel(lock: GraphLock) = when (lock) {
    GraphLock.AgentRestricted -> Res.string.ks_graph_lock_agent
    GraphLock.NeedsGlobalMemory -> Res.string.ks_graph_lock_global
    GraphLock.OutOfReach -> Res.string.ks_graph_lock_reach
}
