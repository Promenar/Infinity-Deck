package com.promenar.infinity.platform

import java.io.File

// 本文件只保留零 Compose 的平台子系统契约。
// 依赖 Compose 的 PlatformWebHost、PlatformTerminalSurface、PlatformImageCodec、PlatformServices
// 与 LocalPlatformServices 仍保留在 :shared 的同名包内（待 :core-design 迁出）。

/** 工作目录与环境由调用方授权，执行器负责超时及协程取消后的进程回收。 */
data class PlatformShellRequest(
    val arguments: List<String>,
    val workingDirectory: File,
    val environment: Map<String, String> = emptyMap(),
    val timeoutMillis: Long = 60_000,
) {
    init { require(arguments.isNotEmpty() && timeoutMillis > 0) { "命令参数及超时时间无效" } }
}
data class PlatformShellResult(val exitCode: Int, val stdout: String, val stderr: String)
interface PlatformShellExecutor {
    suspend fun execute(request: PlatformShellRequest): PlatformShellResult
}

/** 文件归调用方管理，实现负责音频设备生命周期与权限。 */
interface PlatformAudioEngine {
    suspend fun startRecording(destination: File, sampleRate: Int = 16_000, channels: Int = 1)
    suspend fun stopRecording(): File?
    suspend fun play(file: File)
    suspend fun stopPlayback()
}

interface PlatformPdfExtractor {
    suspend fun extractText(file: File): String

    /** 文档索引按页增量提取，页回调返回 false 时停止。返回源文件总页数。 */
    interface Streaming : PlatformPdfExtractor {
        fun writePages(file: File, output: java.io.Writer, pageCompleted: () -> Boolean): Int
    }
}
