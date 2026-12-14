package com.promenar.infinity.data.sync.realtime

import com.google.common.truth.Truth.assertThat
import com.promenar.infinity.data.local.db.entity.SessionEntity
import com.promenar.infinity.data.local.db.entity.WorkspaceEntity
import com.promenar.infinity.data.sync.realtime.domain.LocalWorkspaceBindingStore
import com.promenar.infinity.data.workspace.WorkspaceSwitchResult
import com.promenar.infinity.data.workspace.switchSessionWorkspace
import com.promenar.infinity.data.sync.realtime.cas.CasObjectState
import com.promenar.infinity.data.sync.realtime.cas.CasObjectTooLargeException
import com.promenar.infinity.data.sync.realtime.cas.CasPathPolicy
import com.promenar.infinity.data.sync.realtime.cas.SmallObjectStore
import java.io.ByteArrayInputStream
import java.io.IOException
import java.nio.file.Files
import java.security.MessageDigest
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class WorkspaceAndCasStoreTest {
    @get:Rule
    val temp = TemporaryFolder()

    @Test
    fun `本机切换时工作区与绑定原子写入并能回退私有空间`(): Unit = runBlocking {
        DomainFixture().use { f ->
            val db = f.database
            val store = LocalWorkspaceBindingStore(db)
            val shared = WorkspaceEntity("shared", "shared", "本机", "/local/shared", 1)
            db.workspaceDao().insert(shared)
            db.sessionDao().insert(SessionEntity("s", "agent", createdAt = 1, updatedAt = 1))
            suspend fun switch(target: String?, fail: Boolean = false): WorkspaceSwitchResult =
                switchSessionWorkspace(
                    sessionId = "s", currentWorkspaceId = db.sessionDao().getById("s")?.workspaceId,
                    targetWorkspaceId = target, busy = false,
                    persist = {
                        if (fail) error("模拟写入失败")
                        val row = checkNotNull(db.sessionDao().getById("s"))
                        db.sessionDao().update(row.copy(workspaceId = it))
                    },
                    lookup = db.workspaceDao()::getById, localWorkspaceBindings = store,
                )

            assertThat(switch(shared.id, fail = true)).isInstanceOf(WorkspaceSwitchResult.Failed::class.java)
            assertThat(store.read("s")).isNull()
            assertThat(db.sessionDao().getById("s")?.workspaceId).isNull()
            assertThat(switch(shared.id)).isInstanceOf(WorkspaceSwitchResult.Switched::class.java)
            assertThat(store.read("s")?.workspaceId).isEqualTo(shared.id)
            assertThat(db.sessionDao().getById("s")?.workspaceId).isEqualTo(shared.id)
            assertThat(switch(null)).isInstanceOf(WorkspaceSwitchResult.Switched::class.java)
            assertThat(store.read("s")?.workspaceId).isNull()
            assertThat(db.sessionDao().getById("s")?.workspaceId).isNull()
        }
    }

    @Test
    fun `旧端外部工作区被忽略且远端墓碑不删除本机目录`(): Unit = runBlocking {
        DomainFixture().use { f ->
            f.ready()
            f.database.workspaceDao().insert(WorkspaceEntity("bound", WorkspaceEntity.KIND_SHARED, "本机", "/local/bound", 1))
            fun record(id: String, path: String, kind: String = "shared") = f.mutation(
                SyncDomain.WORKSPACE, id, "meta",
                """{"workspaceId":"$id","kind":"$kind","displayName":"对端","createdAt":1,"portableLocation":$path}""".encodeToByteArray(),
            )
            expectSyncFailure<IllegalArgumentException> { f.receive(record("unbound", "\"/remote/private\"")) }
            expectSyncFailure<IllegalArgumentException> { f.receive(record("project", "\"../逃逸\"", WorkspaceEntity.KIND_PROJECT)) }
            f.receive(record("unbound", "null"))
            f.receive(record("bound", "null"))
            f.receive(record("linux", "null", WorkspaceEntity.KIND_LINUX_HOME))
            f.receive(f.deleted(record("bound", "null"), 20, "meta"))
            f.receive(record("project", "\"demo\"", WorkspaceEntity.KIND_PROJECT))
            f.receive(record("branch-shared:root", "\"root\"", "branch_shared"))
            assertThat(f.database.workspaceDao().getById("unbound")).isNull()
            assertThat(f.database.workspaceDao().getById("bound")?.location).isEqualTo("/local/bound")
            assertThat(f.database.workspaceDao().getById("bound")?.displayName).isEqualTo("本机")
            assertThat(f.database.workspaceDao().getById("linux")).isNull()
            assertThat(f.database.workspaceDao().getById("project")?.location).isEqualTo("demo")
            assertThat(f.database.workspaceDao().getById("branch-shared:root")?.location).isEqualTo("root")
            assertThat(f.scalar("SELECT COUNT(*) FROM session_local_workspace_bindings")).isEqualTo(0)
        }
    }

    @Test
    fun `小对象清单复制后校验安装并物化到工作区`(): Unit = runBlocking {
        DomainFixture().use { sender ->
            DomainFixture().use { receiver ->
                sender.ready(receiver.device())
                receiver.ready(sender.device())
                val origin = temp.newFolder("源工作区").toPath()
                val target = temp.newFolder("目标工作区").toPath()
                val sourceCas = SmallObjectStore(sender.database, temp.newFolder("源对象").toPath(), { origin })
                val targetCas = SmallObjectStore(receiver.database, temp.newFolder("目标对象").toPath(), { target })
                val bytes = "可移植文件".encodeToByteArray()
                val input = Files.write(origin.resolve("稿件.md"), bytes)
                val manifest = sourceCas.ingestLocalFile("owner", "目录/稿件.md", input, "text/markdown")
                sender.store.commitLocal(LocalMutationBatch(SyncLane.DATA, SyncDomain.CAS_MANIFEST, listOf(manifest)))
                sender.transferTo(receiver, SyncLane.DATA)
                val hash = hash(bytes)
                assertThat(targetCas.queryRefStatus("owner", "目录/稿件.md")).isEqualTo(CasObjectState.MISSING)
                assertThat(targetCas.listMissingObjects().map { it.sha256 }).containsExactly(hash)
                checkNotNull(sourceCas.openObject(hash)).use { targetCas.installIncomingObject(hash, bytes.size.toLong(), it) }
                assertThat(Files.readAllBytes(target.resolve("目录/稿件.md")).toList()).containsExactlyElementsIn(bytes.toList()).inOrder()
                assertThat(targetCas.queryRefStatus("owner", "目录/稿件.md")).isEqualTo(CasObjectState.INSTALLED)
                assertThat(targetCas.listMissingObjects()).isEmpty()
            }
        }
    }

    @Test
    fun `超限坏摘要短流和超长流均有边界且清理临时文件`(): Unit = runBlocking {
        DomainFixture(maxObjectBytes = 4).use { f ->
            f.ready()
            val root = temp.newFolder("对象库").toPath()
            val cas = SmallObjectStore(f.database, root, { null }, maxObjectBytes = 4)
            val oversized = "超限文件".encodeToByteArray()
            val source = Files.write(temp.newFile("大文件").toPath(), oversized)
            expectSyncFailure<CasObjectTooLargeException> { cas.ingestLocalFile("owner", "over.txt", source) }
            val sha = hash(oversized)
            f.receive(f.mutation(SyncDomain.CAS_MANIFEST, "owner", "over.txt",
                """{"sha256":"$sha","byteSize":${oversized.size},"mimeType":null,"modifiedAtMs":0}""".encodeToByteArray()))
            assertThat(cas.queryRefStatus("owner", "over.txt")).isEqualTo(CasObjectState.OVERSIZED)
            assertThat(cas.listMissingObjects()).isEmpty()
            expectSyncFailure<CasObjectTooLargeException> {
                cas.installIncomingObject(sha, oversized.size.toLong(), ByteArrayInputStream(oversized))
            }
            val small = byteArrayOf(1, 2, 3)
            expectSyncFailure<IOException> { cas.installIncomingObject("0".repeat(64), 3, ByteArrayInputStream(small)) }
            expectSyncFailure<IOException> { cas.installIncomingObject(hash(small), 3, ByteArrayInputStream(byteArrayOf(1))) }
            expectSyncFailure<IOException> { cas.installIncomingObject(hash(small), 2, ByteArrayInputStream(small)) }
            assertThat(cas.openObject(hash(small))).isNull()
            assertThat(f.scalar("SELECT COUNT(*) FROM sync_cas_objects WHERE state = 2")).isEqualTo(0)
            Files.list(root.resolve("tmp")).use { assertThat(it.count()).isEqualTo(0L) }
        }
    }

    @Test
    fun `路径穿越保留目录和父目录或最终目标符号链接均被拦截`(): Unit = runBlocking {
        DomainFixture().use { f ->
            f.ready()
            val owner = temp.newFolder("工作区").toPath()
            val external = temp.newFolder("外部").toPath()
            val root = temp.newFolder("内容").toPath()
            val cas = SmallObjectStore(f.database, root, { owner })
            val linkParent = Files.createSymbolicLink(owner.resolve("父链接"), external)
            val externalFile = Files.write(external.resolve("已存在"), byteArrayOf(9))
            val linkTarget = Files.createSymbolicLink(owner.resolve("目标链接"), externalFile)
            for (path in listOf("../越界", "目录/../越界", ".infinity/私有", "目录//空", "/绝对", "C:/驱动器")) {
                expectSyncFailure<IllegalArgumentException> { CasPathPolicy.validateRelativePath(path) }
            }
            expectSyncFailure<IOException> { cas.resolveSafeTarget(owner, "父链接/新文件") }
            expectSyncFailure<IOException> { cas.resolveSafeTarget(owner, "目标链接") }

            val bytes = byteArrayOf(1, 2, 3)
            f.receive(f.mutation(SyncDomain.CAS_MANIFEST, "owner", "父链接/新文件",
                """{"sha256":"${hash(bytes)}","byteSize":3,"mimeType":null,"modifiedAtMs":0}""".encodeToByteArray()))
            expectSyncFailure<IOException> { cas.installIncomingObject(hash(bytes), 3, ByteArrayInputStream(bytes)) }
            assertThat(Files.exists(external.resolve("新文件"))).isFalse()
            assertThat(Files.readAllBytes(externalFile).toList()).containsExactly(9.toByte())
            assertThat(Files.isSymbolicLink(linkParent)).isTrue()
            assertThat(Files.isSymbolicLink(linkTarget)).isTrue()
        }
    }

    private fun hash(bytes: ByteArray) =
        MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it.toInt() and 0xff) }
}
