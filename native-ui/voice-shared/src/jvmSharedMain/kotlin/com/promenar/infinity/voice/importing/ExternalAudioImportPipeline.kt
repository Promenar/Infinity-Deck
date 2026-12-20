package com.promenar.infinity.voice.importing

import com.promenar.infinity.platform.KeyValueStoreFactory
import com.promenar.infinity.recording.RecordingController
import com.promenar.infinity.recording.RecordingLanguage
import com.promenar.infinity.recording.RecordingMode
import com.promenar.infinity.recording.RecordingPhase
import com.promenar.infinity.recording.RecordingSession
import com.promenar.infinity.recording.RecordingStore
import com.promenar.infinity.recording.contracts.RecordingAudioAvailability
import com.promenar.infinity.recording.contracts.RecordingAudioMetadata
import com.promenar.infinity.voice.mediaimport.ExternalAudioDecodeProgress
import com.promenar.infinity.voice.mediaimport.ExternalAudioDecoder
import com.promenar.infinity.voice.mediaimport.ExternalAudioImportError
import com.promenar.infinity.voice.mediaimport.ExternalAudioImportException
import com.promenar.infinity.voice.mediaimport.ExternalAudioImportFormats
import com.promenar.infinity.voice.mediaimport.ExternalAudioImportResult
import com.promenar.infinity.voice.mediaimport.ExternalAudioMetadata
import com.promenar.infinity.voice.mediaimport.toExternalAudioImportError
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.file.Files
import java.nio.file.StandardCopyOption.ATOMIC_MOVE
import java.nio.file.StandardCopyOption.REPLACE_EXISTING
import java.util.UUID
import kotlin.math.roundToInt
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * 外部音视频离线探测与 16kHz Mono PCM16 WAV 解码抽象接缝：
 * 默认由 `:core-voice-import` 的 [ExternalAudioDecoder] 实现（Android `MediaExtractor+MediaCodec`、
 * macOS `AVAssetReader` `libmacimport.dylib`、纯 WAV 零原生快速路径），同时便于单元测试注入慢速/可取消桩。
 */
public interface ExternalAudioImporter {
    public suspend fun probe(file: File): ExternalAudioMetadata

    public suspend fun decodeTo16kMonoWav(
        source: File,
        targetWav: File,
        onProgress: (ExternalAudioDecodeProgress) -> Unit = {},
    ): ExternalAudioImportResult
}

/** 委托给 `:core-voice-import` 跨端原生解码器的默认实现（零 FFmpeg）。 */
public class PlatformExternalAudioImporter(
    private val decoder: ExternalAudioDecoder = ExternalAudioDecoder(),
) : ExternalAudioImporter {
    override suspend fun probe(file: File): ExternalAudioMetadata =
        decoder.probe(file)

    override suspend fun decodeTo16kMonoWav(
        source: File,
        targetWav: File,
        onProgress: (ExternalAudioDecodeProgress) -> Unit,
    ): ExternalAudioImportResult = decoder.decodeTo16kMonoWav(
        source = source,
        targetWav = targetWav,
        onProgress = onProgress,
    )
}

/** 外部音视频导入参数。 */
public data class ExternalImportOptions(
    val customTitle: String? = null,
    val autoRecognize: Boolean = true,
    val rewriteOrganized: Boolean = true,
    val mode: RecordingMode? = null,
    val distinguishSpeakers: Boolean? = null,
    val outputLanguage: RecordingLanguage? = null,
    val hotwords: List<String> = emptyList(),
)

/** 外部音视频导入管线的响应式 UI 状态流模型。 */
public sealed interface ExternalImportUiState {
    public data object Idle : ExternalImportUiState

    public data class Probing(
        val sourceFileName: String,
    ) : ExternalImportUiState

    public data class Transcoding(
        val sourceFileName: String,
        val sessionId: String,
        val decodedMs: Long,
        val totalMs: Long,
        val progressPercent: Int,
        val fraction: Float,
    ) : ExternalImportUiState

    public data class Finalizing(
        val sourceFileName: String,
        val sessionId: String,
    ) : ExternalImportUiState

