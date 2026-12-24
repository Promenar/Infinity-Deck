package com.promenar.infinity.recording

import com.promenar.infinity.data.model.ModelInfo
import com.promenar.infinity.data.model.ProviderListItem
import com.promenar.infinity.data.model.catalog.SupportState
import com.promenar.infinity.data.remote.ProviderResolution
import com.promenar.infinity.data.remote.ProviderResolutionError
import com.promenar.infinity.data.remote.ResolvedProviderModel
import com.promenar.infinity.data.remote.UnifiedProviderConfig
import com.promenar.infinity.data.remote.protocol.ProtocolType
import com.promenar.infinity.data.remote.stableModelId
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.nio.file.Files

class RecordingCloudModelSupportTest {

    private fun cloudRoute(
        providerId: String,
        providerName: String,
        remoteModelId: String,
        protocol: ProtocolType = ProtocolType.Generic_OpenAI_Compat,
    ): ResolvedProviderModel = ResolvedProviderModel(
        modelId = stableModelId(providerId, remoteModelId),
        remoteModelId = remoteModelId,
        providerId = providerId,
        providerName = providerName,
        config = UnifiedProviderConfig(
            protocolType = protocol,
            baseUrl = "https://api.example.com/v1",
            apiKey = "test-key",
            defaultModel = remoteModelId,
            providerId = providerId,
        ),
    )

    private fun localRoute(remoteModelId: String = "qwen3-4b.gguf"): ResolvedProviderModel =
        ResolvedProviderModel(
            modelId = stableModelId("local", remoteModelId),
            remoteModelId = remoteModelId,
            providerId = "local",
            providerName = "Local",
            config = UnifiedProviderConfig(
                protocolType = ProtocolType.Local,
                baseUrl = "",
                apiKey = "",
                defaultModel = remoteModelId,
                providerId = "local",
            ),
        )

    @Test
    fun `未配置独立模型或为空白时跟随全局快速模型`() {
        val quick = cloudRoute("gemini", "Gemini", "gemini-3.5-flash")
        val resolver: (String) -> ProviderResolution = { id ->
            if (id == quick.modelId) ProviderResolution.Success(quick)
            else ProviderResolution.Failure(ProviderResolutionError.MODEL_NOT_FOUND, id)
        }

        for (preferred in listOf(null, "", "   ")) {
            val result = resolveRecordingCloudRoute(preferred, quick.modelId, resolver)
            assertEquals(quick, result.resolved)
            assertTrue(result.followingQuickModel)
            assertFalse(result.fellBackToQuickModel)
            assertNull(result.preferredCloudModelId)
        }
    }

    @Test
    fun `显式指定有效云端模型时优先使用独立模型且不标记回退`() {
        val quick = cloudRoute("gemini", "Gemini", "gemini-3.5-flash")
        val dedicated = cloudRoute("deepseek", "DeepSeek", "deepseek-v4.1")
        val routes = mapOf(quick.modelId to quick, dedicated.modelId to dedicated)
        val resolver: (String) -> ProviderResolution = { id ->
            routes[id]?.let { ProviderResolution.Success(it) }
                ?: ProviderResolution.Failure(ProviderResolutionError.MODEL_NOT_FOUND, id)
        }

        val result = resolveRecordingCloudRoute("  ${dedicated.modelId}  ", quick.modelId, resolver)
        assertEquals(dedicated, result.resolved)
        assertFalse(result.followingQuickModel)
        assertFalse(result.fellBackToQuickModel)
        assertEquals(dedicated.modelId, result.preferredCloudModelId)
    }

