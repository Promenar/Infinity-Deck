package com.promenar.infinity.data.remote

import com.promenar.infinity.data.local.inference.SlotState
import com.promenar.infinity.data.model.ModelInfo
import com.promenar.infinity.data.model.ProviderConfig
import com.promenar.infinity.data.model.ProviderListItem

/** 本地推理能力由桌面制品的当前能力边界决定。 */
internal actual object ProviderLocalRuntime {
    actual fun matchesProvider(id: String): Boolean = false
    actual fun model(slot: SlotState?, enabled: Boolean): ModelInfo? = null
    actual fun modelById(id: String, slot: SlotState?, enabled: Boolean): ModelInfo? = null
    actual fun provider(slot: SlotState?, enabled: Boolean): ProviderListItem? = null
    actual fun config(slot: SlotState?, enabled: Boolean): ProviderConfig? = null
}
