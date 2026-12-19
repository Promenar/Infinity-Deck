package com.promenar.infinity.data.local.inference

import android.content.SharedPreferences
import com.google.common.truth.Truth.assertThat
import com.promenar.infinity.data.generation.PreparedPromptBudgetGate
import com.promenar.infinity.data.model.Session
import com.promenar.infinity.data.remote.protocol.PromptRequest
import io.mockk.every
import io.mockk.mockk
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Test

class LocalContextCapacityTest {
    private fun hardware(gib: Int, desktop: Boolean) = LocalHardwareSnapshot(
        supportsGpuOffload = false, totalRamBytes = gib * 1_073_741_824L, isDesktop = desktop, defaultContextSize = 4096,
    )

    @Test fun `双端硬件上限及模型训练容量共同夹紧覆写`() {
        for ((ram, cap) in listOf(7 to 8192, 8 to 16384, 11 to 16384, 12 to 32768)) {
            assertThat(hardware(ram, false).resolveContextSize(65536, 131072)).isEqualTo(cap)
        }
        for ((ram, cap) in listOf(15 to 8192, 16 to 16384, 31 to 16384, 32 to 32768, 47 to 32768, 48 to 65536)) {
            assertThat(hardware(ram, true).resolveContextSize(131072, 131072)).isEqualTo(cap)
        }
        assertThat(hardware(48, true).resolveContextSize(65536, 8192)).isEqualTo(8192)
        assertThat(hardware(12, false).resolveContextSize(null, 131072)).isEqualTo(4096)
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test fun `按名称加载读取覆写且仅有效目标改变才重载真实容量优先`() = runTest {
        val dir = java.nio.file.Files.createTempDirectory("context-capacity").toFile()
        val file = dir.resolve("chat.gguf")
        val archKey = "general.architecture".encodeToByteArray()
        val arch = "qwen2".encodeToByteArray()
        val contextKey = "qwen2.context_length".encodeToByteArray()
        file.writeBytes(ByteBuffer.allocate(24 + 8 + archKey.size + 4 + 8 + arch.size + 8 + contextKey.size + 4 + 4)
            .order(ByteOrder.LITTLE_ENDIAN).put("GGUF".encodeToByteArray()).putInt(3).putLong(0).putLong(2)
            .putLong(archKey.size.toLong()).put(archKey).putInt(8).putLong(arch.size.toLong()).put(arch)
            .putLong(contextKey.size.toLong()).put(contextKey).putInt(4).putInt(24576).array())
        val calls = mutableListOf<Int>()
        val backend = object : InferenceBackend {
            override val backendType = BackendType.LLAMA_CPU
            override var isLoaded = false
            override var contextSize = 0
            override suspend fun loadModel(path: String, config: LoadConfig): Result<Unit> {
                calls += config.contextSize
                isLoaded = true
                // 模拟 llama_n_ctx 对请求值的对齐。
                contextSize = config.contextSize + 256
                return Result.success(Unit)
            }
            override fun generate(prompt: String, config: GenerateConfig) = emptyFlow<String>()
            override suspend fun embed(text: String) = Result.success(floatArrayOf())
            override fun release() { isLoaded = false; contextSize = 0 }
        }
        val profile = hardware(8, false)
        val engine = LocalInferenceEngine(backend, backend, backend, StandardTestDispatcher(testScheduler), defaultMainContextSize = 4096)
        engine.mainHardwareProfile = profile
        var override = LocalModelOverride(file.name, contextLength = 32768)
        engine.onDemandModelPathResolver = { file.path }
        engine.onDemandContextOverrideResolver = { override.contextLength }
        val stored = StoredModel(id = "chat", fileName = file.name, filePath = file.path, sizeBytes = file.length(),
            format = "GGUF", addedAt = 0L, contextLength = 24576)
        val id = "local::${file.name}"
        val session = Session("s", "agent", modelId = id)
        val prefs = mockk<SharedPreferences> { every { getInt(any(), any()) } returns 65536 }
        try {
            assertThat(buildLocalModelInfo(stored, override, null, true, true, profile).contextLength).isEqualTo(16384)
            assertThat(engine.ensureMainContextSize(id)).isEqualTo(16640)
            override = override.copy(contextLength = 65536)
            assertThat(engine.ensureMainContextSize(id)).isEqualTo(16640)
            override = override.copy(contextLength = 8192)
            assertThat(engine.ensureMainContextSize(id)).isEqualTo(8448)
            assertThat(calls).containsExactly(16384, 8192).inOrder()
            val slot = engine.mainSlot.value
            assertThat(slot.requestedContextSize).isEqualTo(8192)
            assertThat(buildLocalModelInfo(stored, override, slot, true, true, profile).contextLength).isEqualTo(8448)
            LocalSessionModelBridge.bindRuntime({ slot }, { true }, { listOf(stored) }, { mapOf(file.name to override) })
            assertThat(LocalSessionModelBridge.runtimeContextTokens(id, true)).isEqualTo(8448)
            assertThat(PreparedPromptBudgetGate.resolveWindow(session, PromptRequest(emptyList(), file.name), prefs, id).modelContextTokens)
                .isEqualTo(8448)
        } finally {
            LocalSessionModelBridge.clearBindingForTest()
            engine.release()
            advanceUntilIdle()
            dir.deleteRecursively()
        }
    }
}
