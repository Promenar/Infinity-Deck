package com.promenar.infinity.ui.chat

import androidx.compose.ui.unit.dp
import com.google.common.truth.Truth.assertThat
import com.promenar.infinity.ui.theme.ChatStreamScrollMode
import org.junit.Test

class ChatTurnAnchorPolicyTest {
    @Test
    fun `短回合尾垫补足可用高度并扣除顶锚空隙和底部基础垫片`() {
        assertThat(ChatTurnTopAnchorGap).isEqualTo(12.dp)
        assertThat(computeTurnTopAnchorCushionPx(600, 180, 12, 28)).isEqualTo(380)
        assertThat(computeTurnTopAnchorCushionPx(600, 560, 12, 28)).isEqualTo(0)
        assertThat(computeTurnTopAnchorCushionPx(600, 561, 12, 28)).isEqualTo(0)
    }

    @Test
    fun `异常尺寸按零处理且大尺寸扣减不会溢出`() {
        assertThat(computeTurnTopAnchorCushionPx(0, 180, 12, 28)).isEqualTo(0)
        assertThat(computeTurnTopAnchorCushionPx(-1, 180, 12, 28)).isEqualTo(0)
        assertThat(computeTurnTopAnchorCushionPx(600, -1, -2, -3)).isEqualTo(600)
        assertThat(computeTurnTopAnchorCushionPx(600, Int.MAX_VALUE, Int.MAX_VALUE, 0)).isEqualTo(0)
    }

    @Test
    fun `关闭顶锚或列表尺寸索引无效时清空尾垫`() {
        assertThat(cushion(enabled = false)).isEqualTo(0)
        assertThat(cushion(anchoredListIndex = -1)).isEqualTo(0)
        assertThat(cushion(lastContentListIndex = 4)).isEqualTo(0)
        assertThat(cushion(contentAreaHeightPx = 0)).isEqualTo(0)
        assertThat(cushion(contentAreaHeightPx = -1)).isEqualTo(0)
    }

    @Test
    fun `锚点和尾项可见时以实测高度替换估算并随本轮增长减垫`() {
        assertThat(cushion(anchoredItemOffsetPx = 10, lastContentItemBottomPx = 190)).isEqualTo(380)
        assertThat(cushion(anchoredItemOffsetPx = -20, lastContentItemBottomPx = 380)).isEqualTo(160)
        assertThat(cushion(anchoredItemOffsetPx = -20, lastContentItemBottomPx = 542)).isEqualTo(0)
        assertThat(cushion(anchoredItemOffsetPx = 20, lastContentItemBottomPx = 10)).isEqualTo(560)
        assertThat(cushion(anchoredItemOffsetPx = Int.MIN_VALUE, lastContentItemBottomPx = Int.MAX_VALUE)).isEqualTo(0)
    }

    @Test
    fun `本轮尾项流出视口或已滚过锚点时去掉尾垫`() {
        assertThat(cushion(anchoredItemOffsetPx = 12)).isEqualTo(0)
        assertThat(cushion(firstVisibleItemIndex = 6, lastVisibleItemIndex = 7)).isEqualTo(0)
    }

    @Test
    fun `贴底新发消息落在浮岛背后而助手占位落出底边时滚动前必须保留置顶垫高`() {
        // 视口底 740、底部内边距 140（净高 600）；新提问位于 offset=580，助手占位在 740 之外。
        assertThat(
            cushion(
                anchoredItemOffsetPx = 580,
                lastContentItemBottomPx = null,
                contentAreaHeightPx = 600,
                previousCushionPx = 0,
                viewportEndOffsetPx = 740,
                anchorScrollPending = true,
            ),
        ).isEqualTo(400)

        // 锚点已经处于顶部（offset=12）且尾项仍落出底边：说明本轮真实超出一屏，必须清零垫高。
        assertThat(
            cushion(
                anchoredItemOffsetPx = 12,
                lastContentItemBottomPx = null,
                contentAreaHeightPx = 600,
                previousCushionPx = 300,
                viewportEndOffsetPx = 740,
                anchorScrollPending = true,
            ),
        ).isEqualTo(0)

        // 已超出一屏且非待滚状态（previousCushionPx=0），用户回翻历史让锚点回到下半区时不复活虚假垫高。
        assertThat(
            cushion(
                anchoredItemOffsetPx = 580,
                lastContentItemBottomPx = null,
                contentAreaHeightPx = 600,
                previousCushionPx = 0,
                viewportEndOffsetPx = 740,
                anchorScrollPending = false,
            ),
        ).isEqualTo(0)

        // 短回合已有垫高时，用户轻度上翻历史导致尾项落出底边：保留不大于下界余量的原垫高，零跳动。
        assertThat(
            cushion(
                anchoredItemOffsetPx = 580,
                lastContentItemBottomPx = null,
                contentAreaHeightPx = 600,
                previousCushionPx = 220,
                viewportEndOffsetPx = 740,
                anchorScrollPending = false,
            ),
        ).isEqualTo(220)
    }

