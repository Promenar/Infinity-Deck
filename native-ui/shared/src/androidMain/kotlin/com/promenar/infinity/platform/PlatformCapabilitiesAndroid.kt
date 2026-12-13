package com.promenar.infinity.platform

import android.os.Build
import com.promenar.infinity.distribution.AppBuildInfo
import com.promenar.infinity.distribution.DistributionCapabilities

actual fun defaultPlatformCapabilities() = PlatformCapabilities(
    supportsLocalLinuxRuntime = DistributionCapabilities.linuxRuntimeAvailable,
    supportsBuiltInTailscale = true,
    supportsBuiltInProxy = true,
    supportsVideoEditingFfmpeg = true,
    supportsLocalGgufInference = AppBuildInfo.localInferenceAvailable,
    supportsDesktopPet = true,
    supportsHaptics = true,
    supportsSystemDynamicColor = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S,
    supportsCameraCapture = true,
    supportsAndroidForegroundService = DistributionCapabilities.backgroundKeepAliveAvailable,
    supportsSystemBackGesture = true,
    isDesktop = AppBuildInfo.isDesktop,
)
