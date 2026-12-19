package com.promenar.infinity.recording.host

import com.promenar.infinity.data.local.inference.ModelDownloadIntegrityException
import com.promenar.infinity.data.local.inference.ModelDownloader
import com.promenar.infinity.data.local.inference.RecordingModelInstaller
import com.promenar.infinity.data.local.inference.RecordingModelPackage
import com.promenar.infinity.recording.RecordingAsrDownload
import com.promenar.infinity.recording.RecordingAsrModelManager
import com.promenar.infinity.recording.RecordingAsrModelState
import com.promenar.infinity.recording.RecordingAsrPackage
import com.promenar.infinity.recording.RecordingMessage
import com.promenar.infinity.recording.RecordingRefineDownload
import com.promenar.infinity.recording.RecordingRefineModelManager
import com.promenar.infinity.recording.RecordingSpeakerDownload
import com.promenar.infinity.recording.RecordingSpeakerModelManager
import com.promenar.infinity.recording.contracts.RecordingBinaryDownloadGateway
import com.promenar.infinity.recording.contracts.RecordingLogger
import com.promenar.infinity.recording.contracts.RecordingModelAssetGateway
import com.promenar.infinity.recording.contracts.RecordingModelAssetLease
import com.promenar.infinity.recording.contracts.RecordingModelAssetState
import com.promenar.infinity.recording.contracts.RecordingModelDownloadPort
import com.promenar.infinity.recording.contracts.RecordingModelIntegrityException
import com.promenar.infinity.recording.contracts.RecordingModelKey
import com.promenar.infinity.recording.contracts.RecordingModelKeys
import java.io.File
import java.io.IOException
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

internal class InfinityRecordingBinaryDownloadGateway(
    private val downloader: ModelDownloader,
) : RecordingBinaryDownloadGateway {
    override suspend fun downloadFile(
        url: String,
        fileName: String,
        directory: File,
        expectedSha256: String,
        expectedBytes: Long,
        onProgress: (Long, Long) -> Unit,
    ): File = try {
        downloader.downloadFile(
            url = url,
            fileName = fileName,
            directory = directory,
            expectedSha256 = expectedSha256,
            expectedBytes = expectedBytes,
            onProgress = onProgress,
        ).getOrThrow()
    } catch (e: ModelDownloadIntegrityException) {
        throw RecordingModelIntegrityException(e.message ?: "模型文件校验失败", e)
    }

    override fun cancel() = downloader.cancel()
}

internal class RecordingAsrHttpDownload(
    private val gateway: RecordingBinaryDownloadGateway,
) : RecordingAsrDownload {
    constructor(downloader: ModelDownloader) : this(InfinityRecordingBinaryDownloadGateway(downloader))

    override suspend fun download(spec: RecordingAsrPackage, directory: File, progress: (Long, Long) -> Unit): File =
        gateway.downloadFile(spec.url, spec.archiveName, directory, spec.sha256, spec.bytes, progress)

    override fun cancel() = gateway.cancel()
}

internal class RecordingRefineHttpDownload(
    private val gateway: RecordingBinaryDownloadGateway,
) : RecordingRefineDownload {
    constructor(downloader: ModelDownloader) : this(InfinityRecordingBinaryDownloadGateway(downloader))

    override suspend fun downloadFile(
        url: String,
        fileName: String,
        directory: File,
        expectedSha256: String,
        expectedBytes: Long,
        progress: (Long, Long) -> Unit,
    ): File = gateway.downloadFile(url, fileName, directory, expectedSha256, expectedBytes, progress)

    override fun cancel() = gateway.cancel()
}

internal class RecordingSpeakerHttpDownload(
    private val gateway: RecordingBinaryDownloadGateway,
) : RecordingSpeakerDownload {
    constructor(downloader: ModelDownloader) : this(InfinityRecordingBinaryDownloadGateway(downloader))

    override suspend fun downloadFile(
        url: String,
        fileName: String,
        directory: File,
        expectedSha256: String,
        expectedBytes: Long,
        progress: (Long, Long) -> Unit,
    ): File = gateway.downloadFile(url, fileName, directory, expectedSha256, expectedBytes, progress)

    override fun cancel() = gateway.cancel()
}

internal class InfinityRecordingModelDownloadPort(
    private val installer: RecordingModelInstaller,
) : RecordingModelDownloadPort {
    override val manifest get() = installer.manifest.toRecordingRecommendedModelEntry()
    override val state: Flow<RecordingModelAssetState>
        get() = installer.state.map { it.toAssetState(installer.installed()) }.flowOn(Dispatchers.IO)

    override fun installed(): Boolean = installer.installed()
    override fun start() = installer.start()
    override fun pause() = installer.pause()
}

