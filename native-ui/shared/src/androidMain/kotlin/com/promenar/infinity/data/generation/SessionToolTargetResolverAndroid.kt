package com.promenar.infinity.data.generation

import com.promenar.infinity.data.model.Session
import com.promenar.infinity.data.remote.protocol.ProtocolTool
import com.promenar.infinity.domain.repository.IWorkspaceRepository
import com.promenar.infinity.domain.tool.ToolArgumentsValidation
import com.promenar.infinity.domain.tool.ToolArgumentsValidator
import com.promenar.infinity.domain.tool.ToolExecutionTargets
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.json.JsonPrimitive
import com.promenar.infinity.domain.model.SessionRunMode
import com.promenar.infinity.ui.chat.manager.skills.LinuxSessionExternalWorkspaceAccess

suspend fun resolveSessionToolTarget(
    session: Session,
    tool: ProtocolTool,
    arguments: String,
    repository: IWorkspaceRepository?,
    mounts: com.promenar.infinity.domain.storage.ExternalWorkspaceAccess? = null,
    sshHostStore: com.promenar.infinity.data.ssh.SshHostStore? = null,
    sshSessionHost: ((String, String) -> String?)? = null,
    linuxFiles: LinuxSessionExternalWorkspaceAccess? = null,
    sftpWorkspaceFiles: com.promenar.infinity.data.workspace.SftpWorkspaceFiles? = null,
    sftpRuntime: com.promenar.infinity.data.ssh.SshRuntime? = null,
    sftpLinuxFiles: com.promenar.infinity.domain.linux.LinuxFileSystem? = null,
    builtinFiles: com.promenar.infinity.ui.chat.manager.skills.BuiltinRealPathWorkspaceAccess? = null,
): String? = resolveSharedSessionToolTarget(
    session, tool, arguments, repository, mounts, sshHostStore, sshSessionHost,
    linuxFiles?.let { files -> { id, definition, input -> files.executionTarget(id, definition, input) } },
    linuxFiles?.let { files -> { id, path, writing -> files.remoteMountLocalFile(id, path, writing) } },
    workspaceTransferLocal = { id, root, path, writing ->
        val bound = sftpWorkspaceFiles?.resolve(id, root, path, writing)
        if (bound != null) TransferLocalBinding(bound.file, bound.identity)
        else com.promenar.infinity.ui.chat.manager.skills.InstalledSftpTransferAccess.get(sshHostStore)
            ?.access?.workspaceFile?.invoke(id, root, path, writing)?.let { TransferLocalBinding(it.file, it.identity) }
    },
    linuxTransferLocal = { path ->
        sftpLinuxFiles?.let { com.promenar.infinity.data.workspace.SftpLinuxFile(
            (it as? com.promenar.infinity.data.linux.LinuxFileSystemImpl)?.forAgentTools() ?: it, path) }
            ?: com.promenar.infinity.ui.chat.manager.skills.InstalledSftpTransferAccess.get(sshHostStore)?.access?.linuxFile?.invoke(path)
    },
    sftpRuntime = sftpRuntime ?: com.promenar.infinity.ui.chat.manager.skills.InstalledSftpTransferAccess.get(sshHostStore)?.runtime,
    builtinFiles = builtinFiles,
    linuxKnowledgeCopy = { knowledgeLinuxCopyTarget(session, it, repository, mounts) },
)
