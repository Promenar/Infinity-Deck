package com.promenar.infinity.desktop

import java.io.IOException
import java.nio.file.Files
import java.nio.file.InvalidPathException
import java.nio.file.Path
import java.util.concurrent.TimeUnit

private const val SSH_AUTH_SOCK = "SSH_AUTH_SOCK"
private const val FILE_TYPE_MASK = 0xF000
private const val UNIX_SOCKET = 0xC000

/** 仅在命令已取得宿主访问权后调用。系统 OpenSSH 自行处理配置、主机指纹和钥匙串。 */
internal fun desktopHostSshEnvironment(): Map<String, String> =
    resolveDesktopSshEnvironment(System.getenv(SSH_AUTH_SOCK), ::loginSessionSshSocket)

internal fun resolveDesktopSshEnvironment(
    inherited: String?,
    lookup: () -> String?,
): Map<String, String> {
    val socket = inherited?.takeIf(::isAgentSocket) ?: lookup()?.takeIf(::isAgentSocket)
    return if (socket == null) emptyMap() else mapOf(SSH_AUTH_SOCK to socket)
}

private fun isAgentSocket(value: String): Boolean {
    if (value.isBlank() || value.any { it.isISOControl() }) return false
    return try {
        val path = Path.of(value)
        path.isAbsolute && ((Files.getAttribute(path, "unix:mode") as Int) and FILE_TYPE_MASK) == UNIX_SOCKET
    } catch (_: InvalidPathException) {
        false
    } catch (_: IOException) {
        false
    } catch (_: UnsupportedOperationException) {
        false
    }
}

/** 从 Finder 启动的应用可能没有继承该变量。只查找当前登录会话的代理，不读取 shell 启动文件。 */
private fun loginSessionSshSocket(): String? {
    val process = try {
        ProcessBuilder("/bin/launchctl", "getenv", SSH_AUTH_SOCK).apply {
            environment().clear()
            redirectError(ProcessBuilder.Redirect.DISCARD)
        }.start()
    } catch (_: IOException) {
        return null
    }
    return try {
        process.outputStream.close()
        if (!process.waitFor(750, TimeUnit.MILLISECONDS) || process.exitValue() != 0) return null
        process.inputStream.readNBytes(4096).decodeToString().trimEnd('\r', '\n')
    } catch (_: IOException) {
        null
    } catch (_: InterruptedException) {
        Thread.currentThread().interrupt()
        null
    } finally {
        if (process.isAlive) process.destroyForcibly()
        runCatching { process.inputStream.close() }
    }
}
