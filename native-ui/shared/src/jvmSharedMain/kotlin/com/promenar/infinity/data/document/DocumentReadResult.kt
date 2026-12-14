package com.promenar.infinity.data.document

import com.promenar.infinity.data.media.MediaTypeSniffer
import com.promenar.infinity.data.model.MessageDocumentAttachment
import com.promenar.infinity.infra.util.Sha256Utils
import com.promenar.infinity.platform.MimeTypes

sealed interface DocumentReadResult {
    data class Success(val attachment: MessageDocumentAttachment) : DocumentReadResult
    data class Rejected(val reason: DocumentReadRejectReason) : DocumentReadResult
}

enum class DocumentReadRejectReason {
    UnsupportedDocument,
    EmptyDocument,
    DocumentTooLarge,
    BinaryContent,
    InvalidTextEncoding,
    ReadFailed,
}

internal const val MAX_CONTEXT_DOCUMENT_BYTES = 1024L * 1024L
internal const val AGENT_INLINE_DOCUMENT_BYTES = 64L * 1024L
internal const val MAX_RAW_WORKSPACE_ATTACHMENT_BYTES = 50L * 1024L * 1024L

data class RawAttachmentPayload(
    val name: String,
    val mimeType: String,
    val bytes: ByteArray,
    val sizeBytes: Long,
    val sha256: String,
) {
    override fun equals(other: Any?): Boolean =
        other is RawAttachmentPayload && name == other.name && mimeType == other.mimeType &&
            sizeBytes == other.sizeBytes && sha256 == other.sha256 && bytes.contentEquals(other.bytes)

    override fun hashCode(): Int {
        var result = name.hashCode()
        result = 31 * result + mimeType.hashCode()
        result = 31 * result + bytes.contentHashCode()
        result = 31 * result + sizeBytes.hashCode()
        return 31 * result + sha256.hashCode()
    }
}

sealed interface RawAttachmentReadResult {
    data class Success(val payload: RawAttachmentPayload) : RawAttachmentReadResult
    data class Rejected(val reason: DocumentReadRejectReason) : RawAttachmentReadResult
}

internal fun rawAttachmentResult(
    name: String,
    bytes: ByteArray,
    maxBytes: Long,
    mimeHint: String? = null,
): RawAttachmentReadResult {
    if (bytes.isEmpty()) return RawAttachmentReadResult.Rejected(DocumentReadRejectReason.EmptyDocument)
    if (bytes.size.toLong() > maxBytes) return RawAttachmentReadResult.Rejected(DocumentReadRejectReason.DocumentTooLarge)
    val unknown = "application/octet-stream"
    val sniffed = MediaTypeSniffer.sniff(bytes.copyOf(minOf(bytes.size, 4096)), name).mimeType
    val mime = sniffed.takeUnless { it == unknown } ?: MimeTypes.fromFileName(name)
        ?: mimeHint?.substringBefore(';')?.trim()?.lowercase()?.takeIf { '/' in it }
        ?: unknown
    return RawAttachmentReadResult.Success(
        RawAttachmentPayload(name, mime, bytes, bytes.size.toLong(), Sha256Utils.hash(bytes)),
    )
}
