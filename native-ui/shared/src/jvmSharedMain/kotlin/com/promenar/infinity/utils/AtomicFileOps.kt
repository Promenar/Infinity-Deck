package com.promenar.infinity.utils

import java.io.File
import java.nio.ByteBuffer
import java.nio.channels.FileChannel
import java.nio.charset.Charset
import java.nio.file.AtomicMoveNotSupportedException
import java.nio.file.Files
import java.nio.file.StandardCopyOption.ATOMIC_MOVE
import java.nio.file.StandardCopyOption.REPLACE_EXISTING
import java.nio.file.StandardOpenOption.WRITE

object AtomicFileOps {
    fun writeBytesAtomically(target: File, bytes: ByteArray) {
        val targetPath = target.absoluteFile.toPath()
        val parent = requireNotNull(targetPath.parent) { "目标文件必须位于目录中：$target" }
        Files.createDirectories(parent)
        val temporary = Files.createTempFile(parent, ".${target.name}.", ".tmp")
        try {
            FileChannel.open(temporary, WRITE).use { channel ->
                val buffer = ByteBuffer.wrap(bytes)
                while (buffer.hasRemaining()) {
                    channel.write(buffer)
                }
                channel.force(true)
            }
            try {
                Files.move(temporary, targetPath, ATOMIC_MOVE, REPLACE_EXISTING)
            } catch (_: AtomicMoveNotSupportedException) {
                Files.move(temporary, targetPath, REPLACE_EXISTING)
            }
        } catch (failure: Throwable) {
            runCatching { Files.deleteIfExists(temporary) }.onFailure(failure::addSuppressed)
            throw failure
        }
    }

    fun writeTextAtomically(target: File, text: String, charset: Charset = Charsets.UTF_8) =
        writeBytesAtomically(target, text.toByteArray(charset))
}
