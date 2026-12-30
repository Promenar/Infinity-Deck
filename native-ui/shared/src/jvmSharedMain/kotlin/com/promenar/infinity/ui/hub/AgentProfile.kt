package com.promenar.infinity.ui.hub

import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Hub
import androidx.compose.material.icons.rounded.OpenInFull
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.SmartToy
import androidx.compose.material.icons.rounded.TravelExplore
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.promenar.infinity.data.model.catalog.ModelCapability
import com.promenar.infinity.data.model.catalog.SupportState
import com.promenar.infinity.domain.avatar.AgentAvatarCodec
import com.promenar.infinity.domain.avatar.AgentAvatarPalette
import com.promenar.infinity.domain.model.AgentField
import com.promenar.infinity.domain.usecase.AgentCreationType
import com.promenar.infinity.platform.LocalPlatformCapabilities
import com.promenar.infinity.resources.Res
import com.promenar.infinity.resources.agent_config_field_default_model
import com.promenar.infinity.resources.agent_edit_default_params
import com.promenar.infinity.resources.agent_edit_delete_btn
import com.promenar.infinity.resources.agent_edit_label_name
import com.promenar.infinity.resources.agent_edit_prompt_label
import com.promenar.infinity.resources.agent_edit_section_new_session
import com.promenar.infinity.resources.agent_edit_title
import com.promenar.infinity.resources.agent_prompt_history_row_count
import com.promenar.infinity.resources.agent_prompt_history_row_empty
import com.promenar.infinity.resources.common_btn_cancel
import com.promenar.infinity.resources.hub_dialog_placeholder_select_model
import com.promenar.infinity.resources.params_scheme_model_default
import com.promenar.infinity.resources.provider_models_capability_vision
import com.promenar.infinity.resources.provider_models_type_chat
import com.promenar.infinity.resources.provider_models_type_reasoning
import com.promenar.infinity.resources.settings_section_tools
import com.promenar.infinity.resources.shared_btn_save
import com.promenar.infinity.resources.spectrum_agent_abilities
import com.promenar.infinity.resources.spectrum_agent_agent
import com.promenar.infinity.resources.spectrum_agent_agent_desc
import com.promenar.infinity.resources.spectrum_agent_all
import com.promenar.infinity.resources.spectrum_agent_bio
import com.promenar.infinity.resources.spectrum_agent_bio_hint
import com.promenar.infinity.resources.spectrum_agent_chat
import com.promenar.infinity.resources.spectrum_agent_chat_desc
import com.promenar.infinity.resources.spectrum_agent_collections
import com.promenar.infinity.resources.spectrum_agent_context
import com.promenar.infinity.resources.spectrum_agent_create
import com.promenar.infinity.resources.spectrum_agent_create_action
import com.promenar.infinity.resources.spectrum_agent_expand
import com.promenar.infinity.resources.spectrum_agent_history
import com.promenar.infinity.resources.spectrum_agent_identity
import com.promenar.infinity.resources.spectrum_agent_memory
import com.promenar.infinity.resources.spectrum_agent_name_hint
import com.promenar.infinity.resources.spectrum_agent_prompt_empty
import com.promenar.infinity.resources.spectrum_agent_prompt_hint
import com.promenar.infinity.resources.spectrum_agent_role
import com.promenar.infinity.resources.spectrum_agent_sessions
import com.promenar.infinity.resources.spectrum_agent_task
import com.promenar.infinity.resources.spectrum_agent_template
import com.promenar.infinity.resources.spectrum_agent_tools_off
import com.promenar.infinity.resources.spectrum_agent_tools_on
import com.promenar.infinity.resources.subagent_model_fixed
import com.promenar.infinity.resources.subagent_model_follow
import com.promenar.infinity.resources.subagent_model_section
import com.promenar.infinity.ui.common.AgentAvatar
import com.promenar.infinity.ui.common.InfinityBackButton
import com.promenar.infinity.ui.common.InfinityButton
import com.promenar.infinity.ui.common.InfinityButtonSize
import com.promenar.infinity.ui.common.InfinityButtonVariant
import com.promenar.infinity.ui.common.InfinityIconButton
import com.promenar.infinity.ui.common.InfinityMetaLine
import com.promenar.infinity.ui.common.InfinityScrollingLine
import com.promenar.infinity.ui.common.InfinitySegment
import com.promenar.infinity.ui.common.InfinitySegmentedControl
import com.promenar.infinity.ui.common.InfinitySettingsItem
import com.promenar.infinity.ui.common.InfinitySettingsSection
import com.promenar.infinity.ui.common.InfinityTextField
import com.promenar.infinity.ui.common.ModelBrandIcon
import com.promenar.infinity.ui.common.ModelSelectionUiModel
import com.promenar.infinity.ui.common.formatModelSelectionContextShort
import com.promenar.infinity.ui.common.infinityPointerHand
import com.promenar.infinity.ui.testing.UiTags
import com.promenar.infinity.ui.theme.InfinityMotion
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/** 模板只在创建时存在。已保存的智能体从各项独立设置生成摘要。 */
internal data class AgentProfileState(
    val name: String,
    val model: ModelSelectionUiModel?,
    val template: AgentCreationType? = null,
    val description: String = "",
    val prompt: String = "",
    val historyCount: Int = 0,
    val seed: String = "",
    val icon: String = AgentAvatarCodec.NEW_AGENT_DEFAULT,
    val color: String = AgentAvatarPalette.forSeed(seed).hex,
    val photo: String? = null,
    val modelFallback: AddAgentModelDisplay? = null,
    val parameters: String? = null,
    val workspace: String? = null,
    val tools: Boolean = true,
    val perTask: Boolean = false,
    val fixedModel: Boolean = false,
    val allowedCollections: Int? = null,
    val readOnlyName: Boolean = false,
    val canDelete: Boolean = true,
    val canSave: Boolean = true,
    val refreshed: Set<AgentField> = emptySet(),
)

