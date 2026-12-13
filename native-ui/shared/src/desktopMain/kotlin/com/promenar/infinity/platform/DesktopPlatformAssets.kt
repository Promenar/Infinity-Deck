package com.promenar.infinity.platform

import java.io.FileNotFoundException

class DesktopPlatformAssets(
    private val classLoader: ClassLoader = DesktopPlatformAssets::class.java.classLoader,
) : PlatformAssets {
    private val index: Set<String> by lazy {
        val stream = classLoader.getResourceAsStream("infinity-assets/_asset_index.txt")
            ?: throw FileNotFoundException("缺少桌面资产索引")
        stream.bufferedReader(Charsets.UTF_8).useLines { lines ->
            lines.filter { it.isNotBlank() }.map(::normalizedAssetPath).toSet()
        }
    }
    override fun open(relativePath: String): java.io.InputStream {
        val path = normalizedAssetPath(relativePath)
        if (path !in index) throw FileNotFoundException("资产不存在：$relativePath")
        return classLoader.getResourceAsStream("infinity-assets/$path")
            ?: throw FileNotFoundException("资产不存在：$relativePath")
    }
    override fun exists(relativePath: String): Boolean {
        val path = normalizedAssetPath(relativePath)
        return path in index || index.any { path.isEmpty() || it.startsWith("$path/") }
    }
    override fun list(relativeDir: String): List<String> {
        val path = normalizedAssetPath(relativeDir)
        val prefix = if (path.isEmpty()) "" else "$path/"
        return index.asSequence().filter { it.startsWith(prefix) }
            .map { it.removePrefix(prefix).substringBefore('/') }.distinct().sorted().toList()
    }
}
