package com.promenar.infinity.desktop

import com.google.common.truth.Truth.assertThat
import com.promenar.infinity.data.local.inference.LlamaContext
import com.promenar.infinity.data.local.inference.LocalHardwareProfile
import com.promenar.infinity.data.local.inference.LocalModelOverride
import com.promenar.infinity.data.local.inference.LocalModelOverrideStore
import com.promenar.infinity.data.local.inference.LocalModelStorage
import com.promenar.infinity.data.local.inference.LocalSessionModelBridge
import com.promenar.infinity.data.local.inference.SlotState
import com.promenar.infinity.data.local.inference.SlotType
import com.promenar.infinity.data.local.inference.StoredModel
import com.promenar.infinity.data.manager.ProviderManager
import com.promenar.infinity.data.remote.DefaultProviderRequestRouter
import com.promenar.infinity.data.remote.ProviderLocalRuntime
import com.promenar.infinity.data.remote.ProviderResolution
import com.promenar.infinity.data.remote.protocol.ProtocolType
import com.promenar.infinity.distribution.AppBuildInfo
import com.promenar.infinity.platform.DesktopKeyValueStoreFactory
import com.promenar.infinity.recording.RecordingLocalModelBadge
import com.promenar.infinity.recording.contracts.RecordingLocalTarget
import com.promenar.infinity.recording.listRecordingLocalModelOptions
import com.promenar.infinity.recording.resolveRecordingLocalTarget
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import org.junit.jupiter.api.Assumptions.assumeTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir

class DesktopLocalInferenceWiringTest {
    @TempDir lateinit var directory: File

    @Test
    fun `Apple Silicon 桌面原生库支持 Metal GPU 卸载`() {
        assumeTrue(LocalHardwareProfile.isAppleSiliconMac())
        assertThat(LlamaContext.supportsGpuOffload()).isTrue()
    }

    @Test
    fun `已安装 GGUF 根据启用状态与覆写元数据解析本地请求路由`() {
        val storage = LocalModelStorage(directory.resolve("models"))
        val chat = writeGgufHeader(storage, "chat.gguf")
        val embedding = writeGgufHeader(storage, "embedding.gguf")
        val prefs = DesktopKeyValueStoreFactory(directory.resolve("prefs"))
        val overrides = LocalModelOverrideStore(prefs.open(LocalModelOverrideStore.PREFS_NAME))
        overrides.upsert(LocalModelOverride(chat.name, displayName = "本地对话", type = "chat", contextLength = 16_384))
        overrides.upsert(LocalModelOverride(embedding.name, type = "embedding"))
        val owner = Any()
        var enabled = false
        LocalSessionModelBridge.bindRuntimeWithOwner(
            owner, { null }, { enabled }, storage::listModelsSnapshot, { overrides.overrides.value },
        )
        try {
            ProviderManager.create(prefs, InMemoryEphemeralSecretStore()).use { manager ->
                val router = DefaultProviderRequestRouter(
                    manager, localRuntimeSlot = { null }, localRuntimeEnabled = { enabled },
                )
                val id = LocalSessionModelBridge.localModelId(chat.name)
                assertThat(ProviderLocalRuntime.modelById(id, null, enabled)).isNull()
                assertThat(router.resolve(id)).isInstanceOf(ProviderResolution.Failure::class.java)

                enabled = true
                if (AppBuildInfo.localInferenceAvailable) {
                    val info = checkNotNull(ProviderLocalRuntime.modelById(id, null, enabled))
                    assertThat(info.name).isEqualTo("本地对话")
                    assertThat(info.contextLength).isEqualTo(LocalHardwareProfile.current().resolveContextSize(16_384, 32_768))
                    assertThat(LocalSessionModelBridge.runtimeContextTokens(id)).isEqualTo(info.contextLength)
                    assertThat(ProviderLocalRuntime.provider(null, enabled)?.protocolType).isEqualTo(ProtocolType.Local)
                    assertThat(ProviderLocalRuntime.config(null, enabled)?.protocolType).isEqualTo(ProtocolType.Local)
                    val route = router.resolve(id) as ProviderResolution.Success
                    assertThat(route.value.config.protocolType).isEqualTo(ProtocolType.Local)
                    assertThat(route.value.remoteModelId).isEqualTo(chat.name)
                    assertThat(route.value.providerId).isEqualTo("local")
                    assertThat(router.resolve(LocalSessionModelBridge.localModelId(embedding.name)))
                        .isInstanceOf(ProviderResolution.Failure::class.java)
                    overrides.setEnabled(chat.name, false)
                    assertThat(router.resolve(id)).isInstanceOf(ProviderResolution.Failure::class.java)
                } else {
                    assertThat(router.resolve(id)).isInstanceOf(ProviderResolution.Failure::class.java)
                }
            }
        } finally {
            LocalSessionModelBridge.unbindRuntime(owner)
            prefs.flushPendingWrites()
        }
    }

