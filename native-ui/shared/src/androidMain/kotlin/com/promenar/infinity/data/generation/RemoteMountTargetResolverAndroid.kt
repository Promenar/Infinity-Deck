package com.promenar.infinity.data.generation

import com.promenar.infinity.data.ssh.SshHostStore
import com.promenar.infinity.domain.storage.ExternalWorkspaceAccess
import com.promenar.infinity.ui.chat.manager.skills.BuiltinRealPathWorkspaceAccess
import com.promenar.infinity.ui.chat.manager.skills.LinuxSessionExternalWorkspaceAccess

internal fun remoteMountTargetResolver(
    mounts: ExternalWorkspaceAccess,
    hosts: SshHostStore,
    builtinFiles: BuiltinRealPathWorkspaceAccess?,
    linuxFiles: LinuxSessionExternalWorkspaceAccess?,
): RemoteMountTargetResolver = remoteMountTargetResolver(
    mounts, hosts, builtinFiles, linuxFile = linuxFiles?.let { files -> { id, path, writing -> files.remoteMountLocalFile(id, path, writing) } },
)
