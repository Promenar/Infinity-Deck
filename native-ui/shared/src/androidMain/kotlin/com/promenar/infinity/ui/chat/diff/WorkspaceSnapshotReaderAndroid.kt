package com.promenar.infinity.ui.chat.diff

import com.promenar.infinity.data.repository.WorkspaceFileTooLargeException
import com.promenar.infinity.domain.repository.IWorkspaceRepository
import com.promenar.infinity.ui.chat.manager.skills.PrivateWorkspaceTransferBackend
import java.io.InputStream

internal actual val defaultPrivateWorkspaceReader: PrivateWorkspaceReader = object : PrivateWorkspaceReader {
    override suspend fun read(workspace: IWorkspaceRepository, rootUuid: String, path: String, maxBytes: Long): ByteArray =
        PrivateWorkspaceTransferBackend(workspace, rootUuid).read(path, maxBytes)

    override suspend fun <T> readStream(
        workspace: IWorkspaceRepository,
        rootUuid: String,
        path: String,
        maxBytes: Long,
        consume: suspend (InputStream) -> T,
    ): T = PrivateWorkspaceTransferBackend(workspace, rootUuid).readStream(path, maxBytes, consume)
}

internal actual fun isWorkspaceFileTooLargeException(failure: Throwable): Boolean =
    failure is WorkspaceFileTooLargeException
