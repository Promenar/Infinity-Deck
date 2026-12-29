package com.promenar.infinity.ui.files

import com.google.common.truth.Truth.assertThat
import com.promenar.infinity.ui.files.state.file
import org.junit.Test

class WorkspaceTreeTest {
    @Test fun `展开与反向收起始终只有一行位于裁切边界`() {
        for (step in (0..100) + (99 downTo 0)) {
            val values = List(17) { branchRowFraction(step / 100f, it, 17) }
            assertThat(values.count { it > 0f && it < 1f }).isAtMost(1)
            assertThat(values.zipWithNext().all { (a, b) -> a >= b }).isTrue()
            assertThat(values.sum()).isWithin(.0001f).of(17 * step / 100f)
        }
    }

    @Test fun `同层文件和目录使用同一缩进且按目录顺序展开`() {
        val root = file("/src", directory = true)
        val nested = file("/src/ui", directory = true)
        val leaf = file("/src/ui/Row.kt")
        val sibling = file("/src/App.kt")
        val readme = file("/README.md")
        val children = mapOf("/src" to listOf(nested, sibling), "/src/ui" to listOf(leaf))
        val rows = workspaceTreeRows(listOf(root, readme), children)
        assertThat(rows.map { it.item }).containsExactly(root, nested, leaf, sibling, readme).inOrder()
        assertThat(rows.map { it.depth }).containsExactly(0, 1, 2, 1, 0).inOrder()
        assertThat(rows.filter { it.expanded }.map { it.item }).containsExactly(root, nested)
        assertThat(workspaceTreeRows(listOf(root), children - "/src").map { it.item }).containsExactly(root)
    }

    @Test fun `区分读取中和空目录且忽略越级及跨位置条目`() {
        val root = file("/src", directory = true)
        assertThat(workspaceTreeRows(listOf(root), mapOf("/src" to null)).single().loading).isTrue()
        val invalid = listOf(root, file("/src/a", locationId = "other"), file("/src/sub/b"))
        val row = workspaceTreeRows(listOf(root), mapOf("/src" to invalid)).single()
        assertThat(row.loading).isFalse()
        assertThat(row.visibleChildCount).isEqualTo(0)
    }

    @Test fun `深层目录在窄栏为名称和操作保留空间`() {
        assertThat(workspaceIndentDp(0, 320)).isEqualTo(0)
        assertThat(workspaceIndentDp(1, 320)).isEqualTo(16)
        assertThat(workspaceIndentDp(2, 320)).isEqualTo(32)
        assertThat(workspaceIndentDp(40, 280)).isAtMost(80)
        assertThat(workspaceIndentDp(40, 180)).isEqualTo(0)
        assertThat(FileManagerHostSpec().workspaceTree).isFalse()
    }
}
