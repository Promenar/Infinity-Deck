package com.promenar.infinity.data.linux

import android.os.Build
import java.io.DataInputStream
import java.io.File
import java.nio.ByteBuffer
import java.nio.channels.Channels
import java.nio.file.FileAlreadyExistsException
import java.nio.file.Files
import java.nio.file.LinkOption.NOFOLLOW_LINKS
import java.nio.file.Path
import java.nio.file.StandardCopyOption.ATOMIC_MOVE
import java.nio.file.StandardCopyOption.REPLACE_EXISTING
import java.nio.file.attribute.PosixFilePermissions
import java.security.MessageDigest
import java.util.logging.Logger

internal object LinuxLaunchSshConfig {
    private const val MAIN = "etc/ssh/ssh_config"
    private const val DROP_IN = "etc/ssh/ssh_config.d/99-infinity-tailnet.conf"
    private const val INCLUDE = "Include /etc/ssh/ssh_config.d/*.conf"
    private const val MARKER = "# Infinity Deck generated SSH config sha256="
    private const val MAX_CONFIG_BYTES = 256 * 1024
    private const val CONNECT = LinuxToolBridgeConfig.GUEST_TAILNET_CONNECT
    private val dropInBody = "Match exec \"test -x $CONNECT && $CONNECT --match %h\"\n    ProxyCommand $CONNECT %h %p\n"
    private val includePattern = Regex("""(?i)^Include(?:\s*=\s*|\s+).*""")
    private val scopePattern = Regex("""(?i)^(?:Host|Match)(?:\s|=).*""")
    private val globalScopePattern = Regex("""(?i)^(?:Host[\s=]+\*|Match[\s=]+all)$""")
    private val separators = Regex("""[\s=]+""")

    fun installForLaunch(rootfs: File, temporaryDirectory: File) {
        try {
            install(rootfs, temporaryDirectory, LinuxFileIo(secure = Build.VERSION.SDK_INT > 0))
        } catch (_: Exception) {
            Logger.getLogger("LinuxLaunchSshConfig").warning("受管 OpenSSH 配置维护失败，Linux 启动继续。")
        }
    }

    @Synchronized
    internal fun install(rootfs: File, temporaryDirectory: File, io: LinuxFileIo = LinuxFileIo()) {
        // 解析宿主的父目录别名，保留 rootfs 本身及内部路径的逐段链接检查。
        val root = canonicalParent(rootfs)
        val scratch = canonicalParent(temporaryDirectory)
        val main = LinuxRootfsFiles.safePath(root, MAIN).toPath()
        val dropIn = LinuxRootfsFiles.safePath(root, DROP_IN).toPath()
        val currentDropIn = if (io.exists(dropIn)) io.file(dropIn) { readConfig(it, io) } else null
        val currentMain = if (io.exists(main)) io.file(main) { readConfig(it, io) } else null
        if (!hasGlobalInclude(currentMain.orEmpty())) {
            // 保留用户移除 Include 或修改摘要标记后的配置。
            if (currentDropIn != null || currentMain?.startsWith(MARKER) == true) return
            // OpenSSH 采用最先取得的选项。将全局 Include 放在现有规则之后，保留已设定的代理。
            val body = if (currentMain.isNullOrEmpty()) "$INCLUDE\n" else
                "${currentMain}${if (currentMain.endsWith('\n')) "" else "\n"}\nMatch all\n    $INCLUDE\n"
            publish(root, scratch, MAIN, currentMain, marked(body), io)
        }
        val desired = marked(dropInBody)
        if (currentDropIn != desired && (currentDropIn == null || isManaged(currentDropIn))) {
            publish(root, scratch, DROP_IN, currentDropIn, desired, io)
        }
    }

    private fun hasGlobalInclude(text: String): Boolean {
        var global = true
        for (rawLine in text.lineSequence()) {
            val line = rawLine.substringBefore('#').trim()
            if (scopePattern.matches(line)) global = globalScopePattern.matches(line)
            if (global && includePattern.matches(line) && line.split(separators).drop(1).any {
                    it.trim('"') == "/etc/ssh/ssh_config.d/*.conf"
                }
            ) return true
        }
        return false
    }

    private fun readConfig(path: Path, io: LinuxFileIo): String? {
        if (!Files.exists(path, NOFOLLOW_LINKS)) return null
        require(Files.isRegularFile(path, NOFOLLOW_LINKS))
        return io.openPinnedRead(path).use { handle ->
            val size = handle.channel.size()
            require(size <= MAX_CONFIG_BYTES)
            val bytes = ByteArray(size.toInt())
            val input = DataInputStream(Channels.newInputStream(handle.channel))
            input.readFully(bytes)
            require(input.read() == -1)
            Charsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(bytes)).toString()
        }
    }

    private fun publish(rootfs: File, temporaryDirectory: File, relative: String, original: String?, text: String, io: LinuxFileIo) {
        val target = LinuxRootfsFiles.safePath(rootfs, relative).toPath()
        var parent = rootfs.toPath()
        for (segment in parent.relativize(target.parent)) {
            parent = parent.resolve(segment)
            if (!io.exists(parent)) {
                try { io.createDirectory(parent) } catch (_: FileAlreadyExistsException) { }
            }
            require(io.isDirectory(parent))
        }
        // 保持父目录 fd 固定到发布结束，防止 guest 并发替换路径组件。
        io.directory(temporaryDirectory.toPath()) { scratch ->
            val temporary = Files.createTempFile(scratch, "ssh-config-", ".tmp")
            try {
                Files.write(temporary, text.toByteArray(Charsets.UTF_8))
                io.file(target) { pinned ->
                    val permissions = if (original == null) PosixFilePermissions.fromString("rw-r--r--")
                        else Files.getPosixFilePermissions(pinned, NOFOLLOW_LINKS)
                    Files.setPosixFilePermissions(temporary, permissions)
                    if (original == null) Files.createLink(pinned, temporary)
                    else if (readConfig(pinned, io) == original) Files.move(temporary, pinned, ATOMIC_MOVE, REPLACE_EXISTING)
                }
            } finally {
                Files.deleteIfExists(temporary)
            }
        }
    }

    private fun canonicalParent(path: File) = File(path.absoluteFile.parentFile!!.canonicalFile, path.name)

    private fun isManaged(text: String) = text == marked(text.substringAfter('\n', ""))

    private fun marked(body: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(body.toByteArray(Charsets.UTF_8))
        return MARKER + digest.joinToString("") { "%02x".format(it) } + "\n" + body
    }
}
