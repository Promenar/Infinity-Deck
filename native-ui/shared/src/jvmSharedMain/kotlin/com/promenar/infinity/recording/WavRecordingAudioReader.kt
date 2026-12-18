package com.promenar.infinity.recording

import com.promenar.infinity.recording.contracts.AudioFrameRange
import com.promenar.infinity.recording.contracts.RecordingAudioDescriptor
import com.promenar.infinity.recording.contracts.RecordingAudioFormatSpec
import com.promenar.infinity.recording.contracts.RecordingAudioRef
import com.promenar.infinity.recording.contracts.RecordingAudioSourceReader
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.RandomAccessFile

/** 读取录音模块生成的 44 字节头、单声道 PCM16 WAV。 */
internal class WavRecordingAudioReader private constructor(
    private val file: RandomAccessFile,
    override val descriptor: RecordingAudioDescriptor,
    private val range: AudioFrameRange,
    private val lease: AutoCloseable,
) : RecordingAudioSourceReader {
    private val lock = Any()
    private val buffer = ByteArray(16 * 1024)
    private var closed = false

    @Volatile
    override var positionFrames: Long = range.startFrame
        private set

    override suspend fun seekTo(frame: Long): Unit = withContext(Dispatchers.IO) {
        synchronized(lock) {
            require(frame in range.startFrame..range.endFrame)
            check(!closed)
            file.seek(RecordingStore.WAV_HEADER_BYTES + frame * 2L)
            positionFrames = frame
        }
    }

    override suspend fun read(destination: ShortArray, offsetFrames: Int, maxFrames: Int): Int =
        withContext(Dispatchers.IO) {
            synchronized(lock) {
                require(offsetFrames in 0..destination.size)
                require(maxFrames in 0..(destination.size - offsetFrames))
                check(!closed)
                val frames = minOf(maxFrames.toLong(), range.endFrame - positionFrames).toInt()
                if (frames == 0) return@synchronized 0

                // 当前块读取失败时，后续读取从最后成功解码的帧位置开始。
                file.seek(RecordingStore.WAV_HEADER_BYTES + positionFrames * 2L)
                var readFrames = 0
                while (readFrames < frames) {
                    val count = minOf(frames - readFrames, buffer.size / 2)
                    file.readFully(buffer, 0, count * 2)
                    repeat(count) { index ->
                        val low = buffer[index * 2].toInt() and 0xff
                        val high = buffer[index * 2 + 1].toInt() shl 8
                        destination[offsetFrames + readFrames + index] = (high or low).toShort()
                    }
                    readFrames += count
                    positionFrames += count.toLong()
                }
                readFrames
            }
        }

    override fun close() {
        synchronized(lock) {
            if (closed) return
            closed = true
            try {
                file.close()
            } finally {
                lease.close()
            }
        }
    }

    companion object {
        /** 打开失败时一并释放文件句柄和调用方转交的租约。 */
        fun open(
            path: File,
            ref: RecordingAudioRef,
            range: AudioFrameRange?,
            lease: AutoCloseable,
        ): WavRecordingAudioReader {
            var opened: RandomAccessFile? = null
            try {
                val file = RandomAccessFile(path, "r").also { opened = it }
                val length = file.length()
                require(length >= RecordingStore.WAV_HEADER_BYTES)
                val totalFrames = (length - RecordingStore.WAV_HEADER_BYTES) / 2L
                val readRange = range ?: AudioFrameRange(0L, totalFrames)
                require(readRange.endFrame <= totalFrames)
                val descriptor = RecordingAudioDescriptor(ref, RecordingAudioFormatSpec(), totalFrames)
                file.seek(RecordingStore.WAV_HEADER_BYTES + readRange.startFrame * 2L)
                return WavRecordingAudioReader(file, descriptor, readRange, lease)
            } catch (failure: Throwable) {
                runCatching { opened?.close() }.onFailure(failure::addSuppressed)
                runCatching { lease.close() }.onFailure(failure::addSuppressed)
                throw failure
            }
        }
    }
}
