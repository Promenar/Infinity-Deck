package com.promenar.infinity.data.local.inference

import android.os.Process
import com.google.common.truth.Truth.assertThat
import com.promenar.infinity.platform.PlatformCapabilities
import com.promenar.infinity.platform.PlatformCapabilitiesRegistry
import io.mockk.every
import io.mockk.mockkStatic
import io.mockk.unmockkStatic
import org.junit.After
import org.junit.Assert.assertThrows
import org.junit.Test

class LocalInferenceRuntimeGateTest {
    @After
    fun tearDown() {
        LocalInferenceRuntimeGate.resetDefault()
        LocalInferenceRuntimeGate.resetHostBuildAvailability()
        PlatformCapabilitiesRegistry.resetForTesting()
    }

    @Test
    fun `能力不可用时可选依赖不会被求值`() {
        var invoked = false
        val value = LocalInferenceRuntimeGate(isAvailable = false).createIfAvailable {
            invoked = true
            "local-engine"
        }

        assertThat(value).isNull()
        assertThat(invoked).isFalse()
    }

    @Test
    fun `能力可用时可选依赖只求值一次`() {
        var count = 0
        val value = LocalInferenceRuntimeGate(isAvailable = true).createIfAvailable {
            count++
            "local-engine"
        }

        assertThat(value).isEqualTo("local-engine")
        assertThat(count).isEqualTo(1)
    }

    @Test
    fun `启动链具有独立的本地推理能力门`() {
        val unavailable = LocalInferenceRuntimeGate(isAvailable = false)
        assertThat(
            unavailable.startupModelPath(
                localModelsEnabled = true,
                autoLoadEnabled = true,
                persistedModelPath = "/data/user/0/app/files/models/qwen.gguf",
            ),
        ).isNull()
        assertThrows(IllegalStateException::class.java) {
            unavailable.requireAvailable()
        }
    }

    @Test
    fun `能力可用时仍要求两个开关同时开启且路径非空`() {
        val available = LocalInferenceRuntimeGate(isAvailable = true)
        assertThat(available.startupModelPath(false, true, "/models/qwen.gguf")).isNull()
        assertThat(available.startupModelPath(true, false, "/models/qwen.gguf")).isNull()
        assertThat(available.startupModelPath(true, true, "   ")).isNull()
        assertThat(available.startupModelPath(true, true, null)).isNull()
        assertThat(available.startupModelPath(true, true, "/models/qwen.gguf")).isEqualTo("/models/qwen.gguf")
    }

    @Test
    fun `内存压力清理在能力不可用时绝不求值引擎工厂也不执行清理`() {
        var factoryEvaluated = false
        var cleanupInvoked = false
        val gate = LocalInferenceRuntimeGate(isAvailable = false)

        gate.createIfAvailable {
            factoryEvaluated = true
            object {
                fun unloadAll() {
                    cleanupInvoked = true
                }
            }
        }?.unloadAll()

        assertThat(factoryEvaluated).isFalse()
        assertThat(cleanupInvoked).isFalse()
    }

    @Test
    fun `内存压力清理在能力可用时求值引擎工厂并执行清理`() {
        var factoryEvaluated = false
        var cleanupInvoked = false
        val gate = LocalInferenceRuntimeGate(isAvailable = true)

        gate.createIfAvailable {
            factoryEvaluated = true
            object {
                fun unloadAll() {
                    cleanupInvoked = true
                }
            }
        }?.unloadAll()

        assertThat(factoryEvaluated).isTrue()
        assertThat(cleanupInvoked).isTrue()
    }

    @Test
    fun `可注入动态开关函数按实时返回值控制门禁`() {
        var runtimeEnabled = false
        val gate = LocalInferenceRuntimeGate { runtimeEnabled }
        assertThat(gate.isAvailable).isFalse()
        assertThat(gate.createIfAvailable { "engine" }).isNull()

        runtimeEnabled = true
        assertThat(gate.isAvailable).isTrue()
        assertThat(gate.createIfAvailable { "engine" }).isEqualTo("engine")
        assertThat(gate.startupModelPath(true, true, "/models/qwen.gguf")).isEqualTo("/models/qwen.gguf")
        gate.requireAvailable()
    }

    @Test
    fun `configureDefault 与 registerHostBuildAvailability 解耦宿主构建配置且 resetDefault 恢复宿主与平台默认`() {
        mockkStatic(Process::class)
        try {
            every { Process.is64Bit() } returns true
            assertThat(LocalInferenceRuntimeGate.fromBuildConfig().isAvailable).isTrue()

            // 模拟 Play 等未打包本地推理原生库的宿主构建注册门控回调
            LocalInferenceRuntimeGate.registerHostBuildAvailability { false }
            assertThat(LocalInferenceRuntimePlatform.defaultAvailable()).isFalse()
            assertThat(LocalInferenceRuntimeGate.fromBuildConfig().isAvailable).isFalse()

            // resetDefault 仅清理运行时临时覆写，不清除宿主启动阶段注册的构建门控
            LocalInferenceRuntimeGate.configureDefault(true)
            assertThat(LocalInferenceRuntimeGate.fromBuildConfig().isAvailable).isTrue()
            LocalInferenceRuntimeGate.resetDefault()
            assertThat(LocalInferenceRuntimeGate.fromBuildConfig().isAvailable).isFalse()

            // 未显式注册 registerHostBuildAvailability 时，自动消费 PlatformCapabilitiesRegistry
            LocalInferenceRuntimeGate.resetHostBuildAvailability()
            PlatformCapabilitiesRegistry.register { PlatformCapabilities(supportsLocalGgufInference = false) }
            assertThat(LocalInferenceRuntimeGate.fromBuildConfig().isAvailable).isFalse()
            PlatformCapabilitiesRegistry.register { PlatformCapabilities(supportsLocalGgufInference = true) }
            assertThat(LocalInferenceRuntimeGate.fromBuildConfig().isAvailable).isTrue()

            // 32 位 ABI 即使宿主构建开启也必须判定不可用
            every { Process.is64Bit() } returns false
            assertThat(LocalInferenceRuntimeGate.fromBuildConfig().isAvailable).isFalse()

            every { Process.is64Bit() } returns true
            assertThat(LocalInferenceRuntimeGate.fromBuildConfig(buildConfigAvailable = true, supportedAbi = false).isAvailable)
                .isFalse()
            assertThat(LocalInferenceRuntimeGate.fromBuildConfig(buildConfigAvailable = true, supportedAbi = true).isAvailable)
                .isTrue()
            assertThat(LocalInferenceRuntimeGate.enabled().isAvailable).isTrue()
            assertThat(LocalInferenceRuntimeGate.disabled().isAvailable).isFalse()
        } finally {
            unmockkStatic(Process::class)
        }
    }
}
