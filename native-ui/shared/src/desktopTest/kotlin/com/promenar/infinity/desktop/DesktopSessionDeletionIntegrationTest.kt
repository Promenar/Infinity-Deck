package com.promenar.infinity.desktop

import androidx.lifecycle.viewModelScope
import com.promenar.infinity.data.local.db.executeBoundSql
import com.promenar.infinity.data.local.db.entity.AgentEntity
import com.promenar.infinity.data.local.db.entity.MessageEntity
import com.promenar.infinity.data.local.db.entity.SessionEntity
import com.promenar.infinity.data.local.db.entity.WorkspaceEntity
import com.promenar.infinity.data.repository.PersistentFileIdentity
import com.promenar.infinity.data.session.RoomSessionDeletionTargetResolver
import com.promenar.infinity.data.session.RoomSessionDeletionTransaction
import com.promenar.infinity.data.session.RoomSessionWorkspaceMutationJournal
import com.promenar.infinity.data.session.SessionDeletionResult
import com.promenar.infinity.data.story.catalog.StoryParticipantDraft
import com.promenar.infinity.data.story.catalog.StoryRoomDraft
import com.promenar.infinity.data.workspace.SessionWorkspace
import com.promenar.infinity.domain.session.SessionFileRetentionMode
import com.promenar.infinity.infra.util.Sha256Utils
import com.promenar.infinity.ui.hub.SessionListViewModel
import java.io.File
import java.nio.file.Files
import java.nio.file.LinkOption.NOFOLLOW_LINKS
import java.nio.file.attribute.BasicFileAttributes
import java.util.UUID
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.condition.EnabledOnOs
import org.junit.jupiter.api.condition.OS
import org.junit.jupiter.api.io.TempDir

class DesktopSessionDeletionIntegrationTest {
    @TempDir lateinit var temporary: File
    private val paths get() = DesktopAppPaths.fromBaseDir(temporary.canonicalFile)

    @Test
    fun `会话列表与对话服务都经协调删除并更新内存目录`(): Unit = runBlocking {
        DesktopAppGraph.createEphemeral(paths).use { graph ->
            val root = seedPrivateRoot(graph, "list")
            seedPrivateRoot(graph, "empty")
            root.resolve("note.txt").writeText("由会话列表删除")
            assertEquals(1, graph.privateWorkspaceSummary("list")?.fileCount)
            val viewModel = SessionListViewModel(
                graph.wave2S2.store, graph.sessionRepository, graph.agentRepository,
                deleteSessionAction = { id, mode -> graph.sessionManager.deleteSession(id, mode) },
            )
            try {
                val completed = CompletableDeferred<Unit>()
                viewModel.deleteSession("list", SessionFileRetentionMode.DELETE) { completed.complete(Unit) }
                withTimeout(10_000) { completed.await() }
                assertFalse(root.exists())
                assertNull(graph.database.messageDao().getById("message-list"))
                assertNull(graph.wave2S2.store.getSession("list"))
            } finally {
                viewModel.viewModelScope.cancel()
            }

            graph.chatService.selectSession("empty")
            assertNull(graph.privateWorkspaceSummary("empty"))
            assertEquals(SessionDeletionResult.Deleted, graph.chatService.deleteSession("empty"))
            assertNull(graph.chatService.activeSessionId.value)
            assertEquals(SessionDeletionResult.AlreadyDeleted, graph.sessionManager.deleteSession("empty"))
        }
    }

    @Test
    fun `剧场联动删除私有画室原子回滚并在重试时完成工作区与运行态清理`() = runBlocking<Unit> {
        DesktopAppGraph.createEphemeral(paths).use { graph ->
            val directory = seedPrivateRoot(graph, "studio")
            directory.resolve("image.png").writeText("画室媒体")
            val room = graph.storyRoomManager.createRoom(StoryRoomDraft("剧场", listOf(StoryParticipantDraft("演员"))))
            graph.storyCatalogRepository.bindStudioSession(room.sessionId, "studio")
            val db = graph.database
            db.executeBoundSql("""CREATE TRIGGER reject_studio_delete BEFORE DELETE ON sessions
                WHEN OLD.id = 'studio' BEGIN SELECT RAISE(ABORT, 'test studio delete rollback'); END""")
            assertTrue(runCatching { graph.storyRoomManager.deleteRoom(room.sessionId, true) }.isFailure)
            assertTrue(directory.resolve("image.png").exists())
            assertEquals("studio", db.storyRoomDao().getRoom(room.sessionId)?.studioSessionId)
            assertTrue(db.sessionDao().existsById("studio"))
            assertTrue(db.workspaceMutationDao().getUnfinished().isEmpty())
            assertTrue(graph.wave2S2.store.getSession("studio") != null)
            db.executeBoundSql("DROP TRIGGER reject_studio_delete")

            assertEquals(1, graph.storyRoomManager.deleteRoom(room.sessionId, true))
            assertFalse(directory.exists())
            assertNull(db.storyRoomDao().getRoom(room.sessionId))
            assertNull(db.sessionDao().getById("studio"))
            assertNull(graph.wave2S2.store.getSession("studio"))
            assertTrue(db.workspaceMutationDao().getUnfinished().isEmpty())
        }
    }

