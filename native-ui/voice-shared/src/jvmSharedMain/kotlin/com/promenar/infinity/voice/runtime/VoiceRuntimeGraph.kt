package com.promenar.infinity.voice.runtime

import com.promenar.infinity.data.local.inference.LocalInferenceEngine
import com.promenar.infinity.data.local.inference.LocalModelStorage
import com.promenar.infinity.data.security.SecretStore
import com.promenar.infinity.infra.util.Sha256Utils
import com.promenar.infinity.platform.KeyValueStoreFactory
import com.promenar.infinity.platform.PlatformAssets
import com.promenar.infinity.platform.PlatformPaths
import com.promenar.infinity.recording.RecordingArchiveEncodeOptions
import com.promenar.infinity.recording.RecordingAudioArchiveCoordinator
import com.promenar.infinity.recording.RecordingAudioArchiver
import com.promenar.infinity.recording.RecordingController
import com.promenar.infinity.recording.RecordingDocument
import com.promenar.infinity.recording.RecordingExporter
import com.promenar.infinity.recording.RecordingHotwordStore
import com.promenar.infinity.recording.RecordingLibraryBackend
import com.promenar.infinity.recording.RecordingSession
import com.promenar.infinity.recording.RecordingStore
import com.promenar.infinity.recording.RecordingVoiceStore
import com.promenar.infinity.recording.contracts.RecordingAudioArchiveLocator
import com.promenar.infinity.recording.contracts.RecordingAudioFormat
import com.promenar.infinity.recording.contracts.RecordingAudioSourceReader
import com.promenar.infinity.recording.contracts.RecordingExportSink
import com.promenar.infinity.recording.contracts.RecordingM4aStreamEncoder
import com.promenar.infinity.recording.decodeRecordingSession
import com.promenar.infinity.recording.validSessionId
import com.promenar.infinity.utils.AtomicFileOps
import com.promenar.infinity.voice.ai.StandaloneRecordingTextProcessingGateway
import com.promenar.infinity.voice.ai.VoiceLocalModelSelector
import com.promenar.infinity.voice.backup.VoiceBackupManager
import com.promenar.infinity.voice.brand.VoiceBrandConfig
import com.promenar.infinity.voice.brand.VoiceOnboardingStore
import com.promenar.infinity.voice.hotword.StandaloneHotwordSourceGateway
import com.promenar.infinity.voice.importing.ExternalAudioImportPipeline
import com.promenar.infinity.voice.llm.VoiceByokStore
import com.promenar.infinity.voice.models.VoiceModelCenterController
import com.promenar.infinity.voice.sync.VoiceSyncCoordinator
import com.promenar.infinity.voice.sync.VoiceSyncDatabase
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.file.Files
import java.nio.file.LinkOption.NOFOLLOW_LINKS
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.cancel
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext

/**
 * Infinity Voice 跨端单入口零 UI 运行时装配图：
 * 聚合平台隔离存储路径、偏好、加密密钥库、平台资产、录音会话库、云端 BYOK 配置、
 * 独立文本整理网关、无 POI 热词文档解析器、统一离线模型中心 4 卡控制器、后台 M4A 归档协调器、
 * 完整 7 格式文档与音频导出器、核心录音控制器、外部音视频导入管线、11 表轻量单域局域网同步协调器、
 * `.ivb`/`.iwb` 备份迁移管理器与两步极简引导状态仓库。
 */
public class VoiceRuntimeGraph(
    public val brand: VoiceBrandConfig,
    public val paths: PlatformPaths,
    public val preferences: KeyValueStoreFactory,
    public val secrets: SecretStore,
    public val assets: PlatformAssets,
    public val store: RecordingStore,
    public val hotwordStore: RecordingHotwordStore,
    public val voiceStore: RecordingVoiceStore,
    public val byokStore: VoiceByokStore,
    public val localModelStorage: LocalModelStorage,
    public val localModelSelector: VoiceLocalModelSelector,
    public val textGateway: StandaloneRecordingTextProcessingGateway,
    public val hotwordReader: StandaloneHotwordSourceGateway,
    public val modelCenter: VoiceModelCenterController,
    public val archiveCoordinator: RecordingAudioArchiveCoordinator,
    public val exporter: RecordingExporter,
    public val controller: RecordingController,
    public val importPipeline: ExternalAudioImportPipeline,
    public val syncDatabase: VoiceSyncDatabase,
    public val syncCoordinator: VoiceSyncCoordinator,
    public val backupManager: VoiceBackupManager,
    public val onboardingStore: VoiceOnboardingStore,
    private val runtimeScope: CoroutineScope,
    private val localInferenceEngineCloser: (() -> Unit)? = null,
    private val platformExtrasCloser: (() -> Unit)? = null,
) : AutoCloseable {

    private val closed = AtomicBoolean(false)

    override fun close() {
        if (!closed.compareAndSet(false, true)) return
        runCatching { importPipeline.close() }
        runCatching { syncCoordinator.close() }
        runCatching { modelCenter.close() }
        runCatching { runtimeScope.cancel() }
        runCatching { localInferenceEngineCloser?.invoke() }
        runCatching { platformExtrasCloser?.invoke() }
        runCatching { syncDatabase.close() }
    }
}

