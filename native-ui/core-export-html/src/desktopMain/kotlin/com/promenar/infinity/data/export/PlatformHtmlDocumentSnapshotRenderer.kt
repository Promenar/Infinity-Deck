package com.promenar.infinity.data.export

import com.promenar.infinity.domain.export.SessionExportFile
import com.promenar.infinity.domain.export.SessionExportFormat
import java.io.File

/**
 * macOS 端离线 HTML 文档输出：HTML 直接写文件，PDF / PNG 经 [DesktopExportSnapshotRenderer] 与 `WkBridge.m` 离屏 WKWebView 输出。
 *
 * 与 Android 同名实现对称，可直接作为 `:core-recording` 的 `RecordingDocumentExportRenderer.renderPages` 后端，
 * 补齐桌面端录音 HTML / PDF / PNG 富文本导出。
 */
class PlatformHtmlDocumentSnapshotRenderer(
    private val renderer: DesktopExportSnapshotRenderer = DesktopExportSnapshotRenderer,
) : HtmlDocumentSnapshotRenderer {
    override suspend fun renderDocument(
        html: String,
        directory: File,
        baseName: String,
        format: SessionExportFormat,
        layout: HtmlExportLayout,
        widthPx: Int,
    ): List<SessionExportFile> = when (format) {
        SessionExportFormat.HTML -> listOf(writeHtmlExportFile(html, directory, baseName))
        SessionExportFormat.PDF, SessionExportFormat.PNG -> when (layout) {
            HtmlExportLayout.UNBOUNDED -> renderer.renderUnbounded(html, directory, baseName, format, widthPx)
            HtmlExportLayout.PAGED -> renderer.render(html, directory, baseName, format)
        }
        else -> throw IllegalArgumentException("离线 HTML 文档不支持输出为 $format")
    }
}
