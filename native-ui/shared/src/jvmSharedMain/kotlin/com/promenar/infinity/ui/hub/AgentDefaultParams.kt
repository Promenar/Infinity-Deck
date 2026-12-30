package com.promenar.infinity.ui.hub

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.unit.dp
import com.promenar.infinity.data.model.params.ParameterScheme
import com.promenar.infinity.data.model.params.ReasoningEffort
import com.promenar.infinity.data.model.params.SamplingValues
import com.promenar.infinity.resources.Res
import com.promenar.infinity.resources.agent_edit_default_params
import com.promenar.infinity.resources.agent_edit_params_count
import com.promenar.infinity.resources.agent_edit_reasoning_effort
import com.promenar.infinity.resources.agent_edit_scheme_shared_footer
import com.promenar.infinity.resources.params_list_separator
import com.promenar.infinity.resources.params_scheme_model_default
import com.promenar.infinity.resources.params_section_reasoning
import com.promenar.infinity.resources.params_section_sampling
import com.promenar.infinity.ui.chat.ChatReasoningControl
import com.promenar.infinity.ui.chat.ReasoningMenuContent
import com.promenar.infinity.ui.chat.reasoningEffortLabel
import com.promenar.infinity.ui.common.InfinityDropdownMenu
import com.promenar.infinity.ui.common.InfinityScrollingLine
import com.promenar.infinity.ui.common.InfinitySettingsItem
import com.promenar.infinity.ui.common.InfinitySettingsSection
import com.promenar.infinity.ui.common.UnavailableReasons
import com.promenar.infinity.ui.common.infinityMenuHost
import com.promenar.infinity.ui.common.params.ParameterSchemeSection
import com.promenar.infinity.ui.common.params.SamplingEditorActions
import com.promenar.infinity.ui.common.params.SamplingEditorState
import com.promenar.infinity.ui.common.params.SamplingParamLayout
import com.promenar.infinity.ui.common.params.SamplingParamRows
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/** 助手默认参数的编辑器数据：助手是最上一层，未设置的项按模型默认。 */
internal fun agentSamplingEditorState(
    sampling: SamplingValues,
    baseSchemeId: String?,
    layout: SamplingParamLayout,
    schemes: List<ParameterScheme>,
) = SamplingEditorState(
    own = sampling,
    baseSchemeId = baseSchemeId,
    layout = layout,
    schemes = schemes,
)

/** 助手编辑页“默认参数”行的摘要：全部未设置为“模型默认”，否则列出推理档位与已设置的参数数。 */
@Composable
internal fun agentDefaultParamsSummary(editor: SamplingEditorState, reasoning: ChatReasoningControl?): String {
    val effort = reasoning?.effective
    val count = editor.visible.count { editor.own.valueOf(it) != null }
    if (effort == null && count == 0) return stringResource(Res.string.params_scheme_model_default)
    val separator = stringResource(Res.string.params_list_separator)
    return listOfNotNull(
        effort?.let { "${stringResource(Res.string.agent_edit_reasoning_effort)} ${reasoningEffortLabel(it)}" },
        count.takeIf { it > 0 }?.let { pluralStringResource(Res.plurals.agent_edit_params_count, it, it) },
    ).joinToString(separator)
}

/** 智能体默认参数页：推理强度、本模型的参数方案与逐项采样参数。 */
@Composable
internal fun AgentDefaultParamsContent(
    reasoning: ChatReasoningControl?,
    onReasoningChange: (ReasoningEffort?) -> Unit,
    editor: SamplingEditorState,
    actions: SamplingEditorActions,
    modelName: String?,
    modifier: Modifier = Modifier,
) {
    val scrollState = rememberScrollState()
    Column(modifier.fillMaxWidth().verticalScroll(scrollState)) {
        Text(
            stringResource(Res.string.agent_edit_default_params),
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.padding(bottom = 12.dp),
        )
        if (reasoning != null) {
            var menuOpen by remember { mutableStateOf(false) }
            val valueLabel = reasoning.effective?.let { reasoningEffortLabel(it) }
                ?: stringResource(Res.string.params_scheme_model_default)
            InfinitySettingsSection(title = stringResource(Res.string.params_section_reasoning), ordinal = 1) {
                InfinitySettingsItem(
                    title = stringResource(Res.string.agent_edit_reasoning_effort),
                    onClick = { menuOpen = true },
                    modifier = Modifier
                        .infinityMenuHost(active = menuOpen)
                        .semantics { stateDescription = valueLabel }
                        .testTag("agent_params_reasoning"),
                    trailingContent = {
                        Box {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(2.dp),
                            ) {
                                InfinityScrollingLine(Modifier.widthIn(max = 160.dp)) {
                                    Text(
                                        text = valueLabel,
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
                                expanded = menuOpen,
                                onDismissRequest = { menuOpen = false },
                                minWidth = 208.dp,
                                alignToAnchorEnd = true,
                            ) {
                                ReasoningMenuContent(reasoning) { effort ->
                                    menuOpen = false
                                    onReasoningChange(effort)
                                }
                            }
                        }
                    },
                )
            }
        } else {
            // 模型不提供推理强度调节时保留该分组，灰显并说明原因。
            val defaultLabel = stringResource(Res.string.params_scheme_model_default)
            InfinitySettingsSection(title = stringResource(Res.string.params_section_reasoning), ordinal = 1) {
                InfinitySettingsItem(
                    title = stringResource(Res.string.agent_edit_reasoning_effort),
                    subtitle = UnavailableReasons.reasoningEffortResource(modelSelected = modelName != null, reasoningAdjustable = false)
                        ?.let { stringResource(it) },
                    onClick = {},
                    enabled = false,
                    modifier = Modifier
                        .semantics { stateDescription = defaultLabel }
                        .testTag("agent_params_reasoning"),
                    trailingContent = {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            InfinityScrollingLine(Modifier.widthIn(max = 160.dp)) {
                                Text(
                                    text = defaultLabel,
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
                    },
                )
            }
        }
        ParameterSchemeSection(
            editor,
            actions,
            modelName,
            scrollState = scrollState,
            ordinal = 2,
            footer = stringResource(Res.string.agent_edit_scheme_shared_footer),
        )
        InfinitySettingsSection(title = stringResource(Res.string.params_section_sampling), ordinal = 3) {
            SamplingParamRows(editor, actions, ownLabel = null)
        }
    }
}
