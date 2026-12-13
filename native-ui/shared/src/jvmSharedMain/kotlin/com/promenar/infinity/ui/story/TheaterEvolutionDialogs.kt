package com.promenar.infinity.ui.story

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.CallSplit
import androidx.compose.material.icons.rounded.CheckCircleOutline
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.promenar.infinity.data.story.orchestration.StoryChapterBookmarkItem
import com.promenar.infinity.data.story.relation.STORY_RELATION_PLAYER_ID
import com.promenar.infinity.data.story.relation.StoryRelationEdge
import com.promenar.infinity.data.story.relation.StoryRelationKey
import com.promenar.infinity.data.story.relation.StoryRelationUpdate
import com.promenar.infinity.data.story.state.StoryStateFieldVisibility
import com.promenar.infinity.ui.common.InfinityButton
import com.promenar.infinity.ui.common.InfinityButtonSize
import com.promenar.infinity.ui.common.InfinityButtonVariant
import com.promenar.infinity.ui.common.InfinityConfirmDialog
import com.promenar.infinity.ui.common.InfinityFilterChip
import com.promenar.infinity.ui.common.InfinityIconButton
import com.promenar.infinity.ui.common.InfinityIconButtonSize
import com.promenar.infinity.ui.common.InfinityIconButtonVariant
import com.promenar.infinity.ui.common.InfinityModalSheet
import com.promenar.infinity.ui.common.InfinityPillButton
import com.promenar.infinity.ui.common.InfinityPillRow
import com.promenar.infinity.ui.common.InfinityPillTone
import com.promenar.infinity.ui.common.InfinitySheetHeight
import com.promenar.infinity.ui.common.InfinitySlider
import com.promenar.infinity.ui.common.InfinitySwitch
import com.promenar.infinity.ui.common.InfinityTextField
import com.promenar.infinity.ui.common.horizontalFadingEdges
import com.promenar.infinity.ui.theme.InfinityShapeTokens
import com.promenar.infinity.ui.theme.infinityDomainColors
import kotlin.math.roundToInt
import com.promenar.infinity.resources.Res
import com.promenar.infinity.resources.common_cancel
import com.promenar.infinity.resources.theater_action_delete
import com.promenar.infinity.resources.theater_action_save
import com.promenar.infinity.resources.theater_bookmarks_create_title
import com.promenar.infinity.resources.theater_bookmarks_edit_title
import com.promenar.infinity.resources.theater_bookmarks_name_label
import com.promenar.infinity.resources.theater_bookmarks_name_placeholder
import com.promenar.infinity.resources.theater_bookmarks_note_label
import com.promenar.infinity.resources.theater_bookmarks_note_placeholder
import com.promenar.infinity.resources.theater_bookmarks_restore_confirm
import com.promenar.infinity.resources.theater_bookmarks_restore_message
import com.promenar.infinity.resources.theater_bookmarks_restore_shared_hint
import com.promenar.infinity.resources.theater_bookmarks_restore_soft_hint
import com.promenar.infinity.resources.theater_bookmarks_restore_title
import com.promenar.infinity.resources.theater_clone_confirm
import com.promenar.infinity.resources.theater_clone_dialog_title
import com.promenar.infinity.resources.theater_clone_keep_portraits
import com.promenar.infinity.resources.theater_clone_keep_portraits_desc
import com.promenar.infinity.resources.theater_clone_title_label
import com.promenar.infinity.resources.theater_clone_title_suffix
import com.promenar.infinity.resources.theater_relations_attitude_label
import com.promenar.infinity.resources.theater_relations_edit_title
import com.promenar.infinity.resources.theater_relations_from_label
import com.promenar.infinity.resources.theater_relations_note_label
import com.promenar.infinity.resources.theater_relations_remove_btn
import com.promenar.infinity.resources.theater_relations_save_btn
import com.promenar.infinity.resources.theater_relations_tag_label
import com.promenar.infinity.resources.theater_relations_tag_placeholder
import com.promenar.infinity.resources.theater_relations_to_label
import com.promenar.infinity.resources.theater_relations_visibility_label
import com.promenar.infinity.resources.theater_reset_confirm
import com.promenar.infinity.resources.theater_reset_dialog_message
import com.promenar.infinity.resources.theater_reset_dialog_message_generic
import com.promenar.infinity.resources.theater_reset_dialog_title
import com.promenar.infinity.resources.theater_reset_draft_hint
import com.promenar.infinity.resources.theater_reset_keep_hint
import com.promenar.infinity.resources.theater_state_perm_actor
import com.promenar.infinity.resources.theater_state_perm_actor_player
import com.promenar.infinity.resources.theater_state_perm_gm
import com.promenar.infinity.resources.theater_state_perm_player
import com.promenar.infinity.resources.theater_state_perm_public
import org.jetbrains.compose.resources.stringResource

