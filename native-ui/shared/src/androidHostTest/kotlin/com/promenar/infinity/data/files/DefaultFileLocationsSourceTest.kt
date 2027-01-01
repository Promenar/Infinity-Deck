package com.promenar.infinity.data.files

import com.promenar.infinity.data.git.GitChangeGroup
import com.promenar.infinity.data.git.GitChangeKind
import com.promenar.infinity.data.git.GitChangeList
import com.promenar.infinity.data.git.GitFileChange
import com.promenar.infinity.data.git.GitInspectError
import com.promenar.infinity.data.git.GitInspectResult
import com.promenar.infinity.data.git.GitStatus
import com.promenar.infinity.data.local.db.entity.SessionEntity
import com.promenar.infinity.data.local.db.entity.WorkspaceEntity
import com.promenar.infinity.data.workspace.SessionWorkspace
import com.promenar.infinity.data.storage.ExternalMountPaths
import com.promenar.infinity.domain.storage.ExternalMount
import java.io.File
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.launch
import kotlinx.coroutines.delay
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class DefaultFileLocationsSourceTest {
    @get:Rule val temp = TemporaryFolder()
    @Test fun `桌面位置过滤旧占位并标记不可达的共享目录`() = runBlocking {
        val lost = WorkspaceEntity("lost", WorkspaceEntity.KIND_SHARED, "共享", "/not-available", 1)
        val placeholder = lost.copy(id = "placeholder", location = "/.infinity-unbound-remote/legacy")
        val source = DefaultFileLocationsSource(
            sessions = flowOf(listOf(SessionEntity("s", "a", createdAt = 1, updatedAt = 1))),
            workspaces = flowOf(listOf(lost, placeholder)),
            linuxReady = flowOf(false),
            mounts = { flowOf(emptyList()) },
            resolveSession = { SessionWorkspace.Private },
            resolveWorkspace = { SessionWorkspace.Unavailable(it, lost, "目录不可用") },
            mountAvailable = { false },
            gitStatus = { GitInspectResult.Failure(GitInspectError.NotRepository) },
            workspaceGitStatus = { GitInspectResult.Failure(GitInspectError.NotRepository) },
            titles = LocationTitles("资料", "会话", "Linux"),
            includeLinuxExecutionPaths = false,
        )
        val locations = source.observeLibraryLocations().first().associateBy { it.id }
        assertTrue(locations.getValue("workspace:lost").accessLost)
        assertFalse("workspace:placeholder" in locations)
        assertFalse("workspace:placeholder" in source.observePinnableLocationIds().first())
        assertNull(locations.getValue("skills:user").linuxExecutionPath)
        assertNull(source.observeSessionLocations("s").first().single().linuxExecutionPath)
    }

    @Test fun `存储空间挂载优先于同源会话引用且保留其他会话位置`() = runBlocking {
        val library = ExternalMount("lib", "docs", "real_path", "/fictional/docs", ExternalMountPaths.LIBRARY_SCOPE, 1)
        val reference = library.copy(id = "ref", sessionId = "session")
        val other = reference.copy(id = "other", sourceId = "/fictional/other")
        val locations = DefaultFileLocationsSource(
            sessions = flowOf(listOf(SessionEntity("session", "agent", createdAt = 1, updatedAt = 1))),
            workspaces = flowOf(emptyList()), linuxReady = flowOf(false),
            mounts = { flowOf(if (it == ExternalMountPaths.LIBRARY_SCOPE) listOf(library) else listOf(reference, other)) },
            resolveSession = { SessionWorkspace.Private }, resolveWorkspace = { SessionWorkspace.Private },
            mountAvailable = { true }, gitStatus = { GitInspectResult.Failure(GitInspectError.NotRepository) },
            workspaceGitStatus = { GitInspectResult.Failure(GitInspectError.NotRepository) },
            titles = LocationTitles("资料", "会话", "Linux"),
        )
        assertEquals(
            setOf("kb", "sessions", "skills:user", "session:session", "external:lib", "external:ref", "external:other"),
            locations.observePinnableLocationIds().first(),
        )
        assertEquals(setOf("kb", "sessions", "skills:user", "external:lib", "external:other"), locations.observeLibraryLocations().first().map { it.id }.toSet())
        assertEquals(setOf("session:session", "external:ref", "external:other"), locations.observeSessionLocations("session").first().map { it.id }.toSet())
    }
    @Test fun `库位置发布技能 Linux 双根和独立 SFTP 类型`() = runBlocking {
        val remote = ExternalMount(
            "remote", "远程", "sftp_remote",
            com.promenar.infinity.domain.storage.SftpRemoteMountSpec.encode(
                com.promenar.infinity.domain.storage.SftpRemoteMountSpec("demo", "/srv/files"),
            ), ExternalMountPaths.LIBRARY_SCOPE, 1, readOnly = true,
        )
        val source = DefaultFileLocationsSource(
            sessions = flowOf(emptyList()), workspaces = flowOf(emptyList()), linuxReady = flowOf(true),
            mounts = { flowOf(listOf(remote)) }, resolveSession = { SessionWorkspace.Private },
            resolveWorkspace = { SessionWorkspace.Private }, mountAvailable = { true },
            gitStatus = { GitInspectResult.Failure(GitInspectError.NotRepository) },
            workspaceGitStatus = { GitInspectResult.Failure(GitInspectError.NotRepository) },
            titles = LocationTitles("资料", "会话", "Linux"),
            userSkillsPath = { "/fixture/agent_skills" },
        )
        val locations = source.observeLibraryLocations().first().associateBy { it.id }
        val skills = locations.getValue("skills:user")
        assertEquals(com.promenar.infinity.domain.files.FileLocationKind.USER_SKILLS, skills.kind)
        assertEquals(com.promenar.infinity.domain.files.ResourceBackupDomain.CORE, skills.traits?.backupDomain)
        assertEquals("/fixture/agent_skills", skills.builtinExecutionPath)
        assertEquals("/mnt/skills", skills.linuxExecutionPath)
        assertFalse(skills.capabilities.writable)
        assertFalse(skills.capabilities.editable)
        val home = locations.getValue("linux:home")
        val root = locations.getValue("linux:root")
        assertEquals(home.rootUri?.identity, root.rootUri?.identity)
        assertEquals("/root", home.rootUri?.path?.displayPath)
        assertEquals("/", root.rootUri?.path?.displayPath)
        assertTrue(home.capabilities.supportsRootToggle)
        assertTrue(root.capabilities.supportsRootToggle)
        val sftp = locations.getValue("external:remote")
        assertEquals(com.promenar.infinity.domain.files.FileLocationKind.SFTP_REMOTE, sftp.kind)
        assertEquals(com.promenar.infinity.domain.files.FileLocationStorageKind.SFTP_REMOTE, sftp.storageKind)
        assertEquals(com.promenar.infinity.domain.files.ResourceScheme.SFTP, sftp.rootUri?.identity?.scheme)
        assertNull(sftp.builtinExecutionPath)
        assertNull(sftp.linuxExecutionPath)
        assertTrue(sftp.capabilities.supportsAttachToSession)
    }

    @Test fun `重新打开时先发出共享缓存且不自动失效既有Git缓存`() = runBlocking {
        val workspace = WorkspaceEntity("project", WorkspaceEntity.KIND_PROJECT, "项目", "project", 1)
        val directory = SessionWorkspace.Directory(workspace, File("/fictional/project"))
        var invalidations = 0
        val locations = DefaultFileLocationsSource(
            sessions = flowOf(emptyList()), workspaces = flowOf(listOf(workspace)), linuxReady = flowOf(false),
            mounts = { flowOf(emptyList()) }, resolveSession = { SessionWorkspace.Private },
            resolveWorkspace = { directory }, mountAvailable = { true },
            gitStatus = { awaitCancellation() }, workspaceGitStatus = { awaitCancellation() },
            titles = LocationTitles("资料", "会话", "Linux"),
            cachedWorkspaceGitStatus = { GitInspectResult.Success(status("cached")) },
            invalidateGitStatus = { invalidations++ },
        )
        assertEquals(emptyList<com.promenar.infinity.domain.files.FileLocation>(), locations.currentSessionLocations("missing"))
        assertEquals(0, invalidations)
        val first = withTimeout(5_000) { locations.observeLibraryLocations().first() }
        assertEquals("cached", first.last().gitBranch)
        assertEquals(0, invalidations)
    }

    @Test fun `手动刷新位置时先使共享 Git 缓存失效`() {
        var invalidations = 0
        val locations = DefaultFileLocationsSource(
            sessions = flowOf(emptyList()), workspaces = flowOf(emptyList()), linuxReady = flowOf(false),
            mounts = { flowOf(emptyList()) }, resolveSession = { SessionWorkspace.Private },
            resolveWorkspace = { SessionWorkspace.Private }, mountAvailable = { true },
            gitStatus = { GitInspectResult.Failure(GitInspectError.NotRepository) },
            workspaceGitStatus = { GitInspectResult.Failure(GitInspectError.NotRepository) },
            titles = LocationTitles("资料", "会话", "Linux"), invalidateGitStatus = { invalidations++ },
        )
        locations.refreshGitStatus()
        assertEquals(1, invalidations)
    }

    @Test fun `未绑定会话的项目读取现有 Git 状态`() = runBlocking {
        val repoDir = temp.newFolder("unbound-project").apply {
            File(this, ".git").mkdirs()
            File(this, ".git/HEAD").writeText("ref: refs/heads/main\n")
        }
        val workspace = WorkspaceEntity("project", WorkspaceEntity.KIND_PROJECT, "项目", "project", 1)
        val directory = SessionWorkspace.Directory(workspace, repoDir)
        val fullGitCalls = AtomicInteger()
        val locations = DefaultFileLocationsSource(
            sessions = flowOf(emptyList()), workspaces = flowOf(listOf(workspace)), linuxReady = flowOf(false),
            mounts = { flowOf(emptyList()) }, resolveSession = { SessionWorkspace.Private },
            resolveWorkspace = { directory }, mountAvailable = { true },
            gitStatus = { fullGitCalls.incrementAndGet(); GitInspectResult.Failure(GitInspectError.NotRepository) },
            workspaceGitStatus = { fullGitCalls.incrementAndGet(); GitInspectResult.Failure(GitInspectError.NotRepository) },
            titles = LocationTitles("资料", "会话", "Linux"),
        )
        val items = locations.observeLibraryLocations().first { it.last().gitBranch != null }
        assertEquals(listOf("kb", "sessions", "skills:user", "workspace:project"), items.map { it.id })
        assertTrue(items.last().capabilities.git)
        assertFalse(items.last().capabilities.terminal)
        assertEquals("main", items.last().gitBranch)
        assertNull(items.last().gitChangeCount)
        assertEquals(0, fullGitCalls.get())
    }

    @Test fun `Git 状态未返回时位置列表先行发出`() = runBlocking {
        val workspace = WorkspaceEntity("project", WorkspaceEntity.KIND_PROJECT, "项目", "project", 1)
        val directory = SessionWorkspace.Directory(workspace, File("/fictional/project"))
        val locations = DefaultFileLocationsSource(
            sessions = flowOf(emptyList()), workspaces = flowOf(listOf(workspace)), linuxReady = flowOf(false),
            mounts = { flowOf(emptyList()) }, resolveSession = { SessionWorkspace.Private },
            resolveWorkspace = { directory }, mountAvailable = { true },
            gitStatus = { awaitCancellation() }, workspaceGitStatus = { awaitCancellation() },
            titles = LocationTitles("资料", "会话", "Linux"),
        )
        val items = withTimeout(5_000) { locations.observeLibraryLocations().first() }
        assertEquals(listOf("kb", "sessions", "skills:user", "workspace:project"), items.map { it.id })
        assertTrue(items.last().capabilities.writable)
        assertEquals(null, items.last().gitBranch)
    }

    @Test fun `会话位置在 Git 状态返回前先行发出`() = runBlocking {
        val workspace = WorkspaceEntity("project", WorkspaceEntity.KIND_PROJECT, "项目", "project", 1)
        val directory = SessionWorkspace.Directory(workspace, File("/fictional/project"))
        val sessions = listOf(
            SessionEntity("bound", "agent", title = "绑定项目", createdAt = 1, updatedAt = 1),
            SessionEntity("private", "agent", title = "专用空间", createdAt = 1, updatedAt = 1),
        )
        val locations = DefaultFileLocationsSource(
            sessions = flowOf(sessions), workspaces = flowOf(listOf(workspace)), linuxReady = flowOf(false),
            mounts = { flowOf(emptyList()) },
            resolveSession = { id -> if (id == "bound") directory else SessionWorkspace.Private },
            resolveWorkspace = { directory }, mountAvailable = { true },
            gitStatus = { awaitCancellation() }, workspaceGitStatus = { awaitCancellation() },
            titles = LocationTitles("资料", "会话", "Linux"),
        )
        val bound = withTimeout(5_000) { locations.observeSessionLocations("bound").first() }
        assertEquals(listOf("workspace:project", "session:bound"), bound.map { it.id })
        assertTrue(bound.first().capabilities.writable)
        assertTrue(bound.last().isSecondarySessionPrivate)
        assertEquals("/home/session", bound.last().linuxExecutionPath)
        val private = withTimeout(5_000) { locations.observeSessionLocations("private").first() }
        assertEquals(listOf("session:private"), private.map { it.id })
        assertFalse(private.single().capabilities.git)
    }

    @Test fun `会话表持续写入其它字段时位置仍能发出`() = runBlocking {
        // 会话表每 5ms 写一次时间戳，位置的快速通道读缓存要 50ms：只按影响位置的字段去重才不会被反复取消。
        val writes = kotlinx.coroutines.flow.flow {
            var tick = 1L
            while (true) {
                emit(listOf(SessionEntity("private", "agent", title = "专用空间", createdAt = 1, updatedAt = tick++)))
                delay(5)
            }
        }
        val locations = DefaultFileLocationsSource(
            sessions = writes, workspaces = flowOf(emptyList()), linuxReady = flowOf(true),
            mounts = { flowOf(emptyList()) }, resolveSession = { SessionWorkspace.Private },
            resolveWorkspace = { SessionWorkspace.Private }, mountAvailable = { true },
            gitStatus = { awaitCancellation() }, workspaceGitStatus = { awaitCancellation() },
            titles = LocationTitles("资料", "会话", "Linux"),
            cachedGitStatus = { delay(50); null },
        )
        val items = withTimeout(5_000) { locations.observeSessionLocations("private").first() }
        assertEquals(listOf("session:private"), items.map { it.id })
    }

    @Test fun `刷新 Git 状态后位置补发新分支`() = runBlocking {
        val repoDir = temp.newFolder("refresh-project").apply {
            File(this, ".git").mkdirs()
            File(this, ".git/HEAD").writeText("ref: refs/heads/main\n")
        }
        val workspace = WorkspaceEntity("project", WorkspaceEntity.KIND_PROJECT, "项目", "project", 1)
        val directory = SessionWorkspace.Directory(workspace, repoDir)
        val fullGitCalls = AtomicInteger()
        val locations = DefaultFileLocationsSource(
            sessions = flowOf(listOf(SessionEntity("bound", "agent", createdAt = 1, updatedAt = 1))),
            workspaces = flowOf(listOf(workspace)), linuxReady = flowOf(false),
            mounts = { flowOf(emptyList()) }, resolveSession = { directory },
            resolveWorkspace = { directory }, mountAvailable = { true },
            gitStatus = { fullGitCalls.incrementAndGet(); GitInspectResult.Failure(GitInspectError.NotRepository) },
            workspaceGitStatus = { fullGitCalls.incrementAndGet(); GitInspectResult.Failure(GitInspectError.NotRepository) },
            titles = LocationTitles("资料", "会话", "Linux"),
        )
        val seen = java.util.concurrent.CopyOnWriteArrayList<String?>()
        val job = launch(Dispatchers.Default) {
            locations.observeSessionLocations("bound").collect { seen += it.firstOrNull()?.gitBranch }
        }
        withTimeout(5_000) { while ("main" !in seen) delay(10) }
        File(repoDir, ".git/HEAD").writeText("ref: refs/heads/feature\n")
        locations.refreshGitStatus()
        withTimeout(5_000) { while ("feature" !in seen) delay(10) }
        job.cancel()
        assertEquals(0, fullGitCalls.get())
    }

    @Test fun `游离 HEAD 位置带短提交号`() = runBlocking {
        val repoDir = temp.newFolder("detached-project").apply {
            File(this, ".git").mkdirs()
            File(this, ".git/HEAD").writeText("0123456789abcdef0123456789abcdef01234567\n")
        }
        val workspace = WorkspaceEntity("project", WorkspaceEntity.KIND_PROJECT, "项目", "project", 1)
        val directory = SessionWorkspace.Directory(workspace, repoDir)
        val fullGitCalls = AtomicInteger()
        val locations = DefaultFileLocationsSource(
            sessions = flowOf(listOf(SessionEntity("bound", "agent", createdAt = 1, updatedAt = 1))),
            workspaces = flowOf(listOf(workspace)), linuxReady = flowOf(false),
            mounts = { flowOf(emptyList()) }, resolveSession = { directory },
            resolveWorkspace = { directory }, mountAvailable = { true },
            gitStatus = { fullGitCalls.incrementAndGet(); GitInspectResult.Failure(GitInspectError.NotRepository) },
            workspaceGitStatus = { fullGitCalls.incrementAndGet(); GitInspectResult.Failure(GitInspectError.NotRepository) },
            titles = LocationTitles("资料", "会话", "Linux"),
        )
        val item = withTimeout(5_000) {
            locations.observeSessionLocations("bound").first { values ->
                values.any { it.id == "workspace:project" && it.capabilities.git }
            }
        }.single { it.id == "workspace:project" }
        assertTrue(item.gitDetached)
        assertEquals("0123456", item.gitHeadShortSha)
        assertEquals(null, item.gitBranch)
        assertEquals(0, fullGitCalls.get())
    }

    @Test fun `缓存命中时同时展示分支与变更数且分支切换后以最新HEAD为准`() = runBlocking {
        val repoDir = temp.newFolder("cached-project").apply {
            File(this, ".git").mkdirs()
            File(this, ".git/HEAD").writeText("ref: refs/heads/main\n")
        }
        val workspace = WorkspaceEntity("project", WorkspaceEntity.KIND_PROJECT, "项目", "project", 1)
        val directory = SessionWorkspace.Directory(workspace, repoDir)
        val fullGitCalls = AtomicInteger()
        val cachedStatus = status("main").copy(
            unstaged = GitChangeList(listOf(GitFileChange("README.md", GitChangeKind.MODIFIED))),
        )
        val locations = DefaultFileLocationsSource(
            sessions = flowOf(emptyList()), workspaces = flowOf(listOf(workspace)), linuxReady = flowOf(false),
            mounts = { flowOf(emptyList()) }, resolveSession = { SessionWorkspace.Private },
            resolveWorkspace = { directory }, mountAvailable = { true },
            gitStatus = { fullGitCalls.incrementAndGet(); awaitCancellation() },
            workspaceGitStatus = { fullGitCalls.incrementAndGet(); awaitCancellation() },
            cachedWorkspaceGitStatus = { GitInspectResult.Success(cachedStatus) },
            titles = LocationTitles("资料", "会话", "Linux"),
        )
        val first = withTimeout(5_000) { locations.observeLibraryLocations().first() }.last()
        assertTrue(first.capabilities.git)
        assertEquals("main", first.gitBranch)
        assertEquals(1, first.gitChangeCount)

        // 磁盘切到新分支后刷新：展示最新分支名且不再复用旧分支变更数。
        File(repoDir, ".git/HEAD").writeText("ref: refs/heads/dev\n")
        locations.refreshGitStatus()
        val updated = withTimeout(5_000) { locations.observeLibraryLocations().first { it.last().gitBranch == "dev" } }.last()
        assertTrue(updated.capabilities.git)
        assertEquals("dev", updated.gitBranch)
        assertNull(updated.gitChangeCount)
        assertEquals(0, fullGitCalls.get())
    }

    @Test fun `worktree指针文件由纯Kotlin读取分支且不派生完整Git检查`() = runBlocking {
        val backing = temp.newFolder("worktree-backing", "worktrees", "wt-a").apply {
            File(this, "HEAD").writeText("ref: refs/heads/wt/feature\n")
        }
        val wtDir = temp.newFolder("worktree-dir").apply {
            File(this, ".git").writeText("gitdir: ${backing.absolutePath}\n")
        }
        val workspace = WorkspaceEntity("wt", WorkspaceEntity.KIND_PROJECT, "分支目录", "wt", 1)
        val directory = SessionWorkspace.Directory(workspace, wtDir)
        val fullGitCalls = AtomicInteger()
        val locations = DefaultFileLocationsSource(
            sessions = flowOf(emptyList()), workspaces = flowOf(listOf(workspace)), linuxReady = flowOf(false),
            mounts = { flowOf(emptyList()) }, resolveSession = { SessionWorkspace.Private },
            resolveWorkspace = { directory }, mountAvailable = { true },
            gitStatus = { fullGitCalls.incrementAndGet(); awaitCancellation() },
            workspaceGitStatus = { fullGitCalls.incrementAndGet(); awaitCancellation() },
            titles = LocationTitles("资料", "会话", "Linux"),
        )
        val item = withTimeout(5_000) { locations.observeLibraryLocations().first { it.last().capabilities.git } }.last()
        assertEquals("wt/feature", item.gitBranch)
        assertFalse(item.gitDetached)
        assertEquals(0, fullGitCalls.get())
    }

    @Test fun `置顶校验只取位置 ID 不读取 Git 状态`() = runBlocking {
        val workspace = WorkspaceEntity("project", WorkspaceEntity.KIND_PROJECT, "项目", "project", 1)
        val directory = SessionWorkspace.Directory(workspace, File("/fictional/project"))
        val gitCalls = java.util.concurrent.atomic.AtomicInteger()
        val locations = DefaultFileLocationsSource(
            sessions = flowOf(emptyList()), workspaces = flowOf(listOf(workspace)), linuxReady = flowOf(false),
            mounts = { flowOf(emptyList()) }, resolveSession = { SessionWorkspace.Private },
            resolveWorkspace = { directory }, mountAvailable = { true },
            gitStatus = { gitCalls.incrementAndGet(); GitInspectResult.Success(status("main")) },
            workspaceGitStatus = { gitCalls.incrementAndGet(); GitInspectResult.Success(status("main")) },
            titles = LocationTitles("资料", "会话", "Linux"),
        )
        val ids = withTimeout(5_000) { locations.observePinnableLocationIds().first() }
        delay(200)
        assertEquals(setOf("kb", "sessions", "skills:user", "workspace:project"), ids)
        assertEquals(0, gitCalls.get())
    }

    @Test fun `工作区与外部挂载填充完整路径来源分类与引用计数`() = runBlocking {
        val retained = WorkspaceEntity("w-ret", WorkspaceEntity.KIND_PROJECT, "执行测试文件操作", "session-20261115-0002", 1)
        val project = WorkspaceEntity("w-proj", WorkspaceEntity.KIND_PROJECT, "自建项目", "demo", 2)
        val shared = WorkspaceEntity("w-shared", WorkspaceEntity.KIND_SHARED, "Personal-Archive", "/storage/emulated/0/Personal-Archive", 3)
        val mount = ExternalMount("m1", "文档集", "real_path", "/storage/emulated/0/Docs/Work/Specs", ExternalMountPaths.LIBRARY_SCOPE, 4)
        val locations = DefaultFileLocationsSource(
            sessions = flowOf(listOf(SessionEntity("s1", "agent", workspaceId = "w-shared", createdAt = 1, updatedAt = 1))),
            workspaces = flowOf(listOf(retained, project, shared)),
            linuxReady = flowOf(true),
            mounts = { flowOf(if (it == ExternalMountPaths.LIBRARY_SCOPE) listOf(mount) else emptyList()) },
            resolveSession = { SessionWorkspace.Private },
            resolveWorkspace = { id ->
                when (id) {
                    "w-ret" -> SessionWorkspace.Directory(retained, File("/fictional/projects/session-20261115-0002"))
                    "w-proj" -> SessionWorkspace.Directory(project, File("/fictional/projects/demo"))
                    "w-shared" -> SessionWorkspace.Directory(shared, File("/storage/emulated/0/Personal-Archive"))
                    else -> SessionWorkspace.Private
                }
            },
            mountAvailable = { true },
            gitStatus = { GitInspectResult.Failure(GitInspectError.NotRepository) },
            workspaceGitStatus = { GitInspectResult.Failure(GitInspectError.NotRepository) },
            titles = LocationTitles("存储空间", "会话工作区", "Linux 主目录"),
            agentWorkspaceIds = flowOf(listOf("w-shared", "w-proj")),
        )
        val items = withTimeout(5_000) { locations.observeLibraryLocations().first() }.associateBy { it.id }

        val retLoc = items.getValue("workspace:w-ret")
        assertEquals(com.promenar.infinity.domain.files.FileLocationStorageKind.RETAINED_SESSION, retLoc.storageKind)
        assertEquals("w-ret", retLoc.workspaceId)
        assertEquals("session-20261115-0002", retLoc.storageName)
        assertEquals(0, retLoc.referenceSessions)
        assertEquals(0, retLoc.referenceAgents)
        assertTrue(retLoc.displayPath!!.endsWith("/fictional/projects/session-20261115-0002"))

        val projLoc = items.getValue("workspace:w-proj")
        assertEquals(com.promenar.infinity.domain.files.FileLocationStorageKind.APP_PROJECT, projLoc.storageKind)
        assertEquals(1, projLoc.referenceAgents)

        val sharedLoc = items.getValue("workspace:w-shared")
        assertEquals(com.promenar.infinity.domain.files.FileLocationStorageKind.SHARED_STORAGE, sharedLoc.storageKind)
        assertEquals("/Personal-Archive", sharedLoc.storageName)
        assertEquals(1, sharedLoc.referenceSessions)
        assertEquals(1, sharedLoc.referenceAgents)

        val extLoc = items.getValue("external:m1")
        assertEquals(com.promenar.infinity.domain.files.FileLocationStorageKind.EXTERNAL_MOUNT, extLoc.storageKind)
        assertEquals("m1", extLoc.mountId)
        assertEquals("…/Work/Specs", extLoc.storageName)
        assertEquals("/storage/emulated/0/Docs/Work/Specs", extLoc.displayPath)

        val linuxLoc = items.getValue("linux:home")
        assertEquals(com.promenar.infinity.domain.files.FileLocationStorageKind.LINUX_HOME, linuxLoc.storageKind)
        assertEquals("/root", linuxLoc.displayPath)
    }

    private fun status(branch: String?) = GitStatus(branch = branch, detached = false, head = null, unborn = false,
        staged = GitChangeList.Empty, unstaged = GitChangeList.Empty, untracked = GitChangeList.Empty)
}
