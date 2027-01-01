package com.promenar.infinity.ui.chat

import com.google.common.truth.Truth.assertThat
import com.promenar.infinity.data.model.ExecutionStep
import com.promenar.infinity.data.model.Message
import com.promenar.infinity.data.model.MessageRole
import org.junit.Test

class ChatDirectoryPruneAndExecutionTest {

    @Test
    fun `isDirectoryTailGrowthOnly 仅对相同序列或纯粹末尾追加返回 true`() {
        assertThat(isDirectoryTailGrowthOnly(listOf("u1", "a1"), listOf("u1", "a1"))).isTrue()
        assertThat(isDirectoryTailGrowthOnly(listOf("u1", "a1"), listOf("u1", "a1", "u2", "a2"))).isTrue()
        assertThat(isDirectoryTailGrowthOnly(emptyList(), listOf("u1"))).isTrue()

        // 收缩、中间替换或顺序变化都必须判定为非尾部增长。
        assertThat(isDirectoryTailGrowthOnly(listOf("u1", "a1", "u2"), listOf("u1", "a1"))).isFalse()
        assertThat(isDirectoryTailGrowthOnly(listOf("u1", "a1"), listOf("u1", "a1_new"))).isFalse()
        assertThat(isDirectoryTailGrowthOnly(listOf("u1", "u2"), listOf("u2", "u1"))).isFalse()
    }

    @Test
    fun `pruneToValidMessageIds 同步剔除已替换回答与已删轮次并重算编号和长度`() {
        val initial = listOf(
            Message("u1", MessageRole.USER, "问题一"),
            Message("a1", MessageRole.ASSISTANT, "旧回答一"),
            Message("u2", MessageRole.USER, "问题二"),
            Message("a2_old", MessageRole.ASSISTANT, "待替换回答"),
            Message("u3", MessageRole.USER, "问题三"),
            Message("a3", MessageRole.ASSISTANT, "回答三"),
        )
        val index = chatDirectoryIndex(initial)
        assertThat(index.turns).hasSize(3)

        // 重生成第二轮（移除 a2_old）并截断第三轮（移除 u3, a3）
        val pruned = index.pruneToValidMessageIds(setOf("u1", "a1", "u2"))

        assertThat(pruned.turns.map { it.key }).containsExactly("u1", "u2").inOrder()
        assertThat(pruned.turns[0].answers).containsExactly("旧回答一")
        assertThat(pruned.turns[1].answers).isEmpty()
        assertThat(pruned.numbers).containsExactly("u1", 1, "u2", 2).inOrder()
        assertThat(pruned.indexById).containsExactly("u1", 0, "a1", 0, "u2", 1)
        assertThat(pruned.lengths).containsExactly("问题一".length + "旧回答一".length, "问题二".length).inOrder()
        assertThat(searchDirectoryTurns(pruned.turns, "待替换回答")).isEmpty()
    }

    @Test
    fun `executionFixedFontSizeSp 随 fontScale 单调收敛在 minSp 与 baseSp 区间内`() {
        val normal = executionFixedFontSizeSp(fontScale = 1.0f, baseSp = 19f, minSp = 10f)
        val medium = executionFixedFontSizeSp(fontScale = 1.15f, baseSp = 19f, minSp = 10f)
        val large = executionFixedFontSizeSp(fontScale = 1.30f, baseSp = 19f, minSp = 10f)
        val huge = executionFixedFontSizeSp(fontScale = 1.80f, baseSp = 19f, minSp = 10f)

        assertThat(normal).isEqualTo(19f)
        assertThat(medium).isLessThan(normal)
        assertThat(large).isLessThan(medium)
        assertThat(huge).isEqualTo(10f)
    }

    @Test
    fun `hasPotentialPlanCalls 对普通消息快速短路并在出现计划步骤时命中`() {
        val plain = listOf(
            Message("u1", MessageRole.USER, "你好"),
            Message("a1", MessageRole.ASSISTANT, "普通回复"),
        )
        assertThat(hasPotentialPlanCalls(plain)).isFalse()

        val withPlan = listOf(
            Message("u1", MessageRole.USER, "做个计划"),
            Message(
                id = "a1",
                role = MessageRole.ASSISTANT,
                content = "好的",
                executionSteps = listOf(
                    ExecutionStep(
                        id = "s1",
                        type = "tool_call",
                        toolName = "initialize_plan",
                    ),
                ),
            ),
        )
        assertThat(hasPotentialPlanCalls(withPlan)).isTrue()
    }
}