    @Test
    fun `对话入口归档和晋升都发布原文件内容并返回保留反馈`(): Unit = runBlocking {
        DesktopAppGraph.createEphemeral(paths).use { graph ->
            val archiveRoot = seedPrivateRoot(graph, "archive")
            val projectRoot = seedPrivateRoot(graph, "promote")
            archiveRoot.resolve("memo.txt").writeText("知识归档")
            projectRoot.resolve("memo.txt").writeText("工作项目")

            val archive = graph.sessionManager.deleteSession("archive", SessionFileRetentionMode.ARCHIVE_TO_KNOWLEDGE)
                as SessionDeletionResult.DeletedKeepingFiles
            val library = graph.database.fileEntryDao().getActiveByUuid(archive.workspaceId, archive.workspaceId)
            val archivedPath = checkNotNull(archive.archivePath)
            assertEquals("知识归档", File(checkNotNull(library).physicalRootPath, archivedPath.trimStart('/') + "/memo.txt").readText())
            assertTrue(graph.database.fileEntryDao().getActiveByMaterializedPath(archive.workspaceId, "$archivedPath/memo.txt") != null)
            assertFalse(archiveRoot.exists())

            val project = graph.sessionManager.deleteSession("promote", SessionFileRetentionMode.PROMOTE_TO_PROJECT)
                as SessionDeletionResult.DeletedKeepingFiles
            val workspace = graph.sessionWorkspaceResolver.resolveWorkspace(project.workspaceId) as SessionWorkspace.Directory
            assertEquals("工作项目", workspace.root.resolve("memo.txt").readText())
            assertNull(project.archivePath)
            assertFalse(projectRoot.exists())
            assertTrue(graph.database.workspaceMutationDao().getUnfinished().isEmpty())
        }
    }

    @Test
    fun `父会话删除后已解绑的分支仍按根UUID访问共用目录`(): Unit = runBlocking {
        DesktopAppGraph.createEphemeral(paths).use { graph ->
            val root = seedPrivateRoot(graph, "parent")
            root.resolve("shared.txt").writeText("分支仍可读")
            val parent = checkNotNull(graph.database.sessionDao().getById("parent"))
            val rootId = checkNotNull(parent.workspaceRootUuid)
            val shared = WorkspaceEntity("branch-shared:$rootId", "branch_shared", "共用目录", rootId, 1)
            graph.database.workspaceDao().insert(shared)
            val branch = SessionEntity("child", "agent", "子分支", workspaceId = shared.id,
                parentSessionId = parent.id, createdAt = 2, updatedAt = 2)
            graph.database.sessionDao().insert(branch)
            graph.wave2S2.store.upsertSession(checkNotNull(graph.sessionRepository.getById(branch.id)))

            assertEquals(SessionDeletionResult.Deleted, graph.sessionManager.deleteSession(parent.id))
            val stored = checkNotNull(graph.database.sessionDao().getById(branch.id))
            assertNull(stored.parentSessionId)
            assertTrue(stored.parentSessionDeleted)
            assertTrue(graph.wave2S2.store.getSession(branch.id)?.parentSessionDeleted == true)
            val directory = graph.resolveS2Workspace(branch.id) as SessionWorkspace.Directory
            assertEquals("分支仍可读", graph.sessionWorkspaceResolver.backend(directory).read("/shared.txt").decodeToString())
        }
    }

