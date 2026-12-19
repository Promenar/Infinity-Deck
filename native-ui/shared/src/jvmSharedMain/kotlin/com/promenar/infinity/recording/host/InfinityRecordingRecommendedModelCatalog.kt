package com.promenar.infinity.recording.host

import com.promenar.infinity.data.model.catalog.LOCAL_LLAMA_ENGINE_BUILD
import com.promenar.infinity.data.model.catalog.LocalModelPurpose
import com.promenar.infinity.data.model.catalog.LocalModelRecommendation
import com.promenar.infinity.data.model.catalog.LocalModelTier
import com.promenar.infinity.data.model.catalog.ModelCatalogRuntime
import com.promenar.infinity.recording.contracts.RecordingRecommendedModelCatalog
import com.promenar.infinity.recording.contracts.RecordingRecommendedModelEntry

internal class InfinityRecordingRecommendedModelCatalog(
    private val recommendations: () -> List<LocalModelRecommendation> = { ModelCatalogRuntime.localRecommendations },
) : RecordingRecommendedModelCatalog {
    override fun entries(): List<RecordingRecommendedModelEntry> =
        recommendations().map { it.toRecordingRecommendedModelEntry() }
}

internal fun LocalModelRecommendation.toRecordingRecommendedModelEntry() = RecordingRecommendedModelEntry(
    id = id,
    displayName = displayName,
    filename = filename,
    revision = revision,
    supportsChat = LocalModelPurpose.CHAT in purposes,
    supportsRecordingOrganization = LocalModelPurpose.RECORDING_ORGANIZE in purposes,
    balanced = tier == LocalModelTier.BALANCED,
    engineCompatible = minEngineBuild <= LOCAL_LLAMA_ENGINE_BUILD,
    recordingBatchCharBudget = defaults.recordingBatchCharBudget,
    recordingOverviewCharBudget = defaults.recordingOverviewCharBudget,
    recordingMaxOutputTokens = defaults.recordingMaxOutputTokens,
)
