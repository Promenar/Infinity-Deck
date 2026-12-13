package com.promenar.infinity.ui.chat.manager.skills

import com.promenar.infinity.data.repository.SecureWorkspaceFileOps
import com.promenar.infinity.data.repository.WorkspaceRepository
import com.promenar.infinity.data.storage.ExternalFolderManager
import com.promenar.infinity.domain.repository.IWorkspaceRepository
import com.promenar.infinity.domain.storage.ExternalWorkspaceAccess
import java.io.InputStream
import java.nio.file.Path

internal actual fun platformKnowledgeMounts(access: ExternalWorkspaceAccess): KnowledgeWorkspaceMounts? {
    val manager = access as? ExternalFolderManager ?: return null
    return object : KnowledgeWorkspaceMounts {
        override suspend fun requireKnowledgeMutation(sessionId: String, path: String, recordingEdit: Boolean) =
            manager.requireKnowledgeMutation(sessionId, path, recordingEdit)
        override suspend fun isKnowledgePathWritable(sessionId: String, path: String) =
            manager.isKnowledgePathWritable(sessionId, path)
        override suspend fun moveKnowledgeDocument(sessionId: String, source: String, target: String, expectedHash: String?) {
            manager.moveKnowledgeDocument(sessionId, source, target, expectedHash)
        }
        override suspend fun write(sessionId: String, path: String, bytes: ByteArray, expectedSha256: String?, createOnly: Boolean) =
            manager.write(sessionId, path, bytes, expectedSha256, createOnly)
    }
}

internal actual suspend fun platformMountStat(access: ExternalWorkspaceAccess, sessionId: String, path: String) =
    if (access is ExternalFolderManager) access.statEntry(sessionId, path) else access.entry(sessionId, path)

internal actual suspend fun platformRemoteTransferMount(access: ExternalWorkspaceAccess, mountId: String, sessionId: String) =
    (access as? ExternalFolderManager)?.requireSftpTransferMount(mountId, sessionId)

internal actual fun platformWorkspaceDisk(workspace: IWorkspaceRepository): WorkspaceToolDisk? {
    val disk = workspace as? WorkspaceRepository ?: return null
    return object : WorkspaceToolDisk {
        override suspend fun privateDiskEntry(root: String, path: String) = disk.privateDiskEntry(root, path)
        override suspend fun privateDiskChildren(root: String, path: String) = disk.privateDiskChildren(root, path).map {
            WorkspaceToolDiskEntry(it.name, it.isDirectory, it.sizeBytes, it.lastModified)
        }
        override suspend fun <T> readPrivateDiskFile(root: String, path: String, maxBytes: Long, consume: suspend (InputStream) -> T) =
            disk.readPrivateDiskFile(root, path, maxBytes, consume = consume)
    }
}

internal actual fun platformWorkspaceReadLimited(root: Path, parts: List<String>, maxBytes: Long) =
    SecureWorkspaceFileOps().readLimited(root, parts, maxBytes)

internal actual fun <T> platformWorkspaceReadStream(root: Path, parts: List<String>, maxBytes: Long, consume: (InputStream) -> T) =
    SecureWorkspaceFileOps().readStream(root, parts, maxBytes, consume)

internal actual fun platformWorkspaceIndexedMimeTypes(): Set<String> = com.promenar.infinity.share.core.SharedFileImporter.SUPPORTED_MIME_TYPES
