package com.promenar.infinity.data.workspace

import com.promenar.infinity.data.storage.isUserSkills
import com.promenar.infinity.data.storage.isWorkspaceRoot
import com.promenar.infinity.domain.storage.ExternalFolderException
import com.promenar.infinity.domain.storage.ExternalMount
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

fun defaultWorkspaceFileDestination(
    workspace: SessionWorkspace?,
    mounts: List<ExternalMount>,
): WorkspaceDefaultFileDestination {
    if (workspace is SessionWorkspace.Unavailable) throw ExternalFolderException("UNAVAILABLE", "当前会话工作区不可用，请检查目录与授权")
    return defaultWorkspaceFileDestination(workspace is SessionWorkspace.Directory, mounts)
}

fun defaultWorkspaceFileDestination(primaryIsRegistered: Boolean, mounts: List<ExternalMount>): WorkspaceDefaultFileDestination =
    if (primaryIsRegistered && mounts.none { !it.isUserSkills && !it.isWorkspaceRoot }) {
        WorkspaceDefaultFileDestination.PRIMARY_WORKSPACE
    } else WorkspaceDefaultFileDestination.SESSION_PRIVATE

/** 省略媒体路径时审批冻结逻辑落点与完整命名空间，新增挂载也必须重新批准。 */
fun defaultWorkspaceFileApprovalTarget(
    primaryWorkspaceId: String?,
    mounts: List<ExternalMount>,
    namespaceBindings: Map<String, String>,
): JsonObject = buildJsonObject {
    put("destination", defaultWorkspaceFileDestination(primaryWorkspaceId != null, mounts).name)
    put("workspaceId", primaryWorkspaceId?.let(::JsonPrimitive) ?: JsonNull)
    put("mountIds", JsonObject(namespaceBindings.toSortedMap().mapValues { JsonPrimitive(it.value) }))
}
