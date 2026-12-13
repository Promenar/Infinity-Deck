package com.promenar.infinity.platform

actual fun defaultPlatformCapabilities() = PlatformCapabilities(
    supportsNativeMacWindowChrome = true,
    supportsSeatbeltShell = true,
    supportsWkWebViewBrowser = true,
    isDesktop = true,
)