    @Test
    fun `显式指定已删除或停用模型时安全回退到快速模型并标记回退状态`() {
        val quick = cloudRoute("gemini", "Gemini", "gemini-3.5-flash")
        val deletedId = stableModelId("old", "removed-model")
        val disabledId = stableModelId("openai", "disabled-model")
        val resolver: (String) -> ProviderResolution = { id ->
            when (id) {
                quick.modelId -> ProviderResolution.Success(quick)
                disabledId -> ProviderResolution.Failure(ProviderResolutionError.MODEL_DISABLED, id, "openai")
                else -> ProviderResolution.Failure(ProviderResolutionError.MODEL_NOT_FOUND, id)
            }
        }

        for (staleId in listOf(deletedId, disabledId)) {
            val result = resolveRecordingCloudRoute(staleId, quick.modelId, resolver)
            assertEquals(quick, result.resolved)
            assertFalse(result.followingQuickModel)
            assertTrue(result.fellBackToQuickModel)
            assertEquals(staleId, result.preferredCloudModelId)
        }
    }

    @Test
    fun `强制屏蔽本地协议模型并在快速模型可用时回退到云端快速模型`() {
        val local = localRoute("qwen3-4b.gguf")
        val quickCloud = cloudRoute("gemini", "Gemini", "gemini-3.5-flash")
        val routes = mapOf(local.modelId to local, quickCloud.modelId to quickCloud)
        val resolver: (String) -> ProviderResolution = { id ->
            routes[id]?.let { ProviderResolution.Success(it) }
                ?: ProviderResolution.Failure(ProviderResolutionError.MODEL_NOT_FOUND, id)
        }

        // 独立模型指向本地模型 -> 屏蔽本地并回退到云端快速模型
        val dedicatedLocal = resolveRecordingCloudRoute(local.modelId, quickCloud.modelId, resolver)
        assertEquals(quickCloud, dedicatedLocal.resolved)
        assertFalse(dedicatedLocal.followingQuickModel)
        assertTrue(dedicatedLocal.fellBackToQuickModel)
        assertEquals(local.modelId, dedicatedLocal.preferredCloudModelId)

        // 跟随快速模型且快速模型本身是本地模型 -> 必须返回 null
        val quickLocal = resolveRecordingCloudRoute(null, local.modelId, resolver)
        assertNull(quickLocal.resolved)
        assertTrue(quickLocal.followingQuickModel)
        assertFalse(quickLocal.fellBackToQuickModel)
    }

    @Test
    fun `独立模型失效且快速模型也为空时返回空路由并标记回退态`() {
        val missingId = stableModelId("deleted", "ghost-model")
        val resolver: (String) -> ProviderResolution = { id ->
            ProviderResolution.Failure(ProviderResolutionError.MODEL_NOT_FOUND, id)
        }

        val fallbackEmpty = resolveRecordingCloudRoute(missingId, "", resolver)
        assertNull(fallbackEmpty.resolved)
        assertFalse(fallbackEmpty.followingQuickModel)
        assertTrue(fallbackEmpty.fellBackToQuickModel)
        assertEquals(missingId, fallbackEmpty.preferredCloudModelId)

        val bothEmpty = resolveRecordingCloudRoute(null, null, resolver)
        assertNull(bothEmpty.resolved)
        assertTrue(bothEmpty.followingQuickModel)
        assertFalse(bothEmpty.fellBackToQuickModel)
        assertNull(bothEmpty.preferredCloudModelId)
    }

