package com.promenar.infinity.recording

import android.content.Context
import com.promenar.infinity.data.export.ExportAssets
import com.promenar.infinity.data.export.ExportHtmlRenderer
import com.promenar.infinity.data.export.ExportWebViewRenderer
import com.promenar.infinity.data.export.RecordingExportDocument
import com.promenar.infinity.data.export.RecordingExportSegment
import com.promenar.infinity.data.export.exportBaseName
import com.promenar.infinity.domain.export.SessionExportEstimate
import com.promenar.infinity.domain.export.SessionExportFile
import com.promenar.infinity.domain.export.SessionExportFormat
import com.promenar.infinity.domain.export.SessionExportResult

internal fun RecordingExporter(context: Context): RecordingExporter {
    val appContext = context.applicationContext
    val html = ExportHtmlRenderer(ExportAssets { path -> appContext.assets.open(path).use { it.readBytes() } })
    return RecordingExporter(
        cacheDir = { appContext.cacheDir },
        htmlRenderer = { doc, format ->
            html.renderRecording(
                RecordingExportDocument(
                    doc.title, doc.createdAt, doc.exportedAt, doc.durationMs, doc.speakerCount, doc.modelSummary,
                    doc.organizedMarkdown, doc.rawSegments.map { RecordingExportSegment(it.timestamp, it.speaker, it.text) },
                ),
                SessionExportFormat.valueOf(format.name),
            )
        },
        renderPages = { content, workDir, base, format, width ->
            ExportWebViewRenderer(appContext).renderUnbounded(
                content, workDir, base, SessionExportFormat.valueOf(format.name), width,
            ).map { RecordingExportFile(it.file, it.displayName, it.mimeType) }
        },
        baseName = ::exportBaseName,
    )
}

internal fun RecordingExporter.estimate(
    session: RecordingSession, format: SessionExportFormat, scope: RecordingExportScope,
): SessionExportEstimate = estimate(session, RecordingExportFormat.valueOf(format.name), scope).let {
    SessionExportEstimate(it.primaryFileCount, it.hasAttachmentArchive, it.approxBytes, it.approxPages)
}

internal suspend fun RecordingExporter.export(
    session: RecordingSession, format: SessionExportFormat, scope: RecordingExportScope,
): SessionExportResult = export(session, RecordingExportFormat.valueOf(format.name), scope).let {
    SessionExportResult(it.files.map { file -> SessionExportFile(file.file, file.displayName, file.mimeType) }, it.workDir)
}

internal fun RecordingExporter.release(result: SessionExportResult) = release(result.workDir)
