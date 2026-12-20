package com.promenar.infinity.recording

import com.promenar.infinity.domain.export.SessionExportEstimate
import com.promenar.infinity.domain.export.SessionExportFile
import com.promenar.infinity.domain.export.SessionExportFormat
import com.promenar.infinity.domain.export.SessionExportResult
import com.promenar.infinity.recording.contracts.RecordingAudioArchiveLocator
import com.promenar.infinity.recording.contracts.RecordingAudioRef
import com.promenar.infinity.recording.contracts.RecordingAudioSourceProvider
import com.promenar.infinity.recording.contracts.RecordingExportSink
import com.promenar.infinity.recording.contracts.RecordingM4aStreamEncoder
import java.io.DataInputStream
import java.io.File
import java.io.InputStream
import java.io.OutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.file.Files
import java.nio.file.LinkOption.NOFOLLOW_LINKS
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.ceil
import kotlinx.coroutines.*

enum class RecordingExportScope { ORGANIZED_ONLY, ORGANIZED_AND_RAW, RAW_ONLY }

enum class RecordingExportFormat(val extension: String, val mimeType: String) {
    MARKDOWN("md", "text/markdown"), TXT("txt", "text/plain"), HTML("html", "text/html"),
    PDF("pdf", "application/pdf"), PNG("png", "image/png"),
    WAV("wav", "audio/wav"), M4A("m4a", "audio/mp4"),
}

data class RecordingExportEstimate(
    val primaryFileCount: Int,
    val hasAttachmentArchive: Boolean,
    val approxBytes: Long,
    val approxPages: Int? = null,
)

data class RecordingExportFile(val file: File, val displayName: String, val mimeType: String)
data class RecordingExportResult(val files: List<RecordingExportFile>, val workDir: File)

data class RecordingExportContent(
    val title: String,
    val createdAt: Long,
    val exportedAt: Long,
    val durationMs: Long,
    val speakerCount: Int,
    val modelSummary: String?,
    val organizedMarkdown: String?,
    val rawSegments: List<RecordingExportLine>,
)

data class RecordingExportLine(val timestamp: String, val speaker: String?, val text: String)

interface RecordingDocumentExportRenderer {
    fun renderHtml(content: RecordingExportContent, format: RecordingExportFormat): String

    suspend fun renderPages(
        html: String,
        workDir: File,
        baseName: String,
        format: RecordingExportFormat,
        widthPx: Int,
    ): List<RecordingExportFile>

    fun formatBaseName(title: String, createdAtEpochMs: Long): String = recordingExportBaseName(title, createdAtEpochMs)
}

data class RecordingExportRequest(
    val session: RecordingSession,
    val audioRevision: Long = session.audio.audioRevision,
    val format: RecordingExportFormat,
    val scope: RecordingExportScope = RecordingExportScope.ORGANIZED_AND_RAW,
)

class OutputStreamRecordingExportSink(private val output: OutputStream) : RecordingExportSink {
    private val closed = AtomicBoolean(false)

    override suspend fun write(bytes: ByteArray, offset: Int, length: Int): Unit = withContext(Dispatchers.IO) {
        require(offset in 0..bytes.size && length in 0..(bytes.size - offset)) { "录音导出写入范围无效" }
        check(!closed.get()) { "录音导出输出流已关闭" }
        output.write(bytes, offset, length)
    }

    override fun close() {
        if (closed.compareAndSet(false, true)) output.close()
    }
}

