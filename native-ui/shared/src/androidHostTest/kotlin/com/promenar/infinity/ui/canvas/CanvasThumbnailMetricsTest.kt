package com.promenar.infinity.ui.canvas

import androidx.compose.ui.unit.Constraints
import com.google.common.truth.Truth.assertThat
import org.junit.Test

class CanvasThumbnailMetricsTest {

    @Test
    fun `折叠屏双侧栏挤压导致零宽有高约束时返回 null 而不溢出崩溃`() {
        val zeroWidthConstraints = Constraints.fixed(width = 0, height = 560)
        assertThat(resolveCanvasThumbnailMetrics(zeroWidthConstraints, virtualWidthPx = 1105)).isNull()
    }

    @Test
    fun `极窄过渡宽度时虚拟高度钳制在安全范围内且可构建 Constraints_fixed`() {
        val narrow = Constraints.fixed(width = 1, height = 600)
        val metrics = resolveCanvasThumbnailMetrics(narrow, virtualWidthPx = 1105)
        assertThat(metrics).isNotNull()
        val fixed = Constraints.fixed(metrics!!.virtualWidthPx, metrics.virtualHeightPx)
        assertThat(fixed.maxWidth).isEqualTo(1105)
        assertThat(fixed.maxHeight).isIn(1..8_192)
    }

    @Test
    fun `常规尺寸按比例精确计算虚拟高度与缩放因子`() {
        val normal = Constraints.fixed(width = 552, height = 345)
        val metrics = resolveCanvasThumbnailMetrics(normal, virtualWidthPx = 1104)
        assertThat(metrics).isNotNull()
        assertThat(metrics!!.scale).isWithin(0.001f).of(0.5f)
        assertThat(metrics.virtualHeightPx).isEqualTo(690)
    }

    @Test
    fun `无界约束退回默认 16 比 10 比例`() {
        val unbounded = Constraints()
        val metrics = resolveCanvasThumbnailMetrics(unbounded, virtualWidthPx = 1104)
        assertThat(metrics).isNotNull()
        assertThat(metrics!!.frameWidth).isEqualTo(1104)
        assertThat(metrics.frameHeight).isEqualTo(690)
        assertThat(metrics.virtualHeightPx).isEqualTo(690)
    }
}
