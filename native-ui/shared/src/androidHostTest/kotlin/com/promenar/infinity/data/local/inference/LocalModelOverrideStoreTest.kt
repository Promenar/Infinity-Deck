package com.promenar.infinity.data.local.inference

import com.promenar.infinity.data.model.catalog.ModelCapability
import com.promenar.infinity.data.model.catalog.ModelWorkload
import com.promenar.infinity.data.model.catalog.SupportState
import com.promenar.infinity.data.model.params.LocalReasoningTemplateKind
import com.promenar.infinity.data.model.params.ModelReasoningConfig
import com.promenar.infinity.data.model.params.ModelReasoningControlMode
import com.promenar.infinity.data.model.params.ModelReasoningWireMode
import com.promenar.infinity.data.skills.InMemoryPreferences
import com.promenar.infinity.platform.asKeyValueStore
import kotlinx.serialization.json.Json
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test

class LocalModelOverrideStoreTest {
    private val prefs = InMemoryPreferences().asKeyValueStore(LocalModelOverrideStore.PREFS_NAME)
    private val reasoningConfig = ModelReasoningConfig(
        mode = ModelReasoningControlMode.TOGGLE,
        wireMode = ModelReasoningWireMode.LOCAL_TEMPLATE,
        defaultEnabled = false,
    )
    private val stored = StoredModel(
        id = "model_alias",
        fileName = "alias.gguf",
        filePath = "/models/alias.gguf",
        sizeBytes = 1024L * 1024 * 1024,
        format = "GGUF",
        addedAt = 0L,
        architecture = "qwen3",
        quantization = "Q4_K_M",
        contextLength = 32_768,
        modelName = "Qwen3",
    )

    @Test
    fun `按文件名保存完整覆写并跨实例恢复`() {
        assertEquals("local_model_overrides", LocalModelOverrideStore.PREFS_NAME)
        val store = LocalModelOverrideStore(prefs)
        val entry = LocalModelOverride(
            fileName = stored.fileName,
            displayName = "自定义名称",
            type = "reasoning",
            contextLength = 16_384,
            maxOutputTokens = 2048,
            capabilities = listOf("chat", "reasoning"),
            reasoningConfig = reasoningConfig,
            enabled = false,
            catalogId = "qwen/qwen3",
        )
        assertTrue(store.overrides.value.isEmpty())
        store.upsert(entry)
        val other = LocalModelOverride("other.gguf")
        store.upsert(other)
        assertEquals(entry, Json.decodeFromString<LocalModelOverride>(prefs.getString(entry.fileName)!!))
        assertEquals(mapOf(entry.fileName to entry, other.fileName to other), store.overrides.value)
        val reloaded = LocalModelOverrideStore(prefs)
        assertEquals(store.overrides.value, reloaded.overrides.value)
        assertEquals(entry, reloaded.get(entry.fileName))
    }

    @Test
    fun `初始化种子保留已有用户设置且启停与删除独立持久化`() {
        val store = LocalModelOverrideStore(prefs)
        val seed = LocalModelOverride(stored.fileName, displayName = "目录名称", catalogId = "qwen/qwen3")
        store.seedIfAbsent(stored.fileName, seed)
        assertEquals(seed, store.get(stored.fileName))
        val edited = seed.copy(displayName = "用户名称")
        store.upsert(edited)
        store.setEnabled(stored.fileName, false)
        store.seedIfAbsent(stored.fileName, seed)
        assertEquals(edited.copy(enabled = false), store.get(stored.fileName))
        store.setEnabled("other.gguf", false)
        assertEquals(LocalModelOverride("other.gguf", enabled = false), store.get("other.gguf"))
        store.setEnabled(stored.fileName, true)
        assertEquals(edited, LocalModelOverrideStore(prefs).get(stored.fileName))
        store.remove(stored.fileName)
        assertNull(store.get(stored.fileName))
        assertFalse(prefs.contains(stored.fileName))
        assertEquals(
            mapOf("other.gguf" to LocalModelOverride("other.gguf", enabled = false)),
            LocalModelOverrideStore(prefs).overrides.value,
        )
    }

    @Test
    fun `录音首选模型独立持久化且删除对应文件时清除`() {
        val store = LocalModelOverrideStore(prefs)
        val key = LocalModelOverrideStore.KEY_PREFERRED_RECORDING_MODEL
        assertEquals("__preferred_recording_model__", key)
        assertNull(store.preferredRecordingModel.value)
        store.upsert(LocalModelOverride(stored.fileName))
        store.setPreferredRecordingModel(stored.fileName)
        assertEquals(stored.fileName, store.preferredRecordingModel.value)
        assertEquals(stored.fileName, prefs.getString(key))

        val reloaded = LocalModelOverrideStore(prefs)
        assertEquals(stored.fileName, reloaded.preferredRecordingModel.value)
        assertEquals(setOf(stored.fileName), reloaded.overrides.value.keys)
        reloaded.remove("other.gguf")
        assertEquals(stored.fileName, reloaded.preferredRecordingModel.value)
        reloaded.remove(stored.fileName)
        assertNull(reloaded.preferredRecordingModel.value)
        assertFalse(prefs.contains(key))
        assertNull(LocalModelOverrideStore(prefs).preferredRecordingModel.value)

        reloaded.setPreferredRecordingModel("another.gguf")
        reloaded.setPreferredRecordingModel(null)
        assertNull(reloaded.preferredRecordingModel.value)
        assertFalse(prefs.contains(key))
    }

