package com.promenar.infinity.data.rag

import com.promenar.infinity.data.local.db.InfinityDatabase
import com.promenar.infinity.domain.ports.WorkspaceIndexCleaner

class RoomDocumentArtifacts(
    private val database: InfinityDatabase,
) : WorkspaceIndexCleaner {
    override suspend fun clear(workspaceRootUuid: String, fileUuid: String, deleteTags: Boolean) =
        clear(workspaceRootUuid, fileUuid, deleteTags, clearVectors = true)

    suspend fun clear(workspaceRootUuid: String, fileUuid: String, deleteTags: Boolean, clearVectors: Boolean = true,
                      clearGraph: Boolean = true, preserveGraphOrder: Boolean = false) {
        if (clearVectors) database.vectorDao().deleteByDocId(fileUuid)
        if (clearGraph) GraphStore(database).clearGraphForDoc(fileUuid, preserveOrder = preserveGraphOrder)
        if (deleteTags) database.documentTagDao().deleteByDocId(fileUuid)
    }
}
