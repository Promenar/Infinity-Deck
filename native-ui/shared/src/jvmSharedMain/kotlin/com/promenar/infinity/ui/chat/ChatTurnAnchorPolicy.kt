package com.promenar.infinity.ui.chat

import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.promenar.infinity.ui.theme.ChatStreamScrollMode

internal val ChatTurnTopAnchorGap: Dp = 12.dp

/** 由路由层（例如截断重生成确认后）向会话页下发的外部顶锚请求。 */
data class ChatTurnAnchorRequest(
    val nonce: Int,
    val userGroupKey: String? = null,
)

/** 独立于列表键变化的单次顶锚/露出滚动指令，避免后续消息到达打断正在执行的滚动。 */
internal data class TurnAnchorScrollCommand(
    val id: Long,
    val anchorUserGroupKey: String?,
    val topAnchorEnabled: Boolean,
)

/** 判定当前列表尾部真实内容是否已被滚出“输入浮岛上方可见区 + 阈值”之外。 */
internal fun isChatContentScrolledAway(
    visibleItemBottomPx: Int?,
    viewportEndOffsetPx: Int,
    afterContentPaddingPx: Int,
    thresholdPx: Float,
): Boolean {
    if (visibleItemBottomPx == null) return true
    val visibleContentBottomPx = (viewportEndOffsetPx - afterContentPaddingPx).coerceAtLeast(0)
    return visibleItemBottomPx > visibleContentBottomPx + thresholdPx
}

/** 仅当目标会话已加载完成且与当前请求会话匹配时，才允许进入顶锚水合与新回合追踪。 */
internal fun isTurnAnchorSessionReady(
    isLoading: Boolean,
    requestedSessionId: String?,
    loadedSessionId: String?,
): Boolean {
    if (isLoading || loadedSessionId.isNullOrBlank()) return false
    return requestedSessionId.isNullOrBlank() || requestedSessionId == loadedSessionId
}

internal fun computeTurnTopAnchorCushionPx(
    contentAreaHeightPx: Int,
    currentTurnHeightPx: Int,
    anchorTopGapPx: Int,
    baseBottomSpacerPx: Int,
): Int {
    if (contentAreaHeightPx <= 0) return 0
    val freeHeight = contentAreaHeightPx.toLong() - anchorTopGapPx.coerceAtLeast(0) -
        currentTurnHeightPx.coerceAtLeast(0) - baseBottomSpacerPx.coerceAtLeast(0)
    return freeHeight.coerceAtLeast(0L).toInt()
}