    @Test
    fun `录音整理模型筛选生成槽位且优先使用已选择模型`() {
        val first = storedModel("first.gguf")
        val preferred = storedModel("preferred.gguf")
        val embedding = storedModel("vector.gguf", poolingType = 1)
        val reranker = storedModel("reranker.gguf", poolingType = 4)
        val invalid = storedModel("invalid.gguf").copy(format = "Unknown")
        val stored = listOf(first, embedding, preferred, reranker, invalid)
        val prefs = DesktopKeyValueStoreFactory(directory.resolve("recording-prefs"))
        val overrideStore = LocalModelOverrideStore(prefs.open(LocalModelOverrideStore.PREFS_NAME))
        overrideStore.upsert(LocalModelOverride(preferred.fileName, displayName = "录音首选", type = "reasoning"))
        overrideStore.setPreferredRecordingModel(preferred.fileName.uppercase())
        try {
            val main = SlotState(isLoaded = true, modelName = first.fileName, modelPath = first.filePath)
            val options = listRecordingLocalModelOptions(true, stored, overrideStore.overrides.value, main, emptyList())
            assertThat(options.map { it.fileName }).containsExactly(first.fileName, preferred.fileName).inOrder()
            assertThat(options.last().displayName).isEqualTo("录音首选")
            assertThat(options.last().badge).isEqualTo(RecordingLocalModelBadge.IMPORTED)
            assertThat(listRecordingLocalModelOptions(false, stored, emptyMap(), main, emptyList())).isEmpty()

            fun target(slot: SlotState? = main, enabled: Boolean = true) = resolveRecordingLocalTarget(
                true, enabled, stored, overrideStore.overrides.value, slot, overrideStore.preferredRecordingModel.value,
            )
            assertThat(target()).isEqualTo(RecordingLocalTarget(preferred.fileName, preferred.filePath))
            assertThat(target(enabled = false)).isNull()
            overrideStore.setPreferredRecordingModel(embedding.fileName)
            assertThat(target()).isEqualTo(RecordingLocalTarget(first.fileName, first.filePath))
            overrideStore.setPreferredRecordingModel(preferred.fileName)
            overrideStore.setEnabled(preferred.fileName, false)
            assertThat(target()).isEqualTo(RecordingLocalTarget(first.fileName, first.filePath))
            assertThat(target(slot = null)).isEqualTo(RecordingLocalTarget(first.fileName, first.filePath))
            assertThat(resolveRecordingLocalTarget(false, true, stored, emptyMap(), main, null)).isNull()
        } finally {
            prefs.flushPendingWrites()
        }
    }

    @Test
    fun `旧绑定释放后保留其他归属的运行时`() {
        val firstOwner = Any()
        val secondOwner = Any()
        val first = storedModel("old.gguf")
        val second = storedModel("new.gguf")
        try {
            LocalSessionModelBridge.bindRuntimeWithOwner(firstOwner, { null }, { true }, { listOf(first) })
            LocalSessionModelBridge.bindRuntimeWithOwner(secondOwner, { null }, { true }, { listOf(second) })
            LocalSessionModelBridge.unbindRuntime(firstOwner)
            assertThat(LocalSessionModelBridge.currentVisibleLocalModels(localInferenceAvailable = true).map { it.remoteModelId })
                .containsExactly(second.fileName)
        } finally {
            LocalSessionModelBridge.unbindRuntime(firstOwner)
            LocalSessionModelBridge.unbindRuntime(secondOwner)
        }
        assertThat(LocalSessionModelBridge.currentVisibleLocalModels(localInferenceAvailable = true)).isEmpty()
    }

