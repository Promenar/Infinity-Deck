package com.promenar.infinity.ui.hub

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeveloperBoard
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.promenar.infinity.data.agent.AgentSubagentModelPolicy
import com.promenar.infinity.data.model.catalog.ModelCapability
import com.promenar.infinity.data.model.catalog.SupportState
import com.promenar.infinity.data.remote.protocol.ProtocolType
import com.promenar.infinity.resources.Res
import com.promenar.infinity.resources.common_model_picker_empty
import com.promenar.infinity.resources.common_model_picker_search
import com.promenar.infinity.resources.provider_models_default_provider
import com.promenar.infinity.resources.subagent_model_add
import com.promenar.infinity.resources.subagent_model_add_cd
import com.promenar.infinity.resources.subagent_model_add_title
import com.promenar.infinity.resources.subagent_model_allow_per_task
import com.promenar.infinity.resources.subagent_model_allow_per_task_desc
import com.promenar.infinity.resources.subagent_model_follow
import com.promenar.infinity.resources.subagent_model_missing
import com.promenar.infinity.resources.subagent_model_picker_title
import com.promenar.infinity.resources.subagent_model_remove_cd
import com.promenar.infinity.resources.subagent_model_section
import com.promenar.infinity.resources.subagent_model_section_footer
import com.promenar.infinity.resources.subagent_model_selectable_empty
import com.promenar.infinity.ui.common.InfinityButton
import com.promenar.infinity.ui.common.InfinityButtonSize
import com.promenar.infinity.ui.common.InfinityButtonVariant
import com.promenar.infinity.ui.common.InfinityIconButton
import com.promenar.infinity.ui.common.InfinityIconButtonSize
import com.promenar.infinity.ui.common.InfinityModalSheet
import com.promenar.infinity.ui.common.InfinityScrollingLine
import com.promenar.infinity.ui.common.InfinitySearchBar
import com.promenar.infinity.ui.common.InfinitySettingsSection
import com.promenar.infinity.ui.common.InfinitySheetHeight
import com.promenar.infinity.ui.common.InfinityValueRow
import com.promenar.infinity.ui.common.ModelPicker
import com.promenar.infinity.ui.common.ModelSelectionFollowDefaultRow
import com.promenar.infinity.ui.common.ModelSelectionListItem
import com.promenar.infinity.ui.common.ModelSelectionUiModel
import com.promenar.infinity.ui.common.SettingsToggle
import com.promenar.infinity.ui.common.label
import com.promenar.infinity.ui.common.matchesModelPickerFilter
import com.promenar.infinity.ui.common.network.NetworkLightsRow
import com.promenar.infinity.ui.common.network.lightFor
import com.promenar.infinity.ui.common.network.rememberPlatformNetworkLightsUiState
import com.promenar.infinity.ui.common.network.rememberPlatformTailscaleRetry
import com.promenar.infinity.ui.common.providerDisplayName
import com.promenar.infinity.ui.theme.InfinitySpacing
import kotlinx.coroutines.delay
import org.jetbrains.compose.resources.stringResource

/** 子代理要调用工具；只有模型目录明确标为不支持工具调用的模型被排除，未知按支持处理。 */
internal fun List<ModelSelectionUiModel>.subagentCapable(): List<ModelSelectionUiModel> =
    filter { it.capabilityStates[ModelCapability.TOOL_CALLING] != SupportState.UNSUPPORTED }

private enum class SubagentModelPick { Default, Selectable }

/**
 * 智能体设置“子代理”一节：默认模型（跟随会话或指定一个）与“允许智能体按任务换模型”。
 * [available] 是已启用且可调用工具的模型，选择器只列这些；[displayName] 给已保存 ID 取显示名。
 * 已保存但不在 [available] 中的模型（被停用或不支持工具调用）标为不可用，运行时也不会悄悄换成别的模型。
 */
