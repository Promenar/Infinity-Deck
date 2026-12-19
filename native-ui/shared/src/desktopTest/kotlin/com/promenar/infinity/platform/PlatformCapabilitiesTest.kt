package com.promenar.infinity.platform

import com.promenar.infinity.distribution.AppBuildInfo

import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test

class PlatformCapabilitiesTest {
    @Test fun `桌面首发仅启用已确定的 macOS 能力`() {
        val capabilities = defaultPlatformCapabilities()
        assertEquals(PlatformCapabilities(
            isDesktop = true,
            supportsNativeMacWindowChrome = true,
            supportsSeatbeltShell = true,
            supportsBuiltInBrowser = false,
            supportsWkWebViewBrowser = false,
            supportsLocalStdioMcp = true,
            supportsCameraCapture = true,
            supportsLocalGgufInference = AppBuildInfo.localInferenceAvailable,
        ), capabilities)
        assertTrue(capabilities.isDesktop)
        assertTrue(capabilities.supportsNativeMacWindowChrome)
        assertTrue(capabilities.supportsSeatbeltShell)
        assertTrue(capabilities.supportsLocalStdioMcp)
        assertTrue(capabilities.supportsCameraCapture)
        assertFalse(capabilities.supportsBuiltInBrowser)
        assertFalse(capabilities.supportsWkWebViewBrowser)
        assertFalse(capabilities.supportsLocalLinuxRuntime)
        assertFalse(capabilities.supportsBuiltInTailscale)
        assertFalse(capabilities.supportsBuiltInProxy)
        assertFalse(capabilities.supportsVideoEditingFfmpeg)
        assertEquals(AppBuildInfo.localInferenceAvailable, capabilities.supportsLocalGgufInference)
        assertFalse(capabilities.supportsDesktopPet)
        assertFalse(capabilities.supportsComputerUse)
        assertFalse(capabilities.supportsAppleContainer)
        assertFalse(capabilities.supportsHaptics)
        assertFalse(capabilities.supportsSystemDynamicColor)
        assertFalse(capabilities.supportsAndroidForegroundService)
        assertFalse(capabilities.supportsSystemBackGesture)
    }
}
