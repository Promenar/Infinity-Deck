package com.promenar.infinity.data.session

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import com.promenar.infinity.data.local.db.InfinityDatabase
import com.promenar.infinity.data.local.db.entity.WorkspaceMutationEntity
import com.promenar.infinity.data.local.db.entity.WorkspaceMutationPayload
import com.promenar.infinity.data.local.db.entity.WorkspaceMutationPayloadCodec
import com.promenar.infinity.data.local.db.entity.WorkspaceMutationType
import com.promenar.infinity.infra.util.Sha256Utils
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.nio.file.Paths
import java.nio.file.Files

@RunWith(AndroidJUnit4::class)
@Config(sdk = [33])
class RoomSessionDeletionTransactionTest {
    private lateinit var database: InfinityDatabase

    @Test
    fun `工作区删除事务保留分支消息并解除父引用`() = runBlocking {
        seedAllRelations()
        val child = com.promenar.infinity.data.local.db.entity.SessionEntity("child", "agent", createdAt = 1, updatedAt = 2,
            parentSessionId = SESSION, branchPlanJson = "{}", worktreeDirectory = "/project/feature", worktreeBranch = "feature")
        database.sessionDao().insert(child)
        database.messageDao().insert(com.promenar.infinity.data.local.db.entity.MessageEntity("child-message", "child", "user", "保留分支消息", createdAt = 2))
        val raw = WorkspaceMutationPayloadCodec.encode(WorkspaceMutationPayload(
            sourceRelativePath = "root", targetRelativePath = ".infinity_session_deletions/branch-delete",
            databaseTargetUuid = SESSION, expectedSha256 = "identity"))
        database.workspaceMutationDao().insert(WorkspaceMutationEntity(operationId = "branch-delete", workspaceRootUuid = ROOT,
            operationType = WorkspaceMutationType.DELETE, payload = raw, payloadDigest = Sha256Utils.hash(raw), createdAt = 1, updatedAt = 1))

        RoomSessionDeletionTransaction(database).delete(target(), "branch-delete")

        assertThat(database.sessionDao().getById("child")).isEqualTo(child.copy(parentSessionId = null, parentSessionDeleted = true))
        assertThat(database.messageDao().getById("child-message")!!.content).isEqualTo("保留分支消息")
        assertThat(database.sessionDao().getById(SESSION)).isNull()
    }

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        database = Room.inMemoryDatabaseBuilder(context, InfinityDatabase::class.java)
            .allowMainThreadQueries()
            .build()
    }

    @After
    fun tearDown() = database.close()

    @Test
    fun `事务显式删除会话全部关联数据并保留已提交journal`() = runBlocking {
        seedAllRelations()
        val payload = WorkspaceMutationPayload(
            sourceRelativePath = "root",
            targetRelativePath = ".infinity_session_deletions/op",
            databaseTargetUuid = SESSION,
            expectedSha256 = "identity",
        )
        val raw = WorkspaceMutationPayloadCodec.encode(payload)
        database.workspaceMutationDao().insert(
            WorkspaceMutationEntity(
                operationId = "op",
                workspaceRootUuid = ROOT,
                operationType = WorkspaceMutationType.DELETE,
                payload = raw,
                payloadDigest = Sha256Utils.hash(raw),
                createdAt = 1,
                updatedAt = 1,
            ),
        )

        val kept = com.promenar.infinity.data.local.db.entity.WorkspaceEntity("kept", "project", "保留文件", "session-20261024-0809", 1)
        RoomSessionDeletionTransaction(database).deleteKeepingFiles(target(), "op") {
            database.workspaceDao().insert(kept)
        }
        assertThat(database.workspaceDao().getById("kept")).isEqualTo(kept)

        listOf(
            "sessions", "messages", "attachments", "vectors", "vectors_fts",
            "context_summaries", "document_tags", "kg_nodes", "kg_edges", "kg_evidence", "kg_collection_members", "kg_collections", "kg_jit_cache_sources", "kg_jit_cache",
            "vectorization_tasks", "audit_logs", "artifacts", "workspace_files", "task_nodes",
            "tool_execution_ledger", "file_versions",
        ).forEach { table ->
            assertThat(count(table)).isEqualTo(0)
        }
        assertThat(database.workspaceMutationDao().get("op")?.state?.name)
            .isEqualTo("DB_COMMITTED")
    }

    @Test
    fun `无工作区会话只清理会话关联数据并保留独立工作区记录`() = runBlocking {
        seedAllRelations()
        database.openHelper.writableDatabase.execSQL(
            "UPDATE sessions SET workspace_path = NULL, workspace_root_uuid = NULL WHERE id = '$SESSION'",
        )

        assertThat(RoomSessionDeletionTransaction(database).deleteWithoutWorkspace(SESSION)).isTrue()

        listOf(
            "sessions", "messages", "attachments", "vectors", "context_summaries",
            "kg_nodes", "kg_edges", "kg_evidence", "kg_collection_members", "kg_collections", "kg_jit_cache_sources", "vectorization_tasks", "audit_logs", "artifacts",
            "task_nodes", "tool_execution_ledger", "file_versions",
        ).forEach { table -> assertThat(count(table)).isEqualTo(0) }
        assertThat(count("workspace_files")).isEqualTo(2)
        assertThat(count("document_tags")).isEqualTo(1)
    }

    @Test
    fun `不存在或身份不匹配的journal使整个删除事务回滚`() = runBlocking {
        seedAllRelations()
        val failure = runCatching {
            RoomSessionDeletionTransaction(database).delete(target(), "missing-op")
        }.exceptionOrNull()

        assertThat(failure).isNotNull()
        assertThat(count("sessions")).isEqualTo(1)
        assertThat(count("workspace_files")).isEqualTo(2)
        assertThat(count("tool_execution_ledger")).isEqualTo(1)
    }

    @Test
    fun `保留登记与删除数据库事务一起回滚`() = runBlocking {
        seedAllRelations()
        val kept = com.promenar.infinity.data.local.db.entity.WorkspaceEntity("kept", "project", "保留文件", "session-20261024-0809", 1)
        val payload = WorkspaceMutationPayloadCodec.encode(WorkspaceMutationPayload(
            sourceRelativePath = "root", targetRelativePath = ".infinity_session_deletions/promote-op",
            databaseTargetUuid = SESSION, expectedSha256 = "identity"))
        database.workspaceMutationDao().insert(WorkspaceMutationEntity(
            operationId = "promote-op", workspaceRootUuid = ROOT, operationType = WorkspaceMutationType.DELETE,
            payload = payload, payloadDigest = Sha256Utils.hash(payload), createdAt = 1, updatedAt = 1))
        database.openHelper.writableDatabase.execSQL("""CREATE TRIGGER deny_promote_delete BEFORE DELETE ON sessions
            BEGIN SELECT RAISE(ABORT, '注入提交失败'); END""")
        val failure = runCatching {
            RoomSessionDeletionTransaction(database).deleteKeepingFiles(target(), "promote-op") {
                com.promenar.infinity.data.files.UnifiedResourceRegistry(database).registerWorkspace(kept)
            }
        }.exceptionOrNull()
        assertThat(failure).isNotNull()
        assertThat(database.workspaceDao().getById("kept")).isNull()
        assertThat(count("resources")).isEqualTo(0)
        assertThat(database.sessionDao().getById(SESSION)).isNotNull()
    }

    @Test
    fun `知识库归档提交失败清理暂存和登记并保留会话文件`() = runBlocking {
        val base = Files.createTempDirectory("session-archive").toFile().canonicalFile.toPath()
        try {
            val source = Files.createDirectory(base.resolve("root"))
            val knowledge = Files.createDirectory(base.resolve("knowledge"))
            Files.writeString(source.resolve("note.txt"), "待归档")
            seedAllRelations(rootPath = source.toString())
            val root = com.promenar.infinity.data.local.db.entity.FileEntry(
                uuid = "kb-root", workspaceRootUuid = "kb-root", parentUuid = null, name = "知识库",
                hash = "knowledge-identity", isDirectory = true, physicalRootPath = knowledge.toString(),
                materializedPath = "/", createdAt = 1, updatedAt = 1,
            )
            database.fileEntryDao().insertAbort(root)
            val retention = com.promenar.infinity.data.workspace.SessionKnowledgeRetention(
                database, { root }, { _, _ -> }, com.promenar.infinity.data.rag.FileIndexEventSink.None,
                fileSystem = com.promenar.infinity.data.storage.JvmBoundRealPathFileSystem(),
            )
            val target = target(source.toString())
            val kept = checkNotNull(retention.prepare(target, "示例会话"))
            val payload = WorkspaceMutationPayloadCodec.encode(WorkspaceMutationPayload(
                sourceRelativePath = "root", targetRelativePath = ".infinity_session_deletions/archive-op",
                databaseTargetUuid = SESSION, expectedSha256 = "identity"))
            database.workspaceMutationDao().insert(WorkspaceMutationEntity(
                operationId = "archive-op", workspaceRootUuid = ROOT, operationType = WorkspaceMutationType.DELETE,
                payload = payload, payloadDigest = Sha256Utils.hash(payload), createdAt = 1, updatedAt = 1))
            database.openHelper.writableDatabase.execSQL("""CREATE TRIGGER deny_archive_delete BEFORE DELETE ON sessions
                BEGIN SELECT RAISE(ABORT, '注入提交失败'); END""")
            assertThat(count("resource_file_ops")).isEqualTo(1)
            assertThat(runCatching {
                kept.aroundCommit {
                    RoomSessionDeletionTransaction(database).deleteKeepingFiles(target, "archive-op", kept.register)
                }
            }.exceptionOrNull()).isNotNull()
            kept.rollback()
            assertThat(database.sessionDao().getById(SESSION)).isNotNull()
            assertThat(Files.readString(source.resolve("note.txt"))).isEqualTo("待归档")
            assertThat(knowledge.toFile().list().orEmpty().toList()).isEmpty()
            assertThat(database.fileEntryDao().getAllStatesByWorkspaceRootForCleanup(root.uuid)).containsExactly(root)
            assertThat(count("resource_file_ops")).isEqualTo(0)
        } finally { base.toFile().deleteRecursively() }
    }

    @Test
    fun `归档提交后重启补投知识索引并结清操作日志`() = runBlocking<Unit> {
        val base = Files.createTempDirectory("archive-recovery").toFile().canonicalFile.toPath()
        try {
            val source = Files.createDirectory(base.resolve("root"))
            val knowledge = Files.createDirectory(base.resolve("knowledge"))
            Files.writeString(source.resolve("note.txt"), "归档内容")
            seedAllRelations(rootPath = source.toString())
            val root = com.promenar.infinity.data.local.db.entity.FileEntry(
                uuid = "kb-root", workspaceRootUuid = "kb-root", parentUuid = null, name = "知识库",
                hash = "knowledge-identity", isDirectory = true, physicalRootPath = knowledge.toString(),
                materializedPath = "/", createdAt = 1, updatedAt = 1,
            )
            database.fileEntryDao().insertAbort(root)
            val indexed = mutableListOf<com.promenar.infinity.data.rag.FileIndexEvent>()
            fun retention() = com.promenar.infinity.data.workspace.SessionKnowledgeRetention(
                database, { root }, { _, _ -> }, com.promenar.infinity.data.rag.FileIndexEventSink { indexed += it },
                fileSystem = com.promenar.infinity.data.storage.JvmBoundRealPathFileSystem(),
            )
            val target = target(source.toString())
            val payload = WorkspaceMutationPayloadCodec.encode(WorkspaceMutationPayload(
                sourceRelativePath = "root", targetRelativePath = ".infinity_session_deletions/archive-op",
                databaseTargetUuid = SESSION, expectedSha256 = "identity"))
            database.workspaceMutationDao().insert(WorkspaceMutationEntity(
                operationId = "archive-op", workspaceRootUuid = ROOT, operationType = WorkspaceMutationType.DELETE,
                payload = payload, payloadDigest = Sha256Utils.hash(payload), createdAt = 1, updatedAt = 1))
            val kept = checkNotNull(retention().prepare(target, "示例会话"))
            val returnFailure = runCatching {
                kept.aroundCommit {
                    RoomSessionDeletionTransaction(database).deleteKeepingFiles(target, "archive-op", kept.register)
                    throw kotlinx.coroutines.CancellationException("注入提交后的取消")
                }
            }.exceptionOrNull()
            assertThat(returnFailure).isInstanceOf(kotlinx.coroutines.CancellationException::class.java)
            kept.rollback()
            assertThat(database.sessionDao().getById(SESSION)).isNull()
            assertThat(indexed).isEmpty()
            val path = checkNotNull(kept.archivePath).removePrefix("/")
            assertThat(Files.readString(knowledge.resolve(path).resolve("note.txt"))).isEqualTo("归档内容")
            assertThat(count("resource_file_ops")).isEqualTo(1)

            retention().recoverPhysical()
            retention().resumeIndexing()
            retention().resumeIndexing()
            assertThat(indexed).hasSize(1)
            assertThat(count("resource_file_ops")).isEqualTo(0)
            assertThat(knowledge.toFile().list().orEmpty().toList()).containsExactly(path)
        } finally { base.toFile().deleteRecursively() }
    }

    @Test
    fun `数据库删除事务拒绝payload stage与row operationId错配`() = runBlocking {
        seedAllRelations()
        val raw = WorkspaceMutationPayloadCodec.encode(
            WorkspaceMutationPayload(
                sourceRelativePath = "root",
                targetRelativePath = ".infinity_session_deletions/op-b",
                databaseTargetUuid = SESSION,
                expectedSha256 = "identity",
            ),
        )
        database.workspaceMutationDao().insert(
            WorkspaceMutationEntity(
                operationId = "op-a",
                workspaceRootUuid = ROOT,
                operationType = WorkspaceMutationType.DELETE,
                payload = raw,
                payloadDigest = Sha256Utils.hash(raw),
                createdAt = 1,
                updatedAt = 1,
            ),
        )

        assertThat(runCatching { RoomSessionDeletionTransaction(database).delete(target(), "op-a") }.exceptionOrNull())
            .isNotNull()
        assertThat(count("sessions")).isEqualTo(1)
        assertThat(count("workspace_files")).isEqualTo(2)
        assertThat(database.workspaceMutationDao().get("op-a")?.state?.name).isEqualTo("PREPARED")
    }

    @Test
    fun `完整journal删除同时清理工作区树及物理版本快照`() = runBlocking {
        val parent = Files.createTempDirectory("session-delete-parent")
        val root = Files.createDirectories(parent.resolve("root"))
        val snapshot = Files.createDirectories(root.resolve(".infinity_versions").resolve(ROOT))
            .resolve("version.snapshot")
        Files.write(snapshot, "version".toByteArray())
        Files.write(root.resolve("doc.txt"), "doc".toByteArray())
        seedAllRelations(root.toString(), snapshot.toString())
        val target = target(root.toString())
        val journal = RoomSessionWorkspaceMutationJournal(
            database = database,
            workspaceParent = parent,
            operationIdFactory = { "physical-op" },
            verifyIdentity = { _, _ -> },
        )

        val staged = journal.stage(target)
        RoomSessionDeletionTransaction(database).delete(target, staged.operationId)
        journal.complete(staged)

        assertThat(Files.exists(root)).isFalse()
        assertThat(Files.exists(snapshot)).isFalse()
        assertThat(database.workspaceMutationDao().get("physical-op")).isNull()
        Files.deleteIfExists(parent.resolve(".infinity_session_deletions"))
        Files.deleteIfExists(parent)
        Unit
    }

    @Test
    fun `身份marker删除后收尾IO失败仍可由DB_COMMITTED journal恢复`() = runBlocking<Unit> {
        val parent = Files.createTempDirectory("session-delete-partial")
        val root = Files.createDirectories(parent.resolve("root"))
        val marker = root.resolve(".infinity_root_identity")
        Files.write(marker, "identity".toByteArray())
        Files.write(root.resolve("payload.txt"), "payload".toByteArray())
        seedAllRelations(root.toString(), root.resolve("version.snapshot").toString())
        val target = target(root.toString())
        val journal = RoomSessionWorkspaceMutationJournal(
            database = database,
            workspaceParent = parent,
            operationIdFactory = { "partial-op" },
            verifyIdentity = { _, _ -> },
            afterIdentityMarkerDeleted = { throw java.io.IOException("after marker") },
        )
        val staged = journal.stage(target)
        RoomSessionDeletionTransaction(database).delete(target, staged.operationId)

        assertThat(runCatching { journal.complete(staged) }.exceptionOrNull())
            .isInstanceOf(java.io.IOException::class.java)
        val stagedRoot = parent.resolve(".infinity_session_deletions/partial-op")
        assertThat(Files.exists(stagedRoot)).isTrue()
        assertThat(Files.exists(stagedRoot.resolve(marker.fileName))).isFalse()
        val recovery = com.promenar.infinity.data.repository.WorkspaceMutationRecoveryCoordinator(
            workspaceParent = parent,
            loadUnfinished = { database.workspaceMutationDao().getUnfinished() },
            sessionExists = { false },
            deletePrepared = { check(database.workspaceMutationDao().deletePrepared(it) == 1) },
            deleteCommitted = { check(database.workspaceMutationDao().deleteCommitted(it) == 1) },
            verifyRootIdentity = { _, _ -> error("marker 已删时应使用 durable staging ownership") },
        )

        recovery.recoverOrThrow()

        assertThat(Files.exists(stagedRoot)).isFalse()
        assertThat(database.workspaceMutationDao().get("partial-op")).isNull()
        Files.deleteIfExists(parent.resolve(".infinity_session_deletions"))
        Files.deleteIfExists(parent)
    }

    @Test
    fun `物理收尾拒绝payload stage与row operationId错配`() = runBlocking<Unit> {
        val parent = Files.createTempDirectory("session-delete-mismatch")
        val root = Files.createDirectories(parent.resolve("root"))
        Files.write(root.resolve("sentinel.txt"), "keep".toByteArray())
        seedAllRelations(root.toString())
        val journal = RoomSessionWorkspaceMutationJournal(
            database = database,
            workspaceParent = parent,
            operationIdFactory = { "op-a" },
            verifyIdentity = { _, _ -> },
        )
        val staged = journal.stage(target(root.toString()))
        check(database.workspaceMutationDao().markDbCommitted(staged.operationId, 2) == 1)
        val mismatchedRaw = WorkspaceMutationPayloadCodec.encode(
            WorkspaceMutationPayload(
                sourceRelativePath = "root",
                targetRelativePath = ".infinity_session_deletions/op-b",
                databaseTargetUuid = SESSION,
                expectedSha256 = "identity",
            ),
        )
        database.openHelper.writableDatabase.execSQL(
            "UPDATE workspace_mutations SET payload = ?, payload_digest = ? WHERE operation_id = ?",
            arrayOf(mismatchedRaw, Sha256Utils.hash(mismatchedRaw), staged.operationId),
        )
        val stagedRoot = parent.resolve(".infinity_session_deletions/op-a")

        assertThat(runCatching { journal.complete(staged) }.exceptionOrNull()).isNotNull()
        assertThat(Files.readAllBytes(stagedRoot.resolve("sentinel.txt")).toString(Charsets.UTF_8)).isEqualTo("keep")
        assertThat(database.workspaceMutationDao().get("op-a")).isNotNull()

        Files.walk(stagedRoot).sorted(Comparator.reverseOrder()).forEach(Files::deleteIfExists)
        Files.deleteIfExists(parent.resolve(".infinity_session_deletions"))
        Files.deleteIfExists(parent)
    }

    @Test
    fun `物理收尾拒绝journal payload摘要损坏`() = runBlocking<Unit> {
        val parent = Files.createTempDirectory("session-delete-digest")
        val root = Files.createDirectories(parent.resolve("root"))
        Files.write(root.resolve("sentinel.txt"), "keep".toByteArray())
        seedAllRelations(root.toString())
        val journal = RoomSessionWorkspaceMutationJournal(
            database = database,
            workspaceParent = parent,
            operationIdFactory = { "digest-op" },
            verifyIdentity = { _, _ -> },
        )
        val staged = journal.stage(target(root.toString()))
        check(database.workspaceMutationDao().markDbCommitted(staged.operationId, 2) == 1)
        database.openHelper.writableDatabase.execSQL(
            "UPDATE workspace_mutations SET payload_digest = ? WHERE operation_id = ?",
            arrayOf("wrong-digest", staged.operationId),
        )
        val stagedRoot = parent.resolve(".infinity_session_deletions/digest-op")

        assertThat(runCatching { journal.complete(staged) }.exceptionOrNull()).isNotNull()
        assertThat(Files.readAllBytes(stagedRoot.resolve("sentinel.txt")).toString(Charsets.UTF_8)).isEqualTo("keep")
        assertThat(database.workspaceMutationDao().get("digest-op")).isNotNull()

        Files.walk(stagedRoot).sorted(Comparator.reverseOrder()).forEach(Files::deleteIfExists)
        Files.deleteIfExists(parent.resolve(".infinity_session_deletions"))
        Files.deleteIfExists(parent)
    }

    @Test
    fun `备份恢复容器与附加私有父目录支持解析、暂存回滚与完整提交清理`() = runBlocking<Unit> {
        val base = Files.createTempDirectory("session-delete-multi-root").toFile().canonicalFile.toPath()
        try {
            val primary = Files.createDirectories(base.resolve("session_workspaces"))
            val legacy = Files.createDirectories(base.resolve("workspaces"))
            val restoreBase = Files.createDirectories(base.resolve("no_backup/backup-restore-runtime-v1"))
            val txId = "restore-tx-android"
            val container = Files.createDirectories(restoreBase.resolve("restore-$txId"))
            Files.writeString(container.resolve(".restore-owner"), txId)

            val policy = SessionWorkspaceRootPolicy(
                workspaceParent = primary,
                restoreParent = restoreBase,
                additionalParents = mapOf("workspaces" to legacy),
            )
            val resolver = RoomSessionDeletionTargetResolver(
                database = database,
                workspaceParent = primary,
                verifyIdentity = { _, _ -> },
                rootPolicy = policy,
            )
            var opCounter = 0
            val journal = RoomSessionWorkspaceMutationJournal(
                database = database,
                workspaceParent = primary,
                operationIdFactory = { "op-${++opCounter}" },
                verifyIdentity = { _, _ -> },
                rootPolicy = policy,
            )

            // 1) 备份恢复目录：先 stage + rollback，再 stage + Room commit + complete
            val restoredRoot = Files.createDirectories(container.resolve("root-restored"))
            Files.writeString(restoredRoot.resolve("doc.txt"), "来自备份")
            seedAllRelations(
                rootPath = restoredRoot.toString(),
                versionPath = restoredRoot.resolve(".infinity_versions/$ROOT/version.snapshot").toString(),
            )
            val restoredTarget = checkNotNull(resolver.resolve(SESSION))
            assertThat(restoredTarget.sourceRelativePath).isEqualTo("backup-restore/restore-$txId/root-restored")
            val rolledBack = journal.stage(restoredTarget)
            assertThat(Files.exists(restoredRoot)).isFalse()
            journal.rollback(rolledBack)
            assertThat(Files.readString(restoredRoot.resolve("doc.txt"))).isEqualTo("来自备份")

            val staged = journal.stage(restoredTarget)
            RoomSessionDeletionTransaction(database).delete(restoredTarget, staged.operationId)
            journal.complete(staged)
            assertThat(Files.exists(restoredRoot)).isFalse()
            assertThat(database.sessionDao().getById(SESSION)).isNull()
            assertThat(database.workspaceMutationDao().getUnfinished()).isEmpty()
            assertThat(Files.readString(container.resolve(".restore-owner"))).isEqualTo(txId)

            // 2) Android 附加私有父目录（files/workspaces）：同样完整支持解析与删除
            database.openHelper.writableDatabase.execSQL("DELETE FROM tags")
            val legacyRoot = Files.createDirectories(legacy.resolve("legacy-session"))
            Files.writeString(legacyRoot.resolve("note.txt"), "旧目录")
            seedAllRelations(
                rootPath = legacyRoot.toString(),
                versionPath = legacyRoot.resolve(".infinity_versions/$ROOT/version.snapshot").toString(),
            )
            val legacyTarget = checkNotNull(resolver.resolve(SESSION))
            assertThat(legacyTarget.sourceRelativePath).isEqualTo("parent/workspaces/legacy-session")
            val legacyStaged = journal.stage(legacyTarget)
            RoomSessionDeletionTransaction(database).delete(legacyTarget, legacyStaged.operationId)
            journal.complete(legacyStaged)
            assertThat(Files.exists(legacyRoot)).isFalse()
            assertThat(database.sessionDao().getById(SESSION)).isNull()
        } finally {
            Files.walk(base).sorted(Comparator.reverseOrder()).forEach(Files::deleteIfExists)
        }
    }

    @Test
    fun `stage 移动失败且源仍在原位时自动撤销 PREPARED journal 避免阻断备份`() = runBlocking<Unit> {
        val base = Files.createTempDirectory("session-stage-rollback").toFile().canonicalFile.toPath()
        try {
            val primary = Files.createDirectories(base.resolve("session_workspaces"))
            val root = Files.createDirectories(primary.resolve("root-stage-fail"))
            Files.writeString(root.resolve("doc.txt"), "保留")
            // 用普通文件占据 .infinity_session_deletions，强制 Files.createDirectories 失败
            Files.writeString(primary.resolve(".infinity_session_deletions"), "occupied")
            seedAllRelations(
                rootPath = root.toString(),
                versionPath = root.resolve(".infinity_versions/$ROOT/version.snapshot").toString(),
            )
            val journal = RoomSessionWorkspaceMutationJournal(
                database = database,
                workspaceParent = primary,
                operationIdFactory = { "op-stage-fail" },
                verifyIdentity = { _, _ -> },
            )
            val target = SessionDeletionTarget(
                sessionId = SESSION,
                workspaceRootUuid = ROOT,
                physicalRoot = root,
                rootIdentity = "identity",
                fileUuids = listOf(ROOT, FILE),
                sourceRelativePath = "root-stage-fail",
            )
            assertThat(runCatching { journal.stage(target) }.isFailure).isTrue()
            assertThat(Files.exists(root.resolve("doc.txt"))).isTrue()
            assertThat(database.workspaceMutationDao().getUnfinished()).isEmpty()
        } finally {
            Files.walk(base).sorted(Comparator.reverseOrder()).forEach(Files::deleteIfExists)
        }
    }

    @Test
    fun `目标解析拒绝跨父目录别名多会话共享同一物理根与越界版本快照`() = runBlocking<Unit> {
        val base = Files.createTempDirectory("session-resolver-alias").toFile().canonicalFile.toPath()
        try {
            val primary = Files.createDirectories(base.resolve("session_workspaces"))
            val alias = Files.createSymbolicLink(base.resolve("alias_workspaces"), primary)
            val root = Files.createDirectories(primary.resolve("shared-root"))
            val versionDir = Files.createDirectories(root.resolve(".infinity_versions/$ROOT"))
            val versionFile = Files.writeString(versionDir.resolve("v1.snapshot"), "ok")
            seedAllRelations(rootPath = root.toString(), versionPath = versionFile.toString())

            // 另一会话通过别名路径指向同一物理根时必须拒绝删除
            database.openHelper.writableDatabase.execSQL(
                "INSERT INTO sessions(id,agent_id,title,unread,is_pinned,created_at,updated_at,workspace_path,workspace_root_uuid) " +
                    "VALUES('other-session','agent','other',0,0,1,1,'${alias.resolve("shared-root")}','other-root')",
            )
            val resolver = RoomSessionDeletionTargetResolver(
                database = database,
                workspaceParent = primary,
                verifyIdentity = { _, _ -> },
            )
            assertThat(runCatching { resolver.resolve(SESSION) }.exceptionOrNull())
                .isInstanceOf(SecurityException::class.java)

            // 移走冲突会话后，若版本快照越出工作区则同样拒绝
            database.openHelper.writableDatabase.execSQL("DELETE FROM sessions WHERE id = 'other-session'")
            val outsideSnapshot = Files.writeString(base.resolve("outside.snapshot"), "bad")
            database.openHelper.writableDatabase.execSQL(
                "UPDATE file_versions SET content_path = ? WHERE id = 'version'",
                arrayOf(outsideSnapshot.toString()),
            )
            assertThat(runCatching { resolver.resolve(SESSION) }.exceptionOrNull())
                .isInstanceOf(SecurityException::class.java)

            // 恢复合法版本路径后解析通过
            database.openHelper.writableDatabase.execSQL(
                "UPDATE file_versions SET content_path = ? WHERE id = 'version'",
                arrayOf(versionFile.toString()),
            )
            assertThat(resolver.resolve(SESSION)?.physicalRoot).isEqualTo(root)
        } finally {
            Files.walk(base).sorted(Comparator.reverseOrder()).forEach(Files::deleteIfExists)
        }
    }

    private fun seedAllRelations(
        rootPath: String = "/tmp/root",
        versionPath: String = "/tmp/root/.infinity_versions/version.snapshot",
    ) {
        val db = database.openHelper.writableDatabase
        db.execSQL("INSERT INTO sessions(id,agent_id,title,unread,is_pinned,created_at,updated_at,workspace_path,workspace_root_uuid) VALUES('$SESSION','agent','title',0,0,1,1,'$rootPath','$ROOT')")
        db.execSQL("INSERT INTO workspace_files(uuid,workspace_root_uuid,parent_uuid,name,hash,size_bytes,is_directory,physical_root_path,materialized_path,vector_version,kg_version,in_recycle_bin,created_at,updated_at) VALUES('$ROOT','$ROOT',NULL,'root','identity',0,1,'$rootPath','/',1,1,0,1,1)")
        db.execSQL("INSERT INTO workspace_files(uuid,workspace_root_uuid,parent_uuid,name,hash,mime_type,size_bytes,is_directory,physical_root_path,materialized_path,vector_version,kg_version,in_recycle_bin,created_at,updated_at) VALUES('$FILE','$ROOT','$ROOT','doc.txt','hash','text/plain',4,0,'$rootPath','/doc.txt',1,1,0,1,1)")
        db.execSQL("INSERT INTO messages(id,session_id,role,content,created_at) VALUES('$MESSAGE','$SESSION','assistant','content',1)")
        db.execSQL("INSERT INTO attachments(id,message_id,type,uri) VALUES('attachment','$MESSAGE','file','uri')")
        db.execSQL("INSERT INTO vectors(id,doc_id,session_id,content,embedding,metadata,start_message_id,end_message_id,created_at,file_uuid) VALUES('vector','$FILE','$SESSION','content',X'00','{}','$MESSAGE','$MESSAGE',1,'$FILE')")
        db.execSQL("INSERT INTO context_summaries(id,session_id,start_message_id,end_message_id,summary_content,created_at) VALUES('summary','$SESSION','$MESSAGE','$MESSAGE','summary',1)")
        db.execSQL("INSERT INTO tags(id,name,color,created_at) VALUES('tag','tag','#fff',1)")
        db.execSQL("INSERT INTO document_tags(doc_id,tag_id,created_at) VALUES('$FILE','tag',1)")
        db.execSQL("INSERT INTO kg_collections(id,kind,title,root_ref,created_at) VALUES('work:$FILE','work','doc.txt','$FILE',1)")
        db.execSQL("INSERT INTO kg_collection_members(doc_id,collection_id) VALUES('$FILE','work:$FILE')")
        db.execSQL("INSERT INTO kg_nodes(id,name,type,normalized_name,created_at,collection_id) VALUES('node','node','entity','node',1,'work:$FILE')")
        db.execSQL("INSERT INTO kg_edges(id,source_id,target_id,relation,weight,normalized_relation,created_at,collection_id) VALUES('edge','node','node','rel',1.0,'rel',1,'work:$FILE')")
        db.execSQL("INSERT INTO kg_evidence(id,node_id,source_type,doc_id,session_id,content_hash,task_id,created_at,workspace_document) VALUES('node-evidence','node','document','$FILE','$SESSION','hash','fixture',1,1)")
        db.execSQL("INSERT INTO kg_evidence(id,edge_id,source_type,doc_id,session_id,content_hash,task_id,created_at,workspace_document) VALUES('edge-evidence','edge','document','$FILE','$SESSION','hash','fixture',1,1)")
        db.execSQL("INSERT INTO kg_jit_cache(cache_key,query_hash,chunk_ids_hash,result_json,created_at,expires_at) VALUES('cache','q','c','{}',1,2)")
        db.execSQL("INSERT INTO kg_jit_cache_sources(cache_key,doc_id,content_hash) VALUES('cache','$FILE','hash')")
        db.execSQL("INSERT INTO vectorization_tasks(id,type,status,doc_id,workspace_root_uuid,session_id,last_chunk_index,progress,skip_vectorization,content_truncated,target_epoch,created_at,updated_at) VALUES('vector-task','document_reference','pending','$FILE','$ROOT','$SESSION',0,0,0,0,1,1,1)")
        db.execSQL("INSERT INTO audit_logs(id,action,resource_type,session_id,status,created_at) VALUES('audit','delete','session','$SESSION','ok',1)")
        db.execSQL("INSERT INTO artifacts(id,type,title,content,session_id,message_id,created_at,updated_at) VALUES('artifact','text','title','body','$SESSION','$MESSAGE',1,1)")
        db.execSQL("INSERT INTO task_nodes(id,session_id,title,created_at,updated_at) VALUES('task','$SESSION','task',1,1)")
        db.execSQL("INSERT INTO task_nodes(id,session_id,parent_id,title,created_at,updated_at) VALUES('step','$SESSION','task','step',1,1)")
        db.execSQL("INSERT INTO tool_execution_ledger(session_id,assistant_message_id,tool_call_id,tool_name,runtime_tool_id,arguments_digest,definition_digest,requires_approval,status,created_at,updated_at) VALUES('$SESSION','$MESSAGE','call','tool','tool:id','args','definition',1,'PENDING_APPROVAL',1,1)")
        db.execSQL("INSERT INTO file_versions(id,file_uuid,workspace_root_uuid,hash,content_path,created_by_session_id,created_at) VALUES('version','$FILE','$ROOT','hash','$versionPath','$SESSION',1)")
    }

    private fun target(rootPath: String = "/tmp/root") = SessionDeletionTarget(
        sessionId = SESSION,
        workspaceRootUuid = ROOT,
        physicalRoot = Paths.get(rootPath),
        rootIdentity = "identity",
        fileUuids = listOf(ROOT, FILE),
    )

    private fun count(table: String): Long = database.openHelper.readableDatabase
        .query("SELECT COUNT(*) FROM $table").use { cursor ->
            check(cursor.moveToFirst())
            cursor.getLong(0)
        }

    companion object {
        private const val SESSION = "session-1"
        private const val ROOT = "root-1"
        private const val FILE = "file-1"
        private const val MESSAGE = "message-1"
    }
}
