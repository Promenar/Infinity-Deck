package com.promenar.infinity.data.remote

import com.promenar.infinity.data.local.inference.LocalSessionModelBridge
import com.promenar.infinity.data.local.inference.SlotState
import com.promenar.infinity.data.model.ModelInfo
import com.promenar.infinity.data.model.ProviderConfig
import com.promenar.infinity.data.model.ProviderListItem

internal actual object ProviderLocalRuntime {
    actual fun matchesProvider(id: String): Boolean = id == LocalSessionModelBridge.LOCAL_RUNTIME_PROVIDER_ID

    // 同一次槽位读取提供模型 ID 和模板能力，避免跨模型加载时拼接两份快照。
    actual fun model(slot: SlotState?, enabled: Boolean): ModelInfo? =
        LocalSessionModelBridge.activeLocalModelInfo(slot = slot, localModelsEnabled = enabled)

    actual fun provider(slot: SlotState?, enabled: Boolean): ProviderListItem? =
        LocalSessionModelBridge.activeLocalProviderItem(slot = slot, localModelsEnabled = enabled)

    actual fun config(slot: SlotState?, enabled: Boolean): ProviderConfig? =
        LocalSessionModelBridge.activeLocalProviderConfig(slot = slot, localModelsEnabled = enabled)
}
