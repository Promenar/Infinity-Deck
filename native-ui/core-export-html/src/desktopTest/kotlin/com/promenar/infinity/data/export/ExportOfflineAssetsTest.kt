package com.promenar.infinity.data.export

import java.io.FileNotFoundException
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/** 桌面 classpath 中的离线资产由构建期同步任务生成，验证单一真源在桌面端完整可读。 */
class ExportOfflineAssetsTest {
    private val offline = DesktopExportOfflineAssets()

    @Test fun `关键离线脚本与样式在classpath资源中完整可读`() {
        for (path in ExportOfflineAssets.requiredFiles) {
            assertNotNull(javaClass.classLoader.getResource("assets/$path"), path)
            assertTrue(offline.exists(path), path)
        }
        val katex = offline.readBytes(ExportOfflineAssets.KATEX_JS).decodeToString()
        assertTrue(katex.length > 200_000)
        assertTrue(katex.contains("katex"))
        val mermaid = offline.readBytes(ExportOfflineAssets.MERMAID_JS).decodeToString()
        assertTrue(mermaid.length > 1_000_000)
        assertTrue(mermaid.contains("mermaid"))
        val echarts = offline.readBytes(ExportOfflineAssets.ECHARTS_JS).decodeToString()
        assertTrue(echarts.length > 500_000)
        assertTrue(echarts.contains("echarts"))
        assertTrue(offline.readBytes(ExportOfflineAssets.KATEX_CSS).decodeToString().contains("@font-face"))
    }

    @Test fun `构建期索引覆盖KaTeX字体且目录列举只返回一层`() {
        assertTrue(offline.index.containsAll(ExportOfflineAssets.requiredFiles))
        assertEquals(listOf("fonts", "katex.min.css", "katex.min.js"), offline.list("katex"))
        val fonts = offline.list(ExportOfflineAssets.KATEX_FONTS_DIR)
        assertTrue("KaTeX_Main-Regular.woff2" in fonts)
        assertTrue("KaTeX_Caligraphic-Bold.woff2" in fonts)
        assertTrue(offline.exists("katex"))
        assertFalse(offline.exists("katex/missing.js"))
        assertFalse(offline.exists("../katex/katex.min.js"))
    }

    @Test fun `KaTeX样式中的woff2字体全部可内联为data URI`() {
        val css = ExportOfflineAssets.desktop().mathCss()
        assertTrue(css.contains("data:font/woff2;base64,"))
        assertFalse(Regex("url\\([\"']?fonts/").containsMatchIn(css))
    }

    @Test fun `拒绝读取离线渲染库以外的资产与穿越路径`() {
        assertThrows(IllegalArgumentException::class.java) { offline.open("builtin_skills/a.md") }
        assertThrows(IllegalArgumentException::class.java) { offline.open("katex/../../native/macos-arm64/libwkbridge.dylib") }
        assertThrows(FileNotFoundException::class.java) { offline.open("echarts/missing.js") }
    }
}
