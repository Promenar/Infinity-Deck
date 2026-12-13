package com.promenar.infinity.ui.ssh

import com.promenar.infinity.InfinityApplication

internal actual typealias PlatformSshTerminalBuffer = RemoteTerminalBuffer

/** Android 兼容入口：保留以 [InfinityApplication] 取用用户终端的既有调用方式。 */
internal fun SshUserTerminals.get(app: InfinityApplication, alias: String): SshUserTerminal =
    get(app.sshHostStore, app.sshRuntime, alias)

/** Android 兼容入口：用户显式打开终端时重连已断开的终端。 */
internal fun SshUserTerminals.open(app: InfinityApplication, alias: String): SshUserTerminal =
    open(app.sshHostStore, app.sshRuntime, alias)
