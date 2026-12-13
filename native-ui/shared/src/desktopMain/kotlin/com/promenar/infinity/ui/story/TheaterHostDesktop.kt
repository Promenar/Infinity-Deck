package com.promenar.infinity.ui.story

import androidx.compose.runtime.Composable
import java.io.File
import java.net.URI
import java.net.URLDecoder

@Composable
internal actual fun rememberPlatformTheaterHost(): TheaterHostDependencies =
    checkNotNull(LocalTheaterHostDependencies.current) {
        "桌面端请通过 DesktopTheaterWorkspaceHost(graph) 或提供 LocalTheaterHostDependencies 挂载剧场界面"
    }

/**
 * 大小写无关的 `file:` URI 与本地路径容错解析器：
 * 避免未受保护的 URI 转路径在含空格或非法字符时击穿协程。
 */
internal fun resolveDesktopFileOrUri(raw: String): File? {
    val trimmed = raw.trim()
    if (trimmed.isEmpty()) return null
    if (trimmed.startsWith("file:", ignoreCase = true)) {
        val parsed = runCatching { URI(trimmed) }.getOrNull()
        if (parsed != null && !parsed.isOpaque && parsed.scheme.equals("file", ignoreCase = true)) {
            val fromUri = runCatching { File(parsed) }.getOrNull()
            if (fromUri != null) return fromUri
        }
        val withoutScheme = trimmed.substring(5)
        val pathPart = when {
            withoutScheme.startsWith("///") -> withoutScheme.substring(2)
            withoutScheme.startsWith("//localhost/", ignoreCase = true) -> withoutScheme.substring(11)
            withoutScheme.startsWith("/") -> withoutScheme
            else -> return null
        }
        val decoded = runCatching { URLDecoder.decode(pathPart.replace("+", "%2B"), "UTF-8") }.getOrDefault(pathPart)
        return decoded.takeIf { it.isNotBlank() }?.let(::File)
    }
    return File(trimmed)
}
