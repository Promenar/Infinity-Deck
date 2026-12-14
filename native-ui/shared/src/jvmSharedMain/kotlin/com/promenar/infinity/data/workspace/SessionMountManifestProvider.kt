package com.promenar.infinity.data.workspace

import com.promenar.infinity.data.branch.BranchLinuxCommandWorkspace
import com.promenar.infinity.data.branch.BranchWorktreeWorkspaceResolver
import com.promenar.infinity.data.exec.linuxExecSpec
import com.promenar.infinity.data.files.linuxResourceUri
import com.promenar.infinity.data.files.resourceUri
import com.promenar.infinity.data.local.db.entity.SessionEntity
import com.promenar.infinity.data.local.db.entity.WorkspaceEntity
import com.promenar.infinity.data.storage.ExternalMountPaths
import com.promenar.infinity.data.storage.isKnowledgeBaseSource
import com.promenar.infinity.data.storage.isSftpRemoteSource
import com.promenar.infinity.data.storage.isUserSkills
import com.promenar.infinity.data.storage.isWorkspaceRoot
import com.promenar.infinity.domain.files.DefaultResourceUriCodec
import com.promenar.infinity.domain.files.FileOpCode
import com.promenar.infinity.domain.files.FileOpException
import com.promenar.infinity.domain.files.ResourceScheme
import com.promenar.infinity.domain.files.ResourceUri
import com.promenar.infinity.domain.model.SessionRunMode
import com.promenar.infinity.domain.model.effectiveForPlatform
import com.promenar.infinity.domain.storage.ExternalFolderPaths
import com.promenar.infinity.domain.storage.ExternalMount
import com.promenar.infinity.domain.workspace.GrantVersion
import com.promenar.infinity.domain.workspace.LegacyResourceRoute
import com.promenar.infinity.domain.workspace.ManifestStamp
import com.promenar.infinity.domain.workspace.MountAccess
import com.promenar.infinity.domain.workspace.MountRole
import com.promenar.infinity.domain.workspace.SessionMountBinding
import com.promenar.infinity.domain.workspace.SessionMountManifest
import com.promenar.infinity.infra.util.Sha256Utils
import java.io.File
import java.nio.file.Files
import java.nio.file.LinkOption.NOFOLLOW_LINKS
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class SessionMountManifestProvider(
    private val session: suspend (String) -> SessionEntity?,
    private val resolveWorkspace: suspend (String) -> SessionWorkspace,
    private val privateDirectory: suspend (String) -> File?,
    private val skillsDirectory: () -> File,
    private val visibleMounts: suspend (String) -> List<ExternalMount>,
    private val readyLinuxRootfs: () -> File?,
    private val branchBinding: suspend (String) -> BranchLinuxCommandWorkspace? = { null },
    private val boundWorkspace: suspend (String) -> SessionWorkspace = { SessionWorkspace.Private },
) {
    /** 读取 v40 当前态，避免为构建清单而初始化会话目录或环境。 */
    suspend fun snapshot(sessionId: String): SessionMountManifest = withContext(Dispatchers.IO) {
        val row = session(sessionId)?.takeUnless { it.agentId == "__system__" }
            ?: throw FileOpException(FileOpCode.NOT_FOUND, "会话不存在")
        val mode = SessionRunMode.fromStored(row.runMode).effectiveForPlatform()
        val primary = resolveWorkspace(sessionId)
        val rootfs = if (mode == SessionRunMode.LINUX) readyLinuxRootfs() else null
        val isBranch = primary is SessionWorkspace.Directory && primary.kind == BranchWorktreeWorkspaceResolver.KIND
        val launch = if (rootfs != null && isBranch) branchBinding(sessionId) else null
        val branchBase = if (launch != null && row.workspaceId != null) {
            (boundWorkspace(row.workspaceId) as? SessionWorkspace.Directory)?.resourceUri()
        } else null
        val privateRoot = privateDirectory(sessionId)?.takeIf { Files.isDirectory(it.toPath(), NOFOLLOW_LINKS) }
        SessionMountManifestBuilder.build(SessionMountInputs(
            sessionId = sessionId,
            runMode = mode,
            primaryWorkspace = primary,
            sessionPrivateRoot = privateRoot,
            userSkillsRoot = skillsDirectory(),
            mounts = visibleMounts(sessionId),
            linuxRootfs = rootfs,
            linuxLaunchBinding = launch,
            branchBaseUri = branchBase,
        ))
    }
}

