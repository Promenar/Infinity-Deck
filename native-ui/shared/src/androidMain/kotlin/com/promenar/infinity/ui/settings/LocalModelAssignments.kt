package com.promenar.infinity.ui.settings

import com.promenar.infinity.data.local.inference.LocalModelOverride
import com.promenar.infinity.data.local.inference.SlotType
import com.promenar.infinity.data.local.inference.StoredModel

/** llama_pooling_type 区分生成、向量池化与重排分类模型。 */
internal fun StoredModel.supportsAssignment(slot: SlotType, override: LocalModelOverride? = null): Boolean {
    if (format != "GGUF") return false
    val assignment = when (override?.type) {
        "chat", "reasoning" -> SlotType.MAIN
        "embedding" -> SlotType.EMBEDDING
        "rerank" -> SlotType.RERANK
        else -> when (poolingType) {
            null -> if (override?.type == null &&
                (fileName.contains("rerank", ignoreCase = true) || modelName.contains("rerank", ignoreCase = true))
            ) SlotType.RERANK else SlotType.MAIN
            0, -1 -> SlotType.MAIN
            1, 2, 3 -> SlotType.EMBEDDING
            4 -> SlotType.RERANK
            else -> null
        }
    }
    return assignment == slot
}