internal enum class AgentPage { Profile, Avatar, Params, Defaults, Delegation, Memory, History }

internal data class AgentProfileActions(
    val onBack: () -> Unit = {},
    val onSave: () -> Unit = {},
    val onName: (String) -> Unit = {},
    val onDescription: (String) -> Unit = {},
    val onTemplate: (AgentCreationType) -> Unit = {},
    val onPrompt: (String) -> Unit = {},
    val onExpandPrompt: () -> Unit = {},
    val onModel: () -> Unit = {},
    val onPage: (AgentPage) -> Unit = {},
    val onDelete: () -> Unit = {},
)

/** 旧数据可能只存模型名。同名线路无法唯一匹配时，保留名称，避免显示其它线路的能力。 */
internal fun List<ModelSelectionUiModel>.agentProfileModel(id: String): ModelSelectionUiModel? {
    val key = id.trim().ifEmpty { return null }
    return firstOrNull { it.selectionId == key } ?: singleOrNull { it.remoteModelId == key }
}

internal fun ModelSelectionUiModel.agentCapabilities(): List<ModelCapability> = buildList {
    if (chatEndpointCompatible == SupportState.SUPPORTED) add(ModelCapability.CHAT_ENDPOINT)
    if (capabilityStates[ModelCapability.REASONING] == SupportState.SUPPORTED) add(ModelCapability.REASONING)
    if (capabilityStates[ModelCapability.VISION_INPUT] == SupportState.SUPPORTED) add(ModelCapability.VISION_INPUT)
    if (capabilityStates[ModelCapability.TOOL_CALLING] == SupportState.SUPPORTED) add(ModelCapability.TOOL_CALLING)
}

internal fun agentProfileEdge(width: Dp) = when {
    width >= 950.dp -> 36.dp
    width >= 540.dp -> 24.dp
    width < 350.dp -> 12.dp
    else -> 16.dp
}

