package com.promenar.infinity.data.files

import com.promenar.infinity.data.storage.SftpDirectoryBudget
import com.promenar.infinity.domain.files.ExplorerSearch
import com.promenar.infinity.domain.files.ExplorerSearchHit
import com.promenar.infinity.domain.files.ExplorerSearchQuery
import com.promenar.infinity.domain.files.ExplorerSearchScopeResult
import com.promenar.infinity.domain.files.ExplorerSearchScopeStatus
import com.promenar.infinity.domain.files.ExplorerSearchScopeStatus.COMPLETED
import com.promenar.infinity.domain.files.ExplorerSearchScopeStatus.FAILED
import com.promenar.infinity.domain.files.ExplorerSearchScopeStatus.REVOKED
import com.promenar.infinity.domain.files.ExplorerSearchScopeStatus.SEARCHING
import com.promenar.infinity.domain.files.ExplorerSearchScopeStatus.SKIPPED_REMOTE
import com.promenar.infinity.domain.files.ExplorerSearchScopeStatus.TIMED_OUT
import com.promenar.infinity.domain.files.ExplorerSearchScopeStatus.TRUNCATED
import com.promenar.infinity.domain.files.ExplorerSearchSnapshot
import com.promenar.infinity.domain.files.FileItem
import com.promenar.infinity.domain.files.FileLocation
import com.promenar.infinity.domain.files.FileLocationStorageKind
import com.promenar.infinity.domain.files.FileOpCode
import com.promenar.infinity.domain.files.FileOpException
import com.promenar.infinity.domain.files.FileOperations
import com.promenar.infinity.domain.files.FileRef
import com.promenar.infinity.domain.files.ResourceId
import com.promenar.infinity.domain.files.ResourceIdentity
import com.promenar.infinity.domain.files.ResourceRelativePath
import com.promenar.infinity.domain.files.ResourceScheme
import com.promenar.infinity.domain.files.ResourceUri
import com.promenar.infinity.domain.files.ResourceUriException
import com.promenar.infinity.domain.files.matchesExplorerSearchName
import com.promenar.infinity.domain.files.normalizeExplorerSearchNeedle
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.io.IOException
import java.util.concurrent.ConcurrentHashMap

data class ExplorerSearchBudgets(
    val local: Scope = Scope(maxDepth = 32, maxEntries = 20_000, timeoutMs = 2_000L),
    val deviceStorage: Scope = Scope(maxDepth = 12, maxEntries = 5_000, timeoutMs = 1_500L),
    val linux: Scope = Scope(maxDepth = 12, maxEntries = 5_000, timeoutMs = 1_500L),
    val sftp: Scope = Scope(maxDepth = 6, maxEntries = 2_000, timeoutMs = 4_000L),
) {
    data class Scope(val maxDepth: Int = 12, val maxEntries: Int = 5_000, val timeoutMs: Long = 1_500L)

    internal fun forLocation(location: FileLocation): Scope = when (location.storageKind) {
        FileLocationStorageKind.SHARED_STORAGE, FileLocationStorageKind.EXTERNAL_MOUNT -> deviceStorage
        FileLocationStorageKind.LINUX_HOME -> linux
        FileLocationStorageKind.SFTP_REMOTE -> sftp
        else -> local
    }
}

