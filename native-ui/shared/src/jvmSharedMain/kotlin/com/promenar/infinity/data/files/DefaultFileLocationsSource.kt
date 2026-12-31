package com.promenar.infinity.data.files

import com.promenar.infinity.data.branch.BranchWorktreeWorkspaceResolver
import com.promenar.infinity.data.git.FastGitHead
import com.promenar.infinity.data.git.FastGitHeadReader
import com.promenar.infinity.data.git.GitInspectResult
import com.promenar.infinity.data.git.GitStatus
import java.io.File
import com.promenar.infinity.data.local.db.entity.SessionEntity
import com.promenar.infinity.data.local.db.entity.WorkspaceEntity
import com.promenar.infinity.data.sync.realtime.domain.isUnboundWorkspacePath
import com.promenar.infinity.data.workspace.LinuxSessionPaths
import com.promenar.infinity.data.workspace.LinuxWorkspaceLocation
import com.promenar.infinity.data.workspace.SessionWorkspace
import com.promenar.infinity.data.workspace.resourceUri
import com.promenar.infinity.data.storage.ExternalMountPaths
import com.promenar.infinity.data.storage.isKnowledgeBaseSource
import com.promenar.infinity.data.storage.isSftpRemoteSource
import com.promenar.infinity.domain.storage.SftpRemoteMountSpec
import com.promenar.infinity.domain.files.AiIndexPolicy
import com.promenar.infinity.domain.files.FileLocation
import com.promenar.infinity.domain.files.FileLocationCapabilities
import com.promenar.infinity.domain.files.FileLocationKind
import com.promenar.infinity.domain.files.FileLocationStorageKind
import com.promenar.infinity.domain.files.FileLocationsSource
import com.promenar.infinity.domain.files.PosixMapping
import com.promenar.infinity.domain.files.projectStorageKind
import com.promenar.infinity.domain.files.ResourceBackupDomain
import com.promenar.infinity.domain.files.ResourceLifetime
import com.promenar.infinity.domain.files.ResourceScheme
import com.promenar.infinity.domain.files.ResourceTraits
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
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.transformLatest
import kotlinx.coroutines.withContext

