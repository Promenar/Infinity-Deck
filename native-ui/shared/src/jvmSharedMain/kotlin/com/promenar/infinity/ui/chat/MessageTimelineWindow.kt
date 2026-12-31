package com.promenar.infinity.ui.chat

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import com.promenar.infinity.domain.chat.HistoryWindowState
import com.promenar.infinity.ui.common.InfinityMetaLine
import kotlinx.coroutines.flow.distinctUntilChanged

internal const val HISTORY_WINDOW_HEADER_KEY = "__history_window_header__"
internal const val HISTORY_WINDOW_HEADER_TAG = "history_window_header"
private const val AUTO_LOAD_OLDER_THRESHOLD_ITEMS = 5

/** 顶部扩窗前记录的视口锚点：跳过顶部哨兵，锁定第一条可见消息项的稳定 key 与偏移。 */
internal data class TimelineViewportAnchor(
    val key: Any,
    val viewportOffsetPx: Int,
)

/** 扩窗后需要恢复到的 LazyColumn 绝对索引与滚动偏移。 */
internal data class PrependAnchorTarget(
    val listIndex: Int,
    val scrollOffsetPx: Int,
    /** 若原锚点位于视口起点下方（offset > 0），scrollToItem(index, 0) 后再向回补移该负值像素。 */
    val residualScrollByPx: Float = 0f,
)

/**
 * 计算向上扩窗后的滚动锚点补偿目标；未发生前插或原首项不可定位时返回 null。
 *
 * 同时兼容顶部哨兵存在（`leadingItemCount = 1`）以及最后一页加载完毕哨兵消失（`leadingItemCount = 0`）两种情况。
 */
internal fun computePrependAnchorTarget(
    previousKeys: List<Any>,
    currentKeys: List<Any>,
    anchor: TimelineViewportAnchor?,
    currentLeadingItemCount: Int,
    navigating: Boolean = false,
): PrependAnchorTarget? {
    if (navigating) return null
    if (previousKeys.isEmpty() || currentKeys.size <= previousKeys.size) return null
    val previousHead = previousKeys.first()
    val prependedCount = currentKeys.indexOf(previousHead)
    if (prependedCount <= 0) return null
    val targetKey = anchor?.key ?: previousHead
    val contentIndex = currentKeys.indexOf(targetKey)
    if (contentIndex < 0) return null
    val listIndex = currentLeadingItemCount + contentIndex
    val offsetPx = anchor?.viewportOffsetPx ?: 0
    return if (offsetPx <= 0) {
        PrependAnchorTarget(listIndex = listIndex, scrollOffsetPx = -offsetPx, residualScrollByPx = 0f)
    } else {
        PrependAnchorTarget(listIndex = listIndex, scrollOffsetPx = 0, residualScrollByPx = -offsetPx.toFloat())
    }
}

/** 仅在初始落底完成后、还有更早消息且用户已滑近列表顶部时触发自动扩窗。 */
internal fun shouldAutoLoadOlderHistory(
    initialSettled: Boolean,
    historyWindow: HistoryWindowState,
    firstVisibleItemIndex: Int,
    threshold: Int = AUTO_LOAD_OLDER_THRESHOLD_ITEMS,
    navigating: Boolean = false,
): Boolean = initialSettled && !navigating &&
    historyWindow.hasOlder &&
    !historyWindow.loadingOlder &&
    firstVisibleItemIndex in 0..threshold

/** 共享用户滑动拦截器：对齐 [ChatAutoFollowPolicy]，下拉查看顶部立即暂停并记录回看意图，推到底部或主动滑回后恢复。 */
@Composable
internal fun rememberTimelineAutoFollowConnection(
    state: () -> ChatAutoFollowState,
    onStateChange: (ChatAutoFollowState) -> Unit,
): NestedScrollConnection {
    val currentState by rememberUpdatedState(state)
    val currentOnChange by rememberUpdatedState(onStateChange)
    val density = LocalDensity.current
    val forwardIntentThresholdPx = with(density) { ChatAutoFollowForwardIntentThreshold.toPx() }
    return remember(forwardIntentThresholdPx) {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (source == NestedScrollSource.UserInput) {
                    val current = currentState()
                    val next = ChatAutoFollowPolicy.afterUserDrag(
                        state = current,
                        deltaY = available.y,
                        forwardIntentThresholdPx = forwardIntentThresholdPx,
                    )
                    if (next != current) currentOnChange(next)
                }
                return Offset.Zero
            }

            override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
                if (source == NestedScrollSource.UserInput) {
                    val current = currentState()
                    val next = ChatAutoFollowPolicy.afterUserOverscroll(current, available.y)
                    if (next != current) currentOnChange(next)
                }
                return Offset.Zero
            }

            override suspend fun onPreFling(available: Velocity): Velocity {
                val current = currentState()
                val next = ChatAutoFollowPolicy.afterUserFling(current, available.y)
                if (next != current) currentOnChange(next)
                return Velocity.Zero
            }
        }
    }
}

