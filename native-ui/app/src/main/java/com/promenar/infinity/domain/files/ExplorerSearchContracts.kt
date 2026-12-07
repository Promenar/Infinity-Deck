package com.promenar.infinity.domain.files

import kotlinx.coroutines.flow.Flow
import java.text.Normalizer
import java.util.Locale

data class ExplorerSearchQuery(
    val text: String,
    val types: Set<FileTypeFilter> = emptySet(),
    val modifiedAfter: Long? = null,
    val includeSftp: Boolean = false,
    val scopeLocationIds: Set<String>? = null,
    val limitPerScope: Int = 40,
    val totalLimit: Int = 200,
)

enum class ExplorerSearchScopeStatus { SEARCHING, COMPLETED, TRUNCATED, TIMED_OUT, REVOKED, SKIPPED_REMOTE, FAILED }

data class ExplorerSearchHit(
    val locationId: String,
    val locationTitle: String,
    val locationKind: FileLocationKind,
    val storageKind: FileLocationStorageKind,
    val item: FileItem,
    val parentPath: String,
    val uri: ResourceUri?,
)

data class ExplorerSearchScopeResult(
    val locationId: String,
    val locationTitle: String,
    val locationKind: FileLocationKind,
    val storageKind: FileLocationStorageKind,
    val status: ExplorerSearchScopeStatus,
    val hits: List<ExplorerSearchHit> = emptyList(),
    val scannedEntries: Int = 0,
    val message: String? = null,
)

data class ExplorerSearchSnapshot(
    val query: ExplorerSearchQuery,
    val running: Boolean,
    val scopes: List<ExplorerSearchScopeResult>,
) {
    val allHits: List<ExplorerSearchHit>
        get() = scopes.asSequence()
            .flatMap { it.hits.asSequence() }
            .take(query.totalLimit.coerceAtLeast(0))
            .toList()
}

interface ExplorerSearch {
    fun search(locations: List<FileLocation>, query: ExplorerSearchQuery): Flow<ExplorerSearchSnapshot>
}

fun normalizeExplorerSearchNeedle(raw: String): String =
    Normalizer.normalize(raw.trim(), Normalizer.Form.NFKC).lowercase(Locale.ROOT)

fun matchesExplorerSearchName(name: String, normalizedNeedle: String): Boolean =
    normalizedNeedle.isEmpty() || normalizeExplorerSearchNeedle(name).contains(normalizedNeedle)
