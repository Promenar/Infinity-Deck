package com.promenar.infinity.ui.library

import androidx.compose.runtime.saveable.SaverScope
import com.google.common.truth.Truth.assertThat
import com.promenar.infinity.domain.files.FileRef
import com.promenar.infinity.navigation.NavDestinations
import com.promenar.infinity.ui.AppTab
import com.promenar.infinity.ui.MainTabsState
import org.junit.jupiter.api.Test

class LibraryNavigationTest {
    @Test
    fun `按日期展开后能从文档返回当天，非法日期回到概览`() {
        val day = java.time.LocalDate.of(2024, 2, 29)
        val key = LibraryPageKeys.added(day)
        assertThat(LibraryPageKeys.parse(key)).isEqualTo(LibraryPage.Added(day))
        assertThat(LibraryPageKeys.parse("added:2026-02-29")).isEqualTo(LibraryPage.Overview)
        val nav = LibraryNavigator(state(), twoPane = true)
        nav.push(key)
        nav.push(LibraryPageKeys.document("report"))
        nav.back()
        assertThat(nav.stack).containsExactly(LibraryPageKeys.OVERVIEW, key).inOrder()
    }

    private fun state(tab: AppTab = AppTab.LIBRARY) = MainTabsState(tab, emptyList(), NavDestinations.THEME_CONFIG)

    @Test
    fun `页面键往返解析，浏览页保留位置与带分隔符的路径`() {
        val ref = FileRef("external:m1", "/产品 调研/2026|草稿")
        assertThat(LibraryPageKeys.parse(LibraryPageKeys.browse(ref))).isEqualTo(LibraryPage.Browse(ref))
        assertThat(LibraryPageKeys.parse(LibraryPageKeys.document("d1"))).isEqualTo(LibraryPage.Document("d1"))
        assertThat(LibraryPageKeys.parse(LibraryPageKeys.fragmentSession("s1"))).isEqualTo(LibraryPage.FragmentSession("s1"))
        assertThat(LibraryPageKeys.parse(LibraryPageKeys.MEMORY)).isEqualTo(LibraryPage.Memory)
        assertThat(LibraryPageKeys.parse(LibraryPageKeys.TRANSFERS)).isEqualTo(LibraryPage.Transfers)
        assertThat(LibraryPageKeys.parse("browse:|/x")).isEqualTo(LibraryPage.Overview)
        assertThat(LibraryPageKeys.parse("unknown")).isEqualTo(LibraryPage.Overview)
        assertThat(LibraryPageKeys.parse("trash")).isEqualTo(LibraryPage.Overview)
    }

    @Test
    fun `内屏空栈显示概览，页内推入保留概览为根，返回不弹出根页面`() {
        val state = state()
        val navigator = LibraryNavigator(state, twoPane = true)
        assertThat(navigator.stack).containsExactly(LibraryPageKeys.OVERVIEW)

        navigator.push(LibraryPageKeys.document("d1"))
        assertThat(navigator.stack).containsExactly(LibraryPageKeys.OVERVIEW, "doc:d1").inOrder()
        assertThat(navigator.handlesBack).isTrue()

        navigator.handleBack()
        assertThat(navigator.stack).containsExactly(LibraryPageKeys.OVERVIEW)
        assertThat(navigator.handlesBack).isFalse()
        assertThat(navigator.back()).isFalse()
    }

    @Test
    fun `路径条回到指定层级，越界或已在该层时不变`() {
        val navigator = LibraryNavigator(state(), twoPane = true)
        navigator.push(LibraryPageKeys.RECENT)
        navigator.push(LibraryPageKeys.document("d1"))
        navigator.push(LibraryPageKeys.fragmentSession("s1"))
        assertThat(navigator.stack).hasSize(4)

        navigator.backTo(1)
        assertThat(navigator.stack).containsExactly(LibraryPageKeys.OVERVIEW, LibraryPageKeys.RECENT).inOrder()
        navigator.backTo(3)
        assertThat(navigator.stack).hasSize(2)
        navigator.backTo(0)
        assertThat(navigator.stack).containsExactly(LibraryPageKeys.OVERVIEW)
        navigator.backTo(-1)
        assertThat(navigator.stack).containsExactly(LibraryPageKeys.OVERVIEW)
    }

    @Test
    fun `左列另选一项替换根页面，外屏首页上的分区按推入处理`() {
        val state = state()
        val inner = LibraryNavigator(state, twoPane = true)
        inner.push(LibraryPageKeys.document("d1"))
        inner.openSection(LibraryPageKeys.MEMORY)
        assertThat(inner.stack).containsExactly(LibraryPageKeys.MEMORY)

        val outer = LibraryNavigator(state(), twoPane = false)
        assertThat(outer.stack).isEmpty()
        outer.openSection(LibraryPageKeys.FILES)
        outer.push(LibraryPageKeys.browse(FileRef("kb", "/")))
        assertThat(outer.stack).hasSize(2)
        outer.handleBack()
        outer.handleBack()
        assertThat(outer.stack).isEmpty()
        assertThat(outer.handlesBack).isFalse()
    }

