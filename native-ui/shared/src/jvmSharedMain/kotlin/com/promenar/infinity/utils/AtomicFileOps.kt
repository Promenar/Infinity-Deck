package com.promenar.infinity.utils

import java.io.File
import java.io.FileOutputStream
import java.io.OutputStream
import java.nio.charset.Charset
import java.nio.file.AtomicMoveNotSupportedException
import java.nio.file.Files
import java.nio.file.StandardCopyOption.ATOMIC_MOVE
import java.nio.file.StandardCopyOption.REPLACE_EXISTING

object AtomicFileOps {
    fun writeBytesAtomically(target: File, bytes: ByteArray) = writeAtomically(target) { it.write(bytes) }

    /** 写入器借用输出流，由本方法同步、关闭并替换目标文件。 */
    internal fun writeAtomically(target: File, write: (OutputStream) -> Unit) {
        val targetPath = target.absoluteFile.toPath()
        val parent = requireNotNull(targetPath.parent) { "目标文件必须位于目录中：$target" }
        Files.createDirectories(parent)
        val temporary = Files.createTempFile(parent, ".${target.name}.", ".tmp")
        try {
            FileOutputStream(temporary.toFile()).use { output ->
                write(output)
                output.fd.sync()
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
