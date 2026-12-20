package com.promenar.infinity.recording

import android.content.Context
import com.promenar.infinity.data.export.ExportOfflineAssets
import com.promenar.infinity.data.export.forContext
import com.promenar.infinity.data.export.ExportWebViewRenderer
import com.promenar.infinity.data.export.HtmlExportLayout
import com.promenar.infinity.data.export.RecordingHtmlDocument
import com.promenar.infinity.data.export.RecordingHtmlDocumentBuilder
import com.promenar.infinity.data.export.RecordingHtmlSegment
import com.promenar.infinity.data.export.exportBaseName
import com.promenar.infinity.domain.export.SessionExportFormat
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

public class AndroidRecordingDocumentExportRenderer(context: Context) : RecordingDocumentExportRenderer {
    private val appContext = context.applicationContext
    private val htmlBuilder = RecordingHtmlDocumentBuilder(ExportOfflineAssets.forContext(appContext))

    override fun renderHtml(content: RecordingExportContent, format: RecordingExportFormat): String {
        val documentFormat = format.toDocumentFormat()
        return htmlBuilder.build(
            document = RecordingHtmlDocument(
                title = content.title,
                recordedAt = content.createdAt,
                durationMs = content.durationMs,
                exportedAt = content.exportedAt,
                speakerCount = content.speakerCount,
                modelSummary = content.modelSummary,
                summaryMarkdown = content.organizedMarkdown,
                segments = content.rawSegments.map { RecordingHtmlSegment(it.timestamp, it.speaker, it.text) },
            ),
            format = documentFormat,
            layout = HtmlExportLayout.UNBOUNDED,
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

public fun RecordingExporter(context: Context): RecordingExporter {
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
