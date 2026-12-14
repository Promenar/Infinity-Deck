package com.promenar.infinity.startup

import android.app.Application
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.google.common.truth.Truth.assertThat
import com.promenar.infinity.data.local.db.InfinityDatabase
import com.promenar.infinity.data.local.db.entity.*
import com.promenar.infinity.data.repository.*
import com.promenar.infinity.data.sync.realtime.DeviceId
import com.promenar.infinity.data.sync.realtime.LegacyRealtimeSessionRootRepair
import com.promenar.infinity.data.sync.realtime.SyncDomain
import com.promenar.infinity.data.sync.realtime.SyncLane
import com.promenar.infinity.data.sync.realtime.store.SessionLocalWorkspaceBindingEntity
import com.promenar.infinity.data.sync.realtime.store.SyncRecordEntity
import com.promenar.infinity.startup.diagnostics.DiagnosticRedactor
import com.promenar.infinity.infra.util.Sha256Utils
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.JsonPrimitive
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.nio.file.Files
import java.nio.file.Path
import java.util.UUID

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], application = Application::class)
class StartupWorkspaceRecoveryIntegrationTest {
    private lateinit var db: InfinityDatabase
    private lateinit var parent: Path
    private lateinit var manager: StartupIssueManager
    private lateinit var ops: TestWorkspaceFileOps
    private lateinit var workspace: WorkspaceRepository
    private lateinit var fileRecovery: WorkspaceFileMutationRecoveryCoordinator
    private lateinit var recovery: StartupWorkspaceRecovery
    private var reconciles = 0
    private val localDevice = DeviceId("1".repeat(64))
    private val remoteDevice = DeviceId("2".repeat(64))
    private val repairEvents = mutableListOf<Pair<String, Map<String, Any?>>>()

    @Before fun setup() = runTest {
        val app = ApplicationProvider.getApplicationContext<Application>()
        db = Room.inMemoryDatabaseBuilder(app, InfinityDatabase::class.java).allowMainThreadQueries().build()
        parent = Files.createTempDirectory("startup-isolated").toRealPath()
        manager = StartupIssueManager()
        StartupWriteBarrier.install(manager)
        ops = TestWorkspaceFileOps()
        for (id in listOf("broken", "healthy")) {
            val path = parent.resolve(id)
            Files.createDirectory(path)
            val identity = ops.ensureRoot(path)
            db.fileEntryDao().insertAbort(FileEntry(id, id, null, id, identity,
                isDirectory = true, physicalRootPath = path.toString(), materializedPath = "/", createdAt = 1, updatedAt = 1))
            manager.bindRoot(id, path.toFile().canonicalPath)
        }
        val bytes = "保留内容".toByteArray()
        ops.createFile(parent.resolve("broken"), listOf("source.txt"), bytes)
        ops.createFile(parent.resolve("broken"), listOf("target.txt"), "另一个文件".toByteArray())
        db.fileEntryDao().insertAbort(FileEntry("file", "broken", "broken", "source.txt", Sha256Utils.hash(bytes),
            mimeType = "text/plain", sizeBytes = bytes.size.toLong(), physicalRootPath = parent.resolve("broken").toString(),
            materializedPath = "/source.txt", createdAt = 1, updatedAt = 1))
        val payload = WorkspaceMutationPayloadCodec.encode(WorkspaceMutationPayload("source.txt", "target.txt", "file",
            db.fileEntryDao().getActiveByUuid("broken", "broken")!!.hash))
        db.workspaceMutationDao().insert(WorkspaceMutationEntity("op-conflict", "broken", WorkspaceMutationType.MOVE,
            payload = payload, payloadDigest = Sha256Utils.hash(payload), createdAt = 1, updatedAt = 1))
        workspace = WorkspaceRepository(db.fileEntryDao(), db.workspaceSeqDao(), fileOps = ops, defaultWorkspaceParent = parent.toFile())
        fileRecovery = WorkspaceFileMutationRecoveryCoordinator(db, ops)
        val sessions = WorkspaceMutationRecoveryCoordinator(parent, { db.workspaceMutationDao().getUnfinished() },
            { false }, { db.workspaceMutationDao().deletePrepared(it); Unit }, { db.workspaceMutationDao().deleteCommitted(it); Unit }, { _, _ -> })
        recovery = StartupWorkspaceRecovery(db, manager, fileRecovery, sessions,
            LegacyWorkspaceRootAdoptionCoordinator(parent.toFile(), parent.toFile(), db.sessionDao(), db.fileEntryDao(), workspace),
            workspace,
            repairLegacyRealtimeRoots = {
                LegacyRealtimeSessionRootRepair(db, listOf(parent, parent.resolve("workspaces")),
                    localDeviceId = { localDevice },
                    recordDiagnostic = { event, fields -> repairEvents += event to fields },
                ).recover()
            },
        )
    }

