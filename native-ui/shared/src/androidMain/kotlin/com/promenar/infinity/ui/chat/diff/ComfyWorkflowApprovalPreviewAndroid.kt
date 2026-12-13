package com.promenar.infinity.ui.chat.diff

import com.promenar.infinity.data.mediagen.comfy.ComfyFixedOverrideApprovalPlanner
import com.promenar.infinity.data.mediagen.comfy.ComfyRepository
import kotlinx.serialization.json.JsonObject

internal fun ComfyWorkflowApprovalPreviewLoader(repository: ComfyRepository): ComfyWorkflowApprovalPreviewLoader =
    ComfyWorkflowApprovalPreviewLoader(AppComfyWorkflowPreviewSources(repository))

private class AppComfyWorkflowPreviewSources(
    private val repository: ComfyRepository,
) : ComfyWorkflowPreviewSources {
    override suspend fun hostNames(): Map<String, String> =
        repository.hosts().associate { it.id to it.name }

    override suspend fun submitterFileName(hostId: String, scriptId: String): String? =
        repository.submitter(hostId, scriptId)?.fileName

    override suspend fun workflowMeta(workflowId: String): ComfyWorkflowMeta? =
        repository.workflowStateOrNull(workflowId)?.workflow?.let { ComfyWorkflowMeta(it.name, it.hostId) }

    override suspend fun analyzeFixedOverride(
        args: JsonObject,
        fallbackReason: String,
    ): ApprovalComfyFixedOverridePreflight? {
        val preflight = ComfyFixedOverrideApprovalPlanner.analyze(repository, args) ?: return null
        val reason = preflight.reason.ifBlank { fallbackReason }
        return preflight.copy(reason = reason)
    }
}
