package com.promenar.infinity.domain.capability

/** 精确版本由上层锁定，平台标识包含系统、架构和所需 ABI。 */
data class PackKey(val id: String, val version: String)

enum class PackKind { PURE_PYTHON, NATIVE_EXTENSION, RUNTIME }

data class PackManifest(
    val key: PackKey,
    val kind: PackKind,
    val source: String,
    val sha256: String,
    val downloadBytes: Long,
    val installBytes: Long,
    val platforms: Set<String>,
    val dependencies: List<PackKey> = emptyList(),
)

/** null 表示当前执行环境的全局默认值，项目显式锁定仅覆盖同名根包。 */
data class PackBinding(val project: String?, val rootId: String)

/** 由任务调度器在首次执行前保存，恢复时从当前任务重新构造，权限标识须包含审批有效期或代次。 */
data class PackTask(
    val id: String,
    val project: String?,
    val key: PackKey,
    val environment: String,
    val authorization: String,
    val inputRevision: String,
    val beforeFirstEffect: Boolean = false,
)

/**
 * 单个执行环境、单个平台的只读快照。缓存为已验摘要，安装集合为校验完毕并原子发布的包。
 * 全局默认、项目锁定和运行中任务分别保留整条依赖链，最后一项是根包。
 */
data class PackState(
    val platform: String,
    val freeBytes: Long,
    val online: Boolean,
    val cached: Set<String> = emptySet(),
    val installed: Set<PackManifest> = emptySet(),
    val active: Map<PackBinding, List<PackManifest>> = emptyMap(),
    val previous: Map<PackBinding, List<PackManifest>> = emptyMap(),
    val waiting: Map<String, PackTask> = emptyMap(),
    val running: Map<String, List<PackManifest>> = emptyMap(),
    val environment: String = "builtin",
)

enum class PackStatus {
    INSTALL, ACTIVATE, PROBE, AVAILABLE, OFFLINE, NO_SPACE, CONFLICT,
    UNTRUSTED, INCOMPATIBLE, MISSING, CYCLE, PROBE_FAILED,
}

data class PackPlan internal constructor(
    val project: String?,
    val key: PackKey,
    val status: PackStatus,
    val ordered: List<PackManifest> = emptyList(),
    val downloadBytes: Long = 0,
    val installBytes: Long = 0,
    val requiredBytes: Long = 0,
    val blockedBy: PackKey? = null,
    internal val prior: List<PackManifest>? = null,
    internal val platform: String = "",
    internal val environment: String = "",
    internal val inheritedBy: String? = null,
)

data class PackTransition(val status: PackStatus, val state: PackState)

data class PackUsage(
    val projects: Set<String>,
    val rollbackProjects: Set<String>,
    val tasks: Set<String>,
    val globallyActive: Boolean = false,
    val globalRollback: Boolean = false,
) {
    val removable: Boolean
        get() = !globallyActive && !globalRollback && projects.isEmpty() && rollbackProjects.isEmpty() && tasks.isEmpty()
}
