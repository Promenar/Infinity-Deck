package com.promenar.infinity.data.exec

import com.promenar.infinity.data.storage.ExternalMountPaths
import com.promenar.infinity.data.storage.isUserSkills
import com.promenar.infinity.domain.linux.*
import com.promenar.infinity.domain.storage.ExternalMount
import java.io.File

/** 只把有真实路径且当前可用的会话挂载交给 proot；SAF 不伪装成本机目录。 */
internal fun linuxExecSpec(
    command: String,
    workspace: File,
    kind: String,
    mounts: List<ExternalMount>,
    skills: File,
    sessionHome: File = workspace,
    launchBinding: com.promenar.infinity.data.branch.BranchLinuxCommandWorkspace? = null,
    workspaceDirectory: String? = null,
    wakeInbox: File? = null,
): LinuxLaunchSpec {
    val binds = mounts.filterNot { it.isUserSkills }.mapNotNull { mount ->
        if (runCatching { ExternalMountPaths.validateAlias(mount.alias) }.getOrNull() != mount.alias) return@mapNotNull null
        val path = ExternalMountPaths.commandAccess(mount).realPath ?: return@mapNotNull null
        LinuxBind(File(path), "/mnt/${mount.alias}")
    } + LinuxBind(skills, "/mnt/skills")
    val cwd = launchBinding?.workingDirectory ?: workspaceDirectory
    return LinuxLaunchSpec.shell(command, launchBinding?.baseRoot ?: workspace, binds).copy(
        sessionHome = sessionHome, wakeInbox = wakeInbox, workingDirectory = cwd, environment = mapOf(
        "INFINITY_WORKSPACE" to (cwd ?: "/workspace"),
        "INFINITY_WORKSPACE_KIND" to kind,
        "INFINITY_BACKEND" to "linux",
        "INFINITY_SKILLS" to "/mnt/skills",
    ).withLegacyWorkspaceAliases())
}