internal fun resolveTurnTopAnchorCushionPx(
    enabled: Boolean,
    anchoredListIndex: Int,
    lastContentListIndex: Int,
    firstVisibleItemIndex: Int,
    lastVisibleItemIndex: Int,
    anchoredItemOffsetPx: Int?,
    lastContentItemBottomPx: Int?,
    contentAreaHeightPx: Int,
    anchorTopGapPx: Int,
    baseBottomSpacerPx: Int,
    previousCushionPx: Int,
    provisionalTurnHeightPx: Int,
    viewportEndOffsetPx: Int = contentAreaHeightPx,
    anchorScrollPending: Boolean = false,
): Int {
    if (!enabled || anchoredListIndex < 0 || lastContentListIndex < anchoredListIndex || contentAreaHeightPx <= 0) {
        return 0
    }
    if (anchoredItemOffsetPx != null) {
        if (lastContentItemBottomPx != null) {
            val measuredHeight = (lastContentItemBottomPx.toLong() - anchoredItemOffsetPx)
                .coerceIn(0L, Int.MAX_VALUE.toLong()).toInt()
            return computeTurnTopAnchorCushionPx(contentAreaHeightPx, measuredHeight, anchorTopGapPx, baseBottomSpacerPx)
        }
        // 尾项落出视口底边时，先用「锚点到视口底边的可见跨度」作为本轮高度下界：
        // 下界本身已撑满净高则确认本轮超出一屏直接清零；若锚点仍在视口下半区（如贴底发送后尚未滚上顶部），
        // 滚动待执行时保留预估垫高提供置顶跑道，已有垫高时按不大于上界保留避免上翻历史跳动。
        val lowerBoundHeightPx = (viewportEndOffsetPx.toLong() - anchoredItemOffsetPx)
            .coerceIn(0L, Int.MAX_VALUE.toLong()).toInt()
        val maxPossibleCushion = computeTurnTopAnchorCushionPx(
            contentAreaHeightPx = contentAreaHeightPx,
            currentTurnHeightPx = lowerBoundHeightPx,
            anchorTopGapPx = anchorTopGapPx,
            baseBottomSpacerPx = baseBottomSpacerPx,
        )
        if (maxPossibleCushion <= 0) return 0
        if (previousCushionPx > 0) return minOf(previousCushionPx, maxPossibleCushion)
        if (anchorScrollPending) {
            return computeTurnTopAnchorCushionPx(
                contentAreaHeightPx = contentAreaHeightPx,
                currentTurnHeightPx = maxOf(lowerBoundHeightPx, provisionalTurnHeightPx),
                anchorTopGapPx = anchorTopGapPx,
                baseBottomSpacerPx = baseBottomSpacerPx,
            )
        }
        return 0
    }
    if (firstVisibleItemIndex > anchoredListIndex) return 0
    if (lastVisibleItemIndex in 0 until anchoredListIndex && previousCushionPx <= 0) {
        return computeTurnTopAnchorCushionPx(
            contentAreaHeightPx,
            provisionalTurnHeightPx,
            anchorTopGapPx,
            baseBottomSpacerPx,
        )
    }
    return previousCushionPx.coerceAtLeast(0)
}

internal data class TurnAnchorResolution(
    val anchoredUserGroupKey: String?,
    /** 本次识别到新回合。顶锚关闭时，仍用 resolvedAutoFollow 初始化跟随状态。 */
    val shouldTriggerAnchorScroll: Boolean,
    val resolvedAutoFollow: ChatAutoFollowState?,
)

/** 每个会话持有一个追踪器，用稳定快照区分首次水合、用户请求和队列推进。 */
internal class ChatTurnAnchorTracker {
    private class AnchorRequest(val explicitUserGroupKey: String?)

    private var hydrated = false
    private var hydratedLatestUserGroupKey: String? = null
    private var previousPresentGroupKeys: Set<String> = emptySet()
    private var pendingAnchorRequest: AnchorRequest? = null
    private var activeAnchoredKey: String? = null

    fun requestUserTurnAnchor(explicitUserGroupKey: String? = null) {
        pendingAnchorRequest = AnchorRequest(explicitUserGroupKey)
    }

    fun sync(
        isLoading: Boolean,
        latestUserGroupKey: String?,
        presentGroupKeys: Set<String>,
        turnTopAnchorEnabled: Boolean,
        streamScrollMode: ChatStreamScrollMode,
        allowAutomaticAdvance: Boolean = false,
    ): TurnAnchorResolution {
        if (!turnTopAnchorEnabled) clearAnchor()
        if (isLoading) return TurnAnchorResolution(activeAnchoredKey, false, null)
        if (activeAnchoredKey?.let { it !in presentGroupKeys } == true) clearAnchor()

        if (!hydrated) {
            hydrated = true
            hydratedLatestUserGroupKey = latestUserGroupKey
        }
        val request = pendingAnchorRequest
        val previousLatest = hydratedLatestUserGroupKey
        val advancedLatest = latestUserGroupKey?.takeIf {
            it.isNotEmpty() && it != previousLatest && it in presentGroupKeys
        }
        // 删除末条消息后退回仍在列表中的历史消息，属于已加载回合。
        val revealedHistory = request == null && advancedLatest != null && previousLatest != null &&
            advancedLatest in previousPresentGroupKeys && previousLatest !in presentGroupKeys
        previousPresentGroupKeys = presentGroupKeys
        if (revealedHistory) hydratedLatestUserGroupKey = advancedLatest

        val automaticAdvance = advancedLatest?.takeIf { !revealedHistory && allowAutomaticAdvance }
        if (request == null && advancedLatest != null && !revealedHistory && !allowAutomaticAdvance) {
            // 空闲态收到的跨端同步或延迟载入历史消息不触发新回合置顶，仅静默更新已加载基线。
            hydratedLatestUserGroupKey = advancedLatest
        }

        val targetKey = request?.explicitUserGroupKey?.takeIf { it in presentGroupKeys }
            ?: (if (request != null) advancedLatest?.takeUnless { revealedHistory } else automaticAdvance)
            ?: return TurnAnchorResolution(activeAnchoredKey, false, null)
        pendingAnchorRequest = null
        hydratedLatestUserGroupKey = latestUserGroupKey
        activeAnchoredKey = targetKey.takeIf { turnTopAnchorEnabled }
        return TurnAnchorResolution(activeAnchoredKey, true, ChatAutoFollowPolicy.initialForTurn(streamScrollMode))
    }