    public data class Completed(
        val sourceFileName: String,
        val session: RecordingSession,
        val durationMs: Long,
        val audioBytes: Long,
        val triggeredOfflineRecognition: Boolean,
    ) : ExternalImportUiState

    public data class Cancelled(
        val sourceFileName: String,
    ) : ExternalImportUiState

    public data class Failed(
        val sourceFileName: String,
        val error: ExternalAudioImportError,
        val message: String,
    ) : ExternalImportUiState
}

/**
 * Infinity Voice 外部音视频（`MP3 / M4A / WAV / AAC / FLAC / MP4 / MOV`）导入管线：
 * 1. 先在 `<recordingsDir>/.import-<uuid>.tmp` 隔离暂存目录内解码重采样为标准 16kHz 单声道 PCM16 `audio.wav`；
 * 2. 严格核验 WAV RIFF/fmt/data 头、采样率、声道数、帧对齐与精确 `audioBytes`/`durationMs`；
 * 3. 原子发布至正式会话目录、持久化 `RecordingSession` 并异步构建 `envelope.json` 波形包络缓存；
 * 4. 取消或损坏文件异常时在 `NonCancellable` 块中彻底清理半成品目录，绝不残留垃圾文件；
 * 5. 入库完成后通知 `RecordingController` 刷新会话列表，并按参数自动触发离线识别（X-ASR + SenseVoice + 说话人 + AI 整理）。
 */
