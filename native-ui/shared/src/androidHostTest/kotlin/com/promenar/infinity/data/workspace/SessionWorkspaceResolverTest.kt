package com.promenar.infinity.data.workspace

import com.google.common.truth.Truth.assertThat
import com.promenar.infinity.data.local.db.dao.SessionDao
import com.promenar.infinity.data.local.db.dao.WorkspaceDao
import com.promenar.infinity.data.local.db.entity.SessionEntity
import com.promenar.infinity.data.local.db.entity.WorkspaceEntity
import com.promenar.infinity.data.sync.realtime.domain.LocalWorkspaceBindingStore
import com.promenar.infinity.data.sync.realtime.store.SessionLocalWorkspaceBindingEntity
import com.promenar.infinity.domain.storage.ExternalFolderBackend
import com.promenar.infinity.domain.storage.ExternalFolderException
import io.mockk.coEvery
import io.mockk.mockk
import java.io.File
import java.nio.file.Files
import kotlinx.coroutines.async
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Test

class SessionWorkspaceResolverTest {
    private val directory = Files.createTempDirectory("workspace-resolver").toFile()
    private val projects = File(directory, "projects").apply { mkdirs() }
    private val sessions = mutableMapOf<String, SessionEntity>()
    private val records = mutableMapOf<String, WorkspaceEntity>()
    private val sessionDao = mockk<SessionDao> { coEvery { getById(any()) } answers { sessions[firstArg()] } }
    private val workspaceDao = mockk<WorkspaceDao> { coEvery { getById(any()) } answers { records[firstArg()] } }
    private val sharedRoots = mutableListOf<String>()
    private val shared = object : SharedWorkspaceAccess {
        var failure: ExternalFolderException? = null
        override fun root(location: String): File {
            sharedRoots += location
            failure?.let { throw it }
            return File(location)
        }
        override fun backend(root: File): ExternalFolderBackend = mockk()
    }
    private val resolver = SessionWorkspaceResolver(sessionDao, workspaceDao, projects, shared)

    @After fun cleanup() { directory.deleteRecursively() }

    private fun bind(workspaceId: String?) {
        sessions["s"] = SessionEntity("s", "agent", workspaceId = workspaceId, createdAt = 1, updatedAt = 1)
    }

    @Test fun `有效本机绑定优先于受管项目而失效时回退`() = runBlocking<Unit> {
        val external = WorkspaceEntity("local", "shared", "共享", "/storage/emulated/0/Code", 1)
        val project = WorkspaceEntity("project", "project", "项目", "repo", 1)
        records[external.id] = external
        records[project.id] = project
        File(projects, project.location).mkdirs()
        bind(project.id)
        val local = mockk<LocalWorkspaceBindingStore> {
            coEvery { read("s") } returns SessionLocalWorkspaceBindingEntity("s", external.id, external.location, 1)
        }
        val resolver = SessionWorkspaceResolver(sessionDao, workspaceDao, projects, shared, localWorkspaceBindings = local)
        assertThat((resolver.resolve("s") as SessionWorkspace.Directory).workspace.id).isEqualTo(external.id)
        shared.failure = ExternalFolderException("UNAVAILABLE", "共享目录不可达")
        assertThat((resolver.resolve("s") as SessionWorkspace.Directory).workspace.id).isEqualTo(project.id)
        bind(external.id)
        assertThat(resolver.resolve("s")).isInstanceOf(SessionWorkspace.Unavailable::class.java)
    }

    @Test fun `未绑定或会话不存在时使用私有工作区`() = runBlocking<Unit> {
        bind(null)
        assertThat(resolver.resolve("s")).isEqualTo(SessionWorkspace.Private)
        assertThat(resolver.resolve("missing")).isEqualTo(SessionWorkspace.Private)
        assertThat(resolver.resolve(null)).isEqualTo(SessionWorkspace.Private)
        assertThat(SessionWorkspaceResolver.kindOf(SessionWorkspace.Private)).isEqualTo("private")
    }

    @Test fun `项目文件夹解析到私有项目根下的目录`() = runBlocking<Unit> {
        records["p"] = WorkspaceEntity("p", WorkspaceEntity.KIND_PROJECT, "项目", "repo", 1)
        bind("p")
        File(projects, "repo").mkdirs()
        val resolved = resolver.resolve("s") as SessionWorkspace.Directory
        assertThat(resolved.root).isEqualTo(File(projects.canonicalFile, "repo"))
        assertThat(SessionWorkspaceResolver.kindOf(resolved)).isEqualTo("project")
    }

    @Test fun `项目根经过系统符号链接时规范化后仍可用`() = runBlocking<Unit> {
        val linked = File(directory, "linked-files")
        Files.createSymbolicLink(linked.toPath(), directory.toPath())
        records["p"] = WorkspaceEntity("p", WorkspaceEntity.KIND_PROJECT, "项目", "repo", 1)
        bind("p")
        File(projects, "repo").mkdirs()
        val resolved = SessionWorkspaceResolver(sessionDao, workspaceDao, File(linked, "projects"), shared).resolve("s") as SessionWorkspace.Directory
        assertThat(resolved.root).isEqualTo(File(projects.canonicalFile, "repo"))
        assertThat(resolved.root.canonicalFile).isEqualTo(resolved.root)
    }

