package com.promenar.infinity.desktop

import com.promenar.infinity.data.local.db.entity.WorkspaceEntity
import com.promenar.infinity.data.local.db.isInPlatformDatabaseTransaction
import com.promenar.infinity.data.local.db.runInDatabaseTransaction
import com.promenar.infinity.data.model.Session
import com.promenar.infinity.data.ssh.SshFailure
import com.promenar.infinity.data.storage.RemoteTransferJournal
import com.promenar.infinity.domain.storage.RemoteTransferDirection
import com.promenar.infinity.domain.storage.RemoteTransferState
import com.promenar.infinity.domain.storage.RemoteTransferTask
import com.promenar.infinity.domain.storage.RemoteOverwritePolicy
import com.promenar.infinity.data.sync.realtime.DeviceId
import com.promenar.infinity.data.sync.realtime.LamportVersion
import com.promenar.infinity.data.sync.realtime.MergeResult
import com.promenar.infinity.data.sync.realtime.Mutation
import com.promenar.infinity.data.sync.realtime.SyncDomain
import com.promenar.infinity.data.sync.realtime.SyncLane
import com.promenar.infinity.data.sync.realtime.domain.DeviceBoundSessionRepository
import com.promenar.infinity.data.sync.realtime.domain.WorkspaceDomainApplier
import com.promenar.infinity.data.sync.realtime.store.RoomSyncWriteTx
import com.promenar.infinity.domain.files.FileOpCode
import com.promenar.infinity.domain.files.FileOpException
import com.promenar.infinity.domain.model.SessionRunMode
import com.promenar.infinity.ui.library.DesktopLibraryRuntime
import com.promenar.infinity.ui.library.transferPhaseChange
import java.io.File
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertSame
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir

class DesktopLibraryRuntimeTest {
    @TempDir lateinit var temporary: File

    private fun record(id: String) = RemoteTransferJournal.Record(RemoteTransferTask(
        id = id, direction = RemoteTransferDirection.UPLOAD, state = RemoteTransferState.SUCCEEDED,
        mountId = "mount", hostAlias = "desktop-test", fileName = "file.bin", sourceLabel = "本地",
        targetLabel = "远端", mountVirtualPath = "/mount", remoteFullPath = "/file.bin", localTargetPath = null,
        bytesTotal = 12, bytesTransferred = 12, bytesPerSecond = 0, etaSeconds = null,
        overwritePolicy = RemoteOverwritePolicy.REFUSE_DIFFERING, canResume = false, receipt = null,
        errorCode = null, errorMessage = null, sessionId = null, createdAt = 1, updatedAt = 2,
    ))

    @Test
    fun `阶段切换必须保留已收到的暂停取消指令和临时文件归属`() {
        for (phase in listOf(RemoteTransferState.TRANSFERRING, RemoteTransferState.VERIFYING, RemoteTransferState.COMMITTING)) {
            val old = record("transfer")
            val next = old.copy(ownsTemporary = true, task = old.task.copy(state = phase))
            val paused = transferPhaseChange(RemoteTransferState.PAUSING, next)
            assertEquals(RemoteTransferState.PAUSED, paused.task.state)
            assertTrue(paused.ownsTemporary)
            assertTrue(paused.task.canResume)
            val cancelled = transferPhaseChange(RemoteTransferState.CANCELLING, next)
            assertEquals(RemoteTransferState.CANCELLING, cancelled.task.state)
            assertTrue(cancelled.ownsTemporary)
            assertEquals(phase, transferPhaseChange(RemoteTransferState.PREFLIGHT, next).task.state)
        }
    }

    @Test
    fun `传输清理核对快照并保留失败和新增记录`() = runBlocking<Unit> {
        DesktopAppGraph.createEphemeral(DesktopAppPaths.fromBaseDir(temporary)).use { graph ->
            val a = record("a")
            val b = record("b")
            val c = record("c")
            val failed = record("d").let { it.copy(task = it.task.copy(state = RemoteTransferState.FAILED)) }
            RemoteTransferJournal(graph.platformPaths.noBackupFilesDir).save(listOf(a, b, c, failed))
            DesktopLibraryRuntime(graph).use { runtime ->
                val controller = runtime.remoteTransferController
                controller.remove(b.task.id, b.task.copy(updatedAt = 1))
                controller.clearFinished(listOf(a.task, b.task.copy(updatedAt = 1), failed.task))
                assertEquals(setOf("b", "c", "d"), controller.tasks.value.map { it.id }.toSet())
                controller.clearFinished()
                assertEquals(listOf("d"), controller.tasks.value.map { it.id })
            }
        }
    }

    @Test
    fun `关闭资料库运行时后应用 SSH 仍可读取主机配置`() = runBlocking<Unit> {
        DesktopAppGraph.createEphemeral(DesktopAppPaths.fromBaseDir(temporary)).use { graph ->
            val ssh = graph.wave2S2.ssh
            DesktopLibraryRuntime(graph).use { runtime ->
                assertSame(ssh, runtime.sshRuntime)
            }
            val failure = runCatching { ssh.hostSnapshot("missing-host") }.exceptionOrNull() as SshFailure
            assertEquals("HOST_NOT_FOUND", failure.code)
        }
    }

