package com.promenar.infinity.data.files

import com.promenar.infinity.data.library.graphStateFor
import com.promenar.infinity.data.rag.VectorizationQueue

internal actual val platformGraphState: GraphStatePort = object : GraphStatePort {
    override fun state(extractedAt: Long?, updatedAt: Long, error: String?) =
        graphStateFor(extractedAt, updatedAt, error)

    override fun isGraphIssue(error: String?) =
        error == VectorizationQueue.KG_CONFIRMATION_REQUIRED || VectorizationQueue.isGraphRetryError(error)
}
