package com.promenar.infinity.ui.chat

import androidx.compose.animation.core.tween
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import com.promenar.infinity.ui.common.shouldSnapIdlePagerOffset
import java.util.Collections
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.first

/** 长距离直接滚动会先定位到目的地附近。点按期间只让目标与原页相邻，页身份保持唯一。 */
internal fun chatInspectorRoute(tabs: List<ChatPage>, from: ChatPage, to: ChatPage): List<ChatPage> {
    val start = tabs.indexOf(from)
    val end = tabs.indexOf(to)
    if (kotlin.math.abs(start - end) <= 1) return tabs
    return tabs.toMutableList().apply { Collections.swap(this, start + end.compareTo(start), end) }
}

internal class ChatInspectorPager(val state: PagerState, tabs: List<ChatPage>) {
    var pages by mutableStateOf<List<ChatPage>>(tabs)
    var switching by mutableStateOf(false)
}

@Composable
internal fun rememberChatInspectorPager(
    tabs: List<ChatPage>,
    selected: ChatPage,
    onSelect: (ChatPage) -> Unit,
    sessionId: String?,
    motion: Boolean,
): ChatInspectorPager {
    val pager = key(sessionId, tabs) {
        rememberPagerState(initialPage = tabs.indexOf(selected), pageCount = { tabs.size })
    }
    val navigation = remember(pager) { ChatInspectorPager(pager, tabs) }
    val latestTab by rememberUpdatedState(selected)
    val latestSelect by rememberUpdatedState(onSelect)
    val animate by rememberUpdatedState(motion)

    // 连点只保留最新请求。当前一段先落位，避免用上一段动画的临时页序解析新目标。
    LaunchedEffect(navigation) {
        snapshotFlow { latestTab }.conflate().collect { destination ->
            if (pager.isScrollInProgress) snapshotFlow { pager.isScrollInProgress }.first { !it }
            if (destination != latestTab) return@collect
            val from = tabs[pager.currentPage]
            if (from == destination && pager.currentPageOffsetFraction == 0f) return@collect
            navigation.switching = true
            try {
                if (animate && from != destination && pager.layoutInfo.pageSize > 0) {
                    val route = chatInspectorRoute(tabs, from, destination)
                    if (route != tabs) {
                        navigation.pages = route
                        withFrameNanos { }
                    }
                    pager.animateScrollToPage(route.indexOf(destination), animationSpec = tween(205))
                }
                if (navigation.pages != tabs || pager.currentPage != tabs.indexOf(destination) ||
                    pager.currentPageOffsetFraction != 0f
                ) {
                    // 页序与锚点在同一次测量中还原，目标页不会被中间的页签替换。
                    navigation.pages = tabs
                    pager.requestScrollToPage(tabs.indexOf(destination))
                    withFrameNanos { }
                }
            } finally {
                navigation.pages = tabs
                navigation.switching = false
            }
        }
    }

    // 只有手势落定才能回写选择。编程式定位不得覆盖其间新的点按意图。
    LaunchedEffect(navigation) {
        var startedAt: ChatPage? = null
        snapshotFlow {
            Triple(pager.isScrollInProgress, navigation.switching, pager.layoutInfo.pageSize)
        }.collect { (scrolling, switching, width) ->
            when {
                switching -> startedAt = null
                scrolling -> startedAt = latestTab
                else -> {
                    val from = startedAt
                    startedAt = null
                    val target = if (from == latestTab) tabs[pager.settledPage] else latestTab
                    if (target != latestTab) latestSelect(target)
                    if (shouldSnapIdlePagerOffset(false, width, pager.currentPageOffsetFraction)) {
                        pager.requestScrollToPage(tabs.indexOf(target))
                    }
                }
            }
        }
    }
    return navigation
}
