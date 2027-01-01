package com.promenar.infinity.ui.memory

import com.google.common.truth.Truth.assertThat
import com.promenar.infinity.ui.AppTab
import com.promenar.infinity.ui.library.LibraryNavigator
import com.promenar.infinity.ui.library.LibraryPageKeys
import com.promenar.infinity.data.memory.*
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.ExperimentalCoroutinesApi
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class MemoryDeskTest {
    @Test fun `多个候选不默认归属且没有隔离目标时不回落全局`() = runTest {
        val d = Desk(this,true)
        d.bind(listOf(first),sessions.filterNot{it.isolated},emptyMap(),emptySet(),true)
        d.scope(2);d.create()
        assertThat(d.editing).isFalse()
        d.bind(listOf(first), sessions+MemorySession("z","隔离","甲",MemoryVisibility(true,"z",true)),emptyMap(),emptySet(),true)
        d.create()
        assertThat(d.draftOwner).isNotIn(d.owners)
        d.abandon();d.scope(0);d.pick(d.visible.single());d.askMove()
        assertThat(d.destination).isNotIn(d.owners)
    }

    @Test fun `撤销同步删除后聚焦实际恢复的编号`() = runTest {
        val d = Desk(this,true,write={_,_->},restore={mapOf("one" to "restored")})
        d.bind(listOf(first),sessions,emptyMap(),emptySet(),true)
        d.pick(d.visible.single());d.confirmDelete=true;d.confirmRemoval();runCurrent()
        d.undo();runCurrent()
        assertThat(d.visible.single().m.id).isEqualTo("restored")
        assertThat(d.focus).isEqualTo("restored")
    }

    private val first = LongTermMemory("one", LongTermMemoryKind.USER, "偏好", "正文测试", "agent", "s", "m", 1, 4)
    private val other = first.copy(id = "two", title = "仅限项目", ownerSessionId = "x")
    private val sessions = listOf(
        MemorySession("s","同名","甲",MemoryVisibility(true,null,true)),
        MemorySession("x","同名","乙",MemoryVisibility(true,"x",true)),
        MemorySession("y","关闭","乙",MemoryVisibility(false,null,false)),
    )

    @Test fun `资料全展开时打开第二条记忆经录音返回保留阅读对象与来源排序`() = runTest {
        val tabs = com.promenar.infinity.ui.MainTabsState(AppTab.LIBRARY, emptyList(), "")
        val nav = LibraryNavigator(tabs, twoPane = true)
        nav.openRoot(LibraryPageKeys.MEMORY)
        nav.toggleExpanded()
        val desk = Desk(this, true)
        desk.bind(listOf(first, other), sessions, emptyMap(), emptySet(), true)
        desk.switchOrder()
        desk.pick(desk.visible[1])
        nav.selectWorkspace(AppTab.RECORDING)
        assertThat(tabs.selectedTab).isEqualTo(AppTab.RECORDING)
        // 已挂载工作区保留同一个管理对象。后台有更新时仍须按标识定位。
        desk.bind(listOf(first.copy(updatedAt = 9), other), sessions, emptyMap(), emptySet(), true)
        tabs.selectTab(AppTab.LIBRARY)
        assertThat(nav.expanded).isTrue()
        assertThat(nav.stack).containsExactly(LibraryPageKeys.MEMORY)
        assertThat(desk.order).isEqualTo(1)
        assertThat(desk.detail).isTrue()
        assertThat(desk.selected?.m?.id).isEqualTo(other.id)
    }

    @Test fun `同名会话按稳定编号隔离且切换后搜索不含来源和正文`() = runTest {
        val d = Desk(this, true, resolve = { id -> sessions.first { it.id == id }.visibility })
        d.bind(listOf(first,other,first.copy(id="off",paused=true)),sessions,mapOf("agent" to "作者"),emptySet(),true)
        d.scope(2);d.switchOrder();d.openDirectory();d.findSession("同名")
        assertThat(d.results).hasSize(2)
        d.changeView("x");runCurrent()
        assertThat(d.visible.single().m.id).isEqualTo("two")
        assertThat(d.fetchBody("one")).isNull()
        assertThat(d.fetchBody("two")).isEqualTo("正文测试")
        d.search("正文");assertThat(d.visible).isEmpty()
        d.changeView("s");runCurrent()
        assertThat(d.visible.single().m.id).isEqualTo("one")
        assertThat(d.visible.single().m.sourceMessageId).isNull()
        d.changeView("y");runCurrent();assertThat(d.visible).isEmpty()
        d.closeDirectory()
        assertThat(d.visible.single().m.id).isEqualTo("two")
        assertThat(d.order).isEqualTo(1)
    }

    @Test fun `批量撤销只处理选中项且冲突不关闭编辑器`() = runTest {
        val writes = mutableListOf<Pair<List<LongTermMemory>,List<LongTermMemory>>>()
        var reject = false
        val d = Desk(this,true,write = { before,after ->
            if(reject) throw LongTermMemoryException(LongTermMemoryFailure.CONFLICT)
            writes += before to after
        })
        d.bind(listOf(first,other),sessions,emptyMap(),emptySet(),true)
        d.scope(1);d.begin();d.checkAll();d.toggleActive();runCurrent()
        assertThat(writes.single().first).containsExactly(first)
        assertThat(writes.single().second.single().paused).isTrue()
        d.undo();runCurrent()
        assertThat(writes.last().second).containsExactly(first)
        reject=true;d.edit();d.draftTitle="未写入";d.save();runCurrent()
        assertThat(d.editing).isTrue()
        assertThat(d.error).isNotNull()
        assertThat(d.draftTitle).isEqualTo("未写入")
    }
}
