package com.promenar.infinity.voice.mediaimport

import java.io.File
import java.io.IOException
import java.util.Locale
import kotlinx.coroutines.CancellationException

/**
 * 外部音视频导入支持格式与 MIME 白名单约定。
 *
 * 覆盖无 FFmpeg、零 GPL 依赖下的双端系统原生可离线解码格式：
 * `MP3 / M4A / WAV / AAC / FLAC / MP4 / MOV`。
 */
object ExternalAudioImportFormats {
    const val TARGET_SAMPLE_RATE_HZ: Int = 16_000
    const val TARGET_CHANNEL_COUNT: Int = 1
    const val TARGET_BITS_PER_SAMPLE: Int = 16
    const val TARGET_BYTES_PER_FRAME: Int = 2
    const val WAV_HEADER_BYTES: Int = 44

    private val extensionToCanonicalMime: Map<String, String> = linkedMapOf(
        "mp3" to "audio/mpeg",
        "m4a" to "audio/mp4",
        "wav" to "audio/wav",
        "aac" to "audio/aac",
        "flac" to "audio/flac",
        "mp4" to "video/mp4",
        "mov" to "video/quicktime",
    )

    private val mimeToExtensions: Map<String, Set<String>> = linkedMapOf(
        // MP3
        "audio/mpeg" to linkedSetOf("mp3"),
        "audio/mp3" to linkedSetOf("mp3"),
        "audio/x-mp3" to linkedSetOf("mp3"),
        "audio/mpg" to linkedSetOf("mp3"),
        "audio/x-mpeg" to linkedSetOf("mp3"),
        // M4A / MP4 Audio
        "audio/mp4" to linkedSetOf("m4a", "aac"),
        "audio/x-m4a" to linkedSetOf("m4a"),
        "audio/m4a" to linkedSetOf("m4a"),
        // WAV
        "audio/wav" to linkedSetOf("wav"),
        "audio/x-wav" to linkedSetOf("wav"),
        "audio/wave" to linkedSetOf("wav"),
        "audio/vnd.wave" to linkedSetOf("wav"),
        // AAC
        "audio/aac" to linkedSetOf("aac"),
        "audio/aacp" to linkedSetOf("aac"),
        "audio/x-aac" to linkedSetOf("aac"),
        "audio/mp4a-latm" to linkedSetOf("aac", "m4a"),
        // FLAC
        "audio/flac" to linkedSetOf("flac"),
        "audio/x-flac" to linkedSetOf("flac"),
        // MP4 Video
        "video/mp4" to linkedSetOf("mp4"),
        "application/mp4" to linkedSetOf("mp4"),
        // QuickTime MOV
        "video/quicktime" to linkedSetOf("mov"),
        "video/x-quicktime" to linkedSetOf("mov"),
    )

    val supportedExtensions: Set<String> = extensionToCanonicalMime.keys

    val videoContainerExtensions: Set<String> = setOf("mp4", "mov")

    val audioOnlyExtensions: Set<String> = supportedExtensions - videoContainerExtensions

    val supportedMimeTypes: Set<String> = mimeToExtensions.keys

    /** 从文件名或路径提取小写扩展名（不含前导点）；无扩展名时返回空串。 */
    fun extractExtension(fileNameOrPath: String): String {
        val leaf = fileNameOrPath.substringAfterLast('/').substringAfterLast('\\').trim()
        val dotIndex = leaf.lastIndexOf('.')
        if (dotIndex <= 0 || dotIndex == leaf.lastIndex) return ""
        return leaf.substring(dotIndex + 1).lowercase(Locale.ROOT)
    }

    /** 规范化纯扩展名字符串（去除可选前导点并转小写）。 */
    fun normalizeExtension(extension: String): String =
        extension.trim().removePrefix(".").lowercase(Locale.ROOT)

    /** 规范化 MIME 类型（剥离 `; codecs=...` 等附加参数并转小写）。 */
    fun normalizeMimeType(mimeType: String?): String {
        if (mimeType.isNullOrBlank()) return ""
        return mimeType.substringBefore(';').trim().lowercase(Locale.ROOT)
    }

    fun isSupportedExtension(extension: String): Boolean =
        normalizeExtension(extension) in supportedExtensions

    fun isSupportedFileName(fileName: String): Boolean =
        extractExtension(fileName) in supportedExtensions

    fun isSupportedFile(file: File): Boolean =
        isSupportedFileName(file.name)

    fun isSupportedMimeType(mimeType: String?): Boolean =
        normalizeMimeType(mimeType) in supportedMimeTypes

    /** 同时依据文件名和可选 MIME 判断是否属于受支持白名单。 */
    fun isSupported(fileName: String? = null, mimeType: String? = null): Boolean {
        val byName = !fileName.isNullOrBlank() && isSupportedFileName(fileName)
        val byMime = isSupportedMimeType(mimeType)
        return byName || byMime
    }

    fun canonicalMimeTypeForExtension(extension: String): String? =
        extensionToCanonicalMime[normalizeExtension(extension)]

    fun canonicalMimeTypeForFileName(fileName: String): String? =
        extensionToCanonicalMime[extractExtension(fileName)]

