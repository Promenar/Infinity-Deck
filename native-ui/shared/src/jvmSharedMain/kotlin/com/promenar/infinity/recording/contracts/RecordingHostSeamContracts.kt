package com.promenar.infinity.recording.contracts

import java.io.File
import java.io.IOException
import kotlinx.coroutines.flow.Flow

// 文本处理接缝

internal enum class RecordingTextTask { TRANSCRIPT_REFINEMENT, MEETING_SUMMARY, CONTENT_ORGANIZATION, HOTWORD_EXTRACTION }

internal enum class RecordingTextReasoningEffort { NONE, LOW }

internal data class RecordingCloudTarget(val key: String, val label: String, val modelId: String = "")

internal data class RecordingLocalTarget(val modelName: String, val modelPath: String)

internal data class RecordingTextRequest(
    val task: RecordingTextTask,
    val sessionId: String,
    val transcriptRevision: Long,
    val systemInstruction: String,
    val input: String,
    val maxTokens: Int? = null,
    val reasoningEffort: RecordingTextReasoningEffort = RecordingTextReasoningEffort.NONE,
    val cloudTarget: RecordingCloudTarget? = null,
    val localModelName: String? = null,
    val assistantPrefix: String = "",
)

internal data class RecordingTextResult(
    val text: String,
    val modelId: String?,
    val transcriptRevision: Long = 0L,
)

internal class StaleRecordingTextResultException(
    val expectedRevision: Long,
    val actualRevision: Long,
) : IllegalStateException("录音文本结果版本已过期（预期：$expectedRevision，实际：$actualRevision）")

internal interface RecordingTextProcessingGateway {
    fun currentCloudTarget(): RecordingCloudTarget?
    fun currentLocalTarget(): RecordingLocalTarget?
    suspend fun process(request: RecordingTextRequest, onFirstOutput: () -> Unit = {}): RecordingTextResult
    fun stepTimeoutMs(live: Boolean): Long = if (live) 30_000L else 180_000L
}

// 第二阶段音频精修接缝

internal data class RecordingAudioSegmentInput(val audio: RecordingAudioRef, val range: AudioFrameRange)

internal data class RecordingRefinementResult(val audioRevision: Long, val text: String, val modelId: String? = null)

internal interface RecordingAudioRefinementGateway {
    suspend fun refine(input: RecordingAudioSegmentInput): RecordingRefinementResult
}

// 模型资产接缝

internal class RecordingModelIntegrityException(
    message: String,
    cause: Throwable? = null,
) : IOException(message, cause)

internal data class RecordingModelKey(val modelId: String, val version: String)

internal object RecordingModelKeys {
    const val ASR_STREAMING_ID = "asr-streaming"
    const val REFINE_SENSEVOICE_ID = "refine-sensevoice"
    const val SPEAKER_DIARIZATION_ID = "speaker-diarization"
    const val RECOMMENDED_LLM_GGUF_ID = "recommended-llm-gguf"

    fun asrStreaming(version: String): RecordingModelKey = RecordingModelKey(ASR_STREAMING_ID, version)
    fun refineSenseVoice(version: String): RecordingModelKey = RecordingModelKey(REFINE_SENSEVOICE_ID, version)
    fun speakerDiarization(version: String): RecordingModelKey = RecordingModelKey(SPEAKER_DIARIZATION_ID, version)
    fun recommendedLlmGguf(version: String): RecordingModelKey = RecordingModelKey(RECOMMENDED_LLM_GGUF_ID, version)
}

internal sealed interface RecordingModelAssetState {
    data object Missing : RecordingModelAssetState
    data class Downloading(val downloadedBytes: Long, val totalBytes: Long) : RecordingModelAssetState
    data object Installing : RecordingModelAssetState
    data object Installed : RecordingModelAssetState
    data class Failed(val messageCode: Int, val reason: String? = null) : RecordingModelAssetState
}

internal interface RecordingModelAssetLease : AutoCloseable {
    val key: RecordingModelKey
    fun localPath(assetName: String): String
    override fun close()
}

internal interface RecordingBinaryDownloadGateway {
    suspend fun downloadFile(
        url: String,
        fileName: String,
        directory: File,
        expectedSha256: String,
        expectedBytes: Long,
        onProgress: (Long, Long) -> Unit,
    ): File

    fun cancel()
}

internal interface RecordingModelAssetGateway {
    fun observe(key: RecordingModelKey): Flow<RecordingModelAssetState>
    suspend fun ensureAvailable(key: RecordingModelKey)
    suspend fun acquire(key: RecordingModelKey): RecordingModelAssetLease
    fun cancel(key: RecordingModelKey)
    fun isLeased(key: RecordingModelKey): Boolean
}

// 工作区资料库接缝

internal data class RecordingLibraryEntry(
    val sessionId: String,
    val title: String,
    val durationMs: Long,
    val audioRevision: Long,
    val updatedAtEpochMs: Long,
    val documentPath: String? = null,
    val contentHash: String? = null,
)

internal interface RecordingLibraryGateway {
    suspend fun upsert(
        entry: RecordingLibraryEntry,
        content: String,
        onBeforeWrite: suspend (baseHash: String?, targetHash: String) -> Unit = { _, _ -> },
    ): RecordingLibraryEntry

    suspend fun remove(sessionId: String)
    suspend fun find(sessionId: String): RecordingLibraryEntry?
}

// 流式导出接缝

internal interface RecordingExportSink : AutoCloseable {
    suspend fun write(bytes: ByteArray, offset: Int = 0, length: Int = bytes.size)
    override fun close()
}

internal interface RecordingAudioArchiveLocator {
    fun verifiedArchiveFile(sessionId: String, audioRevision: Long): File?
}

internal interface RecordingM4aStreamEncoder {
    suspend fun encode(reader: RecordingAudioSourceReader, sink: RecordingExportSink)
}
