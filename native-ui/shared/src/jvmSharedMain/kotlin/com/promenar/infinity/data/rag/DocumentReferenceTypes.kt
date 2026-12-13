package com.promenar.infinity.data.rag

internal const val DOCUMENT_REFERENCE_DOCX_MIME = "application/vnd.openxmlformats-officedocument.wordprocessingml.document"
internal const val DOCUMENT_REFERENCE_DOC_MIME = "application/msword"
internal const val DOCUMENT_REFERENCE_HTML_MIME = "text/html"
internal val DOCUMENT_REFERENCE_TEXT_MIME_TYPES = setOf("text/plain", "text/markdown", "text/csv", "application/json")
internal val SUPPORTED_DOCUMENT_REFERENCE_MIME_TYPES = DOCUMENT_REFERENCE_TEXT_MIME_TYPES + setOf("application/pdf", DOCUMENT_REFERENCE_DOCX_MIME, DOCUMENT_REFERENCE_DOC_MIME, DOCUMENT_REFERENCE_HTML_MIME)
