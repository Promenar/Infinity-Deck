package com.promenar.infinity.ui.preview

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.LibraryBooks
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.FolderSpecial
import androidx.compose.material.icons.rounded.RadioButtonChecked
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.promenar.infinity.ui.common.InfinityConfirmDialogCard
import com.promenar.infinity.ui.common.InfinityMetaLine
import com.promenar.infinity.ui.common.InfinityScrollingLine
import com.promenar.infinity.ui.theme.InfinityColorSource
import com.promenar.infinity.ui.theme.InfinityShapeTokens
import com.promenar.infinity.ui.theme.InfinitySpacing
import com.promenar.infinity.ui.theme.InfinityTheme
import com.promenar.infinity.ui.theme.InfinityThemeMode
import com.promenar.infinity.ui.theme.InfinityThemePreferences

/**
 * 隔离高保真原型：修复删除会话弹窗在窄屏（351dp Find N5 外屏实测 Dialog 宽度约 272dp）下
 * 选项副标题折出孤字双行、三张同级选项卡高度不齐的缺陷。
 *
 * 原型版本：delete-session-dialog-v2
 */
@Preview(name = "01 N5外屏351dp 深中 选中删除态", widthDp = 351, heightDp = 640, locale = "zh-rCN")
@Composable
fun DeleteSessionProto_01_OuterDarkZhDestructive() {
    ProtoHost(mode = InfinityThemeMode.DARK, dialogWidth = 303.dp) {
        ProtoDeleteDialogCard(
            title = "删除会话？",
            summarySegments = listOf("本会话文件夹里有 4 个文件", "4.4 MB"),
            options = listOf(
                ProtoOption(
                    selected = false,
                    icon = Icons.AutoMirrored.Rounded.LibraryBooks,
                    title = "归档进知识库",
                    segments = listOf("自动备份", "AI 可搜"),
                    destructive = false,
                ),
                ProtoOption(
                    selected = false,
                    icon = Icons.Rounded.FolderSpecial,
                    title = "转为项目空间",
                    segments = listOf("直连新对话", "不入备份"),
                    destructive = false,
                ),
                ProtoOption(
                    selected = true,
                    icon = Icons.Rounded.DeleteOutline,
                    title = "一并删除文件",
                    segments = listOf("永久清除", "无法撤销"),
                    destructive = true,
                ),
            ),
            cancelText = "取消",
            confirmText = "删除",
        )
    }
}

@Preview(name = "02 N5外屏351dp 深中 1.3x大字", widthDp = 351, heightDp = 680, locale = "zh-rCN", fontScale = 1.3f)
@Composable
fun DeleteSessionProto_02_OuterDarkZhLargeFont() {
    ProtoHost(mode = InfinityThemeMode.DARK, dialogWidth = 303.dp) {
        ProtoDeleteDialogCard(
            title = "删除会话？",
            summarySegments = listOf("本会话文件夹里有 4 个文件", "4.4 MB"),
            options = listOf(
                ProtoOption(
                    selected = true,
                    icon = Icons.AutoMirrored.Rounded.LibraryBooks,
                    title = "归档进知识库",
                    segments = listOf("自动备份", "AI 可搜"),
                    destructive = false,
                ),
                ProtoOption(
                    selected = false,
                    icon = Icons.Rounded.FolderSpecial,
                    title = "转为项目空间",
                    segments = listOf("直连新对话", "不入备份"),
                    destructive = false,
                ),
                ProtoOption(
                    selected = false,
                    icon = Icons.Rounded.DeleteOutline,
                    title = "一并删除文件",
                    segments = listOf("永久清除", "无法撤销"),
                    destructive = true,
                ),
            ),
            cancelText = "取消",
            confirmText = "删除",
        )
    }
}

