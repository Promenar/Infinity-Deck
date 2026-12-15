package com.promenar.infinity.ui.chat

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.promenar.infinity.ui.theme.ChatStreamScrollMode

internal val ChatTurnTopAnchorGap: Dp = 12.dp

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
): Int {
    if (!enabled || anchoredListIndex < 0 || lastContentListIndex < anchoredListIndex || contentAreaHeightPx <= 0) {
        return 0
    }
    if (anchoredItemOffsetPx != null) {
        if (lastContentItemBottomPx == null) return 0
        val measuredHeight = (lastContentItemBottomPx.toLong() - anchoredItemOffsetPx)
            .coerceIn(0L, Int.MAX_VALUE.toLong()).toInt()
        return computeTurnTopAnchorCushionPx(contentAreaHeightPx, measuredHeight, anchorTopGapPx, baseBottomSpacerPx)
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
