package com.promenar.infinity.ui.common

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** 首页标题与入口共享同一横向基线，标题本身不参与选中底面的测量。 */
@Composable
internal fun HomeNavigationGroup(
    title: String,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(modifier) {
        HomeSectionLabel(title)
        Column(Modifier.fillMaxWidth().padding(horizontal = 12.dp), content = content)
    }
}

/** 浮澜首页入口。外侧留白由列表负责，菜单与状态标记沿用各业务的真实数据和锚点。 */
@Composable
internal fun HomeNavigationRow(
    icon: ImageVector,
    title: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    selected: Boolean = false,
    showChevron: Boolean = false,
    enabled: Boolean = true,
    accent: Boolean = false,
    statusDotColor: Color? = null,
    role: Role = Role.Button,
    onLongClick: (() -> Unit)? = null,
    trailingContent: (@Composable () -> Unit)? = null,
) {
    val scheme = MaterialTheme.colorScheme
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val hovered by source.collectIsHoveredAsState()
    val focused by source.collectIsFocusedAsState()
    val motion = homeMotionEnabled()
    val over =
        animateFloatAsState(
            if (pressed) 1f else if (hovered || focused) .54f else 0f,
            tween(if (motion) 130 else 0),
            label = "首页入口指向",
        )
    Row(
        modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp)
            .floatingSelection(selected)
            .graphicsLayer {
                alpha = if (enabled) 1f else .38f
                scaleX = 1f - .008f * over.value
                scaleY = scaleX
            }
            .clip(RoundedCornerShape(15.dp))
            .drawWithContent {
                if (over.value > 0f) drawRect(scheme.primary.copy(.095f * over.value))
                drawContent()
            }
            .semantics { if (selected || role == Role.Tab) this.selected = selected }
            .infinityContextClickable(
                interactionSource = source,
                indication = null,
                role = role,
                enabled = enabled,
                onLongClick = onLongClick,
                onClick = onClick,
            )
            .heightIn(min = 52.dp)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            Modifier.size(32.dp).background(scheme.onSurface.copy(.049f), CircleShape),
            Alignment.Center,
        ) {
            Icon(
                icon,
                null,
                Modifier.size(19.dp),
                tint = if (selected || accent) scheme.primary else scheme.onSurfaceVariant,
            )
            if (statusDotColor != null) {
                Box(
                    Modifier.align(Alignment.BottomEnd)
                        .size(9.dp)
                        .background(scheme.surface, CircleShape)
                        .padding(1.5.dp)
                        .background(statusDotColor, CircleShape)
                )
            }
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                title,
                color = if (selected || accent) scheme.primary else scheme.onSurface,
                fontSize = 14.sp,
                lineHeight = 19.sp,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    subtitle,
                    color = scheme.onSurfaceVariant,
                    fontSize = 11.5.sp,
                    lineHeight = 16.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        trailingContent?.invoke()
        if (showChevron)
            Icon(
                Icons.Rounded.ChevronRight,
                null,
                Modifier.size(18.dp),
                tint = scheme.onSurfaceVariant.copy(.65f),
            )
    }
}