class RecordingExporter(
    private val cacheDir: () -> File,
    private val htmlRenderer: ((RecordingExportContent, RecordingExportFormat) -> String)? = null,
    private val renderPages: (suspend (String, File, String, RecordingExportFormat, Int) -> List<RecordingExportFile>)? = null,
    private val baseName: (String, Long) -> String = ::recordingExportBaseName,
    private val audioSourceProvider: RecordingAudioSourceProvider? = null,
    private val audioArchiveLocator: RecordingAudioArchiveLocator? = null,
    private val m4aEncoder: RecordingM4aStreamEncoder? = null,
) {
    constructor(cacheDir: File) : this({ cacheDir })

    constructor(
        cacheDir: () -> File,
        documentRenderer: RecordingDocumentExportRenderer,
        audioSourceProvider: RecordingAudioSourceProvider? = null,
        audioArchiveLocator: RecordingAudioArchiveLocator? = null,
        m4aEncoder: RecordingM4aStreamEncoder? = null,
    ) : this(
        cacheDir = cacheDir,
        htmlRenderer = documentRenderer::renderHtml,
        renderPages = documentRenderer::renderPages,
        baseName = documentRenderer::formatBaseName,
        audioSourceProvider = audioSourceProvider,
        audioArchiveLocator = audioArchiveLocator,
        m4aEncoder = m4aEncoder,
    )

    private val root get() = File(cacheDir(), "recording-export")
    private val cleanupScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    fun buildDocument(
        session: RecordingSession,
        scope: RecordingExportScope,
        nowEpochMs: Long = System.currentTimeMillis(),
    ): RecordingExportContent {
        val organized = session.organized.takeIf { scope != RecordingExportScope.RAW_ONLY }
            ?.let(::stripStandaloneRecordingSeekLines)?.takeIf(String::isNotBlank)
        val source = session.organizedSource?.takeIf { organized != null }
        val speakers = session.segments.mapNotNull { it.speakerId }.toSet()
        val speakerCount = when {
            session.segments.isEmpty() -> 0
            session.distinguishSpeakers && speakers.isNotEmpty() -> speakers.size
            else -> 1
        }
        return RecordingExportContent(
            title = session.title,
            createdAt = session.createdAt,
            exportedAt = nowEpochMs,
            durationMs = session.durationMs,
            speakerCount = speakerCount,
            modelSummary = source?.let { listOf(it.provider, it.model).filter(String::isNotBlank).joinToString(" · ") },
            organizedMarkdown = organized,
            rawSegments = if (scope == RecordingExportScope.ORGANIZED_ONLY) emptyList() else session.segments.map {
                RecordingExportLine(recordingTimestamp(it.startMs), session.exportSpeaker(it), it.text)
            },
        )
    }

    fun estimate(session: RecordingSession, format: RecordingExportFormat, scope: RecordingExportScope): RecordingExportEstimate {
        if (format == RecordingExportFormat.WAV) {
            val bytes = if (session.audioBytes > 0L) 44L + session.audioBytes else 0L
            return RecordingExportEstimate(1, false, bytes)
        }
        if (format == RecordingExportFormat.M4A) {
            return RecordingExportEstimate(1, false, session.audio.archive?.encodedBytes ?: session.durationMs * 6L)
        }
        val doc = buildDocument(session, scope)
        if (format in setOf(RecordingExportFormat.MARKDOWN, RecordingExportFormat.TXT, RecordingExportFormat.HTML)) {
            return RecordingExportEstimate(1, false, renderContent(doc, format).encodeToByteArray().size.toLong())
        }
        val text = renderContent(doc, RecordingExportFormat.MARKDOWN)
        val lines = text.lineSequence().sumOf { ceil(it.length / 40.0).toLong().coerceAtLeast(1) }
        val height = 240L + lines * 52L + doc.rawSegments.size * 36L
        return if (format == RecordingExportFormat.PNG) {
            RecordingExportEstimate(1, false, height * EXPORT_WIDTH_PX / 5)
        } else {
            val pages = ceil(height / 2136.0).toInt().coerceAtLeast(1)
            RecordingExportEstimate(1, false, pages * 40_000L + text.length * 2L, pages)
        }
    }

    suspend fun export(
        session: RecordingSession, format: RecordingExportFormat, scope: RecordingExportScope,
    ): RecordingExportResult = stage { workDir ->
        if (format == RecordingExportFormat.WAV || format == RecordingExportFormat.M4A) {
            val file = File(workDir, "${baseName(session.title, session.createdAt)}.${format.extension}")
            OutputStreamRecordingExportSink(file.outputStream().buffered()).use { sink ->
                exportToSink(RecordingExportRequest(session, format = format, scope = scope), sink)
            }
            return@stage listOf(RecordingExportFile(file, file.name, format.mimeType))
        }
        val doc = buildDocument(session, scope)
        val base = baseName(doc.title, doc.createdAt)
        if (format == RecordingExportFormat.PNG || format == RecordingExportFormat.PDF) {
            val pages = renderPages ?: throw UnsupportedOperationException("当前平台不支持录音 PDF 或图片导出")
            pages(renderHtml(doc, format), workDir, base, format, EXPORT_WIDTH_PX)
        } else {
            val file = File(workDir, "$base.${format.extension}")
            val content = renderContent(doc, format)
            file.outputStream().buffered().use { copyRecordingExport(content.byteInputStream(), it) }
            listOf(RecordingExportFile(file, file.name, format.mimeType))
        }
    }

    /** 输出到调用方提供的接收器，由调用方负责关闭。 */
    suspend fun exportToSink(request: RecordingExportRequest, sink: RecordingExportSink) {
        currentCoroutineContext().ensureActive()
        when (request.format) {
            RecordingExportFormat.MARKDOWN, RecordingExportFormat.TXT, RecordingExportFormat.HTML -> {
                val doc = buildDocument(request.session, request.scope)
                sink.write(renderContent(doc, request.format).encodeToByteArray())
            }
            RecordingExportFormat.WAV -> exportWavToSink(request, sink)
            RecordingExportFormat.M4A -> exportM4aToSink(request, sink)
            RecordingExportFormat.PDF, RecordingExportFormat.PNG ->
                throw UnsupportedOperationException("录音 PDF 或图片需要页面渲染导出")
        }
    }

    private suspend fun exportWavToSink(request: RecordingExportRequest, sink: RecordingExportSink) {
        val provider = audioSourceProvider ?: throw UnsupportedOperationException("当前平台不支持流式录音 WAV 导出")
        provider.open(RecordingAudioRef(request.session.id, request.audioRevision)).use { reader ->
            val descriptor = reader.descriptor
            val format = descriptor.format
            require(format.channelCount == 1 && format.bitsPerSample == 16 && format.sampleRate in 1..Int.MAX_VALUE / 2) {
                "录音 WAV 导出需要单声道 PCM16 音频"
            }
            val totalFrames = descriptor.totalFrames
            require(totalFrames in 0L..((0xffff_ffffL - 36L) / 2L)) { "录音音频帧数超出 WAV 容量" }
            val audioBytes = totalFrames * 2L
            val header = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN)
            header.put("RIFF".encodeToByteArray()).putInt((audioBytes + 36L).toInt())
            header.put("WAVEfmt ".encodeToByteArray()).putInt(16).putShort(1).putShort(1)
            header.putInt(format.sampleRate).putInt(format.sampleRate * 2).putShort(2).putShort(16)
            header.put("data".encodeToByteArray()).putInt(audioBytes.toInt())
            sink.write(header.array())

            val samples = ShortArray(8192)
            val bytes = ByteArray(16384)
            var writtenFrames = 0L
            while (true) {
                currentCoroutineContext().ensureActive()
                val count = reader.read(samples)
                check(count in 0..samples.size && count.toLong() <= totalFrames - writtenFrames) {
                    "录音 WAV 导出读取帧数异常"
                }
                if (count == 0) break
                repeat(count) { index ->
                    val sample = samples[index].toInt()
                    bytes[index * 2] = sample.toByte()
                    bytes[index * 2 + 1] = (sample shr 8).toByte()
                }
                sink.write(bytes, length = count * 2)
                writtenFrames += count.toLong()
            }
            check(writtenFrames == totalFrames) { "录音 WAV 导出帧数不一致" }
        }
    }

    private suspend fun exportM4aToSink(request: RecordingExportRequest, sink: RecordingExportSink): Unit =
        withContext(Dispatchers.IO) {
            val archive = audioArchiveLocator?.verifiedArchiveFile(request.session.id, request.audioRevision)
            if (archive != null) {
                Files.newInputStream(archive.toPath(), NOFOLLOW_LINKS).use { input ->
                    val buffer = ByteArray(64 * 1024)
                    while (true) {
                        ensureActive()
                        val count = input.read(buffer)
                        if (count < 0) break
                        sink.write(buffer, length = count)
                    }
                }
            } else {
                val encoder = m4aEncoder ?: throw UnsupportedOperationException("当前平台不支持录音 M4A 编码导出")
                val provider = audioSourceProvider ?: throw UnsupportedOperationException("当前平台缺少录音音频源")
                provider.open(RecordingAudioRef(request.session.id, request.audioRevision)).use { reader ->
                    encoder.encode(reader, sink)
                }
            }
        }

    suspend fun exportWav(session: RecordingSession, source: File): RecordingExportResult = stage { workDir ->
        val headerSize = RecordingStore.WAV_HEADER_BYTES.toLong()
        require(session.audioBytes in 1..RecordingStore.MAX_AUDIO_BYTES &&
            Files.isRegularFile(source.toPath(), NOFOLLOW_LINKS) && source.length() == headerSize + session.audioBytes) {
            "录音 WAV 文件缺失或长度不一致"
        }
        val file = File(workDir, "${baseName(session.title, session.createdAt)}.wav")
        Files.newInputStream(source.toPath(), NOFOLLOW_LINKS).buffered().use { input ->
            val header = ByteArray(headerSize.toInt())
            DataInputStream(input).readFully(header)
            require(header.decodeToString(0, 4) == "RIFF" && header.decodeToString(8, 12) == "WAVE") {
                "录音音频不是 WAV 文件"
            }
            file.outputStream().buffered().use { output ->
                output.write(header)
                copyRecordingExport(input, output, session.audioBytes)
                require(input.read() == -1) { "WAV 在导出期间变化" }
            }
        }
        listOf(RecordingExportFile(file, file.name, "audio/wav"))
    }

    private suspend fun stage(write: suspend (File) -> List<RecordingExportFile>): RecordingExportResult {
        var created: File? = null
        return try {
            withContext(Dispatchers.IO) {
                check(root.mkdirs() || root.isDirectory) { "无法创建录音导出目录" }
                val expiry = System.currentTimeMillis() - 24 * 60 * 60 * 1000L
                root.listFiles().orEmpty().filter { isManagedDirectory(it) && it.lastModified() < expiry }
                    .forEach { it.deleteRecursively() }
                val workDir = File(root, UUID.randomUUID().toString())
                check(workDir.mkdir()) { "无法创建临时录音导出目录" }
                created = workDir
                val files = write(workDir)
                ensureActive()
                workDir.setLastModified(System.currentTimeMillis())
                RecordingExportResult(files, workDir)
            }
        } catch (failure: Throwable) {
            withContext(NonCancellable + Dispatchers.IO) { created?.deleteRecursively() }
            throw failure
        }
    }

    fun release(result: RecordingExportResult) = release(result.workDir)

    fun release(target: File) {
        cleanupScope.launch { if (isManagedDirectory(target)) target.deleteRecursively() }
    }

    private fun isManagedDirectory(target: File): Boolean {
        val uuid = runCatching { UUID.fromString(target.name).toString() }.getOrNull()
        return target.name == uuid && target.parentFile?.canonicalFile == root.canonicalFile &&
            Files.isDirectory(target.toPath(), NOFOLLOW_LINKS)
    }

    private fun renderHtml(doc: RecordingExportContent, format: RecordingExportFormat): String =
        (htmlRenderer ?: throw UnsupportedOperationException("当前平台不支持录音 HTML 导出"))(doc, format)

    private fun renderContent(doc: RecordingExportContent, format: RecordingExportFormat): String {
        if (format == RecordingExportFormat.HTML) return renderHtml(doc, format)
        val markdown = format == RecordingExportFormat.MARKDOWN
        return buildString {
            if (markdown) append("# ")
            appendLine(doc.title.replace(Regex("[\\r\\n]+"), " "))
            appendLine()
            recordingExportTextMetadata(doc).forEach { appendLine(it) }
            doc.organizedMarkdown?.let {
                appendLine()
                appendLine(if (markdown) "## 整理稿" else "整理稿")
                appendLine()
                appendLine(it)
            }
            if (doc.rawSegments.isNotEmpty()) {
                appendLine()
                appendLine(if (markdown) "## 原始转写" else "原始转写")
                appendLine()
                for (segment in doc.rawSegments) {
                    if (markdown) append("- ")
                    append(segment.timestamp).append(' ')
                    segment.speaker?.let { append(it).append("  ") }
                    appendLine(if (markdown) segment.text.replace("\n", "\n  ") else segment.text)
                }
            }
        }
    }

    private companion object {
        const val EXPORT_WIDTH_PX = 1440
    }
}

