package com.promenar.infinity.data.files

import com.promenar.infinity.data.library.graphStateFor
import com.promenar.infinity.data.rag.VectorizationQueue
import com.promenar.infinity.domain.files.FileGraphState

internal interface GraphStatePort {
    fun state(extractedAt: Long?, updatedAt: Long, error: String?): FileGraphState
    fun isGraphIssue(error: String?): Boolean
}

internal val platformGraphState: GraphStatePort = object : GraphStatePort {
    override fun state(extractedAt: Long?, updatedAt: Long, error: String?): FileGraphState =
        graphStateFor(extractedAt, updatedAt, error)

    override fun isGraphIssue(error: String?): Boolean =
        error == VectorizationQueue.KG_CONFIRMATION_REQUIRED || VectorizationQueue.isGraphRetryError(error)
}
