package com.promenar.infinity.data.document

import android.content.ContentResolver
import android.provider.OpenableColumns
import com.promenar.infinity.ui.chat.ChatRawAttachmentReader
import com.promenar.infinity.ui.chat.PlatformChatUri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream
import kotlin.coroutines.coroutineContext

class AndroidRawAttachmentReader(
    private val contentResolver: ContentResolver,
) : ChatRawAttachmentReader {
    override suspend fun readRaw(uri: PlatformChatUri, maxBytes: Long): RawAttachmentReadResult =
        withContext(Dispatchers.IO) {
            val limit = maxBytes.coerceAtMost(MAX_RAW_WORKSPACE_ATTACHMENT_BYTES)
            try {
                require(limit >= 0)
                val (displayName, size) = contentResolver.query(
                    uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null,
                )?.use { cursor ->
                    if (!cursor.moveToFirst()) return@use null
                    val name = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                        .takeIf { it >= 0 && !cursor.isNull(it) }?.let(cursor::getString)
                    val size = cursor.getColumnIndex(OpenableColumns.SIZE)
                        .takeIf { it >= 0 && !cursor.isNull(it) }?.let(cursor::getLong)
                    name to size
                } ?: (null to null)
                if (size == 0L) return@withContext RawAttachmentReadResult.Rejected(DocumentReadRejectReason.EmptyDocument)
                if (size != null && size > limit) {
                    return@withContext RawAttachmentReadResult.Rejected(DocumentReadRejectReason.DocumentTooLarge)
                }
                val name = displayName?.substringAfterLast('/')?.substringAfterLast('\\')
                    ?.trim()?.takeIf { runCatching { AttachmentWorkspacePaths.name(it) }.isSuccess }
                    ?: "attachment.bin"
                val mimeHint = contentResolver.getType(uri)
                val bytes = contentResolver.openInputStream(uri)?.use { readBounded(it, limit + 1) }
                    ?: return@withContext RawAttachmentReadResult.Rejected(DocumentReadRejectReason.ReadFailed)
                rawAttachmentResult(name, bytes, limit, mimeHint)
            } catch (_: SecurityException) {
                RawAttachmentReadResult.Rejected(DocumentReadRejectReason.ReadFailed)
            } catch (_: IOException) {
                RawAttachmentReadResult.Rejected(DocumentReadRejectReason.ReadFailed)
            } catch (_: IllegalArgumentException) {
                RawAttachmentReadResult.Rejected(DocumentReadRejectReason.ReadFailed)
            }
        }

    private suspend fun readBounded(input: InputStream, maxBytes: Long): ByteArray {
        val output = ByteArrayOutputStream()
        val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
        var remaining = maxBytes
        while (remaining > 0) {
            coroutineContext.ensureActive()
            val count = input.read(buffer, 0, minOf(remaining, buffer.size.toLong()).toInt())
            when {
                count < 0 -> break
                count == 0 -> {
                    val byte = input.read()
                    if (byte < 0) break
                    output.write(byte)
                    remaining--
                }
                else -> {
                    output.write(buffer, 0, count)
                    remaining -= count
                }
            }
        }
        return output.toByteArray()
    }
}