/**
 * 独立版零 Room、零 Deck 工作区依赖的本地录音整理稿文件发布后端（双端通用）。
 */
internal class VoiceFileRecordingLibraryBackend(
    private val rootDir: File,
) : RecordingLibraryBackend {
    private val writeLock = Any()

    override suspend fun find(id: String): RecordingDocument? = readDocument(documentFile(id))

    override suspend fun create(id: String, filename: String, content: ByteArray): RecordingDocument =
        synchronized(writeLock) {
            rootDir.mkdirs()
            val target = documentFile(id)
            check(!Files.exists(target.toPath(), NOFOLLOW_LINKS)) { "录音整理稿文件已存在：$id" }
            AtomicFileOps.writeBytesAtomically(target, content)
            RecordingDocument(target.absolutePath, Sha256Utils.hash(content))
        }

    override suspend fun update(id: String, base: RecordingDocument, content: String): RecordingDocument =
        synchronized(writeLock) {
            rootDir.mkdirs()
            val target = documentFile(id)
            check(readDocument(target) == base) { "录音整理稿版本冲突：$id" }
            AtomicFileOps.writeTextAtomically(target, content)
            RecordingDocument(target.absolutePath, Sha256Utils.hash(content))
        }

    override suspend fun confirm(id: String) = Unit

    override suspend fun remove(id: String) {
        synchronized(writeLock) {
            Files.deleteIfExists(documentFile(id).toPath())
        }
    }

    private fun documentFile(id: String): File {
        require(validSessionId(id)) { "无效的录音会话标识：$id" }
        return File(rootDir, "$id.md")
    }

    private fun readDocument(target: File): RecordingDocument? =
        if (Files.isRegularFile(target.toPath(), NOFOLLOW_LINKS)) {
            RecordingDocument(target.absolutePath, Sha256Utils.hashFile(target))
        } else {
            null
        }
}

/**
 * 已校验 M4A 归档定位器（双端通用）：核验 `transcript.json` 中的 `audioRevision` 与磁盘 `audio.m4a` 长度一致后复用现成归档导出。
 */
internal class VerifiedVoiceArchiveLocator(
    private val store: RecordingStore,
) : RecordingAudioArchiveLocator {
    override fun verifiedArchiveFile(sessionId: String, audioRevision: Long): File? = runCatching {
        if (!validSessionId(sessionId)) return@runCatching null
        val file = store.archiveAudio(sessionId)
        if (file.canonicalFile != file.absoluteFile || !Files.isRegularFile(file.toPath(), NOFOLLOW_LINKS)) {
            return@runCatching null
        }
        val metadata = file.resolveSibling("transcript.json").toPath()
        if (!Files.isRegularFile(metadata, NOFOLLOW_LINKS)) return@runCatching null
        val session = Files.newInputStream(metadata, NOFOLLOW_LINKS).bufferedReader().use {
            decodeRecordingSession(it.readText())
        }
        val archive = session.audio.archive ?: return@runCatching null
        file.takeIf {
            session.id == sessionId &&
                session.audio.audioRevision == audioRevision &&
                archive.audioRevision == audioRevision &&
                archive.format == RecordingAudioFormat.M4A_AAC_LC &&
                archive.verificationVersion > 0 &&
                archive.encodedBytes > 0L &&
                file.length() == archive.encodedBytes
        }
    }.getOrNull()
}

/**
 * 基于平台 [RecordingAudioArchiver] 的按需流式 M4A 编码导出器：
 * 当会话尚未生成后台 `audio.m4a` 归档时，从 PCM 读取器暂存并编码为 AAC-LC M4A，使 Android 与 macOS 均支持全 7 格式导出。
 */
internal class ArchiverBackedM4aStreamEncoder(
    private val cacheDir: () -> File,
    private val archiver: RecordingAudioArchiver,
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
            val stagingDir = Files.createTempDirectory(baseCache.toPath(), "voice-m4a-export-").toFile()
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

/** 延迟持有对 [LocalInferenceEngine] 的可选按需创建句柄，避免应用冷启动立即加载原生推理库。 */
internal class LazyLocalInferenceHolder(
    private val factory: () -> LocalInferenceEngine?,
) {
    private val lock = Any()
    @Volatile
    private var instance: LocalInferenceEngine? = null
    @Volatile
    private var initialized: Boolean = false

    fun getOrCreate(): LocalInferenceEngine? {
        if (initialized) return instance
        return synchronized(lock) {
            if (!initialized) {
                instance = runCatching { factory() }.getOrNull()
                initialized = true
            }
            instance
        }
    }

    fun closeIfCreated() {
        val existing = synchronized(lock) {
            val current = instance
            instance = null
            initialized = true
            current
        }
        existing?.release()
    }
}
