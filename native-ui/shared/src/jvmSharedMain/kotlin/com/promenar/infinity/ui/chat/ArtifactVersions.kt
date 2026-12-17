package com.promenar.infinity.ui.chat

/** 触控版本选择器只列存储仍保留的版本，消息里的旧引用可能已清理。 */
internal fun availableVersions(latest: Int?, stored: List<Int>): List<Int> =
    (stored + listOfNotNull(latest)).filter { it > 0 }.distinct().sorted()

internal fun pageVersions(reference: Int, latest: Int?, stored: List<Int>): List<Int> =
    availableVersions(latest, stored + reference)

/** 文件产物最多保留最近五个快照。只把仍可读取的历史版本交给切换控件。 */
internal suspend fun retainedFileVersions(latest: Int, available: suspend (Int) -> Boolean): List<Int> =
    ((latest - 4).coerceAtLeast(1) until latest).filter { available(it) }

internal fun pageExportName(title: String, version: Int): String {
    val base = title.replace(Regex("(?i)\\.html?$"), "")
        .replace(Regex("[^\\p{L}\\p{N}_-]+"), " ").trim().take(56).ifBlank { "page" }
    return "$base-v$version.html"
}
