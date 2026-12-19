package com.promenar.infinity.platform

import java.io.InputStream

interface PlatformAssets {
    fun open(relativePath: String): InputStream
    fun readBytes(relativePath: String): ByteArray = open(relativePath).use { it.readBytes() }
    fun readText(relativePath: String): String = open(relativePath).bufferedReader(Charsets.UTF_8).use { it.readText() }
    fun exists(relativePath: String): Boolean
    /** 返回指定目录的直接子项名称；空字符串表示根目录。 */
    fun list(relativeDir: String): List<String>
}

/** 规范化资产相对路径，拒绝绝对路径、反斜杠、NUL 与 `.`/`..` 跳转段。 */
fun normalizedAssetPath(path: String): String {
    require(!path.startsWith('/') && '\\' !in path && '\u0000' !in path) { "资产路径必须是相对路径" }
    val parts = path.trimEnd('/').split('/').filter { it.isNotEmpty() }
    require(parts.none { it == "." || it == ".." }) { "资产路径不能包含跳转段" }
    return parts.joinToString("/")
}