    fun clearAnchor() {
        activeAnchoredKey = null
    }
}

/**
 * 顶锚同步与滚动执行的隔离宿主：
 * - 第一个 [LaunchedEffect] 只同步计算 [ChatTurnAnchorTracker.sync] 并产出带递增序号的滚动指令，绝不挂起；
 * - 第二个 [LaunchedEffect] 仅以 `(activeSessionId, pendingCommand?.id)` 为键执行平滑滚动或露出校正，
 *   避免助手占位消息、工具组变化或生成态切换打断正在等待测量或进行中的置顶滚动。
 */
@Composable
internal fun ChatTurnAnchorScrollEffect(
    activeSessionId: String?,
    sessionReadyForAnchor: Boolean,
    isGenerating: Boolean,
    latestUserGroupKey: String?,
    presentGroupKeySet: Set<String>,
    turnTopAnchorEnabled: Boolean,
    streamScrollMode: ChatStreamScrollMode,
    turnAnchorTriggerNonce: Int,
    tracker: ChatTurnAnchorTracker,
    listState: LazyListState,
    pipelineGroups: List<PipelineGroup>,
    leadingItemCount: Int,
    lastGroupListIndex: Int,
    anchorTopGapPx: Int,
    animationsEnabled: Boolean,
    autoFollowState: ChatAutoFollowState,
    pendingCommand: TurnAnchorScrollCommand?,
    onAnchoredUserGroupKeyChange: (String?) -> Unit,
    onAutoFollowStateChange: (ChatAutoFollowState) -> Unit,
    onPendingCommandChange: (TurnAnchorScrollCommand?) -> Unit,
    scrollItemAboveComposer: suspend (Int, Boolean) -> Unit,
) {
    var nextCommandId by remember(activeSessionId) { mutableLongStateOf(0L) }
    val currentStreamScrollMode by rememberUpdatedState(streamScrollMode)
    val latestPipelineGroups by rememberUpdatedState(pipelineGroups)
    val latestLeadingItemCount by rememberUpdatedState(leadingItemCount)
    val latestLastGroupListIndex by rememberUpdatedState(lastGroupListIndex)
    val latestAnchorTopGapPx by rememberUpdatedState(anchorTopGapPx)
    val latestAnimationsEnabled by rememberUpdatedState(animationsEnabled)
    val latestIsGenerating by rememberUpdatedState(isGenerating)
    val latestAutoFollowState by rememberUpdatedState(autoFollowState)
    val latestPendingCommand by rememberUpdatedState(pendingCommand)
    val latestScrollAboveComposer by rememberUpdatedState(scrollItemAboveComposer)

    LaunchedEffect(
        activeSessionId,
        sessionReadyForAnchor,
        isGenerating,
        latestUserGroupKey,
        presentGroupKeySet,
        turnTopAnchorEnabled,
        turnAnchorTriggerNonce,
    ) {
        val resolution = tracker.sync(
            isLoading = !sessionReadyForAnchor,
            latestUserGroupKey = latestUserGroupKey,
            presentGroupKeys = presentGroupKeySet,
            turnTopAnchorEnabled = turnTopAnchorEnabled,
            streamScrollMode = currentStreamScrollMode,
            allowAutomaticAdvance = isGenerating,
        )
        onAnchoredUserGroupKeyChange(resolution.anchoredUserGroupKey)
        if (resolution.shouldTriggerAnchorScroll) {
            resolution.resolvedAutoFollow?.let(onAutoFollowStateChange)
            nextCommandId += 1L
            onPendingCommandChange(
                TurnAnchorScrollCommand(
                    id = nextCommandId,
                    anchorUserGroupKey = resolution.anchoredUserGroupKey,
                    topAnchorEnabled = turnTopAnchorEnabled,
                ),
            )
        }
    }

    LaunchedEffect(activeSessionId, pendingCommand?.id) {
        val command = pendingCommand ?: return@LaunchedEffect
        try {
            if (command.topAnchorEnabled && command.anchorUserGroupKey != null) {
                // 等待两帧确保新消息项与动态尾垫高均完成测量布局，再将提问平滑推至顶栏下方。
                withFrameNanos { }
                withFrameNanos { }
                val idx = latestPipelineGroups.indexOfFirst { it.messages.firstOrNull()?.id == command.anchorUserGroupKey }
                if (idx >= 0) {
                    val targetListIndex = latestLeadingItemCount + idx
                    if (latestAnimationsEnabled) {
                        listState.animateScrollToItem(targetListIndex, scrollOffset = -latestAnchorTopGapPx)
                    } else {
                        listState.scrollToItem(targetListIndex, scrollOffset = -latestAnchorTopGapPx)
                    }
                    // 滚动后垫高由预估切换为实测值；若首轮因估算偏短未完全贴位且用户未接管，补齐残余偏差。
                    withFrameNanos { }
                    if (latestAutoFollowState != ChatAutoFollowState.PAUSED_BY_USER) {
                        val settledIdx = latestPipelineGroups.indexOfFirst { it.messages.firstOrNull()?.id == command.anchorUserGroupKey }
                        if (settledIdx >= 0) {
                            val settledListIndex = latestLeadingItemCount + settledIdx
                            val visibleAnchor = listState.layoutInfo.visibleItemsInfo.firstOrNull { it.index == settledListIndex }
                            if (visibleAnchor == null || visibleAnchor.offset > latestAnchorTopGapPx + 2) {
                                if (latestAnimationsEnabled) {
                                    listState.animateScrollToItem(settledListIndex, scrollOffset = -latestAnchorTopGapPx)
                                } else {
                                    listState.scrollToItem(settledListIndex, scrollOffset = -latestAnchorTopGapPx)
                                }
                            }
                        }
                    }
                }
            } else {
                // 关闭顶锚时同样等待布局与配对助手占位落位，保证新提问与首段回复都完整露出在浮岛上方。
                withFrameNanos { }
                if (latestAutoFollowState != ChatAutoFollowState.PAUSED_BY_USER) {
                    latestScrollAboveComposer(latestLastGroupListIndex, true)
                }
                if (latestIsGenerating && latestPipelineGroups.lastOrNull()?.isUser == true) {
                    repeat(6) {
                        withFrameNanos { }
                        if (latestPipelineGroups.lastOrNull()?.isUser == false || !latestIsGenerating) {
                            return@repeat
                        }
                    }
                }
                withFrameNanos { }
                if (latestAutoFollowState != ChatAutoFollowState.PAUSED_BY_USER) {
                    latestScrollAboveComposer(latestLastGroupListIndex, true)
                }
            }
        } finally {
            if (latestPendingCommand?.id == command.id) {
                onPendingCommandChange(null)
            }
        }
    }
}
