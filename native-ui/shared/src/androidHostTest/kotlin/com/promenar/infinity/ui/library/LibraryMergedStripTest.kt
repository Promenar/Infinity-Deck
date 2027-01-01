package com.promenar.infinity.ui.library

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.ui.unit.dp
import com.google.common.truth.Truth.assertThat
import com.promenar.infinity.domain.files.FileRef
import org.junit.jupiter.api.Test

class LibraryMergedStripTest {
    private fun root(id: String) = LibraryPageKeys.browse(FileRef(id, "/"))
    private val overview = LibraryNavEntry(LibraryPageKeys.OVERVIEW, Icons.Rounded.Home, "主页")
    private val memory = LibraryNavEntry(LibraryPageKeys.MEMORY, Icons.Rounded.Psychology, "主动记忆")
    private val transfers = LibraryNavEntry(LibraryPageKeys.TRANSFERS, Icons.Rounded.SwapVert, "传输管理")
    private val field = LibraryNavEntry(root("local2"), Icons.Rounded.FolderOpen, "笔记")
    private val coast = LibraryNavEntry(root("remote2"), Icons.Rounded.Cloud, "海岸")
    private val entries = listOf(
        overview, field.copy(key = root("local1")), field,
        coast.copy(key = root("remote1")), coast, transfers, memory,
    )

    @Test
    fun `按目录键区分同名本地和远端位置并保留当前条目与三项快捷方式`() {
        for (entry in listOf(field, coast)) {
            val strip = LibraryStripIndex(entries)
            assertThat(strip.ordinal(entry)).isEqualTo(2)
            assertThat(strip.shortcutKeys(entry.key)).containsExactly(
                entry.key, overview.key, transfers.key, memory.key,
            ).inOrder()
        }
    }

    @Test
    fun `概览推入的目录和文件预览按实际来源定位，固定路径优先`() {
        val file = LibraryPageKeys.browseFile("remote2", "/资料", "/资料/记录.md")
        val stack = listOf(overview.key, file, LibraryPageKeys.document("1"))
        assertThat(LibraryStripIndex(entries).selectedKey(stack)).isEqualTo(coast.key)
        val pin = coast.copy(key = LibraryPageKeys.browse(FileRef("remote2", "/资料")))
        assertThat(LibraryStripIndex(entries + pin).selectedKey(stack)).isEqualTo(pin.key)
    }

    @Test
    fun `记忆快捷入口不重复，失效目录不误选其他同类来源`() {
        val strip = LibraryStripIndex(entries)
        assertThat(strip.shortcutKeys(memory.key)).containsExactly(memory.key, overview.key, transfers.key).inOrder()
        assertThat(strip.ordinal(memory)).isNull()
        assertThat(strip.selectedKey(listOf(root("missing")))).isEqualTo(overview.key)
        assertThat(strip.selectedKey(emptyList())).isEqualTo(overview.key)
    }

    @Test
    fun `桌面保留原资料条，内屏额外避让左侧安全区`() {
        assertThat(libraryExpandedInset(desktop = true, railWidth = 0.dp)).isEqualTo(72.dp)
        assertThat(libraryExpandedInset(desktop = false, railWidth = 80.dp)).isEqualTo(40.dp)
        assertThat(libraryExpandedInset(desktop = false, railWidth = 104.dp)).isEqualTo(64.dp)
    }
}
