package com.promenar.infinity.ui.common

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ScrollbarStyle
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.VerticalScrollbar
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.rememberScrollbarAdapter
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay

/** macOS 风格自动显隐细滚动条：纯 Overlay 叠放于列表右缘，不改变内容列宽。 */
@Composable
actual fun BoxScope.InfinityVerticalScrollbar(
    listState: LazyListState,
    modifier: Modifier,
) {
    val canScroll = listState.canScrollForward || listState.canScrollBackward
    if (!canScroll) return
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    var recentlyScrolled by remember { mutableStateOf(false) }
    LaunchedEffect(listState.isScrollInProgress) {
        if (listState.isScrollInProgress) {
            recentlyScrolled = true
        } else if (recentlyScrolled) {
            delay(800L)
            recentlyScrolled = false
        }
    }
    val visible = hovered || listState.isScrollInProgress || recentlyScrolled
    val alpha by animateFloatAsState(
        targetValue = if (visible) 1f else 0f,
        animationSpec = tween(if (visible) 90 else 320),
        label = "desktop_list_scrollbar_alpha",
    )
    val onSurface = MaterialTheme.colorScheme.onSurface
    // 使用 matchParentSize() 延后至兄弟内容完成测量后再按父 Box 实际有限高度布局，
    // 防止在 LazyColumn / verticalScroll / AnimatedVisibility 无界高度约束下触发 Size(12 x 2147483647) 越界崩溃。
    Box(
        modifier = Modifier.matchParentSize(),
        contentAlignment = Alignment.CenterEnd,
    ) {
        VerticalScrollbar(
            adapter = rememberScrollbarAdapter(listState),
            style = ScrollbarStyle(
                minimalHeight = 28.dp,
                thickness = 6.dp,
                shape = RoundedCornerShape(999.dp),
                hoverDurationMillis = 120,
                unhoverColor = onSurface.copy(alpha = 0.22f),
                hoverColor = onSurface.copy(alpha = 0.44f),
            ),
            modifier = modifier
                .fillMaxHeight()
                .padding(end = 2.dp, top = 4.dp, bottom = 4.dp)
                .hoverable(interaction)
                .graphicsLayer { this.alpha = alpha },
        )
    }
}

@Composable
actual fun BoxScope.InfinityVerticalScrollbar(
    scrollState: ScrollState,
    modifier: Modifier,
) {
    val canScroll = scrollState.maxValue > 0
    if (!canScroll) return
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    var recentlyScrolled by remember { mutableStateOf(false) }
    LaunchedEffect(scrollState.isScrollInProgress) {
        if (scrollState.isScrollInProgress) {
            recentlyScrolled = true
        } else if (recentlyScrolled) {
            delay(800L)
            recentlyScrolled = false
        }
    }
    val visible = hovered || scrollState.isScrollInProgress || recentlyScrolled
    val alpha by animateFloatAsState(
        targetValue = if (visible) 1f else 0f,
        animationSpec = tween(if (visible) 90 else 320),
        label = "desktop_scroll_scrollbar_alpha",
    )
    val onSurface = MaterialTheme.colorScheme.onSurface
    Box(
        modifier = Modifier.matchParentSize(),
        contentAlignment = Alignment.CenterEnd,
    ) {
        VerticalScrollbar(
            adapter = rememberScrollbarAdapter(scrollState),
            style = ScrollbarStyle(
                minimalHeight = 28.dp,
                thickness = 6.dp,
                shape = RoundedCornerShape(999.dp),
                hoverDurationMillis = 120,
                unhoverColor = onSurface.copy(alpha = 0.22f),
                hoverColor = onSurface.copy(alpha = 0.44f),
            ),
            modifier = modifier
                .fillMaxHeight()
                .padding(end = 2.dp, top = 4.dp, bottom = 4.dp)
                .hoverable(interaction)
                .graphicsLayer { this.alpha = alpha },
        )
    }
}