@Composable
internal fun AgentProfileHeader(
    title: String,
    onBack: () -> Unit,
    creating: Boolean = false,
    onSave: (() -> Unit)? = null,
    enabled: Boolean = true,
) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 62.dp).padding(start = 4.dp, end = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        if (creating) {
            InfinityIconButton(Icons.Rounded.Close, stringResource(Res.string.common_btn_cancel), onBack)
        } else {
            InfinityBackButton(onClick = onBack)
        }
        val size = if (LocalPlatformCapabilities.current.isDesktop) 19.sp else 17.sp
        InfinityScrollingLine(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium.copy(
                fontSize = size, fontWeight = FontWeight.SemiBold,
            ), maxLines = 1, softWrap = false)
        }
        if (onSave != null) {
            InfinityButton(
                text = stringResource(if (creating) Res.string.spectrum_agent_create_action else Res.string.shared_btn_save),
                onClick = onSave,
                enabled = enabled,
                variant = InfinityButtonVariant.Primary,
                size = InfinityButtonSize.Compact,
                modifier = Modifier.testTag(if (creating) "agent_create_save" else "agent_edit_save"),
            )
        }
    }
    AgentRule()
}

@Composable
private fun AgentRule(indent: Dp = 0.dp) {
    HorizontalDivider(Modifier.padding(start = indent), thickness = 0.5.dp,
        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = .52f))
}

@Composable
internal fun AgentProfileContent(
    state: AgentProfileState,
    modifier: Modifier = Modifier,
    actions: AgentProfileActions = AgentProfileActions(),
    scroll: ScrollState = rememberScrollState(),
    banner: @Composable () -> Unit = {},
) {
    val creating = state.template != null
    Column(modifier.fillMaxSize()) {
        AgentProfileHeader(
            title = stringResource(if (creating) Res.string.spectrum_agent_create else Res.string.agent_edit_title),
            onBack = actions.onBack, creating = creating, onSave = actions.onSave,
            enabled = state.name.isNotBlank() && state.canSave,
        )
        BoxWithConstraints(Modifier.fillMaxWidth().weight(1f)) {
            val wide = maxWidth >= 700.dp && maxWidth >= 560.dp * LocalDensity.current.fontScale
            val edge = agentProfileEdge(maxWidth)
            Column(
                Modifier.fillMaxSize().verticalScroll(scroll).padding(horizontal = edge).padding(top = 18.dp, bottom = 28.dp),
            ) {
                banner()
                if (creating) NewAgentProfile(state, actions) else EditAgentProfile(state, actions, wide)
            }
        }
    }
}

@Composable
private fun AgentNameRow(state: AgentProfileState, actions: AgentProfileActions) {
    Row(
        Modifier.fillMaxWidth().padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        val open = { actions.onPage(AgentPage.Avatar) }
        Box(
            Modifier.size(64.dp).padding(4.dp).testTag(UiTags.AGENT_EDIT_AVATAR_ROW)
                .semantics { onClick { open(); true } },
        ) {
            AgentAvatar(
                icon = state.icon, color = state.color, seed = state.seed, name = state.name,
                photoUri = state.photo, size = 56.dp, onClick = open,
            )
            Box(
                Modifier.align(Alignment.BottomEnd).size(20.dp).clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surfaceContainerLowest)
                    .border(.75.dp, MaterialTheme.colorScheme.outlineVariant, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Rounded.Edit, null, Modifier.size(12.dp), tint = MaterialTheme.colorScheme.primary)
            }
        }
        InfinityTextField(
            state.name, actions.onName, Modifier.weight(1f).background(agentRefreshHighlight(AgentField.NAME in state.refreshed)),
            label = { Text(stringResource(Res.string.agent_edit_label_name)) },
            placeholder = { Text(stringResource(Res.string.spectrum_agent_name_hint), maxLines = 1, overflow = TextOverflow.Ellipsis) },
            singleLine = true, readOnly = state.readOnlyName,
        )
    }
}

