package com.promenar.infinity.ui.chat.manager.skills

import com.promenar.infinity.data.storage.DesktopExternalFolderBackend
import com.promenar.infinity.domain.repository.IWorkspaceRepository
import com.promenar.infinity.domain.storage.ExternalMount
import com.promenar.infinity.domain.storage.ExternalWorkspaceAccess
import com.promenar.infinity.domain.storage.SftpRemoteMountSpec
import java.io.InputStream
import java.nio.file.Path
import kotlinx.coroutines.runBlocking

internal actual fun platformKnowledgeMounts(access: ExternalWorkspaceAccess): KnowledgeWorkspaceMounts? =
    access as? KnowledgeWorkspaceMounts

internal actual suspend fun platformMountStat(access: ExternalWorkspaceAccess, sessionId: String, path: String) =
    access.entry(sessionId, path)

internal actual suspend fun platformRemoteTransferMount(access: ExternalWorkspaceAccess, mountId: String, sessionId: String): Pair<ExternalMount, SftpRemoteMountSpec>? = null

internal actual fun platformWorkspaceDisk(workspace: IWorkspaceRepository): WorkspaceToolDisk? =
    workspace as? WorkspaceToolDisk

internal actual fun platformWorkspaceReadLimited(root: Path, parts: List<String>, maxBytes: Long) = runBlocking {
    DesktopExternalFolderBackend(root.toFile()).read("/" + parts.joinToString("/"), maxBytes)
}

internal actual fun <T> platformWorkspaceReadStream(root: Path, parts: List<String>, maxBytes: Long, consume: (InputStream) -> T) = runBlocking {
    DesktopExternalFolderBackend(root.toFile()).readStream("/" + parts.joinToString("/"), maxBytes) { consume(it) }
}

internal actual fun platformWorkspaceIndexedMimeTypes(): Set<String> = emptySet()
