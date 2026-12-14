package com.promenar.infinity.platform

import androidx.compose.runtime.staticCompositionLocalOf

/** 能力表示当前制品范围，运行时权限仍由各平台服务核验。 */
data class PlatformCapabilities(
    val supportsLocalLinuxRuntime: Boolean = false,
    val supportsBuiltInTailscale: Boolean = false,
    val supportsBuiltInProxy: Boolean = false,
    val supportsVideoEditingFfmpeg: Boolean = false,
    val supportsLocalGgufInference: Boolean = false,
    val supportsDesktopPet: Boolean = false,
    val supportsComputerUse: Boolean = false,
    val supportsAppleContainer: Boolean = false,
    val supportsHaptics: Boolean = false,
    val supportsSystemDynamicColor: Boolean = false,
    val supportsCameraCapture: Boolean = false,
    val supportsAndroidForegroundService: Boolean = false,
    val supportsNativeMacWindowChrome: Boolean = false,
    val supportsSeatbeltShell: Boolean = false,
    val supportsBuiltInBrowser: Boolean = true,
    val supportsWkWebViewBrowser: Boolean = false,
    val supportsLocalStdioMcp: Boolean = false,
    val supportsSystemBackGesture: Boolean = false,
    val isDesktop: Boolean = false,
)

expect fun defaultPlatformCapabilities(): PlatformCapabilities
val LocalPlatformCapabilities = staticCompositionLocalOf { defaultPlatformCapabilities() }