public class ExternalAudioImportPipeline(
    private val recordingsDir: File,
    private val store: RecordingStore,
    private val importer: ExternalAudioImporter = PlatformExternalAudioImporter(),
    private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.IO),
    private val controllerProvider: () -> RecordingController? = { null },
    private val onSessionCommitted: (suspend (RecordingSession) -> Unit)? = null,
    private val offlineRecognitionTrigger: ((sessionId: String, rewriteOrganized: Boolean) -> Unit)? = null,
    private val clockMillis: () -> Long = System::currentTimeMillis,
) : AutoCloseable {

    private val importMutex = Mutex()
    private val jobLock = Any()
    private var activeJob: Job? = null

    private val _state = MutableStateFlow<ExternalImportUiState>(ExternalImportUiState.Idle)
    public val state: StateFlow<ExternalImportUiState> = _state.asStateFlow()

    /** 在管线托管作用域异步启动外部文件导入（若已有进行中任务则先安全取消）。 */
    public fun startImport(
        sourceFile: File,
        options: ExternalImportOptions = ExternalImportOptions(),
    ): Job {
        val previous = synchronized(jobLock) { activeJob }
        val launched = scope.launch {
            previous?.cancelAndJoin()
            importFile(sourceFile = sourceFile, options = options)
        }
        synchronized(jobLock) {
            activeJob = launched
        }
        return launched
    }

    /** 取消当前正在进行的导入任务。 */
    public fun cancelActiveImport() {
        synchronized(jobLock) {
            activeJob?.cancel()
        }
    }

    /** 重置已完成、已取消或已失败的提示状态为 [ExternalImportUiState.Idle]。 */
    public fun resetState() {
        val current = _state.value
        if (current is ExternalImportUiState.Idle ||
            current is ExternalImportUiState.Completed ||
            current is ExternalImportUiState.Cancelled ||
            current is ExternalImportUiState.Failed
        ) {
            _state.value = ExternalImportUiState.Idle
        }
    }

    /** 在 IO 调度器上探测待导入文件的时长、采样率与声道信息，供导入确认弹层预览。 */
    public suspend fun probeSource(sourceFile: File): Result<ExternalAudioMetadata> =
        withContext(Dispatchers.IO) {
            runCatching {
                validateSourceBeforeDecode(sourceFile)
                importer.probe(sourceFile)
            }
        }

    /**
     * 挂起执行单个外部音视频文件导入；成功返回落盘的 [RecordingSession]，
     * 业务失败返回 `Result.failure`，协程取消时清理暂存目录后原样抛出 [CancellationException]。
     */
    public suspend fun importFile(
        sourceFile: File,
        options: ExternalImportOptions = ExternalImportOptions(),
    ): Result<RecordingSession> = importMutex.withLock {
        val sourceName = sourceFile.name.ifBlank { "外部音频" }
        val sessionId = UUID.randomUUID().toString()
        recordingsDir.mkdirs()
        val stagingDir = File(recordingsDir, "$STAGING_DIR_PREFIX$sessionId.tmp")
        val finalDir = File(recordingsDir, sessionId)
        var committed = false

        try {
            currentCoroutineContext().ensureActive()
            _state.value = ExternalImportUiState.Probing(sourceFileName = sourceName)

            validateSourceBeforeDecode(sourceFile)
            val metadata = importer.probe(sourceFile)
            currentCoroutineContext().ensureActive()

            stagingDir.deleteRecursively()
            check(stagingDir.mkdirs()) { "无法创建外部音频导入暂存目录" }
            val stagedWav = File(stagingDir, "audio.wav")

            _state.value = ExternalImportUiState.Transcoding(
                sourceFileName = sourceName,
                sessionId = sessionId,
                decodedMs = 0L,
                totalMs = metadata.durationMs,
                progressPercent = 0,
                fraction = 0f,
            )

            val decodeResult = withContext(Dispatchers.IO) {
                importer.decodeTo16kMonoWav(
                    source = sourceFile,
                    targetWav = stagedWav,
                    onProgress = { progress ->
                        val fraction = progress.fraction.coerceIn(0f, 1f)
                        val percent = (fraction * 100f).roundToInt().coerceIn(0, 100)
                        _state.value = ExternalImportUiState.Transcoding(
                            sourceFileName = sourceName,
                            sessionId = sessionId,
                            decodedMs = progress.decodedMs,
                            totalMs = if (progress.totalMs > 0L) progress.totalMs else metadata.durationMs,
                            progressPercent = percent,
                            fraction = fraction,
                        )
                    },
                )
            }

            currentCoroutineContext().ensureActive()
            _state.value = ExternalImportUiState.Finalizing(
                sourceFileName = sourceName,
                sessionId = sessionId,
            )

            val verifiedAudioBytes = withContext(Dispatchers.IO) {
                verifyCanonical16kMonoWav(stagedWav = stagedWav, reportedFrames = decodeResult.pcmFrames)
            }

            val session = RecordingSession(
                id = sessionId,
                createdAt = clockMillis(),
                title = resolveDefaultTitle(sourceFile = sourceFile, customTitle = options.customTitle),
                phase = RecordingPhase.Finished,
                audioBytes = verifiedAudioBytes,
                mode = options.mode ?: store.mode,
                fallback = store.fallback,
                hotwords = options.hotwords,
                distinguishSpeakers = options.distinguishSpeakers ?: store.distinguishSpeakers,
                outputLanguage = options.outputLanguage ?: store.outputLanguage,
                liveOrganization = store.liveOrganization,
                audio = RecordingAudioMetadata(
                    audioRevision = 1L,
                    representationRevision = 1L,
                    availability = RecordingAudioAvailability.PCM_ONLY,
                ),
            )

            withContext(Dispatchers.IO) {
                check(!finalDir.exists()) { "目标录音会话目录已存在：$sessionId" }
                check(finalDir.mkdirs()) { "无法创建目标录音会话目录：$sessionId" }
                val finalWav = store.audio(sessionId)
                Files.move(stagedWav.toPath(), finalWav.toPath(), ATOMIC_MOVE, REPLACE_EXISTING)
                store.write(session)
                committed = true
                stagingDir.deleteRecursively()
            }

            // 异步构建并持久化 envelope.json 波形包络缓存（同时保证短音频可立即在列表预览波形）。
            scope.launch(Dispatchers.IO) {
                runCatching { store.playbackEnvelope(session) }
            }

            val controller = controllerProvider()
            controller?.reloadFromDisk()
            onSessionCommitted?.invoke(session)

            val triggeredRecognition = if (options.autoRecognize) {
                when {
                    offlineRecognitionTrigger != null -> {
                        offlineRecognitionTrigger.invoke(session.id, options.rewriteOrganized)
                        true
                    }
                    controller != null -> {
                        controller.recognize(id = session.id, rewriteOrganized = options.rewriteOrganized)
                        true
                    }
                    else -> false
                }
            } else {
                false
            }

            _state.value = ExternalImportUiState.Completed(
                sourceFileName = sourceName,
                session = session,
                durationMs = session.durationMs,
                audioBytes = session.audioBytes,
                triggeredOfflineRecognition = triggeredRecognition,
            )
            Result.success(session)
        } catch (cancelled: CancellationException) {
            withContext(NonCancellable + Dispatchers.IO) {
                cleanupFailedStaging(stagingDir = stagingDir, finalDir = finalDir, committed = committed)
                _state.value = ExternalImportUiState.Cancelled(sourceFileName = sourceName)
            }
            throw cancelled
        } catch (error: Throwable) {
            withContext(NonCancellable + Dispatchers.IO) {
                cleanupFailedStaging(stagingDir = stagingDir, finalDir = finalDir, committed = committed)
            }
            val classified = error.toExternalAudioImportError()
            val message = error.message?.takeIf(String::isNotBlank) ?: "外部音视频文件导入失败"
            _state.value = ExternalImportUiState.Failed(
                sourceFileName = sourceName,
                error = classified,
                message = message,
            )
            Result.failure(
                if (error is ExternalAudioImportException) error
                else ExternalAudioImportException(classified, message, error),
            )
        }
    }

    override fun close() {
        cancelActiveImport()
    }

    private fun validateSourceBeforeDecode(sourceFile: File) {
        if (!sourceFile.exists() || !sourceFile.isFile || !sourceFile.canRead()) {
            throw ExternalAudioImportException(
                ExternalAudioImportError.IO_ERROR,
                "外部媒体文件不存在或无法读取：${sourceFile.name}",
            )
        }
        if (!ExternalAudioImportFormats.isSupportedFile(sourceFile)) {
            val ext = ExternalAudioImportFormats.extractExtension(sourceFile.name).ifEmpty { "无扩展名" }
            throw ExternalAudioImportException(
                ExternalAudioImportError.UNSUPPORTED_FORMAT,
                "不支持的外部媒体格式（.$ext），仅支持 MP3 / M4A / WAV / AAC / FLAC / MP4 / MOV",
            )
        }
        if (sourceFile.length() <= 0L) {
            throw ExternalAudioImportException(
                ExternalAudioImportError.CORRUPT_MEDIA,
                "外部媒体文件为空：${sourceFile.name}",
            )
        }
    }

    /**
     * 严格核验生成的 `audio.wav` 是否为标准 44 字节头、16kHz、单声道、16-bit PCM WAV，
     * 并返回偶数对齐且不超过 `RecordingStore.MAX_AUDIO_BYTES` 的精确 PCM 字节数。
     */
    private fun verifyCanonical16kMonoWav(stagedWav: File, reportedFrames: Long): Long {
        if (!stagedWav.isFile || stagedWav.length() <= RecordingStore.WAV_HEADER_BYTES) {
            throw ExternalAudioImportException(
                ExternalAudioImportError.CORRUPT_MEDIA,
                "转码后的音频为空或缺少有效 WAV 数据",
            )
        }
        val header = ByteArray(RecordingStore.WAV_HEADER_BYTES.toInt())
        stagedWav.inputStream().use { input ->
            var offset = 0
            while (offset < header.size) {
                val read = input.read(header, offset, header.size - offset)
                if (read < 0) break
                offset += read
            }
            if (offset != header.size) {
                throw ExternalAudioImportException(
                    ExternalAudioImportError.CORRUPT_MEDIA,
                    "转码后的 WAV 文件头不完整",
                )
            }
        }
        val buf = ByteBuffer.wrap(header).order(ByteOrder.LITTLE_ENDIAN)
        val riff = header.decodeToString(0, 4)
        val wave = header.decodeToString(8, 12)
        val fmt = header.decodeToString(12, 16)
        val audioFormat = buf.getShort(20).toInt() and 0xffff
        val channels = buf.getShort(22).toInt() and 0xffff
        val sampleRate = buf.getInt(24)
        val bitsPerSample = buf.getShort(34).toInt() and 0xffff
        val dataTag = header.decodeToString(36, 40)
        val declaredDataBytes = buf.getInt(40).toLong() and 0xffff_ffffL

        if (riff != "RIFF" || wave != "WAVE" || fmt != "fmt " || dataTag != "data") {
            throw ExternalAudioImportException(
                ExternalAudioImportError.CORRUPT_MEDIA,
                "转码产物不是标准规范 PCM WAV 结构",
            )
        }
        if (audioFormat != 1 ||
            channels != ExternalAudioImportFormats.TARGET_CHANNEL_COUNT ||
            sampleRate != ExternalAudioImportFormats.TARGET_SAMPLE_RATE_HZ ||
            bitsPerSample != ExternalAudioImportFormats.TARGET_BITS_PER_SAMPLE
        ) {
            throw ExternalAudioImportException(
                ExternalAudioImportError.CORRUPT_MEDIA,
                "转码产物规格不匹配（预期 16000Hz 单声道 PCM16，实际 ${sampleRate}Hz/${channels}ch/${bitsPerSample}bit）",
            )
        }

        val actualPayloadBytes = (stagedWav.length() - RecordingStore.WAV_HEADER_BYTES) and -2L
        val audioBytes = minOf(actualPayloadBytes, declaredDataBytes and -2L)
        if (audioBytes <= 0L || reportedFrames <= 0L) {
            throw ExternalAudioImportException(
                ExternalAudioImportError.NO_AUDIO_TRACK,
                "外部媒体未解码出有效音频帧",
            )
        }
        if (audioBytes > RecordingStore.MAX_AUDIO_BYTES) {
            throw ExternalAudioImportException(
                ExternalAudioImportError.IO_ERROR,
                "导入音频时长超出单条录音容量上限",
            )
        }
        return audioBytes
    }

    private fun cleanupFailedStaging(stagingDir: File, finalDir: File, committed: Boolean) {
        runCatching { stagingDir.deleteRecursively() }
        if (!committed && finalDir.exists()) {
            runCatching { finalDir.deleteRecursively() }
        }
    }

    public companion object {
        internal const val STAGING_DIR_PREFIX: String = ".import-"
        private const val MAX_TITLE_CHARS = 80

        /** 从外部源文件名派生干净可读的默认录音会话标题。 */
        public fun resolveDefaultTitle(sourceFile: File, customTitle: String? = null): String {
            customTitle?.trim()?.takeIf(String::isNotEmpty)?.let { return it.take(MAX_TITLE_CHARS) }
            val rawName = sourceFile.name
            val dot = rawName.lastIndexOf('.')
            val stem = (if (dot > 0) rawName.substring(0, dot) else rawName)
                .replace(Regex("[\\r\\n\\t]+"), " ")
                .trim()
            return if (stem.isNotEmpty()) {
                stem.take(MAX_TITLE_CHARS)
            } else {
                "导入音频"
            }
        }

        internal const val IMPORTED_SESSIONS_NAMESPACE: String = "voice_imported_sessions"
        internal const val KEY_IMPORTED_SESSION_IDS: String = "session_ids"
    }
}

internal fun recordVoiceImportedSessionId(preferences: KeyValueStoreFactory, sessionId: String) {
    if (sessionId.isBlank()) return
    val store = preferences.open(ExternalAudioImportPipeline.IMPORTED_SESSIONS_NAMESPACE)
    val updated = store.getStringSet(ExternalAudioImportPipeline.KEY_IMPORTED_SESSION_IDS, emptySet())
        .orEmpty() + sessionId
    store.edit(commit = true) {
        putStringSet(ExternalAudioImportPipeline.KEY_IMPORTED_SESSION_IDS, updated)
    }
}

internal fun readVoiceImportedSessionIds(preferences: KeyValueStoreFactory): Set<String> =
    preferences.open(ExternalAudioImportPipeline.IMPORTED_SESSIONS_NAMESPACE)
        .getStringSet(ExternalAudioImportPipeline.KEY_IMPORTED_SESSION_IDS, emptySet())
        .orEmpty()
