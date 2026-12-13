package com.promenar.infinity.data.rag

import com.promenar.infinity.data.local.db.entity.KgEdgeEntity
import com.promenar.infinity.data.local.db.entity.KgNodeEntity
import com.promenar.infinity.data.local.db.entity.VectorEntity

private val noGraphCommit: suspend () -> Unit = {}
private val noIndexValidation: () -> Unit = {}

data class DocumentIndexCandidate(
    val vectors: List<VectorEntity>,
    val nodes: List<KgNodeEntity> = emptyList(),
    val edges: List<KgEdgeEntity> = emptyList(),
    val graphExtracted: Boolean = false,
    val contentTruncated: Boolean = false,
    val kgProgress: KgExtractionProgress? = null,
    val kgFailure: KgExtractionStatus? = null,
    val preserveExistingGraph: Boolean = false,
    val onGraphCommitted: suspend () -> Unit = noGraphCommit,
    val onEmbeddingCommitted: suspend () -> Unit = noGraphCommit,
    val validateBeforeCommit: () -> Unit = noIndexValidation,
    val edgeMentions: Map<String, KgCandidateMention> = emptyMap(),
)

data class KgCandidateMention(
    val windowIndex: Int,
    val charStart: Int,
    val charEnd: Int,
    val kind: String,
    val family: String?,
    val quote: String?,
    val positionCoarse: Boolean,
    val flashback: Boolean,
)
