package com.promenar.infinity.data.repository

import com.promenar.infinity.data.local.db.runInDatabaseTransaction
import com.promenar.infinity.data.local.db.InfinityDatabase
import com.promenar.infinity.data.rag.RoomDocumentArtifacts
import com.promenar.infinity.domain.ports.WorkspaceIndexCleaner

/** 将文件记录删除与全部派生数据清理纳入同一 Room 事务。物理文件由仓储先 stage，事务失败时统一回滚。 */
class WorkspaceDeletionTransaction(
    private val database: InfinityDatabase,
    private val beforeFileDelete: suspend () -> Unit = {},
) {
    private val indexCleaner: WorkspaceIndexCleaner = RoomDocumentArtifacts(database)

    suspend fun delete(workspaceRootUuid: String, fileUuids: List<String>) {
        database.runInDatabaseTransaction {
            fileUuids.forEach { fileUuid ->
                indexCleaner.clear(workspaceRootUuid, fileUuid, deleteTags = true)
            }
            database.vectorizationTaskDao().deleteByWorkspaceFiles(workspaceRootUuid, fileUuids)
            database.fileVersionDao().deleteByFiles(workspaceRootUuid, fileUuids)
            database.kgJitCacheDao().deleteAll()
            beforeFileDelete()
            database.fileEntryDao().deleteByUuids(workspaceRootUuid, fileUuids)
            if (fileUuids.isNotEmpty()) database.kgNodeDao().deleteFolderSettings(fileUuids)
        }
    }
}