// ============================================================================================
// #7 章节存档点新建/编辑 & 一键软回滚确认弹窗
// ============================================================================================

@Composable
internal fun TheaterCreateOrEditBookmarkDialog(
    existing: StoryChapterBookmarkItem?,
    defaultTitle: String,
    onDismiss: () -> Unit,
    onSave: (title: String, note: String?) -> Unit,
    onDelete: (() -> Unit)? = null,
) {
    val isEdit = existing != null
    var title by remember(existing?.id, defaultTitle) {
        mutableStateOf(existing?.title ?: defaultTitle)
    }
    var note by remember(existing?.id) {
        mutableStateOf(existing?.note.orEmpty())
    }
    val trimmedTitle = title.trim()

    InfinityConfirmDialog(
        title = stringResource(
            if (isEdit) Res.string.theater_bookmarks_edit_title else Res.string.theater_bookmarks_create_title,
        ),
        message = "",
        confirmText = stringResource(Res.string.theater_action_save),
        cancelText = stringResource(Res.string.common_cancel),
        confirmEnabled = trimmedTitle.isNotEmpty(),
        onConfirm = {
            if (trimmedTitle.isNotEmpty()) {
                onSave(trimmedTitle, note.trim().takeIf(String::isNotEmpty))
            }
        },
        onCancel = onDismiss,
        content = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                InfinityTextField(
                    value = title,
                    onValueChange = { title = it.take(120) },
                    label = { Text(stringResource(Res.string.theater_bookmarks_name_label)) },
                    placeholder = {
                        Text(
                            stringResource(Res.string.theater_bookmarks_name_placeholder),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    },
                    singleLine = true,
                    compact = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                InfinityTextField(
                    value = note,
                    onValueChange = { note = it.take(1000) },
                    label = { Text(stringResource(Res.string.theater_bookmarks_note_label)) },
                    placeholder = {
                        Text(
                            stringResource(Res.string.theater_bookmarks_note_placeholder),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    },
                    singleLine = false,
                    maxLines = 3,
                    compact = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                if (isEdit && onDelete != null) {
                    InfinityButton(
                        text = stringResource(Res.string.theater_action_delete),
                        onClick = onDelete,
                        variant = InfinityButtonVariant.DestructiveSurface,
                        size = InfinityButtonSize.Compact,
                        icon = Icons.Rounded.DeleteOutline,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        },
    )
}

@Composable
internal fun TheaterRestoreBookmarkConfirmDialog(
    bookmark: StoryChapterBookmarkItem,
    palette: TheaterObsidianPalette,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val domain = MaterialTheme.infinityDomainColors

    InfinityConfirmDialog(
        title = stringResource(Res.string.theater_bookmarks_restore_title, bookmark.title),
        message = stringResource(Res.string.theater_bookmarks_restore_message),
        confirmText = stringResource(Res.string.theater_bookmarks_restore_confirm),
        cancelText = stringResource(Res.string.common_cancel),
        icon = Icons.Rounded.History,
        onConfirm = onConfirm,
        onCancel = onDismiss,
        content = {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = InfinityShapeTokens.Medium,
                color = palette.chip,
                border = BorderStroke(0.5.dp, palette.hairline),
            ) {
                Column(
                    modifier = Modifier.padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.CallSplit, contentDescription = null, tint = domain.success, modifier = Modifier.size(14.dp))
                        Text(
                            text = stringResource(Res.string.theater_bookmarks_restore_soft_hint),
                            style = MaterialTheme.typography.labelSmall,
                            color = scheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(Icons.Rounded.Info, contentDescription = null, tint = scheme.onSurfaceVariant, modifier = Modifier.size(14.dp))
                        Text(
                            text = stringResource(Res.string.theater_bookmarks_restore_shared_hint),
                            style = MaterialTheme.typography.labelSmall,
                            color = scheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        },
    )
}

// ============================================================================================
// #3 双向关系编辑底栏抽屉
// ============================================================================================

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun TheaterRelationEditorSheet(
    actors: List<TheaterRelationActorOption>,
    edges: List<StoryRelationEdge>,
    initialFromId: String,
    initialToId: String,
    isDirectorView: Boolean,
    palette: TheaterObsidianPalette,
    onDismiss: () -> Unit,
    onSave: (StoryRelationUpdate) -> Unit,
) {
    if (actors.size < 2) return
    val scheme = MaterialTheme.colorScheme
    val domain = MaterialTheme.infinityDomainColors

    var fromId by remember(initialFromId) {
        mutableStateOf(actors.firstOrNull { it.id == initialFromId }?.id ?: actors.first().id)
    }
    var toId by remember(initialToId, fromId) {
        mutableStateOf(
            actors.firstOrNull { it.id == initialToId && it.id != fromId }?.id
                ?: actors.first { it.id != fromId }.id,
        )
    }
    val existingEdge = remember(edges, fromId, toId) {
        edges.firstOrNull { it.fromId == fromId && it.toId == toId }
    }
    val legalVisibilities = remember(fromId, isDirectorView) {
        allowedRelationVisibilities(fromId, isDirectorView)
    }

    var label by remember(fromId, toId, existingEdge) { mutableStateOf(existingEdge?.label.orEmpty()) }
    var attitude by remember(fromId, toId, existingEdge) { mutableIntStateOf(existingEdge?.attitude ?: 0) }
    var note by remember(fromId, toId, existingEdge) { mutableStateOf(existingEdge?.note.orEmpty()) }
    var visibility by remember(fromId, toId, existingEdge, legalVisibilities) {
        mutableStateOf(
            existingEdge?.visibility?.takeIf { it in legalVisibilities } ?: legalVisibilities.first(),
        )
    }

    val attitudeTone = when {
        attitude >= 50 -> domain.success
        attitude >= 15 -> scheme.primary
        attitude <= -15 -> scheme.error
        else -> scheme.onSurfaceVariant
    }
    val fromActorName = actors.firstOrNull { it.id == fromId }?.name.orEmpty()

    InfinityModalSheet(
        onDismissRequest = onDismiss,
        height = InfinitySheetHeight.Content,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = stringResource(Res.string.theater_relations_edit_title),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = scheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                InfinityIconButton(
                    icon = Icons.Rounded.Close,
                    contentDescription = stringResource(Res.string.common_cancel),
                    onClick = onDismiss,
                    variant = InfinityIconButtonVariant.Ghost,
                    size = InfinityIconButtonSize.Compact,
                )
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                // 起点角色选择
                Text(
                    text = stringResource(Res.string.theater_relations_from_label),
                    style = MaterialTheme.typography.labelMedium,
                    color = scheme.onSurfaceVariant,
                )
                val fromScroll = rememberScrollState()
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalFadingEdges(fromScroll)
                        .horizontalScroll(fromScroll),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    actors.forEach { actor ->
                        InfinityFilterChip(
                            selected = actor.id == fromId,
                            onClick = {
                                fromId = actor.id
                                if (toId == actor.id) {
                                    toId = actors.first { it.id != actor.id }.id
                                }
                            },
                            label = { Text(actor.name, maxLines = 1, softWrap = false) },
                        )
                    }
                }

                // 目标角色选择
                Text(
                    text = stringResource(Res.string.theater_relations_to_label),
                    style = MaterialTheme.typography.labelMedium,
                    color = scheme.onSurfaceVariant,
                )
                val toScroll = rememberScrollState()
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalFadingEdges(toScroll)
                        .horizontalScroll(toScroll),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    actors.filter { it.id != fromId }.forEach { actor ->
                        InfinityFilterChip(
                            selected = actor.id == toId,
                            onClick = { toId = actor.id },
                            label = { Text(actor.name, maxLines = 1, softWrap = false) },
                        )
                    }
                }

                InfinityTextField(
                    value = label,
                    onValueChange = { label = it.take(80) },
                    label = { Text(stringResource(Res.string.theater_relations_tag_label)) },
                    placeholder = {
                        Text(
                            stringResource(Res.string.theater_relations_tag_placeholder),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    },
                    singleLine = true,
                    compact = true,
                    modifier = Modifier.fillMaxWidth(),
                )

                // 态度滑块 (-100..100)
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = InfinityShapeTokens.Medium,
                    color = palette.chip,
                    border = BorderStroke(0.5.dp, palette.hairline),
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = stringResource(Res.string.theater_relations_attitude_label),
                                style = MaterialTheme.typography.bodySmall,
                                color = scheme.onSurface,
                            )
                            Text(
                                text = formatAttitudeScore(attitude),
                                style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                                fontWeight = FontWeight.Bold,
                                color = attitudeTone,
                                maxLines = 1,
                                softWrap = false,
                            )
                        }
                        InfinitySlider(
                            value = attitude.toFloat(),
                            onValueChange = { attitude = it.roundToInt().coerceIn(-100, 100) },
                            valueRange = -100f..100f,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        TheaterBipolarAttitudeBar(score = attitude, tone = attitudeTone, trackColor = palette.hairline)
                    }
                }

                InfinityTextField(
                    value = note,
                    onValueChange = { note = it.take(500) },
                    label = { Text(stringResource(Res.string.theater_relations_note_label)) },
                    singleLine = false,
                    maxLines = 3,
                    compact = true,
                    modifier = Modifier.fillMaxWidth(),
                )

                Text(
                    text = stringResource(Res.string.theater_relations_visibility_label),
                    style = MaterialTheme.typography.labelMedium,
                    color = scheme.onSurfaceVariant,
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    legalVisibilities.forEach { vis ->
                        val visText = when (vis) {
                            StoryStateFieldVisibility.PUBLIC -> stringResource(Res.string.theater_state_perm_public)
                            StoryStateFieldVisibility.PLAYER_PRIVATE -> stringResource(Res.string.theater_state_perm_player)
                            StoryStateFieldVisibility.ACTOR_PLAYER -> stringResource(Res.string.theater_state_perm_actor_player, fromActorName)
                            StoryStateFieldVisibility.ACTOR_SECRET -> stringResource(Res.string.theater_state_perm_actor, fromActorName)
                            StoryStateFieldVisibility.GM_ONLY -> stringResource(Res.string.theater_state_perm_gm)
                        }
                        InfinityFilterChip(
                            selected = visibility == vis,
                            onClick = { visibility = vis },
                            label = { Text(visText, maxLines = 1, softWrap = false) },
                        )
                    }
                }
            }

            InfinityPillRow(modifier = Modifier.fillMaxWidth()) {
                if (existingEdge != null) {
                    InfinityPillButton(
                        text = stringResource(Res.string.theater_relations_remove_btn),
                        onClick = {
                            onSave(StoryRelationUpdate(remove = listOf(StoryRelationKey(fromId, toId))))
                        },
                        tone = InfinityPillTone.DESTRUCTIVE,
                    )
                }
                InfinityPillButton(
                    text = stringResource(Res.string.common_cancel),
                    onClick = onDismiss,
                    tone = InfinityPillTone.NEUTRAL,
                )
                InfinityPillButton(
                    text = stringResource(Res.string.theater_relations_save_btn),
                    onClick = {
                        val trimmedLabel = label.trim()
                        if (trimmedLabel.isNotEmpty()) {
                            onSave(
                                StoryRelationUpdate(
                                    upsert = listOf(
                                        StoryRelationEdge(
                                            fromId = fromId,
                                            toId = toId,
                                            label = trimmedLabel,
                                            attitude = attitude.coerceIn(-100, 100),
                                            note = note.trim().takeIf(String::isNotEmpty),
                                            visibility = visibility,
                                        ),
                                    ),
                                ),
                            )
                        }
                    },
                    enabled = label.trim().isNotEmpty() && fromId != toId,
                    tone = InfinityPillTone.PRIMARY,
                )
            }
        }
    }
}

// ============================================================================================
// #8 克隆为新草稿弹窗 & 重置回开场草稿强确认弹窗
// ============================================================================================

@Composable
internal fun TheaterCloneRoomDialog(
    sourceTitle: String,
    palette: TheaterObsidianPalette,
    onDismiss: () -> Unit,
    onConfirm: (newTitle: String, includePortraitOverrides: Boolean) -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val defaultSuffix = stringResource(Res.string.theater_clone_title_suffix)
    var title by remember(sourceTitle, defaultSuffix) {
        mutableStateOf((sourceTitle.take(100) + defaultSuffix).take(120))
    }
    var keepPortraits by remember(sourceTitle) { mutableStateOf(true) }
    val trimmedTitle = title.trim()

    InfinityConfirmDialog(
        title = stringResource(Res.string.theater_clone_dialog_title),
        message = "",
        confirmText = stringResource(Res.string.theater_clone_confirm),
        cancelText = stringResource(Res.string.common_cancel),
        icon = Icons.Rounded.ContentCopy,
        confirmEnabled = trimmedTitle.isNotEmpty(),
        onConfirm = {
            if (trimmedTitle.isNotEmpty()) {
                onConfirm(trimmedTitle, keepPortraits)
            }
        },
        onCancel = onDismiss,
        content = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                InfinityTextField(
                    value = title,
                    onValueChange = { title = it.take(120) },
                    label = { Text(stringResource(Res.string.theater_clone_title_label)) },
                    singleLine = true,
                    compact = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = InfinityShapeTokens.Medium,
                    color = palette.chip,
                    border = BorderStroke(0.5.dp, palette.hairline),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = stringResource(Res.string.theater_clone_keep_portraits),
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Medium,
                                color = scheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = stringResource(Res.string.theater_clone_keep_portraits_desc),
                                style = MaterialTheme.typography.labelSmall,
                                color = scheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        InfinitySwitch(checked = keepPortraits, onCheckedChange = { keepPortraits = it })
                    }
                }
            }
        },
    )
}

