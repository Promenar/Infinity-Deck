package com.promenar.infinity.data.export

import java.util.Base64

/**
 * 离线渲染资产读取器：按相对路径（如 `katex/katex.min.js`）读取捆绑字节并缓存文本。
 *
 * 平台入口见 `ExportOfflineAssets.forContext(context)`（Android）与 `ExportOfflineAssets.desktop()`（桌面）。
 */
class ExportAssets(private val read: (String) -> ByteArray) {
    private val cache = mutableMapOf<String, String>()

    /** 读取原始字节，不经缓存；用于字体等二进制资产。 */
    fun bytes(path: String): ByteArray = read(path)

    @Synchronized fun text(path: String): String = cache.getOrPut(path) { read(path).toString(Charsets.UTF_8) }

    /** KaTeX 样式中的字体全部内联为 woff2 data URI；无 woff2 的声明置为 `src:none`，绝不引用网络或文件字体。 */
    @Synchronized fun mathCss(): String = cache.getOrPut("inline-math-css") {
        Regex("src:[^;}]+[;}]", RegexOption.IGNORE_CASE).replace(text(ExportOfflineAssets.KATEX_CSS)) { declaration ->
            val font = Regex("url\\([\"']?([^)'\"]+\\.woff2)[\"']?\\)").find(declaration.value)?.groupValues?.get(1)
            val end = if (declaration.value.endsWith('}')) "}" else ";"
            if (font == null) "src:none$end" else {
                require(font.matches(Regex("fonts/[A-Za-z0-9_.-]+\\.woff2")))
                "src:url(data:font/woff2;base64,${Base64.getEncoder().encodeToString(mathFont(font))}) format('woff2')$end"
            }
        }
    }

    private fun mathFont(font: String): ByteArray = try {
        read("katex/$font")
    } catch (missing: java.io.FileNotFoundException) {
        // 捆绑资源缺少常规书法字体，使用相同字形的现有粗体；不引用网络字体。
        if (font != "fonts/KaTeX_Caligraphic-Regular.woff2") throw missing
        read("katex/fonts/KaTeX_Caligraphic-Bold.woff2")
    }
}