/**
 * 向上扩窗时的零跳动锚点恢复器：
 * - 平时持续记录视口内首条非哨兵内容项的 key 与像素偏移；
 * - 头部插入更早历史消息后立即按新索引与原偏移恢复视口位置。
 */
@Composable
internal fun TimelinePrependAnchorEffect(
    sessionKey: String,
    listState: LazyListState,
    contentKeys: List<Any>,
    leadingItemCount: Int,
    navigating: Boolean = false,
) {
    val tracker = remember(sessionKey) { PrependAnchorTracker() }

    SideEffect {
        val visible = listState.layoutInfo.visibleItemsInfo
        val firstContent = visible.firstOrNull { it.key != HISTORY_WINDOW_HEADER_KEY }
        if (firstContent != null) {
            tracker.lastAnchor = TimelineViewportAnchor(firstContent.key, firstContent.offset)
        }
    }

    LaunchedEffect(sessionKey, contentKeys, leadingItemCount) {
        val target = computePrependAnchorTarget(
            previousKeys = tracker.previousKeys,
            currentKeys = contentKeys,
            anchor = tracker.lastAnchor,
            currentLeadingItemCount = leadingItemCount,
            navigating = navigating,
        )
        tracker.previousKeys = contentKeys
        if (target != null) {
            // 扩窗后交给下一次布局定位，避免在组合提交中强制重测列表。
            listState.requestScrollToItem(target.listIndex, target.scrollOffsetPx)
            if (target.residualScrollByPx != 0f) {
                androidx.compose.runtime.withFrameNanos { }
                listState.scrollBy(target.residualScrollByPx)
            }
        }
    }
}

private class PrependAnchorTracker {
    var previousKeys: List<Any> = emptyList()
    var lastAnchor: TimelineViewportAnchor? = null
}

/** 滑近顶部自动预加载上一窗历史消息。 */
@Composable
internal fun TimelineAutoLoadOlderEffect(
    sessionKey: String,
    listState: LazyListState,
    historyWindow: HistoryWindowState,
    initialSettled: Boolean,
    navigating: Boolean = false,
    onLoadOlder: () -> Unit,
) {
    val currentNavigating by rememberUpdatedState(navigating)
    val currentWindow by rememberUpdatedState(historyWindow)
    val currentSettled by rememberUpdatedState(initialSettled)
    val currentLoadOlder by rememberUpdatedState(onLoadOlder)

    LaunchedEffect(sessionKey, listState) {
        snapshotFlow { listState.firstVisibleItemIndex to currentWindow.hasOlder }
            .distinctUntilChanged()
            .collect { (firstIndex, _) ->
                if (shouldAutoLoadOlderHistory(currentSettled, currentWindow, firstIndex, navigating = currentNavigating)) {
                    currentLoadOlder()
                }
            }
    }
}

/**
 * 智能体会话与剧场房间共用的顶部历史窗口哨兵：
 * - 扁平微边胶囊，零拟物渐变与零 Emoji；
 * - 滑近顶部会自动扩窗，同时支持用户主动点击立即加载。
 */
@Composable
internal fun HistoryWindowHeader(
    segments: List<String>,
    loading: Boolean,
    onLoadOlder: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = 4.dp, bottom = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            modifier = Modifier
                .heightIn(min = 36.dp)
                .clip(CircleShape)
                .clickable(enabled = !loading, role = Role.Button, onClick = onLoadOlder)
                .testTag(HISTORY_WINDOW_HEADER_TAG),
            shape = CircleShape,
            color = scheme.surfaceContainerLow,
            border = BorderStroke(0.75.dp, scheme.outlineVariant.copy(alpha = 0.72f)),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(
                    imageVector = if (loading) Icons.Rounded.Sync else Icons.Rounded.History,
                    contentDescription = null,
                    tint = if (loading) scheme.primary else scheme.onSurfaceVariant,
                    modifier = Modifier.size(14.dp),
                )
                InfinityMetaLine(
                    segments = segments,
                    style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                    color = if (loading) scheme.onSurface else scheme.onSurfaceVariant,
                    maxLines = 1,
                )
            }
        }
    }
}
