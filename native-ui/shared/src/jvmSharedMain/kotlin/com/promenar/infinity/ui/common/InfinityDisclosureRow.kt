package com.promenar.infinity.ui.common

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.promenar.infinity.resources.Res
import com.promenar.infinity.resources.shared_btn_retry
import com.promenar.infinity.ui.theme.InfinityMotion
import org.jetbrains.compose.resources.stringResource

/**
 * 展开/收起折叠行：次要色文字后跟方向箭头，整行可点，触控高度 48dp。
 * 只用于切换内容的展开状态，不用于执行操作；执行操作用 [InfinityPillButton]。
 */
@Composable
fun InfinityDisclosureRow(
    text: String,
    expanded: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val color = MaterialTheme.colorScheme.onSurfaceVariant
    val rotation by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        animationSpec = tween(InfinityMotion.DurationShort),
        label = "disclosure_chevron",
    )
    Row(
        modifier = modifier
            .heightIn(min = 48.dp)
            .clickable(role = Role.Button, onClick = onClick),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(
            text,
            style = MaterialTheme.typography.labelLarge,
            color = color,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false),
        )
        Icon(
            Icons.Rounded.KeyboardArrowDown,
            contentDescription = null,
            tint = color,
            modifier = Modifier.size(20.dp).rotate(rotation),
        )
    }
}

/** 错误或空状态居中的“重试”：紧凑微边扁平按钮配刷新图标，全应用统一。 */
@Composable
fun InfinityRetryButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    text: String = stringResource(Res.string.shared_btn_retry),
    enabled: Boolean = true,
) {
    InfinityButton(
        text = text,
        onClick = onClick,
        modifier = modifier,
        variant = InfinityButtonVariant.Surface,
        size = InfinityButtonSize.Compact,
        icon = Icons.Rounded.Refresh,
        enabled = enabled,
    )
}
