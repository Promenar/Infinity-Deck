package com.promenar.infinity.ui.chat

import androidx.compose.ui.geometry.Rect
import java.io.File
import org.jsoup.Jsoup
import org.jsoup.nodes.DataNode

/** 仅在 IO 线程处理当前会话重新解析出的目录。拖动期间文件可能已被替换。 */
internal fun draftFileInRoot(root: File, path: String): File? {
    val base = root.canonicalFile
    val file = File(base, path.trimStart('/')).canonicalFile
    return file.takeIf {
        it != base && it.toPath().startsWith(base.toPath()) && it.canRead() && (it.isDirectory || it.isFile)
    }
}

/** 保持原卡片的窗口坐标。卡片已部分滚出或窗口变小时将控件移回可视区。 */
internal fun pageFocusFrame(anchor: Rect, width: Float, height: Float, inset: Float): Rect {
    val w = anchor.width.coerceAtMost((width - 2 * inset).coerceAtLeast(0f))
    val h = anchor.height.coerceAtMost((height - 2 * inset).coerceAtLeast(0f))
    val x = anchor.left.coerceIn(inset, (width - w - inset).coerceAtLeast(inset))
    val y = anchor.top.coerceIn(inset, (height - h - inset).coerceAtLeast(inset))
    return Rect(x, y, x + w, y + h)
}

private val viewportHeight = Regex("""(?i)\b100(?:d|l|s)?vh\b""")

/** 画布默认给片段加 12px 内边距。整屏页面从视口边缘开始，作者自己的样式仍有优先权。 */
internal fun desktopViewportSource(html: String): String {
    if (!viewportHeight.containsMatchIn(html)) return html
    val document = Jsoup.parse(html)
    document.outputSettings().prettyPrint(false)
    document.head().prependElement("style").appendChild(DataNode("body{padding:0}"))
    return document.outerHtml()
}
