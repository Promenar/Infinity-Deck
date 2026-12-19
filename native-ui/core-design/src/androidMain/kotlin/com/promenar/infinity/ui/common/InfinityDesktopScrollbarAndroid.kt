package com.promenar.infinity.ui.common

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

@Composable
actual fun BoxScope.InfinityVerticalScrollbar(
    listState: LazyListState,
    modifier: Modifier,
) = Unit

@Composable
actual fun BoxScope.InfinityVerticalScrollbar(
    scrollState: ScrollState,
    modifier: Modifier,
) = Unit
