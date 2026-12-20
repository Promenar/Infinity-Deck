package com.promenar.infinity.platform

import java.io.FileNotFoundException

class DesktopPlatformAssets(
    private val classLoader: ClassLoader = DesktopPlatformAssets::class.java.classLoader,
) : PlatformAssets {
    private val entries: Map<String, String> by lazy {
        val merged = LinkedHashMap<String, String>()
        var foundAnyIndex = false
        val indexSpecs = listOf(
            "infinity-assets/_asset_index.txt" to "infinity-assets/",
            "recording-assets/_recording_asset_index.txt" to "recording-assets/",
            "assets/_export_asset_index.txt" to "assets/",
        )
        for ((indexPath, prefix) in indexSpecs) {
            val stream = classLoader.getResourceAsStream(indexPath) ?: continue
            foundAnyIndex = true
            stream.bufferedReader(Charsets.UTF_8).useLines { lines ->
                lines.filter { it.isNotBlank() }.map(::normalizedAssetPath).forEach { merged.putIfAbsent(it, "$prefix$it") }
            }
        }
        if (!foundAnyIndex) throw FileNotFoundException("缺少桌面资产索引")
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
