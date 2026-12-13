package com.promenar.infinity.data.files

import com.promenar.infinity.data.rag.FileIndexEventSink
import com.promenar.infinity.domain.repository.IWorkspaceRepository
import com.promenar.infinity.domain.storage.ExternalFolderBackend
import com.promenar.infinity.ui.chat.manager.skills.PrivateWorkspaceTransferBackend

internal actual fun platformTransferWorkspaceBackend(
    workspace: IWorkspaceRepository,
    root: String,
    events: FileIndexEventSink,
): TransferWorkspaceBackend {
    val delegate = PrivateWorkspaceTransferBackend(workspace, root, events)
    return object : TransferWorkspaceBackend, ExternalFolderBackend by delegate {
        override suspend fun confirmCreated() = delegate.confirmCreated()
    }
}
