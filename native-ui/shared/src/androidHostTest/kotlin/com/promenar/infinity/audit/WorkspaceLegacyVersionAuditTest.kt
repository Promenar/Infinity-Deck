package com.promenar.infinity.audit

import com.promenar.infinity.data.local.db.entity.FileVersionEntity
import com.promenar.infinity.data.local.db.entity.SessionEntity
import com.promenar.infinity.data.repository.FileOperationRepository
import com.promenar.infinity.data.repository.TestWorkspaceFileOps
import com.promenar.infinity.data.repository.WorkspaceDeletionTransaction
import com.promenar.infinity.data.repository.WorkspaceRepository
import com.promenar.infinity.data.sync.realtime.realtimeTestDatabase
import com.promenar.infinity.infra.util.Sha256Utils
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

/**
 * AUD-07。androidMain 下的 data/repository/WorkspaceRepository.kt 以及
 * jvmSharedMain 下的 data/repository/FileOperationRepository.kt。
 * 永久删除应同时清理可读的旧版物理快照和对应的数据库版本行。
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class WorkspaceLegacyVersionAuditTest {
    @get:Rule
    val temporaryFolder = TemporaryFolder()

    @Test
    fun permanentDeleteRemovesReadableLegacyVersionSnapshot() = runBlocking {
        val db = realtimeTestDatabase()
        try {
            val directory = temporaryFolder.newFolder().canonicalFile
            val fileOps = TestWorkspaceFileOps()
            val workspace = WorkspaceRepository(
                db.fileEntryDao(), db.workspaceSeqDao(), fileOps = fileOps,
                deleteCommitter = WorkspaceDeletionTransaction(db)::delete,
            )
            db.sessionDao().insert(SessionEntity(
                id = "legacy-file-session", agentId = "agent", workspacePath = directory.path,
                createdAt = 1, updatedAt = 1,
            ))
            val root = workspace.ensureSessionRoot("legacy-file-session")
            val file = workspace.createFileInWorkspace(root.uuid, "legacy-file", "note.txt", "现在的内容", root.uuid, "/note.txt")
            workspace.confirmCreatedEntry(root.uuid, file.uuid)
            val snapshot = File(root.physicalRootPath, ".nexara_versions/${root.uuid}/${file.uuid}/old.snapshot")
            check(snapshot.parentFile!!.mkdirs())
            snapshot.writeText("历史正文")
            val hash = Sha256Utils.hashFile(snapshot)
            db.fileVersionDao().insert(FileVersionEntity(
                id = "legacy-version", fileUuid = file.uuid, workspaceRootUuid = root.uuid,
                hash = hash, contentPath = snapshot.absolutePath, createdAt = 2,
            ))
            val operations = FileOperationRepository(db.fileEntryDao(), db.fileVersionDao(), fileOps)
            assertTrue(operations.diffFile(root.uuid, file.uuid, hash).hunks.isNotEmpty())

            workspace.permanentDelete(root.uuid, file.uuid)

            assertTrue(db.fileVersionDao().getByFile(root.uuid, file.uuid).isEmpty())
            assertFalse(File(root.physicalRootPath, "note.txt").exists())
            assertFalse(snapshot.exists())
        } finally {
            db.close()
        }
    }
}
