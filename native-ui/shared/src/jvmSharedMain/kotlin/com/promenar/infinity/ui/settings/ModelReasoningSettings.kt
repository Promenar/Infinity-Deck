package com.promenar.infinity.ui.settings

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.promenar.infinity.data.model.params.AutoReasoningSummary
import com.promenar.infinity.data.model.params.AutoReasoningSummaryKind
import com.promenar.infinity.data.model.params.LocalReasoningProfile
import com.promenar.infinity.data.model.params.ModelReasoningConfig
import com.promenar.infinity.data.model.params.ModelReasoningControlMode
import com.promenar.infinity.data.model.params.ModelReasoningWireMode
import com.promenar.infinity.data.model.params.ProviderReasoningMetadata
import com.promenar.infinity.data.model.params.ReasoningDialect
import com.promenar.infinity.data.model.params.ReasoningEffort
import com.promenar.infinity.data.model.params.describeAutoReasoning
import com.promenar.infinity.data.model.params.resolveModelParameterProfile
import com.promenar.infinity.data.remote.protocol.ProtocolType
import com.promenar.infinity.resources.Res
import com.promenar.infinity.resources.model_reasoning_can_disable
import com.promenar.infinity.resources.model_reasoning_default_on
import com.promenar.infinity.resources.model_reasoning_default_on_desc
import com.promenar.infinity.resources.model_reasoning_footer_auto_fixed_on
import com.promenar.infinity.resources.model_reasoning_footer_auto_levels
import com.promenar.infinity.resources.model_reasoning_footer_auto_levels_can_disable
import com.promenar.infinity.resources.model_reasoning_footer_auto_toggle_off
import com.promenar.infinity.resources.model_reasoning_footer_auto_toggle_on
import com.promenar.infinity.resources.model_reasoning_footer_auto_unknown
import com.promenar.infinity.resources.model_reasoning_footer_auto_unsupported
import com.promenar.infinity.resources.model_reasoning_levels_label
import com.promenar.infinity.resources.model_reasoning_mode_auto
import com.promenar.infinity.resources.model_reasoning_mode_levels
import com.promenar.infinity.resources.model_reasoning_mode_none
import com.promenar.infinity.resources.model_reasoning_mode_toggle
import com.promenar.infinity.resources.model_reasoning_state_auto
import com.promenar.infinity.resources.model_reasoning_state_custom
import com.promenar.infinity.resources.model_reasoning_title
import com.promenar.infinity.resources.model_reasoning_wire_auto
import com.promenar.infinity.resources.model_reasoning_wire_auto_resolved
import com.promenar.infinity.resources.model_reasoning_wire_chat_template
import com.promenar.infinity.resources.model_reasoning_wire_enable_thinking
import com.promenar.infinity.resources.model_reasoning_wire_label
import com.promenar.infinity.resources.model_reasoning_wire_local
import com.promenar.infinity.resources.model_reasoning_wire_ollama_think
import com.promenar.infinity.resources.model_reasoning_wire_reasoning_effort
import com.promenar.infinity.resources.model_reasoning_wire_thinking_type
import com.promenar.infinity.ui.chat.reasoningEffortLabel
import com.promenar.infinity.ui.common.InfinityChoice
import com.promenar.infinity.ui.common.InfinityDropdownMenu
import com.promenar.infinity.ui.common.InfinityGroupDivider
import com.promenar.infinity.ui.common.InfinityMenuItem
import com.promenar.infinity.ui.common.InfinityMultiChoiceSheet
import com.promenar.infinity.ui.common.InfinitySegment
import com.promenar.infinity.ui.common.InfinitySegmentedControl
import com.promenar.infinity.ui.common.InfinitySettingsSection
import com.promenar.infinity.ui.common.SettingsToggle
import com.promenar.infinity.ui.common.infinityMenuHost
import com.promenar.infinity.ui.common.infinityPointerHand
import com.promenar.infinity.ui.common.network.rememberAnimationsEnabled
import com.promenar.infinity.ui.theme.InfinityMotion
import com.promenar.infinity.ui.theme.InfinityShapeTokens
import com.promenar.infinity.ui.theme.InfinitySpacing
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