internal data class SessionMountInputs(
    val sessionId: String,
    val runMode: SessionRunMode?,
    val primaryWorkspace: SessionWorkspace,
    val sessionPrivateRoot: File?,
    val userSkillsRoot: File,
    val mounts: List<ExternalMount>,
    val linuxRootfs: File?,
    val linuxLaunchBinding: BranchLinuxCommandWorkspace? = null,
    val branchBaseUri: ResourceUri? = null,
)

internal object SessionMountManifestBuilder {
    private const val KNOWLEDGE_ROOT = "/mnt/knowledge"
    // 为后续手机全盘的 /mnt/infinity/phone 保留整个命名空间。
    private const val INFINITY_ROOT = "/mnt/infinity"
    private val reserved = listOf(
        LinuxSessionPaths.WORKSPACE_ROOT, LinuxSessionPaths.PRIVATE_ROOT, LinuxSessionPaths.SKILLS_ROOT, KNOWLEDGE_ROOT, INFINITY_ROOT,
    )

    fun build(inputs: SessionMountInputs): SessionMountManifest {
        val mounts = inputs.mounts.filterNot { it.isUserSkills || it.isWorkspaceRoot }.sortedWith(compareBy({ it.alias }, { it.id }))
        validateAttachmentPaths(mounts)
        val directory = inputs.primaryWorkspace as? SessionWorkspace.Directory
        val primary = when (inputs.primaryWorkspace) {
            SessionWorkspace.Private -> inputs.sessionPrivateRoot
            is SessionWorkspace.Directory -> directory?.root
            is SessionWorkspace.Unavailable -> null
        }
        val privateUri = resourceUri(ResourceScheme.SESSION, inputs.sessionId)
        val primaryUri = directory?.resourceUri() ?: privateUri
        val builtin = inputs.runMode == SessionRunMode.BUILTIN
        val rootfs = inputs.linuxRootfs.takeIf { inputs.runMode == SessionRunMode.LINUX }
        val linuxCwd = directory?.workspace?.takeIf { it.kind == WorkspaceEntity.KIND_LINUX_HOME }?.let(LinuxWorkspaceLocation::workingDirectory)
        val launch = if (rootfs != null && primary != null && inputs.sessionPrivateRoot != null &&
            (directory?.kind != BranchWorktreeWorkspaceResolver.KIND || inputs.linuxLaunchBinding != null)) {
            linuxExecSpec("", primary, SessionWorkspaceResolver.kindOf(inputs.primaryWorkspace), mounts,
                inputs.userSkillsRoot, inputs.sessionPrivateRoot, inputs.linuxLaunchBinding, linuxCwd)
        } else null
        val bindings = mutableListOf<SessionMountBinding>()
        val routes = mutableListOf<LegacyResourceRoute>()

        fun bind(role: MountRole, uri: ResourceUri, host: File, access: MountAccess, guest: String? = null,
                 grant: GrantVersion? = null, builtinAddress: Boolean = builtin) {
            if (!host.isAbsolute) throw FileOpException(FileOpCode.INVALID_NAME, "挂载宿主路径必须是绝对路径")
            val absolute = host.toPath().normalize().toString()
            bindings += SessionMountBinding(role, uri, access, absolute, absolute.takeIf { builtinAddress }, guest, grant)
        }
        val primaryHost = launch?.workspace ?: primary
        val boundUri = if (launch != null && inputs.linuxLaunchBinding != null) inputs.branchBaseUri ?: privateUri else primaryUri
        if (primaryHost != null) bind(MountRole.PRIMARY_WORKSPACE, boundUri, primaryHost, MountAccess.READ_WRITE,
            LinuxSessionPaths.WORKSPACE_ROOT.takeIf { launch?.workspace != null })
        inputs.sessionPrivateRoot?.let {
            bind(MountRole.SESSION_PRIVATE, privateUri, it, MountAccess.READ_WRITE, LinuxSessionPaths.PRIVATE_ROOT.takeIf { launch != null })
        }
        bind(MountRole.USER_SKILLS, resourceUri(ResourceScheme.SKILLS, "user"),
            inputs.userSkillsRoot, MountAccess.READ_ONLY, LinuxSessionPaths.SKILLS_ROOT.takeIf { launch != null })
        if (rootfs != null) bind(MountRole.LINUX_ROOT, linuxResourceUri(), rootfs, MountAccess.READ_ONLY, "/")
        if (primary != null && (builtin || launch != null)) {
            bind(MountRole.EXECUTION_WORKDIR, primaryUri, primary, MountAccess.READ_WRITE,
                launch?.let { it.workingDirectory ?: LinuxSessionPaths.WORKSPACE_ROOT })
        }

        val linuxBinds = launch?.mounts.orEmpty().associateBy { it.guestPath }
        for (mount in mounts) {
            val path = attachmentPath(mount)
            val access = if (mount.readOnly || mount.sourceType == ExternalMountPaths.KNOWLEDGE_BASE_SOURCE)
                MountAccess.READ_ONLY else MountAccess.READ_WRITE
            val grant = GrantVersion(fingerprint(listOf(mount.id, mount.alias, mount.sourceType, mount.sourceId, mount.sessionId,
                mount.createdAt, mount.readOnly, mount.unavailableReason != null)))
            val uri = mount.resourceUri()
            when {
                mount.isKnowledgeBaseSource || mount.isSftpRemoteSource || mount.sourceType == "saf_tree" ->
                    routes += LegacyResourceRoute(path, uri, mount.id, access, grant, mount.unavailableReason == null)
                mount.sourceType == "real_path" && mount.unavailableReason == null -> {
                    val host = File(mount.sourceId)
                    if (host.isAbsolute) bind(MountRole.ATTACHMENT, uri, host, access, linuxBinds[path]?.guestPath, grant)
                }
            }
        }
        val stamp = ManifestStamp(fingerprint(listOf(inputs.sessionId, inputs.runMode) +
            bindings.flatMap { listOf(it.role, DefaultResourceUriCodec.format(it.resourceUri), it.access, it.hostAbsoluteRoot,
                it.builtinExecutionPath, it.linuxExecutionPath, it.grantVersion?.value) } +
            routes.flatMap { listOf(it.path, DefaultResourceUriCodec.format(it.resourceUri), it.access, it.grantVersion.value, it.available) }))
        return SessionMountManifest(inputs.sessionId, inputs.runMode, stamp, bindings, routes)
    }

