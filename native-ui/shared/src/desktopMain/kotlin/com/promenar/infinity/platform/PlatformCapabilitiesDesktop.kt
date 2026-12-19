package com.promenar.infinity.platform

import com.promenar.infinity.distribution.AppBuildInfo

actual fun defaultPlatformCapabilities() = PlatformCapabilities(
    supportsCameraCapture = true,
    supportsNativeMacWindowChrome = true,
    supportsSeatbeltShell = true,
    supportsBuiltInBrowser = false,
    supportsWkWebViewBrowser = false,
    supportsLocalStdioMcp = true,
    supportsLocalGgufInference = AppBuildInfo.localInferenceAvailable,
    isDesktop = true,
)
