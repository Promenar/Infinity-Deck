package com.promenar.infinity.ui.document.external

actual data class ExternalDocumentFolder actual constructor(
    actual val uuid: String,
    actual val name: String,
    actual val path: String,
)

actual data class ExternalDocumentSessionChoice actual constructor(
    actual val sessionId: String,
    actual val title: String,
    actual val updatedAt: Long,
)
