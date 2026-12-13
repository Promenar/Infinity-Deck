package com.promenar.infinity.desktop.nativebridge

import com.promenar.infinity.desktop.MacExecutionPolicy
import com.promenar.infinity.desktop.MacSeatbeltProfileBuilder
import java.io.File
import java.io.IOException
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.attribute.PosixFilePermission.OWNER_READ
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.locks.ReentrantLock
import kotlin.concurrent.withLock

typealias MacSeatbeltTier = MacExecutionPolicy

/** 描述符、子进程回收和 profile 的所有权统一由会话负责。 */
class MacPtySession private constructor(
    private val fd: Int,
    private val pid: Int,
    private val profile: Path?,
) : AutoCloseable {
    private val lock = ReentrantLock(true)
    private val writes = ReentrantLock(true)
    private val closeLock = ReentrantLock()
    private val closing = AtomicBoolean()
    private var status = Int.MIN_VALUE

    /** 每次最多占用描述符锁 100ms，等待总时长仍由调用者决定。 */
    fun read(buffer: ByteArray, timeoutMs: Int): Int {
        require(timeoutMs >= 0)
        if (buffer.isEmpty()) return 0
        val deadline = System.nanoTime() + TimeUnit.MILLISECONDS.toNanos(timeoutMs.toLong())
        do {
            val remaining = TimeUnit.NANOSECONDS.toMillis(deadline - System.nanoTime()).coerceIn(0L, 100L)
            val count = lock.withLock {
                if (closing.get()) -1 else MacPtyBridge.read(fd, buffer, remaining.toInt())
            }
            if (count != 0) return count
        } while (System.nanoTime() < deadline)
        return 0
    }

    fun write(bytes: ByteArray): Int = writes.withLock {
        var offset = 0
        while (offset < bytes.size) {
            val length = minOf(bytes.size - offset, 8192)
            offset += lock.withLock {
                if (closing.get()) throw IOException("PTY 会话已关闭")
                MacPtyBridge.write(fd, bytes, offset, length)
            }
        }
        offset
    }

    fun resize(cols: Int, rows: Int): Boolean = lock.withLock {
        !closing.get() && MacPtyBridge.resize(fd, cols, rows)
    }

    fun pollExit(): Int = lock.withLock {
        if (status == Int.MIN_VALUE && !closing.get()) status = MacPtyBridge.pollExit(pid)
        status
    }

    override fun close() {
        closeLock.withLock {
            if (!closing.compareAndSet(false, true)) return
            lock.withLock {
                try {
                    if (status == Int.MIN_VALUE) MacPtyBridge.terminate(pid, false)
                } finally {
                    MacPtyBridge.closeFd(fd)
                    profile?.let { Files.deleteIfExists(it) }
                }
            }
        }
    }

    companion object {
        private val shellEnvironmentKeys = setOf("HOME", "PATH", "USER", "LOGNAME", "SHELL", "LANG", "LC_CTYPE", "LC_ALL", "TMPDIR")

        fun spawn(
            argv: List<String> = listOf("/bin/zsh", "-f"),
            workspaceDir: File = File(System.getProperty("user.home")),
            cols: Int = 80,
            rows: Int = 24,
            tier: MacSeatbeltTier? = null,
            environment: Map<String, String> = emptyMap(),
            userHome: File = File(System.getProperty("user.home")),
        ): MacPtySession {
            require(argv.isNotEmpty() && argv.first().isNotBlank()) { "PTY 命令不能为空" }
            require(cols in 1..4096 && rows in 1..4096) { "PTY 行列超出范围" }
            require(environment.keys.all { it.isNotBlank() && '=' !in it && '\u0000' !in it })
            MacPtyBridge.load()
            val workDir = workspaceDir.toPath().toRealPath().toFile()
            val tempDir = File(System.getProperty("java.io.tmpdir"))
            val parameters = System.getenv().filterKeys { it in shellEnvironmentKeys }.toMutableMap()
            parameters["HOME"] = userHome.absolutePath
            parameters["PWD"] = workDir.path
            parameters.putIfAbsent("LANG", "en_US.UTF-8")
            parameters.putAll(environment)
            val env = parameters.map { (key, value) -> "$key=$value" }.toTypedArray()
            var profile: Path? = null
            try {
                val command = if (tier == null || tier == MacSeatbeltTier.UNRESTRICTED_HOST) argv else {
                    val source = MacSeatbeltProfileBuilder.build(tier, workDir, tempDir, userHome)
                    val path = Files.createTempFile("infinity-pty-", ".sb")
                    profile = path
                    Files.writeString(path, source)
                    Files.setPosixFilePermissions(path, setOf(OWNER_READ))
                    listOf("/usr/bin/sandbox-exec", "-f", path.toString(), "--") + argv
                }
                val handles = MacPtyBridge.spawn(command.toTypedArray(), env, workDir.path, cols, rows)
                return MacPtySession(handles[0].toInt(), handles[1].toInt(), profile)
            } catch (failure: Throwable) {
                runCatching { profile?.let { Files.deleteIfExists(it) } }.onFailure(failure::addSuppressed)
                throw failure
            }
        }
    }
}