    @Test
    fun `离开底部判定扣除浮岛底部内边距，消息沉入浮岛后立即视为离开底部`() {
        // 视口底 740，底部内边距 140，可见内容底边为 600，阈值 60。
        assertThat(isChatContentScrolledAway(visibleItemBottomPx = 592, viewportEndOffsetPx = 740, afterContentPaddingPx = 140, thresholdPx = 60f))
            .isFalse()
        assertThat(isChatContentScrolledAway(visibleItemBottomPx = 660, viewportEndOffsetPx = 740, afterContentPaddingPx = 140, thresholdPx = 60f))
            .isFalse()
        // 仅超出浮岛顶边 61px（仍在 740 视口内）即触发离开底部。
        assertThat(isChatContentScrolledAway(visibleItemBottomPx = 661, viewportEndOffsetPx = 740, afterContentPaddingPx = 140, thresholdPx = 60f))
            .isTrue()
        assertThat(isChatContentScrolledAway(visibleItemBottomPx = null, viewportEndOffsetPx = 740, afterContentPaddingPx = 140, thresholdPx = 60f))
            .isTrue()
    }

    @Test
    fun `上翻历史保留上次尾垫而新回合首帧使用预估高度`() {
        assertThat(cushion(lastVisibleItemIndex = 4)).isEqualTo(123)
        assertThat(cushion(lastVisibleItemIndex = 4, previousCushionPx = 0)).isEqualTo(480)
        assertThat(cushion(lastVisibleItemIndex = 4, previousCushionPx = 0, provisionalTurnHeightPx = 600))
            .isEqualTo(0)
        assertThat(cushion(firstVisibleItemIndex = -1, lastVisibleItemIndex = -1)).isEqualTo(123)
        assertThat(cushion(firstVisibleItemIndex = -1, lastVisibleItemIndex = -1, previousCushionPx = -1))
            .isEqualTo(0)
    }

    @Test
    fun `加载快照不参与水合且首次打开已有会话保持无锚点`() {
        val tracker = ChatTurnAnchorTracker()

        assertThat(tracker.syncSnapshot(isLoading = true, latestUserGroupKey = "partial", presentGroupKeys = setOf("partial")))
            .isEqualTo(idle())
        assertThat(tracker.syncSnapshot(latestUserGroupKey = "existing", presentGroupKeys = setOf("existing")))
            .isEqualTo(idle())
        assertThat(tracker.syncSnapshot(latestUserGroupKey = "existing", presentGroupKeys = setOf("existing")))
            .isEqualTo(idle())
    }

    @Test
    fun `空会话的首条发送等待消息入列且只触发一次`() {
        val tracker = ChatTurnAnchorTracker()
        assertThat(tracker.syncSnapshot()).isEqualTo(idle())
        tracker.requestUserTurnAnchor()

        assertThat(tracker.syncSnapshot(isLoading = true, latestUserGroupKey = "first", presentGroupKeys = setOf("first")))
            .isEqualTo(idle())
        assertThat(tracker.syncSnapshot(latestUserGroupKey = "first")).isEqualTo(idle())
        assertThat(tracker.syncSnapshot(latestUserGroupKey = "first", presentGroupKeys = setOf("first")))
            .isEqualTo(TurnAnchorResolution("first", true, ChatAutoFollowState.FOLLOWING))
        assertThat(tracker.syncSnapshot(latestUserGroupKey = "first", presentGroupKeys = setOf("first")))
            .isEqualTo(idle("first"))
    }