@Preview(name = "03 浅英360dp 1.3x大字", widthDp = 360, heightDp = 680, locale = "en", fontScale = 1.3f)
@Composable
fun DeleteSessionProto_03_LightEnLargeFont() {
    ProtoHost(mode = InfinityThemeMode.LIGHT, dialogWidth = 312.dp) {
        ProtoDeleteDialogCard(
            title = "Delete chat?",
            summarySegments = listOf("12 files in this chat folder", "3.5 MB"),
            options = listOf(
                ProtoOption(
                    selected = true,
                    icon = Icons.AutoMirrored.Rounded.LibraryBooks,
                    title = "Archive to Knowledge",
                    segments = listOf("Auto-backed up", "AI searchable"),
                    destructive = false,
                ),
                ProtoOption(
                    selected = false,
                    icon = Icons.Rounded.FolderSpecial,
                    title = "Promote to Project",
                    segments = listOf("Start new chats", "Not backed up"),
                    destructive = false,
                ),
                ProtoOption(
                    selected = false,
                    icon = Icons.Rounded.DeleteOutline,
                    title = "Delete files too",
                    segments = listOf("Permanent erase", "Cannot undo"),
                    destructive = true,
                ),
            ),
            cancelText = "Cancel",
            confirmText = "Delete",
        )
    }
}

private data class ProtoOption(
    val selected: Boolean,
    val icon: ImageVector,
    val title: String,
    val segments: List<String>,
    val destructive: Boolean,
)

@Composable
private fun ProtoHost(
    mode: InfinityThemeMode,
    dialogWidth: Dp,
    content: @Composable () -> Unit,
) {
    InfinityTheme(
        preferences = InfinityThemePreferences(
            mode = mode,
            colorSource = InfinityColorSource.INFINITY,
        ),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(if (mode == InfinityThemeMode.DARK) Color(0xFF06070A) else Color(0xFFE7ECF2)),
            contentAlignment = Alignment.Center,
        ) {
            Box(modifier = Modifier.width(dialogWidth)) {
                content()
            }
        }
    }
}

@Composable
private fun ProtoDeleteDialogCard(
    title: String,
    summarySegments: List<String>,
    options: List<ProtoOption>,
    cancelText: String,
    confirmText: String,
) {
    InfinityConfirmDialogCard(
        title = title,
        message = "",
        messageSegments = summarySegments,
        confirmText = confirmText,
        cancelText = cancelText,
        onConfirm = {},
        onCancel = {},
        isDestructive = true,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .selectableGroup(),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            options.forEach { option ->
                ProtoRetentionOptionCard(option)
            }
        }
    }
}

@Composable
private fun ProtoRetentionOptionCard(option: ProtoOption) {
    val scheme = MaterialTheme.colorScheme
    val accent = if (option.destructive) scheme.error else scheme.primary
    val containerColor = when {
        option.selected && option.destructive -> scheme.errorContainer.copy(alpha = 0.28f)
        option.selected -> scheme.primaryContainer.copy(alpha = 0.28f)
        else -> scheme.surfaceContainerLow
    }
    val borderColor = if (option.selected) accent else scheme.outlineVariant.copy(alpha = 0.6f)
    Surface(
        shape = InfinityShapeTokens.Field,
        color = containerColor,
        border = BorderStroke(if (option.selected) 1.dp else 0.5.dp, borderColor),
        modifier = Modifier
            .fillMaxWidth()
            .selectable(selected = option.selected, onClick = {}, role = Role.RadioButton),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = InfinitySpacing.MinimumTouchTarget)
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(
                        imageVector = option.icon,
                        contentDescription = null,
                        tint = if (option.selected || option.destructive) accent else scheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp),
                    )
                    InfinityScrollingLine(modifier = Modifier.weight(1f)) {
                        Text(
                            text = option.title,
                            style = MaterialTheme.typography.titleSmall,
                            color = if (option.destructive && option.selected) scheme.error else scheme.onSurface,
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                }
                InfinityScrollingLine(modifier = Modifier.fillMaxWidth()) {
                    InfinityMetaLine(
                        segments = option.segments,
                        style = MaterialTheme.typography.bodySmall,
                        color = scheme.onSurfaceVariant,
                        maxLines = 1,
                    )
                }
            }
            Icon(
                imageVector = if (option.selected) Icons.Rounded.RadioButtonChecked else Icons.Rounded.RadioButtonUnchecked,
                contentDescription = null,
                tint = if (option.selected) accent else scheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}
