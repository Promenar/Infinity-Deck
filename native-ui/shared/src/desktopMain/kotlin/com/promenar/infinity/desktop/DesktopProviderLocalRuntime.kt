package com.promenar.infinity.data.remote

import com.promenar.infinity.distribution.AppBuildInfo
import com.promenar.infinity.data.local.inference.LocalSessionModelBridge
import com.promenar.infinity.data.local.inference.SlotState
import com.promenar.infinity.data.model.ModelInfo
import com.promenar.infinity.data.model.ProviderConfig
import com.promenar.infinity.data.model.ProviderListItem
import com.promenar.infinity.data.remote.protocol.ProtocolType

internal actual object ProviderLocalRuntime {
    actual fun matchesProvider(id: String): Boolean = id == LocalSessionModelBridge.LOCAL_RUNTIME_PROVIDER_ID

    // 同一次槽位读取提供模型 ID 和模板能力，避免跨模型加载时拼接两份快照。
    actual fun model(slot: SlotState?, enabled: Boolean): ModelInfo? =
        LocalSessionModelBridge.activeLocalModelInfo(slot = slot, localModelsEnabled = enabled)

    actual fun modelById(id: String, slot: SlotState?, enabled: Boolean): ModelInfo? {
        if (!AppBuildInfo.localInferenceAvailable || !enabled || !LocalSessionModelBridge.isRuntimeLocalModelId(id)) {
            return null
        }
        val active = LocalSessionModelBridge.activeLocalModelInfo(slot = slot, localModelsEnabled = true)
        val registered = LocalSessionModelBridge.currentVisibleLocalModels(localInferenceAvailable = true)
            .firstOrNull { it.id == id }
        if (registered != null) {
            return if (active != null && active.id == id && active.localReasoning != null) {
                registered.copy(localReasoning = active.localReasoning)
            } else registered
        }
        return active?.takeIf { it.id == id }
    }

    actual fun provider(slot: SlotState?, enabled: Boolean): ProviderListItem? {
        LocalSessionModelBridge.activeLocalProviderItem(slot = slot, localModelsEnabled = enabled)?.let { return it }
        if (!AppBuildInfo.localInferenceAvailable || !enabled) return null
        val first = LocalSessionModelBridge.currentVisibleLocalModels(localInferenceAvailable = true).firstOrNull()
            ?: return null
        return ProviderListItem(
            id = LocalSessionModelBridge.LOCAL_RUNTIME_PROVIDER_ID,
            name = LocalSessionModelBridge.LOCAL_RUNTIME_PROVIDER_NAME,
            baseUrl = "",
            model = first.remoteModelId,
            protocolType = ProtocolType.Local,
            hasApiKey = false,
            hasVertexCredentials = false,
            enabled = true,
        )
    }

    actual fun config(slot: SlotState?, enabled: Boolean): ProviderConfig? {
        LocalSessionModelBridge.activeLocalProviderConfig(slot = slot, localModelsEnabled = enabled)?.let { return it }
        if (!AppBuildInfo.localInferenceAvailable || !enabled) return null
        val first = LocalSessionModelBridge.currentVisibleLocalModels(localInferenceAvailable = true).firstOrNull()
            ?: return null
        return ProviderConfig(
            protocolType = ProtocolType.Local,
            baseUrl = "",
            apiKey = "",
            model = first.remoteModelId,
            name = LocalSessionModelBridge.LOCAL_RUNTIME_PROVIDER_NAME,
        )
    }
}
