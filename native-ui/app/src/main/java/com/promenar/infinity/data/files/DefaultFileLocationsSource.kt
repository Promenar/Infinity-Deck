package com.promenar.infinity.data.files

import com.promenar.infinity.data.branch.BranchWorktreeWorkspaceResolver
import com.promenar.infinity.data.git.FastGitHead
import com.promenar.infinity.data.git.FastGitHeadReader
import com.promenar.infinity.data.git.GitInspectResult
import com.promenar.infinity.data.git.GitStatus
import java.io.File
import com.promenar.infinity.data.local.db.entity.SessionEntity
import com.promenar.infinity.data.local.db.entity.WorkspaceEntity
import com.promenar.infinity.data.workspace.SessionWorkspace
import com.promenar.infinity.data.storage.ExternalMountPaths
import com.promenar.infinity.data.storage.isSftpRemoteSource
import com.promenar.infinity.domain.storage.SftpRemoteMountSpec
import com.promenar.infinity.domain.files.FileLocation
import com.promenar.infinity.domain.files.FileLocationCapabilities
import com.promenar.infinity.domain.files.FileLocationKind
import com.promenar.infinity.domain.files.FileLocationStorageKind
import com.promenar.infinity.domain.files.FileLocationsSource
import com.promenar.infinity.domain.storage.ExternalMount
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.transformLatest
import kotlinx.coroutines.withContext

internal data class LocationTitles(val library: String, val sessions: String, val linux: String)