internal class InfinityRecordingModelAssetGateway(
    private val asr: RecordingAsrModelManager,
    private val refine: RecordingRefineModelManager,
    private val speaker: RecordingSpeakerModelManager,
    private val recommendedLlm: RecordingModelInstaller? = null,
    private val recommendedLlmDir: File? = null,
    private val logger: RecordingLogger = InfinityRecordingLogger,
) : RecordingModelAssetGateway {
    private val leaseCounts = mutableMapOf<RecordingModelKey, Int>()
    // 取消可能发生在管理器发出首个下载状态之前，用取消序号唤醒正在等待的调用方。
    private val cancelVersions = MutableStateFlow<Map<RecordingModelKey, Long>>(emptyMap())

    override fun observe(key: RecordingModelKey): Flow<RecordingModelAssetState> {
        validateKey(key)
        return when (key.modelId) {
            RecordingModelKeys.ASR_STREAMING_ID -> asr.state.map { it.toAssetState() }
            RecordingModelKeys.REFINE_SENSEVOICE_ID -> refine.state.map { it.toAssetState() }
            RecordingModelKeys.SPEAKER_DIARIZATION_ID -> speaker.state.map { it.toAssetState() }
            RecordingModelKeys.RECOMMENDED_LLM_GGUF_ID ->
                recommendedLlm?.let { InfinityRecordingModelDownloadPort(it).state }
                    ?: flowOf(RecordingModelAssetState.Missing)
            else -> throw IllegalArgumentException("未知录音模型：$key")
        }
    }

    override suspend fun ensureAvailable(key: RecordingModelKey): Unit = withContext(Dispatchers.IO) {
        val states = observe(key)
        if (isInstalled(key)) return@withContext
        val cancelVersion = cancelVersions.value[key] ?: 0L
        val initial = states.first()
        synchronized(this@InfinityRecordingModelAssetGateway) {
            checkNotCancelled(key, cancelVersion, cancelVersions.value)
            if (initial == RecordingModelAssetState.Missing) start(key)
        }

        var active = initial is RecordingModelAssetState.Downloading || initial == RecordingModelAssetState.Installing
        val terminal = states.combine(cancelVersions) { state, versions ->
            checkNotCancelled(key, cancelVersion, versions)
            when (state) {
                is RecordingModelAssetState.Downloading, RecordingModelAssetState.Installing -> active = true
                RecordingModelAssetState.Missing -> if (active) throw CancellationException("模型下载已取消")
                else -> Unit
            }
            state
        }.first { it == RecordingModelAssetState.Installed || it is RecordingModelAssetState.Failed }

        if (terminal is RecordingModelAssetState.Failed) {
            logger.warn("recording_model_asset_failed", mapOf(
                "modelId" to key.modelId,
                "version" to key.version,
                "messageCode" to terminal.messageCode.toString(),
            ))
            val message = terminal.reason ?: "模型安装失败（${terminal.messageCode}）"
            if (terminal.messageCode == RecordingMessage.ASR_INTEGRITY.code ||
                terminal.messageCode == RecordingMessage.SPEAKER_INTEGRITY.code
            ) {
                throw RecordingModelIntegrityException(message)
            }
            throw IOException(message)
        }
        if (!isInstalled(key)) throw IOException("模型安装文件缺失：$key")
    }

    override suspend fun acquire(key: RecordingModelKey): RecordingModelAssetLease {
        validateKey(key)
        val directory = withContext(Dispatchers.IO) {
            checkNotNull(installedDirectory(key)) { "模型尚未安装或安装目录不可用：$key" }
        }
        synchronized(leaseCounts) {
            leaseCounts[key] = (leaseCounts[key] ?: 0) + 1
        }
        val leasedKey = key
        return object : RecordingModelAssetLease {
            override val key: RecordingModelKey = leasedKey
            private val closed = AtomicBoolean(false)

            override fun localPath(assetName: String): String {
                check(!closed.get()) { "模型资产租约已关闭" }
                require(assetName.isNotBlank() && assetName != "." && ".." !in assetName &&
                    '/' !in assetName && '\\' !in assetName && ':' !in assetName && '\u0000' !in assetName
                ) { "模型资产名必须是相对文件名" }
                return File(directory, assetName).absolutePath
            }

            override fun close() {
                if (!closed.compareAndSet(false, true)) return
                synchronized(leaseCounts) {
                    val remaining = leaseCounts.getValue(key) - 1
                    if (remaining == 0) leaseCounts.remove(key) else leaseCounts[key] = remaining
                }
            }
        }
    }

    @Synchronized
    override fun cancel(key: RecordingModelKey) {
        validateKey(key)
        cancelVersions.value = cancelVersions.value + (key to ((cancelVersions.value[key] ?: 0L) + 1L))
        when (key.modelId) {
            RecordingModelKeys.ASR_STREAMING_ID -> asr.cancel()
            RecordingModelKeys.REFINE_SENSEVOICE_ID -> refine.cancel()
            RecordingModelKeys.SPEAKER_DIARIZATION_ID -> speaker.cancel()
            RecordingModelKeys.RECOMMENDED_LLM_GGUF_ID -> recommendedLlm?.pause()
        }
    }

    override fun isLeased(key: RecordingModelKey): Boolean = synchronized(leaseCounts) {
        (leaseCounts[key] ?: 0) > 0
    }

    fun canClean(key: RecordingModelKey): Boolean = !isLeased(key)

    private fun validateKey(key: RecordingModelKey) {
        val version = when (key.modelId) {
            RecordingModelKeys.ASR_STREAMING_ID -> asr.spec.version
            RecordingModelKeys.REFINE_SENSEVOICE_ID -> refine.spec.version
            RecordingModelKeys.SPEAKER_DIARIZATION_ID -> "v1"
            RecordingModelKeys.RECOMMENDED_LLM_GGUF_ID -> recommendedLlm?.manifest?.revision ?: RecordingModelPackage.revision
            else -> throw IllegalArgumentException("未知录音模型：$key")
        }
        require(key.version == version) { "录音模型版本不匹配：$key（当前版本 $version）" }
    }

    private fun isInstalled(key: RecordingModelKey): Boolean = when (key.modelId) {
        RecordingModelKeys.RECOMMENDED_LLM_GGUF_ID -> recommendedLlm?.installed() == true
        else -> installedDirectory(key) != null
    }

    private fun installedDirectory(key: RecordingModelKey): File? = when (key.modelId) {
        RecordingModelKeys.ASR_STREAMING_ID -> asr.installedDirectory()
        RecordingModelKeys.REFINE_SENSEVOICE_ID -> refine.installedDirectory()
        RecordingModelKeys.SPEAKER_DIARIZATION_ID -> speaker.installed()?.segmentation?.absoluteFile?.parentFile
        RecordingModelKeys.RECOMMENDED_LLM_GGUF_ID -> recommendedLlmDir?.takeIf { directory ->
            val manifest = recommendedLlm?.manifest
            recommendedLlm?.installed() == true && File(directory, manifest?.filename ?: RecordingModelPackage.filename).let {
                it.isFile && it.length() == (manifest?.bytes ?: RecordingModelPackage.bytes)
            }
        }
        else -> throw IllegalArgumentException("未知录音模型：$key")
    }

    private fun start(key: RecordingModelKey) {
        when (key.modelId) {
            RecordingModelKeys.ASR_STREAMING_ID -> asr.start()
            RecordingModelKeys.REFINE_SENSEVOICE_ID -> refine.start()
            RecordingModelKeys.SPEAKER_DIARIZATION_ID -> speaker.start()
            RecordingModelKeys.RECOMMENDED_LLM_GGUF_ID -> checkNotNull(recommendedLlm) { "未配置推荐模型安装器" }.start()
        }
    }

    private fun checkNotCancelled(key: RecordingModelKey, version: Long, versions: Map<RecordingModelKey, Long>) {
        if ((versions[key] ?: 0L) != version) throw CancellationException("模型下载已取消")
    }

    private fun RecordingAsrModelState.toAssetState(): RecordingModelAssetState = when (this) {
        RecordingAsrModelState.Missing -> RecordingModelAssetState.Missing
        is RecordingAsrModelState.Downloading -> RecordingModelAssetState.Downloading(downloadedBytes, totalBytes)
        RecordingAsrModelState.Installing -> RecordingModelAssetState.Installing
        RecordingAsrModelState.Installed -> RecordingModelAssetState.Installed
        is RecordingAsrModelState.Failed -> RecordingModelAssetState.Failed(message)
    }
}

private fun ModelDownloader.DownloadState?.toAssetState(installed: Boolean): RecordingModelAssetState = when {
    installed -> RecordingModelAssetState.Installed
    this?.error != null -> {
        val message = error
        // 推荐模型安装器只保留异常消息，按下载器的完整性错误原文恢复失败类型。
        val code = when (message) {
            "模型文件长度不符", "模型文件摘要不符", "模型文件格式无效", "模型文件超出预期大小" ->
                RecordingMessage.ASR_INTEGRITY.code
            else -> RecordingMessage.ASR_OTHER.code
        }
        RecordingModelAssetState.Failed(code, message)
    }
    this?.isDownloading == true -> RecordingModelAssetState.Downloading(downloadedBytes, totalBytes)
    else -> RecordingModelAssetState.Missing
}