internal data class LocationTitles(
    val library: String,
    val sessions: String,
    val linux: String,
    val skills: String = "用户技能",
    val linuxRoot: String = "Linux 根目录",
)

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
    private val userSkillsPath: () -> String? = { null },
    private val includeLinuxExecutionPaths: Boolean = true,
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

    /** 固定校验涵盖会话专属位置和资料页去重后的原始挂载 ID，且不访问 Git 或磁盘。 */
    fun observePinnableLocationIds(): Flow<Set<String>> =
        combine(sessions, workspaces, linuxReady, mountSnapshot) { rows, registered, linux, attached ->
            val visible = rows.filterNot(::isSystemSession)
            val sessionIds = visible.mapTo(hashSetOf()) { it.id }
            buildSet {
                addAll(listOf("kb", "sessions", "skills:user"))
                if (linux) addAll(listOf("linux:home", "linux:root"))
                visible.forEach { session ->
                    add("session:${session.id}")
                    if (session.worktreeDirectory != null) add("workspace:${BranchWorktreeWorkspaceResolver.ID_PREFIX}${session.id}")
                }
                registered.filter { it.kind in PINNABLE_WORKSPACES && !isUnboundWorkspacePath(it.location) }.forEach { add("workspace:${it.id}") }
                attached.filter { mount ->
                    if (ExternalMountPaths.isLibraryScope(mount.sessionId)) ExternalMountPaths.isAttachableLibrarySource(mount.sourceType)
                    else mount.sessionId in sessionIds && mount.sourceType in SESSION_MOUNT_SOURCES &&
                        mount.alias != ExternalMountPaths.SKILLS_ALIAS
                }.forEach { add("external:${it.id}") }
            }
        }.distinctUntilChanged()

    private data class LibrarySnapshot(
        val rows: List<SessionEntity>,
        val registered: List<WorkspaceEntity>,
        val linux: Boolean,
        val attached: List<ExternalMount>,
        val agentWorkspaceIds: List<String> = emptyList(),
    )

    private suspend fun libraryLocations(snapshot: LibrarySnapshot, git: Boolean): List<FileLocation> {
        val (rows, registered, linux, attached, agentWsIds) = snapshot
        return withContext(Dispatchers.IO) {
            val visibleSessions = rows.filterNot(::isSystemSession)
            val result = mutableListOf(libraryLocation(), sessionsLocation(), skillsLocation())
            val worktreeIds = mutableSetOf<String>()
            val sessionByWorkspace = visibleSessions.filter { it.workspaceId != null && it.worktreeDirectory == null }.groupBy { it.workspaceId }
            val sessionRefsByWorkspace = rows.mapNotNull { it.workspaceId }.groupingBy { it }.eachCount()
            val agentRefsByWorkspace = agentWsIds.groupingBy { it }.eachCount()
            registered.filter { it.kind in setOf(WorkspaceEntity.KIND_PROJECT, WorkspaceEntity.KIND_SHARED) && !isUnboundWorkspacePath(it.location) }.forEach { workspace ->
                val directory = resolveWorkspace(workspace.id) as? SessionWorkspace.Directory
                result += workspaceLocation(
                    workspace = workspace,
                    sessionId = sessionByWorkspace[workspace.id]?.firstOrNull()?.id,
                    linux = linux,
                    directory = directory,
                    git = git,
                    referenceSessions = sessionRefsByWorkspace[workspace.id] ?: 0,
                    referenceAgents = agentRefsByWorkspace[workspace.id] ?: 0,
                )
            }
            visibleSessions.filter { it.worktreeDirectory != null }.forEach { session ->
                val resolved = resolveSession(session.id)
                val directory = resolved as? SessionWorkspace.Directory
                if (directory?.kind == BranchWorktreeWorkspaceResolver.KIND && worktreeIds.add(directory.workspace.id)) {
                    result += workspaceLocation(directory.workspace, session.id, linux, directory, git)
                }
            }
            if (linux) result += listOf(linuxLocation(), linuxLocation(root = true))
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
    override suspend fun currentSessionLocations(sessionId: String): List<FileLocation> {
        val session = sessions.first().firstOrNull { it.id == sessionId } ?: return emptyList()
        return sessionLocations(SessionLocationInputs(session), linuxReady.first(), emptyList(), git = false)
    }

    override fun observeSessionLocations(sessionId: String): Flow<List<FileLocation>> =
        // 会话表任何一行的写入（含其它会话的时间戳）都会让 Room 重新发值；只按本会话决定位置的字段去重，
        // 否则频繁写入会不断取消尚未算完的位置，面板一直停在“此位置暂不可用”。
        combine(sessions.map { rows -> rows.firstOrNull { it.id == sessionId }?.let(::SessionLocationInputs) }.distinctUntilChanged(),
            linuxReady, mounts(sessionId), gitRefresh) { inputs, linux, attached, _ ->
            Triple(inputs, linux, attached)
        }.onStart { invalidateGitStatus() }.transformLatest { (inputs, linux, attached) ->
            emit(sessionLocations(inputs, linux, attached, git = false))
            emit(sessionLocations(inputs, linux, attached, git = true))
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
        inputs: SessionLocationInputs?, linux: Boolean, attached: List<ExternalMount>, git: Boolean,
    ): List<FileLocation> = withContext(Dispatchers.IO) {
        val session = inputs?.session?.takeUnless(::isSystemSession) ?: return@withContext emptyList()
        val current = when (val workspace = resolveSession(session.id)) {
            SessionWorkspace.Private -> listOf(sessionLocation(session, linux, git))
            is SessionWorkspace.Directory -> buildList {
                if (!isUnboundWorkspacePath(workspace.workspace.location)) {
                    add(workspaceLocation(workspace.workspace, session.id, linux, workspace, git))
                }
                add(sessionLocation(session, linux, git, secondary = true))
            }
            is SessionWorkspace.Unavailable -> listOf(sessionLocation(session, linux, git, secondary = true))
        }
        current + attached.filter { it.sourceType in SESSION_MOUNT_SOURCES }.distinctBy { it.id }.map(::externalLocation)
    }

    override fun observeLinuxHome(): Flow<FileLocation?> = linuxReady.map { if (it) linuxLocation() else null }

    internal fun libraryLocation() = FileLocation(
        "kb", FileLocationKind.KNOWLEDGE_BASE, titles.library, WRITABLE.copy(supportsArchiveToKnowledge = false),
        rootUri = resourceUri(ResourceScheme.KNOWLEDGE, "global"), traits = KNOWLEDGE_TRAITS,
    )

    internal fun sessionsLocation() = FileLocation(
        "sessions", FileLocationKind.SESSION_WORKSPACE, titles.sessions, READ_ONLY,
        rootUri = resourceUri(ResourceScheme.SESSION, "catalog"),
        traits = ResourceTraits(ResourceBackupDomain.SESSIONS, AiIndexPolicy.NONE, ResourceLifetime.INDEPENDENT, PosixMapping.LOGICAL_ONLY),
    )

    private fun skillsLocation(): FileLocation {
        val path = userSkillsPath()
        return FileLocation(
            "skills:user", FileLocationKind.USER_SKILLS, titles.skills,
            READ_ONLY.copy(supportsArchiveToKnowledge = true),
            storageKind = FileLocationStorageKind.USER_SKILLS, displayPath = path,
            rootUri = resourceUri(ResourceScheme.SKILLS, "user"),
            traits = ResourceTraits(ResourceBackupDomain.CORE, AiIndexPolicy.NONE, ResourceLifetime.INDEPENDENT, PosixMapping.HOST_AND_LINUX_BIND),
            builtinExecutionPath = path, linuxExecutionPath = LinuxSessionPaths.SKILLS_ROOT.takeIf { includeLinuxExecutionPaths },
        )
    }

    internal suspend fun sessionLocation(
        session: SessionEntity,
        linux: Boolean,
        git: Boolean = true,
        secondary: Boolean = session.workspaceId != null || session.worktreeDirectory != null,
    ): FileLocation {
        val key = "session:${session.id}"
        val directory = resolveSessionDirectory(session.id)
        val summary = if (secondary) {
            // 现有会话 Git 入口固定解析主工作区。
            null
        } else if (!git) {
            knownGitSummary[key] ?: (cachedGitStatus(session.id) as? GitInspectResult.Success<GitStatus>)?.value
                ?.let(LocationGitSummary::fromStatus)
        } else {
            val cached = (cachedGitStatus(session.id) as? GitInspectResult.Success<GitStatus>)?.value
            resolveLocationGitSummary(directory, cached)
                .also { if (it == null) knownGitSummary.remove(key) else knownGitSummary[key] = it }
        }
        return FileLocation(
            "session:${session.id}", FileLocationKind.SESSION_WORKSPACE, session.title,
            WRITABLE.copy(git = summary != null, terminal = linux && !secondary),
            sessionId = session.id, gitBranch = summary?.branch,
            gitChangeCount = summary?.changeCount,
            gitDetached = summary?.detached == true, gitHeadShortSha = summary?.headShortSha,
            rootUri = resourceUri(ResourceScheme.SESSION, session.id), traits = SESSION_TRAITS,
            builtinExecutionPath = directory?.absolutePath,
            linuxExecutionPath = (if (secondary) LinuxSessionPaths.PRIVATE_ROOT else LinuxSessionPaths.WORKSPACE_ROOT)
                .takeIf { includeLinuxExecutionPaths },
            isSecondarySessionPrivate = secondary,
        )
    }

    internal fun linuxLocation(root: Boolean = false) = FileLocation(
        id = if (root) "linux:root" else "linux:home",
        kind = FileLocationKind.LINUX_HOME,
        title = if (root) titles.linuxRoot else titles.linux,
        capabilities = if (root) READ_ONLY.copy(supportsRootToggle = true, supportsArchiveToKnowledge = true)
            else WRITABLE.copy(terminal = true, supportsRootToggle = true, supportsStartSession = true),
        storageKind = FileLocationStorageKind.LINUX_HOME,
        displayPath = if (root) "/" else linuxHomePath(),
        rootUri = linuxResourceUri(if (root) "/" else "/root"), traits = LINUX_TRAITS,
        linuxExecutionPath = (if (root) "/" else "/root").takeIf { includeLinuxExecutionPaths },
    )

    private suspend fun workspaceLocation(
        workspace: WorkspaceEntity,
        sessionId: String?,
        linux: Boolean,
        directory: SessionWorkspace.Directory?,
        git: Boolean = true,
        referenceSessions: Int = 0,
        referenceAgents: Int = 0,
    ): FileLocation {
        val available = directory != null
        val key = "workspace:${workspace.id}"
        val summary = when {
            directory == null -> null
            // 快速通道沿用上次读到的 Git 摘要，会话列表刷新时分支名不会闪烁消失。
            !git -> knownGitSummary[key] ?:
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
            else -> projectStorageKind(workspace.location)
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
        val linuxWorkspace = workspace.kind == WorkspaceEntity.KIND_LINUX_HOME
        val linuxDirectory = when {
            isBranch -> workspace.location
            linuxWorkspace -> LinuxWorkspaceLocation.parse(workspace.location)?.directory
            else -> LinuxSessionPaths.WORKSPACE_ROOT
        }
        val resource = if (linuxWorkspace && linuxDirectory == null) linuxResourceUri() else workspace.resourceUri()
        val traits = if (linuxWorkspace) LINUX_TRAITS else ResourceTraits(
            ResourceBackupDomain.WORKSPACE_FILES.takeIf { workspace.kind == WorkspaceEntity.KIND_PROJECT },
            AiIndexPolicy.NONE,
            if (isBranch) ResourceLifetime.SESSION_OWNED else ResourceLifetime.INDEPENDENT,
            PosixMapping.HOST_AND_LINUX_BIND,
        )
        return FileLocation(
            id = "workspace:${workspace.id}",
            kind = if (isBranch) FileLocationKind.BRANCH_WORKTREE else FileLocationKind.PROJECT,
            title = workspace.displayName,
            capabilities = FileLocationCapabilities(writable = available, deletable = available, archive = available,
                git = summary != null, terminal = available && linux && sessionId != null,
                editable = available, supportsStartSession = available && !isBranch,
                supportsArchiveToKnowledge = available),
            gitBranch = summary?.branch,
            gitChangeCount = summary?.changeCount,
            gitDetached = summary?.detached == true,
            gitHeadShortSha = summary?.headShortSha,
            accessLost = !available && workspace.kind == WorkspaceEntity.KIND_SHARED,
            storageKind = storageKind,
            workspaceId = if (isBranch) null else workspace.id,
            storageName = storageName,
            displayPath = displayPath,
            referenceSessions = referenceSessions,
            referenceAgents = referenceAgents,
            rootUri = resource,
            traits = traits,
            builtinExecutionPath = displayPath.takeIf { available && !isBranch && !linuxWorkspace },
            linuxExecutionPath = linuxDirectory.takeIf { available && includeLinuxExecutionPaths },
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
        val realPath = if (lost) null else mount.realExecutionPath()
        val knowledge = mount.isKnowledgeBaseSource
        val library = ExternalMountPaths.isLibraryScope(mount.sessionId)
        val mapping = if (mount.sourceType == "real_path" && mount.commandAccessible) PosixMapping.HOST_AND_LINUX_BIND
            else PosixMapping.LEGACY_LOGICAL_ROUTE
        return FileLocation(
            id = "external:${mount.id}",
            kind = if (remote) FileLocationKind.SFTP_REMOTE else FileLocationKind.EXTERNAL_FOLDER,
            title = mount.alias,
            capabilities = FileLocationCapabilities(
                writable = writable, deletable = writable, archive = writable, editable = writable,
                supportsAttachToSession = !lost && !knowledge && library,
                supportsArchiveToKnowledge = !lost && !knowledge,
            ),
            accessLost = lost,
            storageKind = if (remote) FileLocationStorageKind.SFTP_REMOTE else FileLocationStorageKind.EXTERNAL_MOUNT,
            mountId = mount.id,
            storageName = storageName,
            displayPath = if (remote) spec?.rootPath else mount.sourceId,
            remoteHostAlias = spec?.hostAlias,
            remoteRootPath = spec?.rootPath,
            remoteReadOnly = remote && mount.readOnly,
            remoteOnline = if (remote && (lost || mount.unavailableReason != null)) false else null,
            rootUri = mount.resourceUri(),
            traits = if (knowledge) KNOWLEDGE_TRAITS.copy(posixMapping = mapping) else
                ResourceTraits(null, AiIndexPolicy.NONE, ResourceLifetime.INDEPENDENT, mapping),
            builtinExecutionPath = realPath,
            linuxExecutionPath = realPath?.takeIf { includeLinuxExecutionPaths && !library }?.let { ExternalMountPaths.virtualPath(mount, "/") },
        )
    }

    companion object {
        private val PINNABLE_WORKSPACES = setOf(
            WorkspaceEntity.KIND_PROJECT, WorkspaceEntity.KIND_SHARED, WorkspaceEntity.KIND_LINUX_HOME, "branch_shared",
        )
        private val SESSION_MOUNT_SOURCES = setOf(
            "saf_tree", "real_path", ExternalMountPaths.SFTP_REMOTE_SOURCE, ExternalMountPaths.WORKSPACE_SOURCE,
            ExternalMountPaths.KNOWLEDGE_BASE_SOURCE, ExternalMountPaths.KNOWLEDGE_BASE_RW_SOURCE,
        )
        private val WRITABLE = FileLocationCapabilities(
            writable = true, deletable = true, archive = true, editable = true, supportsArchiveToKnowledge = true,
        )
        private val READ_ONLY = FileLocationCapabilities(writable = false, deletable = false, archive = false)
        private val KNOWLEDGE_TRAITS = ResourceTraits(
            ResourceBackupDomain.KNOWLEDGE, AiIndexPolicy.KNOWLEDGE_MANAGED, ResourceLifetime.INDEPENDENT, PosixMapping.LOGICAL_ONLY,
        )
        private val SESSION_TRAITS = ResourceTraits(
            ResourceBackupDomain.WORKSPACE_FILES, AiIndexPolicy.SESSION_SCOPED, ResourceLifetime.SESSION_OWNED, PosixMapping.HOST_AND_LINUX_BIND,
        )
        private val LINUX_TRAITS = ResourceTraits(
            null, AiIndexPolicy.NONE, ResourceLifetime.ENVIRONMENT_OWNED, PosixMapping.LINUX_ENVIRONMENT,
        )
    }
}

internal fun hasPrivateSessionRoot(session: SessionEntity) =
    !isSystemSession(session) && !session.workspaceRootUuid.isNullOrBlank()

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
