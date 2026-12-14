package com.promenar.infinity.desktop.nativebridge

import java.io.IOException
import java.io.FileDescriptor

object MacPtyBridge {
    fun load() = NativeDylibLoader.load("macpty")

    @JvmStatic @Throws(IOException::class)
    external fun spawn(argv: Array<String>, envp: Array<String>, cwd: String, cols: Int, rows: Int): LongArray

    @JvmStatic @Throws(IOException::class)
    external fun spawnPipes(argv: Array<String>, envp: Array<String>, cwd: String): LongArray

    @JvmStatic external fun pipeDescriptor(fd: Int): FileDescriptor

    @JvmStatic @Throws(IOException::class)
    external fun read(fd: Int, buffer: ByteArray, timeoutMs: Int): Int

    @JvmStatic @Throws(IOException::class)
    external fun write(fd: Int, data: ByteArray, offset: Int, length: Int): Int

    @JvmStatic external fun resize(fd: Int, cols: Int, rows: Int): Boolean

    @JvmStatic @Throws(IOException::class)
    external fun pollExit(pid: Int): Int

    @JvmStatic @Throws(IOException::class)
    external fun terminate(pid: Int, force: Boolean): Boolean

    @JvmStatic external fun terminateProcessGroup(pgid: Int): Boolean

    @JvmStatic external fun closeFd(fd: Int)
}