@Composable
private fun NewAgentProfile(state: AgentProfileState, actions: AgentProfileActions) {
    AgentNameRow(state, actions)
    Spacer(Modifier.height(18.dp))
    InfinitySettingsSection(stringResource(Res.string.spectrum_agent_template), ordinal = 1, bottomSpacing = 18.dp) {
        AgentTypeSelector(requireNotNull(state.template), actions.onTemplate)
    }
    InfinitySettingsSection(stringResource(Res.string.spectrum_agent_abilities), ordinal = 2, bottomSpacing = 18.dp) {
        AgentModelRow(state, actions.onModel)
    }
    InfinitySettingsSection(stringResource(Res.string.agent_edit_prompt_label), ordinal = 3, bottomSpacing = 18.dp) {
        InfinityTextField(
            state.prompt, actions.onPrompt, Modifier.fillMaxWidth().padding(top = 12.dp),
            placeholder = { Text(stringResource(Res.string.spectrum_agent_prompt_hint), maxLines = 1, overflow = TextOverflow.Ellipsis) },
            minLines = 4, maxLines = 5,
            trailingIcon = {
                InfinityIconButton(Icons.Rounded.OpenInFull, stringResource(Res.string.spectrum_agent_expand), actions.onExpandPrompt)
            },
        )
    }
}

@Composable
private fun EditAgentProfile(state: AgentProfileState, actions: AgentProfileActions, wide: Boolean) {
    val identity: @Composable () -> Unit = {
        AgentNameRow(state, actions)
        Spacer(Modifier.height(2.dp))
        InfinityTextField(
            state.description, actions.onDescription,
            Modifier.fillMaxWidth().background(agentRefreshHighlight(AgentField.DESCRIPTION in state.refreshed)),
            label = { Text(stringResource(Res.string.spectrum_agent_bio)) },
            placeholder = { Text(stringResource(Res.string.spectrum_agent_bio_hint), maxLines = 1, overflow = TextOverflow.Ellipsis) },
            maxLines = 3,
        )
        Spacer(Modifier.height(10.dp))
    }
    val model: @Composable () -> Unit = {
        InfinitySettingsSection(
            stringResource(Res.string.spectrum_agent_abilities), ordinal = if (wide) 2 else 1, bottomSpacing = 18.dp,
        ) {
            AgentModelRow(state, actions.onModel)
            AgentRule(52.dp)
            InfinitySettingsItem(
                icon = Icons.Rounded.Tune, title = stringResource(Res.string.agent_edit_default_params),
                subtitle = state.parameters ?: stringResource(Res.string.params_scheme_model_default),
                onClick = { actions.onPage(AgentPage.Params) }, showChevron = true,
                modifier = Modifier.testTag("agent_edit_default_params"),
            )
        }
    }
    if (wide) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(28.dp)) {
            Column(Modifier.weight(1f)) {
                InfinitySettingsSection(stringResource(Res.string.spectrum_agent_identity), ordinal = 1, bottomSpacing = 18.dp) {
                    identity()
                }
                model()
            }
            Column(Modifier.weight(1f)) { AgentPreferences(state, actions, 3) }
        }
    } else {
        identity()
        model()
        AgentPreferences(state, actions, 2)
    }
}