/** 接收可替换的数据源，位置观察不拥有应用级协程。 */
@OptIn(ExperimentalCoroutinesApi::class)
internal class DefaultFileLocationsSource(
    private val sessions: Flow<List<SessionEntity>>,
    private val workspaces: Flow<List<WorkspaceEntity>>,
    private val linuxReady: Flow<Boolean>,
    private val mounts: (String) -> Flow<List<ExternalMount>>,
    private val resolveSession: suspend (String) -> SessionWorkspace,
    private val resolveWorkspace: suspend (String) -> SessionWorkspace,
    private val mountAvailable: (ExternalMount) -> Boolean,
    @Suppress("UNUSED_PARAMETER")
    private val gitStatus: suspend (String) -> GitInspectResult<GitStatus>,
    @Suppress("UNUSED_PARAMETER")
    private val workspaceGitStatus: suspend (SessionWorkspace.Directory) -> GitInspectResult<GitStatus>,
    private val titles: LocationTitles,
    private val invalidateGitStatus: () -> Unit = {},
    private val cachedGitStatus: suspend (String) -> GitInspectResult<GitStatus>? = { null },
    private val cachedWorkspaceGitStatus: suspend (SessionWorkspace.Directory) -> GitInspectResult<GitStatus>? = { null },
    private val agentWorkspaceIds: Flow<List<String>> = flowOf(emptyList()),
    private val projectsRootPath: () -> String? = { null },
    private val linuxHomePath: () -> String? = { "/root" },
    private val fastGitHead: suspend (File) -> FastGitHead? = FastGitHeadReader::read,
    private val resolveSessionDirectory: suspend (String) -> File? = { null },
) : FileLocationsSource {
    private data class LocationGitSummary(
        val branch: String?,
        val changeCount: Int?,
        val detached: Boolean,
        val headShortSha: String?,
    ) {
        companion object {
            fun fromStatus(status: GitStatus) = LocationGitSummary(
                branch = status.branch,
                changeCount = status.changeCount.takeUnless { status.truncated },
                detached = status.detached,
                headShortSha = status.head?.take(7),
            )

            fun fromHead(head: FastGitHead) = LocationGitSummary(
                branch = head.branch,
                changeCount = null,
                detached = head.detached,
                headShortSha = head.shortSha,
            )
        }
    }

    private val knownGitSummary = java.util.concurrent.ConcurrentHashMap<String, LocationGitSummary>()
    private val gitRefresh = MutableStateFlow(0)

    override fun refreshGitStatus() { invalidateGitStatus(); gitRefresh.value++ }

    private val mountSnapshot: Flow<List<ExternalMount>> = sessions.flatMapLatest { rows ->
        combine(listOf(mounts(ExternalMountPaths.LIBRARY_SCOPE)) + rows.filterNot(::isSystemSession).map { mounts(it.id) }) { values -> values.flatMap { it } }
    }

    /** 先发出不含 Git 信息的位置，避免逐个项目读取 Git 状态时侧栏长时间为空；随后补发带 Git 信息的结果。 */
    override fun observeLibraryLocations(): Flow<List<FileLocation>> =
        combine(
            combine(sessions, workspaces, linuxReady, mountSnapshot, agentWorkspaceIds) { rows, registered, linux, attached, agentWs ->
                LibrarySnapshot(rows, registered, linux, attached, agentWs)
            },
            gitRefresh,
        ) { snapshot, _ -> snapshot }.onStart { invalidateGitStatus() }.transformLatest { snapshot ->
            emit(libraryLocations(snapshot, git = false))
            emit(libraryLocations(snapshot, git = true))
        }.distinctUntilChanged()

    /** 置顶校验只需要位置 ID：沿用资料位置的组成规则，但不读取 Git 状态，避免每个资源管理器都为全部项目跑一遍 Git。 */
    fun observeLibraryLocationIds(): Flow<Set<String>> =
        combine(sessions, workspaces, linuxReady, mountSnapshot, agentWorkspaceIds) { rows, registered, linux, attached, agentWs ->
            libraryLocations(LibrarySnapshot(rows, registered, linux, attached, agentWs), git = false, useCached = false).mapTo(mutableSetOf()) { it.id }
        }.distinctUntilChanged()

    private data class LibrarySnapshot(
        val rows: List<SessionEntity>,
        val registered: List<WorkspaceEntity>,
        val linux: Boolean,
        val attached: List<ExternalMount>,
        val agentWorkspaceIds: List<String> = emptyList(),
    )

    private suspend fun libraryLocations(snapshot: LibrarySnapshot, git: Boolean, useCached: Boolean = true): List<FileLocation> {
        val (rows, registered, linux, attached, agentWsIds) = snapshot
        return withContext(Dispatchers.IO) {
            val visibleSessions = rows.filterNot(::isSystemSession)
            val result = mutableListOf(libraryLocation(), sessionsLocation())
            val worktreeIds = mutableSetOf<String>()
            val sessionByWorkspace = visibleSessions.filter { it.workspaceId != null && it.worktreeDirectory == null }.groupBy { it.workspaceId }
            val sessionRefsByWorkspace = rows.mapNotNull { it.workspaceId }.groupingBy { it }.eachCount()
            val agentRefsByWorkspace = agentWsIds.groupingBy { it }.eachCount()
            registered.filter { it.kind in setOf(WorkspaceEntity.KIND_PROJECT, WorkspaceEntity.KIND_SHARED) }.forEach { workspace ->
                val directory = resolveWorkspace(workspace.id) as? SessionWorkspace.Directory
                result += workspaceLocation(
                    workspace = workspace,
                    sessionId = sessionByWorkspace[workspace.id]?.firstOrNull()?.id,
                    linux = linux,
                    directory = directory,
                    git = git,
                    useCached = useCached,
                    referenceSessions = sessionRefsByWorkspace[workspace.id] ?: 0,
                    referenceAgents = agentRefsByWorkspace[workspace.id] ?: 0,
                )
            }
            visibleSessions.filter { it.worktreeDirectory != null }.forEach { session ->
                val resolved = resolveSession(session.id)
                val directory = resolved as? SessionWorkspace.Directory
                if (directory?.kind == BranchWorktreeWorkspaceResolver.KIND && worktreeIds.add(directory.workspace.id)) {
                    result += workspaceLocation(directory.workspace, session.id, linux, directory, git, useCached)
                }
            }
            if (linux) result += linuxLocation()
            val folders = attached.filter { ExternalMountPaths.isAttachableLibrarySource(it.sourceType) }
            val librarySources = folders.filter { ExternalMountPaths.isLibraryScope(it.sessionId) }.map { it.sourceType to it.sourceId }.toSet()
            result += folders.filter {
                ExternalMountPaths.isLibraryScope(it.sessionId) || if (it.isSftpRemoteSource) {
                    val spec = SftpRemoteMountSpec.decode(it.sourceId)
                    spec?.libraryMountId == null || folders.none { library -> library.id == spec.libraryMountId }
                } else (it.sourceType to it.sourceId) !in librarySources
            }
                .distinctBy { it.id }.map(::externalLocation)
            result
        }
    }

    /** 与资料页同样先发出不含 Git 信息的位置，Git 状态较慢时不会先显示“此位置暂不可用”。 */
    override fun observeSessionLocations(sessionId: String): Flow<List<FileLocation>> =
        // 会话表任何一行的写入（含其它会话的时间戳）都会让 Room 重新发值；只按本会话决定位置的字段去重，
        // 否则频繁写入会不断取消尚未算完的位置，面板一直停在“此位置暂不可用”。
        combine(sessions.map { rows -> rows.firstOrNull { it.id == sessionId }?.let(::SessionLocationInputs) }.distinctUntilChanged(),
            linuxReady, mounts(sessionId), gitRefresh) { inputs, linux, attached, _ ->
            Triple(inputs, linux, attached)
        }.onStart { invalidateGitStatus() }.transformLatest { (inputs, linux, attached) ->
            emit(sessionLocations(sessionId, inputs, linux, attached, git = false))
            emit(sessionLocations(sessionId, inputs, linux, attached, git = true))
        }.distinctUntilChanged()

    /** 会话行中影响其文件位置的字段；时间戳、消息计数等变化不重算位置。 */
    private data class SessionLocationInputs(
        val session: SessionEntity,
        val title: String,
        val agentId: String?,
        val workspaceId: String?,
        val worktreeDirectory: String?,
        val branchPlanJson: String?,
    ) {
        constructor(session: SessionEntity) : this(
            session, session.title, session.agentId, session.workspaceId, session.worktreeDirectory, session.branchPlanJson,
        )
        override fun equals(other: Any?) = other is SessionLocationInputs && title == other.title && agentId == other.agentId &&
            workspaceId == other.workspaceId && worktreeDirectory == other.worktreeDirectory && branchPlanJson == other.branchPlanJson
        override fun hashCode() = listOf(title, agentId, workspaceId, worktreeDirectory, branchPlanJson).hashCode()
    }

    private suspend fun sessionLocations(
        sessionId: String, inputs: SessionLocationInputs?, linux: Boolean, attached: List<ExternalMount>, git: Boolean,
    ): List<FileLocation> = withContext(Dispatchers.IO) {
        val session = inputs?.session?.takeUnless(::isSystemSession) ?: return@withContext emptyList()
        val current = when (val workspace = resolveSession(session.id)) {
            SessionWorkspace.Private -> sessionLocation(session, linux, git)
            is SessionWorkspace.Directory -> workspaceLocation(workspace.workspace, session.id, linux, workspace, git)
            is SessionWorkspace.Unavailable -> null
        }
        listOfNotNull(current) + attached.filter {
            it.sourceType in setOf(
                "saf_tree",
                "real_path",
                ExternalMountPaths.SFTP_REMOTE_SOURCE,
                com.promenar.infinity.data.storage.ExternalMountPaths.KNOWLEDGE_BASE_SOURCE,
                com.promenar.infinity.data.storage.ExternalMountPaths.KNOWLEDGE_BASE_RW_SOURCE,
            )
        }.distinctBy { it.id }.map(::externalLocation)
    }

    override fun observeLinuxHome(): Flow<FileLocation?> = linuxReady.map { if (it) linuxLocation() else null }

    internal fun libraryLocation() = FileLocation("kb", FileLocationKind.KNOWLEDGE_BASE, titles.library, WRITABLE)
    internal fun sessionsLocation() = FileLocation("sessions", FileLocationKind.SESSION_WORKSPACE, titles.sessions, READ_ONLY)
    internal suspend fun sessionLocation(session: SessionEntity, linux: Boolean, git: Boolean = true): FileLocation {
        val key = "session:${session.id}"
        val summary = if (!git) {
            knownGitSummary[key] ?: (cachedGitStatus(session.id) as? GitInspectResult.Success<GitStatus>)?.value
                ?.let(LocationGitSummary::fromStatus)
        } else {
            val cached = (cachedGitStatus(session.id) as? GitInspectResult.Success<GitStatus>)?.value
            val directory = resolveSessionDirectory(session.id)
            resolveLocationGitSummary(directory, cached)
                .also { if (it == null) knownGitSummary.remove(key) else knownGitSummary[key] = it }
        }
        return FileLocation(
            "session:${session.id}", FileLocationKind.SESSION_WORKSPACE, session.title,
            WRITABLE.copy(git = summary != null, terminal = linux && session.workspaceId == null && session.worktreeDirectory == null),
            sessionId = session.id, gitBranch = summary?.branch,
            gitChangeCount = summary?.changeCount,
            gitDetached = summary?.detached == true, gitHeadShortSha = summary?.headShortSha,
        )
    }
    internal fun linuxLocation() = FileLocation(
        id = "linux:home",
        kind = FileLocationKind.LINUX_HOME,
        title = titles.linux,
        capabilities = FileLocationCapabilities(writable = true, deletable = true, archive = true, terminal = true),
        storageKind = FileLocationStorageKind.LINUX_HOME,
        displayPath = linuxHomePath(),
    )

    private suspend fun workspaceLocation(
        workspace: WorkspaceEntity,
        sessionId: String?,
        linux: Boolean,
        directory: SessionWorkspace.Directory?,
        git: Boolean = true,
        useCached: Boolean = true,
        referenceSessions: Int = 0,
        referenceAgents: Int = 0,
    ): FileLocation {
        val available = directory != null
        val key = "workspace:${workspace.id}"
        val summary = when {
            directory == null -> null
            // 快速通道沿用上次读到的 Git 摘要，会话列表刷新时分支名不会闪烁消失。
            !git -> knownGitSummary[key] ?: if (!useCached) null else
                ((if (sessionId != null) cachedGitStatus(sessionId) else cachedWorkspaceGitStatus(directory))
                    as? GitInspectResult.Success<GitStatus>)?.value?.let(LocationGitSummary::fromStatus)
            else -> {
                // 列表刷新阶段优先复用已有完整缓存，否则用纯 Kotlin 直接读 `.git/HEAD`，避免派生 Python 子进程。
                val cached = ((if (sessionId != null) cachedGitStatus(sessionId) else cachedWorkspaceGitStatus(directory))
                    as? GitInspectResult.Success<GitStatus>)?.value
                resolveLocationGitSummary(directory.root, cached)
                    .also { if (it == null) knownGitSummary.remove(key) else knownGitSummary[key] = it }
            }
        }
        val isBranch = workspace.kind == BranchWorktreeWorkspaceResolver.KIND
        val storageKind = when {
            isBranch -> FileLocationStorageKind.BRANCH_WORKTREE
            workspace.kind == WorkspaceEntity.KIND_SHARED -> FileLocationStorageKind.SHARED_STORAGE
            workspace.location.startsWith("session-") -> FileLocationStorageKind.RETAINED_SESSION
            else -> FileLocationStorageKind.APP_PROJECT
        }
        val storageName = when {
            isBranch -> null
            workspace.kind == WorkspaceEntity.KIND_SHARED -> compactSharedDisplayPath(workspace.location)
            else -> workspace.location
        }
        val displayPath = directory?.root?.let { runCatching { it.canonicalPath }.getOrDefault(it.path) } ?: when (workspace.kind) {
            WorkspaceEntity.KIND_PROJECT -> projectsRootPath()?.let { "${it.trimEnd('/')}/${workspace.location}" }
            WorkspaceEntity.KIND_SHARED -> workspace.location
            else -> null
        }
        return FileLocation(
            id = "workspace:${workspace.id}",
            kind = if (isBranch) FileLocationKind.BRANCH_WORKTREE else FileLocationKind.PROJECT,
            title = workspace.displayName,
            capabilities = FileLocationCapabilities(writable = available, deletable = available, archive = available,
                git = summary != null, terminal = available && linux && sessionId != null),
            gitBranch = summary?.branch,
            gitChangeCount = summary?.changeCount,
            gitDetached = summary?.detached == true,
            gitHeadShortSha = summary?.headShortSha,
            storageKind = storageKind,
            workspaceId = if (isBranch) null else workspace.id,
            storageName = storageName,
            displayPath = displayPath,
            referenceSessions = referenceSessions,
            referenceAgents = referenceAgents,
        )
    }

    /** 合并已有共享缓存与 `.git/HEAD` 快读：分支一致时保留完整变更数，切换分支后以最新 HEAD 为准。 */
    private suspend fun resolveLocationGitSummary(directory: File?, cached: GitStatus?): LocationGitSummary? {
        val head = directory?.let { fastGitHead(it) }
        return when {
            cached != null && head != null -> {
                val matchesCached = cached.detached == head.detached &&
                    cached.branch == head.branch &&
                    (head.shortSha == null || cached.head?.startsWith(head.shortSha, ignoreCase = true) == true)
                if (matchesCached) LocationGitSummary.fromStatus(cached) else LocationGitSummary.fromHead(head)
            }
            head != null -> LocationGitSummary.fromHead(head)
            cached != null -> {
                // 若物理目录真实存在且 `.git` 已被移除，则不再保留陈旧缓存；其它情况（如容器 worktree 映射）保留缓存。
                if (directory != null && directory.isDirectory && !FastGitHeadReader.hasDotGitEntry(directory)) {
                    null
                } else {
                    LocationGitSummary.fromStatus(cached)
                }
            }
            else -> null
        }
    }

    private fun externalLocation(mount: ExternalMount): FileLocation {
        val remote = mount.isSftpRemoteSource
        val spec = if (remote) SftpRemoteMountSpec.decode(mount.sourceId) else null
        val lost = if (remote) spec == null else mount.unavailableReason != null || !mountAvailable(mount)
        val writable = !mount.readOnly && mount.sourceType != "knowledge_base" && !lost
        val storageName = when {
            remote -> spec?.hostAlias
            mount.sourceType == "real_path" -> compactSharedDisplayPath(mount.sourceId)
            else -> null
        }
        return FileLocation(
            id = "external:${mount.id}",
            kind = FileLocationKind.EXTERNAL_FOLDER,
            title = mount.alias,
            capabilities = FileLocationCapabilities(writable = writable, deletable = writable, archive = writable, terminal = false),
            accessLost = lost,
            storageKind = if (remote) FileLocationStorageKind.SFTP_REMOTE else FileLocationStorageKind.EXTERNAL_MOUNT,
            mountId = mount.id,
            storageName = storageName,
            displayPath = if (remote) spec?.rootPath else mount.sourceId,
            remoteHostAlias = spec?.hostAlias,
            remoteRootPath = spec?.rootPath,
            remoteReadOnly = remote && mount.readOnly,
            remoteOnline = if (remote && (lost || mount.unavailableReason != null)) false else null,
        )
    }

    companion object {
        private val WRITABLE = FileLocationCapabilities(writable = true, deletable = true, archive = true)
        private val READ_ONLY = FileLocationCapabilities(writable = false, deletable = false, archive = false)
    }
}