private suspend fun copyRecordingExport(input: InputStream, output: OutputStream, exactBytes: Long? = null) {
    val buffer = ByteArray(64 * 1024)
    var remaining = exactBytes ?: Long.MAX_VALUE
    while (remaining > 0) {
        currentCoroutineContext().ensureActive()
        val count = input.read(buffer, 0, minOf(remaining, buffer.size.toLong()).toInt())
        if (count < 0) {
            require(exactBytes == null) { "WAV 在导出期间截断" }
            return
        }
        output.write(buffer, 0, count)
        remaining -= count
    }
}

private fun recordingExportBaseName(title: String, time: Long): String {
    val safe = title.replace(Regex("[^a-zA-Z0-9\u4e00-\u9fff_.-]"), "_").take(60).ifBlank { "recording" }
    val timestamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault()).format(Date(time))
    return "${safe}_$timestamp"
}

private fun recordingExportTextMetadata(doc: RecordingExportContent): List<String> {
    val timestamp = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault())
    return listOfNotNull(
        "录制时间：${timestamp.format(Date(doc.createdAt))}",
        "时长：${recordingTimestamp(doc.durationMs)}",
        "说话人数：${doc.speakerCount}",
        doc.modelSummary?.takeIf(String::isNotBlank)?.let { "整理模型：$it" },
        "导出时间：${timestamp.format(Date(doc.exportedAt))}",
    )
}

public fun RecordingExporter.estimate(
    session: RecordingSession, format: SessionExportFormat, scope: RecordingExportScope,
): SessionExportEstimate = estimate(session, RecordingExportFormat.valueOf(format.name), scope).let {
    SessionExportEstimate(it.primaryFileCount, it.hasAttachmentArchive, it.approxBytes, it.approxPages)
}

public suspend fun RecordingExporter.export(
    session: RecordingSession, format: SessionExportFormat, scope: RecordingExportScope,
): SessionExportResult = export(session, RecordingExportFormat.valueOf(format.name), scope).let {
    SessionExportResult(it.files.map { file -> SessionExportFile(file.file, file.displayName, file.mimeType) }, it.workDir)
}

public fun RecordingExporter.release(result: SessionExportResult): Unit = release(result.workDir)
