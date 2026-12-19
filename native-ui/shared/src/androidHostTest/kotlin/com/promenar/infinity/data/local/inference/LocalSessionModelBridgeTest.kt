package com.promenar.infinity.data.local.inference

import android.content.SharedPreferences
import com.google.common.truth.Truth.assertThat
import com.promenar.infinity.data.generation.PreparedPromptBudgetGate
import com.promenar.infinity.data.model.ModelInfo
import com.promenar.infinity.data.model.catalog.ModelCapability
import com.promenar.infinity.data.model.catalog.SupportState
import com.promenar.infinity.data.remote.DefaultProviderRequestRouter
import com.promenar.infinity.data.remote.ProviderResolution
import com.promenar.infinity.data.remote.ProviderResolutionError
import com.promenar.infinity.data.remote.UnifiedLlmClient
import com.promenar.infinity.data.remote.protocol.PromptRequest
import com.promenar.infinity.data.remote.protocol.ProtocolMessage
import com.promenar.infinity.data.remote.protocol.ProtocolType
import com.promenar.infinity.data.model.Session
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Test

class LocalSessionModelBridgeTest {

    @After
    fun tearDown() {
        LocalSessionModelBridge.clearBindingForTest()
    }

    private fun loadedSlot(
        modelName: String = "Qwen3-0.6B-Q4_K_M.gguf",
        contextSize: Int = 16_384,
        isLoaded: Boolean = true,
    ) = SlotState(
        modelName = modelName,
        modelSize = "639 MB",
        quantization = "Q4_K_M",
        contextSize = contextSize,
        isLoaded = isLoaded,
    )

    private fun storedModel(fileName: String, contextLength: Int = 8192) = StoredModel(
        id = "model_$fileName",
        fileName = fileName,
        filePath = "/models/$fileName",
        sizeBytes = 1024,
        format = "GGUF",
        addedAt = 0L,
        contextLength = contextLength,
    )

    @Test
    fun `主槽视觉能力随投影器文件消失而关闭`() {
        val directory = java.nio.file.Files.createTempDirectory("bridge-vision").toFile()
        try {
            val encoder = writeVisionTestGguf(directory.resolve("encoder.gguf"), "clip")
            val slot = loadedSlot().copy(supportsVision = true, mmprojPath = encoder.path)
            val active = LocalSessionModelBridge.activeLocalModelInfo(slot, true)!!
            assertThat(active.capabilities).contains("vision")
            assertThat(active.providerMetadata?.capabilities?.get(ModelCapability.VISION_INPUT))
                .isEqualTo(SupportState.SUPPORTED)
            assertThat(encoder.delete()).isTrue()
            val removed = LocalSessionModelBridge.activeLocalModelInfo(slot, true)!!
            assertThat(removed.capabilities).doesNotContain("vision")
            assertThat(removed.providerMetadata?.capabilities?.get(ModelCapability.VISION_INPUT))
                .isEqualTo(SupportState.UNSUPPORTED)
        } finally {
            directory.deleteRecursively()
        }
    }

    @Test
    fun `已注册的生成模型无需加载即可见且使用各自的元数据`() {
        val first = storedModel("first.gguf")
        val second = storedModel("second.gguf", 32_768)
        val disabled = storedModel("disabled.gguf")
        val embedding = storedModel("embedding.gguf").copy(poolingType = 1)
        val rerank = storedModel("RERANK.gguf")
        val unknown = storedModel("broken.gguf").copy(format = "Unknown")
        val stored = listOf(first, second, disabled, embedding, rerank, unknown)
        val overrides = mapOf(
            second.fileName to LocalModelOverride(second.fileName, displayName = "第二个模型", contextLength = 24_576),
            disabled.fileName to LocalModelOverride(disabled.fileName, enabled = false),
        )
        val slot = loadedSlot(first.fileName, 4096).copy(modelPath = first.filePath)
        val visible = LocalSessionModelBridge.visibleLocalModels(
            storedModels = stored,
            overrides = overrides,
            slot = slot,
            localInferenceAvailable = true,
            localModelsEnabled = true,
        )
        assertThat(visible.map { it.id }).containsExactly("local::first.gguf", "local::second.gguf").inOrder()
        assertThat(visible.map { it.contextLength }).containsExactly(4096, LocalHardwareProfile.current().resolveContextSize(24_576, second.contextLength)).inOrder()
        assertThat(visible.last().name).isEqualTo("第二个模型")
        assertThat(LocalSessionModelBridge.visibleLocalModels(stored, overrides, null, true, true)
            .map { it.contextLength }).containsExactly(LocalHardwareProfile.current().resolveContextSize(null, first.contextLength), LocalHardwareProfile.current().resolveContextSize(24_576, second.contextLength)).inOrder()
        assertThat(LocalSessionModelBridge.visibleLocalModels(stored, overrides, slot, false, true)).isEmpty()
        assertThat(LocalSessionModelBridge.visibleLocalModels(stored, overrides, slot, true, false)).isEmpty()
        val reclassified = overrides + (embedding.fileName to LocalModelOverride(embedding.fileName, type = "chat"))
        assertThat(LocalSessionModelBridge.visibleLocalModels(stored, reclassified, slot, true, true).map { it.id })
            .containsExactly("local::first.gguf", "local::second.gguf", "local::embedding.gguf").inOrder()
    }

