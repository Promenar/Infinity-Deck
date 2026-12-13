package com.promenar.infinity.ui

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class FluidNavigationMotionTest {
    @Test
    fun `Bettbox 式底栏为选中项分配更宽但稳定的布局权重`() {
        // 四格主底栏下选中项需要 2.2 权重，保证窄屏 1.35x 大字号英文标签也不截断。
        assertThat(bottomNavigationTabWeight(selected = true)).isEqualTo(2.2f)
        assertThat(bottomNavigationTabWeight(selected = false)).isEqualTo(1f)
    }
}