internal fun isSystemSession(session: SessionEntity) = session.agentId == "__system__"

/**
 * “会话工作区”汇总根列出的会话：普通会话、有私有工作区、未绑定项目或分支工作区。
 * 绑定项目或分支的会话，其文件在对应的项目位置里；固定文件夹的有效性校验用同一规则，改绑后旧置顶随之失效。
 */
internal fun isPrivateSessionFolder(session: SessionEntity) =
    !isSystemSession(session) && !session.workspaceRootUuid.isNullOrBlank() &&
        session.workspaceId == null && session.worktreeDirectory == null

/** 汇总名称按稳定会话 id 排序去重，路径片段始终可通过后端校验。 */
internal fun sessionFolderNames(rows: List<SessionEntity>): Map<String, String> {
    val result = linkedMapOf<String, String>()
    val used = mutableSetOf<String>()
    rows.sortedBy { it.id }.forEach { session ->
        val cleaned = session.title.map { if (it == '/' || it == '\\' || it == '\u0000') ' ' else it }.joinToString("").trim()
            .takeUnless { it.isBlank() || it == "." || it == ".." }
            ?.take(120) ?: session.id
        val fallback = "session-" + session.id.map { if (it.isLetterOrDigit() || it in "-_") it else '_' }.joinToString("").take(100)
        val base = runCatching { validateFileName(cleaned) }.getOrElse { fallback }
        var name = base
        var suffix = 2
        while (!used.add(name.lowercase(java.util.Locale.ROOT))) name = collisionName(base, true, suffix++)
        result[session.id] = name
    }
    return result
}

/** 手机共享存储路径的紧凑副标题：剥离主存储卷前缀，深层路径保留末两级。 */
internal fun compactSharedDisplayPath(raw: String): String {
    val trimmed = raw.trim().trimEnd('/')
    val withoutPrimary = listOf("/storage/emulated/0", "/sdcard", "/storage/self/primary")
        .firstOrNull { trimmed == it || trimmed.startsWith("$it/") }
        ?.let { prefix -> trimmed.removePrefix(prefix).ifEmpty { "/" } }
        ?: trimmed
    val segments = withoutPrimary.split('/').filter(String::isNotEmpty)
    return when {
        segments.isEmpty() -> "/"
        segments.size <= 2 -> "/" + segments.joinToString("/")
        else -> "…/" + segments.takeLast(2).joinToString("/")
    }
}
