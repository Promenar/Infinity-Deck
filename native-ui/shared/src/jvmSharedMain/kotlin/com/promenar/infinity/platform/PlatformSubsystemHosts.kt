package com.promenar.infinity.platform

import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import com.promenar.infinity.data.security.SecretStore

// PlatformShellRequest / PlatformShellResult / PlatformShellExecutor / PlatformAudioEngine / PlatformPdfExtractor
// 已迁入 :core-platform 的 PlatformSubsystemContracts.kt（同包名）；本文件只保留依赖 Compose 的宿主契约。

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

interface PlatformImageCodec {
    suspend fun decode(bytes: ByteArray): ImageBitmap
    suspend fun encode(image: ImageBitmap, mimeType: String = "image/png", quality: Int = 90): ByteArray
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
