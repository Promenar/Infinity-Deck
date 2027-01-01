package com.promenar.infinity.ui.settings

import com.promenar.infinity.ui.common.floatingBatchSurface
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.FileOpen
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.promenar.infinity.data.skills.SkillMarkdownParser
import com.promenar.infinity.data.skills.SkillScope
import com.promenar.infinity.data.skills.SkillSourceGroup
import com.promenar.infinity.resources.Res
import com.promenar.infinity.resources.agent_skills_allowed_tools
import com.promenar.infinity.resources.agent_skills_body_hint
import com.promenar.infinity.resources.agent_skills_create
import com.promenar.infinity.resources.agent_skills_description_hint
import com.promenar.infinity.resources.agent_skills_edit
import com.promenar.infinity.resources.agent_skills_empty
import com.promenar.infinity.resources.agent_skills_name_hint
import com.promenar.infinity.resources.agent_skills_name_rule
import com.promenar.infinity.resources.settings_ia_skills_section
import com.promenar.infinity.resources.shared_btn_save
import com.promenar.infinity.resources.skills_group_always_on
import com.promenar.infinity.resources.skills_group_builtin
import com.promenar.infinity.resources.skills_group_disable_all
import com.promenar.infinity.resources.skills_group_enable_all
import com.promenar.infinity.resources.skills_group_enabled_count
import com.promenar.infinity.resources.skills_group_user
import com.promenar.infinity.resources.skills_runtime_user_footer
import com.promenar.infinity.resources.tools_skill_import_row
import com.promenar.infinity.ui.common.BettboxListGroup
import com.promenar.infinity.ui.common.InfinityButton
import com.promenar.infinity.ui.common.InfinityButtonSize
import com.promenar.infinity.ui.common.InfinityButtonVariant
import com.promenar.infinity.ui.common.InfinityMetaLine
import com.promenar.infinity.ui.common.InfinityModalSheet
import com.promenar.infinity.ui.common.InfinitySettingsItem
import com.promenar.infinity.ui.common.InfinitySettingsSection
import com.promenar.infinity.ui.common.InfinitySheetHeight
import com.promenar.infinity.ui.common.InfinityTextField
import com.promenar.infinity.ui.skills.SkillCatalogActions
import com.promenar.infinity.ui.skills.SkillScopeSection
import com.promenar.infinity.ui.skills.store.SkillStoreEntryRow
import com.promenar.infinity.ui.theme.InfinityMonospace
import com.promenar.infinity.ui.theme.InfinitySpacing
import com.promenar.infinity.ui.theme.forInput
import org.jetbrains.compose.resources.stringResource

/**
 * 设置页“技能包”标签：按来源分组。内置组只读、行尾写明始终启用；用户组标题行带启用计数与整组开关，
 * 末尾是导入与新建。通用设置页不绑定项目，项目组不显示。无状态，便于截图与预览。
 *
 * 用户组即使没有技能也显示，因为导入与新建入口在组内；此时不显示计数与整组按钮。
 */
@Composable
fun AgentSkillsSection(
    groups: List<SkillSourceGroup>,
    actions: SkillCatalogActions,
    onSetGroupEnabled: (SkillScope, Boolean) -> Unit,
    onImport: () -> Unit,
    onCreate: () -> Unit,
    /** 非 null 时页首显示商店入口；[storeUpdateCount] 为可更新的商店技能数。 */
    onOpenStore: (() -> Unit)? = null,
    storeUpdateCount: Int = 0,
    /** 设置根页启用行序，智能体编辑器内嵌时沿用宿主分组。 */
    useSequence: Boolean = false,
) {
    val builtin = groups.firstOrNull { it.scope == SkillScope.BUILTIN && it.skills.isNotEmpty() }
    val user = groups.firstOrNull { it.scope == SkillScope.USER }
    val firstScopeOrdinal = if (onOpenStore != null) 2 else 1
    Column(verticalArrangement = if (useSequence) Arrangement.Top else Arrangement.spacedBy(InfinitySpacing.Large)) {
        if (onOpenStore != null) {
            if (useSequence) {
                InfinitySettingsSection(title = stringResource(Res.string.settings_ia_skills_section), ordinal = 1) {
                    SkillStoreEntryRow(updateCount = storeUpdateCount, onOpen = onOpenStore)
                }
            } else {
                BettboxListGroup(Modifier.fillMaxWidth()) {
                    SkillStoreEntryRow(updateCount = storeUpdateCount, onOpen = onOpenStore)
                }
            }
        }
        if (builtin != null) {
            SkillScopeSection(
                ordinal = firstScopeOrdinal.takeIf { useSequence },
                title = stringResource(Res.string.skills_group_builtin),
                footer = null,
                skills = builtin.skills,
                emptyMessage = "",
                actions = actions,
                builtinTrailingLabel = stringResource(Res.string.skills_group_always_on),
            )
        }
        val userSkills = user?.skills.orEmpty()
        val userTitle = stringResource(Res.string.skills_group_user)
        val enabledCount = user?.takeIf { it.canToggle && it.skills.isNotEmpty() }?.enabledCount
        val toggleActions: @Composable () -> Unit = {
            SkillGroupToggleActions(
                onEnableAll = { onSetGroupEnabled(SkillScope.USER, true) },
                onDisableAll = { onSetGroupEnabled(SkillScope.USER, false) },
            )
        }
        SkillScopeSection(
            ordinal = if (useSequence) firstScopeOrdinal + (if (builtin != null) 1 else 0) else null,
            title = userTitle,
            footer = stringResource(Res.string.skills_runtime_user_footer),
            skills = userSkills,
            emptyMessage = stringResource(Res.string.agent_skills_empty),
            actions = actions,
            trailingHeader = if (useSequence && enabledCount != null) {
                stringResource(Res.string.skills_group_enabled_count, enabledCount, userSkills.size)
            } else null,
            headerActions = if (useSequence && enabledCount != null) toggleActions else null,
            header = if (!useSequence && enabledCount != null) {
                { SkillGroupToggleHeader(userTitle, enabledCount, userSkills.size, toggleActions) }
            } else null,
            trailingRows = {
                // 导入与新建作为分组末尾的操作行，和 MCP 的“添加服务器”保持同一形态。
                InfinitySettingsItem(
                    icon = Icons.Rounded.FileOpen,
                    title = stringResource(Res.string.tools_skill_import_row),
                    titleColor = MaterialTheme.colorScheme.primary,
                    onClick = onImport,
                )
                InfinitySettingsItem(
                    icon = Icons.Rounded.Add,
                    title = stringResource(Res.string.agent_skills_create),
                    titleColor = MaterialTheme.colorScheme.primary,
                    onClick = onCreate,
                )
            },
        )
    }
}

