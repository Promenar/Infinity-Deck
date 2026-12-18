package com.promenar.infinity.recording.contracts

import java.io.File
import java.security.MessageDigest

internal interface RecordingLogger {
    fun info(event: String, fields: Map<String, String> = emptyMap())
    fun warn(event: String, fields: Map<String, String> = emptyMap())
    fun error(event: String, cause: Throwable? = null, fields: Map<String, String> = emptyMap())
}

internal object NoOpRecordingLogger : RecordingLogger {
    override fun info(event: String, fields: Map<String, String>) = Unit
    override fun warn(event: String, fields: Map<String, String>) = Unit
    override fun error(event: String, cause: Throwable?, fields: Map<String, String>) = Unit
}

internal object RecordingDigest {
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

internal interface RecordingAtomicFiles {
    fun writeBytesAtomically(target: File, bytes: ByteArray)
    fun writeTextAtomically(target: File, text: String)
}

internal interface RecordingAttachmentHandle : AutoCloseable {
    val mimeType: String
    suspend fun read(destination: ByteArray, offset: Int = 0, length: Int = destination.size - offset): Int
    override fun close()
}

internal interface RecordingAttachmentResolver {
    suspend fun resolve(attachmentId: String): RecordingAttachmentHandle
}