@Composable
internal fun AgentSubagentModelSection(
    policy: AgentSubagentModelPolicy,
    available: List<ModelSelectionUiModel>,
    displayName: (String) -> String,
    onPolicyChange: ((AgentSubagentModelPolicy) -> AgentSubagentModelPolicy) -> Unit,
) {
    var picking by remember { mutableStateOf<SubagentModelPick?>(null) }
    val availableIds = remember(available) { available.mapTo(mutableSetOf()) { it.selectionId } }
    InfinitySettingsSection(
        title = stringResource(Res.string.subagent_model_section),
        footer = stringResource(Res.string.subagent_model_section_footer),
    ) {
        val fixed = policy.defaultModelId
        val defaultModelLabel = fixed?.let { modelLabel(it, it in availableIds, displayName) }
            ?: stringResource(Res.string.subagent_model_follow)
        // 收口为单行取值行，点击直接打开模型选择器并在顶部提供“跟随会话模型”选项。
        InfinityValueRow(
            title = stringResource(Res.string.subagent_model_picker_title),
            value = defaultModelLabel,
            onClick = { picking = SubagentModelPick.Default },
            modifier = Modifier.testTag("agent_subagent_model_default"),
        )
        SettingsToggle(
            title = stringResource(Res.string.subagent_model_allow_per_task),
            description = stringResource(Res.string.subagent_model_allow_per_task_desc),
            icon = Icons.Rounded.SwapHoriz,
            checked = policy.allowPerTaskModel,
            onCheckedChange = { allow -> onPolicyChange { it.copy(allowPerTaskModel = allow) } },
            modifier = Modifier.testTag("agent_subagent_model_allow"),
        )
        AnimatedVisibility(visible = policy.allowPerTaskModel) {
            SelectableModels(
                ids = policy.selectableModelIds,
                availableIds = availableIds,
                displayName = displayName,
                onRemove = { id -> onPolicyChange { it.copy(selectableModelIds = it.selectableModelIds - id) } },
                onAdd = { picking = SubagentModelPick.Selectable },
            )
        }
    }
    when (picking) {
        SubagentModelPick.Default -> SubagentDefaultModelPickerSheet(
            currentModelId = policy.defaultModelId,
            models = available,
            onDismiss = { picking = null },
            onSelect = { id ->
                picking = null
                onPolicyChange { it.copy(defaultModelId = id) }
            },
        )
        SubagentModelPick.Selectable -> ModelPicker(
            show = true,
            title = stringResource(Res.string.subagent_model_add_title),
            filterTag = "chat",
            currentModelId = "",
            models = available.filter { it.selectionId !in policy.selectableModelIds },
            onDismiss = { picking = null },
            onSelect = { id, _ ->
                picking = null
                onPolicyChange { it.copy(selectableModelIds = (it.selectableModelIds + id).distinct()) }
            },
        )
        null -> Unit
    }
}

