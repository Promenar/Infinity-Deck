package com.promenar.infinity.platform

import android.os.Build

/** Android 平台基线：只声明系统事实；产品功能由宿主通过 [PlatformCapabilitiesRegistry] 注册。 */
actual object PlatformCapabilitiesBaseline {
    actual fun capabilities(): PlatformCapabilities = PlatformCapabilities(
        supportsHaptics = true,
        supportsSystemDynamicColor = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S,
        supportsCameraCapture = true,
        supportsSystemBackGesture = true,
        supportsBuiltInBrowser = false,
        isDesktop = false,
    )
}
