package com.promenar.infinity.recording

import com.promenar.infinity.data.local.inference.LocalModelOverride
import com.promenar.infinity.data.local.inference.SlotState
import com.promenar.infinity.data.local.inference.SlotType
import com.promenar.infinity.data.local.inference.StoredModel
import com.promenar.infinity.data.local.inference.buildLocalModelInfo
import com.promenar.infinity.data.model.catalog.LocalModelRecommendation
import com.promenar.infinity.data.model.catalog.ModelWorkload
import com.promenar.infinity.platform.PlatformFormatters
import com.promenar.infinity.recording.contracts.RecordingLocalTarget
import com.promenar.infinity.recording.contracts.RecordingRecommendedModelCatalog
import com.promenar.infinity.recording.host.InfinityRecordingRecommendedModelCatalog

internal fun listRecordingLocalModelOptions(
    localInferenceAvailable: Boolean,
    storedModels: List<StoredModel>,
    overrides: Map<String, LocalModelOverride>,
    mainSlot: SlotState?,
    catalog: List<LocalModelRecommendation>,
): List<RecordingLocalModelOption> = listRecordingLocalModelOptions(
    localInferenceAvailable, storedModels, overrides, mainSlot,
    InfinityRecordingRecommendedModelCatalog { catalog },
)

internal fun listRecordingLocalModelOptions(
    localInferenceAvailable: Boolean,
    storedModels: List<StoredModel>,
    overrides: Map<String, LocalModelOverride>,
    mainSlot: SlotState?,
    catalog: RecordingRecommendedModelCatalog,
): List<RecordingLocalModelOption> {
    if (!localInferenceAvailable) return emptyList()
    val recommendations = catalog.entries()
    return storedModels.mapNotNull { model ->
        val ov = overrides[model.fileName]
        if (!model.supportsAssignment(SlotType.MAIN, ov)) return@mapNotNull null
        val info = buildLocalModelInfo(
            stored = model,
            override = ov,
            loadedSlot = mainSlot,
            localInferenceAvailable = true,
            localModelsEnabled = true,
        )
        if (info.providerMetadata?.workload != ModelWorkload.GENERATIVE_TEXT) return@mapNotNull null
        val rec = recommendations.firstOrNull { it.filename.equals(model.fileName, ignoreCase = true) }
        val badge = when {
            rec != null && (rec.supportsChat || rec.supportsRecordingOrganization) ->
                if (rec.balanced) RecordingLocalModelBadge.RECOMMENDED else RecordingLocalModelBadge.LIGHT
            else -> RecordingLocalModelBadge.IMPORTED
        }
        val subtitleSegments = buildList {
            add(PlatformFormatters.formatFileSize(model.sizeBytes))
            model.quantization.takeIf { it.isNotBlank() && it != "Unknown" }?.let(::add)
            add(if (info.type == "reasoning") "对话 / 推理" else "对话")
        }
        RecordingLocalModelOption(
            fileName = model.fileName,
            displayName = info.name,
            subtitleSegments = subtitleSegments,
            badge = badge,
        )
    }
}

internal fun resolveRecordingLocalTarget(
    localInferenceAvailable: Boolean,
    localModelsEnabled: Boolean,
    storedModels: List<StoredModel>,
    overrides: Map<String, LocalModelOverride>,
    mainSlot: SlotState?,
    preferredName: String?,
): RecordingLocalTarget? {
    if (!localInferenceAvailable || !localModelsEnabled) return null
    val chatCandidates = storedModels.filter { model ->
        val ov = overrides[model.fileName]
        model.supportsAssignment(SlotType.MAIN, ov) && (ov?.enabled ?: true) &&
            buildLocalModelInfo(model, ov, mainSlot, localInferenceAvailable = true, localModelsEnabled = true)
                .providerMetadata?.workload == ModelWorkload.GENERATIVE_TEXT
    }
    if (!preferredName.isNullOrBlank()) {
        chatCandidates.firstOrNull { it.fileName.equals(preferredName, ignoreCase = true) }?.let {
            return RecordingLocalTarget(it.fileName, it.filePath)
        }
    }
    if (mainSlot != null && mainSlot.isLoaded && mainSlot.modelName.isNotBlank()) {
        return RecordingLocalTarget(mainSlot.modelName, mainSlot.modelPath.orEmpty())
    }
    return chatCandidates.firstOrNull()?.let { RecordingLocalTarget(it.fileName, it.filePath) }
}

/** llama_pooling_type 区分生成、向量池化与重排分类模型。 */
private fun StoredModel.supportsAssignment(slot: SlotType, override: LocalModelOverride? = null): Boolean {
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