    @Test
    fun `运行时读取模型注册与覆写的最新快照并兼容旧绑定`() {
        val first = storedModel("first.gguf", 16_384)
        val second = storedModel("second.gguf", 32_768)
        var stored = listOf(first, second)
        var overrides = emptyMap<String, LocalModelOverride>()
        var enabled = true
        val slot = loadedSlot(first.fileName, 4096).copy(modelPath = first.filePath)
        LocalSessionModelBridge.bindRuntime(
            slotReader = { slot },
            enabledReader = { enabled },
            storedModelsReader = { stored },
            overridesReader = { overrides },
        )
        val firstId = "local::first.gguf"
        val secondId = "local::second.gguf"
        assertThat(LocalSessionModelBridge.runtimeContextTokens(firstId, true)).isEqualTo(4096)
        assertThat(LocalSessionModelBridge.runtimeContextTokens(secondId, true)).isEqualTo(LocalHardwareProfile.current().resolveContextSize(null, second.contextLength))
        overrides = mapOf(second.fileName to LocalModelOverride(second.fileName, contextLength = 8192))
        assertThat(LocalSessionModelBridge.runtimeContextTokens(secondId, true)).isEqualTo(LocalHardwareProfile.current().resolveContextSize(8192, second.contextLength))
        overrides = mapOf(first.fileName to LocalModelOverride(first.fileName, enabled = false))
        assertThat(LocalSessionModelBridge.currentVisibleLocalModels(true).map { it.id }).containsExactly(secondId)
        assertThat(LocalSessionModelBridge.runtimeContextTokens(firstId, true)).isNull()
        assertThat(LocalSessionModelBridge.runtimeContextTokens(secondId, false)).isNull()
        enabled = false
        assertThat(LocalSessionModelBridge.currentVisibleLocalModels(true)).isEmpty()
        enabled = true
        stored = emptyList()
        assertThat(LocalSessionModelBridge.currentVisibleLocalModels(true)).isEmpty()
        LocalSessionModelBridge.bindRuntime(slotReader = { slot }, enabledReader = { true })
        assertThat(LocalSessionModelBridge.currentVisibleLocalModels(true).map { it.id }).containsExactly(firstId)
        assertThat(LocalSessionModelBridge.runtimeContextTokens(firstId, true)).isEqualTo(4096)
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun `按需加载复用相同主模型且切换文件时加载新模型`() = runTest {
        val first = storedModel("first.gguf")
        val second = storedModel("second.gguf")
        val failure = IllegalStateException("模型加载失败")
        val failedPath = "/models/failed.gguf"
        val calls = mutableListOf<Pair<String, LoadConfig>>()
        val backend = object : InferenceBackend {
            override val backendType = BackendType.LLAMA_CPU
            override var isLoaded = false
                private set

            override suspend fun loadModel(path: String, config: LoadConfig): Result<Unit> {
                calls += path to config
                if (path == failedPath) return Result.failure(failure)
                isLoaded = true
                return Result.success(Unit)
            }

            override fun generate(prompt: String, config: GenerateConfig): Flow<String> = emptyFlow()
            override suspend fun embed(text: String) = Result.success(floatArrayOf())
            override fun release() {
                isLoaded = false
            }
        }
        val engine = LocalInferenceEngine(backend, backend, backend, StandardTestDispatcher(testScheduler))
        try {
            engine.ensureMainModelLoaded(first.filePath).getOrThrow()
            engine.ensureMainModelLoaded(first.filePath).getOrThrow()
            val defaultConfig = engine.defaultLoadConfig(SlotType.MAIN)
            assertThat(calls).containsExactly(first.filePath to defaultConfig)
            val config = LoadConfig(contextSize = 4096)
            engine.ensureMainModelLoaded(second.filePath, config).getOrThrow()
            assertThat(calls).containsExactly(first.filePath to defaultConfig, second.filePath to config).inOrder()
            assertThat(engine.mainSlot.value.modelPath).isEqualTo(second.filePath)
            assertThat(engine.mainSlot.value.contextSize).isEqualTo(4096)
            assertThat(engine.ensureMainModelLoaded(failedPath).exceptionOrNull()).isSameInstanceAs(failure)
        } finally {
            engine.release()
            advanceUntilIdle()
        }
    }

    @Test
    fun `activeLocalModelInfo only exposes model when available enabled and loaded`() {
        val slot = loadedSlot()
        val info = LocalSessionModelBridge.activeLocalModelInfo(
            slot = slot,
            localInferenceAvailable = true,
            localModelsEnabled = true,
        )
        assertThat(info).isNotNull()
        assertThat(info!!.id).isEqualTo("local::Qwen3-0.6B-Q4_K_M.gguf")
        assertThat(info.name).isEqualTo("Qwen3-0.6B-Q4_K_M")
        assertThat(info.contextLength).isEqualTo(16_384)
        assertThat(info.maxOutputTokens).isEqualTo(4096)
        assertThat(info.capabilities).containsAtLeast("chat", "reasoning", "toolcalling")
        assertThat(info.providerMetadata?.capabilities?.get(ModelCapability.REASONING))
            .isEqualTo(SupportState.SUPPORTED)
        assertThat(info.providerMetadata?.capabilities?.get(ModelCapability.TOOL_CALLING))
            .isEqualTo(SupportState.SUPPORTED)

        assertThat(
            LocalSessionModelBridge.activeLocalModelInfo(
                slot = slot.copy(isLoaded = false),
                localInferenceAvailable = true,
                localModelsEnabled = true,
            ),
        ).isNull()
        assertThat(
            LocalSessionModelBridge.activeLocalModelInfo(
                slot = slot,
                localInferenceAvailable = true,
                localModelsEnabled = false,
            ),
        ).isNull()
        assertThat(
            LocalSessionModelBridge.activeLocalModelInfo(
                slot = slot,
                localInferenceAvailable = false,
                localModelsEnabled = true,
            ),
        ).isNull()
    }

    @Test
    fun `mergeVisibleModels hides unloaded local models and keeps remote models`() {
        val remoteModel = ModelInfo(
            name = "GPT-5",
            id = "openai::gpt-5",
            description = "",
            enabled = true,
            providerId = "openai",
            remoteModelId = "gpt-5",
        )
        val staleLocalModel = ModelInfo(
            name = "OldLocal",
            id = "legacy-local::old.gguf",
            description = "",
            enabled = true,
            providerId = "legacy-local",
            remoteModelId = "old.gguf",
        )
        val runtimeLocalModel = ModelInfo(
            name = "StaleRuntime",
            id = "local::stale.gguf",
            description = "",
            enabled = true,
            providerId = "local",
            remoteModelId = "stale.gguf",
        )
        val activeLocal = LocalSessionModelBridge.activeLocalModelInfo(
            slot = loadedSlot(modelName = "Qwen3.gguf", contextSize = 8192),
            localInferenceAvailable = true,
            localModelsEnabled = true,
        )

        val hiddenWhenUnloaded = LocalSessionModelBridge.mergeVisibleModels(
            persistedModels = listOf(remoteModel, staleLocalModel, runtimeLocalModel),
            loadedLocalModel = null,
            localProviderIds = setOf("legacy-local"),
            localInferenceAvailable = true,
        )
        assertThat(hiddenWhenUnloaded).containsExactly(remoteModel)

        val shownWhenLoaded = LocalSessionModelBridge.mergeVisibleModels(
            persistedModels = listOf(remoteModel, staleLocalModel, runtimeLocalModel),
            loadedLocalModel = activeLocal,
            localProviderIds = setOf("legacy-local"),
            localInferenceAvailable = true,
        )
        assertThat(shownWhenLoaded).containsExactly(remoteModel, activeLocal).inOrder()

        val hiddenOnPlay = LocalSessionModelBridge.mergeVisibleModels(
            persistedModels = listOf(remoteModel, staleLocalModel, runtimeLocalModel),
            loadedLocalModel = activeLocal,
            localProviderIds = setOf("legacy-local"),
            localInferenceAvailable = false,
        )
        assertThat(hiddenOnPlay).containsExactly(remoteModel)
    }

    @Test
    fun `多模型合并保留远程条目并刷新本地注册条目`() {
        val visible = LocalSessionModelBridge.visibleLocalModels(
            storedModels = listOf(storedModel("first.gguf"), storedModel("second.gguf")),
            localInferenceAvailable = true,
        )
        val first = visible.first()
        val remote = first.copy(id = "remote::first.gguf", providerId = "remote")
        val stale = first.copy(name = "旧名称", enabled = false)
        val legacy = first.copy(id = "legacy::first.gguf", providerId = "legacy")
        val removed = first.copy(id = "local::removed.gguf", remoteModelId = "removed.gguf")
        val persisted = listOf(stale, remote, legacy, removed)
        val merged = LocalSessionModelBridge.mergeVisibleModels(persisted, visible, setOf("legacy"), true)
        assertThat(merged).containsExactlyElementsIn(listOf(remote) + visible).inOrder()
        assertThat(LocalSessionModelBridge.mergeVisibleModels(persisted, visible, setOf("legacy"), false))
            .containsExactly(remote)
    }

    @Test
    fun `router resolves runtime loaded local model when bound and hides unloaded`() {
        val slotHolder = arrayOf(loadedSlot(modelName = "Qwen3-0.6B.gguf", contextSize = 16_384, isLoaded = true))
        var enabled = true
        LocalSessionModelBridge.bindRuntime(
            slotReader = { slotHolder[0] },
            enabledReader = { enabled },
        )

        val router = DefaultProviderRequestRouter(
            modelResolver = { id ->
                LocalSessionModelBridge.currentActiveModelInfo(localInferenceAvailable = true)?.takeIf { it.id == id }
            },
            providerResolver = { pid ->
                LocalSessionModelBridge.currentActiveProviderItem(localInferenceAvailable = true)?.takeIf { it.id == pid }
            },
            configResolver = { pid ->
                if (pid == LocalSessionModelBridge.LOCAL_RUNTIME_PROVIDER_ID) {
                    LocalSessionModelBridge.activeLocalProviderConfig(
                        slot = slotHolder[0],
                        localInferenceAvailable = true,
                        localModelsEnabled = enabled,
                    )
                } else {
                    null
                }
            },
            localInferenceAvailable = { true },
            clientFactory = { cfg -> UnifiedLlmClient(providerConfigResolver = { cfg }) },
        )

        val success = router.resolve("local::Qwen3-0.6B.gguf") as ProviderResolution.Success
        assertThat(success.value.config.protocolType).isEqualTo(ProtocolType.Local)
        assertThat(success.value.remoteModelId).isEqualTo("Qwen3-0.6B.gguf")

        slotHolder[0] = slotHolder[0].copy(isLoaded = false)
        val unloadedFailure = router.resolve("local::Qwen3-0.6B.gguf") as ProviderResolution.Failure
        assertThat(unloadedFailure.reason).isEqualTo(ProviderResolutionError.MODEL_NOT_FOUND)

        slotHolder[0] = slotHolder[0].copy(isLoaded = true)
        enabled = false
        val disabledFailure = router.resolve("local::Qwen3-0.6B.gguf") as ProviderResolution.Failure
        assertThat(disabledFailure.reason).isEqualTo(ProviderResolutionError.MODEL_NOT_FOUND)
    }

    @Test
    fun `budget gate resolves adaptive context size and reserve for runtime local model`() {
        LocalSessionModelBridge.bindRuntime(
            slotReader = { loadedSlot(modelName = "Qwen3-1.7B.gguf", contextSize = 16_384, isLoaded = true) },
            enabledReader = { true },
        )
        val prefs = mockk<SharedPreferences> {
            every { getInt(any(), any()) } returns 0
        }
        val modelId = "local::Qwen3-1.7B.gguf"
        val session = Session(
            id = "s1",
            agentId = "agent-1",
            title = "本地推理测试",
            modelId = modelId,
        )
        val request = PromptRequest(
            messages = listOf(ProtocolMessage("user", "总结当前文档")),
            model = "Qwen3-1.7B.gguf",
        )
        val window = PreparedPromptBudgetGate.resolveWindow(
            session = session,
            prompt = request,
            settings = prefs,
            stableModelId = modelId,
        )
        assertThat(window.modelContextTokens).isEqualTo(16_384)
        assertThat(window.outputReserveTokens).isIn(1_024..4_096)
    }
}
