package com.promenar.infinity.ui.chat

import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.api.Test
import java.io.File

class DesktopAttachmentSelectionTest {
    private fun picked(name: String) = fileToPlatformChatUri(File(name))

    @Test fun `混选按原图片筛选规则分流并保留草图和顺序`() {
        val sketch = picked("手绘.png").toString()
        val photo = picked("海 面 #1.JpEg")
        val readme = picked("附件/说明.md")
        val pdf = picked("封面.png.pdf")
        val result = desktopAttachmentSelection(
            listOf(sketch),
            listOf(readme, photo, pdf, photo, picked("图.HEIC"), picked("手绘.png"), readme),
        )
        assertThat(result.images).containsExactly(sketch, photo.toString(), picked("图.HEIC").toString()).inOrder()
        assertThat(result.documents).containsExactly(readme, pdf).inOrder()
    }

    @Test fun `取消和纯文档都不清掉已有图片且未知格式仍由文档导入判断`() {
        val original = listOf(picked("草图.png").toString())
        val empty = desktopAttachmentSelection(original, emptyList())
        assertThat(empty.images).isEqualTo(original)
        assertThat(empty.documents).isEmpty()
        val file = picked("旅行.png/README")
        val result = desktopAttachmentSelection(original, listOf(file))
        assertThat(result.images).isEqualTo(original)
        assertThat(result.documents).containsExactly(file)
    }
}
