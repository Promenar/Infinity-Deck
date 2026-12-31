package com.promenar.infinity.ui.settings

import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import com.google.common.truth.Truth.assertThat
import org.junit.Test

/** 验证 [TokenUsageTrend] 静态潮汐离屏缓存的垂直外扩边界，确保底缘 5dp 光晕零裁切且对齐零偏移。 */
class TokenUsageTrendCacheTest {

    @Test
    fun `tidePlotLayerBounds 上下对称预留安全边距并向上抵消 topLeft`() {
        val (size, topLeft) = tidePlotLayerBounds(widthPx = 975.2f, heightPx = 441.1f, verticalPadPx = 8.4f)
        assertThat(topLeft).isEqualTo(IntOffset(0, -9))
        assertThat(size).isEqualTo(IntSize(976, 442 + 18))
    }

    @Test
    fun `tidePlotLayerBounds 对零尺寸输入安全返回零尺寸`() {
        val (size, topLeft) = tidePlotLayerBounds(widthPx = 0f, heightPx = 0f, verticalPadPx = 9f)
        assertThat(size).isEqualTo(IntSize(0, 0))
        assertThat(topLeft).isEqualTo(IntOffset(0, -9))
    }
}
