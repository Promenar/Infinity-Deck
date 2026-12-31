package com.promenar.infinity.ui.chat.command

import com.promenar.infinity.resources.Res
import com.promenar.infinity.resources.slash_cmd_clear_desc
import com.promenar.infinity.resources.slash_cmd_clear_name
import com.promenar.infinity.resources.slash_cmd_compact_desc
import com.promenar.infinity.resources.slash_cmd_compact_name
import com.promenar.infinity.resources.slash_cmd_export_desc
import com.promenar.infinity.resources.slash_cmd_export_name
import com.promenar.infinity.resources.slash_cmd_mode_desc
import com.promenar.infinity.resources.slash_cmd_mode_name
import com.promenar.infinity.resources.slash_cmd_new_desc
import com.promenar.infinity.resources.slash_cmd_new_name
import com.promenar.infinity.resources.slash_cmd_prompt_desc
import com.promenar.infinity.resources.slash_cmd_prompt_name
import com.promenar.infinity.resources.slash_cmd_rename_desc
import com.promenar.infinity.resources.slash_cmd_rename_name
import com.promenar.infinity.resources.slash_cmd_tools_desc
import com.promenar.infinity.resources.slash_cmd_tools_name
import com.promenar.infinity.resources.slash_item_cd
import com.promenar.infinity.resources.slash_palette_empty
import com.promenar.infinity.resources.slash_source_global
import com.promenar.infinity.resources.slash_source_workspace
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.*
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.promenar.infinity.ui.chat.inspectorWords
import com.promenar.infinity.ui.common.*
import com.promenar.infinity.ui.testing.UiTags
import com.promenar.infinity.ui.theme.InfinityMonospace
import com.promenar.infinity.ui.theme.forInput
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/** 当前语言下的内置命令目录。 */
@Composable
fun rememberBuiltinSlashCommands(): List<SlashCommand> {
    val texts = BuiltinSlashCommand.entries.map { command ->
        val (name, description) = command.textRes()
        Triple(command, stringResource(name), stringResource(description))
    }
    return remember(texts) {
        texts.map { (command, name, description) ->
            SlashCommand(
                name = command.commandName,
                displayName = name,
                description = description,
                source = SlashCommandSource.BUILTIN,
                aliases = command.aliases,
                builtin = command,
            )
        }
    }
}

private fun BuiltinSlashCommand.textRes(): Pair<StringResource, StringResource> = when (this) {
    BuiltinSlashCommand.NEW -> Res.string.slash_cmd_new_name to Res.string.slash_cmd_new_desc
    BuiltinSlashCommand.RENAME -> Res.string.slash_cmd_rename_name to Res.string.slash_cmd_rename_desc
    BuiltinSlashCommand.PROMPT -> Res.string.slash_cmd_prompt_name to Res.string.slash_cmd_prompt_desc
    BuiltinSlashCommand.COMPACT -> Res.string.slash_cmd_compact_name to Res.string.slash_cmd_compact_desc
    BuiltinSlashCommand.CLEAR -> Res.string.slash_cmd_clear_name to Res.string.slash_cmd_clear_desc
    BuiltinSlashCommand.MODE -> Res.string.slash_cmd_mode_name to Res.string.slash_cmd_mode_desc
    BuiltinSlashCommand.TOOLS -> Res.string.slash_cmd_tools_name to Res.string.slash_cmd_tools_desc
    BuiltinSlashCommand.EXPORT -> Res.string.slash_cmd_export_name to Res.string.slash_cmd_export_desc
}

private fun SlashCommand.icon(): ImageVector = when (builtin) {
    null -> Icons.Rounded.AutoFixHigh
    BuiltinSlashCommand.NEW -> Icons.Rounded.AddComment
    BuiltinSlashCommand.RENAME -> Icons.Rounded.Edit
    BuiltinSlashCommand.PROMPT -> Icons.Rounded.Psychology
    BuiltinSlashCommand.COMPACT -> Icons.Rounded.Compress
    BuiltinSlashCommand.CLEAR -> Icons.Rounded.CleaningServices
    BuiltinSlashCommand.MODE -> Icons.Rounded.AdminPanelSettings
    BuiltinSlashCommand.TOOLS -> Icons.Rounded.Build
    BuiltinSlashCommand.EXPORT -> Icons.Rounded.Download
}