    fun extensionsForMimeType(mimeType: String?): Set<String> =
        mimeToExtensions[normalizeMimeType(mimeType)].orEmpty()

    fun primaryExtensionForMimeType(mimeType: String?): String? =
        extensionsForMimeType(mimeType).firstOrNull()

    fun isWavFileName(fileName: String): Boolean =
        extractExtension(fileName) == "wav"

    fun isWavFile(file: File): Boolean =
        isWavFileName(file.name)

    fun isVideoContainer(fileName: String? = null, mimeType: String? = null): Boolean {
        val ext = fileName?.let(::extractExtension).orEmpty()
        if (ext in videoContainerExtensions) return true
        val normalizedMime = normalizeMimeType(mimeType)
        return normalizedMime.startsWith("video/") || normalizedMime == "application/mp4"
    }
}

/** 外部音视频源文件的探测元数据。 */
data class ExternalAudioMetadata(
    val fileName: String,
    val durationMs: Long,
    val fileSizeBytes: Long,
    val sampleRateHz: Int,
    val channelCount: Int,
    val hasVideoTrack: Boolean,
) {
    init {
        require(durationMs >= 0L) { "durationMs 不能为负数：$durationMs" }
        require(fileSizeBytes >= 0L) { "fileSizeBytes 不能为负数：$fileSizeBytes" }
        require(sampleRateHz > 0) { "sampleRateHz 必须大于 0：$sampleRateHz" }
        require(channelCount > 0) { "channelCount 必须大于 0：$channelCount" }
    }
}

/** 外部音视频流式解码进度快照。 */
data class ExternalAudioDecodeProgress(
    val decodedMs: Long,
    val totalMs: Long,
    val fraction: Float,
) {
    init {
        require(decodedMs >= 0L) { "decodedMs 不能为负数：$decodedMs" }
        require(totalMs >= 0L) { "totalMs 不能为负数：$totalMs" }
        require(!fraction.isNaN() && fraction in 0.0f..1.0f) {
            "fraction 必须位于 [0.0, 1.0]：$fraction"
        }
    }

    companion object {
        fun of(decodedMs: Long, totalMs: Long): ExternalAudioDecodeProgress {
            val safeDecoded = decodedMs.coerceAtLeast(0L)
            val safeTotal = totalMs.coerceAtLeast(0L)
            val fraction = when {
                safeTotal <= 0L -> 0.0f
                safeDecoded >= safeTotal -> 1.0f
                else -> (safeDecoded.toDouble() / safeTotal.toDouble()).toFloat().coerceIn(0.0f, 1.0f)
            }
            return ExternalAudioDecodeProgress(
                decodedMs = safeDecoded,
                totalMs = safeTotal,
                fraction = fraction,
            )
        }
    }
}

/** 外部音视频解码并重采样为 16kHz Mono PCM16 WAV 后的结果。 */
data class ExternalAudioImportResult(
    val outputWavFile: File,
    val durationMs: Long,
    val pcmFrames: Long,
) {
    init {
        require(durationMs >= 0L) { "durationMs 不能为负数：$durationMs" }
        require(pcmFrames >= 0L) { "pcmFrames 不能为负数：$pcmFrames" }
    }
}

/** 外部音视频离线导入的标准错误分类。 */
enum class ExternalAudioImportError {
    UNSUPPORTED_FORMAT,
    NO_AUDIO_TRACK,
    CORRUPT_MEDIA,
    CANCELLED,
    IO_ERROR,
}

/** 携带标准 [ExternalAudioImportError] 分类的导入异常。 */
class ExternalAudioImportException(
    val error: ExternalAudioImportError,
    message: String,
    cause: Throwable? = null,
) : IOException(message, cause)

/** 将任意异常映射为标准 [ExternalAudioImportError] 分类。 */
fun Throwable.toExternalAudioImportError(): ExternalAudioImportError = when (this) {
    is ExternalAudioImportException -> error
    is CancellationException -> ExternalAudioImportError.CANCELLED
    is IOException -> ExternalAudioImportError.IO_ERROR
    else -> ExternalAudioImportError.CORRUPT_MEDIA
}

internal fun validateImportSourceFile(file: File) {
    if (!file.exists() || !file.isFile || !file.canRead()) {
        throw ExternalAudioImportException(
            ExternalAudioImportError.IO_ERROR,
            "外部媒体文件不存在或不可读取：${file.name}",
        )
    }
    if (!ExternalAudioImportFormats.isSupportedFile(file)) {
        val ext = ExternalAudioImportFormats.extractExtension(file.name).ifEmpty { "未知扩展名" }
        throw ExternalAudioImportException(
            ExternalAudioImportError.UNSUPPORTED_FORMAT,
            "不支持的媒体格式（$ext），仅支持 MP3 / M4A / WAV / AAC / FLAC / MP4 / MOV",
        )
    }
    if (file.length() <= 0L) {
        throw ExternalAudioImportException(
            ExternalAudioImportError.CORRUPT_MEDIA,
            "外部媒体文件为空：${file.name}",
        )
    }
}