private val SelectableReasoningEfforts = listOf(
    ReasoningEffort.MINIMAL,
    ReasoningEffort.LOW,
    ReasoningEffort.MEDIUM,
    ReasoningEffort.HIGH,
    ReasoningEffort.XHIGH,
    ReasoningEffort.MAX,
)

private val DefaultCustomReasoningLevels = listOf(
    ReasoningEffort.LOW.wireName,
    ReasoningEffort.MEDIUM.wireName,
    ReasoningEffort.HIGH.wireName,
)

private val ToggleWireModes = listOf(
    ModelReasoningWireMode.AUTO,
    ModelReasoningWireMode.CHAT_TEMPLATE_ENABLE_THINKING,
    ModelReasoningWireMode.ENABLE_THINKING,
    ModelReasoningWireMode.THINKING_TYPE,
    ModelReasoningWireMode.OLLAMA_THINK,
    ModelReasoningWireMode.REASONING_EFFORT,
)

private val LevelsWireModes = listOf(
    ModelReasoningWireMode.AUTO,
    ModelReasoningWireMode.REASONING_EFFORT,
    ModelReasoningWireMode.THINKING_TYPE,
)

/** 模型编辑页“思考控制”分组：自动 / 不支持 / 开关 / 多档位四段切换，并按模式展开二级配置。 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ModelReasoningControlSetting(
    modelId: String,
    remoteModelId: String,
    selectedType: String,
    protocolType: ProtocolType,
    baseUrl: String?,
    providerReasoning: ProviderReasoningMetadata?,
    localReasoning: LocalReasoningProfile?,
    config: ModelReasoningConfig?,
    onConfigChange: (ModelReasoningConfig?) -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val animationsEnabled = rememberAnimationsEnabled()
    val effectiveConfig = config ?: ModelReasoningConfig()
    val mode = effectiveConfig.mode
    var showLevelsSheet by remember(modelId) { mutableStateOf(false) }

    val autoSummary = remember(
        protocolType,
        remoteModelId,
        baseUrl,
        selectedType,
        providerReasoning,
        localReasoning,
    ) {
        describeAutoReasoning(
            protocolType = protocolType,
            remoteModelId = remoteModelId,
            baseUrl = baseUrl,
            isMarkedReasoningModel = selectedType.equals("reasoning", ignoreCase = true),
            providerReasoning = providerReasoning,
            localReasoning = localReasoning,
        )
    }

    val footerText = if (mode == ModelReasoningControlMode.AUTO) autoReasoningFooter(autoSummary) else null

    val activeLevels = effectiveConfig.normalizedLevels().ifEmpty {
        listOf(ReasoningEffort.LOW, ReasoningEffort.MEDIUM, ReasoningEffort.HIGH)
    }
    val showWireSelector = protocolType != ProtocolType.Local &&
        protocolType != ProtocolType.Google_Gemini &&
        protocolType != ProtocolType.Google_VertexAI &&
        protocolType != ProtocolType.Anthropic_Messages
    val resolvedAutoWireDialect = remember(protocolType, remoteModelId, baseUrl, mode) {
        if (mode == ModelReasoningControlMode.TOGGLE || mode == ModelReasoningControlMode.LEVELS) {
            resolveModelParameterProfile(
                protocolType = protocolType,
                remoteModelId = remoteModelId,
                baseUrl = baseUrl,
                modelReasoningConfig = effectiveConfig.copy(wireMode = ModelReasoningWireMode.AUTO),
                providerReasoning = providerReasoning,
                localReasoning = localReasoning,
            ).reasoning?.dialect
        } else {
            autoSummary.resolvedDialect
        }
    }

    InfinitySettingsSection(
        title = stringResource(Res.string.model_reasoning_title),
        trailingHeader = stringResource(
            if (mode == ModelReasoningControlMode.AUTO) Res.string.model_reasoning_state_auto
            else Res.string.model_reasoning_state_custom,
        ),
        footer = footerText,
        typographicFooter = true,
        modifier = modifier,
    ) {
        InfinitySegmentedControl(
            segments = ModelReasoningControlMode.entries.map { option ->
                InfinitySegment(
                    value = option,
                    label = stringResource(option.labelResource()),
                    tag = "model_reasoning_mode:${option.name}",
                )
            },
            selected = mode,
            onSelect = { nextMode ->
                val updated = when (nextMode) {
                    ModelReasoningControlMode.AUTO -> null
                    ModelReasoningControlMode.NONE -> ModelReasoningConfig(mode = ModelReasoningControlMode.NONE)
                    ModelReasoningControlMode.TOGGLE -> effectiveConfig.copy(
                        mode = ModelReasoningControlMode.TOGGLE,
                        wireMode = effectiveConfig.wireMode.takeIf { it in ToggleWireModes }
                            ?: ModelReasoningWireMode.AUTO,
                    )
                    ModelReasoningControlMode.LEVELS -> effectiveConfig.copy(
                        mode = ModelReasoningControlMode.LEVELS,
                        levels = effectiveConfig.levels.ifEmpty { DefaultCustomReasoningLevels },
                        wireMode = effectiveConfig.wireMode.takeIf { it in LevelsWireModes }
                            ?: ModelReasoningWireMode.AUTO,
                    )
                }
                onConfigChange(updated)
            },
            fillWidth = true,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = InfinitySpacing.Medium, vertical = 8.dp)
                .testTag("model_reasoning_control_mode"),
        )

        AnimatedVisibility(
            visible = mode == ModelReasoningControlMode.TOGGLE,
            enter = if (animationsEnabled) InfinityMotion.expandIn else EnterTransition.None,
            exit = if (animationsEnabled) InfinityMotion.shrinkOut else ExitTransition.None,
        ) {
            Column(Modifier.fillMaxWidth()) {
                InfinityGroupDivider()
                SettingsToggle(
                    title = stringResource(Res.string.model_reasoning_default_on),
                    description = stringResource(Res.string.model_reasoning_default_on_desc),
                    checked = effectiveConfig.defaultEnabled,
                    onCheckedChange = { checked ->
                        onConfigChange(effectiveConfig.copy(defaultEnabled = checked))
                    },
                    modifier = Modifier.testTag("model_reasoning_default_on"),
                )
                if (showWireSelector) {
                    InfinityGroupDivider()
                    ReasoningWireRow(
                        wireMode = effectiveConfig.wireMode,
                        availableWireModes = ToggleWireModes,
                        autoDialect = resolvedAutoWireDialect,
                        onSelect = { selected ->
                            onConfigChange(effectiveConfig.copy(wireMode = selected))
                        },
                    )
                }
            }
        }

        AnimatedVisibility(
            visible = mode == ModelReasoningControlMode.LEVELS,
            enter = if (animationsEnabled) InfinityMotion.expandIn else EnterTransition.None,
            exit = if (animationsEnabled) InfinityMotion.shrinkOut else ExitTransition.None,
        ) {
            Column(Modifier.fillMaxWidth()) {
                InfinityGroupDivider()
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 52.dp)
                        .clickable(role = Role.Button) { showLevelsSheet = true }
                        .infinityPointerHand()
                        .padding(horizontal = 14.dp, vertical = 12.dp)
                        .testTag("model_reasoning_levels_row"),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = stringResource(Res.string.model_reasoning_levels_label),
                            style = MaterialTheme.typography.bodyLarge,
                            color = scheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            activeLevels.forEach { effort ->
                                Surface(
                                    shape = InfinityShapeTokens.Small,
                                    color = scheme.surfaceContainerHighest.copy(alpha = 0.65f),
                                ) {
                                    Text(
                                        text = reasoningEffortLabel(effort),
                                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.5.sp),
                                        color = scheme.onSurface,
                                        maxLines = 1,
                                        softWrap = false,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                    )
                                }
                            }
                        }
                    }
                    Spacer(Modifier.width(6.dp))
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                        contentDescription = null,
                        tint = scheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp),
                    )
                }
                InfinityGroupDivider()
                SettingsToggle(
                    title = stringResource(Res.string.model_reasoning_can_disable),
                    checked = effectiveConfig.canDisable,
                    onCheckedChange = { checked ->
                        onConfigChange(effectiveConfig.copy(canDisable = checked))
                    },
                    modifier = Modifier.testTag("model_reasoning_can_disable"),
                )
                if (showWireSelector) {
                    InfinityGroupDivider()
                    ReasoningWireRow(
                        wireMode = effectiveConfig.wireMode,
                        availableWireModes = LevelsWireModes,
                        autoDialect = resolvedAutoWireDialect,
                        onSelect = { selected ->
                            onConfigChange(effectiveConfig.copy(wireMode = selected))
                        },
                    )
                }
            }
        }
    }

    val levelChoices = SelectableReasoningEfforts.map { effort ->
        InfinityChoice(
            value = effort.wireName,
            label = reasoningEffortLabel(effort),
            tag = "model_reasoning_level:${effort.wireName}",
        )
    }
    val selectedLevelKeys = activeLevels.mapTo(linkedSetOf()) { it.wireName }
    InfinityMultiChoiceSheet(
        show = showLevelsSheet,
        title = stringResource(Res.string.model_reasoning_levels_label),
        choices = levelChoices,
        selected = selectedLevelKeys,
        onToggle = { key ->
            val next = if (key in selectedLevelKeys) {
                if (selectedLevelKeys.size > 1) selectedLevelKeys - key else selectedLevelKeys
            } else {
                selectedLevelKeys + key
            }
            val ordered = SelectableReasoningEfforts
                .map { it.wireName }
                .filter { it in next }
            onConfigChange(effectiveConfig.copy(levels = ordered))
        },
        onDismiss = { showLevelsSheet = false },
    )
}

@Composable
private fun ReasoningWireRow(
    wireMode: ModelReasoningWireMode,
    availableWireModes: List<ModelReasoningWireMode>,
    autoDialect: ReasoningDialect?,
    onSelect: (ModelReasoningWireMode) -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    var menuOpen by remember(availableWireModes) { mutableStateOf(false) }
    val effectiveSelected = wireMode.takeIf { it in availableWireModes } ?: ModelReasoningWireMode.AUTO
    val valueText = wireModeLabel(effectiveSelected, autoDialect)
    // 3–6 项闭合思考协议字段采用行尾贴合下拉选单，点选即生效关闭。
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .infinityMenuHost(active = menuOpen)
            .clickable(role = Role.Button) { menuOpen = true }
            .infinityPointerHand()
            .padding(horizontal = InfinitySpacing.RowHorizontal, vertical = 12.dp)
            .semantics { stateDescription = valueText }
            .testTag("model_reasoning_wire_row"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            text = stringResource(Res.string.model_reasoning_wire_label),
            style = MaterialTheme.typography.bodyLarge,
            color = scheme.onSurface,
            maxLines = 1,
            softWrap = false,
        )
        Box(
            modifier = Modifier.weight(1f),
            contentAlignment = Alignment.CenterEnd,
        ) {
            Box {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = valueText,
                        style = MaterialTheme.typography.bodyMedium,
                        color = scheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    Icon(
                        imageVector = Icons.Rounded.ExpandMore,
                        contentDescription = null,
                        tint = scheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp),
                    )
                }
                InfinityDropdownMenu(
                    expanded = menuOpen,
                    onDismissRequest = { menuOpen = false },
                    alignToAnchorEnd = true,
                ) {
                    availableWireModes.forEach { wire ->
                        val itemLabel = wireModeLabel(wire, autoDialect)
                        InfinityMenuItem(
                            leadingIcon = {
                                Icon(
                                    imageVector = if (wire == ModelReasoningWireMode.AUTO) Icons.Rounded.AutoAwesome else Icons.Rounded.Code,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                )
                            },
                            text = {
                                Text(
                                    text = itemLabel,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            },
                            selected = wire == effectiveSelected,
                            onClick = {
                                onSelect(wire)
                                menuOpen = false
                            },
                            modifier = Modifier.testTag("model_reasoning_wire:${wire.name}"),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun wireModeLabel(
    wireMode: ModelReasoningWireMode,
    autoDialect: ReasoningDialect?,
): String = if (wireMode == ModelReasoningWireMode.AUTO) {
    val autoName = autoDialect?.let { dialectShortLabel(it) }
    if (autoName != null) stringResource(Res.string.model_reasoning_wire_auto_resolved, autoName)
    else stringResource(Res.string.model_reasoning_wire_auto)
} else {
    stringResource(wireMode.labelResource())
}

@Composable
private fun autoReasoningFooter(summary: AutoReasoningSummary): String = when (summary.kind) {
    AutoReasoningSummaryKind.TOGGLE_ON -> stringResource(Res.string.model_reasoning_footer_auto_toggle_on)
    AutoReasoningSummaryKind.TOGGLE_OFF -> stringResource(Res.string.model_reasoning_footer_auto_toggle_off)
    AutoReasoningSummaryKind.LEVELS -> {
        val defaultLabel = summary.defaultEffort?.let { reasoningEffortLabel(it) }
            ?: reasoningEffortLabel(ReasoningEffort.MEDIUM)
        if (summary.canDisable) {
            stringResource(Res.string.model_reasoning_footer_auto_levels_can_disable, summary.levelCount, defaultLabel)
        } else {
            stringResource(Res.string.model_reasoning_footer_auto_levels, summary.levelCount, defaultLabel)
        }
    }
    AutoReasoningSummaryKind.FIXED_ON -> stringResource(Res.string.model_reasoning_footer_auto_fixed_on)
    AutoReasoningSummaryKind.UNKNOWN_REASONING_MODEL -> stringResource(Res.string.model_reasoning_footer_auto_unknown)
    AutoReasoningSummaryKind.UNSUPPORTED -> stringResource(Res.string.model_reasoning_footer_auto_unsupported)
}

@Composable
private fun dialectShortLabel(dialect: ReasoningDialect): String = when (dialect) {
    ReasoningDialect.CHAT_TEMPLATE_ENABLE_THINKING -> "chat_template_kwargs"
    ReasoningDialect.ENABLE_THINKING -> "enable_thinking"
    ReasoningDialect.THINKING_TYPE -> "thinking.type"
    ReasoningDialect.OLLAMA_THINK -> "think"
    ReasoningDialect.EFFORT -> "reasoning_effort"
    ReasoningDialect.LOCAL_TEMPLATE -> stringResource(Res.string.model_reasoning_wire_local)
    ReasoningDialect.CLAUDE, ReasoningDialect.CLAUDE_BUDGET -> "thinking"
    ReasoningDialect.GEMINI_LEVEL -> "thinkingLevel"
    ReasoningDialect.GEMINI_BUDGET -> "thinkingBudget"
}

private fun ModelReasoningControlMode.labelResource(): StringResource = when (this) {
    ModelReasoningControlMode.AUTO -> Res.string.model_reasoning_mode_auto
    ModelReasoningControlMode.NONE -> Res.string.model_reasoning_mode_none
    ModelReasoningControlMode.TOGGLE -> Res.string.model_reasoning_mode_toggle
    ModelReasoningControlMode.LEVELS -> Res.string.model_reasoning_mode_levels
}

private fun ModelReasoningWireMode.labelResource(): StringResource = when (this) {
    ModelReasoningWireMode.AUTO -> Res.string.model_reasoning_wire_auto
    ModelReasoningWireMode.CHAT_TEMPLATE_ENABLE_THINKING -> Res.string.model_reasoning_wire_chat_template
    ModelReasoningWireMode.ENABLE_THINKING -> Res.string.model_reasoning_wire_enable_thinking
    ModelReasoningWireMode.THINKING_TYPE -> Res.string.model_reasoning_wire_thinking_type
    ModelReasoningWireMode.OLLAMA_THINK -> Res.string.model_reasoning_wire_ollama_think
    ModelReasoningWireMode.REASONING_EFFORT -> Res.string.model_reasoning_wire_reasoning_effort
    ModelReasoningWireMode.LOCAL_TEMPLATE -> Res.string.model_reasoning_wire_local
}
