package com.promenar.infinity.data.document

import com.promenar.infinity.ui.chat.ChatRawAttachmentReader
import com.promenar.infinity.ui.chat.PlatformChatUri
import com.promenar.infinity.ui.chat.resolveDesktopChatFile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.nio.channels.Channels
import java.nio.channels.FileChannel
import java.nio.file.Files
import java.nio.file.LinkOption.NOFOLLOW_LINKS
import java.nio.file.StandardOpenOption.READ
import java.nio.file.attribute.BasicFileAttributes

class DesktopRawAttachmentReader : ChatRawAttachmentReader {
    override suspend fun readRaw(uri: PlatformChatUri, maxBytes: Long): RawAttachmentReadResult {
        val file = resolveDesktopChatFile(uri.value)
            ?: return RawAttachmentReadResult.Rejected(DocumentReadRejectReason.ReadFailed)
        return readRaw(file, maxBytes)
    }

    suspend fun readRaw(
        file: File,
        maxBytes: Long = MAX_RAW_WORKSPACE_ATTACHMENT_BYTES,
    ): RawAttachmentReadResult = withContext(Dispatchers.IO) {
        val limit = maxBytes.coerceAtMost(MAX_RAW_WORKSPACE_ATTACHMENT_BYTES)
        try {
            require(limit >= 0)
            val path = file.toPath()
            val attributes = Files.readAttributes(path, BasicFileAttributes::class.java, NOFOLLOW_LINKS)
            if (!attributes.isRegularFile) return@withContext RawAttachmentReadResult.Rejected(DocumentReadRejectReason.ReadFailed)
            if (attributes.size() == 0L) return@withContext RawAttachmentReadResult.Rejected(DocumentReadRejectReason.EmptyDocument)
            if (attributes.size() > limit) return@withContext RawAttachmentReadResult.Rejected(DocumentReadRejectReason.DocumentTooLarge)
            val bytes = FileChannel.open(path, READ, NOFOLLOW_LINKS).use { channel ->
                Channels.newInputStream(channel).readNBytes(limit.toInt() + 1)
            }
            rawAttachmentResult(file.name, bytes, limit)
        } catch (_: IOException) {
            RawAttachmentReadResult.Rejected(DocumentReadRejectReason.ReadFailed)
        } catch (_: SecurityException) {
            RawAttachmentReadResult.Rejected(DocumentReadRejectReason.ReadFailed)
        } catch (_: IllegalArgumentException) {
            RawAttachmentReadResult.Rejected(DocumentReadRejectReason.ReadFailed)
        }
    }
}
