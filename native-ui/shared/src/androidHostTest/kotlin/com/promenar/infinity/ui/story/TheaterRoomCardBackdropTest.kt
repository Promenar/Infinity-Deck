package com.promenar.infinity.ui.story

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class TheaterRoomCardBackdropTest {
    @Test
    fun `固定头像列对 0 到 9 人正确划分单人、多行网格与超额计数`() {
        assertThat(computeAvatarColumnLayout(0)).isEqualTo(
            TheaterAvatarColumnLayout(isSingle = true, visibleCount = 0, overflowCount = 0, rowCount = 0),
        )
        assertThat(computeAvatarColumnLayout(1)).isEqualTo(
            TheaterAvatarColumnLayout(isSingle = true, visibleCount = 1, overflowCount = 0, rowCount = 1),
        )
        assertThat(computeAvatarColumnLayout(2)).isEqualTo(
            TheaterAvatarColumnLayout(isSingle = false, visibleCount = 2, overflowCount = 0, rowCount = 1),
        )
        assertThat(computeAvatarColumnLayout(3)).isEqualTo(
            TheaterAvatarColumnLayout(isSingle = false, visibleCount = 3, overflowCount = 0, rowCount = 2),
        )
        assertThat(computeAvatarColumnLayout(6)).isEqualTo(
            TheaterAvatarColumnLayout(isSingle = false, visibleCount = 6, overflowCount = 0, rowCount = 3),
        )
        assertThat(computeAvatarColumnLayout(7)).isEqualTo(
            TheaterAvatarColumnLayout(isSingle = false, visibleCount = 5, overflowCount = 2, rowCount = 3),
        )
        assertThat(computeAvatarColumnLayout(9)).isEqualTo(
            TheaterAvatarColumnLayout(isSingle = false, visibleCount = 5, overflowCount = 4, rowCount = 3),
        )
    }

    @Test
    fun `斜角平行四边形拼图切片保持单调衔接且全宽边界合法`() {
        for (count in 2..4) {
            val slices = computeSlantedCollageSlices(widthPx = 600f, heightPx = 300f, count = count)
            assertThat(slices).hasSize(count)
            slices.forEach { slice ->
                assertThat(slice.boxLeft).isAtLeast(0f)
                assertThat(slice.boxWidth).isGreaterThan(0f)
                assertThat(slice.boxLeft + slice.boxWidth).isAtMost(600.01f)
                assertThat(slice.topRight).isGreaterThan(slice.topLeft)
                assertThat(slice.bottomRight).isGreaterThan(slice.bottomLeft)
            }
            // 第一片左缘带斜角（顶左 > 底左），最后一片右缘贴紧容器右边界
            assertThat(slices.first().topLeft).isGreaterThan(slices.first().bottomLeft)
            assertThat(slices.last().topRight).isEqualTo(600f)
            assertThat(slices.last().bottomRight).isEqualTo(600f)
            // 相邻切片微叠 1px 防抗锯齿缝隙且单调右移
            for (i in 0 until count - 1) {
                assertThat(slices[i + 1].topLeft).isGreaterThan(slices[i].topLeft)
                assertThat(slices[i].topRight).isGreaterThan(slices[i + 1].topLeft)
            }
        }
    }

    @Test
    fun `无效尺寸或空数量返回空切片且不抛异常`() {
        assertThat(computeSlantedCollageSlices(0f, 300f, 3)).isEmpty()
        assertThat(computeSlantedCollageSlices(600f, 0f, 3)).isEmpty()
        assertThat(computeSlantedCollageSlices(600f, 300f, 0)).isEmpty()
    }
}