    private fun validateAttachmentPaths(mounts: List<ExternalMount>) {
        val seen = mutableListOf<String>()
        for (mount in mounts) {
            val path = attachmentPath(mount)
            if (reserved.any { root -> overlaps(root, path) && !(root == KNOWLEDGE_ROOT && path == root && mount.isKnowledgeBaseSource) } ||
                seen.any { overlaps(it, path) }) {
                throw FileOpException(FileOpCode.CONFLICT, "会话挂载与保留路径或已有挂载冲突")
            }
            seen += path
        }
    }

    private fun attachmentPath(mount: ExternalMount): String =
        "/mnt/" + ExternalFolderPaths.validateName(mount.alias)

    private fun overlaps(left: String, right: String): Boolean =
        left == right || left.startsWith("$right/") || right.startsWith("$left/")

    private fun fingerprint(values: List<Any?>): String = Sha256Utils.hash(buildString {
        for (value in values) {
            val serialized = value?.toString()
            if (serialized == null) append("-1:") else append(serialized.length).append(':').append(serialized)
        }
    })
}

internal fun SessionWorkspace.Directory.resourceUri(): ResourceUri = workspace.resourceUri()

internal fun WorkspaceEntity.resourceUri(): ResourceUri = when (kind) {
    WorkspaceEntity.KIND_LINUX_HOME -> linuxResourceUri(LinuxWorkspaceLocation.workingDirectory(this))
    WorkspaceEntity.KIND_SHARED -> resourceUri(ResourceScheme.PHONE, id)
    else -> resourceUri(ResourceScheme.PROJECT, id)
}
