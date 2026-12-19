package com.promenar.infinity.voice.mediaimport

import java.io.File

/**
 * 外部音视频文件离线探测与流式解码跨平台入口。
 *
 * - Android：`WavExternalAudioDecoder` 快速路径 + `MediaExtractor` / `MediaCodec` + `Pcm16kResampler`；
 * - macOS Desktop：`WavExternalAudioDecoder` 快速路径 + `AVURLAsset` / `AVAssetReader` 原生 16kHz Mono PCM16 输出；
 * - 零 FFmpeg、零 GPL 依赖，全程有界内存流式落盘，支持协程取消与异常暂存文件自动清理。
 */
expect class ExternalAudioDecoder() {
    /** 探测外部音视频文件的采样率、声道数、时长与是否含视频轨道。 */
    suspend fun probe(file: File): ExternalAudioMetadata

    /**
     * 将外部音视频文件的首条音轨流式解码并重采样为标准 16kHz Mono PCM16 WAV。
     *
     * 协程取消或解码失败时自动清理未完成的临时文件，绝不在 [targetWav] 留下半截损坏产物。
     */
    suspend fun decodeTo16kMonoWav(
        source: File,
        targetWav: File,
        onProgress: (ExternalAudioDecodeProgress) -> Unit = {},
    ): ExternalAudioImportResult
}
