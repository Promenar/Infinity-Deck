package com.promenar.infinity.data.files

import com.promenar.infinity.domain.files.FileGraphState

internal interface GraphStatePort {
    fun state(extractedAt: Long?, updatedAt: Long, error: String?): FileGraphState
    fun isGraphIssue(error: String?): Boolean
}

internal expect val platformGraphState: GraphStatePort
