package com.promenar.infinity.ui.chat

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class ChatTurnMeterTest {
    @Test fun 空数据或没有空间时不生成刻度() {
        assertThat(chatTurnBins(emptyList(), 10)).isEmpty()
        assertThat(chatTurnBins(listOf(3, 2), 0)).isEmpty()
        assertThat(chatTurnBins(listOf(-1, 0), 2).toList()).containsExactly(0f, 0f)
    }

    @Test fun 刻度不补空位并按长度平方根归一化() {
        assertThat(chatTurnBins(listOf(0, 1, 4, 16), 100).toList())
            .containsExactly(0f, .25f, .5f, 1f).inOrder()
        assertThat(chatTurnBins(listOf(Int.MAX_VALUE, Int.MAX_VALUE), 1).single()).isEqualTo(1f)
    }

    @Test fun 分箱按每格平均值取平方根并保留两端() {
        // 五轮压到三格时按最近位置归箱，三格均值为 1、4、16。
        assertThat(chatTurnBins(listOf(1, 2, 6, 12, 20), 3).toList())
            .containsExactly(.25f, .5f, 1f).inOrder()
    }

    @Test fun 拖动按真实轮次定位且首尾留白吸附端点() {
        assertThat(chatTurnAt(-10f, 238f, 19f, 1001)).isEqualTo(0)
        assertThat(chatTurnAt(19f, 238f, 19f, 1001)).isEqualTo(0)
        assertThat(chatTurnAt(119f, 238f, 19f, 1001)).isEqualTo(500)
        assertThat(chatTurnAt(119.2f, 238f, 19f, 1001)).isEqualTo(501)
        assertThat(chatTurnAt(219f, 238f, 19f, 1001)).isEqualTo(1000)
        assertThat(chatTurnAt(300f, 238f, 19f, 1001)).isEqualTo(1000)
    }

    @Test fun 零高度或单轮时定位不越界() {
        assertThat(chatTurnAt(0f, 0f, 19f, 2)).isEqualTo(0)
        assertThat(chatTurnAt(80f, 100f, 19f, 1)).isEqualTo(0)
        assertThat(chatTurnAt(80f, 100f, 19f, 0)).isEqualTo(0)
    }

    @Test fun 微调每十五个密度像素一轮且五轮后双向加速() {
        assertThat(chatTurnFineIndex(50, 15f, 100)).isEqualTo(51)
        assertThat(chatTurnFineIndex(50, -75f, 100)).isEqualTo(45)
        assertThat(chatTurnFineIndex(50, 150f, 100)).isEqualTo(64)
        assertThat(chatTurnFineIndex(50, -150f, 100)).isEqualTo(37)
        assertThat(chatTurnFineIndex(2, -130f, 100)).isEqualTo(0)
        assertThat(chatTurnFineIndex(98, 130f, 100)).isEqualTo(99)
    }
}