    @Test
    fun `兼容只含旧式根标记的恢复目录且摘要查询不补写xattr`(): Unit = runBlocking {
        DesktopAppGraph.createEphemeral(paths).use { graph ->
            seedAgent(graph)
            val root = paths.workspacesDir.resolve("restored")
            Files.createDirectory(root.toPath())
            val key = Files.readAttributes(root.toPath(), BasicFileAttributes::class.java, NOFOLLOW_LINKS).fileKey()
            val nonce = UUID.randomUUID().toString()
            root.resolve(".nexara_root_identity").writeText("$nonce\n$key")
            root.resolve("restored.txt").writeText("来自备份")
            graph.database.sessionDao().insert(SessionEntity("restored", "agent", createdAt = 1, updatedAt = 1))
            val row = com.promenar.infinity.data.local.db.entity.FileEntry(
                uuid = "restored-root", workspaceRootUuid = "restored-root", parentUuid = null, name = root.name,
                hash = "$nonce|${Sha256Utils.hash(key.toString())}", isDirectory = true, physicalRootPath = root.path,
                materializedPath = "/", createdAt = 1, updatedAt = 1,
            )
            graph.database.fileEntryDao().ensureSessionRoot(row, "restored")
            assertEquals(1, graph.privateWorkspaceSummary("restored")?.fileCount)
            assertNull(PersistentFileIdentity.readExistingNio(root.toPath()))
            assertEquals(SessionDeletionResult.Deleted, graph.sessionManager.deleteSession("restored"))
            assertFalse(root.exists())
        }
    }

    @Test
    fun `备份恢复目录中的历史会话支持摘要查询与三种删除模式且不误删同级根`(): Unit = runBlocking {
        DesktopAppGraph.createEphemeral(paths).use { graph ->
            seedAgent(graph)
            val txId = "e8529f84-66a1-465c-9fd5-a06577aa88e8"
            val restoreBase = paths.dataDir.resolve("no-backup/backup-restore-runtime-v1")
            val container = restoreBase.resolve("restore-$txId").apply { Files.createDirectories(toPath()) }
            container.resolve(".restore-owner").writeText(txId)

            val sibling = seedBackupRestoredRoot(graph, container, "sibling", "root-sibling", "同级保留")
            val drop = seedBackupRestoredRoot(graph, container, "drop", "root-drop", "待删除")
            val archive = seedBackupRestoredRoot(graph, container, "archive-restored", "root-archive", "待归档")
            val promote = seedBackupRestoredRoot(graph, container, "promote-restored", "root-promote", "待晋升")

            assertEquals(1, graph.privateWorkspaceSummary("drop")?.fileCount)
            assertEquals(SessionDeletionResult.Deleted, graph.sessionManager.deleteSession("drop"))
            assertFalse(drop.exists())
            assertNull(graph.database.sessionDao().getById("drop"))

            val archived = graph.sessionManager.deleteSession("archive-restored", SessionFileRetentionMode.ARCHIVE_TO_KNOWLEDGE)
                as SessionDeletionResult.DeletedKeepingFiles
            val library = graph.database.fileEntryDao().getActiveByUuid(archived.workspaceId, archived.workspaceId)
            val archivePath = checkNotNull(archived.archivePath)
            assertEquals("待归档", File(checkNotNull(library).physicalRootPath, archivePath.trimStart('/') + "/memo.txt").readText())
            assertFalse(archive.exists())

            val promoted = graph.sessionManager.deleteSession("promote-restored", SessionFileRetentionMode.PROMOTE_TO_PROJECT)
                as SessionDeletionResult.DeletedKeepingFiles
            val project = graph.sessionWorkspaceResolver.resolveWorkspace(promoted.workspaceId) as SessionWorkspace.Directory
            assertEquals("待晋升", project.root.resolve("memo.txt").readText())
            assertFalse(promote.exists())

            // 同级恢复根、owner 标记完好，且恢复容器内不残留任何暂存目录
            assertTrue(sibling.resolve("memo.txt").exists())
            assertEquals("同级保留", sibling.resolve("memo.txt").readText())
            assertEquals(txId, container.resolve(".restore-owner").readText())
            assertEquals(setOf(".restore-owner", "root-sibling"), container.list()?.toSet())
            assertTrue(graph.database.workspaceMutationDao().getUnfinished().isEmpty())

            // 缺少有效 .restore-owner 的冒名恢复容器必须 fail-close 拒绝
            val untrustedContainer = restoreBase.resolve("restore-untrusted-tx").apply { Files.createDirectories(toPath()) }
            untrustedContainer.resolve(".restore-owner").writeText("wrong-tx-id")
            val untrusted = seedBackupRestoredRoot(graph, untrustedContainer, "untrusted", "root-untrusted", "拒绝删除")
            assertTrue(graph.deleteSessionRecoverably("untrusted") is SessionDeletionResult.Failed)
            assertTrue(untrusted.resolve("memo.txt").exists())
            assertTrue(graph.database.sessionDao().existsById("untrusted"))
        }
    }