@Composable
private fun AgentTypeSelector(type: AgentCreationType, onSelect: (AgentCreationType) -> Unit) {
    Column(Modifier.testTag(UiTags.HUB_ADD_DIALOG_TYPE).padding(vertical = 10.dp)) {
        InfinitySegmentedControl(
            segments = listOf(
                InfinitySegment(AgentCreationType.CHAT, stringResource(Res.string.spectrum_agent_chat), tag = UiTags.HUB_ADD_DIALOG_TYPE_CHAT),
                InfinitySegment(AgentCreationType.AGENT, stringResource(Res.string.spectrum_agent_agent), tag = UiTags.HUB_ADD_DIALOG_TYPE_AGENT),
            ),
            selected = type, onSelect = onSelect, fillWidth = true, modifier = Modifier.fillMaxWidth(),
        )
        AnimatedContent(type, transitionSpec = { InfinityMotion.fadeThrough() }, label = "智能体模板") { choice ->
            val agent = choice == AgentCreationType.AGENT
            Row(
                Modifier.fillMaxWidth().padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(7.dp, Alignment.CenterHorizontally),
            ) {
                Icon(if (agent) Icons.Rounded.Build else Icons.Rounded.AutoAwesome, null, Modifier.size(15.dp),
                    MaterialTheme.colorScheme.primary)
                InfinityScrollingLine(Modifier.weight(1f, fill = false)) {
                    Text(
                        stringResource(if (agent) Res.string.spectrum_agent_agent_desc else Res.string.spectrum_agent_chat_desc),
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1, softWrap = false,
                    )
                }
            }
        }
    }
}

@Composable
private fun AgentModelRow(state: AgentProfileState, onPick: () -> Unit) {
    val model = state.model
    val scheme = MaterialTheme.colorScheme
    val label = stringResource(Res.string.agent_config_field_default_model)
    val brand = model?.remoteModelId ?: state.modelFallback?.brandModelId
    val provider = model?.providerName ?: state.modelFallback?.providerName
    Row(
        modifier = Modifier.fillMaxWidth().clip(MaterialTheme.shapes.medium)
            .background(agentRefreshHighlight(AgentField.MODEL_ID in state.refreshed))
            .testTag("agent_edit_model").infinityPointerHand().clickable(onClickLabel = label, onClick = onPick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (!brand.isNullOrBlank()) ModelBrandIcon(brand, Modifier.size(24.dp))
        else Icon(Icons.Rounded.SmartToy, null, Modifier.size(24.dp), tint = scheme.onSurfaceVariant)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            InfinityScrollingLine {
                Text(
                    model?.displayName ?: state.modelFallback?.displayName ?: stringResource(Res.string.hub_dialog_placeholder_select_model),
                    style = MaterialTheme.typography.titleMedium, color = scheme.onSurface, maxLines = 1, softWrap = false,
                )
            }
            InfinityScrollingLine {
                InfinityMetaLine(
                    segments = listOfNotNull(label, provider),
                    style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant, maxLines = 1,
                )
            }
            if (model != null || state.modelFallback != null) AgentCapabilityLine(model)
        }
        Icon(Icons.Rounded.ChevronRight, null, Modifier.size(20.dp), tint = scheme.onSurfaceVariant)
    }
}

