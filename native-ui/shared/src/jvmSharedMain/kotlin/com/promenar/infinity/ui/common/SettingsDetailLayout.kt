package com.promenar.infinity.ui.common

import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.promenar.infinity.ui.theme.InfinitySpacing
import kotlin.math.roundToInt

/** 页头和列表共用的额外留白，基础边距由各页自身负责。 */
internal data class SettingsDetailInsets(val start: Dp, val end: Dp)

internal fun settingsDetailInsets(
    availableWidth: Dp,
    maxContentWidth: Dp,
    desktopRoot: Boolean,
): SettingsDetailInsets {
    if (!desktopRoot || maxContentWidth != InfinitySpacing.SettingsMaxWidth) {
        val symmetric = settingsCenteredExtraHorizontalPadding(availableWidth, maxContentWidth)
        return SettingsDetailInsets(symmetric, symmetric)
    }
    val edge = InfinitySpacing.ScreenHorizontal
    val usable = (availableWidth - edge * 2).coerceAtLeast(0.dp)
    // 先缓慢增加两侧留白，宽屏在 1040dp 稳定，超宽屏最多再放宽 40dp。
    val reserve = ((usable - maxContentWidth) * .22f).coerceIn(0.dp, 100.dp)
    val extension = ((availableWidth - 1500.dp) * .1f).coerceIn(0.dp, 40.dp)
    val body = minOf(usable - reserve, 1040.dp + extension)
    val free = availableWidth - body
    // 从对称边距平滑过渡到 4:6，始终为右侧控件保留足够空间。
    val progress = ((free - edge * 2) / 96.dp).coerceIn(0f, 1f)
    val start = free * (.5f - .1f * progress)
    return SettingsDetailInsets((start - edge).coerceAtLeast(0.dp), (free - start - edge).coerceAtLeast(0.dp))
}

/** 同一详情栏中的组共享实际顶栏下沿坐标。只有布局阶段读取它。 */
internal class SettingsSectionAnchor {
    val topPx = mutableFloatStateOf(0f)
}

internal val LocalSettingsSectionAnchor = compositionLocalOf<SettingsSectionAnchor?> { null }

internal fun sectionTitleOffset(y: Float, top: Float, groupHeight: Int, titleHeight: Int): Int =
    (top - y).roundToInt().coerceIn(0, (groupHeight - titleHeight).coerceAtLeast(0))

internal fun Modifier.followSettingsSection(anchor: SettingsSectionAnchor?): Modifier {
    if (anchor == null) return this
    return layout { measurable, constraints ->
        val title = measurable.measure(constraints)
        layout(title.width, title.height) {
            val position = coordinates
            val offset = if (position == null) 0 else sectionTitleOffset(
                position.positionInRoot().y,
                anchor.topPx.floatValue,
                position.parentLayoutCoordinates?.size?.height ?: title.height,
                title.height,
            )
            title.placeRelative(0, offset)
        }
    }
}