class DefaultExplorerSearch(
    private val operations: FileOperations,
    private val budgets: ExplorerSearchBudgets = ExplorerSearchBudgets(),
    private val localConcurrency: Int = 4,
    private val remoteConcurrency: Int = 2,
) : ExplorerSearch {
    override fun search(locations: List<FileLocation>, query: ExplorerSearchQuery): Flow<ExplorerSearchSnapshot> = channelFlow {
        val needle = normalizeExplorerSearchNeedle(query.text)
        if (needle.isEmpty() && query.types.isEmpty() && query.modifiedAfter == null) {
            send(ExplorerSearchSnapshot(query, running = false, scopes = emptyList()))
            return@channelFlow
        }

        val candidates = when {
            query.scopeLocationIds != null -> locations.filter { it.id in query.scopeLocationIds }
            locations.any { it.id == "linux:home" } -> locations.filterNot { it.id == "linux:root" }
            else -> locations
        }
        val revokedIds = ConcurrentHashMap.newKeySet<String>()
        locations.filter { it.accessLost }.mapTo(revokedIds) { it.id }
        val initialScopes = candidates.map { location ->
            val status = when {
                location.id in revokedIds -> REVOKED
                location.isRemote() && !query.includeSftp -> SKIPPED_REMOTE
                else -> SEARCHING
            }
            ExplorerSearchScopeResult(location.id, location.title, location.kind, location.storageKind, status)
        }
        val scopes = initialScopes.toMutableList()
        fun snapshot(): ExplorerSearchSnapshot {
            val visibleScopes = scopes.map { it.withoutRevokedHits(revokedIds) }
            return ExplorerSearchSnapshot(query, visibleScopes.any { it.status == SEARCHING }, visibleScopes)
        }

        send(snapshot())
        if (initialScopes.none { it.status == SEARCHING }) return@channelFlow

        val local = Semaphore(localConcurrency)
        val remote = Semaphore(remoteConcurrency)
        val mutex = Mutex()
        val pending = initialScopes.indices.filter { initialScopes[it].status == SEARCHING }
        pending.map { index ->
            val location = candidates[index]
            val initial = initialScopes[index]
            val permits = if (location.isRemote()) remote else local
            async {
                permits.withPermit {
                    val result = scanScope(location, initial, query, needle, revokedIds)
                    mutex.withLock {
                        ensureActive()
                        // 同步登记撤权、更新范围状态并发送快照。
                        result.revokedLocationId?.let(revokedIds::add)
                        scopes[index] = result.scope
                        send(snapshot())
                    }
                }
            }
        }.awaitAll()
    }

    private suspend fun scanScope(
        location: FileLocation,
        initial: ExplorerSearchScopeResult,
        query: ExplorerSearchQuery,
        needle: String,
        revokedIds: Set<String>,
    ): ScanResult {
        val budget = budgets.forLocation(location)
        val progress = ScopeProgress(location.id)
        var message: String? = null
        val status = try {
            withTimeoutOrNull(budget.timeoutMs) {
                traverse(location, query, needle, budget, progress, revokedIds)
            } ?: TIMED_OUT
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: SecurityException) {
            REVOKED
        } catch (failure: FileOpException) {
            if (failure.code == FileOpCode.PERMISSION_LOST) {
                REVOKED
            } else {
                message = "读取目录失败（${failure.code.name}）"
                FAILED
            }
        } catch (_: IOException) {
            message = "读取目录时发生 I/O 错误"
            FAILED
        }
        val scope = initial.copy(
            status = status,
            hits = if (status == REVOKED) emptyList() else progress.hits.toList(),
            scannedEntries = progress.scannedEntries,
            message = message,
        )
        return ScanResult(scope, progress.listingLocationId.takeIf { status == REVOKED })
    }

    private suspend fun traverse(
        location: FileLocation,
        query: ExplorerSearchQuery,
        needle: String,
        budget: ExplorerSearchBudgets.Scope,
        progress: ScopeProgress,
        revokedIds: Set<String>,
    ): ExplorerSearchScopeStatus {
        if (budget.maxDepth <= 0 || budget.maxEntries <= 0 || query.limitPerScope <= 0) return TRUNCATED
        val context = currentCoroutineContext()
        val root = FileRef(location.id, "/")
        val catalog = location.id == "sessions"
        val remote = location.isRemote()
        val visited = mutableSetOf(root)
        val queue = ArrayDeque<Directory>()
        queue.addLast(Directory(root, location.title, depth = 0))
        var incomplete = false
        while (queue.isNotEmpty()) {
            context.ensureActive()
            val directory = queue.removeFirst()
            val (id, path) = directory.ref
            if (id in revokedIds) continue
            progress.listingLocationId = id
            val children = if (remote) {
                val listLimit = minOf(SFTP_DIRECTORY_LIMIT, budget.maxEntries - progress.scannedEntries)
                withContext(SftpDirectoryBudget(listLimit)) { operations.list(id, path) }.also {
                    if (it.size >= listLimit) incomplete = true
                }
            } else {
                operations.list(id, path)
            }
            for (item in children) {
                context.ensureActive()
                progress.scannedEntries++
                val sessionRoot = catalog && directory.depth == 0 && item.isDirectory &&
                    item.ref.locationId.startsWith("session:") && item.ref.path == "/"
                val sameLocation = item.ref.locationId == directory.ref.locationId
                if ((sessionRoot || sameLocation) && item.ref.locationId !in revokedIds) {
                    val itemPath = normalizedPathOrNull(item.ref.path)
                    val excluded = location.id == "linux:root" && (itemPath == null || isExcludedLinuxPath(itemPath))
                    if (!excluded) {
                        val title = if (sessionRoot) item.name else directory.title
                        if (query.matches(item, needle)) {
                            progress.hits += ExplorerSearchHit(
                                item.ref.locationId, title, location.kind, location.storageKind, item,
                                directory.ref.path, resourceUriOrNull(location, item.ref),
                            )
                        }
                        if (item.isDirectory && itemPath != null) {
                            val ref = FileRef(item.ref.locationId, itemPath)
                            if (visited.add(ref)) {
                                val depth = directory.depth + 1
                                if (depth < budget.maxDepth) queue.addLast(Directory(ref, title, depth))
                                else incomplete = true
                            }
                        }
                    }
                }
                if (progress.scannedEntries >= budget.maxEntries || progress.hits.size >= query.limitPerScope) {
                    return TRUNCATED
                }
            }
        }
        return if (incomplete) TRUNCATED else COMPLETED
    }

    private fun ExplorerSearchQuery.matches(item: FileItem, needle: String): Boolean =
        (modifiedAfter == null || item.lastModified > modifiedAfter) &&
            (types.isEmpty() || !item.isDirectory && classifyFile(item.name, item.mimeType) in types) &&
            matchesExplorerSearchName(item.name, needle)

    private fun FileLocation.isRemote() = storageKind == FileLocationStorageKind.SFTP_REMOTE

    private fun ExplorerSearchScopeResult.withoutRevokedHits(revokedIds: Set<String>): ExplorerSearchScopeResult = when {
        status == SEARCHING || status == REVOKED || revokedIds.isEmpty() -> this
        locationId in revokedIds -> copy(status = REVOKED, hits = emptyList(), message = null)
        hits.any { it.locationId in revokedIds } -> copy(hits = hits.filterNot { it.locationId in revokedIds })
        else -> this
    }

    private fun normalizedPathOrNull(path: String): String? = try {
        normalizeFilePath(path)
    } catch (_: FileOpException) {
        null
    }

    private fun resourceUriOrNull(location: FileLocation, ref: FileRef): ResourceUri? = try {
        val root = location.rootUri.takeIf { ref.locationId == location.id }
            ?: ref.locationId.takeIf { it.startsWith("session:") }?.let { id ->
                ResourceUri(ResourceIdentity(ResourceScheme.SESSION, ResourceId(id.removePrefix("session:"))))
            }
        root?.let {
            val relativePath = ResourceRelativePath.fromDisplayPath(ref.path)
            val combined = it.path.displayPath.trimEnd('/') + relativePath.displayPath.takeUnless { path -> path == "/" }.orEmpty()
            it.copy(path = ResourceRelativePath.fromDisplayPath(combined))
        }
    } catch (_: ResourceUriException) {
        null
    }

    private fun isExcludedLinuxPath(path: String) = LINUX_EXCLUDED_PATHS.any { path == it || path.startsWith("$it/") }

    private data class Directory(val ref: FileRef, val title: String, val depth: Int)

    private data class ScanResult(val scope: ExplorerSearchScopeResult, val revokedLocationId: String?)

    private class ScopeProgress(var listingLocationId: String) {
        val hits = mutableListOf<ExplorerSearchHit>()
        var scannedEntries = 0
    }

    private companion object {
        const val SFTP_DIRECTORY_LIMIT = 1024
        val LINUX_EXCLUDED_PATHS = listOf("/proc", "/sys", "/dev", "/run", "/.l2s", "/workspace", "/home/session", "/mnt")
    }
}