/** 长能力列表可以横滑，容量固定在列表旁，窄屏也不会滑出视口。 */
@Composable
private fun AgentCapabilityLine(model: ModelSelectionUiModel?) {
    val accent = MaterialTheme.colorScheme.primary
    val capabilities = model?.agentCapabilities().orEmpty()
    val context = formatModelSelectionContextShort(model?.contextTokens)
    val style = MaterialTheme.typography.labelMedium
    val separator: @Composable () -> Unit = {
        Box(Modifier.padding(horizontal = 8.dp).size(3.dp).background(accent.copy(alpha = .52f), CircleShape))
    }
    Row(Modifier.fillMaxWidth().padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        if (capabilities.isNotEmpty()) {
            InfinityScrollingLine(Modifier.weight(1f, fill = false), fadeWidth = 12.dp) {
                capabilities.forEachIndexed { index, capability ->
                    if (index > 0) separator()
                    val label = when (capability) {
                        ModelCapability.CHAT_ENDPOINT -> Res.string.provider_models_type_chat
                        ModelCapability.REASONING -> Res.string.provider_models_type_reasoning
                        ModelCapability.VISION_INPUT -> Res.string.provider_models_capability_vision
                        ModelCapability.TOOL_CALLING -> Res.string.settings_section_tools
                        else -> return@forEachIndexed
                    }
                    Text(stringResource(label), color = accent, style = style, maxLines = 1, softWrap = false)
                }
            }
            separator()
        }
        Text(
            context ?: stringResource(Res.string.spectrum_agent_context),
            color = if (context == null) MaterialTheme.colorScheme.onSurfaceVariant else accent,
            style = style, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun AgentPreferences(state: AgentProfileState, actions: AgentProfileActions, ordinal: Int) {
    InfinitySettingsSection(stringResource(Res.string.spectrum_agent_role), ordinal = ordinal, bottomSpacing = 18.dp) {
        InfinitySettingsItem(
            icon = Icons.Rounded.Psychology, title = stringResource(Res.string.agent_edit_prompt_label),
            subtitle = systemPromptPreview(state.prompt) ?: stringResource(Res.string.spectrum_agent_prompt_empty),
            subtitleMaxLines = 2, // wrap-check: allow T4-系统提示词多行预览
            modifier = Modifier.background(agentRefreshHighlight(AgentField.SYSTEM_PROMPT in state.refreshed))
                .testTag("agent_edit_prompt"),
            onClick = actions.onExpandPrompt, showChevron = true,
        )
        AgentRule(52.dp)
        InfinitySettingsItem(
            icon = Icons.Rounded.History, title = stringResource(Res.string.spectrum_agent_history),
            subtitle = if (state.historyCount == 0) stringResource(Res.string.agent_prompt_history_row_empty)
                else pluralStringResource(Res.plurals.agent_prompt_history_row_count, state.historyCount, state.historyCount),
            onClick = { actions.onPage(AgentPage.History) }, showChevron = true,
            modifier = Modifier.testTag("agent_edit_prompt_history"),
        )
    }
    InfinitySettingsSection(stringResource(Res.string.spectrum_agent_sessions), ordinal = ordinal + 1, bottomSpacing = 18.dp) {
        val tools = stringResource(if (state.tools) Res.string.spectrum_agent_tools_on else Res.string.spectrum_agent_tools_off)
        InfinitySettingsItem(
            icon = Icons.Rounded.Build, title = stringResource(Res.string.agent_edit_section_new_session),
            subtitleSegments = listOfNotNull(tools, state.workspace?.takeIf { state.tools }),
            onClick = { actions.onPage(AgentPage.Defaults) }, showChevron = true,
            modifier = Modifier.testTag("agent_edit_session_defaults"),
        )
        AgentRule(52.dp)
        InfinitySettingsItem(
            icon = Icons.Rounded.Hub, title = stringResource(Res.string.subagent_model_section),
            subtitle = stringResource(when {
                state.perTask -> Res.string.spectrum_agent_task
                state.fixedModel -> Res.string.subagent_model_fixed
                else -> Res.string.subagent_model_follow
            }),
            onClick = { actions.onPage(AgentPage.Delegation) }, showChevron = true,
            modifier = Modifier.testTag("agent_edit_delegation"),
        )
        AgentRule(52.dp)
        InfinitySettingsItem(
            icon = Icons.Rounded.TravelExplore, title = stringResource(Res.string.spectrum_agent_memory),
            subtitle = state.allowedCollections?.let { pluralStringResource(Res.plurals.spectrum_agent_collections, it, it) }
                ?: stringResource(Res.string.spectrum_agent_all),
            onClick = { actions.onPage(AgentPage.Memory) }, showChevron = true,
            modifier = Modifier.testTag("agent_edit_memory"),
        )
    }
    if (state.canDelete) {
        InfinityButton(
            text = stringResource(Res.string.agent_edit_delete_btn), onClick = actions.onDelete,
            variant = InfinityButtonVariant.DestructiveSurface, icon = Icons.Rounded.DeleteOutline,
            size = InfinityButtonSize.Compact, modifier = Modifier.testTag("agent_edit_delete"),
        )
    }
}
