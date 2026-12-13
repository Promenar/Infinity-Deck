package com.promenar.infinity.data.remote

import com.promenar.infinity.data.local.inference.LocalSessionModelBridge
import com.promenar.infinity.data.local.inference.SlotState
import com.promenar.infinity.data.model.ModelInfo
import com.promenar.infinity.data.model.ProviderConfig
import com.promenar.infinity.data.model.ProviderListItem

internal actual object ProviderLocalRuntime {
    actual fun matchesProvider(id: String): Boolean = id == LocalSessionModelBridge.LOCAL_RUNTIME_PROVIDER_ID

    actual fun model(slot: SlotState?, enabled: Boolean): ModelInfo? =
        LocalSessionModelBridge.activeLocalModelInfo(slot = slot, localModelsEnabled = enabled)

    actual fun provider(slot: SlotState?, enabled: Boolean): ProviderListItem? =
        LocalSessionModelBridge.activeLocalProviderItem(slot = slot, localModelsEnabled = enabled)

    actual fun config(slot: SlotState?, enabled: Boolean): ProviderConfig? =
        LocalSessionModelBridge.activeLocalProviderConfig(slot = slot, localModelsEnabled = enabled)
}
