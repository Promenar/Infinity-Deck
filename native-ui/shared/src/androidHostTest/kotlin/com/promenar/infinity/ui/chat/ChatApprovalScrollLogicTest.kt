package com.promenar.infinity.ui.chat

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class ChatApprovalScrollLogicTest {
    @Test
    fun `尾部索引按 LazyColumn 实际顺序累加`() {
        val none = resolveChatTrailingItemIndices(
            pipelineGroupCount = 4,
            hasCompression = false,
            hasQuestion = false,
            hasSecretInput = false,
            hasBranchPlan = false,
        )
        assertThat(none.compression).isEqualTo(4)
        assertThat(none.question).isEqualTo(4)
        assertThat(none.secretInput).isEqualTo(4)
        assertThat(none.branchPlan).isEqualTo(4)
        assertThat(none.approval).isEqualTo(4)

        val all = resolveChatTrailingItemIndices(
            pipelineGroupCount = 4,
            hasCompression = true,
            hasQuestion = true,
            hasSecretInput = true,
            hasBranchPlan = true,
        )
        assertThat(all.compression).isEqualTo(4)
        assertThat(all.question).isEqualTo(5)
        assertThat(all.secretInput).isEqualTo(6)
        assertThat(all.branchPlan).isEqualTo(7)
        assertThat(all.approval).isEqualTo(8)

        val partial = resolveChatTrailingItemIndices(
            pipelineGroupCount = 6,
            hasCompression = false,
            hasQuestion = true,
            hasSecretInput = false,
            hasBranchPlan = true,
            hasSubmission = true,
        )
        assertThat(partial.question).isEqualTo(6)
        assertThat(partial.branchPlan).isEqualTo(7)
        assertThat(partial.submission).isEqualTo(8)
        assertThat(partial.approval).isEqualTo(9)
    }

    @Test
    fun `自动跟随目标涵盖问答卡等尾部交互卡，且内联输入聚焦时优先锚定焦点卡片`() {
        val lastGroup = 3
        val questionOnly = resolveChatTrailingItemIndices(
            pipelineGroupCount = 4,
            hasCompression = false,
            hasQuestion = true,
            hasSecretInput = false,
            hasBranchPlan = false,
        )
        // 仅有问答卡时必须跟随问答卡，不能停留在上方消息组，否则软键盘弹出时自定义输入框会被遮挡。
        assertThat(
            resolveChatFollowTargetIndex(
                lastGroupListIndex = lastGroup,
                indices = questionOnly,
                hasCompression = false,
                hasQuestion = true,
                hasSecretInput = false,
                hasBranchPlan = false,
                hasSubmission = false,
                hasApproval = false,
            ),
        ).isEqualTo(questionOnly.question)

        val allCards = resolveChatTrailingItemIndices(
            pipelineGroupCount = 4,
            hasCompression = true,
            hasQuestion = true,
            hasSecretInput = true,
            hasBranchPlan = true,
            hasSubmission = true,
        )
        // 默认跟随最底端可见交互卡（审批卡优先于提交中/分支/保密/问答/压缩反馈）。
        assertThat(
            resolveChatFollowTargetIndex(
                lastGroupListIndex = lastGroup,
                indices = allCards,
                hasCompression = true,
                hasQuestion = true,
                hasSecretInput = true,
                hasBranchPlan = true,
                hasSubmission = true,
                hasApproval = true,
            ),
        ).isEqualTo(allCards.approval)

        // 当用户正在异步问答卡的自定义输入框打字时，即使下方存在审批卡也优先锚定问答卡。
        assertThat(
            resolveChatFollowTargetIndex(
                lastGroupListIndex = lastGroup,
                indices = allCards,
                hasCompression = true,
                hasQuestion = true,
                hasSecretInput = true,
                hasBranchPlan = true,
                hasSubmission = true,
                hasApproval = true,
                focusedInlineTarget = ChatInlineInputTarget.QUESTION,
            ),
        ).isEqualTo(allCards.question)

        // 焦点落在保密输入卡时优先锚定保密输入卡；若该卡片已收起则自动回退到最底端可见项。
        assertThat(
            resolveChatFollowTargetIndex(
                lastGroupListIndex = lastGroup,
                indices = allCards,
                hasCompression = true,
                hasQuestion = true,
                hasSecretInput = true,
                hasBranchPlan = true,
                hasSubmission = true,
                hasApproval = true,
                focusedInlineTarget = ChatInlineInputTarget.SECRET_INPUT,
            ),
        ).isEqualTo(allCards.secretInput)

        assertThat(
            resolveChatFollowTargetIndex(
                lastGroupListIndex = lastGroup,
                indices = allCards,
                hasCompression = false,
                hasQuestion = false,
                hasSecretInput = false,
                hasBranchPlan = false,
                hasSubmission = true,
                hasApproval = false,
                focusedInlineTarget = ChatInlineInputTarget.QUESTION,
            ),
        ).isEqualTo(allCards.submission)
    }

    @Test
    fun `内联输入框保持焦点且用户曾上滑时，仅在软键盘重新抬升时恢复跟随`() {
        assertThat(
            shouldRevealInlineInputOnImeChange(
                previousImeBottomPx = 0,
                currentImeBottomPx = 320,
                autoFollowEnabled = false,
            ),
        ).isTrue()
        // 键盘稳态或收起时不打断用户向上翻阅历史。
        assertThat(
            shouldRevealInlineInputOnImeChange(
                previousImeBottomPx = 950,
                currentImeBottomPx = 950,
                autoFollowEnabled = false,
            ),
        ).isFalse()
        assertThat(
            shouldRevealInlineInputOnImeChange(
                previousImeBottomPx = 950,
                currentImeBottomPx = 0,
                autoFollowEnabled = false,
            ),
        ).isFalse()
        // 已开启自动跟随时由主几何流直接处理，不重复触发。
        assertThat(
            shouldRevealInlineInputOnImeChange(
                previousImeBottomPx = 0,
                currentImeBottomPx = 320,
                autoFollowEnabled = true,
            ),
        ).isFalse()
    }

    @Test
    fun `短卡对齐底边，超长审批卡开启顶边保护时不把当前项顶出视口`() {
        assertThat(
            computeScrollIntoViewDelta(
                itemOffset = 600,
                itemSize = 200,
                viewportStart = 0,
                targetBottom = 850,
                preserveTop = true,
            ),
        ).isEqualTo(0)

        assertThat(
            computeScrollIntoViewDelta(
                itemOffset = 500,
                itemSize = 400,
                viewportStart = 0,
                targetBottom = 800,
                preserveTop = false,
            ),
        ).isEqualTo(100)

        // 展开后的审批卡高于可用视口：itemOffset=200，targetBottom=800，total bottom=1400；
        // 若不保护顶边会滚动 +600 把顶部当前待批调用顶出视口；开启保护后最多滚 +200 让顶边齐平 viewportStart=0。
        assertThat(
            computeScrollIntoViewDelta(
                itemOffset = 200,
                itemSize = 1200,
                viewportStart = 0,
                targetBottom = 800,
                preserveTop = true,
            ),
        ).isEqualTo(200)

        // 当顶边已经贴顶（或更上方）时不再继续向下滚走。
        assertThat(
            computeScrollIntoViewDelta(
                itemOffset = -40,
                itemSize = 1200,
                viewportStart = 0,
                targetBottom = 800,
                preserveTop = true,
            ),
        ).isEqualTo(0)
    }
}
