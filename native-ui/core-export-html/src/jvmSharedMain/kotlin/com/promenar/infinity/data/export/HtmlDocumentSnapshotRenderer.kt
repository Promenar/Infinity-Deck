package com.promenar.infinity.data.export

import com.promenar.infinity.domain.export.SessionExportFile
import com.promenar.infinity.domain.export.SessionExportFormat
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext

/**
 * 双端对称的离线 HTML 文档输出接口：把任意由本模块生成的离线 HTML 写成 HTML、PDF 或 PNG 文件。
 *
 * 平台实现统一命名为 `PlatformHtmlDocumentSnapshotRenderer`：
 * - Android（androidMain）：构造参数为 `Context`，经 `ExportWebViewRenderer` 离屏 WebView 绘制；
 * - macOS（desktopMain）：无参构造，经 `DesktopExportSnapshotRenderer` 与 `WkBridge.m` 离屏 WKWebView 输出。
 */
interface HtmlDocumentSnapshotRenderer {
    /**
     * @param layout [HtmlExportLayout.UNBOUNDED] 输出单张长图或加长页 PDF（HTML 须由 `unbounded` 版式构建）；
     *   [HtmlExportLayout.PAGED] 输出会话式多张长图或 A4 分页 PDF。
     * @param widthPx 不限页高版式的输出像素宽度，对应 720 CSS 像素基准宽度；分页版式忽略该值。
     */
    suspend fun renderDocument(
        html: String,
        directory: File,
        baseName: String,
        format: SessionExportFormat,
        layout: HtmlExportLayout = HtmlExportLayout.UNBOUNDED,
        widthPx: Int = DEFAULT_UNBOUNDED_WIDTH_PX,
    ): List<SessionExportFile>

    companion object {
        /** 与录音导出一致的默认输出宽度（720 CSS 像素 × 2）。 */
        const val DEFAULT_UNBOUNDED_WIDTH_PX = 1440
    }
}

/** 以 UTF-8 写出离线 HTML 文件；协程取消时删除半成品。 */
suspend fun writeHtmlExportFile(html: String, directory: File, baseName: String): SessionExportFile = withContext(Dispatchers.IO) {
    val file = File(directory, "$baseName.${SessionExportFormat.HTML.extension}")
    try {
        file.outputStream().buffered().use { it.write(html.encodeToByteArray()) }
        currentCoroutineContext().ensureActive()
    } catch (failure: Throwable) {
        file.delete()
        throw failure
    }
    SessionExportFile(file, file.name, SessionExportFormat.HTML.mimeType)
}
