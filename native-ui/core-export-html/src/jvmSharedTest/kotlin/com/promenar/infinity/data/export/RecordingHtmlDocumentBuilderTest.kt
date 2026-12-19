package com.promenar.infinity.data.export

import com.promenar.infinity.domain.export.SessionExportFormat
import java.io.FileNotFoundException
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class RecordingHtmlDocumentBuilderTest {
    private val files = mapOf(
        "katex/katex.min.css" to "@font-face{font-family:KaTeX_Main;src:url(fonts/KaTeX_Main-Regular.woff2) format(\"woff2\")," +
            "url(fonts/KaTeX_Main-Regular.woff) format(\"woff\")}" +
            "@font-face{font-family:KaTeX_Caligraphic;src:url(fonts/KaTeX_Caligraphic-Regular.woff2) format(\"woff2\")}" +
            "@font-face{font-family:KaTeX_Legacy;src:url(fonts/KaTeX_Legacy.ttf) format(\"truetype\")}.katex{color:inherit}",
        "katex/fonts/KaTeX_Main-Regular.woff2" to "MAIN-FONT",
        "katex/fonts/KaTeX_Caligraphic-Bold.woff2" to "CALIGRAPHIC-BOLD",
        "katex/katex.min.js" to "window.katex={render:function(){}};/*KATEX_MARKER*/\"</script><script>alert('lib')\"",
        "mermaid/mermaid.min.js" to "/*MERMAID_MARKER*/",
        "echarts/echarts.min.js" to "/*ECHARTS_MARKER*/",
    )
    private val requested = mutableListOf<String>()
    private val assets = ExportAssets { path ->
        requested += path
        files[path]?.encodeToByteArray() ?: throw FileNotFoundException(path)
    }
    private val builder = RecordingHtmlDocumentBuilder(assets)

    private fun document(
        summary: String? = null,
        segments: List<RecordingHtmlSegment> = emptyList(),
        title: String = "周会",
        tags: List<String> = emptyList(),
    ) = RecordingHtmlDocument(
        title = title,
        recordedAt = 1_000,
        durationMs = 83_000,
        exportedAt = 2_000,
        speakerCount = 2,
        modelSummary = "Qwen 整理",
        tags = tags,
        summaryMarkdown = summary,
        segments = segments,
    )

    @Test fun `所有用户文本转义且原始HTML与危险链接不可执行`() {
        val html = builder.build(
            document(
                title = "<script>alert(1)</script>",
                tags = listOf("<b>重要</b>"),
                summary = "<script>alert(2)</script>\n\n<img src=x onerror=alert(3)>\n\n[危险](javascript:alert(4))\n\n![网络](https://invalid.example/a.png)",
                segments = listOf(RecordingHtmlSegment("00:01", "<img src=x onerror=alert(5)>", "</p><script>alert(6)</script>")),
            ),
            SessionExportFormat.HTML,
        )
        assertFalse(Regex("<script>alert").containsMatchIn(html))
        assertFalse(html.contains("<img src=x"))
        assertFalse(html.contains("<b>重要</b>"))
        assertTrue(html.contains("&lt;script&gt;alert(1)&lt;/script&gt;"))
        assertTrue(html.contains("&lt;b&gt;重要&lt;/b&gt;"))
        assertTrue(html.contains("&lt;/p&gt;&lt;script&gt;alert(6)&lt;/script&gt;"))
        assertFalse(Regex("(?i)(?:src|href)=[\"'](?:https?:|javascript:)").containsMatchIn(html))
        assertFalse(Regex("(?i)<script[^>]+src=").containsMatchIn(html))
    }

    @Test fun `内联脚本中的结束标签被拆开且所有脚本共享CSP随机数`() {
        val html = builder.build(document(summary = "公式 \$x^2\$"), SessionExportFormat.PNG)
        assertTrue(html.contains("KATEX_MARKER"))
        assertFalse(html.contains("\"</script><script>alert('lib')"))
        assertTrue(html.contains("<\\/script><script>alert('lib')"))
        val nonce = Regex("script-src 'nonce-([0-9a-f]{32})'").find(html)?.groupValues?.get(1)
        requireNotNull(nonce)
        val scriptNonces = Regex("<script nonce=\"([0-9a-f]+)\"").findAll(html).map { it.groupValues[1] }.toList()
        assertTrue(scriptNonces.size >= 2)
        assertTrue(scriptNonces.all { it == nonce })
        assertTrue(html.contains("default-src 'none'"))
        assertTrue(html.contains("connect-src 'none'"))
    }

    @Test fun `相邻同一发言人合并为一组并输出时间码`() {
        val segments = listOf(
            RecordingHtmlSegment.at(0, "主持人", "开场"),
            RecordingHtmlSegment.at(83_000, " 主持人 ", "议程"),
            RecordingHtmlSegment.at(95_000, "嘉宾", "回应"),
            RecordingHtmlSegment.at(3_723_000, "主持人", "总结"),
            RecordingHtmlSegment.at(3_724_000, "主持人", "   "),
        )
        val groups = RecordingHtmlDocumentBuilder.groupBySpeaker(segments)
        assertEquals(listOf("主持人", "嘉宾", "主持人"), groups.map { it.speaker })
        assertEquals(listOf("00:00", "01:23"), groups[0].entries.map { it.timestamp })
        assertEquals(listOf("1:02:03"), groups[2].entries.map { it.timestamp })

        val html = builder.build(document(segments = segments), SessionExportFormat.HTML)
        assertEquals(3, Regex("class=\"speaker-group\"").findAll(html).count())
        assertTrue(html.contains("<h3 class=\"speaker\">嘉宾</h3>"))
        for (stamp in listOf("00:00", "01:23", "01:35", "1:02:03")) {
            assertTrue(html.contains("<span class=\"seek-stamp\">$stamp</span>"), stamp)
        }
        assertTrue(html.indexOf("开场") < html.indexOf("回应") && html.indexOf("回应") < html.indexOf("总结"))
        assertTrue(html.contains("原始转写"))
        assertFalse(html.contains("整理稿"))
    }

    @Test fun `未区分说话人的段落不输出发言人标题`() {
        val groups = RecordingHtmlDocumentBuilder.groupBySpeaker(listOf(
            RecordingHtmlSegment("00:01", null, "甲"), RecordingHtmlSegment("00:02", "  ", "乙"),
        ))
        assertEquals(1, groups.size)
        assertEquals(null, groups.single().speaker)
        val html = builder.build(document(segments = listOf(RecordingHtmlSegment("00:01", null, "甲"))), SessionExportFormat.HTML)
        assertFalse(html.contains("class=\"speaker\""))
    }

    @Test fun `时间码格式与负值保护`() {
        assertEquals("00:00", formatRecordingTimecode(-5))
        assertEquals("00:59", formatRecordingTimecode(59_999))
        assertEquals("59:59", formatRecordingTimecode(3_599_000))
        assertEquals("1:00:00", formatRecordingTimecode(3_600_000))
    }

    @Test fun `整理稿按需离线注入KaTeX Mermaid ECharts且字体全部内联`() {
        val fence = "```"
        val summary = "[01:23](recording://seek/83000) 要点\n\n|项目|数量|\n|---|---|\n|样本|2|\n\n公式：\$a^2+b^2\$ 与 \$\$\\mathcal{C}\$\$" +
            "\n\n${fence}mermaid\nflowchart TD\n A --> B\n$fence" +
            "\n\n${fence}echarts\n{\"series\":[{\"type\":\"bar\",\"data\":[2]}]}\n$fence"
        val html = builder.build(document(summary = summary), SessionExportFormat.PDF)
        for (kind in listOf("katex", "mermaid", "echarts")) {
            assertTrue(html.contains("data-export-library=\"$kind\""), kind)
        }
        for (marker in listOf("KATEX_MARKER", "MERMAID_MARKER", "ECHARTS_MARKER")) assertTrue(html.contains(marker), marker)
        assertTrue(html.contains("data-diagram=\"mermaid\""))
        assertTrue(html.contains("data-diagram=\"echarts\""))
        assertTrue(html.contains("data-math=\"display\""))
        assertTrue(html.contains("<span class=\"seek-stamp\">01:23</span>"))
        assertTrue(html.contains("<div class=\"table-wrap\"><table>"))
        assertTrue(html.contains("整理稿"))
        // 字体只以 data URI 出现：常规书法字体缺失时回退到粗体，无 woff2 的声明置空。
        assertTrue(html.contains("data:font/woff2;base64,${java.util.Base64.getEncoder().encodeToString("MAIN-FONT".encodeToByteArray())}"))
        assertTrue(html.contains(java.util.Base64.getEncoder().encodeToString("CALIGRAPHIC-BOLD".encodeToByteArray())))
        assertTrue(html.contains("src:none}"))
        assertFalse(Regex("url\\([\"']?fonts/").containsMatchIn(html))
        assertTrue(html.contains(ExportHtmlFoundation.READY_FLAG))
    }

    @Test fun `仅转写文本时不加载任何渲染库`() {
        requested.clear()
        val html = builder.build(document(segments = listOf(RecordingHtmlSegment("00:01", "A", "价格 \$5 与 \$6"))), SessionExportFormat.PNG)
        assertFalse(html.contains("data-export-library"))
        assertTrue(requested.isEmpty())
        assertTrue(html.contains("价格 \$5 与 \$6"))
    }

    @Test fun `快照格式使用不限页高版式而网页格式保持可交互`() {
        val png = builder.build(document(summary = "正文"), SessionExportFormat.PNG)
        assertTrue(png.contains("<body class=\"snapshot recording-export unbounded\">"))
        assertTrue(png.contains("content=\"width=720\""))
        val pdf = builder.build(document(summary = "正文"), SessionExportFormat.PDF)
        assertTrue(pdf.contains("<body class=\"snapshot recording-export unbounded\">"))
        val web = builder.build(document(summary = "正文"), SessionExportFormat.HTML)
        assertTrue(web.contains("<body class=\"recording-export\">"))
        assertTrue(web.contains("width=device-width,initial-scale=1"))
        val paged = builder.build(document(summary = "正文"), SessionExportFormat.PDF, HtmlExportLayout.PAGED)
        assertTrue(paged.contains("<body class=\"snapshot recording-export pdf\">"))
        assertThrows(IllegalArgumentException::class.java) { builder.build(document(), SessionExportFormat.MARKDOWN) }
    }

    @Test fun `元数据标签与语言文案`() {
        val html = RecordingHtmlDocumentBuilder(assets, RecordingHtmlLabels(duration = "Duration", htmlLang = "en"))
            .build(document(tags = listOf("访谈", " ", "访谈", "Q4")), SessionExportFormat.HTML)
        assertTrue(html.contains("<html lang=\"en\">"))
        assertTrue(html.contains("<p>Duration：01:23</p>"))
        assertTrue(html.contains("<p>说话人数：2</p>"))
        assertTrue(html.contains("<p>整理模型：Qwen 整理</p>"))
        assertTrue(html.contains("<p>录制时间：${exportTimestamp(1_000)}</p>"))
        assertTrue(html.contains("<p>导出时间：${exportTimestamp(2_000)}</p>"))
        assertTrue(html.contains("<ul class=\"export-tags\"><li>访谈</li><li>Q4</li></ul>"))
        val minimal = builder.metadata(RecordingHtmlDocument("t", 1_000, 0))
        assertEquals(listOf("录制时间：${exportTimestamp(1_000)}", "时长：00:00"), minimal)
    }

    @Test fun `离线资产路径校验拒绝穿越与非渲染库资产`() {
        assertEquals("katex/katex.min.js", ExportOfflineAssets.normalize("/katex\\katex.min.js"))
        assertEquals("mermaid/mermaid.min.js", ExportOfflineAssets.libraryScript("mermaid"))
        assertThrows(IllegalArgumentException::class.java) { ExportOfflineAssets.normalize("katex/../builtin_skills/a.md") }
        assertThrows(IllegalArgumentException::class.java) { ExportOfflineAssets.normalize("model-catalog/x.json") }
        assertThrows(IllegalArgumentException::class.java) { ExportOfflineAssets.libraryScript("../x") }
    }
}
