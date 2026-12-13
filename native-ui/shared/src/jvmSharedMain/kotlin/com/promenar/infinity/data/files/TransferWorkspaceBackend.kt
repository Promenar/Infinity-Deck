package com.promenar.infinity.data.files

import com.promenar.infinity.data.rag.FileIndexEventSink
import com.promenar.infinity.domain.repository.IWorkspaceRepository
import com.promenar.infinity.domain.storage.ExternalFolderBackend

internal interface TransferWorkspaceBackend : ExternalFolderBackend {
    suspend fun confirmCreated(): Boolean
}

internal expect fun platformTransferWorkspaceBackend(
    workspace: IWorkspaceRepository,
    root: String,
    events: FileIndexEventSink = FileIndexEventSink.None,
): TransferWorkspaceBackend
