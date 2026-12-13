package com.promenar.infinity.data.export

import com.promenar.infinity.domain.export.SessionExportFile
import com.promenar.infinity.domain.export.SessionExportFormat
import java.io.File

/** 从已经构建的导出 HTML 生成平台文档或截图。 */
fun interface ExportSnapshotRenderer {
    suspend fun render(html: String, directory: File, base: String, format: SessionExportFormat): List<SessionExportFile>
}