/**
 * 可整组开关的分组标题：左侧“组名 · 已启用/总数”，右侧“全部开启”“全部关闭”两个紧凑胶囊按钮。
 * 一行放不下时两个按钮作为整体换到标题下一行，按钮文字始终单行。
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SkillGroupToggleHeader(
    title: String,
    enabledCount: Int,
    total: Int,
    actions: @Composable () -> Unit,
) {
    val titleStyle = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium)
    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalArrangement = Arrangement.spacedBy(InfinitySpacing.XSmall),
    ) {
        // 组名与计数作为两段元数据排版，分隔符只出现在同一行相邻两段之间；整体作为一个标题朗读。
        InfinityMetaLine(
            segments = listOf(title, stringResource(Res.string.skills_group_enabled_count, enabledCount, total)),
            style = titleStyle,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier
                .align(Alignment.CenterVertically)
                .padding(end = InfinitySpacing.Small)
                .semantics(mergeDescendants = true) { heading() },
        )
        Row(modifier = Modifier.align(Alignment.CenterVertically)) { actions() }
    }
}

@Composable
internal fun SkillGroupToggleActions(
    onEnableAll: () -> Unit,
    onDisableAll: () -> Unit,
) {
    // 作用于整组，保留明确的操作名称，避免与执行技能混淆。
    Row(
        modifier = Modifier.floatingBatchSurface().padding(horizontal = InfinitySpacing.Small),
        horizontalArrangement = Arrangement.spacedBy(InfinitySpacing.Small),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        InfinityButton(
            text = stringResource(Res.string.skills_group_enable_all),
            onClick = onEnableAll,
            variant = InfinityButtonVariant.AccentSurface,
            size = InfinityButtonSize.Compact,
        )
        InfinityButton(
            text = stringResource(Res.string.skills_group_disable_all),
            onClick = onDisableAll,
            variant = InfinityButtonVariant.Subtle,
            size = InfinityButtonSize.Compact,
        )
    }
}

/** 新建或编辑技能；名称校验与 SKILL.md 规则一致。 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AgentSkillEditorSheet(
    initialName: String?,
    initialDescription: String,
    initialBody: String,
    allowedTools: List<String>,
    onDismiss: () -> Unit,
    onSave: (name: String, description: String, body: String) -> Unit,
) {
    var name by remember { mutableStateOf(initialName.orEmpty()) }
    var description by remember { mutableStateOf(initialDescription) }
    var body by remember { mutableStateOf(initialBody) }
    val nameError = remember(name) {
        name.takeIf(String::isNotEmpty)?.let { runCatching { SkillMarkdownParser.validateName(it) }.exceptionOrNull() }
    }
    val canSave = name.isNotBlank() && nameError == null && description.isNotBlank() &&
        description.length <= SkillMarkdownParser.MAX_DESCRIPTION_LENGTH

    InfinityModalSheet(onDismissRequest = onDismiss, height = InfinitySheetHeight.Large) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 14.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    stringResource(if (initialName == null) Res.string.agent_skills_create else Res.string.agent_skills_edit),
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f),
                )
                InfinityButton(
                    text = stringResource(Res.string.shared_btn_save),
                    onClick = { onSave(name, description, body) },
                    variant = InfinityButtonVariant.Primary,
                    size = InfinityButtonSize.Compact,
                    enabled = canSave,
                )
            }
            val nameRuleSupporting: (@Composable () -> Unit)? = if (nameError != null) {
                { Text(stringResource(Res.string.agent_skills_name_rule)) }
            } else {
                null
            }
            InfinityTextField(
                textStyle = LocalTextStyle.current.forInput(),
                value = name,
                onValueChange = { name = it.trim().lowercase() },
                label = { Text(stringResource(Res.string.agent_skills_name_hint)) },
                isError = nameError != null,
                supportingText = nameRuleSupporting,
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            InfinityTextField(
                textStyle = LocalTextStyle.current.forInput(),
                value = description,
                onValueChange = { description = it.take(SkillMarkdownParser.MAX_DESCRIPTION_LENGTH) },
                label = { Text(stringResource(Res.string.agent_skills_description_hint)) },
                maxLines = 3,
                modifier = Modifier.fillMaxWidth(),
            )
            InfinityTextField(
                value = body,
                onValueChange = { body = it },
                label = { Text(stringResource(Res.string.agent_skills_body_hint)) },
                textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = InfinityMonospace).forInput(),
                modifier = Modifier.fillMaxWidth().height(280.dp),
            )
            if (allowedTools.isNotEmpty()) {
                Text(
                    stringResource(Res.string.agent_skills_allowed_tools, allowedTools.joinToString(", ")),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
