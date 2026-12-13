package com.promenar.infinity.ui.chat.manager.skills

import com.promenar.infinity.data.rag.FileIndexEventSink
import com.promenar.infinity.data.workspace.SftpLinuxFile
import com.promenar.infinity.data.workspace.SftpWorkspaceFiles
import com.promenar.infinity.domain.linux.LinuxFileSystem
import com.promenar.infinity.domain.tool.LinuxExecRouting

fun SftpTransferAccess(
    workspaceFiles: SftpWorkspaceFiles?,
    linux: LinuxFileSystem? = null,
    linuxAvailable: () -> Boolean = { LinuxExecRouting.available },
    indexEvents: FileIndexEventSink = FileIndexEventSink.None,
): SftpTransferAccess = SftpTransferAccess(
    workspaceFile = workspaceFiles?.let { files -> { id, root, path, writing ->
        files.resolve(id, root, path, writing).let { SftpToolLocalFile(it.file, it.identity) }
    } },
    linuxFile = linux?.let { files -> { path -> SftpLinuxFile(
        (files as? com.promenar.infinity.data.linux.LinuxFileSystemImpl)?.forAgentTools() ?: files, path) } },
    linuxAvailable = linuxAvailable,
    indexEvents = indexEvents,
)

fun SftpTransferAccess(
    linux: LinuxFileSystem?,
    linuxAvailable: () -> Boolean = { LinuxExecRouting.available },
    indexEvents: FileIndexEventSink = FileIndexEventSink.None,
): SftpTransferAccess = SftpTransferAccess(null, linux, linuxAvailable, indexEvents)

internal actual fun isPlatformNoSpaceError(error: Throwable): Boolean =
    error is android.system.ErrnoException && error.errno == android.system.OsConstants.ENOSPC
