package com.promenar.infinity.platform

import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import com.promenar.infinity.data.security.SecretStore
import java.io.File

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

/** URL 和 HTML 的信任策略由平台实现沿用现有浏览器边界。 */
interface PlatformWebHost {
    @Composable fun Content(url: String, modifier: Modifier = Modifier)
}

interface PlatformTerminalSurface {
    @Composable fun Content(sessionId: String, modifier: Modifier = Modifier)
    suspend fun writeInput(sessionId: String, text: String)
    fun resize(sessionId: String, columns: Int, rows: Int)
    suspend fun closeSession(sessionId: String)
}

/** 文件归调用方管理，实现负责音频设备生命周期与权限。 */
interface PlatformAudioEngine {
    suspend fun startRecording(destination: File, sampleRate: Int = 16_000, channels: Int = 1)
    suspend fun stopRecording(): File?
    suspend fun play(file: File)
    suspend fun stopPlayback()
}

interface PlatformImageCodec {
    suspend fun decode(bytes: ByteArray): ImageBitmap
    suspend fun encode(image: ImageBitmap, mimeType: String = "image/png", quality: Int = 90): ByteArray
}

interface PlatformPdfExtractor {
    suspend fun extractText(file: File): String

    /** 文档索引按页增量提取，页回调返回 false 时停止。返回源文件总页数。 */
    interface Streaming : PlatformPdfExtractor {
        fun writePages(file: File, output: java.io.Writer, pageCompleted: () -> Boolean): Int
    }
}

/** 平台宿主集中注入，业务不创建第二套密钥库、路径或原生运行时。 */
interface PlatformServices {
    val preferences: KeyValueStoreFactory
    val paths: PlatformPaths
    val assets: PlatformAssets
    val capabilities: PlatformCapabilities
    val uiActions: PlatformUiActions
    val localeController: PlatformLocaleController
    val lifecycle: PlatformLifecycleBridge
    val haptics: PlatformHaptics
    val secretStore: SecretStore
    val shellExecutor: PlatformShellExecutor
    val webHost: PlatformWebHost
    val terminalSurface: PlatformTerminalSurface
    val audioEngine: PlatformAudioEngine
    val imageCodec: PlatformImageCodec
    val pdfExtractor: PlatformPdfExtractor
}
val LocalPlatformServices = staticCompositionLocalOf<PlatformServices> {
    error("尚未提供平台服务集合")
}
