package com.promenar.infinity.data.subagent

import com.promenar.infinity.data.rag.FileIndexEventSink
import com.promenar.infinity.data.repository.ISessionRepository
import com.promenar.infinity.data.workspace.SessionWorkspace
import com.promenar.infinity.data.workspace.WorkspaceFileDestinationBinding
import com.promenar.infinity.data.workspace.WorkspaceFileTarget
import com.promenar.infinity.data.workspace.WorkspaceFileTargetResolver
import com.promenar.infinity.domain.linux.LinuxFileSystem
import com.promenar.infinity.domain.model.SessionRunMode
import com.promenar.infinity.domain.repository.IWorkspaceRepository
import com.promenar.infinity.domain.storage.ExternalFolderBackend
import com.promenar.infinity.domain.storage.ExternalWorkspaceAccess
import java.io.File

@Suppress("FunctionName")
fun SubagentResultFiles(
    sessions: ISessionRepository,
    workspace: IWorkspaceRepository,
    mounts: ExternalWorkspaceAccess,
    sessionWorkspace: suspend (String) -> SessionWorkspace,
    userSkillsDirectory: File,
    indexEvents: FileIndexEventSink = FileIndexEventSink.None,
    modeFor: (suspend (String) -> SessionRunMode?)? = null,
    linuxFiles: LinuxFileSystem? = null,
    directoryBackend: ((SessionWorkspace.Directory) -> ExternalFolderBackend)? = null,
): SubagentResultFiles {
    val resolver = WorkspaceFileTargetResolver(
        sessions, workspace, mounts, sessionWorkspace, userSkillsDirectory,
        directoryBackend = directoryBackend, modeFor = modeFor, linuxFiles = linuxFiles,
    )
    val targets = object : SubagentResultTargets {
        override suspend fun primaryDestination(sessionId: String) = resolver.primaryDestination(sessionId)

        override suspend fun presenter(sessionId: String) = resolver.presenter(sessionId)

        override suspend fun resolveForWrite(sessionId: String, path: String, destination: WorkspaceFileDestinationBinding) =
            resolver.resolve(sessionId, path, writing = true, destination = destination)

        override suspend fun checkCurrent(target: WorkspaceFileTarget, path: String) {
            resolver.checkCurrent(target, path)
        }
    }
    return SubagentResultFiles(targets, workspace, mounts, indexEvents)
}
