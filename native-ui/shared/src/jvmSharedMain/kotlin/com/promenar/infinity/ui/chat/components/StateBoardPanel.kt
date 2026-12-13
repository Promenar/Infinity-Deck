package com.promenar.infinity.ui.chat.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.NotificationImportant
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.promenar.infinity.data.state.StateBoard
import com.promenar.infinity.data.state.StateBoardEngine
import com.promenar.infinity.data.state.StateBoardSnapshot
import com.promenar.infinity.data.state.StateField
import com.promenar.infinity.data.state.StateOperation
import com.promenar.infinity.resources.Res
import com.promenar.infinity.resources.state_add_item
import com.promenar.infinity.resources.state_board_edit_note
import com.promenar.infinity.resources.state_board_empty_value
import com.promenar.infinity.resources.state_board_field_count
import com.promenar.infinity.resources.state_board_maintained_by_agent
import com.promenar.infinity.resources.state_board_manual_note
import com.promenar.infinity.resources.state_board_more
import com.promenar.infinity.resources.state_board_tag_manual
import com.promenar.infinity.resources.state_board_tag_recent
import com.promenar.infinity.resources.state_board_updated_at
import com.promenar.infinity.resources.state_cancel
import com.promenar.infinity.resources.state_clock_active
import com.promenar.infinity.resources.state_clock_cancelled
import com.promenar.infinity.resources.state_clock_deadline_label
import com.promenar.infinity.resources.state_clock_on_trigger_label
import com.promenar.infinity.resources.state_clock_triggered
import com.promenar.infinity.resources.state_current
import com.promenar.infinity.resources.state_edit
import com.promenar.infinity.resources.state_invalid_value
import com.promenar.infinity.resources.state_inventory_add
import com.promenar.infinity.resources.state_inventory_empty
import com.promenar.infinity.resources.state_inventory_name_label
import com.promenar.infinity.resources.state_inventory_note_label
import com.promenar.infinity.resources.state_inventory_qty_label
import com.promenar.infinity.resources.state_item
import com.promenar.infinity.resources.state_max
import com.promenar.infinity.resources.state_remove
import com.promenar.infinity.resources.state_remove_body
import com.promenar.infinity.resources.state_remove_item
import com.promenar.infinity.resources.state_remove_title
import com.promenar.infinity.resources.state_save
import com.promenar.infinity.resources.state_value
import com.promenar.infinity.ui.chat.StateInventoryItem
import com.promenar.infinity.ui.chat.parseStateClock
import com.promenar.infinity.ui.chat.parseStateInventory
import com.promenar.infinity.ui.chat.progress
import com.promenar.infinity.ui.chat.stateClockFieldEdit
import com.promenar.infinity.ui.chat.stateFieldEdit
import com.promenar.infinity.ui.chat.stateInventoryFieldEdit
import com.promenar.infinity.ui.chat.stateValueText
import com.promenar.infinity.ui.common.InfinityConfirmDialog
import com.promenar.infinity.ui.common.InfinityDropdownMenu
import com.promenar.infinity.ui.common.InfinityIconButton
import com.promenar.infinity.ui.common.InfinityIconButtonSize
import com.promenar.infinity.ui.common.InfinityIconButtonVariant
import com.promenar.infinity.ui.common.InfinityInspectorTopBar
import com.promenar.infinity.ui.common.InfinityLinearProgressIndicator
import com.promenar.infinity.ui.common.InfinityMenuItem
import com.promenar.infinity.ui.common.InfinityMetaLine
import com.promenar.infinity.ui.common.InfinityPillButton
import com.promenar.infinity.ui.common.InfinitySegment
import com.promenar.infinity.ui.common.InfinitySegmentedControl
import com.promenar.infinity.ui.common.InfinityTextField
import com.promenar.infinity.ui.common.LocalFrostedChromeMaterial
import com.promenar.infinity.ui.common.rememberStreamAnimationsEnabled
import com.promenar.infinity.ui.testing.UiTags
import com.promenar.infinity.ui.theme.InfinityShapeTokens
import com.promenar.infinity.ui.theme.InfinitySpacing
import com.promenar.infinity.ui.theme.forInput
import com.promenar.infinity.ui.theme.infinityDomainColors
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/**
 * 运行详情“状态”页：面板标题与更新时间、按字段类型排版的卡片（数值与进度两两并排，文本与列表占整行），
 * 点按卡片编辑；移除收进右上角菜单。刚被 Agent 更新的项高亮，用户改过的项单独标注。
 */
