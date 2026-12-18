package com.promenar.infinity.recording.contracts

import kotlinx.serialization.Serializable

@Serializable
internal enum class RecordingAudioFormat { WAV_PCM16, M4A_AAC_LC }

@Serializable
internal enum class RecordingAudioAvailability { PCM_ONLY, PCM_AND_ARCHIVE, ARCHIVE_ONLY }

@Serializable
internal enum class RecordingArchivePolicy { DISABLED, KEEP_PCM, REPLACE_PCM_AFTER_VERIFICATION }

@Serializable
internal data class RecordingArchiveInfo(
    val format: RecordingAudioFormat,
    val audioRevision: Long,
    val pcmFrameCount: Long,
    val encodedBytes: Long,
    val sha256: String,
    val createdAtEpochMs: Long,
    val targetBitrate: Int,
    val verificationVersion: Int,
)

@Serializable
internal data class RecordingAudioMetadata(
    val audioRevision: Long = 0L,
    val representationRevision: Long = 0L,
    val availability: RecordingAudioAvailability = RecordingAudioAvailability.PCM_ONLY,
    val archive: RecordingArchiveInfo? = null,
    val restoredFromLossyArchive: Boolean = false,
)

internal data class RecordingAudioFormatSpec(
    val sampleRate: Int = 16_000,
    val channelCount: Int = 1,
    val bitsPerSample: Int = 16,
) {
    val bytesPerFrame: Int get() = channelCount * (bitsPerSample / 8)
}

internal data class RecordingAudioRef(
    val sessionId: String,
    val audioRevision: Long = 0L,
    val trackId: String = DEFAULT_TRACK_ID,
) {
    companion object {
        const val DEFAULT_TRACK_ID = "microphone"
    }
}

internal data class AudioFrameRange(val startFrame: Long, val frameCount: Long) {
    init {
        require(startFrame >= 0L)
        require(frameCount >= 0L)
        require(startFrame <= Long.MAX_VALUE - frameCount)
    }

    val endFrame: Long get() = startFrame + frameCount
}

internal data class RecordingAudioDescriptor(
    val ref: RecordingAudioRef,
    val format: RecordingAudioFormatSpec,
    val totalFrames: Long,
)

/** 使用全局音轨帧坐标，区间结束时读取返回 0，负数或越界参数抛出 IllegalArgumentException。关闭为幂等操作。 */
internal interface RecordingAudioSourceReader : AutoCloseable {
    val descriptor: RecordingAudioDescriptor
    val positionFrames: Long
    suspend fun seekTo(frame: Long)
    suspend fun read(destination: ShortArray, offsetFrames: Int = 0, maxFrames: Int = destination.size - offsetFrames): Int
    override fun close()
}

internal interface RecordingAudioSourceProvider {
    suspend fun open(ref: RecordingAudioRef, range: AudioFrameRange? = null): RecordingAudioSourceReader
}

internal interface RecordingPcmWriteTransaction : AutoCloseable {
    val sessionId: String
    val initialFrameCount: Long
    suspend fun append(samples: ShortArray, offsetFrames: Int = 0, frameCount: Int = samples.size - offsetFrames)
    suspend fun checkpoint()
    suspend fun commit()
    suspend fun rollback()
}

internal class RecordingAudioLeaseManager {
    private val counts = mutableMapOf<String, Int>()

    /** 会话级计数覆盖所有音频修订版本，直到该会话的最后一个读取者关闭。 */
    fun acquireReadLease(sessionId: String, @Suppress("UNUSED_PARAMETER") audioRevision: Long): AutoCloseable {
        synchronized(counts) {
            counts[sessionId] = (counts[sessionId] ?: 0) + 1
        }
        var closed = false
        return AutoCloseable {
            synchronized(counts) {
                if (!closed) {
                    val remaining = counts.getValue(sessionId) - 1
                    if (remaining == 0) counts.remove(sessionId) else counts[sessionId] = remaining
                    closed = true
                }
            }
        }
    }

    fun hasActiveReadLeases(sessionId: String): Boolean = activeReadLeaseCount(sessionId) > 0

    fun activeReadLeaseCount(sessionId: String): Int = synchronized(counts) {
        counts[sessionId] ?: 0
    }
}
