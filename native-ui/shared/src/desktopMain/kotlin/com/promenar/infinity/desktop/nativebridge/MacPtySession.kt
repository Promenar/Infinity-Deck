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
import java.util.concurrent.locks.ReentrantReadWriteLock
import kotlin.concurrent.read
import kotlin.concurrent.withLock
import kotlin.concurrent.write

typealias MacSeatbeltTier = MacExecutionPolicy

/** 描述符、子进程回收和 profile 的所有权统一由会话负责。 */
class MacPtySession private constructor(
    private val fd: Int,
    private val pid: Int,
    private val profile: Path?,
) : AutoCloseable {
    private val descriptor = ReentrantReadWriteLock(true)
    private val writes = ReentrantLock(true)
    private val closeLock = ReentrantLock()
    private val processLock = ReentrantLock()
    private val closing = AtomicBoolean()
    private var status = Int.MIN_VALUE
    private var processCleaned: Boolean? = null

    val processId: Int get() = pid

    /** 每次最多占用描述符锁 100ms，等待总时长仍由调用者决定。 */
    fun read(buffer: ByteArray, timeoutMs: Int): Int {
        require(timeoutMs >= 0)
        if (buffer.isEmpty()) return 0
        val deadline = System.nanoTime() + TimeUnit.MILLISECONDS.toNanos(timeoutMs.toLong())
        do {
            val nanos = (deadline - System.nanoTime()).coerceAtLeast(0L)
            val remaining = ((nanos + 999_999L) / 1_000_000L).coerceAtMost(100L)
            val count = descriptor.read {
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
            offset += descriptor.read {
                if (closing.get()) throw IOException("PTY 会话已关闭")
                MacPtyBridge.write(fd, bytes, offset, length)
            }
        }
        offset
    }

    fun resize(cols: Int, rows: Int): Boolean = descriptor.read {
        !closing.get() && MacPtyBridge.resize(fd, cols, rows)
    }

    fun pollExit(): Int = processLock.withLock {
        if (status == Int.MIN_VALUE && processCleaned == null) status = MacPtyBridge.pollExit(pid)
        status
    }

    /** 先结束进程组，保留主端描述符以便读取残留输出。 */
    fun terminateGracefully(force: Boolean = false): Boolean = processLock.withLock {
        processCleaned ?: run {
            if (status == Int.MIN_VALUE) status = MacPtyBridge.pollExit(pid)
            MacPtyBridge.terminate(pid, force).also { processCleaned = it }
        }
    }

    override fun close() {
        closeLock.withLock {
            if (!closing.compareAndSet(false, true)) return
            try {
                terminateGracefully()
            } finally {
                descriptor.write { MacPtyBridge.closeFd(fd) }
                profile?.let { Files.deleteIfExists(it) }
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
            tempDir: File = File(System.getProperty("java.io.tmpdir")),
            extraDeniedReadPaths: List<File> = emptyList(),
            extraAllowedReadPaths: List<File> = emptyList(),
            extraWritablePaths: List<File> = emptyList(),
            customAuthorizedPaths: List<File> = emptyList(),
            denyNetwork: Boolean = false,
            appDataDir: File? = null,
            inheritHostEnvironment: Boolean = true,
            workspaceRoot: File = workspaceDir,
        ): MacPtySession {
            require(argv.isNotEmpty() && argv.first().isNotBlank()) { "PTY 命令不能为空" }
            require(cols in 1..4096 && rows in 1..4096) { "PTY 行列超出范围" }
            require(environment.keys.all { it.isNotBlank() && '=' !in it && '\u0000' !in it }) { "PTY 环境变量名称无效" }
            MacPtyBridge.load()
            val workDir = workspaceDir.toPath().toRealPath().toFile()
            val parameters = buildMap {
                if (inheritHostEnvironment) {
                    putAll(System.getenv().filterKeys { it in shellEnvironmentKeys })
                    put("HOME", userHome.absolutePath)
                    putIfAbsent("LANG", "en_US.UTF-8")
                }
                putAll(environment)
                put("PWD", workDir.path)
            }
            val env = parameters.map { (key, value) -> "$key=$value" }.toTypedArray()
            var profile: Path? = null
            try {
                val command = if (tier == null || tier == MacSeatbeltTier.UNRESTRICTED_HOST) argv else {
                    val source = MacSeatbeltProfileBuilder.build(
                        tier, workspaceRoot, tempDir, userHome,
                        extraDeniedReadPaths = extraDeniedReadPaths,
                        denyNetwork = denyNetwork,
                        extraAllowedReadPaths = extraAllowedReadPaths,
                        appDataDir = appDataDir,
                        extraWritablePaths = extraWritablePaths,
                        customAuthorizedPaths = customAuthorizedPaths,
                    )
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
