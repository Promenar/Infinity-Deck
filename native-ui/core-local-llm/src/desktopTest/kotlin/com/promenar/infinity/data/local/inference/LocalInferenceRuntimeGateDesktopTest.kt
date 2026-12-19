package com.promenar.infinity.data.local.inference

import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows

class LocalInferenceRuntimeGateDesktopTest {
    @AfterEach
    fun tearDown() {
        LocalInferenceRuntimeGate.resetDefault()
        LocalInferenceRuntimeGate.resetHostBuildAvailability()
    }

    @Test
    fun `桌面端共享门控默认对齐 Apple Silicon 能力且支持宿主构建与运行时注入关闭`() {
        val expectedPlatformDefault = LocalHardwareProfile.isAppleSiliconMac()
        assertThat(LocalInferenceRuntimeGate.fromBuildConfig().isAvailable).isEqualTo(expectedPlatformDefault)

        LocalInferenceRuntimeGate.registerHostBuildAvailability { false }
        assertThat(LocalInferenceRuntimeGate.fromBuildConfig().isAvailable).isFalse()
        LocalInferenceRuntimeGate.resetHostBuildAvailability()
        assertThat(LocalInferenceRuntimeGate.fromBuildConfig().isAvailable).isEqualTo(expectedPlatformDefault)

        LocalInferenceRuntimeGate.configureDefault(false)
        val disabledGate = LocalInferenceRuntimeGate.fromBuildConfig()
        assertThat(disabledGate.isAvailable).isFalse()
        assertThat(disabledGate.createIfAvailable { "desktop-llama" }).isNull()
        assertThrows<IllegalStateException> {
            disabledGate.requireAvailable()
        }

        LocalInferenceRuntimeGate.resetDefault()
        assertThat(disabledGate.isAvailable).isEqualTo(expectedPlatformDefault)
    }
}
