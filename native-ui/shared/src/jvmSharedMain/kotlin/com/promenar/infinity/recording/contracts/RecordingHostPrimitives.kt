package com.promenar.infinity.recording.contracts

import java.io.File
import java.io.FileOutputStream
import java.nio.file.AtomicMoveNotSupportedException
import java.nio.file.Files
import java.nio.file.StandardCopyOption.ATOMIC_MOVE
import java.nio.file.StandardCopyOption.REPLACE_EXISTING
import java.security.MessageDigest

public interface RecordingLogger {
    fun info(event: String, fields: Map<String, String> = emptyMap())
    fun warn(event: String, fields: Map<String, String> = emptyMap())
    fun error(event: String, cause: Throwable? = null, fields: Map<String, String> = emptyMap())

    /** 保留结构化诊断字段，同时兼容原有字符串日志实现。 */
    fun diagnostic(event: String, fields: Map<String, Any?> = emptyMap()) =
        info(event, fields.mapValues { it.value.toString() })
}

public object NoOpRecordingLogger : RecordingLogger {
    override fun info(event: String, fields: Map<String, String>) = Unit
    override fun warn(event: String, fields: Map<String, String>) = Unit
    override fun error(event: String, cause: Throwable?, fields: Map<String, String>) = Unit
}

public object RecordingDigest {
    fun sha256Hex(bytes: ByteArray): String =
        MessageDigest.getInstance("SHA-256").digest(bytes).toHex()

    fun sha256Hex(text: String): String = sha256Hex(text.toByteArray(Charsets.UTF_8))

    fun sha256Hex(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        val buffer = ByteArray(64 * 1024)
        file.inputStream().use { input ->
            while (true) {
                val count = input.read(buffer)
                if (count == -1) break
                digest.update(buffer, 0, count)
            }
        }
        return digest.digest().toHex()
    }

    private fun ByteArray.toHex(): String =
        joinToString("") { (it.toInt() and 0xff).toString(16).padStart(2, '0') }
}

public interface RecordingAtomicFiles {
    fun writeBytesAtomically(target: File, bytes: ByteArray)
    fun writeTextAtomically(target: File, text: String)
}

/** 同目录临时文件同步落盘后替换目标文件，支持无宿主环境使用。 */
public object DefaultRecordingAtomicFiles : RecordingAtomicFiles {
    override fun writeBytesAtomically(target: File, bytes: ByteArray) {
        val targetPath = target.absoluteFile.toPath()
        val parent = requireNotNull(targetPath.parent) { "目标文件必须位于目录中：$target" }
        Files.createDirectories(parent)
        val temporary = Files.createTempFile(parent, ".${target.name}.", ".tmp")
        try {
            FileOutputStream(temporary.toFile()).use { output ->
                output.write(bytes)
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

    override fun writeTextAtomically(target: File, text: String) =
        writeBytesAtomically(target, text.toByteArray(Charsets.UTF_8))
}

public interface RecordingAttachmentHandle : AutoCloseable {
    val mimeType: String
    suspend fun read(destination: ByteArray, offset: Int = 0, length: Int = destination.size - offset): Int
    override fun close()
}

public interface RecordingAttachmentResolver {
    suspend fun resolve(attachmentId: String): RecordingAttachmentHandle
}
