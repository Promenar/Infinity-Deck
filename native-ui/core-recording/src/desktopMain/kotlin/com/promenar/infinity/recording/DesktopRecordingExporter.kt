package com.promenar.infinity.recording

import com.promenar.infinity.data.export.DesktopExportSnapshotRenderer
import com.promenar.infinity.data.export.ExportAssets
import com.promenar.infinity.data.export.ExportOfflineAssets
import com.promenar.infinity.data.export.HtmlExportLayout
import com.promenar.infinity.data.export.RecordingHtmlDocument
import com.promenar.infinity.data.export.RecordingHtmlDocumentBuilder
import com.promenar.infinity.data.export.RecordingHtmlSegment
import com.promenar.infinity.data.export.desktop
import com.promenar.infinity.data.export.exportBaseName
import com.promenar.infinity.domain.export.SessionExportFormat
import com.promenar.infinity.platform.DesktopPlatformAssets
import com.promenar.infinity.platform.PlatformAssets
import com.promenar.infinity.platform.PlatformPaths
import com.promenar.infinity.recording.contracts.AudioFrameRange
import com.promenar.infinity.recording.contracts.RecordingAudioArchiveLocator
import com.promenar.infinity.recording.contracts.RecordingAudioFormat
import com.promenar.infinity.recording.contracts.RecordingAudioRef
import com.promenar.infinity.recording.contracts.RecordingAudioSourceProvider
import com.promenar.infinity.recording.contracts.RecordingAudioSourceReader
import com.promenar.infinity.recording.contracts.RecordingExportSink
import com.promenar.infinity.recording.contracts.RecordingM4aStreamEncoder
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.file.Files
import java.nio.file.LinkOption.NOFOLLOW_LINKS
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext

/**
 * macOS 桌面端录音文档导出渲染器。
 *
 * 复用 `:core-export-html` 的 [RecordingHtmlDocumentBuilder]（含离线 KaTeX / Mermaid / ECharts 注入）
 * 与 [DesktopExportSnapshotRenderer.renderUnbounded]（基于 macOS `WKWebView` + `PDFKit` 离屏渲染），
 * 为桌面端提供与 Android 对称的 `HTML / PDF / PNG` 完整文档导出能力。
 */
