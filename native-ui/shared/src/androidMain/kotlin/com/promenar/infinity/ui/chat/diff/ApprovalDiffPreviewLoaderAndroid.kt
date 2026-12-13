package com.promenar.infinity.ui.chat.diff

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import com.promenar.infinity.InfinityApplication
import com.promenar.infinity.data.mediagen.comfy.ComfyFixedOverrideApprovalPlanner
import com.promenar.infinity.data.model.ApprovalCallIdentity
import com.promenar.infinity.data.production.ProductionLockApprovalPlanner
import com.promenar.infinity.domain.agentconfig.AgentConfigTools
import com.promenar.infinity.domain.agentconfig.AgentsWriteRequest
import com.promenar.infinity.domain.repository.IWorkspaceRepository
import com.promenar.infinity.domain.storage.ExternalWorkspaceAccess
import com.promenar.infinity.ui.chat.manager.skills.MountedWorkspaceRepository
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject

actual typealias ApprovalProductionLockPreflight = com.promenar.infinity.data.production.ProductionLockPreflight

actual typealias ApprovalComfyFixedOverridePreflight = com.promenar.infinity.data.mediagen.comfy.ComfyFixedOverridePreflight

internal actual fun mountedWorkspaceNamespace(
    workspace: IWorkspaceRepository,
    mounts: ExternalWorkspaceAccess,
    sessionId: String,
    rooted: Boolean,
): IWorkspaceRepository = MountedWorkspaceRepository(workspace, mounts, sessionId, rooted)

@Composable
internal actual fun rememberDefaultApprovalDiffPreviewHost(): ApprovalDiffPreviewHost? {
    val application = LocalContext.current.applicationContext as? InfinityApplication
    return remember(application) {
        application?.let { AndroidApprovalDiffPreviewHost(it) }
    }
}

private class AndroidApprovalDiffPreviewHost(
    private val application: InfinityApplication,
) : ApprovalDiffPreviewHost {
    private val fileLoader = ApprovalDiffPreviewLoader(
        application.workspaceRepository,
        application.externalFolderManager,
    )

    override suspend fun load(
        call: ApprovalCallIdentity,
        arguments: JsonObject,
        assistantMessageId: String?,
        sessionId: String,
        privateWorkspaceRootUuid: String?,
        approvalReason: String,
        agentConfigLabels: AgentConfigValueLabels,
    ): ApprovalDiffPreview? = when {
        call.toolName == AgentConfigTools.WRITE -> try {
            AgentsWriteRequest.parse(arguments)?.let { request ->
                AgentConfigPreviewBuilder.build(
                    request,
                    sessionId,
                    AppAgentConfigPreviewSources(application),
                    agentConfigLabels,
                )
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            null
        }
        call.toolName == "comfy_define_template" ->
            ComfyTemplatePreviewLoader(AppComfyTemplatePreviewSources(application.comfyMedia.repository))
                .load(arguments, approvalReason)
        call.toolName in setOf("comfy_save_submitter", "comfy_delete_submitter", "comfy_save_workflow", "comfy_delete_workflow") ->
            ComfyWorkflowApprovalPreviewLoader(application.comfyMedia.repository)
                .loadManagement(call.toolName, arguments, approvalReason)
        call.toolName == "comfy_run_workflow" &&
            ComfyFixedOverrideApprovalPlanner.isOverrideTarget(call.executionTarget) ->
            ComfyWorkflowApprovalPreviewLoader(application.comfyMedia.repository)
                .loadFixedOverride(arguments, approvalReason)
        call.toolName == "production_update" &&
            ProductionLockApprovalPlanner.isLockTarget(call.executionTarget) -> try {
            val ops = arguments["operations"] as? JsonArray ?: return null
            val reason = runCatching {
                ProductionLockApprovalPlanner.extractReason(arguments)
            }.getOrDefault("")
            application.productionRepository
                .preflightLockApproval(
                    sessionId,
                    assistantMessageId.orEmpty(),
                    ops,
                    reason,
                    expectedTarget = call.executionTarget,
                )
                ?.let(ApprovalDiffPreview::ProductionLock)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            null
        }
        else -> fileLoader.load(call.toolName, arguments, sessionId, privateWorkspaceRootUuid)
    }
}