    @Test
    fun `发送请求等待最新消息推进且后续队列新消息可自动锚定`() {
        val tracker = ChatTurnAnchorTracker()
        tracker.syncSnapshot(latestUserGroupKey = "old", presentGroupKeys = setOf("old"))
        tracker.requestUserTurnAnchor()
        assertThat(tracker.syncSnapshot(latestUserGroupKey = "old", presentGroupKeys = setOf("old")))
            .isEqualTo(idle())
        assertThat(tracker.syncSnapshot(latestUserGroupKey = "sent", presentGroupKeys = setOf("sent")))
            .isEqualTo(TurnAnchorResolution("sent", true, ChatAutoFollowState.FOLLOWING))

        assertThat(tracker.syncSnapshot(latestUserGroupKey = "queued", presentGroupKeys = setOf("sent")))
            .isEqualTo(idle("sent"))
        assertThat(
            tracker.syncSnapshot(
                latestUserGroupKey = "queued",
                presentGroupKeys = setOf("sent", "queued"),
                streamScrollMode = ChatStreamScrollMode.STAY_AT_TURN_START,
                allowAutomaticAdvance = true,
            ),
        ).isEqualTo(TurnAnchorResolution("queued", true, ChatAutoFollowState.READING_HOLD))
    }

    @Test
    fun `切换或进入历史会话首帧未就绪以及空闲态延迟同步都不会误触发置顶`() {
        assertThat(isTurnAnchorSessionReady(isLoading = false, requestedSessionId = "s2", loadedSessionId = null)).isFalse()
        assertThat(isTurnAnchorSessionReady(isLoading = false, requestedSessionId = "s2", loadedSessionId = "s1")).isFalse()
        assertThat(isTurnAnchorSessionReady(isLoading = true, requestedSessionId = "s2", loadedSessionId = "s2")).isFalse()
        assertThat(isTurnAnchorSessionReady(isLoading = false, requestedSessionId = "s2", loadedSessionId = "s2")).isTrue()
        assertThat(isTurnAnchorSessionReady(isLoading = false, requestedSessionId = null, loadedSessionId = "s2")).isTrue()
        assertThat(isTurnAnchorSessionReady(isLoading = false, requestedSessionId = null, loadedSessionId = null)).isFalse()

        val tracker = ChatTurnAnchorTracker()
        // 切入 s2 首帧仍滞留旧会话 s1 或空列表时处于未就绪态，绝不提前水合。
        assertThat(
            tracker.syncSnapshot(
                isLoading = !isTurnAnchorSessionReady(false, "s2", "s1"),
                latestUserGroupKey = "s1-last",
                presentGroupKeys = setOf("s1-last"),
            ),
        ).isEqualTo(idle())
        // s2 历史消息加载就绪后首次水合保持落底无锚点。
        assertThat(
            tracker.syncSnapshot(
                isLoading = !isTurnAnchorSessionReady(false, "s2", "s2"),
                latestUserGroupKey = "s2-history",
                presentGroupKeys = setOf("s2-old", "s2-history"),
            ),
        ).isEqualTo(idle())
        // 已停止的历史会话收到跨端同步补齐消息（非本地发送、非生成中）也不触发置顶。
        assertThat(
            tracker.syncSnapshot(
                latestUserGroupKey = "s2-synced",
                presentGroupKeys = setOf("s2-old", "s2-history", "s2-synced"),
                allowAutomaticAdvance = false,
            ),
        ).isEqualTo(idle())
        // 随后用户主动发送新消息，正常触发一次置顶。
        tracker.requestUserTurnAnchor()
        assertThat(
            tracker.syncSnapshot(
                latestUserGroupKey = "s2-new-send",
                presentGroupKeys = setOf("s2-old", "s2-history", "s2-synced", "s2-new-send"),
                allowAutomaticAdvance = false,
            ),
        ).isEqualTo(TurnAnchorResolution("s2-new-send", true, ChatAutoFollowState.FOLLOWING))
    }