/** 子代理默认模型选择器：顶部固定提供“跟随会话模型”，下方复用全站统一模型列表行。 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SubagentDefaultModelPickerSheet(
    currentModelId: String?,
    models: List<ModelSelectionUiModel>,
    onDismiss: () -> Unit,
    onSelect: (String?) -> Unit,
) {
    val lights = rememberPlatformNetworkLightsUiState()
    val retryTailscale = rememberPlatformTailscaleRetry()
    var searchQuery by remember { mutableStateOf("") }
    var debouncedQuery by remember { mutableStateOf("") }
    LaunchedEffect(searchQuery) {
        delay(150)
        debouncedQuery = searchQuery
    }
    val defaultProviderLabel = stringResource(Res.string.provider_models_default_provider)
    val protocolLabels = ProtocolType.entries.associateWith { it.label() }
    val filteredModels = remember(debouncedQuery, models, protocolLabels, defaultProviderLabel) {
        val baseList = models.filter { it.matchesModelPickerFilter("chat") }
        if (debouncedQuery.isBlank()) baseList
        else baseList.filter {
            it.displayName.contains(debouncedQuery, ignoreCase = true) ||
                it.remoteModelId.contains(debouncedQuery, ignoreCase = true) ||
                providerDisplayName(
                    name = it.providerName,
                    protocol = null,
                    protocolLabel = { p -> protocolLabels.getValue(p) },
                    defaultLabel = defaultProviderLabel,
                ).contains(debouncedQuery, ignoreCase = true)
        }
    }
    val showFollowRow = debouncedQuery.isBlank()
    val totalGroupSize = filteredModels.size + if (showFollowRow) 1 else 0

    InfinityModalSheet(onDismissRequest = onDismiss, height = InfinitySheetHeight.Large) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .testTag("model_picker_sheet")
                .padding(horizontal = 24.dp)
                .padding(bottom = 32.dp),
        ) {
            Text(
                text = stringResource(Res.string.subagent_model_picker_title),
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Spacer(modifier = Modifier.height(16.dp))
            InfinitySearchBar(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = stringResource(Res.string.common_model_picker_search),
            )
            NetworkLightsRow(
                state = lights,
                onOpenTailscaleSettings = null,
                onRetryTailscale = retryTailscale,
                modifier = Modifier.padding(top = 4.dp),
            )
            if (filteredModels.isEmpty() && !showFollowRow) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(200.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            imageVector = Icons.Rounded.DeveloperBoard,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.outline,
                            modifier = Modifier.size(48.dp),
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = stringResource(Res.string.common_model_picker_empty),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            } else {
                LazyColumn(modifier = Modifier.fillMaxWidth()) {
                    if (showFollowRow) {
                        item(key = "follow_session") {
                            ModelSelectionFollowDefaultRow(
                                title = stringResource(Res.string.subagent_model_follow),
                                selected = currentModelId == null,
                                onClick = { onSelect(null) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("agent_subagent_model_follow"),
                                groupIndex = 0,
                                groupSize = totalGroupSize,
                            )
                        }
                    }
                    itemsIndexed(filteredModels, key = { _, model -> model.selectionId }) { index, model ->
                        val isSelected = model.selectionId == currentModelId
                        ModelSelectionListItem(
                            model = model,
                            selected = isSelected,
                            onClick = { onSelect(model.selectionId) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("model_picker_item:${model.selectionId}"),
                            networkLight = lights.lightFor(model),
                            groupIndex = index + if (showFollowRow) 1 else 0,
                            groupSize = totalGroupSize,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun modelLabel(id: String, available: Boolean, displayName: (String) -> String): String =
    if (available) displayName(id) else stringResource(Res.string.subagent_model_missing, displayName(id))

/** 已勾选的可选模型：每个一行，行尾移除；末尾“添加”打开只含可调用工具模型的选择器。 */
@Composable
private fun SelectableModels(
    ids: List<String>,
    availableIds: Set<String>,
    displayName: (String) -> String,
    onRemove: (String) -> Unit,
    onAdd: () -> Unit,
) {
    // 与开关标题左缘对齐：行内边距 + 图标位宽度。
    Column(
        Modifier.fillMaxWidth()
            .padding(
                start = InfinitySpacing.RowHorizontal + InfinitySpacing.RowIconSize + InfinitySpacing.RowIconGap,
                end = InfinitySpacing.RowHorizontal,
                bottom = 8.dp,
            )
            .testTag("agent_subagent_model_selectable"),
    ) {
        if (ids.isEmpty()) {
            Text(
                stringResource(Res.string.subagent_model_selectable_empty),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        // 可选模型数量不限：每个模型占一行，行尾移除；末尾一行添加。
        ids.forEach { id ->
            val available = id in availableIds
            val removeLabel = stringResource(Res.string.subagent_model_remove_cd, displayName(id))
            Row(
                Modifier.fillMaxWidth().heightIn(min = InfinitySpacing.MinimumTouchTarget).testTag("agent_subagent_model_chip_$id"),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                InfinityScrollingLine(Modifier.weight(1f)) {
                    Text(
                        modelLabel(id, available, displayName),
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (available) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.error,
                        maxLines = 1,
                        softWrap = false,
                    )
                }
                InfinityIconButton(
                    icon = Icons.Rounded.Close,
                    contentDescription = removeLabel,
                    onClick = { onRemove(id) },
                    size = InfinityIconButtonSize.Compact,
                    modifier = Modifier.testTag("agent_subagent_model_remove_$id"),
                )
            }
        }
        val addLabel = stringResource(Res.string.subagent_model_add_cd)
        InfinityButton(
            text = stringResource(Res.string.subagent_model_add),
            onClick = onAdd,
            variant = InfinityButtonVariant.AccentSurface,
            size = InfinityButtonSize.Compact,
            icon = Icons.Rounded.Add,
            modifier = Modifier
                .padding(top = 4.dp)
                .semantics { contentDescription = addLabel }
                .testTag("agent_subagent_model_add"),
        )
    }
}
