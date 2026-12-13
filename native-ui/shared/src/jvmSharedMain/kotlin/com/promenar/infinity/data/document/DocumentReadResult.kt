package com.promenar.infinity.data.document

import com.promenar.infinity.data.model.MessageDocumentAttachment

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
