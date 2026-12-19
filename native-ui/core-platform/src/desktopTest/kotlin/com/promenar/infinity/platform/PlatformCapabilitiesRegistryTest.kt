package com.promenar.infinity.platform

import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class PlatformCapabilitiesRegistryTest {
    @AfterEach
    fun tearDown() = PlatformCapabilitiesRegistry.resetForTesting()

    @Test
    fun `未注册时回落到桌面平台基线且不声明产品功能`() {
        assertFalse(PlatformCapabilitiesRegistry.isRegistered)
        val baseline = PlatformCapabilitiesRegistry.current()

        assertEquals(PlatformCapabilitiesBaseline.capabilities(), baseline)
        assertTrue(baseline.isDesktop)
        assertTrue(baseline.supportsNativeMacWindowChrome)
        assertFalse(baseline.supportsBuiltInBrowser)
        assertFalse(baseline.supportsLocalGgufInference)
        assertFalse(baseline.supportsBuiltInTailscale)
        assertFalse(baseline.supportsLocalStdioMcp)
        assertFalse(baseline.supportsSeatbeltShell)
    }

    @Test
    fun `宿主注册后覆盖基线且每次读取反映最新值`() {
        var gguf = false
        PlatformCapabilitiesRegistry.register {
            PlatformCapabilitiesBaseline.capabilities().copy(supportsLocalGgufInference = gguf, supportsLocalStdioMcp = true)
        }

        assertTrue(PlatformCapabilitiesRegistry.isRegistered)
        assertFalse(PlatformCapabilitiesRegistry.current().supportsLocalGgufInference)
        gguf = true
        assertTrue(PlatformCapabilitiesRegistry.current().supportsLocalGgufInference)
        assertTrue(PlatformCapabilitiesRegistry.current().supportsLocalStdioMcp)
    }

    @Test
    fun `重复注册以最后一次为准`() {
        PlatformCapabilitiesRegistry.register { PlatformCapabilities(supportsHaptics = true) }
        PlatformCapabilitiesRegistry.register { PlatformCapabilities(supportsCameraCapture = true) }

        val current = PlatformCapabilitiesRegistry.current()
        assertFalse(current.supportsHaptics)
        assertTrue(current.supportsCameraCapture)
    }

    @Test
    fun `数据模型默认值保持不变`() {
        val defaults = PlatformCapabilities()
        assertTrue(defaults.supportsBuiltInBrowser)
        assertFalse(defaults.isDesktop)
        assertFalse(defaults.supportsHaptics)
    }
}