    @Test
    fun `重生成重试和编辑重发可连续复用同一用户消息 ID`() {
        val tracker = ChatTurnAnchorTracker()
        val groups = setOf("latest")
        tracker.syncSnapshot(latestUserGroupKey = "latest", presentGroupKeys = groups)

        repeat(3) {
            tracker.requestUserTurnAnchor(explicitUserGroupKey = "latest")
            assertThat(tracker.syncSnapshot(latestUserGroupKey = "latest", presentGroupKeys = groups))
                .isEqualTo(TurnAnchorResolution("latest", true, ChatAutoFollowState.FOLLOWING))
            assertThat(tracker.syncSnapshot(latestUserGroupKey = "latest", presentGroupKeys = groups))
                .isEqualTo(idle("latest"))
        }
    }

    @Test
    fun `待处理显式请求可在首次稳定快照触发且优先选择指定的历史消息`() {
        val tracker = ChatTurnAnchorTracker()
        tracker.requestUserTurnAnchor(explicitUserGroupKey = "edited")
        assertThat(tracker.syncSnapshot(isLoading = true, latestUserGroupKey = "latest", presentGroupKeys = setOf("edited")))
            .isEqualTo(idle())
        assertThat(tracker.syncSnapshot(latestUserGroupKey = "latest", presentGroupKeys = setOf("latest", "edited")))
            .isEqualTo(TurnAnchorResolution("edited", true, ChatAutoFollowState.FOLLOWING))
    }

    @Test
    fun `指定消息缺席时等待有效目标或接受新 ID 作为编辑重发结果`() {
        val tracker = ChatTurnAnchorTracker()
        tracker.syncSnapshot(latestUserGroupKey = "old", presentGroupKeys = setOf("old"))
        tracker.requestUserTurnAnchor(explicitUserGroupKey = "missing")
        assertThat(tracker.syncSnapshot(latestUserGroupKey = "old", presentGroupKeys = setOf("old")))
            .isEqualTo(idle())
        assertThat(tracker.syncSnapshot(latestUserGroupKey = "edited", presentGroupKeys = setOf("edited")))
            .isEqualTo(TurnAnchorResolution("edited", true, ChatAutoFollowState.FOLLOWING))
    }

    @Test
    fun `稳定快照移除锚点或主动清除后不会重复锚定`() {
        val tracker = ChatTurnAnchorTracker()
        val groups = setOf("old", "latest")
        tracker.syncSnapshot(latestUserGroupKey = "latest", presentGroupKeys = groups)
        tracker.requestUserTurnAnchor("old")
        assertThat(tracker.syncSnapshot(latestUserGroupKey = "latest", presentGroupKeys = groups).anchoredUserGroupKey)
            .isEqualTo("old")
        assertThat(tracker.syncSnapshot(isLoading = true)).isEqualTo(idle("old"))
        assertThat(tracker.syncSnapshot(latestUserGroupKey = "latest", presentGroupKeys = setOf("latest")))
            .isEqualTo(idle())
        assertThat(tracker.syncSnapshot(latestUserGroupKey = "latest", presentGroupKeys = groups)).isEqualTo(idle())

        tracker.requestUserTurnAnchor("latest")
        assertThat(tracker.syncSnapshot(latestUserGroupKey = "latest", presentGroupKeys = groups).anchoredUserGroupKey)
            .isEqualTo("latest")
        tracker.clearAnchor()
        assertThat(tracker.syncSnapshot(latestUserGroupKey = "latest", presentGroupKeys = groups)).isEqualTo(idle())
    }

    @Test
    fun `删除末条锚定消息后退回历史不会触发新回合且下一条新消息仍可锚定`() {
        val tracker = ChatTurnAnchorTracker()
        tracker.syncSnapshot(latestUserGroupKey = "old", presentGroupKeys = setOf("old"))
        tracker.requestUserTurnAnchor()
        assertThat(tracker.syncSnapshot(latestUserGroupKey = "latest", presentGroupKeys = setOf("old", "latest")))
            .isEqualTo(TurnAnchorResolution("latest", true, ChatAutoFollowState.FOLLOWING))

        assertThat(tracker.syncSnapshot(latestUserGroupKey = "old", presentGroupKeys = setOf("old")))
            .isEqualTo(idle())
        assertThat(tracker.syncSnapshot(latestUserGroupKey = "old", presentGroupKeys = setOf("old")))
            .isEqualTo(idle())
        tracker.requestUserTurnAnchor()
        assertThat(tracker.syncSnapshot(latestUserGroupKey = "next", presentGroupKeys = setOf("old", "next")))
            .isEqualTo(TurnAnchorResolution("next", true, ChatAutoFollowState.FOLLOWING))
    }