    @Test
    fun `备份恢复目录的会话删除中断后启动恢复可原子回滚PREPARED并续做DB_COMMITTED`(): Unit = runBlocking {
        val txId = "crash-recovery-tx"
        lateinit var preparedRoot: File
        lateinit var committedRoot: File
        val stagedRoots = mutableListOf<File>()
        DesktopAppGraph.createEphemeral(paths).use { graph ->
            seedAgent(graph)
            val restoreBase = paths.dataDir.resolve("no-backup/backup-restore-runtime-v1")
            val container = restoreBase.resolve("restore-$txId").apply { Files.createDirectories(toPath()) }
            container.resolve(".restore-owner").writeText(txId)
            preparedRoot = seedBackupRestoredRoot(graph, container, "restored-prepared", "root-prepared", "应回滚回恢复容器")
            committedRoot = seedBackupRestoredRoot(graph, container, "restored-committed", "root-committed", "应续做清理")

            val policy = com.promenar.infinity.data.session.SessionWorkspaceRootPolicy(
                workspaceParent = paths.workspacesDir.toPath(),
                restoreParent = restoreBase.toPath(),
            )
            val resolver = RoomSessionDeletionTargetResolver(graph.database, paths.workspacesDir.toPath(), rootPolicy = policy)
            val journal = RoomSessionWorkspaceMutationJournal(graph.database, paths.workspacesDir.toPath(), rootPolicy = policy)
            val preparedTarget = checkNotNull(resolver.resolve("restored-prepared"))
            val committedTarget = checkNotNull(resolver.resolve("restored-committed"))
            for (target in listOf(preparedTarget, committedTarget)) {
                val staged = journal.stage(target)
                stagedRoots += paths.workspacesDir.resolve(".infinity_session_deletions/${staged.operationId}")
                if (target == committedTarget) {
                    RoomSessionDeletionTransaction(graph.database).delete(target, staged.operationId)
                }
            }
            assertFalse(preparedRoot.exists())
            assertFalse(committedRoot.exists())
        }

        DesktopAppGraph.createEphemeral(paths).use { graph ->
            assertTrue(graph.database.sessionDao().existsById("restored-prepared"))
            assertTrue(preparedRoot.exists())
            assertEquals("应回滚回恢复容器", preparedRoot.resolve("memo.txt").readText())
            assertFalse(graph.database.sessionDao().existsById("restored-committed"))
            assertFalse(committedRoot.exists())
            assertTrue(stagedRoots.none(File::exists))
            assertTrue(graph.database.workspaceMutationDao().getUnfinished().isEmpty())
        }
    }

    @Test
    fun `DesktopExternalFolderBackend 根校验跳过根级保留项但仍拒绝子目录保留项与符号链接`(): Unit = runBlocking {
        val root = Files.createDirectory(temporary.canonicalFile.toPath().resolve("ext-validate")).toFile()
        root.resolve(".infinity_root_identity").writeText("nx1:test\nino=1")
        root.resolve(".infinity_versions").mkdirs()
        root.resolve("note.txt").writeText("ok")
        val sub = root.resolve("sub").apply { mkdirs() }
        sub.resolve("child.txt").writeText("child")

        val backend = com.promenar.infinity.data.storage.DesktopExternalFolderBackend(root)
        backend.validateTree("/")

        // 子目录内出现保留目录名仍必须拒绝
        val nestedReserved = sub.resolve(".infinity").apply { mkdirs() }
        assertTrue(runCatching { backend.validateTree("/") }.isFailure)
        nestedReserved.deleteRecursively()
        backend.validateTree("/")

        // 根级非保留符号链接仍必须拒绝
        val outside = temporary.resolve("outside-secret.txt").apply { writeText("secret") }
        Files.createSymbolicLink(root.resolve("evil-link.txt").toPath(), outside.toPath())
        assertTrue(runCatching { backend.validateTree("/") }.isFailure)
    }

