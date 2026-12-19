package com.promenar.infinity.data.export

import java.io.FileNotFoundException
import java.io.InputStream

/**
 * 桌面端离线资产读取：构建期把 `src/androidMain/assets/{katex,mermaid,echarts}` 同步为 classpath 资源
 * `/assets/{katex,mermaid,echarts}`，并生成 `/assets/_export_asset_index.txt` 索引。
 */
class DesktopExportOfflineAssets(
    private val classLoader: ClassLoader = DesktopExportOfflineAssets::class.java.classLoader,
) {
    /** 构建期生成的相对路径索引；资源中缺失索引时为空集合，此时 [exists] 与 [list] 退化为直接探测。 */
    val index: Set<String> by lazy {
        classLoader.getResourceAsStream("${ExportOfflineAssets.DESKTOP_RESOURCE_ROOT}/${ExportOfflineAssets.DESKTOP_INDEX_FILE}")
            ?.bufferedReader(Charsets.UTF_8)?.useLines { lines -> lines.map(String::trim).filter(String::isNotEmpty).toSet() }
            .orEmpty()
    }

    fun open(relativePath: String): InputStream {
        val path = ExportOfflineAssets.normalize(relativePath)
        return classLoader.getResourceAsStream("${ExportOfflineAssets.DESKTOP_RESOURCE_ROOT}/$path")
            ?: throw FileNotFoundException("离线资产不存在：$relativePath")
    }

    fun readBytes(relativePath: String): ByteArray = open(relativePath).use { it.readBytes() }

    fun exists(relativePath: String): Boolean {
        val path = runCatching { ExportOfflineAssets.normalize(relativePath) }.getOrNull() ?: return false
        if (path in index || index.any { it.startsWith("$path/") }) return true
        return classLoader.getResource("${ExportOfflineAssets.DESKTOP_RESOURCE_ROOT}/$path") != null
    }

    /** 列出目录下一层条目名（文件或子目录），依赖构建期索引。 */
    fun list(relativeDir: String): List<String> {
        val path = ExportOfflineAssets.normalize(relativeDir).trimEnd('/')
        val prefix = "$path/"
        return index.asSequence().filter { it.startsWith(prefix) }
            .map { it.removePrefix(prefix).substringBefore('/') }.distinct().sorted().toList()
    }

    /** 供 HTML 内联与离线渲染复用的读取器。 */
    fun exportAssets(): ExportAssets = ExportAssets(::readBytes)
}

/** 桌面端离线资产读取器，与 Android 的 `ExportOfflineAssets.forContext(context)` 对称。 */
fun ExportOfflineAssets.desktop(
    classLoader: ClassLoader = DesktopExportOfflineAssets::class.java.classLoader,
): ExportAssets = DesktopExportOfflineAssets(classLoader).exportAssets()
