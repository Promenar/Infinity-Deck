package com.promenar.infinity.ui.rag

import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.api.Test

class DocFlowLensTest {
    private fun headings(count: Int, nested: Boolean = false) = List(count) {
        DocFlowPart(it * 100, "章节 $it", if (nested && it % 100 == 0) 1 else 2, "")
    }

    @Test
    fun `同一位置优先高层标题且密集单级目录退回连续刻度`() {
        for (slots in listOf(22, 32, 100)) {
            val sparse = meterGrid(1600, headings(16), slots)
            assertThat(sparse.size).isEqualTo(slots + 1)
            assertThat(sparse.count { it > 0 }).isEqualTo(16)
            assertThat(meterGrid(100_000, headings(1000), slots).sum()).isEqualTo(0)
            val nested = meterGrid(100_000, headings(1000, nested = true), slots)
            for (i in 0..9) {
                assertThat(nested[(i * slots / 10f + .5f).toInt()]).isEqualTo(1)
            }
            assertThat(meterGrid(100_000, headings(10), slots).count { it > 0 }).isAtMost(2)
            assertThat(meterGrid(0, emptyList(), slots).sum()).isEqualTo(0)
        }
    }

    @Test
    fun `放大后允许逐项微调且两端不越界`() {
        assertThat(lensRank(500, 14f, 1000)).isEqualTo(501f)
        assertThat(lensRank(500, -14f, 1000)).isEqualTo(499f)
        assertThat(lensRank(0, -100f, 1000)).isEqualTo(0f)
        assertThat(lensRank(999, 100f, 1000)).isEqualTo(999f)
        assertThat(lensRank(1, 50f, 1)).isEqualTo(0f)
        assertThat(lensRank(0, 100f, 0)).isEqualTo(0f)
    }

    @Test
    fun `正文首屏定位区分标题与首段并保护空文本`() {
        assertThat(readerOffset(null, 8, 30)).isEqualTo(0)
        val part = DocFlowPart(50, "", 0, "abcdefghij")
        assertThat(readerOffset(part, 0, 0)).isEqualTo(50)
        assertThat(readerOffset(part, 50, 100)).isEqualTo(55)
        assertThat(readerOffset(part, 100, 100)).isEqualTo(59)
        assertThat(readerOffset(DocFlowPart(10, "", 0, ""), 80, 70)).isEqualTo(10)
    }
}
