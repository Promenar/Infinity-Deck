package com.promenar.infinity.ui.chat.components

import androidx.compose.ui.unit.dp
import com.google.common.truth.Truth.assertThat
import com.promenar.infinity.ui.chat.ScopeScreenSpec
import org.junit.Test

class RunDockLayoutTest {

    @Test
    fun `外屏浮岛 328dp 带步数与计时时为文字预留更宽空间并让点阵屏平滑收缩`() {
        val withMeta = runDockScopeWidth(maxWidth = 328.dp, fontScale = 1.0f, hasLeading = false, hasMeta = true)
        val withoutMeta = runDockScopeWidth(maxWidth = 328.dp, fontScale = 1.0f, hasLeading = false, hasMeta = false)
        assertThat(withMeta).isLessThan(withoutMeta)
        assertThat(withMeta.value).isAtLeast(ScopeScreenSpec.MinWidthDp)
        assertThat(withMeta.value).isAtMost(ScopeScreenSpec.MaxWidthDp)
    }

    @Test
    fun `超窄栏 280dp 叠加 1_3x 大字号与前置任务圆环时点阵屏收缩至最小合法宽不越界`() {
        val width = runDockScopeWidth(maxWidth = 280.dp, fontScale = 1.3f, hasLeading = true, hasMeta = true)
        assertThat(width).isEqualTo(ScopeScreenSpec.MinWidthDp.dp)
    }

    @Test
    fun `折叠屏展开内屏宽度充裕时点阵屏保持上限宽`() {
        val width = runDockScopeWidth(maxWidth = 640.dp, fontScale = 1.0f, hasLeading = false, hasMeta = true)
        assertThat(width).isEqualTo(ScopeScreenSpec.MaxWidthDp.dp)
    }
}