/** 只在浮岛候选挂载时转发键盘事件，主编辑器始终保留原有输入与发送行为。 */
internal class SlashPaletteNavigation {
    var handle: ((KeyEvent) -> Boolean)? = null
}

@Composable
internal fun rememberSlashPaletteNavigation() = remember { SlashPaletteNavigation() }

@Composable
internal fun SlashCommandPalette(
    commands: List<SlashCommand>,
    onPick: (SlashCommand) -> Unit,
    modifier: Modifier = Modifier,
    query: String,
    onQueryChange: (String) -> Unit,
    onClose: () -> Unit,
    navigation: SlashPaletteNavigation,
) {
    val list = rememberLazyListState()
    val c = MaterialTheme.colorScheme
    val duration = commandMotionMillis()
    val haptics = LocalInfinityHaptics.current
    var cursor by remember(commands, query) { mutableIntStateOf(0) }
    var keyboard by remember(commands, query) { mutableStateOf(false) }
    var field by remember { mutableStateOf(TextFieldValue(query, TextRange(query.length))) }
    var searching by remember { mutableStateOf(false) }
    LaunchedEffect(query, commands) {
        if (field.text != query) field = TextFieldValue(query, TextRange(query.length))
        list.requestScrollToItem(0)
    }
    LaunchedEffect(keyboard, cursor) {
        if (keyboard && commands.isNotEmpty()) list.revealCommand(cursor)
    }
    fun pick(command: SlashCommand) {
        haptics.perform(InfinityHapticEvent.SELECTION)
        onPick(command)
    }
    val handle by rememberUpdatedState<(KeyEvent) -> Boolean> { event ->
        if (event.type != KeyEventType.KeyDown || event.isCtrlPressed || event.isMetaPressed ||
            event.isAltPressed || (event.isShiftPressed && event.key != Key.Tab) ||
            (searching && field.composition != null)
        ) false else when (event.key) {
            Key.DirectionDown, Key.DirectionUp, Key.Tab -> {
                if (commands.isNotEmpty()) {
                    val up = event.key == Key.DirectionUp || (event.key == Key.Tab && event.isShiftPressed)
                    cursor = nextCommandIndex(cursor, if (up) -1 else 1, commands.size)
                    keyboard = true
                }
                commands.isNotEmpty()
            }
            Key.Enter, Key.NumPadEnter -> {
                val choose = searching || keyboard
                if (choose) commands.getOrNull(cursor)?.let(::pick)
                choose
            }
            Key.Escape -> { onClose(); true }
            else -> false
        }
    }
    DisposableEffect(navigation) {
        val handler: (KeyEvent) -> Boolean = { handle(it) }
        navigation.handle = handler
        onDispose { if (navigation.handle === handler) navigation.handle = null }
    }
    BoxWithConstraints(
        modifier.fillMaxWidth().heightIn(max = 272.dp).testTag(UiTags.CHAT_SLASH_PALETTE),
    ) {
        val compact = maxWidth < 420.dp || LocalDensity.current.fontScale > 1.25f
        val showKeys = !compact && maxWidth >= 544.dp
        val placeholder = inspectorWords("命令或技能", "Command or skill")
        Column(Modifier.fillMaxWidth()) {
            Row(Modifier.fillMaxWidth().heightIn(min = 44.dp).padding(start = 15.dp, end = 12.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("/", color = c.primary, fontFamily = InfinityMonospace, fontSize = 19.sp)
                BasicTextField(
                    value = field,
                    onValueChange = { next ->
                        val name = next.text.trimStart('/')
                        if (name.none { it.isWhitespace() || it == '/' }) {
                            field = if (name == next.text) next else TextFieldValue(name, TextRange(name.length))
                            if (query != name) onQueryChange(name)
                        }
                    },
                    modifier = Modifier.weight(1f).onFocusChanged { searching = it.isFocused }
                        .onPreviewKeyEvent { handle(it) }.testTag("slash_command_input")
                        .semantics { contentDescription = placeholder },
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyMedium.copy(color = c.onSurface).forInput(),
                    cursorBrush = SolidColor(c.primary),
                    decorationBox = { input ->
                        Box(Modifier.fillMaxWidth().heightIn(min = 42.dp), contentAlignment = Alignment.CenterStart) {
                            if (field.text.isEmpty()) Text(placeholder, color = c.onSurfaceVariant, maxLines = 1,
                                overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodyMedium)
                            input()
                        }
                    },
                )
                if (showKeys) Text(inspectorWords("↑↓ 选择   ↵ 确认   Esc 关闭", "↑↓ Select   ↵ Pick   Esc Close"),
                    fontSize = 11.sp, lineHeight = 15.sp, color = c.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(if (compact || commands.isEmpty()) commands.size.toString() else "${cursor + 1} / ${commands.size}",
                    fontFamily = InfinityMonospace, style = MaterialTheme.typography.labelMedium,
                    color = c.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                InfinityIconButton(Icons.Rounded.Close, inspectorWords("关闭命令选择", "Close commands"), onClose,
                    size = InfinityIconButtonSize.Compact, variant = InfinityIconButtonVariant.Surface)
            }
            HorizontalDivider(Modifier.padding(horizontal = 12.dp), color = c.outlineVariant.copy(.5f))
            if (commands.isEmpty()) {
                Row(Modifier.fillMaxWidth().heightIn(min = 54.dp).padding(horizontal = 12.dp)
                    .testTag(UiTags.CHAT_SLASH_EMPTY), verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center) {
                    Icon(Icons.Rounded.SearchOff, null, Modifier.size(20.dp), c.onSurfaceVariant)
                    Spacer(Modifier.width(9.dp))
                    Text(stringResource(Res.string.slash_palette_empty), style = MaterialTheme.typography.bodyMedium,
                        color = c.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            } else {
                Box(Modifier.fillMaxWidth().weight(1f, fill = false)) {
                    LazyColumn(Modifier.fillMaxWidth(), state = list,
                        contentPadding = PaddingValues(horizontal = 4.dp, vertical = 4.dp)) {
                        itemsIndexed(commands, key = { _, command -> "${command.source}:${command.name}" }) { i, command ->
                            val label = when (command.source) {
                                SlashCommandSource.BUILTIN -> inspectorWords("内置", "Built-in")
                                SlashCommandSource.GLOBAL_SKILL -> stringResource(Res.string.slash_source_global)
                                SlashCommandSource.WORKSPACE_SKILL -> if (command.overridesGlobal)
                                    inspectorWords("工作区优先", "Project first") else stringResource(Res.string.slash_source_workspace)
                            }
                            val summary = remember(command) {
                                listOfNotNull(command.displayName, command.description.takeIf(String::isNotBlank))
                                    .joinToString(" · ") // wrap-check: allow 命令行副标题单行省略
                            }
                            val description = stringResource(Res.string.slash_item_cd, command.name, "$summary · $label") // wrap-check: allow 无障碍描述
                            CommandCandidateRow(
                                title = "/${command.name}", subtitle = summary, trailing = label, icon = command.icon(),
                                query = query, active = cursor == i, duration = duration, slash = true, compact = compact,
                                hover = { keyboard = false; cursor = i },
                                pick = { pick(command) },
                                modifier = Modifier.testTag(UiTags.CHAT_SLASH_ITEM_PREFIX + command.name)
                                    .semantics(mergeDescendants = true) { contentDescription = description },
                            )
                        }
                    }
                    InfinityVerticalScrollbar(list)
                }
            }
        }
    }
}
