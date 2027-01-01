package com.promenar.infinity.ui.chat

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class LedMorphFilamentsTest {
    @Test
    fun `环带接缝反向对应首列的各条轨道`() {
        val columns = mobiusLedColumns(1f)
        val light = LedMorphFilaments(columns)
        for (lane in 0 until MobiusLedLanes) {
            assertThat(light.index(columns, lane)).isEqualTo(light.index(0, MobiusLedLanes - 1 - lane))
            assertThat(light.index(columns - 1, lane)).isEqualTo((columns - 1) * MobiusLedLanes + lane)
        }
    }

    @Test
    fun `小预览和高密度画布采样完整且字形与环带的亮度有界`() {
        for (scale in listOf(.25f, 1f, 2.5f)) {
            val columns = mobiusLedColumns(scale)
            val light = LedMorphFilaments(columns)
            for (i in 0 until columns * MobiusLedLanes) {
                assertThat(light.sample(i, 0f, 0f, 0f, 0f, .2f, 0f)).isWithin(.0001f).of(.19f)
                val far = light.sample(i, 0f, 0f, 1f, 0f, 1f, 0f)
                val near = light.sample(i, 0f, 0f, 1f, 1f, 1f, 0f)
                assertThat(far).isGreaterThan(0f)
                assertThat(near).isGreaterThan(far)
                assertThat(near).isLessThan(.4f)
            }
        }
    }
}
