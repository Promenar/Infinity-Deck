package com.promenar.infinity.ui.common

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

/**
 * 桌面端悬浮式细滚动条（Overlay 叠加在 Box 右缘，绝不挤占列表宽度导致展开/折叠时水平跳变）；
 * Android 端为空实现，保持移动端零额外开销。
 */
@Composable
expect fun BoxScope.InfinityVerticalScrollbar(
    listState: LazyListState,
    modifier: Modifier = Modifier,
)

@Composable
expect fun BoxScope.InfinityVerticalScrollbar(
    scrollState: ScrollState,
    modifier: Modifier = Modifier,
)
