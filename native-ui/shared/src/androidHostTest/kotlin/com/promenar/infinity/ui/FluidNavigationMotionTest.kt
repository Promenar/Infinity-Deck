package com.promenar.infinity.ui

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class FluidNavigationMotionTest {
    @Test
    fun `五入口按正式顺序展示且保留录音回放的返回层级`() {
        assertThat(AppTab.entries.map { it.name })
            .containsExactly("CHAT", "THEATER", "LIBRARY", "RECORDING", "SETTINGS")
            .inOrder()
        assertThat(bottomDockVisible(AppTab.RECORDING, emptyList(), false)).isTrue()
        assertThat(
                bottomDockVisible(
                    AppTab.RECORDING,
                    emptyList(),
                    false,
                    recordingDetailVisible = true,
                )
            )
            .isFalse()
        assertThat(
                bottomDockVisible(
                    AppTab.SETTINGS,
                    emptyList(),
                    false,
                    recordingDetailVisible = true,
                )
            )
            .isTrue()
    }

    @Test
    fun `变宽与连续切换保持分区连续且触摸命中实际入口`() {
        for (span in listOf(240f, 270f, 310f, 340f, 420f)) {
            for (from in 0..4) for (to in 0..4) for (tick in 0..20) {
                val mix = FloatArray(5)
                mix[from] += 1f - tick / 20f
                mix[to] += tick / 20f
                val slots = IslandSlots(span, 42f, mix)
                var end = 0f
                for (i in 0..4) {
                    assertThat(slots.start(i)).isWithin(.001f).of(end)
                    assertThat(slots.width(i)).isAtLeast(47.999f)
                    assertThat(slots.hit(end + .1f)).isEqualTo(i)
                    end += slots.width(i)
                    assertThat(slots.hit(end - .1f)).isEqualTo(i)
                    assertThat(slots.index(slots.center(i))).isWithin(.001f).of(i.toFloat())
                }
                assertThat(end).isWithin(.001f).of(span)
                assertThat(slots.hit(-30f)).isEqualTo(0)
                assertThat(slots.hit(span + 30f)).isEqualTo(4)
            }
        }
    }
}
