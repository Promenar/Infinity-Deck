package com.promenar.infinity.ui.files

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.CheckBox
import androidx.compose.material.icons.rounded.CheckBoxOutlineBlank
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.promenar.infinity.resources.Res
import com.promenar.infinity.resources.common_cd_collapse
import com.promenar.infinity.resources.common_cd_expand
import com.promenar.infinity.resources.desktop_tree_empty_dir
import com.promenar.infinity.ui.common.InfinityCircularProgressIndicator
import com.promenar.infinity.ui.common.network.rememberAnimationsEnabled
import com.promenar.infinity.ui.theme.InfinityMonospace
import com.promenar.infinity.ui.theme.InfinityMotion
import com.promenar.infinity.ui.theme.InfinitySpacing
import org.jetbrains.compose.resources.stringResource

/** 层级缩进、展开箭头、类型图标各自占槽。文件和目录共享名称起点，行尾状态只压缩名称可用宽度。 */
@Composable
internal fun RowScope.WorkspaceTreeLabel(
    row: WorkspaceTreeRow,
    widthDp: Int,
    selecting: Boolean,
    checked: Boolean,
    toggleLabel: String,
    onToggleSelection: () -> Unit,
) {
    val item = row.item
    val colors = MaterialTheme.colorScheme
    val duration = if (rememberAnimationsEnabled()) InfinityMotion.effectiveDurationShort else 0
    val indent = workspaceIndentDp(row.depth, widthDp)
    Spacer(Modifier.width(indent.dp))
    Box(Modifier.size(20.dp), contentAlignment = Alignment.Center) {
        if (item.isDirectory && !selecting) {
            val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
            val angle by animateFloatAsState(
                targetValue = if (!row.expanded) 0f else if (rtl) -90f else 90f,
                animationSpec = tween(duration),
                label = "workspace_tree_arrow",
            )
            if (row.loading) {
                InfinityCircularProgressIndicator(modifier = Modifier.size(13.dp), strokeWidth = 1.5.dp, color = colors.primary)
            } else {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                    contentDescription = stringResource(if (row.expanded) Res.string.common_cd_collapse else Res.string.common_cd_expand),
                    tint = colors.onSurfaceVariant,
                    modifier = Modifier.size(17.dp).graphicsLayer { rotationZ = angle },
                )
            }
        }
    }
    Box(
        modifier = Modifier.width(32.dp).height(InfinitySpacing.MinimumTouchTarget)
            .clip(CircleShape)
            .clickable(role = Role.Checkbox, onClickLabel = toggleLabel, onClick = onToggleSelection),
        contentAlignment = Alignment.Center,
    ) {
        Crossfade(targetState = selecting, animationSpec = tween(duration), label = "workspace_tree_icon") { active ->
            val kind = fileKindOf(item)
            Icon(
                imageVector = when {
                    active && checked -> Icons.Rounded.CheckBox
                    active -> Icons.Rounded.CheckBoxOutlineBlank
                    row.expanded -> Icons.Rounded.FolderOpen
                    else -> fileKindIcon(kind)
                },
                contentDescription = null,
                tint = when {
                    active && checked -> colors.primary
                    active -> colors.onSurfaceVariant
                    else -> fileKindColors(kind).second
                },
                modifier = Modifier.size(20.dp),
            )
        }
    }
    // 状态与名称共用可伸缩的一列，长状态不会抢占文件名的宽度。
    Column(Modifier.weight(1f).padding(end = 6.dp)) {
        Text(
            text = item.name,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = if (item.isDirectory) FontWeight.Medium else FontWeight.Normal,
            color = colors.onSurface,
            maxLines = 1,
            overflow = TextOverflow.MiddleEllipsis,
            modifier = Modifier.padding(start = 4.dp),
        )
        FileStatusBadge(item.knowledge)
    }
    val detail = when {
        item.knowledge?.rowStatus() != null -> null
        row.visibleChildCount == 0 && widthDp - indent >= 304 -> stringResource(Res.string.desktop_tree_empty_dir)
        item.isDirectory -> (row.visibleChildCount ?: item.childCount)?.toString()
        widthDp - indent >= 304 && item.sizeBytes >= 0 -> formatFileSize(item.sizeBytes)
        else -> null
    }
    if (detail != null) {
        Text(
            text = detail,
            style = MaterialTheme.typography.labelSmall.copy(fontFamily = InfinityMonospace, fontFeatureSettings = "tnum"),
            color = colors.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.widthIn(max = 68.dp).padding(end = 4.dp),
        )
    }
}
