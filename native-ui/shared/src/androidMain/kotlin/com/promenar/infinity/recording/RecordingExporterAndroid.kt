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
import com.promenar.infinity.recording.contracts.AudioFrameRange
import com.promenar.infinity.recording.contracts.RecordingAudioArchiveLocator
import com.promenar.infinity.recording.contracts.RecordingAudioFormat
import com.promenar.infinity.recording.contracts.RecordingAudioRef
import com.promenar.infinity.recording.contracts.RecordingAudioSourceProvider
import com.promenar.infinity.recording.contracts.RecordingAudioSourceReader
import java.io.File
import java.nio.file.Files
import java.nio.file.LinkOption.NOFOLLOW_LINKS
import java.util.UUID

internal class AndroidRecordingDocumentExportRenderer(context: Context) : RecordingDocumentExportRenderer {
    private val appContext = context.applicationContext
    private val htmlRenderer = ExportHtmlRenderer(ExportAssets { path -> appContext.assets.open(path).use { it.readBytes() } })

    override fun renderHtml(content: RecordingExportContent, format: RecordingExportFormat): String {
        val documentFormat = format.toDocumentFormat()
        return htmlRenderer.renderRecording(
            RecordingExportDocument(
                content.title, content.createdAt, content.exportedAt, content.durationMs, content.speakerCount,
                content.modelSummary, content.organizedMarkdown,
                content.rawSegments.map { RecordingExportSegment(it.timestamp, it.speaker, it.text) },
            ),
            documentFormat,
        )
    }

    override suspend fun renderPages(
        html: String,
        workDir: File,
        baseName: String,
        format: RecordingExportFormat,
        widthPx: Int,
    ): List<RecordingExportFile> {
        val documentFormat = format.toDocumentFormat()
        return ExportWebViewRenderer(appContext).renderUnbounded(
            html, workDir, baseName, documentFormat, widthPx,
        ).map { RecordingExportFile(it.file, it.displayName, it.mimeType) }
    }

    override fun formatBaseName(title: String, createdAtEpochMs: Long): String =
        exportBaseName(title, createdAtEpochMs)

    private fun RecordingExportFormat.toDocumentFormat(): SessionExportFormat = when (this) {
        RecordingExportFormat.MARKDOWN, RecordingExportFormat.TXT, RecordingExportFormat.HTML,
        RecordingExportFormat.PDF, RecordingExportFormat.PNG -> SessionExportFormat.valueOf(name)
        RecordingExportFormat.WAV, RecordingExportFormat.M4A ->
            throw IllegalArgumentException("录音文档渲染不支持音频格式：$name")
    }
}

internal fun RecordingExporter(context: Context): RecordingExporter {
    val appContext = context.applicationContext
    val store by lazy { RecordingStore(appContext) }
    val archiveCoordinator by lazy { RecordingAudioArchiveCoordinator(store, AndroidRecordingAudioArchiver()) }
    return RecordingExporter(
        cacheDir = { appContext.cacheDir },
        documentRenderer = AndroidRecordingDocumentExportRenderer(appContext),
        audioSourceProvider = object : RecordingAudioSourceProvider {
            override suspend fun open(ref: RecordingAudioRef, range: AudioFrameRange?): RecordingAudioSourceReader =
                archiveCoordinator.asResolvingAudioSourceProvider(loadSession = { store.readSession(it) }).open(ref, range)
        },
        audioArchiveLocator = object : RecordingAudioArchiveLocator {
            override fun verifiedArchiveFile(sessionId: String, audioRevision: Long): File? = runCatching {
                if (UUID.fromString(sessionId).toString() != sessionId) return@runCatching null
                val file = store.archiveAudio(sessionId)
                if (file.canonicalFile != file.absoluteFile || !Files.isRegularFile(file.toPath(), NOFOLLOW_LINKS)) {
                    return@runCatching null
                }
                // 读取已提交的会话元数据，核对当前音频与归档的修订号。
                val metadata = file.resolveSibling("transcript.json").toPath()
                if (!Files.isRegularFile(metadata, NOFOLLOW_LINKS)) return@runCatching null
                val session = Files.newInputStream(metadata, NOFOLLOW_LINKS).bufferedReader().use {
                    decodeRecordingSession(it.readText())
                }
                val archive = session.audio.archive ?: return@runCatching null
                file.takeIf {
                    session.id == sessionId && session.audio.audioRevision == audioRevision &&
                        archive.audioRevision == audioRevision && archive.format == RecordingAudioFormat.M4A_AAC_LC &&
                        archive.verificationVersion > 0 && archive.encodedBytes > 0 && file.length() == archive.encodedBytes
                }
            }.getOrNull()
        },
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
