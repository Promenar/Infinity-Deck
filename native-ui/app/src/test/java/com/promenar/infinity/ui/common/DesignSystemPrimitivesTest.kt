package com.promenar.infinity.ui.common

import com.google.common.truth.Truth.assertThat
import com.promenar.infinity.ui.theme.InfinityShapeTokens
import org.junit.Test

class DesignSystemPrimitivesTest {

    @Test
    fun `normalizeProgressFraction 裁剪越界与 NaN 输入`() {
        assertThat(normalizeProgressFraction(Float.NaN)).isEqualTo(0f)
        assertThat(normalizeProgressFraction(-0.5f)).isEqualTo(0f)
        assertThat(normalizeProgressFraction(0f)).isEqualTo(0f)
        assertThat(normalizeProgressFraction(0.68f)).isWithin(1e-5f).of(0.68f)
        assertThat(normalizeProgressFraction(1f)).isEqualTo(1f)
        assertThat(normalizeProgressFraction(1.8f)).isEqualTo(1f)
    }

    @Test
    fun `语义圆角令牌包含全部核心场景别名`() {
        assertThat(InfinityShapeTokens.Chip).isNotNull()
        assertThat(InfinityShapeTokens.Field).isNotNull()
        assertThat(InfinityShapeTokens.ListGroup).isNotNull()
        assertThat(InfinityShapeTokens.SheetTop).isNotNull()
        assertThat(InfinityShapeTokens.Capsule).isNotNull()
    }
}
