package com.promenar.infinity.voice.mediaimport

import java.io.File
import java.nio.file.Files
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext

/**
 * 桌面端零 FFmpeg 外部音视频离线解码器。
 *
 * - 普通 WAV 在所有桌面平台直接走纯 JVM [WavExternalAudioDecoder] 快速路径；
 * - 非 WAV（`MP3 / M4A / AAC / FLAC / MP4 / MOV`）及压缩 WAV 在 macOS 上走 [MacAudioImportBridge]（`AVAssetReader`
 *   系统原生重采样与音轨剥离），在非 macOS 桌面平台抛出清晰的 [ExternalAudioImportError.UNSUPPORTED_FORMAT] 说明。
 */
class DesktopExternalAudioDecoder {
    suspend fun probe(file: File): ExternalAudioMetadata = withContext(Dispatchers.IO) {
        currentCoroutineContext().ensureActive()
        validateImportSourceFile(file)

        if (ExternalAudioImportFormats.isWavFile(file)) {
            try {
                return@withContext WavExternalAudioDecoder.probe(file)
            } catch (e: ExternalAudioImportException) {
                if (e.error != ExternalAudioImportError.UNSUPPORTED_FORMAT || !MacAudioImportBridge.isAvailable) {
                    throw e
                }
            }
        }

        MacAudioImportBridge.probe(file)
    }

    suspend fun decodeTo16kMonoWav(
        source: File,
        targetWav: File,
        onProgress: (ExternalAudioDecodeProgress) -> Unit = {},
    ): ExternalAudioImportResult = withContext(Dispatchers.IO) {
        val context = currentCoroutineContext()
        context.ensureActive()
        validateImportSourceFile(source)
        if (source.canonicalFile == targetWav.canonicalFile) {
            throw ExternalAudioImportException(
                ExternalAudioImportError.IO_ERROR,
                "源媒体文件与目标 WAV 路径不能相同：${source.path}",
            )
        }

        if (ExternalAudioImportFormats.isWavFile(source)) {
            try {
                return@withContext WavExternalAudioDecoder.decodeTo16kMonoWav(source, targetWav, onProgress)
            } catch (e: ExternalAudioImportException) {
                if (e.error != ExternalAudioImportError.UNSUPPORTED_FORMAT || !MacAudioImportBridge.isAvailable) {
                    throw e
                }
            }
        }

        val job = context[Job]
        val stagingPath = createImportStagingWavPath(targetWav)
        var committed = false
        try {
            val pcmFrames = try {
                MacAudioImportBridge.decodeToStagingWav(
                    source = source,
                    stagingWav = stagingPath.toFile(),
                    callback = { decodedMs, totalMs ->
                        if (job != null && !job.isActive) {
                            true
                        } else {
                            onProgress(ExternalAudioDecodeProgress.of(decodedMs, totalMs))
                            job != null && !job.isActive
                        }
                    },
                )
            } catch (e: ExternalAudioImportException) {
                if (e.error == ExternalAudioImportError.CANCELLED) {
                    context.ensureActive()
                }
                throw e
            }

            context.ensureActive()
            if (pcmFrames <= 0L) {
                throw ExternalAudioImportException(
                    ExternalAudioImportError.CORRUPT_MEDIA,
                    "音频轨道未能解码出任何有效 PCM16 帧：${source.name}",
                )
            }

            replaceStagingAtomically(stagingPath, targetWav.toPath())
            committed = true

            val durationMs = pcmFrames * 1_000L / Pcm16kResampler.TARGET_SAMPLE_RATE_HZ
            onProgress(ExternalAudioDecodeProgress(durationMs, durationMs, 1.0f))
            ExternalAudioImportResult(
                outputWavFile = targetWav,
                durationMs = durationMs,
                pcmFrames = pcmFrames,
            )
        } catch (ce: CancellationException) {
            throw ce
        } finally {
            if (!committed) {
                runCatching { Files.deleteIfExists(stagingPath) }
            }
        }
    }
}

actual class ExternalAudioDecoder actual constructor() {
    private val delegate = DesktopExternalAudioDecoder()

    actual suspend fun probe(file: File): ExternalAudioMetadata =
        delegate.probe(file)

    actual suspend fun decodeTo16kMonoWav(
        source: File,
        targetWav: File,
        onProgress: (ExternalAudioDecodeProgress) -> Unit,
    ): ExternalAudioImportResult =
        delegate.decodeTo16kMonoWav(source, targetWav, onProgress)
}
