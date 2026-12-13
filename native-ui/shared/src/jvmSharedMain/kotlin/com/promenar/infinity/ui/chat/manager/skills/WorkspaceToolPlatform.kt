package com.promenar.infinity.ui.chat.manager.skills

import com.promenar.infinity.data.local.db.entity.FileEntry
import com.promenar.infinity.domain.repository.IWorkspaceRepository
import com.promenar.infinity.domain.storage.ExternalMount
import com.promenar.infinity.domain.storage.ExternalWorkspaceAccess
import com.promenar.infinity.domain.storage.SftpRemoteMountSpec
import java.io.InputStream
import java.nio.file.Path

interface KnowledgeWorkspaceMounts {
    suspend fun requireKnowledgeMutation(sessionId: String, path: String, recordingEdit: Boolean = false): Boolean
    suspend fun isKnowledgePathWritable(sessionId: String, path: String): Boolean
    suspend fun moveKnowledgeDocument(sessionId: String, source: String, target: String, expectedHash: String?)
    suspend fun write(sessionId: String, path: String, bytes: ByteArray, expectedSha256: String?, createOnly: Boolean): FileEntry
}

internal interface WorkspaceToolDisk {
    suspend fun privateDiskEntry(root: String, path: String): FileEntry?
    suspend fun privateDiskChildren(root: String, path: String): List<WorkspaceToolDiskEntry>
    suspend fun <T> readPrivateDiskFile(root: String, path: String, maxBytes: Long, consume: suspend (InputStream) -> T): T
}

internal data class WorkspaceToolDiskEntry(val name: String, val isDirectory: Boolean, val sizeBytes: Long, val lastModified: Long)

internal expect fun platformKnowledgeMounts(access: ExternalWorkspaceAccess): KnowledgeWorkspaceMounts?
internal expect suspend fun platformMountStat(access: ExternalWorkspaceAccess, sessionId: String, path: String): FileEntry?
internal expect suspend fun platformRemoteTransferMount(access: ExternalWorkspaceAccess, mountId: String, sessionId: String): Pair<ExternalMount, SftpRemoteMountSpec>?
internal expect fun platformWorkspaceDisk(workspace: IWorkspaceRepository): WorkspaceToolDisk?
internal expect fun platformWorkspaceReadLimited(root: Path, parts: List<String>, maxBytes: Long): ByteArray
internal expect fun <T> platformWorkspaceReadStream(root: Path, parts: List<String>, maxBytes: Long, consume: (InputStream) -> T): T

internal expect fun platformWorkspaceIndexedMimeTypes(): Set<String>
