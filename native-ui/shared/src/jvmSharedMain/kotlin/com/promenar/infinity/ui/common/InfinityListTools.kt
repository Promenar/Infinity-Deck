package com.promenar.infinity.ui.common

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.promenar.infinity.ui.theme.LocalDesktopReduceMotion
import com.promenar.infinity.ui.theme.InfinityMotion
import com.promenar.infinity.ui.theme.InfinityShapeTokens

/** 经纬筛选与排序共用浅底，分隔数据摘要与操作。宿主保留原有热区和滚动方式。 */
@Composable
internal fun Modifier.sequenceFilterSurface(): Modifier =
    clip(InfinityShapeTokens.Small).background(MaterialTheme.colorScheme.primary.copy(alpha = .05f))

@Composable
internal fun FilterActionDivider() {
    Spacer(Modifier.width(1.dp).height(15.dp).background(MaterialTheme.colorScheme.outlineVariant))
}

/** 浮澜多选工具面。条目勾选各自独立，不能共用单选列表的浮动焦点。 */
@Composable
internal fun Modifier.floatingBatchSurface(): Modifier {
    val colors = MaterialTheme.colorScheme
    val shape = InfinityShapeTokens.ListGroup
    return clip(shape)
        .background(colors.surfaceContainerLowest)
        .border(.6.dp, colors.outlineVariant.copy(alpha = .45f), shape)
}

/** 勾选语义保留在宿主整行，图标本身不另设点击目标。 */
@Composable
internal fun FloatingBatchMark(checked: Boolean, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    Crossfade(
        targetState = checked,
        animationSpec = tween(if (LocalDesktopReduceMotion.current) 0 else InfinityMotion.DurationShort),
        modifier = modifier.size(20.dp),
        label = "多选标记",
    ) { active ->
        Icon(
            imageVector = if (active) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
            contentDescription = null,
            tint = if (active) colors.primary else colors.outline,
            modifier = Modifier.size(20.dp),
        )
    }
}
