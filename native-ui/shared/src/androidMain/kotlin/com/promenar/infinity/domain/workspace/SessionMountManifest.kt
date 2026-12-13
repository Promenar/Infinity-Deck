package com.promenar.infinity.domain.workspace

import com.promenar.infinity.domain.files.ResourceUri
import com.promenar.infinity.domain.model.SessionRunMode
import java.util.Collections

enum class MountRole { PRIMARY_WORKSPACE, SESSION_PRIVATE, USER_SKILLS, ATTACHMENT, LINUX_ROOT, EXECUTION_WORKDIR }
enum class MountAccess { READ_ONLY, READ_WRITE }

/** v40 运行快照的内容指纹。 */
@JvmInline value class ManifestStamp(val value: String)

/** 由 v40 挂载记录派生，用于判断清单是否已变化。实际授权由现有执行器和后端核验。 */
@JvmInline value class GrantVersion(val value: String)

data class SessionMountBinding(
    val role: MountRole,
    val resourceUri: ResourceUri,
    /** 资源管理器的默认访问权限，执行时仍走原有审批和路径校验。 */
    val access: MountAccess,
    val hostAbsoluteRoot: String,
    val builtinExecutionPath: String? = null,
    val linuxExecutionPath: String? = null,
    val grantVersion: GrantVersion? = null,
)

data class LegacyResourceRoute(
    val path: String,
    val resourceUri: ResourceUri,
    val mountId: String,
    val access: MountAccess,
    val grantVersion: GrantVersion,
    val available: Boolean,
)

class SessionMountManifest(
    val sessionId: String,
    val runMode: SessionRunMode?,
    val stamp: ManifestStamp,
    bindings: List<SessionMountBinding>,
    legacyRoutes: List<LegacyResourceRoute>,
) {
    val bindings: List<SessionMountBinding> = Collections.unmodifiableList(bindings.toList())
    val legacyRoutes: List<LegacyResourceRoute> = Collections.unmodifiableList(legacyRoutes.toList())
}
