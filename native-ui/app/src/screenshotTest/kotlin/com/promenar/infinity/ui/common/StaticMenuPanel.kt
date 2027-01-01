package com.promenar.infinity.ui.common

import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.heightIn
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** 截图不创建独立弹窗，直接渲染正式菜单表面和行。 */
@Composable
fun StaticMenuPanel(modifier: Modifier = Modifier, minWidth: Dp = 240.dp, content: @Composable ColumnScope.() -> Unit) {
    val bounds = rememberInfinityPopoverBounds()
    val height = with(LocalDensity.current) { (bounds.bottomLimitPx - bounds.topLimitPx).coerceAtLeast(0).toDp() }
    InfinityActionMenuSurface(modifier = modifier.heightIn(max = height), minWidth = minWidth, content = content)
}
