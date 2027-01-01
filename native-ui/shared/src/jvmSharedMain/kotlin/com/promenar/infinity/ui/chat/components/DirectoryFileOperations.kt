package com.promenar.infinity.ui.chat.components

import androidx.compose.foundation.layout.Box
import com.promenar.infinity.ui.common.floatingBatchSurface
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.DriveFileMove
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DriveFileRenameOutline
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.promenar.infinity.resources.Res
import com.promenar.infinity.resources.common_btn_cancel
import com.promenar.infinity.resources.directory_action_copy
import com.promenar.infinity.resources.directory_action_delete
import com.promenar.infinity.resources.directory_action_move
import com.promenar.infinity.resources.directory_action_rename
import com.promenar.infinity.resources.directory_clipboard_copy
import com.promenar.infinity.resources.directory_clipboard_cut
import com.promenar.infinity.resources.directory_paste_here
import com.promenar.infinity.resources.directory_selected_count
import com.promenar.infinity.ui.common.InfinityButton
import com.promenar.infinity.ui.common.InfinityButtonSize
import com.promenar.infinity.ui.common.InfinityButtonVariant
import com.promenar.infinity.ui.common.InfinityIconButton
import com.promenar.infinity.ui.common.InfinityIconButtonSize
import com.promenar.infinity.ui.common.InfinityIconButtonVariant
import com.promenar.infinity.ui.common.InfinityScrollingLine
import com.promenar.infinity.ui.theme.InfinitySpacing
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/**
 * 选择期间的底部操作栏；重命名只对单个条目可用，[onCopy] 为 null 的来源不显示复制。
 *
 * 各来源在 [topActions]（计数行右侧，如全选、权限）与 [extraActions]（删除前，如压缩、在终端打开）补充自身能力。
 */
@Composable
internal fun DirectorySelectionBar(
    count: Int,
    busy: Boolean,
    onCopy: (() -> Unit)?,
    onMove: () -> Unit,
    onRename: () -> Unit,
    onDelete: () -> Unit,
    onClear: () -> Unit,
    modifier: Modifier = Modifier,
    topActions: @Composable RowScope.() -> Unit = {},
    extraActions: @Composable RowScope.() -> Unit = {},
) = Box(modifier.fillMaxWidth().floatingBatchSurface()) {
    Column(Modifier.padding(vertical = InfinitySpacing.XSmall)) {
        Row(Modifier.fillMaxWidth().padding(start = InfinitySpacing.Large, end = InfinitySpacing.XSmall), verticalAlignment = Alignment.CenterVertically) {
            InfinityScrollingLine(Modifier.weight(1f)) {
                Text(
                    pluralStringResource(Res.plurals.directory_selected_count, count, count),
                    color = MaterialTheme.colorScheme.primary,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                )
            }
            topActions()
            InfinityIconButton(
                onClick = onClear,
                variant = InfinityIconButtonVariant.Ghost,
                size = InfinityIconButtonSize.Standard,
                contentDescription = stringResource(Res.string.common_btn_cancel),
                modifier = Modifier.testTag("directory_selection_clear"),
            ) {
                Icon(Icons.Rounded.Close, contentDescription = null)
            }
        }
        Row(
            Modifier.fillMaxWidth().padding(horizontal = InfinitySpacing.Small),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            if (onCopy != null) DirectorySelectionAction(Icons.Rounded.ContentCopy, Res.string.directory_action_copy, !busy, onCopy, "directory_action_copy")
            DirectorySelectionAction(Icons.AutoMirrored.Rounded.DriveFileMove, Res.string.directory_action_move, !busy, onMove, "directory_action_move")
            DirectorySelectionAction(Icons.Rounded.DriveFileRenameOutline, Res.string.directory_action_rename, !busy && count == 1, onRename, "directory_action_rename")
            extraActions()
            DirectorySelectionAction(Icons.Rounded.DeleteOutline, Res.string.directory_action_delete, !busy, onDelete, "directory_action_delete", danger = true)
        }
    }
}

/** 选择栏中的一项操作：各项等宽，单行标签不参差折行。 */
@Composable
internal fun RowScope.DirectorySelectionAction(
    icon: ImageVector,
    label: StringResource,
    enabled: Boolean,
    onClick: () -> Unit,
    tag: String,
    danger: Boolean = false,
) = DirectorySelectionActionButton(
    icon = icon,
    labelText = stringResource(label),
    enabled = enabled,
    onClick = onClick,
    tag = tag,
    danger = danger,
)

@Composable
internal fun RowScope.DirectorySelectionActionButton(
    icon: ImageVector,
    labelText: String,
    enabled: Boolean,
    onClick: () -> Unit,
    tag: String,
    danger: Boolean = false,
) {
    InfinityButton(
        onClick = onClick,
        variant = if (danger) InfinityButtonVariant.DestructiveSurface else InfinityButtonVariant.Subtle,
        size = InfinityButtonSize.Compact,
        enabled = enabled,
        contentPadding = PaddingValues(horizontal = 4.dp, vertical = 6.dp),
        modifier = Modifier.weight(1f).heightIn(min = 52.dp).testTag(tag),
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(icon, null, modifier = Modifier.size(18.dp))
            Text(
                labelText,
                style = MaterialTheme.typography.labelMedium,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/** 剪贴板中有条目时的粘贴栏；目标是被剪切条目本身、其子目录或原目录时不能粘贴。 */
@Composable
internal fun DirectoryPasteBar(
    clipboard: DirectoryClipboard,
    canPaste: Boolean,
    busy: Boolean,
    onPaste: () -> Unit,
    onCancel: () -> Unit,
) = Surface(color = MaterialTheme.colorScheme.surfaceContainerHigh, shape = MaterialTheme.shapes.large, modifier = Modifier.fillMaxWidth()) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = InfinitySpacing.Large, end = InfinitySpacing.XSmall, top = InfinitySpacing.XSmall, bottom = InfinitySpacing.XSmall),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(InfinitySpacing.Small),
    ) {
        Text(
            pluralStringResource(
                if (clipboard.cut) Res.plurals.directory_clipboard_cut else Res.plurals.directory_clipboard_copy,
                clipboard.paths.size,
                clipboard.paths.size,
            ),
            style = MaterialTheme.typography.bodyMedium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        InfinityButton(
            text = stringResource(Res.string.directory_paste_here),
            onClick = onPaste,
            variant = InfinityButtonVariant.Primary,
            size = InfinityButtonSize.Compact,
            enabled = canPaste && !busy,
            icon = Icons.Rounded.ContentPaste,
            modifier = Modifier.testTag("directory_paste"),
        )
        InfinityIconButton(
            onClick = onCancel,
            enabled = !busy,
            variant = InfinityIconButtonVariant.Ghost,
            size = InfinityIconButtonSize.Compact,
            contentDescription = stringResource(Res.string.common_btn_cancel),
        ) {
            Icon(Icons.Rounded.Close, contentDescription = null, modifier = Modifier.size(18.dp))
        }
    }
}