    @Test
    fun `云端模型候选列表过滤本地协议与停用项及非对话模型`() {
        val providers = listOf(
            ProviderListItem(id = "deepseek", name = "DeepSeek", protocolType = ProtocolType.Generic_OpenAI_Compat, enabled = true),
            ProviderListItem(id = "disabled_p", name = "Disabled", protocolType = ProtocolType.Generic_OpenAI_Compat, enabled = false),
            ProviderListItem(id = "local", name = "Local", protocolType = ProtocolType.Local, enabled = true),
        )
        val models = listOf(
            ModelInfo(
                name = "DeepSeek Chat",
                id = stableModelId("deepseek", "deepseek-chat"),
                description = "",
                enabled = true,
                type = "chat",
                providerName = "DeepSeek",
                providerId = "deepseek",
                remoteModelId = "deepseek-chat",
                chatEndpointCompatible = SupportState.SUPPORTED,
            ),
            ModelInfo(
                name = "DeepSeek Disabled",
                id = stableModelId("deepseek", "deepseek-off"),
                description = "",
                enabled = false,
                type = "chat",
                providerName = "DeepSeek",
                providerId = "deepseek",
                remoteModelId = "deepseek-off",
                chatEndpointCompatible = SupportState.SUPPORTED,
            ),
            ModelInfo(
                name = "DeepSeek Embedding",
                id = stableModelId("deepseek", "text-embedding-3"),
                description = "",
                enabled = true,
                type = "embedding",
                providerName = "DeepSeek",
                providerId = "deepseek",
                remoteModelId = "text-embedding-3",
                chatEndpointCompatible = SupportState.UNSUPPORTED,
            ),
            ModelInfo(
                name = "Disabled Provider Model",
                id = stableModelId("disabled_p", "gpt-x"),
                description = "",
                enabled = true,
                type = "chat",
                providerName = "Disabled",
                providerId = "disabled_p",
                remoteModelId = "gpt-x",
                chatEndpointCompatible = SupportState.SUPPORTED,
            ),
            ModelInfo(
                name = "Local GGUF",
                id = stableModelId("local", "qwen3-4b.gguf"),
                description = "",
                enabled = true,
                type = "chat",
                providerName = "Local",
                providerId = "local",
                remoteModelId = "qwen3-4b.gguf",
                chatEndpointCompatible = SupportState.SUPPORTED,
            ),
        )

        val options = listRecordingCloudModelOptions(models, providers)
        assertEquals(listOf(stableModelId("deepseek", "deepseek-chat")), options.map { it.selectionId })
    }

    @Test
    fun `快速模型展示名优先使用目录显示名并屏蔽本地模型`() {
        val quickCloud = cloudRoute("gemini", "Gemini", "gemini-3.5-flash")
        val local = localRoute("qwen3-4b.gguf")
        val providers = listOf(
            ProviderListItem(id = "gemini", name = "Gemini", protocolType = ProtocolType.Generic_OpenAI_Compat, enabled = true),
        )
        val models = listOf(
            ModelInfo(
                name = "Gemini 3.5 Flash",
                id = quickCloud.modelId,
                description = "",
                enabled = true,
                type = "chat",
                providerName = "Gemini",
                providerId = "gemini",
                remoteModelId = "gemini-3.5-flash",
                chatEndpointCompatible = SupportState.SUPPORTED,
            ),
        )
        val available = listRecordingCloudModelOptions(models, providers)
        val resolver: (String) -> ProviderResolution = { id ->
            when (id) {
                quickCloud.modelId -> ProviderResolution.Success(quickCloud)
                local.modelId -> ProviderResolution.Success(local)
                else -> ProviderResolution.Failure(ProviderResolutionError.MODEL_NOT_FOUND, id)
            }
        }

        assertEquals(
            available.single().displayName,
            resolveRecordingQuickCloudModelLabel(quickCloud.modelId, available, resolver),
        )
        assertNull(resolveRecordingQuickCloudModelLabel(local.modelId, available, resolver))
        assertNull(resolveRecordingQuickCloudModelLabel("", available, resolver))
        assertEquals(
            "deepseek-v4.1",
            resolveRecordingEffectiveCloudModelName(
                resolved = null,
                availableCloudModels = emptyList(),
                fallbackLabel = "DeepSeek · deepseek-v4.1",
            ),
        )
    }

    @Test
    fun `RecordingStore 持久化 cloud_model_id 并将空白规范化为 null`() {
        val dir = Files.createTempDirectory("recording-cloud-pref-").toFile()
        try {
            val store = RecordingStore(dir)
            assertNull(store.cloudModelId)

            store.cloudModelId = "  deepseek::deepseek-v4.1  "
            assertEquals("deepseek::deepseek-v4.1", store.cloudModelId)

            store.cloudModelId = "   "
            assertNull(store.cloudModelId)

            store.cloudModelId = ""
            assertNull(store.cloudModelId)

            store.cloudModelId = null
            assertNull(store.cloudModelId)
        } finally {
            dir.deleteRecursively()
        }
    }
}