@Composable
fun StateBoardContent(
    snapshot: StateBoardSnapshot,
    isGenerating: Boolean,
    onEdit: suspend (Long, StateOperation) -> String?,
    onRemove: suspend (Long) -> String?,
    modifier: Modifier = Modifier,
    onRemoved: () -> Unit = {},
) {
    val board = snapshot.board ?: return
    var editing by remember { mutableStateOf<Pair<StateBoardSnapshot, StateField>?>(null) }
    var confirmingRemove by remember { mutableStateOf(false) }
    var removalError by remember { mutableStateOf<String?>(null) }
    var removing by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    StateBoardDetails(
        board = board,
        onEdit = { editing = snapshot to it },
        onRemove = { confirmingRemove = true },
        isGenerating = isGenerating,
        modifier = modifier,
        error = removalError,
    )
    val activeEditing = editing
    if (activeEditing != null) {
        StateFieldEditor(activeEditing.first, activeEditing.second, onDismiss = { editing = null }, onSave = onEdit)
    }
    if (confirmingRemove) {
        val revision = remember { snapshot.revision }
        InfinityConfirmDialog(
            onDismissRequest = { if (!removing) confirmingRemove = false },
            title = stringResource(Res.string.state_remove_title),
            message = stringResource(Res.string.state_remove_body),
            confirmText = stringResource(Res.string.state_remove),
            cancelText = stringResource(Res.string.state_cancel),
            onConfirm = {
                removing = true
                scope.launch {
                    try {
                        removalError = onRemove(revision)
                        confirmingRemove = false
                        if (removalError == null) onRemoved()
                    } finally { removing = false }
                }
            },
            // 删除中取消按钮原为禁用；统一对话框无禁用态，改为删除期间忽略点击。
            onCancel = { confirmingRemove = false },
            cancelEnabled = !removing,
            isDestructive = true,
            confirmEnabled = !removing,
            confirmButtonModifier = Modifier.heightIn(min = 48.dp).testTag(UiTags.CHAT_STATE_REMOVE_CONFIRM),
            cancelButtonModifier = Modifier.heightIn(min = 48.dp),
        )
    }
}

/** 刚更新的高亮窗口：Agent 写入后这段时间内卡片带淡色底与“刚更新”标签。 */
internal const val STATE_FIELD_RECENT_MS = 90_000L

/** 数值与进度类字段较窄，两两并排；文本与列表占整行。 */
internal fun stateFieldRows(fields: List<StateField>): List<List<StateField>> {
    val rows = mutableListOf<List<StateField>>()
    var pending: StateField? = null
    fields.forEach { field ->
        val compact = field.type == "number" || field.type == "meter"
        when {
            compact && pending == null -> pending = field
            compact -> { rows += listOf(pending!!, field); pending = null }
            else -> {
                pending?.let { rows += listOf(it) }
                pending = null
                rows += listOf(field)
            }
        }
    }
    pending?.let { rows += listOf(it) }
    return rows
}