    @Test
    fun `同步空项目首次列目录时物化并区分登记删除和路径无效`() = runBlocking<Unit> {
        DesktopAppGraph.createEphemeral(DesktopAppPaths.fromBaseDir(temporary)).use { graph ->
            val database = graph.database
            val applier = WorkspaceDomainApplier()
            val projectId = "project-sync"
            val location = "session-20261126-0951"
            fun record(id: String, kind: String, portableLocation: String) = Mutation(
                SyncLane.DATA, SyncDomain.WORKSPACE, id, "meta", LamportVersion(1, DeviceId("a".repeat(64)), 1),
                """{"workspaceId":"$id","kind":"$kind","displayName":"空项目","createdAt":1,"portableLocation":$portableLocation}""".encodeToByteArray(),
            )
            database.runInDatabaseTransaction {
                val tx = RoomSyncWriteTx(database)
                assertEquals(MergeResult.IDEMPOTENT_NOOP, applier.merge(tx, record("legacy", "shared", "null")))
                assertEquals(MergeResult.IDEMPOTENT_NOOP, applier.merge(tx, record("legacy-linux", "linux_home", "null")))
                assertEquals(MergeResult.MERGED, applier.merge(tx, record(projectId, "project", "\"$location\"")))
            }
            assertNull(database.workspaceDao().getById("legacy"))
            assertNull(database.workspaceDao().getById("legacy-linux"))
            val project = File(graph.sessionWorkspaceResolver.projectsRoot, location)
            assertFalse(project.exists())
            DesktopLibraryRuntime(graph).use { runtime ->
                val ops = runtime.fileManagerServices.operations
                assertTrue(ops.list("workspace:$projectId", "/").isEmpty())
                assertTrue(project.isDirectory)
                val missing = runCatching { ops.list("workspace:missing", "/") }.exceptionOrNull() as FileOpException
                assertEquals(FileOpCode.NOT_FOUND, missing.code)
                assertEquals("工作区登记已删除", missing.message)

                database.workspaceDao().insert(WorkspaceEntity("blocked", "project", "同名文件", "blocked", 1))
                File(project.parentFile, "blocked").writeText("保留")
                val invalid = runCatching { ops.list("workspace:blocked", "/") }.exceptionOrNull() as FileOpException
                assertEquals(FileOpCode.INVALID_NAME, invalid.code)
            }
        }
    }

    @Test
    fun `桌面新建和局部更新会话维护当前设备绑定`() = runBlocking<Unit> {
        DesktopAppGraph.createEphemeral(DesktopAppPaths.fromBaseDir(temporary)).use { graph ->
            val first = WorkspaceEntity("first", "shared", "本机目录", temporary.canonicalPath, 1)
            val other = WorkspaceEntity("other", "shared", "另一个目录", File(temporary, "other").canonicalPath, 1)
            val project = WorkspaceEntity("project", "project", "同步项目", "demo", 1)
            listOf(first, other, project).forEach { graph.database.workspaceDao().insert(it) }
            val session = Session(id = "bound", agentId = "agent", workspaceId = first.id)
            graph.sessionRepository.create(session)
            assertEquals(first.id, graph.database.sessionDao().getById(session.id)?.workspaceId)
            assertEquals(first.location, graph.localWorkspaceBindings.read(session.id)?.localPath)

            graph.sessionRepository.updatePartial(session.id, mapOf("workspaceId" to other.id))
            assertEquals(other.id, graph.database.sessionDao().getById(session.id)?.workspaceId)
            assertEquals(other.id, graph.localWorkspaceBindings.read(session.id)?.workspaceId)

            graph.sessionRepository.updatePartial(session.id, mapOf("workspaceId" to project.id))
            assertEquals(project.id, graph.database.sessionDao().getById(session.id)?.workspaceId)
            assertNull(graph.localWorkspaceBindings.read(session.id)?.workspaceId)
        }
    }

    @Test
    fun `共享仓储提交绑定后执行创建回调且绑定失败时回滚会话`() = runBlocking<Unit> {
        DesktopAppGraph.createEphemeral(DesktopAppPaths.fromBaseDir(temporary)).use { graph ->
            val database = graph.database
            val bound = WorkspaceEntity("bound", "shared", "本机目录", temporary.canonicalPath, 1)
            val legacy = WorkspaceEntity("legacy", "shared", "占位", "/.infinity-unbound-remote/legacy", 1)
            database.workspaceDao().insert(bound)
            database.workspaceDao().insert(legacy)

            val callbacks = mutableListOf<Session>()
            val repository = DeviceBoundSessionRepository(
                database, graph.localWorkspaceBindings,
                newSessionRunMode = { SessionRunMode.LINUX },
                onSessionCreated = { session ->
                    assertFalse(database.isInPlatformDatabaseTransaction())
                    assertEquals(bound.id, graph.localWorkspaceBindings.read(session.id)?.workspaceId)
                    callbacks += session
                },
            )
            val session = Session(id = "s", agentId = "agent", workspaceId = bound.id)
            repository.create(session)
            assertEquals(SessionRunMode.LINUX, callbacks.single().runMode)
            assertEquals(SessionRunMode.LINUX.name, database.sessionDao().getById(session.id)?.runMode)
            repository.create(session)
            assertEquals(1, callbacks.size)

            val invalid = session.copy(id = "invalid", workspaceId = legacy.id)
            assertTrue(runCatching { repository.create(invalid) }.exceptionOrNull() is IllegalArgumentException)
            assertNull(database.sessionDao().getById(invalid.id))
            assertNull(graph.localWorkspaceBindings.read(invalid.id))
            assertEquals(1, callbacks.size)
        }
    }
}
