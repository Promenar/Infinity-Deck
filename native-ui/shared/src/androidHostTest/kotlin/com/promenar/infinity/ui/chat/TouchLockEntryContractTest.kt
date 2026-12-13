package com.promenar.infinity.ui.chat

import com.google.common.truth.Truth.assertThat
import com.promenar.infinity.util.findNativeUiRoot
import com.promenar.infinity.util.resolveSharedSource
import org.junit.Test

/** 触摸锁入口：窄窗口在顶栏 ⋮ 左侧，宽窗口在检视器卡片底栏与边缘条，运行坞里不再放锁。 */
class TouchLockEntryContractTest {
    private val screen = resolveSharedSource(findNativeUiRoot(), "ui/chat/ChatScreen.kt").readText(Charsets.UTF_8)

    @Test
    fun `宽窗口检视器的卡片与边缘条在生成中都提供触摸锁`() {
        val entry = "onLockTouch = actions.onLockTouch.takeIf { uiState.isGenerating && !platformCapabilities.isDesktop }"
        val card = screen.substringAfter("ChatInspectorCard(").substringBefore(") {")
        val strip = screen.substringAfter("ChatInspectorStrip(").substringBefore("\n                        )")
        assertThat(card).contains(entry)
        assertThat(strip).contains(entry)
        assertThat(screen).contains(entry)
    }

    @Test
    fun `窄窗口的锁在顶栏，只在生成中可点；运行坞不再接锁`() {
        assertThat(screen).contains("val showTouchLock = !platformCapabilities.isDesktop && !inspectorMode")
        assertThat(screen).contains("touchLock = if (showTouchLock) ChatTopBarTouchLock(enabled = uiState.isGenerating, onLock = actions.onLockTouch) else null")
        val dock = screen.substringAfter("components.RunDockRow(").substringBefore("\n                                    )")
        assertThat(dock).doesNotContain("onLockTouch")
    }
}