@Composable
fun StateBoardDetails(
    board: StateBoard,
    onEdit: (StateField) -> Unit,
    onRemove: () -> Unit,
    isGenerating: Boolean = false,
    modifier: Modifier = Modifier,
    error: String? = null,
    nowMillis: Long? = null,
) {
    var now by remember { mutableLongStateOf(nowMillis ?: System.currentTimeMillis()) }
    if (nowMillis == null) {
        LaunchedEffect(board) {
            while (true) { now = System.currentTimeMillis(); delay(15_000) }
        }
    }
    val lastUpdated = board.fields.maxOfOrNull { it.updatedAt }?.takeIf { it > 0 }
    val time = if (lastUpdated != null) {
        remember(lastUpdated) { SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(lastUpdated)) }
    } else null
    val manual = board.manualKeys.toSet()
    val chrome = LocalFrostedChromeMaterial.current
    val dividerColor = chrome?.edgeDivider?.let { it.copy(alpha = it.alpha * 0.7f) }
        ?: MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
    Column(modifier.fillMaxWidth().testTag(UiTags.CHAT_STATE_SHEET)) {
        // B 档统一 56dp 轻页头（y=4..60dp, x=16dp），去除独有 40dp 方块图标与 20dp 错位边距。
        InfinityInspectorTopBar(
            title = board.title,
            meta = {
                val maintainedSegment = stringResource(Res.string.state_board_maintained_by_agent)
                val updatedSegment = if (time != null) stringResource(Res.string.state_board_updated_at, time) else null
                val fieldCountSegment = pluralStringResource(Res.plurals.state_board_field_count, board.fields.size, board.fields.size)
                InfinityMetaLine(
                    segments = listOfNotNull(maintainedSegment, updatedSegment, fieldCountSegment),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            },
            actions = {
                var menu by remember { mutableStateOf(false) }
                Box {
                    InfinityIconButton(
                        onClick = { menu = true },
                        variant = InfinityIconButtonVariant.Ghost,
                        size = InfinityIconButtonSize.Standard,
                        contentDescription = stringResource(Res.string.state_board_more),
                        modifier = Modifier.size(48.dp).testTag(UiTags.CHAT_STATE_MENU),
                    ) {
                        Icon(Icons.Rounded.MoreVert, contentDescription = null)
                    }
                    InfinityDropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                        InfinityMenuItem(
                            text = { Text(stringResource(Res.string.state_remove), color = MaterialTheme.colorScheme.error) },
                            leadingIcon = { Icon(Icons.Rounded.DeleteOutline, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
                            onClick = { menu = false; onRemove() },
                            modifier = Modifier.heightIn(min = 48.dp).testTag(UiTags.CHAT_STATE_REMOVE),
                        )
                    }
                }
            },
        )
        HorizontalDivider(color = dividerColor)
        Column(
            Modifier.fillMaxWidth().weight(1f, fill = false).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            for (row in stateFieldRows(board.fields)) {
                Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    for (field in row) {
                        key(field.key) {
                            StateFieldCard(
                                field = field,
                                manual = field.key in manual,
                                recent = field.key !in manual && field.updatedAt > 0 && now - field.updatedAt in 0..STATE_FIELD_RECENT_MS,
                                isGenerating = isGenerating,
                                onEdit = { onEdit(field) },
                                modifier = Modifier.weight(1f).fillMaxHeight(),
                            )
                        }
                    }
                    if (row.size == 1 && (row[0].type == "number" || row[0].type == "meter")) Spacer(Modifier.weight(1f))
                }
            }
            if (error != null) {
                Text(error, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            }
        }
        HorizontalDivider(color = dividerColor)
        Text(
            text = stringResource(if (manual.isNotEmpty()) Res.string.state_board_manual_note else Res.string.state_board_edit_note),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
        )
    }
}

@Composable
private fun StateFieldCard(
    field: StateField,
    manual: Boolean,
    recent: Boolean,
    isGenerating: Boolean,
    onEdit: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val animations = rememberStreamAnimationsEnabled() == true
    var previous by remember(field.key) { mutableStateOf(field.value) }
    var flash by remember(field.key) { mutableStateOf(false) }
    LaunchedEffect(field.value, animations) {
        val changed = previous != field.value
        previous = field.value
        flash = changed && isGenerating && animations
        if (flash) { delay(700); flash = false }
    }
    val container by animateColorAsState(
        when {
            flash -> scheme.primaryContainer
            recent -> scheme.primaryContainer.copy(alpha = 0.45f).compositeOver(scheme.surfaceContainerHigh)
            else -> scheme.surfaceContainerHigh
        },
        animationSpec = if (animations) tween(180) else snap(), label = "state_field_card",
    )
    val editLabel = stringResource(Res.string.state_edit, field.label)
    Surface(
        shape = InfinityShapeTokens.Large,
        color = container,
        border = if (recent) BorderStroke(1.dp, scheme.primary.copy(alpha = 0.28f)) else null,
        modifier = modifier
            .clip(InfinityShapeTokens.Large)
            .clickable(role = Role.Button, onClickLabel = editLabel, onClick = onEdit)
            .testTag(UiTags.stateField(field.key)),
    ) {
        Box {
            Column(
                Modifier.fillMaxWidth().padding(start = 14.dp, end = 36.dp, top = 12.dp, bottom = 12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(field.label, style = MaterialTheme.typography.labelMedium, color = scheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                    if (field.type == "list" || field.type == "inventory") {
                        val itemCount = (field.value as? JsonArray)?.size ?: 0
                        Text("· $itemCount", style = MaterialTheme.typography.labelMedium, color = scheme.onSurfaceVariant)  // wrap-check: allow 紧跟字段名的单行计数
                    }
                    if (field.type == "clock") {
                        val clockInfo = parseStateClock(field.value)
                        when {
                            clockInfo?.isTriggered == true -> StateFieldTag(
                                stringResource(Res.string.state_clock_triggered),
                                scheme.errorContainer,
                                scheme.onErrorContainer,
                            )
                            clockInfo?.isCancelled == true -> StateFieldTag(
                                stringResource(Res.string.state_clock_cancelled),
                                scheme.surfaceContainerHighest,
                                scheme.onSurfaceVariant,
                            )
                        }
                    }
                    when {
                        manual -> StateFieldTag(stringResource(Res.string.state_board_tag_manual), MaterialTheme.infinityDomainColors.warningContainer, MaterialTheme.infinityDomainColors.onWarningContainer)
                        recent -> StateFieldTag(stringResource(Res.string.state_board_tag_recent), scheme.primaryContainer, scheme.onPrimaryContainer)
                    }
                }
                StateFieldValue(field)
            }
            Icon(
                Icons.Rounded.Edit,
                contentDescription = null,
                tint = scheme.onSurfaceVariant,
                modifier = Modifier.align(Alignment.TopEnd).padding(top = 12.dp, end = 12.dp).size(16.dp),
            )
        }
    }
}

@Composable
private fun StateFieldTag(text: String, container: Color, content: Color) {
    Surface(shape = InfinityShapeTokens.Small, color = container, contentColor = content) {
        Text(text, style = MaterialTheme.typography.labelSmall, maxLines = 1, softWrap = false, modifier = Modifier.padding(horizontal = 7.dp, vertical = 1.dp))
    }
}

@Composable
private fun StateFieldValue(field: StateField) {
    val scheme = MaterialTheme.colorScheme
    when (field.type) {
        "number", "meter" -> {
            val big = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.SemiBold, fontFeatureSettings = "tnum")
            val (main, suffix) = if (field.type == "meter") {
                val value = field.value.jsonObject
                value["current"]?.jsonPrimitive?.content.orEmpty() to listOfNotNull("/ ${value["max"]?.jsonPrimitive?.content.orEmpty()}", field.unit).joinToString(" ")
            } else (field.value as? JsonPrimitive)?.content.orEmpty() to field.unit.orEmpty()
            Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(main.ifEmpty { "—" }, style = big, color = scheme.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                if (suffix.isNotBlank()) Text(suffix, style = MaterialTheme.typography.labelLarge, color = scheme.onSurfaceVariant, maxLines = 1, softWrap = false, modifier = Modifier.padding(bottom = 3.dp))
            }
            if (field.type == "meter") {
                InfinityLinearProgressIndicator(
                    progress = { field.progress() },
                    modifier = Modifier.fillMaxWidth().height(6.dp),
                    trackColor = scheme.outlineVariant.copy(alpha = 0.45f),
                )
            }
        }
        "list" -> {
            val items = field.value.jsonArray
            if (items.isEmpty()) Text(stringResource(Res.string.state_board_empty_value), style = MaterialTheme.typography.bodyMedium, color = scheme.onSurfaceVariant)
            for (item in items) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(Modifier.padding(top = 7.dp).size(6.dp).background(scheme.tertiary, CircleShape))
                    Text(item.jsonPrimitive.content, style = MaterialTheme.typography.bodyMedium, color = scheme.onSurface)
                }
            }
        }
        "inventory" -> {
            val items = parseStateInventory(field.value)
            if (items.isEmpty()) {
                Text(
                    stringResource(Res.string.state_inventory_empty),
                    style = MaterialTheme.typography.bodyMedium,
                    color = scheme.onSurfaceVariant,
                )
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    for (item in items) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                                Text(
                                    text = item.name,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Medium,
                                    color = scheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                if (item.note.isNotEmpty()) {
                                    Text(
                                        text = item.note,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = scheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                            Surface(
                                shape = InfinityShapeTokens.Small,
                                color = scheme.primaryContainer.copy(alpha = 0.72f),
                                contentColor = scheme.onPrimaryContainer,
                            ) {
                                Text(
                                    text = "×${item.qty}",
                                    style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    softWrap = false,
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
        "clock" -> {
            val clock = parseStateClock(field.value)
            if (clock == null) {
                Text(stringResource(Res.string.state_board_empty_value), style = MaterialTheme.typography.bodyMedium, color = scheme.onSurfaceVariant)
            } else {
                val accent = when {
                    clock.isTriggered -> scheme.error
                    clock.isCancelled -> scheme.onSurfaceVariant
                    else -> scheme.primary
                }
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            imageVector = if (clock.isTriggered) Icons.Rounded.NotificationImportant else Icons.Rounded.Schedule,
                            contentDescription = null,
                            tint = accent,
                            modifier = Modifier.size(15.dp),
                        )
                        Text(
                            text = "${clock.currentText} / ${clock.maxText}",
                            style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
                            fontWeight = FontWeight.SemiBold,
                            color = accent,
                            maxLines = 1,
                            softWrap = false,
                        )
                        Spacer(Modifier.weight(1f))
                        if (!clock.deadline.isNullOrBlank()) {
                            StateFieldTag(clock.deadline, scheme.surfaceContainerHighest, scheme.onSurfaceVariant)
                        }
                    }
                    val maxInt = clock.max.toInt()
                    if (clock.max % 1.0 == 0.0 && maxInt in 1..12) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            for (idx in 0 until maxInt) {
                                val filled = idx < clock.current
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(6.dp)
                                        .clip(CircleShape)
                                        .background(if (filled) accent else scheme.outlineVariant.copy(alpha = 0.45f)),
                                )
                            }
                        }
                    } else {
                        InfinityLinearProgressIndicator(
                            progress = { clock.ratio },
                            modifier = Modifier.fillMaxWidth().height(6.dp),
                            color = accent,
                            trackColor = scheme.outlineVariant.copy(alpha = 0.45f),
                        )
                    }
                    if (!clock.onTrigger.isNullOrBlank()) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Bolt,
                                contentDescription = null,
                                tint = if (clock.isTriggered) scheme.error else scheme.onSurfaceVariant,
                                modifier = Modifier.size(12.dp),
                            )
                            Text(
                                text = clock.onTrigger,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (clock.isTriggered) scheme.error else scheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }
        else -> {
            val text = stateValueText(field.value, field.unit)
            Text(
                text.ifBlank { stringResource(Res.string.state_board_empty_value) },
                style = MaterialTheme.typography.bodyMedium,
                color = if (text.isBlank()) scheme.onSurfaceVariant else scheme.onSurface,
            )
        }
    }
}

@Composable
private fun StateFieldEditor(snapshot: StateBoardSnapshot, field: StateField, onDismiss: () -> Unit, onSave: suspend (Long, StateOperation) -> String?) {
    val initialClock = remember(field.key, field.value) { if (field.type == "clock") parseStateClock(field.value) else null }
    var text by remember(field.key) {
        mutableStateOf(
            when (field.type) {
                "meter" -> field.value.jsonObject.getValue("current").jsonPrimitive.content
                "clock" -> initialClock?.currentText ?: "0"
                else -> stateValueText(field.value)
            },
        )
    }
    var max by remember(field.key) {
        mutableStateOf(
            when (field.type) {
                "meter" -> field.value.jsonObject.getValue("max").jsonPrimitive.content
                "clock" -> initialClock?.maxText ?: "4"
                else -> ""
            },
        )
    }
    var clockStatus by remember(field.key) { mutableStateOf(initialClock?.status ?: "ACTIVE") }
    var clockDeadline by remember(field.key) { mutableStateOf(initialClock?.deadline.orEmpty()) }
    var clockOnTrigger by remember(field.key) { mutableStateOf(initialClock?.onTrigger.orEmpty()) }
    var items by remember(field.key) { mutableStateOf<List<String>>(if (field.type == "list") field.value.jsonArray.map { it.jsonPrimitive.content } else emptyList()) }
    var inventoryItems by remember(field.key) { mutableStateOf(if (field.type == "inventory") parseStateInventory(field.value) else emptyList()) }
    var error by remember { mutableStateOf<String?>(null) }
    var saving by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val invalidValue = stringResource(Res.string.state_invalid_value)
    InfinityConfirmDialog(
        modifier = Modifier.testTag(UiTags.CHAT_STATE_EDITOR),
        onDismissRequest = { if (!saving) onDismiss() },
        title = stringResource(Res.string.state_edit, field.label),
        message = "",
        confirmText = stringResource(Res.string.state_save),
        cancelText = stringResource(Res.string.state_cancel),
        onConfirm = confirm@{
            val operation = try {
                when (field.type) {
                    "inventory" -> stateInventoryFieldEdit(field, inventoryItems)
                    "clock" -> stateClockFieldEdit(field, text, max, clockStatus, clockDeadline, clockOnTrigger)
                    else -> stateFieldEdit(field, text, max, items)
                }
            } catch (_: IllegalArgumentException) {
                error = invalidValue
                return@confirm
            }
            saving = true
            scope.launch {
                try {
                    error = onSave(snapshot.revision, operation)
                    if (error == null) onDismiss()
                } finally { saving = false }
            }
        },
        // 保存中取消按钮原为禁用；统一对话框无禁用态，改为保存期间忽略点击。
        onCancel = onDismiss,
        cancelEnabled = !saving,
        confirmEnabled = !saving,
        confirmButtonModifier = Modifier.heightIn(min = 48.dp).testTag(UiTags.CHAT_STATE_SAVE),
        cancelButtonModifier = Modifier.heightIn(min = 48.dp),
        content = {
            Column(Modifier.heightIn(max = 380.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(InfinitySpacing.Small)) {
                when (field.type) {
                    "list" -> {
                        for (index in items.indices) {
                            val value = items[index]
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                InfinityTextField(
                                    value = value,
                                    onValueChange = { new -> items = items.toMutableList().also { it[index] = new.take(StateBoardEngine.MAX_ITEM_TEXT) } },
                                    modifier = Modifier.weight(1f),
                                    label = { Text(stringResource(Res.string.state_item, index + 1)) },
                                    enabled = !saving,
                                    textStyle = LocalTextStyle.current.forInput(),
                                )
                                InfinityIconButton(
                                    onClick = { items = items.filterIndexed { i, _ -> i != index } },
                                    enabled = !saving,
                                    variant = InfinityIconButtonVariant.Ghost,
                                    size = InfinityIconButtonSize.Standard,
                                    contentDescription = stringResource(Res.string.state_remove_item, index + 1),
                                    modifier = Modifier.size(48.dp),
                                ) {
                                    Icon(Icons.Rounded.Close, contentDescription = null)
                                }
                            }
                        }
                        InfinityPillButton(
                            text = stringResource(Res.string.state_add_item),
                            onClick = { items = items + "" },
                            enabled = !saving && items.size < StateBoardEngine.MAX_ITEMS,
                            icon = Icons.Rounded.Add,
                        )
                    }
                    "inventory" -> {
                        for (index in inventoryItems.indices) {
                            val item = inventoryItems[index]
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    InfinityTextField(
                                        value = item.name,
                                        onValueChange = { next ->
                                            inventoryItems = inventoryItems.toMutableList().also {
                                                it[index] = item.copy(name = next.take(StateBoardEngine.MAX_INVENTORY_NAME))
                                            }
                                        },
                                        modifier = Modifier.weight(1f),
                                        label = { Text(stringResource(Res.string.state_inventory_name_label)) },
                                        enabled = !saving,
                                        singleLine = true,
                                        textStyle = LocalTextStyle.current.forInput(),
                                    )
                                    InfinityTextField(
                                        value = item.qty,
                                        onValueChange = { next ->
                                            inventoryItems = inventoryItems.toMutableList().also {
                                                it[index] = item.copy(qty = next.take(16))
                                            }
                                        },
                                        modifier = Modifier.width(84.dp),
                                        label = { Text(stringResource(Res.string.state_inventory_qty_label)) },
                                        enabled = !saving,
                                        singleLine = true,
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                        textStyle = LocalTextStyle.current.forInput(),
                                    )
                                    InfinityIconButton(
                                        onClick = { inventoryItems = inventoryItems.filterIndexed { i, _ -> i != index } },
                                        enabled = !saving,
                                        variant = InfinityIconButtonVariant.Ghost,
                                        size = InfinityIconButtonSize.Standard,
                                        contentDescription = stringResource(Res.string.state_remove_item, index + 1),
                                        modifier = Modifier.size(48.dp),
                                    ) {
                                        Icon(Icons.Rounded.Close, contentDescription = null)
                                    }
                                }
                                InfinityTextField(
                                    value = item.note,
                                    onValueChange = { next ->
                                        inventoryItems = inventoryItems.toMutableList().also {
                                            it[index] = item.copy(note = next.take(StateBoardEngine.MAX_INVENTORY_NOTE))
                                        }
                                    },
                                    modifier = Modifier.fillMaxWidth(),
                                    label = { Text(stringResource(Res.string.state_inventory_note_label)) },
                                    enabled = !saving,
                                    singleLine = true,
                                    textStyle = LocalTextStyle.current.forInput(),
                                )
                            }
                        }
                        InfinityPillButton(
                            text = stringResource(Res.string.state_inventory_add),
                            onClick = { inventoryItems = inventoryItems + StateInventoryItem("", "1", "") },
                            enabled = !saving && inventoryItems.size < StateBoardEngine.MAX_INVENTORY_ITEMS,
                            icon = Icons.Rounded.Add,
                        )
                    }
                    "clock" -> {
                        InfinityTextField(
                            value = text,
                            onValueChange = { text = it.take(40) },
                            modifier = Modifier.testTag(UiTags.CHAT_STATE_VALUE),
                            enabled = !saving,
                            label = { Text(stringResource(Res.string.state_current)) },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            textStyle = LocalTextStyle.current.forInput(),
                        )
                        InfinityTextField(
                            value = max,
                            onValueChange = { max = it.take(40) },
                            enabled = !saving,
                            modifier = Modifier.testTag(UiTags.CHAT_STATE_MAX),
                            label = { Text(stringResource(Res.string.state_max)) },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            textStyle = LocalTextStyle.current.forInput(),
                        )
                        InfinitySegmentedControl(
                            segments = listOf(
                                InfinitySegment("ACTIVE", stringResource(Res.string.state_clock_active)),
                                InfinitySegment("TRIGGERED", stringResource(Res.string.state_clock_triggered)),
                                InfinitySegment("CANCELLED", stringResource(Res.string.state_clock_cancelled)),
                            ),
                            selected = clockStatus,
                            onSelect = { if (!saving) clockStatus = it },
                            compact = true,
                            fillWidth = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        InfinityTextField(
                            value = clockDeadline,
                            onValueChange = { clockDeadline = it.take(StateBoardEngine.MAX_CLOCK_DEADLINE) },
                            enabled = !saving,
                            label = { Text(stringResource(Res.string.state_clock_deadline_label)) },
                            singleLine = true,
                            textStyle = LocalTextStyle.current.forInput(),
                        )
                        InfinityTextField(
                            value = clockOnTrigger,
                            onValueChange = { clockOnTrigger = it.take(StateBoardEngine.MAX_CLOCK_ON_TRIGGER) },
                            enabled = !saving,
                            label = { Text(stringResource(Res.string.state_clock_on_trigger_label)) },
                            singleLine = true,
                            textStyle = LocalTextStyle.current.forInput(),
                        )
                    }
                    else -> {
                        InfinityTextField(
                            value = text,
                            onValueChange = { text = it.take(StateBoardEngine.MAX_TEXT) },
                            modifier = Modifier.testTag(UiTags.CHAT_STATE_VALUE),
                            enabled = !saving,
                            label = { Text(stringResource(if (field.type == "meter") Res.string.state_current else Res.string.state_value)) },
                            keyboardOptions = KeyboardOptions(keyboardType = if (field.type == "text") KeyboardType.Text else KeyboardType.Decimal),
                            singleLine = field.type != "text",
                            minLines = if (field.type == "text") 3 else 1,
                            textStyle = LocalTextStyle.current.forInput(),
                        )
                        if (field.type == "meter") {
                            InfinityTextField(
                                value = max,
                                onValueChange = { max = it.take(40) },
                                enabled = !saving,
                                modifier = Modifier.testTag(UiTags.CHAT_STATE_MAX),
                                label = { Text(stringResource(Res.string.state_max)) },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                singleLine = true,
                                textStyle = LocalTextStyle.current.forInput(),
                            )
                        }
                    }
                }
                val currentError = error
                if (currentError != null) {
                    Text(currentError, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
            }
        },
    )
}