    @Test
    fun `Room拒绝提交时原子回滚记录和私有根`(): Unit = runBlocking {
        DesktopAppGraph.createEphemeral(paths).use { graph ->
            val root = seedPrivateRoot(graph, "rollback")
            root.resolve("important.txt").writeText("事务失败后保留")
            rejectDelete(graph, "rollback")
            val result = graph.deleteSessionRecoverably("rollback", SessionFileRetentionMode.PROMOTE_TO_PROJECT)
            assertTrue(result is SessionDeletionResult.Failed)
            assertEquals("事务失败后保留", root.resolve("important.txt").readText())
            assertTrue(graph.database.sessionDao().existsById("rollback"))
            assertTrue(graph.database.messageDao().getById("message-rollback") != null)
            assertTrue(graph.database.workspaceMutationDao().getUnfinished().isEmpty())
            assertTrue(graph.database.workspaceDao().observeAll().first().none { it.kind == WorkspaceEntity.KIND_PROJECT })
        }
    }

    @Test
    fun `启动恢复回滚PREPARED并续做DB_COMMITTED与项目晋升`(): Unit = runBlocking {
        val stagedRoots = mutableListOf<File>()
        lateinit var projectId: String
        DesktopAppGraph.createEphemeral(paths).use { graph ->
            val resolver = RoomSessionDeletionTargetResolver(graph.database, paths.workspacesDir.toPath())
            val journal = RoomSessionWorkspaceMutationJournal(graph.database, paths.workspacesDir.toPath())
            seedPrivateRoot(graph, "prepared").resolve("prepared.txt").writeText("回滚")
            seedPrivateRoot(graph, "committed").resolve("committed.txt").writeText("续做")
            val prepared = checkNotNull(resolver.resolve("prepared"))
            val committed = checkNotNull(resolver.resolve("committed"))
            val promotion = checkNotNull(DesktopSessionProjectRetention(
                graph.database, graph.sessionWorkspaceResolver.projectsRoot,
            ).prepare(committed, "中断的晋升"))
            projectId = promotion.workspaceId
            for (target in listOf(prepared, committed)) {
                val staged = journal.stage(target)
                stagedRoots += paths.workspacesDir.resolve(".infinity_session_deletions/${staged.operationId}")
                if (target == committed) {
                    RoomSessionDeletionTransaction(graph.database).deleteKeepingFiles(target, staged.operationId, promotion.register)
                }
            }
        }

        DesktopAppGraph.createEphemeral(paths).use { graph ->
            assertTrue(graph.database.sessionDao().existsById("prepared"))
            val prepared = checkNotNull(graph.database.sessionDao().getById("prepared")?.workspacePath)
            assertEquals("回滚", File(prepared, "prepared.txt").readText())
            assertFalse(graph.database.sessionDao().existsById("committed"))
            assertTrue(stagedRoots.none(File::exists))
            assertTrue(graph.database.workspaceMutationDao().getUnfinished().isEmpty())
            val project = graph.sessionWorkspaceResolver.resolveWorkspace(projectId) as SessionWorkspace.Directory
            assertEquals("续做", project.root.resolve("committed.txt").readText())
        }
    }