    @After fun cleanup() {
        StartupWriteBarrier.resetForTesting()
        db.close()
        parent.toFile().deleteRecursively()
    }

    @Test fun `冷启清除有远端账本证据的两种悬空引用并允许本机首次认领`() = runTest {
        val independent = insertDanglingSession("independent")
        val fromMeta = insertDanglingSession("from-meta", meta = true)
        var writers = false
        PostBackupStartupRecoverySequence({ recovery.recover() }, {}, {}, { writers = true }, {}).runOrThrow()

        assertThat(writers).isTrue()
        for ((sessionId, oldRoot) in listOf("independent" to independent, "from-meta" to fromMeta)) {
            assertThat(db.sessionDao().getById(sessionId)?.workspaceRootUuid).isNull()
            assertThat(manager.isSessionIsolated(sessionId)).isFalse()
            val root = workspace.ensureSessionRoot(sessionId)
            assertThat(root.uuid).isNotEqualTo(oldRoot)
            assertThat(db.sessionDao().getById(sessionId)?.workspaceRootUuid).isEqualTo(root.uuid)
            assertThat(db.sessionDao().getById(sessionId)?.workspacePath).isEqualTo(root.physicalRootPath)
        }
        recovery.recover()
        assertThat(repairEvents).hasSize(2)
        val (event, fields) = repairEvents.first()
        assertThat(DiagnosticRedactor.isStructuredEvent(event)).isTrue()
        val projected = DiagnosticRedactor.projectStructuredFields(
            event, fields.mapValues { JsonPrimitive(it.value.toString()) } + ("sessionId" to JsonPrimitive("independent")),
        )
        assertThat(projected).containsExactly(
            "action", JsonPrimitive("清除旧版同步私有根引用"), "outcome", JsonPrimitive("成功"),
        )
    }

