package com.promenar.infinity.ui.common

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class TextActionLayoutTest {
    @Test fun `文字操作按实际宽度对齐尾部且边界恰好放得下`() {
        assertThat(actionRowStart(listOf(56, 82, 104), 8, 320)).isEqualTo(62)
        assertThat(actionRowStart(listOf(56, 82, 104), 8, 258)).isEqualTo(0)
        assertThat(actionRowStart(listOf(56, 82, 104), 8, 257)).isNull()
        assertThat(actionRowStart(listOf(Int.MAX_VALUE, 88), 8, 320)).isNull()
        assertThat(actionRowStart(listOf(67), 12, 300)).isEqualTo(233)
    }

    @Test fun `紧凑按钮独立于命中高度且桌面更紧凑`() {
        assertThat(textActionHeight(desktop = false, compact = true).value).isEqualTo(32f)
        assertThat(textActionHeight(desktop = false, compact = false).value).isEqualTo(34f)
        assertThat(textActionHeight(desktop = true, compact = true).value).isEqualTo(28f)
        assertThat(textActionHeight(desktop = true, compact = false).value).isEqualTo(30f)
    }
}
