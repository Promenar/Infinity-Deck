package com.promenar.infinity.platform

/** 桌面平台基线：只声明系统事实；产品功能由宿主通过 [PlatformCapabilitiesRegistry] 注册。 */
actual object PlatformCapabilitiesBaseline {
    actual fun capabilities(): PlatformCapabilities = PlatformCapabilities(
        supportsCameraCapture = true,
        supportsNativeMacWindowChrome = true,
        supportsBuiltInBrowser = false,
        supportsWkWebViewBrowser = false,
        isDesktop = true,
    )
}
