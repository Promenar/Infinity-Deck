package com.promenar.infinity.voice.mediaimport

import java.io.File
import java.io.IOException
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption.ATOMIC_MOVE
import java.security.MessageDigest
import java.util.HexFormat

/** 供 `MacAudioImport.m` JNI 回调解码进度并轮询取消请求。 */
internal fun interface MacNativeDecodeCallback {
    /** 返回 `true` 表示立即取消 `AVAssetReader` 解码。 */
    fun onProgress(decodedMs: Long, totalMs: Long): Boolean
}

/**
 * macOS `AVFoundation` / `AVAssetReader` 原生解码桥（`libmacimport.dylib`）。
 */
internal object MacAudioImportBridge {
    private const val LIBRARY_BASE_NAME = "macimport"
    private const val LIBRARY_FILENAME = "lib$LIBRARY_BASE_NAME.dylib"
    private const val CLASSPATH_RESOURCE = "/native/macos-arm64/$LIBRARY_FILENAME"
    private const val ERROR_PREFIX = "ERR:"

    val osName: String
        get() = System.getProperty("os.name", "")

    val osArch: String
        get() = System.getProperty("os.arch", "")

    val isMacOs: Boolean
        get() = osName.startsWith("Mac")

    val isArm64Mac: Boolean
        get() = isMacOs && osArch in setOf("aarch64", "arm64")

    private val extractionDir: Path by lazy {
        Files.createTempDirectory("infinity-macimport-").also { it.toFile().deleteOnExit() }
    }

    @Volatile
    private var dylibLoaded: Boolean = false

    val isAvailable: Boolean by lazy {
        isArm64Mac && runCatching { ensureLoaded() }.isSuccess
    }

    @Synchronized
    fun ensureLoaded() {
        if (dylibLoaded) return
        check(isArm64Mac) {
            "macOS 原生音视频导入桥需要 Apple Silicon macOS 与 arm64 JVM（当前 os=$osName, arch=$osArch）"
        }
        val libraryPath = resolveOverrideLibrary() ?: extractFromResources()
        System.load(libraryPath.toString())
        dylibLoaded = true
    }

    fun probe(file: File): ExternalAudioMetadata {
        requireAvailableForFile(file)
        val raw = try {
            nativeProbe(file.absolutePath)
        } catch (ioe: IOException) {
            throw mapNativeIOException(ioe, file)
        }
        if (raw.size < 4 || raw[1] <= 0L || raw[2] <= 0L) {
            throw ExternalAudioImportException(
                ExternalAudioImportError.CORRUPT_MEDIA,
                "原生媒体探测返回无效元数据：${file.name}",
            )
        }
        return ExternalAudioMetadata(
            fileName = file.name,
            durationMs = raw[0].coerceAtLeast(0L),
            fileSizeBytes = file.length(),
            sampleRateHz = raw[1].toInt(),
            channelCount = raw[2].toInt(),
            hasVideoTrack = raw[3] != 0L,
        )
    }

    fun decodeToStagingWav(
        source: File,
        stagingWav: File,
        callback: MacNativeDecodeCallback,
    ): Long {
        requireAvailableForFile(source)
        return try {
            nativeDecodeTo16kMonoWav(
                sourcePath = source.absolutePath,
                stagingWavPath = stagingWav.absolutePath,
                callback = callback,
            )
        } catch (ioe: IOException) {
            throw mapNativeIOException(ioe, source)
        }
    }

    private fun requireAvailableForFile(file: File) {
        if (!isMacOs) {
            val ext = ExternalAudioImportFormats.extractExtension(file.name).ifEmpty { "非 WAV" }
            throw ExternalAudioImportException(
                ExternalAudioImportError.UNSUPPORTED_FORMAT,
                "当前桌面系统（$osName）不支持原生解码 .$ext 媒体；非 WAV 外部音视频离线解码仅在 macOS 上可用",
            )
        }
        if (!isArm64Mac) {
            throw ExternalAudioImportException(
                ExternalAudioImportError.UNSUPPORTED_FORMAT,
                "当前 macOS JVM 架构（$osArch）未配备 Apple Silicon 原生音视频解码库",
            )
        }
        try {
            ensureLoaded()
        } catch (t: Throwable) {
            throw ExternalAudioImportException(
                ExternalAudioImportError.UNSUPPORTED_FORMAT,
                "无法加载 macOS 原生音视频解码库（$LIBRARY_FILENAME）：${t.message ?: "未知原因"}",
                t,
            )
        }
    }

    private fun resolveOverrideLibrary(): Path? {
        val candidateProps = listOf("infinity.macos.importNativeDir", "infinity.macos.nativeDir")
        for (prop in candidateProps) {
            val rawDir = System.getProperty(prop)?.takeIf { it.isNotBlank() } ?: continue
            val candidate = Path.of(rawDir).resolve(LIBRARY_FILENAME).toAbsolutePath().normalize()
            if (Files.isRegularFile(candidate)) {
                return candidate
            }
        }
        return null
    }

    private fun extractFromResources(): Path {
        val bytes = MacAudioImportBridge::class.java.getResourceAsStream(CLASSPATH_RESOURCE)
            ?.use { it.readBytes() }
            ?: throw UnsatisfiedLinkError("应用资源缺少 $CLASSPATH_RESOURCE")
        val sha256 = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes))
        val destination = extractionDir.resolve("$sha256-$LIBRARY_FILENAME")
        if (!Files.exists(destination)) {
            val staging = Files.createTempFile(extractionDir, "macimport-", ".tmp")
            try {
                Files.write(staging, bytes)
                Files.move(staging, destination, ATOMIC_MOVE)
            } finally {
                Files.deleteIfExists(staging)
            }
            destination.toFile().deleteOnExit()
        }
        return destination
    }

    internal fun mapNativeIOException(ioe: IOException, sourceFile: File): ExternalAudioImportException {
        val raw = ioe.message.orEmpty()
        if (raw.startsWith(ERROR_PREFIX)) {
            val rest = raw.removePrefix(ERROR_PREFIX)
            val colonIndex = rest.indexOf(':')
            if (colonIndex > 0) {
                val codeToken = rest.substring(0, colonIndex)
                val cleanMessage = rest.substring(colonIndex + 1).ifBlank { "处理媒体文件失败：${sourceFile.name}" }
                val mappedError = when (codeToken) {
                    "UNSUPPORTED_FORMAT" -> ExternalAudioImportError.UNSUPPORTED_FORMAT
                    "NO_AUDIO_TRACK" -> ExternalAudioImportError.NO_AUDIO_TRACK
                    "CORRUPT_MEDIA" -> ExternalAudioImportError.CORRUPT_MEDIA
                    "CANCELLED" -> ExternalAudioImportError.CANCELLED
                    "IO_ERROR" -> ExternalAudioImportError.IO_ERROR
                    else -> ExternalAudioImportError.CORRUPT_MEDIA
                }
                return ExternalAudioImportException(mappedError, cleanMessage, ioe)
            }
        }
        return ExternalAudioImportException(
            ExternalAudioImportError.IO_ERROR,
            raw.ifBlank { "读取或解码媒体文件失败：${sourceFile.name}" },
            ioe,
        )
    }

    @JvmStatic
    private external fun nativeProbe(sourcePath: String): LongArray

    @JvmStatic
    private external fun nativeDecodeTo16kMonoWav(
        sourcePath: String,
        stagingWavPath: String,
        callback: MacNativeDecodeCallback?,
    ): Long
}
