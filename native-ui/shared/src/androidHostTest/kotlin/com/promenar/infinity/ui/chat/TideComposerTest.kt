package com.promenar.infinity.ui.chat

import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.unit.LayoutDirection
import com.google.common.truth.Truth.assertThat
import org.junit.Test

class TideComposerTest {
    @Test fun `附件菜单与加号尾缘及缩放原点同步镜像`() {
        val ltr = attachmentMenuAnchor(LayoutDirection.Ltr)
        val rtl = attachmentMenuAnchor(LayoutDirection.Rtl)
        assertThat(ltr.left(Rect(325f, 700f, 365f, 740f), 220, 390, 8)).isEqualTo(145)
        assertThat(rtl.left(Rect(25f, 700f, 65f, 740f), 220, 390, 8)).isEqualTo(25)
        assertThat(ltr.pivot).isGreaterThan(0.9f)
        assertThat(rtl.pivot).isLessThan(0.1f)
    }

    @Test fun `窄屏和未完成布局时仍将弹出卡片限制在窗口内`() {
        assertThat(attachmentMenuAnchor(LayoutDirection.Ltr).left(Rect.Zero, 220, 320, 8)).isEqualTo(8)
        assertThat(attachmentMenuAnchor(LayoutDirection.Rtl).left(Rect(310f, 0f, 350f, 40f), 220, 320, 8)).isEqualTo(92)
        assertThat(attachmentMenuAnchor(LayoutDirection.Ltr).left(Rect.Zero, 200, 12, 8)).isEqualTo(8)
    }

    @Test fun `发送键始终正圆且不改变共享输入框的默认样式`() {
        assertThat(TideComposerStyle.sendCorner).isNull()
        assertThat(TideComposerStyle.toolbarTray).isFalse()
        assertThat(TideComposerStyle.chipOutline).isTrue()
        assertThat(ComposerIslandStyle().chipOutline).isFalse()
    }
}