    @Test
    fun `临时应用图的存储与请求路由独立于全局运行时`() {
        val owner = Any()
        val globalModel = storedModel("global.gguf")
        LocalSessionModelBridge.bindRuntimeWithOwner(owner, { null }, { true }, { listOf(globalModel) })
        try {
            val paths = DesktopAppPaths.fromBaseDir(directory.resolve("graph"))
            DesktopAppGraph.createEphemeral(paths).use { graph ->
                val chat = writeGgufHeader(graph.localModelStorage, "graph-chat.gguf")
                graph.localModelOverrideStore.upsert(LocalModelOverride(chat.name, type = "chat", contextLength = 12_288))
                graph.localModelSlotStore.saveSlotPath(SlotType.MAIN, chat.absolutePath)
                assertThat(graph.localModelStorage.listModelsSnapshot().map { it.fileName }).containsExactly(chat.name)
                assertThat(graph.localModelSlotStore.readSlotPath(SlotType.MAIN)).isEqualTo(chat.absolutePath)

                val id = LocalSessionModelBridge.localModelId(chat.name)
                assertThat(graph.isLocalModelsEnabled()).isFalse()
                assertThat(graph.providerRouter.resolve(id)).isInstanceOf(ProviderResolution.Failure::class.java)
                graph.preferences.open("infinity_settings").edit { putBoolean("local_models_enabled", true) }
                assertThat(graph.isLocalModelsEnabled()).isEqualTo(AppBuildInfo.localInferenceAvailable)
                if (AppBuildInfo.localInferenceAvailable) {
                    val route = graph.providerRouter.resolve(id) as ProviderResolution.Success
                    assertThat(route.value.config.protocolType).isEqualTo(ProtocolType.Local)
                    assertThat(graph.currentProviderModelsWithLocal().single { it.id == id }.contextLength).isEqualTo(LocalHardwareProfile.current().resolveContextSize(12_288, 32_768))
                    assertThat(graph.llmRouter.resolve(id).second.remoteId).isEqualTo(chat.name)
                    assertThat(graph.createLocalLlmProvider(id).protocol.protocolType).isEqualTo(ProtocolType.Local)
                    assertThat(graph.localInferenceEngine.onDemandModelPathResolver?.invoke(chat.name.uppercase()))
                        .isEqualTo(chat.absolutePath)
                    assertThat(graph.recordingRuntime.textProcessingGateway.currentLocalTarget())
                        .isEqualTo(RecordingLocalTarget(chat.name, chat.absolutePath))
                    assertThat(graph.localInferenceEngine.mainSlot.value.isLoaded).isFalse()
                } else {
                    assertThat(graph.providerRouter.resolve(id)).isInstanceOf(ProviderResolution.Failure::class.java)
                }
                assertThat(graph.providerRouter.resolve(LocalSessionModelBridge.localModelId(globalModel.fileName)))
                    .isInstanceOf(ProviderResolution.Failure::class.java)
                assertThat(LocalSessionModelBridge.currentVisibleLocalModels(localInferenceAvailable = true).map { it.remoteModelId })
                    .containsExactly(globalModel.fileName)
            }
            assertThat(LocalSessionModelBridge.currentVisibleLocalModels(localInferenceAvailable = true).map { it.remoteModelId })
                .containsExactly(globalModel.fileName)
        } finally {
            LocalSessionModelBridge.unbindRuntime(owner)
        }
        assertThat(LocalSessionModelBridge.currentVisibleLocalModels(localInferenceAvailable = true)).isEmpty()
    }

    private fun writeGgufHeader(storage: LocalModelStorage, fileName: String): File {
        // 路由测试只读取 GGUF 元数据头，无需实际加载模型权重。
        val architectureKey = "general.architecture".encodeToByteArray()
        val architecture = "qwen2".encodeToByteArray()
        val contextKey = "qwen2.context_length".encodeToByteArray()
        val header = ByteBuffer.allocate(24 + 8 + architectureKey.size + 4 + 8 + architecture.size +
            8 + contextKey.size + 4 + 4).order(ByteOrder.LITTLE_ENDIAN)
            .put("GGUF".encodeToByteArray()).putInt(3).putLong(0L).putLong(2L)
            .putLong(architectureKey.size.toLong()).put(architectureKey).putInt(8)
            .putLong(architecture.size.toLong()).put(architecture)
            .putLong(contextKey.size.toLong()).put(contextKey).putInt(4).putInt(32_768).array()
        return storage.ensureDirectory().resolve(fileName).apply { writeBytes(header) }
    }

    private fun storedModel(fileName: String, poolingType: Int? = 0): StoredModel = StoredModel(
        id = fileName,
        fileName = fileName,
        filePath = directory.resolve(fileName).absolutePath,
        sizeBytes = 1024,
        format = "GGUF",
        addedAt = 1L,
        poolingType = poolingType,
    )
}
