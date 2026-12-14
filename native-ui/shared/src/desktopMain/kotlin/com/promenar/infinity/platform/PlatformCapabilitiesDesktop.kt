package com.promenar.infinity.platform

actual fun defaultPlatformCapabilities() = PlatformCapabilities(
    supportsCameraCapture = true,
    supportsNativeMacWindowChrome = true,
    supportsSeatbeltShell = true,
    supportsBuiltInBrowser = false,
    supportsWkWebViewBrowser = false,
    supportsLocalStdioMcp = true,
    isDesktop = true,
)
