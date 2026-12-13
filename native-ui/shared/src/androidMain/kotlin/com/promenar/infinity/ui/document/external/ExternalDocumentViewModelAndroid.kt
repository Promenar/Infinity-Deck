package com.promenar.infinity.ui.document.external

import com.promenar.infinity.data.document.external.ExternalLibrarySaveResult

actual typealias ExternalDocumentFolder = com.promenar.infinity.share.core.ShareKnowledgeFolder

actual typealias ExternalDocumentSessionChoice = com.promenar.infinity.share.core.ShareSessionChoice

internal fun ExternalLibrarySaveResult.toExternalDocumentSaveResult(): ExternalDocumentLibrarySaveResult = when (this) {
    is ExternalLibrarySaveResult.Saved -> ExternalDocumentLibrarySaveResult.Saved(documentId, name, path)
    is ExternalLibrarySaveResult.Failed -> ExternalDocumentLibrarySaveResult.Failed(reason?.name)
}