    @Test
    fun `关闭问资料时连同压在上面的页面一起移除`() {
        val state = state()
        val navigator = LibraryNavigator(state, twoPane = true)
        navigator.push(LibraryPageKeys.ASK)
        navigator.push(LibraryPageKeys.document("d1"))
        navigator.dropAsk()
        assertThat(navigator.stack).containsExactly(LibraryPageKeys.OVERVIEW)
    }

    @Test
    fun `展开时系统返回先弹出页内层级再还原两列`() {
        val state = state()
        val navigator = LibraryNavigator(state, twoPane = true)
        navigator.push(LibraryPageKeys.document("d1"))
        navigator.toggleExpanded()
        assertThat(navigator.expanded).isTrue()

        navigator.handleBack()
        assertThat(navigator.expanded).isTrue()
        assertThat(navigator.handlesBack).isTrue()
        navigator.handleBack()
        assertThat(navigator.expanded).isFalse()

        assertThat(navigator.handlesBack).isFalse()
    }

    @Test
    fun `全展开资料切到其他工作区后回来仍保留原文件路径和阅读宽度`() {
        val state = state()
        val inner = LibraryNavigator(state, twoPane = true)
        val folder = LibraryPageKeys.browse(FileRef("remote:2", "/归档"))
        val file = LibraryPageKeys.document("2027")
        inner.openRoot(folder)
        inner.push(file)
        inner.toggleExpanded()

        inner.selectWorkspace(AppTab.CHAT)
        state.selectTab(AppTab.SETTINGS)
        state.selectTab(AppTab.LIBRARY)
        assertThat(inner.stack).containsExactly(folder, file).inOrder()
        assertThat(inner.expanded).isTrue()
        inner.selectWorkspace(AppTab.LIBRARY)
        assertThat(inner.stack).containsExactly(folder, file).inOrder()
        assertThat(inner.expanded).isTrue()
        assertThat(LibraryNavigator(state, twoPane = false).expanded).isFalse()
        state.collapseLibrary()
        assertThat(inner.expanded).isFalse()
        assertThat(inner.stack).containsExactly(folder, file).inOrder()
    }

    @Test
    fun `内屏展开后问资料直接使用页内输入框，桌面仍沿用目录输入框`() {
        val state = state()
        val inner = LibraryNavigator(state, twoPane = true, combinedRail = true)
        val desktop = LibraryNavigator(state, twoPane = true)
        assertThat(inner.inlineSearch).isFalse()
        inner.toggleExpanded()
        assertThat(inner.inlineSearch).isTrue()
        assertThat(desktop.inlineSearch).isFalse()
        assertThat(LibraryNavigator(state, twoPane = false).inlineSearch).isTrue()
        assertThat(libraryAskNavigation(!inner.inlineSearch, "", true)).isEqualTo(LibraryAskNavigation.STAY)
    }

    @Test
    fun `从设置跳到资料页的长期记忆`() {
        val state = state(AppTab.SETTINGS)
        state.openLibrary(LibraryPageKeys.MEMORY)
        assertThat(state.selectedTab).isEqualTo(AppTab.LIBRARY)
        assertThat(state.libraryStack).containsExactly(LibraryPageKeys.MEMORY)
    }

    @Test
    fun `资料页层级与展开态随状态保存恢复，旧格式缺字段时取默认值`() {
        val state = state()
        state.pushLibrary(LibraryPageKeys.GRAPH)
        state.toggleLibraryExpanded()
        val scope = SaverScope { true }
        val saved = with(MainTabsState.Saver) { scope.save(state) }!!
        val restored = MainTabsState.Saver.restore(saved)!!
        assertThat(restored.libraryStack).containsExactly(LibraryPageKeys.GRAPH)
        assertThat(restored.libraryExpanded).isTrue()

        @Suppress("UNCHECKED_CAST")
        val legacy = (saved as List<Any>).take(5)
        val fromLegacy = MainTabsState.Saver.restore(legacy)!!
        assertThat(fromLegacy.libraryStack).isEmpty()
        assertThat(fromLegacy.libraryExpanded).isFalse()
    }

    @Test
    fun `展开折叠屏时去掉外屏文件中转页，由位置成为根页面`() {
        val state = state()
        val ref = FileRef("kb", "/")
        state.pushLibrary(LibraryPageKeys.FILES)
        state.pushLibrary(LibraryPageKeys.browse(ref))
        state.normalizeLibraryForTwoPane()
        assertThat(state.libraryStack).containsExactly(LibraryPageKeys.browse(ref))
        assertThat(libraryRootKey(state.libraryStack)).isEqualTo(LibraryPageKeys.browse(ref))

        val onlyFiles = state()
        onlyFiles.pushLibrary(LibraryPageKeys.FILES)
        onlyFiles.normalizeLibraryForTwoPane()
        assertThat(libraryRootKey(onlyFiles.libraryStack)).isEqualTo(LibraryPageKeys.OVERVIEW)
    }
}