    @Test
    fun `关掉顶锚会清理当前锚点且新回合继续初始化分模式跟随状态`() {
        val tracker = ChatTurnAnchorTracker()
        tracker.syncSnapshot()
        tracker.requestUserTurnAnchor()
        assertThat(tracker.syncSnapshot(latestUserGroupKey = "first", presentGroupKeys = setOf("first")).anchoredUserGroupKey)
            .isEqualTo("first")
        assertThat(tracker.syncSnapshot(isLoading = true, turnTopAnchorEnabled = false)).isEqualTo(idle())
        assertThat(tracker.syncSnapshot(latestUserGroupKey = "first", presentGroupKeys = setOf("first"))).isEqualTo(idle())

        tracker.requestUserTurnAnchor()
        assertThat(
            tracker.syncSnapshot(
                latestUserGroupKey = "second",
                presentGroupKeys = setOf("second"),
                turnTopAnchorEnabled = false,
                streamScrollMode = ChatStreamScrollMode.STAY_AT_TURN_START,
            ),
        ).isEqualTo(TurnAnchorResolution(null, true, ChatAutoFollowState.READING_HOLD))
        assertThat(tracker.syncSnapshot(latestUserGroupKey = "second", presentGroupKeys = setOf("second"))).isEqualTo(idle())
    }

    private fun idle(activeAnchor: String? = null) = TurnAnchorResolution(activeAnchor, false, null)

    private fun ChatTurnAnchorTracker.syncSnapshot(
        isLoading: Boolean = false,
        latestUserGroupKey: String? = null,
        presentGroupKeys: Set<String> = emptySet(),
        turnTopAnchorEnabled: Boolean = true,
        streamScrollMode: ChatStreamScrollMode = ChatStreamScrollMode.FOLLOW_TAIL,
        allowAutomaticAdvance: Boolean = false,
        @Suppress("UNUSED_PARAMETER") useTestDefaults: Unit = Unit,
    ): TurnAnchorResolution =
        sync(
            isLoading = isLoading,
            latestUserGroupKey = latestUserGroupKey,
            presentGroupKeys = presentGroupKeys,
            turnTopAnchorEnabled = turnTopAnchorEnabled,
            streamScrollMode = streamScrollMode,
            allowAutomaticAdvance = allowAutomaticAdvance,
        )

    private fun cushion(
        enabled: Boolean = true,
        anchoredListIndex: Int = 5,
        lastContentListIndex: Int = 7,
        firstVisibleItemIndex: Int = 0,
        lastVisibleItemIndex: Int = 7,
        anchoredItemOffsetPx: Int? = null,
        lastContentItemBottomPx: Int? = null,
        contentAreaHeightPx: Int = 600,
        previousCushionPx: Int = 123,
        provisionalTurnHeightPx: Int = 80,
        viewportEndOffsetPx: Int = contentAreaHeightPx,
        anchorScrollPending: Boolean = false,
    ): Int = resolveTurnTopAnchorCushionPx(
        enabled = enabled,
        anchoredListIndex = anchoredListIndex,
        lastContentListIndex = lastContentListIndex,
        firstVisibleItemIndex = firstVisibleItemIndex,
        lastVisibleItemIndex = lastVisibleItemIndex,
        anchoredItemOffsetPx = anchoredItemOffsetPx,
        lastContentItemBottomPx = lastContentItemBottomPx,
        contentAreaHeightPx = contentAreaHeightPx,
        anchorTopGapPx = 12,
        baseBottomSpacerPx = 28,
        previousCushionPx = previousCushionPx,
        provisionalTurnHeightPx = provisionalTurnHeightPx,
        viewportEndOffsetPx = viewportEndOffsetPx,
        anchorScrollPending = anchorScrollPending,
    )
}
