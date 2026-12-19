package com.promenar.infinity.data.export

/**
 * 离线 KaTeX / Mermaid / ECharts 资产的单一真源描述。
 *
 * - 物理文件只保存在本模块 `src/androidMain/assets/{katex,mermaid,echarts}`；
 * - Android 经 `Context.assets` 以相对路径读取（见 androidMain 的 `ExportOfflineAssets.forContext`）；
 * - 桌面构建时同步为 classpath 资源 `/assets/{katex,mermaid,echarts}`（见 desktopMain 的 `ExportOfflineAssets.desktop`）。
 *
 * 所有路径均为相对 `assets/` 根的规范化路径，供 HTML 内联与离线渲染复用。
 */
object ExportOfflineAssets {
    const val KATEX_JS = "katex/katex.min.js"
    const val KATEX_CSS = "katex/katex.min.css"
    const val KATEX_FONTS_DIR = "katex/fonts"
    const val MERMAID_JS = "mermaid/mermaid.min.js"
    const val ECHARTS_JS = "echarts/echarts.min.js"

    /** 桌面 classpath 中离线资产的根目录名。 */
    const val DESKTOP_RESOURCE_ROOT = "assets"

    /** 桌面构建期生成的离线资产索引，位于 [DESKTOP_RESOURCE_ROOT] 下。 */
    const val DESKTOP_INDEX_FILE = "_export_asset_index.txt"

    /** 可按需内联到导出页面的渲染库；键同时是 `<kind>/<kind>.min.js` 的目录名与文件前缀。 */
    val libraries: Set<String> = linkedSetOf("katex", "mermaid", "echarts")

    /** 离线渲染所需的关键文件，缺失任何一项都会使对应富内容退回源码显示。 */
    val requiredFiles: List<String> = listOf(KATEX_JS, KATEX_CSS, MERMAID_JS, ECHARTS_JS)

    /** 渲染库对应的脚本路径。 */
    fun libraryScript(kind: String): String {
        require(kind in libraries) { "不支持的离线渲染库：$kind" }
        return "$kind/$kind.min.js"
    }

    /** 规范化相对路径并拒绝路径穿越；只接受三类离线渲染资产。 */
    fun normalize(path: String): String {
        val normalized = path.replace('\\', '/').trim().trimStart('/')
        require(normalized.isNotEmpty()) { "离线资产路径为空" }
        require(normalized.split('/').none { it.isEmpty() || it == "." || it == ".." }) { "离线资产路径无效：$path" }
        require(isOfflineAssetPath(normalized)) { "不属于离线渲染资产：$path" }
        return normalized
    }

    /** 判断相对路径是否属于 KaTeX / Mermaid / ECharts 离线资产树。 */
    fun isOfflineAssetPath(path: String): Boolean {
        val normalized = path.replace('\\', '/').trimStart('/')
        return libraries.any { normalized == it || normalized.startsWith("$it/") }
    }
}