@Composable
internal fun TheaterResetRoomConfirmDialog(
    turnCount: Int,
    palette: TheaterObsidianPalette,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val domain = MaterialTheme.infinityDomainColors

    InfinityConfirmDialog(
        title = stringResource(Res.string.theater_reset_dialog_title),
        message = if (turnCount > 0) {
            stringResource(Res.string.theater_reset_dialog_message, turnCount)
        } else {
            stringResource(Res.string.theater_reset_dialog_message_generic)
        },
        confirmText = stringResource(Res.string.theater_reset_confirm),
        cancelText = stringResource(Res.string.common_cancel),
        isDestructive = true,
        icon = Icons.Rounded.RestartAlt,
        onConfirm = onConfirm,
        onCancel = onDismiss,
        content = {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = InfinityShapeTokens.Medium,
                color = palette.chip,
                contentColor = scheme.onSurface,
                border = BorderStroke(0.5.dp, palette.hairline),
            ) {
                Column(
                    modifier = Modifier.padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(Icons.Rounded.CheckCircleOutline, contentDescription = null, tint = domain.success, modifier = Modifier.size(14.dp))
                        Text(
                            text = stringResource(Res.string.theater_reset_keep_hint),
                            style = MaterialTheme.typography.labelSmall,
                            color = scheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(Icons.Rounded.Restore, contentDescription = null, tint = scheme.primary, modifier = Modifier.size(14.dp))
                        Text(
                            text = stringResource(Res.string.theater_reset_draft_hint),
                            style = MaterialTheme.typography.labelSmall,
                            color = scheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        },
    )
}
