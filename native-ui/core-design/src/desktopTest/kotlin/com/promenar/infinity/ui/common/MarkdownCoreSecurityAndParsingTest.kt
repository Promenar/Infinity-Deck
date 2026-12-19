package com.promenar.infinity.ui.common

import androidx.compose.ui.platform.UriHandler
import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.api.Test

class MarkdownCoreSecurityAndParsingTest {

    @Test
    fun `录音时间码链接仅解析合法非负毫秒并拒绝注入与越界输入`() {
        assertThat(parseRecordingSeekMs("recording://seek/0")).isEqualTo(0L)
        assertThat(parseRecordingSeekMs("recording://seek/75000")).isEqualTo(75_000L)
        assertThat(parseRecordingSeekMs("RECORDING://SEEK/168000?source=summary")).isEqualTo(168_000L)
        assertThat(parseRecordingSeekMs("recording://seek/330000#anchor")).isEqualTo(330_000L)

        assertThat(parseRecordingSeekMs("recording://seek/")).isNull()
        assertThat(parseRecordingSeekMs("recording://seek/-1200")).isNull()
        assertThat(parseRecordingSeekMs("recording://seek/12ms")).isNull()
        assertThat(parseRecordingSeekMs("recording://seek/../1200")).isNull()
        assertThat(parseRecordingSeekMs("recording://seek/99999999999999999999999")).isNull()
        assertThat(parseRecordingSeekMs("https://example.com/seek/75000")).isNull()
    }

    @Test
    fun `Markdown 安全链接处理器分流录音时间码白名单并拦截危险外部协议`() {
        val openedExternal = mutableListOf<String>()
        val seekedOffsets = mutableListOf<Long>()
        val handler = createMarkdownSafeUriHandler(
            baseUriHandler = object : UriHandler {
                override fun openUri(uri: String) {
                    openedExternal += uri
                }
            },
            onRecordingSeek = { seekedOffsets += it },
            validSeekOffsetsMs = setOf(12_000L, 75_000L),
        )

        handler.openUri("recording://seek/75000")
        handler.openUri("recording://seek/99000")
        assertThat(seekedOffsets).containsExactly(75_000L)

        handler.openUri("https://infinityware.work/docs")
        handler.openUri("mailto:support@infinityware.work")
        handler.openUri("javascript:alert(1)")
        handler.openUri("data:text/html,<script>alert(1)</script>")
        handler.openUri("file:///etc/passwd")

        assertThat(openedExternal).containsExactly(
            "https://infinityware.work/docs",
            "mailto:support@infinityware.work",
        ).inOrder()
    }

    @Test
    fun `富块切分与公式归一保护代码字面量及货币金额`() {
        val input = """
            价格区间 `$5/$10` 与实际花费 ${'$'}5 to ${'$'}10 保持字面量。
            行内公式 \(E = mc^2\) 与块公式：
            \[
            a^2 + b^2 = c^2
            \]
            ```mermaid
            graph TD; A-->B;
            ```
        """.trimIndent()

        val normalized = normalizeLatexDelimiters(input)
        val segments = splitRichSegments(normalized)

        assertThat(segments.filterIsInstance<ContentSegment.InlineLatex>().map { it.content })
            .containsExactly("E = mc^2")
        assertThat(segments.filterIsInstance<ContentSegment.Latex>().map { it.content })
            .containsExactly("a^2 + b^2 = c^2")
        assertThat(segments.filterIsInstance<ContentSegment.Mermaid>().map { it.content })
            .containsExactly("graph TD; A-->B;")
    }

    @Test
    fun `中日韩强调桥接与压缩标题列表边界修复不破坏代码块`() {
        val raw = "结论：**“关键要点”**如下。### 要点\n```kotlin\nval x = \"**“原文”**###不拆\"\n```"
        val prepared = prepareMarkdownForRendering(raw)

        assertThat(prepared).contains("**“关键要点”\u200B**")
        assertThat(prepared).contains("\n\n### 要点")
        assertThat(prepared).contains("val x = \"**“原文”**###不拆\"")
    }

    @Test
    fun `品牌解析优先识别主机名避免兼容路径误判`() {
        assertThat(ModelBrandResolver.brandKey("https://api.minimax.cn/anthropic")).isEqualTo("minimax")
        assertThat(ModelBrandResolver.brandKey("https://api.z.ai/api/anthropic")).isEqualTo("zhipu")
        assertThat(ModelBrandResolver.brandKey("https://coding.dashscope.aliyuncs.com/apps/anthropic")).isEqualTo("qwen")
        assertThat(ModelBrandResolver.brandKey("jamba-large")).isEqualTo("ai21")
        assertThat(ModelBrandResolver.brandKey("sonar-pro")).isEqualTo("perplexity")
        assertThat(ModelBrandResolver.brandKey("sensenova-v6")).isEqualTo("sensenova")
    }
}