    @Test
    fun `录音首选偏好键不参与模型覆写解析`() {
        val key = LocalModelOverrideStore.KEY_PREFERRED_RECORDING_MODEL
        prefs.edit().putString(key, Json.encodeToString(LocalModelOverride(key))).apply()
        assertTrue(LocalModelOverrideStore(prefs).overrides.value.isEmpty())
    }

    @Test
    fun `损坏或不匹配的 JSON 不影响其他文件且兼容未知字段`() {
        prefs.edit()
            .putString("broken.gguf", "{broken")
            .putString("mismatch.gguf", """{"fileName":"other.gguf"}""")
            .putInt("wrong-type.gguf", 1)
            .putString("valid.gguf", """{"fileName":"valid.gguf","futureField":true}""")
            .apply()
        val store = LocalModelOverrideStore(prefs)
        assertEquals(mapOf("valid.gguf" to LocalModelOverride("valid.gguf")), store.overrides.value)
    }

    @Test
    fun `未加载的 GGUF 使用文件元数据与稳定 ID`() {
        val model = buildLocalModelInfo(stored, null, null, true, true)
        assertEquals("local::alias.gguf", model.id)
        assertEquals("local", model.providerId)
        assertEquals(stored.fileName, model.remoteModelId)
        assertEquals(stored.modelName, model.name)
        assertTrue(model.enabled)
        assertEquals(LocalHardwareProfile.current().resolveContextSize(null, stored.contextLength), model.contextLength)
        assertEquals((model.contextLength / 4).coerceIn(1024, 4096).coerceAtMost(model.contextLength), model.maxOutputTokens)
        assertTrue(stored.quantization in model.description)
        assertEquals("reasoning", model.type)
        assertEquals(listOf("chat", "reasoning", "toolcalling"), model.capabilities)
        assertEquals(LocalReasoningTemplateKind.THINK_TAG, model.localReasoning?.templateKind)
        assertEquals(ModelWorkload.GENERATIVE_TEXT, model.providerMetadata?.workload)

        val unknown = stored.copy(architecture = "", modelName = "", contextLength = 0)
        val fallback = buildLocalModelInfo(unknown, null, null, true, true)
        assertEquals("alias", fallback.name)
        assertEquals("chat", fallback.type)
        assertEquals(LocalHardwareProfile.current().resolveContextSize(null, 0), fallback.contextLength)
    }

    @Test
    fun `池化类型区分向量和重排模型`() {
        for (pooling in listOf(1, 2, 3, 4)) {
            val type = if (pooling == 4) "rerank" else "embedding"
            val workload = if (pooling == 4) ModelWorkload.RERANK else ModelWorkload.EMBEDDING
            val model = buildLocalModelInfo(stored.copy(poolingType = pooling), null, null, true, true)
            assertEquals(type, model.type)
            assertEquals(listOf(type), model.capabilities)
            assertEquals(workload, model.providerMetadata?.workload)
            assertEquals(SupportState.UNSUPPORTED, model.chatEndpointCompatible)
            assertEquals(0, model.maxOutputTokens)
        }
    }

    @Test
    fun `缺失池化元数据时通过文件名或模型名识别重排用途`() {
        val namedModels = listOf(
            stored.copy(fileName = "BGE-RERANKER.gguf"),
            stored.copy(modelName = "BGE-Rerank"),
        )
        for (named in namedModels) {
            val model = buildLocalModelInfo(named, null, null, true, true)
            assertEquals("rerank", model.type)
            assertEquals(ModelWorkload.RERANK, model.providerMetadata?.workload)
            assertEquals(SupportState.UNSUPPORTED, model.chatEndpointCompatible)
            assertEquals("embedding", buildLocalModelInfo(named.copy(poolingType = 1), null, null, true, true).type)
            assertEquals("reasoning", buildLocalModelInfo(named.copy(poolingType = 0), null, null, true, true).type)
            val override = LocalModelOverride(named.fileName, type = "chat")
            assertEquals("chat", buildLocalModelInfo(named, override, null, true, true).type)
        }
    }

