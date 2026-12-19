package com.promenar.infinity.data.export

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** 导出 HTML 的统一转义：文本节点与属性值都可安全使用。 */
fun escapeExportHtml(text: String): String = text.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
    .replace("\"", "&quot;").replace("'", "&#39;")

/** 读取 `data:<mime>;base64,` 前缀中的 MIME；不是 base64 data URI 时返回 null。 */
fun dataUriMime(uri: String): String? =
    Regex("^data:([A-Za-z0-9.+/-]+);base64,", RegexOption.IGNORE_CASE).find(uri)?.groupValues?.get(1)?.lowercase()

/** 仅接受常见位图 data URI；SVG 可携带脚本，不作为可信图片内嵌。 */
fun isExportImageDataUri(uri: String): Boolean =
    dataUriMime(uri) in setOf("image/png", "image/jpeg", "image/gif", "image/webp", "image/bmp") &&
        uri.substringAfter(',').all { it.isLetterOrDigit() && it.code < 128 || it in "+/=\r\n" }

/** 展示格式中的本地时间戳。 */
fun exportTimestamp(time: Long): String = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault()).format(Date(time))

/** 导出文件基础名：标题清洗后按 UTF-8 字节预算截断，再拼接本地时间。 */
fun exportBaseName(title: String, time: Long): String =
    exportUtf8Prefix(title.replace(Regex("[^a-zA-Z0-9\\u4e00-\\u9fff_.\\-]"), "_"), 180).ifBlank { "session" } + "_" +
        SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault()).format(Date(time))

/** 预留时间戳、扩展名与切片序号，避免中文标题越过文件系统的单项字节上限。 */
fun exportUtf8Prefix(text: String, maxBytes: Int): String {
    var end = 0
    var bytes = 0
    while (end < text.length) {
        val point = text.codePointAt(end)
        val count = when { point <= 0x7f -> 1; point <= 0x7ff -> 2; point <= 0xffff -> 3; else -> 4 }
        if (bytes + count > maxBytes) break
        bytes += count
        end += Character.charCount(point)
    }
    return text.substring(0, end)
}