    @Test fun `发现本机痕迹或缺乏精确远端证据时保留根引用并隔离`() = runTest {
        val foreign = insertDanglingSession("has-path", path = parent.resolve("local").toString())
        val noEvidence = insertDanglingSession("no-evidence", writer = null)
        val local = insertDanglingSession("local-writer", writer = localDevice)
        val mismatch = insertDanglingSession("different-root", evidenceRoot = UUID.randomUUID().toString())
        val defaultPath = insertDanglingSession("default-directory")
        Files.createDirectory(parent.resolve(Sha256Utils.hash("default-directory")))
        val legacyPath = insertDanglingSession("legacy-directory")
        Files.createDirectories(parent.resolve("workspaces/legacy-directory"))
        val unknownDisk = insertDanglingSession("root-symlink")
        Files.createSymbolicLink(parent.resolve(unknownDisk), parent.resolve("unavailable"))
        val branch = insertDanglingSession("branch")
        db.workspaceDao().insert(WorkspaceEntity("shared", "branch_shared", "共用", branch, 1))
        val file = insertDanglingSession("file-in-trash")
        val sample = db.fileEntryDao().getActiveByUuid("broken", "file")!!
        db.fileEntryDao().insertAbort(sample.copy(uuid = file, inRecycleBin = true, materializedPath = "/recycled"))
        val child = insertDanglingSession("child-only")
        db.fileEntryDao().insertAbort(sample.copy(uuid = "child", workspaceRootUuid = child))
        val bound = insertDanglingSession("has-binding")
        db.realtimeSyncDao().putWorkspaceBinding(SessionLocalWorkspaceBindingEntity("has-binding", null, "/local", 1))
        val duplicate = insertDanglingSession("has-peer-session")
        db.sessionDao().insert(SessionEntity("other", "agent", workspaceRootUuid = duplicate, createdAt = 1, updatedAt = 1))
        val journal = insertDanglingSession("has-journal")
        val payload = WorkspaceMutationPayloadCodec.encode(WorkspaceMutationPayload(
            "source", ".infinity_session_deletions/op-local", "has-journal",
        ))
        db.workspaceMutationDao().insert(WorkspaceMutationEntity(
            "op-local", "another-root", WorkspaceMutationType.DELETE, payload = payload,
            payloadDigest = Sha256Utils.hash(payload), createdAt = 1, updatedAt = 1,
        ))
        val rootJournal = insertDanglingSession("has-root-journal")
        db.workspaceMutationDao().insert(WorkspaceMutationEntity(
            "op-root", rootJournal, WorkspaceMutationType.MOVE, payload = payload,
            payloadDigest = Sha256Utils.hash(payload), createdAt = 1, updatedAt = 1,
        ))

        recovery.recover()

        val expected = mapOf("has-path" to foreign, "no-evidence" to noEvidence, "local-writer" to local,
            "different-root" to mismatch, "default-directory" to defaultPath, "legacy-directory" to legacyPath,
            "root-symlink" to unknownDisk, "branch" to branch, "file-in-trash" to file, "child-only" to child,
            "has-binding" to bound, "has-peer-session" to duplicate, "has-journal" to journal, "has-root-journal" to rootJournal)
        for ((sessionId, oldRoot) in expected) {
            assertThat(db.sessionDao().getById(sessionId)?.workspaceRootUuid).isEqualTo(oldRoot)
            assertThat(manager.isSessionIsolated(sessionId)).isTrue()
        }
        assertThat(manager.issues.value.filter { it.step == StartupStep.LEGACY_ADOPTION }.map { it.scope.id })
            .containsAtLeastElementsIn(expected.keys)
        assertThat(repairEvents).isEmpty()
    }

    @Test fun `条件置空保留后来认领或已更换的根`() = runTest {
        val oldRoot = insertDanglingSession("changed", writer = null)
        val dao = db.sessionDao()
        assertThat(dao.clearUnclaimedWorkspaceRoot("changed", UUID.randomUUID().toString())).isEqualTo(0)
        val newPath = parent.resolve("claimed").toString()
        db.fileEntryDao().canonicalizeSessionRootClaim("changed", oldRoot, newPath)
        assertThat(dao.clearUnclaimedWorkspaceRoot("changed", oldRoot)).isEqualTo(0)
        assertThat(dao.getById("changed")?.workspaceRootUuid).isEqualTo(oldRoot)
        assertThat(dao.getById("changed")?.workspacePath).isEqualTo(newPath)
    }

    private suspend fun insertDanglingSession(
        sessionId: String,
        meta: Boolean = false,
        path: String? = null,
        writer: DeviceId? = remoteDevice,
        evidenceRoot: String? = null,
    ): String {
        val root = UUID.randomUUID().toString()
        db.sessionDao().insert(SessionEntity(sessionId, "agent", workspaceRootUuid = root, workspacePath = path,
            createdAt = 1, updatedAt = 1))
        if (writer != null) {
            val evidence = evidenceRoot ?: root
            val payload = if (meta) """{"agentId":"agent","createdAt":1,"workspaceRootUuid":"$evidence"}""" else """"$evidence""""
            db.realtimeSyncDao().putRecord(SyncRecordEntity(
                SyncLane.DATA.code, SyncDomain.SESSION.code, sessionId, if (meta) "__meta__" else "workspace_root_uuid",
                1, writer.value, 1, payload.encodeToByteArray(),
            ))
        }
        return root
    }

