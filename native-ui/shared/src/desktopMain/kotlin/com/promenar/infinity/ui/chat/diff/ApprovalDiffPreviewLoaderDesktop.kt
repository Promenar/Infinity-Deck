package com.promenar.infinity.ui.chat.diff

import androidx.compose.runtime.Composable
import com.promenar.infinity.domain.repository.IWorkspaceRepository
import com.promenar.infinity.domain.storage.ExternalWorkspaceAccess

actual data class ApprovalProductionLockPreflight(
    val productionId: String,
    actual val productionTitle: String,
    val revision: Long,
    val reason: String,
    val unlockedSummaries: List<String>,
    val authorizationTarget: String,
)

actual data class ApprovalComfyFixedOverridePreflight(
    val workflowId: String,
    actual val workflowName: String,
    actual val hostName: String,
    val submitterLabel: String,
    val reason: String,
    val authorizationTarget: String,
)

internal actual fun mountedWorkspaceNamespace(
    workspace: IWorkspaceRepository,
    mounts: ExternalWorkspaceAccess,
    sessionId: String,
    rooted: Boolean,
): IWorkspaceRepository = workspace

@Composable
internal actual fun rememberDefaultApprovalDiffPreviewHost(): ApprovalDiffPreviewHost? = null