    @Test fun `项目目录缺失、是符号链接或登记已删除时不可用`() = runBlocking<Unit> {
        records["p"] = WorkspaceEntity("p", WorkspaceEntity.KIND_PROJECT, "项目", "repo", 1)
        bind("p")
        assertThat((resolver.resolve("s") as SessionWorkspace.Unavailable).reason).contains("不存在")
        val target = File(directory, "elsewhere").apply { mkdirs() }
        Files.createSymbolicLink(File(projects, "repo").toPath(), target.toPath())
        assertThat(resolver.resolve("s")).isInstanceOf(SessionWorkspace.Unavailable::class.java)
        bind("gone")
        val gone = resolver.resolve("s") as SessionWorkspace.Unavailable
        assertThat(gone.workspace).isNull()
        assertThat(gone.workspaceId).isEqualTo("gone")
        assertThat(gone.code).isEqualTo("NOT_FOUND")
    }

    @Test fun `启用物化后并发解析可创建缺失的项目根和子目录`() = runBlocking<Unit> {
        val root = File(directory.canonicalFile, "managed/projects")
        records["p"] = WorkspaceEntity("p", WorkspaceEntity.KIND_PROJECT, "同步项目", "repo", 1)
        val resolver = SessionWorkspaceResolver(sessionDao, workspaceDao, root, shared, materializeMissingProjects = true)
        val first = async { resolver.resolveWorkspace("p") }
        val second = async { resolver.resolveWorkspace("p") }
        val target = File(root, "repo")
        assertThat((first.await() as SessionWorkspace.Directory).root).isEqualTo(target)
        assertThat((second.await() as SessionWorkspace.Directory).root).isEqualTo(target)
        assertThat(target.isDirectory).isTrue()
    }

    @Test fun `启用物化时拒绝链接父目录、悬空链接及同名文件`() = runBlocking<Unit> {
        val outside = File(directory, "outside").apply { mkdirs() }
        val linkedParent = File(directory.canonicalFile, "linked-parent")
        Files.createSymbolicLink(linkedParent.toPath(), outside.toPath())
        records["p"] = WorkspaceEntity("p", WorkspaceEntity.KIND_PROJECT, "同步项目", "repo", 1)
        val linkedRoot = SessionWorkspaceResolver(
            sessionDao, workspaceDao, File(linkedParent, "projects"), shared, materializeMissingProjects = true,
        )
        assertThat((linkedRoot.resolveWorkspace("p") as SessionWorkspace.Unavailable).code).isEqualTo("INVALID_PATH")
        assertThat(File(outside, "projects").exists()).isFalse()

        val resolver = SessionWorkspaceResolver(sessionDao, workspaceDao, projects, shared, materializeMissingProjects = true)
        val target = File(projects, "repo")
        val missing = File(outside, "missing")
        Files.createSymbolicLink(target.toPath(), missing.toPath())
        assertThat((resolver.resolveWorkspace("p") as SessionWorkspace.Unavailable).code).isEqualTo("INVALID_PATH")
        assertThat(missing.exists()).isFalse()
        Files.delete(target.toPath())
        target.writeText("保留")
        assertThat((resolver.resolveWorkspace("p") as SessionWorkspace.Unavailable).code).isEqualTo("INVALID_PATH")
        assertThat(target.readText()).isEqualTo("保留")
    }

    @Test fun `共享目录交给渠道校验，失败时不可用`() = runBlocking<Unit> {
        records["sh"] = WorkspaceEntity("sh", WorkspaceEntity.KIND_SHARED, "共享", "/storage/emulated/0/Code/repo", 1)
        bind("sh")
        assertThat((resolver.resolve("s") as SessionWorkspace.Directory).root.path).isEqualTo("/storage/emulated/0/Code/repo")
        shared.failure = ExternalFolderException("UNSUPPORTED", "此发行渠道不支持真实路径挂载")
        val unavailable = resolver.resolve("s") as SessionWorkspace.Unavailable
        assertThat(unavailable.reason).contains("不支持")
        assertThat(SessionWorkspaceResolver.kindOf(unavailable)).isEqualTo("shared")
        assertThat(sharedRoots).containsExactly("/storage/emulated/0/Code/repo", "/storage/emulated/0/Code/repo")
    }

    @Test fun `格式无效的登记直接不可用且不访问目录`() = runBlocking<Unit> {
        records["bad"] = WorkspaceEntity("bad", WorkspaceEntity.KIND_SHARED, "坏", "relative/path", 1)
        bind("bad")
        assertThat(resolver.resolve("s")).isInstanceOf(SessionWorkspace.Unavailable::class.java)
        assertThat(sharedRoots).isEmpty()
    }
}
