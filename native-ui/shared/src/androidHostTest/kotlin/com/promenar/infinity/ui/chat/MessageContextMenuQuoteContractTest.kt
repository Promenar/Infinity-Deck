package com.promenar.infinity.ui.chat

import com.google.common.truth.Truth.assertThat
import com.promenar.infinity.util.findNativeUiRoot
import com.promenar.infinity.util.resolveSharedSource
import org.junit.Test

/**
 * 契约测试：锁定消息右键菜单（用户气泡与助手正文）均接入「引用」入口及危险删除语义。
 */
class MessageContextMenuQuoteContractTest {
    private val nativeUiRoot = findNativeUiRoot()

    @Test
    fun `MessageContextMenu 支持引用入口与危险删除态，助手正文接入桌面右键动作`() {
        val pipeline = resolveSharedSource(nativeUiRoot, "ui/chat/PipelineBubble.kt").readText()
        val menuSection = pipeline.substringAfter("fun MessageContextMenu(").substringBefore("internal fun WorkspaceSwitchNoticeRow(")
        assertThat(menuSection).contains("onQuote: (() -> Unit)? = null")
        assertThat(menuSection).contains("Icons.Rounded.FormatQuote")
        assertThat(menuSection).contains("Res.string.ux2_quote_action")
        assertThat(menuSection).contains("destructive = true")

        val contentSegment = pipeline.substringAfter("internal fun ContentSegment(").substringBefore("private data class AssistantBodyArgs(")
        assertThat(contentSegment).contains("desktopMessageContextMenu(desktopContextActions)")
    }
}