    @Test
    fun `已加载槽位使用实际上下文与模板并隔离其他文件`() {
        val detected = LocalChatTemplateReasoningDetector.detect(
            "{% if enable_thinking %}<think>{% endif %}", "qwen3",
        )
        val slot = SlotState(
            modelPath = stored.filePath,
            isLoaded = true,
            modelName = stored.fileName,
            contextSize = 4096,
            localReasoning = detected,
        )
        val model = buildLocalModelInfo(stored, null, slot, true, true)
        assertEquals(4096, model.contextLength)
        assertEquals(1024, model.maxOutputTokens)
        assertEquals(detected, model.localReasoning)
        assertFalse(model.localReasoning!!.thinksByDefault)
        assertEquals(
            LocalHardwareProfile.current().resolveContextSize(null, stored.contextLength),
            buildLocalModelInfo(stored, null, slot.copy(modelPath = "/models/other.gguf"), true, true).contextLength,
        )
        assertEquals(LocalHardwareProfile.current().resolveContextSize(null, stored.contextLength), buildLocalModelInfo(stored, null, slot.copy(isLoaded = false), true, true).contextLength)
    }

    @Test
    fun `已加载容量优先且其余用户覆写生效`() {
        val entry = LocalModelOverride(
            fileName = stored.fileName,
            displayName = "自定义模型",
            type = "chat",
            contextLength = 8192,
            maxOutputTokens = 512,
            capabilities = emptyList(),
            reasoningConfig = reasoningConfig,
            catalogId = "qwen/qwen3",
        )
        val slot = SlotState(modelPath = stored.filePath, isLoaded = true, contextSize = 4096)
        val model = buildLocalModelInfo(stored, entry, slot, true, true)
        assertEquals(entry.displayName, model.name)
        assertEquals(entry.type, model.type)
        assertEquals(4096, model.contextLength)
        assertEquals(512, model.maxOutputTokens)
        assertEquals(entry.capabilities, model.capabilities)
        assertEquals(reasoningConfig, model.reasoningConfig)
        assertEquals(entry.catalogId, model.canonicalModelId)
        assertEquals(SupportState.UNSUPPORTED, model.providerMetadata?.capabilities?.get(ModelCapability.REASONING))
        val embedding = buildLocalModelInfo(stored, entry.copy(type = "embedding"), null, true, true)
        assertEquals("embedding", embedding.type)
        assertEquals(ModelWorkload.EMBEDDING, embedding.providerMetadata?.workload)
        assertEquals("reasoning", buildLocalModelInfo(stored, entry.copy(type = "invalid"), null, true, true).type)
    }

    @Test
    fun `启用状态同时受平台能力总开关和逐模型开关控制`() {
        val entry = LocalModelOverride(stored.fileName)
        assertFalse(buildLocalModelInfo(stored, entry, null, false, true).enabled)
        assertFalse(buildLocalModelInfo(stored, entry, null, true, false).enabled)
        assertFalse(buildLocalModelInfo(stored, entry.copy(enabled = false), null, true, true).enabled)
        assertTrue(buildLocalModelInfo(stored, entry, null, true, true).enabled)
    }

    @Test
    fun `视觉能力随真实投影器与解绑状态变化并持久化`() {
        val directory = java.nio.file.Files.createTempDirectory("vision-override").toFile()
        try {
            val encoder = writeVisionTestGguf(directory.resolve("encoder.gguf"), "clip")
            val store = LocalModelOverrideStore(prefs)
            store.upsert(LocalModelOverride(stored.fileName, capabilities = listOf("chat", "vision", "vision")))
            fun info(model: StoredModel, slot: SlotState? = null) =
                buildLocalModelInfo(model, store.get(stored.fileName), slot, true, true)
            fun assertVision(model: com.promenar.infinity.data.model.ModelInfo, supported: Boolean) {
                assertEquals(if (supported) 1 else 0, model.capabilities.count { it == "vision" })
                assertEquals(
                    if (supported) SupportState.SUPPORTED else SupportState.UNSUPPORTED,
                    model.providerMetadata?.capabilities?.get(ModelCapability.VISION_INPUT),
                )
            }
            assertVision(info(stored), false)
            store.setMmprojFileName(stored.fileName, encoder.name)
            assertEquals(encoder.name, LocalModelOverrideStore(prefs).get(stored.fileName)?.mmprojFileName)
            assertEquals(listOf("chat", "vision", "vision"), store.get(stored.fileName)?.capabilities)
            val paired = stored.copy(mmprojPath = encoder.absolutePath, mmprojFileName = encoder.name)
            val slot = SlotState(modelName = stored.fileName, isLoaded = true, supportsVision = true, mmprojPath = encoder.path)
            assertVision(info(paired), true)
            assertVision(info(stored, slot), true)
            assertVision(info(paired.copy(poolingType = 1)), false)
            store.setMmprojFileName(stored.fileName, LocalModelOverride.MMPROJ_DISABLED)
            assertVision(info(paired, slot), false)
            store.setMmprojFileName(stored.fileName, null)
            assertTrue(encoder.delete())
            assertVision(info(paired, slot), false)
        } finally {
            directory.deleteRecursively()
        }
    }
}
