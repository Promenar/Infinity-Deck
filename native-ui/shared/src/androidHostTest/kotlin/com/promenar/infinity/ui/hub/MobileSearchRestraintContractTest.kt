package com.promenar.infinity.ui.hub

import com.google.common.truth.Truth.assertThat
import com.promenar.infinity.ui.common.TouchQuickFind
import com.promenar.infinity.util.findNativeUiRoot
import com.promenar.infinity.util.resolveSharedSource
import org.junit.Test

/**
 * 契约与行为测试：锁死移动端首页原地单行展开搜索、禁止搜索回退为上滑面板，
 * 以及方案 A（移除手机竖屏聊天 ⋮ 菜单冗余入口、宽屏与全 Tab Ctrl+K 采用顶部悬浮浮层）。
 */
class MobileSearchRestraintContractTest {
    private val nativeUiRoot = findNativeUiRoot()

    @Test
    fun `首页对话搜索就地原地展开且不得被快速查找上滑面板劫持`() {
        val hub = resolveSharedSource(nativeUiRoot, "ui/hub/AgentHubScreen.kt").readText()
        assertThat(hub).doesNotContain("finder.visible = true")
        assertThat(hub).contains("searchPlaceholder = stringResource(Res.string.hub_search_placeholder)")

        val tabHeader = resolveSharedSource(nativeUiRoot, "ui/common/InfinityTabHeader.kt").readText()
        assertThat(tabHeader).contains("AnimatedContent(")
        assertThat(tabHeader).contains("expandHorizontally(")
        assertThat(tabHeader).contains("borderless = true")
        assertThat(tabHeader).doesNotContain("AnimatedVisibility(visible = searchActive)")
    }

    @Test
    fun `Android全局快速查找彻底废除底部上滑面板并覆盖全部主工作区与会话页`() {
        val quickFinder = resolveSharedSource(nativeUiRoot, "navigation/AndroidQuickFinder.kt").readText()
        assertThat(quickFinder).doesNotContain("InfinityModalSheet")
        assertThat(quickFinder).doesNotContain("InfinityBottomSheet")
        assertThat(quickFinder).doesNotContain("ModalBottomSheet")
        assertThat(quickFinder).contains("route == NavDestinations.CHAT_HERO || route == NavDestinations.MAIN_TAB_SCAFFOLD")
        assertThat(quickFinder).contains("NavDestinations.chatHero(chosen.id)")
        assertThat(quickFinder).contains("LocalDeckSurfaces.current.dialogContainer")
        assertThat(quickFinder).contains("LocalDeckSurfaces.current.solidContainer")
    }

    @Test
    fun `方案A：手机竖屏聊天溢出菜单不再出现快速查找，仅宽屏顶栏保留入口`() {
        val chat = resolveSharedSource(nativeUiRoot, "ui/chat/ChatScreen.kt").readText()
        val topBarSection = chat.substringAfter("val finder = com.promenar.infinity.ui.common.LocalTouchQuickFind.current")
            .substringBefore("InfinityMenuItem(\n                        leadingIcon = {\n                            Icon(\n                                imageVector = Icons.Rounded.Tune,")

        assertThat(topBarSection).contains("if (finder != null && com.promenar.infinity.ui.common.LocalInfinityInspectorLayout.current)")
        assertThat(topBarSection).doesNotContain("!com.promenar.infinity.ui.common.LocalInfinityInspectorLayout.current")
    }

    @Test
    fun `TouchQuickFind在非对话Tab未绑定chat和directory时仍响应CtrlK全局唤起`() {
        val touchQuickFindSource = resolveSharedSource(nativeUiRoot, "ui/common/TouchQuickFind.kt").readText()
        assertThat(touchQuickFindSource).contains("if (event.type != KeyEventType.KeyDown || visible) return false")
        assertThat(touchQuickFindSource).doesNotContain("if (event.type != KeyEventType.KeyDown || visible || (chat == null && directory == null)) return false")
        // 实例初始状态可见性为 false，确保默认关闭不抢占页面。
        val finder = TouchQuickFind()
        assertThat(finder.visible).isFalse()
    }
}