public class DesktopRecordingDocumentExportRenderer(
    private val assets: PlatformAssets = DesktopPlatformAssets(),
) : RecordingDocumentExportRenderer {
    private val exportAssets = ExportAssets { path ->
        val normalized = ExportOfflineAssets.normalize(path)
        if (assets.exists(normalized)) {
            assets.open(normalized).use { it.readBytes() }
        } else {
            fallbackExportAssets.bytes(normalized)
        }
    }
    private val fallbackExportAssets by lazy { ExportOfflineAssets.desktop() }
    private val htmlBuilder = RecordingHtmlDocumentBuilder(exportAssets)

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
        return DesktopExportSnapshotRenderer.renderUnbounded(
            html = html,
            directory = workDir,
            base = baseName,
            format = documentFormat,
            baseWidthPx = widthPx,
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

/**
 * macOS 桌面端按需 M4A 编码导出器：当录音会话尚未生成后台 `.m4a` 归档时，
 * 从 [RecordingAudioSourceReader] 写出临时标准 PCM16 WAV 并通过 [DesktopRecordingAudioArchiver] 编码为 AAC-LC M4A。
 */
public class DesktopRecordingM4aStreamEncoder(
    private val cacheDir: () -> File,
    private val archiver: RecordingAudioArchiver = DesktopRecordingAudioArchiver(),
) : RecordingM4aStreamEncoder {
    override suspend fun encode(reader: RecordingAudioSourceReader, sink: RecordingExportSink): Unit =
        withContext(Dispatchers.IO) {
            if (!archiver.isAvailable) {
                throw UnsupportedOperationException("当前平台不支持录音 M4A 编码导出")
            }
            val descriptor = reader.descriptor
            val format = descriptor.format
            require(format.channelCount in 1..2 && format.bitsPerSample == 16 && format.sampleRate > 0) {
                "录音 M4A 导出需要有效采样率的单声道或立体声 PCM16 音频"
            }
            val totalFrames = descriptor.totalFrames
            require(totalFrames > 0L) { "空录音无法导出为 M4A" }
            val bytesPerFrame = format.channelCount * 2
            val audioBytes = totalFrames * bytesPerFrame.toLong()
            require(audioBytes in 1L..(0xffff_ffffL - 36L)) { "录音音频长度超出 WAV 暂存容量" }

            val baseCache = cacheDir().also { Files.createDirectories(it.toPath()) }
            val stagingDir = Files.createTempDirectory(baseCache.toPath(), "recording-m4a-export-").toFile()
            try {
                val tempWav = File(stagingDir, "source.wav")
                val tempM4a = File(stagingDir, "encoded.m4a")
                tempWav.outputStream().buffered().use { output ->
                    val header = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN)
                    header.put("RIFF".encodeToByteArray()).putInt((audioBytes + 36L).toInt())
                    header.put("WAVEfmt ".encodeToByteArray()).putInt(16)
                        .putShort(1).putShort(format.channelCount.toShort())
                    header.putInt(format.sampleRate).putInt(format.sampleRate * bytesPerFrame)
                        .putShort(bytesPerFrame.toShort()).putShort(16)
                    header.put("data".encodeToByteArray()).putInt(audioBytes.toInt())
                    output.write(header.array())

                    val samples = ShortArray(8192 * format.channelCount)
                    val bytes = ByteArray(samples.size * 2)
                    var writtenSamples = 0L
                    val expectedSamples = totalFrames * format.channelCount.toLong()
                    while (true) {
                        currentCoroutineContext().ensureActive()
                        val count = reader.read(samples)
                        check(count in 0..samples.size && count.toLong() <= expectedSamples - writtenSamples) {
                            "录音 M4A 导出读取样本数异常"
                        }
                        if (count == 0) break
                        repeat(count) { index ->
                            val sample = samples[index].toInt()
                            bytes[index * 2] = sample.toByte()
                            bytes[index * 2 + 1] = (sample shr 8).toByte()
                        }
                        output.write(bytes, 0, count * 2)
                        writtenSamples += count.toLong()
                    }
                    check(writtenSamples == expectedSamples) { "录音 M4A 导出帧数不一致" }
                }
                archiver.encodeWavToM4a(
                    sourceWav = tempWav,
                    targetM4a = tempM4a,
                    options = RecordingArchiveEncodeOptions(
                        sampleRate = format.sampleRate,
                        channelCount = format.channelCount,
                    ),
                )
                Files.newInputStream(tempM4a.toPath(), NOFOLLOW_LINKS).use { input ->
                    val buffer = ByteArray(64 * 1024)
                    while (true) {
                        currentCoroutineContext().ensureActive()
                        val count = input.read(buffer)
                        if (count < 0) break
                        sink.write(buffer, length = count)
                    }
                }
            } finally {
                withContext(NonCancellable + Dispatchers.IO) {
                    stagingDir.deleteRecursively()
                }
            }
        }
}

/**
 * 构建支持 `MD / TXT / HTML / PDF / PNG / WAV / M4A` 全格式导出的桌面端 [RecordingExporter]。
 */
public fun createDesktopRecordingExporter(
    cacheDir: () -> File,
    assets: PlatformAssets = DesktopPlatformAssets(),
    store: RecordingStore? = null,
    archiver: RecordingAudioArchiver = DesktopRecordingAudioArchiver(),
    archiveCoordinator: RecordingAudioArchiveCoordinator? = store?.let { RecordingAudioArchiveCoordinator(it, archiver) },
    loadSession: (suspend (String) -> RecordingSession?)? = store?.let { targetStore ->
        { sessionId -> targetStore.readSession(sessionId) }
    },
    onSessionRestored: suspend (RecordingSession) -> Unit = {},
    audioSourceProvider: RecordingAudioSourceProvider? = if (archiveCoordinator != null && loadSession != null) {
        object : RecordingAudioSourceProvider {
            override suspend fun open(ref: RecordingAudioRef, range: AudioFrameRange?): RecordingAudioSourceReader =
                archiveCoordinator.asResolvingAudioSourceProvider(
                    loadSession = loadSession,
                    onSessionRestored = onSessionRestored,
                ).open(ref, range)
        }
    } else null,
    audioArchiveLocator: RecordingAudioArchiveLocator? = store?.let { targetStore ->
        DesktopVerifiedRecordingArchiveLocator(targetStore)
    },
    m4aEncoder: RecordingM4aStreamEncoder? = DesktopRecordingM4aStreamEncoder(cacheDir, archiver),
): RecordingExporter = RecordingExporter(
    cacheDir = cacheDir,
    documentRenderer = DesktopRecordingDocumentExportRenderer(assets),
    audioSourceProvider = audioSourceProvider,
    audioArchiveLocator = audioArchiveLocator,
    m4aEncoder = m4aEncoder,
)

public fun createDesktopRecordingExporter(
    paths: PlatformPaths,
    store: RecordingStore,
    assets: PlatformAssets = DesktopPlatformAssets(),
    archiver: RecordingAudioArchiver = DesktopRecordingAudioArchiver(),
    archiveCoordinator: RecordingAudioArchiveCoordinator = RecordingAudioArchiveCoordinator(store, archiver),
    loadSession: suspend (String) -> RecordingSession? = { store.readSession(it) },
    onSessionRestored: suspend (RecordingSession) -> Unit = {},
): RecordingExporter = createDesktopRecordingExporter(
    cacheDir = { paths.cacheDir },
    assets = assets,
    store = store,
    archiver = archiver,
    archiveCoordinator = archiveCoordinator,
    loadSession = loadSession,
    onSessionRestored = onSessionRestored,
)

private class DesktopVerifiedRecordingArchiveLocator(
    private val store: RecordingStore,
) : RecordingAudioArchiveLocator {
    override fun verifiedArchiveFile(sessionId: String, audioRevision: Long): File? = runCatching {
        if (UUID.fromString(sessionId).toString() != sessionId) return@runCatching null
        val file = store.archiveAudio(sessionId)
        if (file.canonicalFile != file.absoluteFile || !Files.isRegularFile(file.toPath(), NOFOLLOW_LINKS)) {
            return@runCatching null
        }
        // 读取已落盘的会话元数据，核对归档修订号与文件字节长度。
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
}