    @Test fun `真实冲突journal进入局部隔离其它根可写故障根可读且读取不执行恢复`() = runTest {
        var writers = false
        PostBackupStartupRecoverySequence({ recovery.recover() }, {}, {}, { writers = true }, {}).runOrThrow()
        assertThat(writers).isTrue()
        assertThat(manager.issues.value.single().scope.id).isEqualTo("broken")
        assertThat(db.workspaceMutationDao().get("op-conflict")).isNotNull()
        assertThat(runCatching { workspace.createDirectoryInWorkspace("broken", "new", "new", "broken", "/new") }.exceptionOrNull())
            .isInstanceOf(StartupIsolationException::class.java)
        val healthy = workspace.createDirectoryInWorkspace("healthy", "new", "new", "healthy", "/new")
        assertThat(healthy.materializedPath).isEqualTo("/new")
        val readOps = object : WorkspaceFileOps by ops {
            override fun reconcileFile(root: Path, relative: List<String>, expectedHash: String) {
                reconciles++
                ops.reconcileFile(root, relative, expectedHash)
            }
        }
        val files = FileOperationRepository(db.fileEntryDao(), db.fileVersionDao(), fileOps = readOps)
        assertThat(files.readFileRange("broken", "file", null, null).content).isEqualTo("保留内容")
        assertThat(reconciles).isEqualTo(0)
        assertThat(parent.resolve("broken/target.txt").toFile().readText()).isEqualTo("另一个文件")
    }

    @Test fun `重试重新读取磁盘成功后解除隔离且不会删除用户文件`() = runTest {
        recovery.recover()
        val issue = manager.issues.value.single()
        assertThat(manager.resolve(issue.id, StartupIssueAction.RETRY)).isInstanceOf(StartupIssueResolution.Failed::class.java)
        Files.move(parent.resolve("broken/target.txt"), parent.resolve("saved-target.txt"))
        assertThat(manager.resolve(issue.id, StartupIssueAction.RETRY)).isEqualTo(StartupIssueResolution.Resolved)
        assertThat(manager.isRootIsolated("broken")).isFalse()
        assertThat(db.workspaceMutationDao().get("op-conflict")).isNull()
        assertThat(parent.resolve("saved-target.txt").toFile().readText()).isEqualTo("另一个文件")
    }

    @Test fun `确认放弃只清理journal保留两个现状文件并核验根一致性`() = runTest {
        recovery.recover()
        val issue = manager.issues.value.single()
        assertThat(manager.resolve(issue.id, StartupIssueAction.ABANDON)).isEqualTo(StartupIssueResolution.ConfirmationRequired)
        assertThat(manager.resolve(issue.id, StartupIssueAction.ABANDON, true)).isEqualTo(StartupIssueResolution.Resolved)
        assertThat(db.workspaceMutationDao().get("op-conflict")).isNull()
        assertThat(parent.resolve("broken/source.txt").toFile().readText()).isEqualTo("保留内容")
        assertThat(parent.resolve("broken/target.txt").toFile().readText()).isEqualTo("另一个文件")
    }
    @Test fun `无会话引用的物理别名根也不能绕过隔离`() = runTest {
        val original = db.fileEntryDao().getActiveByUuid("broken", "broken")!!
        db.fileEntryDao().insertAbort(original.copy(uuid = "alias", workspaceRootUuid = "alias"))
        recovery.recover()
        assertThat(manager.isRootIsolated("alias")).isTrue()
        assertThat(runCatching { workspace.createDirectoryInWorkspace("alias", "new", "new", "alias", "/new") }.exceptionOrNull())
            .isInstanceOf(StartupIsolationException::class.java)
        assertThat(db.workspaceMutationDao().get("op-conflict")).isNotNull()
    }
}
