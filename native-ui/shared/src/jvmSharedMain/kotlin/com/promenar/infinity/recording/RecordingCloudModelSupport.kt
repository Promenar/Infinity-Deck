package com.promenar.infinity.recording

import com.promenar.infinity.data.model.ModelInfo
import com.promenar.infinity.data.model.ProviderListItem
import com.promenar.infinity.data.model.catalog.ModelCatalogRuntime
import com.promenar.infinity.data.model.catalog.ModelMetadataResolver
import com.promenar.infinity.data.remote.ProviderResolution
import com.promenar.infinity.data.remote.ResolvedProviderModel
import com.promenar.infinity.data.remote.protocol.ProtocolType
import com.promenar.infinity.ui.common.ModelSelectionUiModel
import com.promenar.infinity.ui.common.matchesModelPickerFilter
import com.promenar.infinity.ui.common.toModelSelectionUiModel

/**
 * 录音独立云端整理模型的纯解析结果：
 * - [followingQuickModel] 为 true 表示未配置独立云端模型，跟随全局快速模型；
 * - [fellBackToQuickModel] 为 true 表示独立模型已删除、停用、非法或指向本地协议，已安全回退到快速模型解析。
 */
internal data class RecordingCloudRouteResolution(
    val resolved: ResolvedProviderModel?,
    val followingQuickModel: Boolean,
    val fellBackToQuickModel: Boolean,
    val preferredCloudModelId: String?,
)

/**
 * 解析录音云端整理路由，强制屏蔽 [ProtocolType.Local]：
 * 1. `preferredCloudModelId` 为 null 或空白 → 跟随全局快速模型 `quickModelId`；
 * 2. `preferredCloudModelId` 有效且非本地协议 → 使用该独立云端模型；
 * 3. `preferredCloudModelId` 已失效或为本地模型 → 安全回退到 `quickModelId`（或 null）并标记回退态。
 */
internal fun resolveRecordingCloudRoute(
    preferredCloudModelId: String?,
    quickModelId: String?,
    resolveModel: (String) -> ProviderResolution,
): RecordingCloudRouteResolution {
    val normalizedPreferred = preferredCloudModelId?.trim()?.takeIf(String::isNotBlank)
    if (normalizedPreferred == null) {
        return RecordingCloudRouteResolution(
            resolved = resolveCloudOnly(quickModelId, resolveModel),
            followingQuickModel = true,
            fellBackToQuickModel = false,
            preferredCloudModelId = null,
        )
    }
    val dedicated = resolveCloudOnly(normalizedPreferred, resolveModel)
    if (dedicated != null) {
        return RecordingCloudRouteResolution(
            resolved = dedicated,
            followingQuickModel = false,
            fellBackToQuickModel = false,
            preferredCloudModelId = normalizedPreferred,
        )
    }
    return RecordingCloudRouteResolution(
        resolved = resolveCloudOnly(quickModelId, resolveModel),
        followingQuickModel = false,
        fellBackToQuickModel = true,
        preferredCloudModelId = normalizedPreferred,
    )
}

private fun resolveCloudOnly(
    modelId: String?,
    resolveModel: (String) -> ProviderResolution,
): ResolvedProviderModel? {
    val normalized = modelId?.trim()?.takeIf(String::isNotBlank) ?: return null
    val success = resolveModel(normalized) as? ProviderResolution.Success ?: return null
    return success.value.takeUnless { it.config.protocolType == ProtocolType.Local }
}

/** 列出当前可用于录音云端整理的已启用非本地对话模型，按原清单顺序投影为统一模型选择项。 */
internal fun listRecordingCloudModelOptions(
    models: List<ModelInfo>,
    providers: List<ProviderListItem>,
    resolver: ModelMetadataResolver = ModelCatalogRuntime.resolver,
): List<ModelSelectionUiModel> {
    val enabledCloudProviderIds = providers.asSequence()
        .filter { it.enabled && it.protocolType != ProtocolType.Local }
        .mapTo(hashSetOf()) { it.id }
    return models.asSequence()
        .filter { model ->
            model.enabled &&
                !model.providerId.isNullOrBlank() &&
                model.providerId in enabledCloudProviderIds
        }
        .map { it.toModelSelectionUiModel(resolver) }
        .filter { it.matchesModelPickerFilter("chat") }
        .toList()
}

/** 提取当前生效云端模型的用户友好展示名（优先模型目录显示名，其次远端模型 ID）。 */
internal fun resolveRecordingEffectiveCloudModelName(
    resolved: ResolvedProviderModel?,
    availableCloudModels: List<ModelSelectionUiModel>,
    fallbackLabel: String? = null,
): String? {
    if (resolved != null) {
        availableCloudModels.firstOrNull { it.selectionId == resolved.modelId }
            ?.displayName
            ?.takeIf(String::isNotBlank)
            ?.let { return it }
        return resolved.remoteModelId.takeIf(String::isNotBlank) ?: fallbackLabel
    }
    val cleaned = fallbackLabel?.trim()?.takeIf(String::isNotBlank) ?: return null
    return cleaned.substringAfter(" · ", cleaned).trim().takeIf(String::isNotBlank) ?: cleaned
}

/** 解析当前全局快速模型用于展示的名称；当快速模型未配置、已失效或为本地模型时返回 null。 */
internal fun resolveRecordingQuickCloudModelLabel(
    quickModelId: String?,
    availableCloudModels: List<ModelSelectionUiModel>,
    resolveModel: (String) -> ProviderResolution,
): String? {
    val quickResolved = resolveRecordingCloudRoute(
        preferredCloudModelId = null,
        quickModelId = quickModelId,
        resolveModel = resolveModel,
    ).resolved ?: return null
    return resolveRecordingEffectiveCloudModelName(
        resolved = quickResolved,
        availableCloudModels = availableCloudModels,
    )
}