    @Test
    @EnabledOnOs(OS.MAC)
    fun `可选worktree只在Room提交后移除且脏目录可安全重试`(): Unit = runBlocking {
        DesktopAppGraph.createEphemeral(paths).use { graph ->
            val root = seedPrivateRoot(graph, "parent")
            git(root, "init")
            root.resolve("note.txt").writeText("工作树内容")
            git(root, "add", "note.txt")
            git(root, "-c", "user.email=test@example.invalid", "-c", "user.name=Fixture", "commit", "-m", "fixture")
            val worktree = root.resolve("worktree")
            val base = git(root, "rev-parse", "HEAD")
            git(root, "worktree", "add", "-b", "branch-fixture", worktree.path)
            val rootId = checkNotNull(graph.database.sessionDao().getById("parent")?.workspaceRootUuid)
            val shared = WorkspaceEntity("branch-shared:$rootId", "branch_shared", "共用目录", rootId, 1)
            graph.database.workspaceDao().insert(shared)
            val branch = SessionEntity(
                "branch", "agent", createdAt = 2, updatedAt = 2, workspaceId = shared.id,
                parentSessionId = "parent", worktreeDirectory = worktree.path, worktreeBranch = "branch-fixture", worktreeBase = base,
            )
            graph.database.sessionDao().insert(branch.copy(workspaceId = "missing"))
            assertTrue(graph.deleteSessionRecoverably("branch", removeWorktree = true) is SessionDeletionResult.Failed)
            assertTrue(worktree.isDirectory)
            assertTrue(graph.database.sessionDao().existsById("branch"))
            graph.database.sessionDao().updateRow(branch)

            rejectDelete(graph, "branch")
            assertTrue(graph.deleteSessionRecoverably("branch", removeWorktree = true) is SessionDeletionResult.Failed)
            assertTrue(worktree.isDirectory)
            assertTrue(graph.database.sessionDao().existsById("branch"))
            graph.database.executeBoundSql("DROP TRIGGER reject_test_session_delete")
            val dirty = worktree.resolve("note.txt")
            dirty.writeText("尚未提交")
            assertTrue(graph.deleteSessionRecoverably("branch", removeWorktree = true) is SessionDeletionResult.Failed)
            assertFalse(graph.database.sessionDao().existsById("branch"))
            assertEquals("尚未提交", dirty.readText())

            dirty.writeText("工作树内容")
            assertEquals(SessionDeletionResult.AlreadyDeleted, graph.deleteSessionRecoverably("branch"))
            assertFalse(worktree.exists())
        }
    }

    private suspend fun seedAgent(graph: DesktopAppGraph) {
        if (graph.database.agentDao().getById("agent") == null) {
            graph.database.agentDao().insert(AgentEntity("agent", "测试助手", createdAt = 1))
        }
    }

    private suspend fun seedPrivateRoot(graph: DesktopAppGraph, id: String): File {
        seedAgent(graph)
        graph.database.sessionDao().insert(SessionEntity(id, "agent", id, createdAt = 1, updatedAt = 1))
        graph.database.messageDao().insert(MessageEntity("message-$id", id, "user", "待删除", createdAt = 1))
        val root = graph.ensurePrivateRoot(id)
        graph.wave2S2.store.upsertSession(checkNotNull(graph.sessionRepository.getById(id)))
        return File(root.physicalRootPath)
    }

    private suspend fun seedBackupRestoredRoot(
        graph: DesktopAppGraph,
        container: File,
        sessionId: String,
        directoryName: String,
        content: String,
    ): File {
        val root = container.resolve(directoryName)
        Files.createDirectory(root.toPath())
        val key = Files.readAttributes(root.toPath(), BasicFileAttributes::class.java, NOFOLLOW_LINKS).fileKey()
        val nonce = UUID.randomUUID().toString()
        val identity = PersistentFileIdentity.encode(nonce, key)
        root.resolve(".infinity_root_identity").writeText(PersistentFileIdentity.marker(nonce, key))
        root.resolve("memo.txt").writeText(content)
        graph.database.sessionDao().insert(SessionEntity(sessionId, "agent", sessionId, createdAt = 1, updatedAt = 1))
        graph.database.messageDao().insert(MessageEntity("message-$sessionId", sessionId, "user", content, createdAt = 1))
        val rootUuid = "root-$sessionId"
        val row = com.promenar.infinity.data.local.db.entity.FileEntry(
            uuid = rootUuid, workspaceRootUuid = rootUuid, parentUuid = null, name = root.name,
            hash = identity, isDirectory = true, physicalRootPath = root.path,
            materializedPath = "/", createdAt = 1, updatedAt = 1,
        )
        graph.database.fileEntryDao().ensureSessionRoot(row, sessionId)
        graph.wave2S2.store.upsertSession(checkNotNull(graph.sessionRepository.getById(sessionId)))
        return root
    }

    private suspend fun rejectDelete(graph: DesktopAppGraph, id: String) {
        require(id in setOf("rollback", "branch"))
        graph.database.executeBoundSql("""
            CREATE TRIGGER reject_test_session_delete BEFORE DELETE ON sessions
            WHEN OLD.id = '$id' BEGIN SELECT RAISE(ABORT, 'test delete rollback'); END
        """.trimIndent())
    }

    private fun git(directory: File, vararg args: String): String {
        val process = ProcessBuilder(listOf("git", "-C", directory.path) + args).redirectErrorStream(true).start()
        val output = process.inputStream.bufferedReader().use { it.readText() }
        assertEquals(0, process.waitFor(), output)
        return output.trim()
    }
}
