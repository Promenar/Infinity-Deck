package com.promenar.infinity.platform

import java.io.FileNotFoundException

class DesktopPlatformAssets(
    private val classLoader: ClassLoader = DesktopPlatformAssets::class.java.classLoader,
) : PlatformAssets {
    private val entries: Map<String, String> by lazy {
        val merged = LinkedHashMap<String, String>()
        val primaryStream = classLoader.getResourceAsStream("infinity-assets/_asset_index.txt")
            ?: throw FileNotFoundException("缺少桌面资产索引")
        primaryStream.bufferedReader(Charsets.UTF_8).useLines { lines ->
            lines.filter { it.isNotBlank() }.map(::normalizedAssetPath).forEach { merged[it] = "infinity-assets/$it" }
        }
        // 若同进程类路径携带独立导出模块资产索引，按需并入（主索引优先，零反向模块依赖）。
        classLoader.getResourceAsStream("assets/_export_asset_index.txt")?.bufferedReader(Charsets.UTF_8)?.useLines { lines ->
            lines.filter { it.isNotBlank() }.map(::normalizedAssetPath).forEach { merged.putIfAbsent(it, "assets/$it") }
        }
        merged
    }
    override fun open(relativePath: String): java.io.InputStream {
        val path = normalizedAssetPath(relativePath)
        val resourcePath = entries[path] ?: throw FileNotFoundException("资产不存在：$relativePath")
        return classLoader.getResourceAsStream(resourcePath)
            ?: throw FileNotFoundException("资产不存在：$relativePath")
    }
    override fun exists(relativePath: String): Boolean {
        val path = normalizedAssetPath(relativePath)
        return path in entries || entries.keys.any { path.isEmpty() || it.startsWith("$path/") }
    }
    override fun list(relativeDir: String): List<String> {
        val path = normalizedAssetPath(relativeDir)
        val prefix = if (path.isEmpty()) "" else "$path/"
        return entries.keys.asSequence().filter { it.startsWith(prefix) }
            .map { it.removePrefix(prefix).substringBefore('/') }.distinct().sorted().toList()
    }
}
