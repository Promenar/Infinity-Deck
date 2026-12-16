package com.promenar.infinity.ui.chat

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.File
import java.nio.file.Files

class DesktopConversationToolsTest {
    @TempDir lateinit var directory: File

    @Test fun `只能拖入当前可用输入区且以实际松手处为准`() {
        val region = Rect(100f, 600f, 460f, 700f)
        assertThat(acceptDraftDrop(region, Offset(110f, 645f))).isTrue()
        assertThat(acceptDraftDrop(region, Offset(461f, 645f))).isFalse()
        assertThat(acceptDraftDrop(null, Offset.Zero)).isFalse()
        assertThat(acceptDraftDrop(Rect.Zero, Offset.Zero)).isFalse()
    }

    @Test fun `重查文件及目录并阻止越界链接和已删除条目`() {
        val root = directory.resolve("工作区").apply { mkdirs() }
        val target = root.resolve("春日 计划.md").apply { writeText("A") }
        assertThat(draftFileInRoot(root, "/春日 计划.md")).isEqualTo(target.canonicalFile)
        assertThat(draftFileInRoot(root, "/")).isNull()
        val sibling = directory.resolve("工作区2").apply { mkdirs() }
        Files.createSymbolicLink(root.resolve("link").toPath(), sibling.toPath())
        assertThat(draftFileInRoot(root, "/link")).isNull()
        assertThat(draftFileInRoot(root, "/../工作区2")).isNull()
        assertThat(draftFileInRoot(root, "/已移除")).isNull()
        assertThat(draftFileInRoot(directory, "/工作区")).isEqualTo(root.canonicalFile)
    }

    @Test fun `历史条目优先展示当轮版本并可比较跨号快照`() {
        assertThat(pageVersions(3, 7, listOf(1, 3, 7, 7, -1))).containsExactly(1, 3, 7).inOrder()
        assertThat(pageVersions(4, 7, listOf(1, 7))).containsExactly(1, 4, 7).inOrder()
        assertThat(pageVersions(9, null, emptyList())).containsExactly(9)
    }

    @Test fun `预览与保存使用相同版本且标题不能成为相对路径`() {
        assertThat(pageExportName("../北 / 海:试?.html", 3)).isEqualTo("北 海 试-v3.html")
        assertThat(pageExportName(" .. / 🔎 ", 17)).isEqualTo("page-v17.html")
    }

    @Test fun `焦点预览保持卡片位置且短窗口完全可见`() {
        val item = Rect(320f, 230f, 990f, 596f)
        assertThat(pageFocusFrame(item, 1440f, 900f, 16f)).isEqualTo(item)
        assertThat(pageFocusFrame(item, 600f, 360f, 16f)).isEqualTo(Rect(16f, 16f, 584f, 344f))
        assertThat(pageFocusFrame(Rect(20f,-50f,320f,250f), 480f, 700f, 8f).top).isEqualTo(8f)
    }

    @Test fun `文件中间版次按可读快照列出且查询次数有界`() {
        kotlinx.coroutines.runBlocking {
            val checked = mutableListOf<Int>()
            val result = retainedFileVersions(12) { checked += it; it != 10 }
            assertThat(result).containsExactly(8, 9, 11).inOrder()
            assertThat(checked).containsExactly(8, 9, 10, 11).inOrder()
            assertThat(retainedFileVersions(1) { true }).isEmpty()
        }
    }

    @Test fun `整屏样式只移除宿主默认边距且保留网页自身排版`() {
        val snippet = "<p>正文</p>"
        assertThat(desktopViewportSource(snippet)).isEqualTo(snippet)
        val css = "body{padding:16px}main{height:100dvh}"
        val source = desktopViewportSource("<!doctype html><style>$css</style><main>内容</main>")
        assertThat(source.indexOf("body{padding:0}")).isAtLeast(0)
        assertThat(source.indexOf(css)).isGreaterThan(source.indexOf("body{padding:0}"))
    }
}
