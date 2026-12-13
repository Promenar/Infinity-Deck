package com.promenar.infinity.data.files

import com.promenar.infinity.data.storage.SftpDirectoryBudget
import com.promenar.infinity.domain.files.DefaultResourceUriCodec
import com.promenar.infinity.domain.files.ExplorerSearchQuery
import com.promenar.infinity.domain.files.ExplorerSearchScopeStatus
import com.promenar.infinity.domain.files.FileItem
import com.promenar.infinity.domain.files.FileLocation
import com.promenar.infinity.domain.files.FileLocationCapabilities
import com.promenar.infinity.domain.files.FileLocationKind
import com.promenar.infinity.domain.files.FileLocationStorageKind
import com.promenar.infinity.domain.files.FileOpCode
import com.promenar.infinity.domain.files.FileOpException
import com.promenar.infinity.domain.files.FileOperations
import com.promenar.infinity.domain.files.FileRef
import com.promenar.infinity.domain.files.FileSearchQuery
import com.promenar.infinity.domain.files.FileTypeFilter
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException

@OptIn(ExperimentalCoroutinesApi::class)
class DefaultExplorerSearchTest {
    @Test
    fun normalizesNamesAndAppliesTypeAndStrictModifiedFilters() = runTest {
        val location = local.copy(rootUri = DefaultResourceUriCodec.parse("infinity://project/test/scope"))
        val operations = ListingOperations { id, path ->
            if (path != "/") return@ListingOperations emptyList()
            listOf(
                file(id, "/readme.md", modified = 11),
                file(id, "/README.pdf", modified = 10),
                file(id, "/ReadMe.png", modified = 12),
                file(id, "/manual.md", modified = 13),
                directory(id, "/ReadMe"),
            )
        }
        val search = DefaultExplorerSearch(operations)

        val filtered = search.search(listOf(location), ExplorerSearchQuery(
            " ＲｅａｄＭｅ ", types = setOf(FileTypeFilter.DOCUMENT), modifiedAfter = 10,
        )).toList().last()
        val hit = filtered.allHits.single()

        assertEquals("readme.md", hit.item.name)
        assertEquals("/", hit.parentPath)
        assertEquals("infinity://project/test/scope/readme.md", hit.uri?.let(DefaultResourceUriCodec::format))
        assertEquals(5, filtered.scopes.single().scannedEntries)

        val typeOnly = search.search(listOf(location), ExplorerSearchQuery(
            " ", types = setOf(FileTypeFilter.IMAGE),
        )).toList().last()
        assertEquals(listOf("ReadMe.png"), typeOnly.allHits.map { it.item.name })
        val dateOnly = search.search(listOf(location), ExplorerSearchQuery(
            "", modifiedAfter = 12,
        )).toList().last()
        assertEquals(listOf("manual.md"), dateOnly.allHits.map { it.item.name })
    }

    @Test
    fun blankQueryAndEmptyExplicitScopeFinishWithoutListing() = runTest {
        val operations = ListingOperations { _, _ -> error("意外列出目录") }
        val search = DefaultExplorerSearch(operations)
        for (query in listOf(ExplorerSearchQuery(" \t"), ExplorerSearchQuery("x", scopeLocationIds = emptySet()))) {
            val snapshot = search.search(listOf(local), query).toList().single()
            assertFalse(snapshot.running)
            assertTrue(snapshot.scopes.isEmpty())
        }
        assertTrue(operations.calls.isEmpty())
    }

    @Test
    fun localScopeFinishesWhileSftpKeepsItsOwnConcurrencySlot() = runTest {
        val remoteStarted = CompletableDeferred<Unit>()
        val releaseRemote = CompletableDeferred<Unit>()
        val operations = ListingOperations { id, _ ->
            if (id == remote.id) {
                remoteStarted.complete(Unit)
                releaseRemote.await()
            } else {
                remoteStarted.await()
            }
            listOf(file(id, "/match.txt"))
        }
        val search = DefaultExplorerSearch(operations, localConcurrency = 1, remoteConcurrency = 1)
        val snapshots = search.search(listOf(remote, local), ExplorerSearchQuery("match", includeSftp = true))
            .onEach { snapshot ->
                if (snapshot.scopes[1].status == ExplorerSearchScopeStatus.COMPLETED) releaseRemote.complete(Unit)
            }
            .toList()

        assertEquals(3, snapshots.size)
        assertTrue(snapshots[0].running)
        assertEquals(List(2) { ExplorerSearchScopeStatus.SEARCHING }, snapshots[0].scopes.map { it.status })
        assertTrue(snapshots[1].running)
        assertEquals(ExplorerSearchScopeStatus.SEARCHING, snapshots[1].scopes[0].status)
        assertEquals(local.id, snapshots[1].allHits.single().locationId)
        assertFalse(snapshots[2].running)
        assertEquals(listOf(remote.id, local.id), snapshots[2].allHits.map { it.locationId })
        assertEquals(List(2) { ExplorerSearchScopeStatus.COMPLETED }, snapshots[2].scopes.map { it.status })
    }

    @Test
    fun skipsSftpUntilExplicitlyIncluded() = runTest {
        val operations = ListingOperations { id, _ -> listOf(file(id, "/match.txt")) }
        val search = DefaultExplorerSearch(operations)

        val skipped = search.search(listOf(remote), ExplorerSearchQuery("match")).toList().single()
        assertFalse(skipped.running)
        assertEquals(ExplorerSearchScopeStatus.SKIPPED_REMOTE, skipped.scopes.single().status)
        assertTrue(operations.calls.isEmpty())

        val included = search.search(listOf(remote), ExplorerSearchQuery("match", includeSftp = true)).toList().last()
        assertEquals(ExplorerSearchScopeStatus.COMPLETED, included.scopes.single().status)
        assertEquals(remote.id, included.allHits.single().locationId)
        assertEquals(listOf(FileRef(remote.id, "/")), operations.calls)
    }

    @Test
    fun truncatesDeviceTraversalAtDefaultDepth() = runTest {
        val operations = ListingOperations { id, path ->
            listOf(directory(id, path.trimEnd('/') + "/child"))
        }
        val snapshot = DefaultExplorerSearch(operations).search(listOf(device), ExplorerSearchQuery("missing"))
            .toList().last()

        assertEquals(ExplorerSearchScopeStatus.TRUNCATED, snapshot.scopes.single().status)
        assertEquals(12, snapshot.scopes.single().scannedEntries)
        assertEquals(11, operations.calls.last().path.count { it == '/' })
    }

    @Test
    fun truncatesDeviceTraversalAtEntryLimit() = runTest {
        val operations = ListingOperations { id, _ -> List(5_001) { file(id, "/file-$it") } }
        val result = DefaultExplorerSearch(operations).search(listOf(device), ExplorerSearchQuery("missing"))
            .toList().last().scopes.single()

        assertEquals(ExplorerSearchScopeStatus.TRUNCATED, result.status)
        assertEquals(5_000, result.scannedEntries)
    }

    @Test
    fun sftpListingsRespectTransportAndRemainingScopeBudgets() = runTest {
        val limits = mutableListOf<Int>()
        val operations = ListingOperations { id, path ->
            val limit = requireNotNull(currentCoroutineContext()[SftpDirectoryBudget]).limit
            limits.add(limit)
            if (path == "/") {
                listOf(directory(id, "/next")) + List(limit - 1) { file(id, "/file-$it") }
            } else {
                List(limit) { file(id, "/next/file-$it") }
            }
        }
        val result = DefaultExplorerSearch(operations)
            .search(listOf(remote), ExplorerSearchQuery("missing", includeSftp = true)).toList().last().scopes.single()

        assertEquals(listOf(1_024, 976), limits)
        assertEquals(2_000, result.scannedEntries)
        assertEquals(ExplorerSearchScopeStatus.TRUNCATED, result.status)
    }

    @Test
    fun limitsScopeHitsAndAggregatesInInputOrder() = runTest {
        val operations = ListingOperations { id, _ ->
            listOf(file(id, "/match-a"), file(id, "/match-b"), file(id, "/match-c"))
        }
        val query = ExplorerSearchQuery("match", limitPerScope = 2, totalLimit = 3)
        val snapshot = DefaultExplorerSearch(operations).search(listOf(local, device), query).toList().last()

        assertEquals(List(2) { ExplorerSearchScopeStatus.TRUNCATED }, snapshot.scopes.map { it.status })
        assertEquals(listOf(2, 2), snapshot.scopes.map { it.scannedEntries })
        assertEquals(listOf(local.id, local.id, device.id), snapshot.allHits.map { it.locationId })
        assertTrue(snapshot.copy(query = query.copy(totalLimit = 0)).allHits.isEmpty())
    }

    @Test
    fun timeoutKeepsHitsCollectedBeforeBlockedListing() = runTest {
        val operations = ListingOperations { id, path ->
            if (path == "/") listOf(file(id, "/match.txt"), directory(id, "/blocked")) else awaitCancellation()
        }
        val budgets = ExplorerSearchBudgets(deviceStorage = ExplorerSearchBudgets.Scope(timeoutMs = 10))
        val result = DefaultExplorerSearch(operations, budgets).search(listOf(device), ExplorerSearchQuery("match"))
            .toList().last().scopes.single()

        assertEquals(ExplorerSearchScopeStatus.TIMED_OUT, result.status)
        assertEquals("match.txt", result.hits.single().item.name)
        assertEquals(2, result.scannedEntries)
    }

    @Test
    fun skipsLinuxRootByDefaultAndPrunesExactPathSegmentsWhenExplicit() = runTest {
        val excluded = listOf("/proc", "/sys", "/dev", "/run", "/mnt", "/workspace", "/home/session", "/.l2s")
        val linuxHome = linuxRoot.copy(id = "linux:home")
        val operations = ListingOperations { id, path ->
            when {
                id == linuxHome.id -> emptyList()
                path == "/" -> excluded.filter { it != "/home/session" }.map { directory(id, it, "match") } +
                    listOf(directory(id, "/mnt2"), directory(id, "/home"))
                path == "/home" -> listOf(directory(id, "/home/session", "match"), directory(id, "/home/session2"))
                path == "/mnt2" || path == "/home/session2" -> listOf(file(id, "$path/match.txt"))
                else -> error("意外列出目录 $path")
            }
        }
        val search = DefaultExplorerSearch(operations)

        val default = search.search(listOf(linuxRoot, linuxHome), ExplorerSearchQuery("match")).toList().last()
        assertEquals(listOf(linuxHome.id), default.scopes.map { it.locationId })
        assertEquals(listOf(FileRef(linuxHome.id, "/")), operations.calls)

        val query = ExplorerSearchQuery("match", scopeLocationIds = setOf(linuxRoot.id))
        val explicit = search.search(listOf(linuxRoot, linuxHome), query).toList().last()
        assertEquals(ExplorerSearchScopeStatus.COMPLETED, explicit.scopes.single().status)
        assertEquals(listOf("/mnt2/match.txt", "/home/session2/match.txt"), explicit.allHits.map { it.item.ref.path })
        assertEquals(listOf("/", "/mnt2", "/home", "/home/session2"),
            operations.calls.filter { it.locationId == linuxRoot.id }.map { it.path })
    }

    @Test
    fun revokedScopesNeverExposePartialHits() = runTest {
        val preRevoked = remote.copy(accessLost = true)
        val operations = ListingOperations { id, path ->
            when (path) {
                "/" -> listOf(file(id, "/match.txt"), directory(id, "/next"))
                else -> if (id == device.id) throw SecurityException()
                    else throw FileOpException(FileOpCode.PERMISSION_LOST)
            }
        }
        val frames = DefaultExplorerSearch(operations)
            .search(listOf(preRevoked, local, device), ExplorerSearchQuery("match")).toList()

        assertEquals(ExplorerSearchScopeStatus.REVOKED, frames.first().scopes.first().status)
        assertEquals(List(3) { ExplorerSearchScopeStatus.REVOKED }, frames.last().scopes.map { it.status })
        assertTrue(frames.all { it.allHits.isEmpty() })
        assertFalse(operations.calls.any { it.locationId == preRevoked.id })
    }

    @Test
    fun sessionRevocationClearsEarlierHitsAndSuppressesLateHitsAcrossScopes() = runTest {
        val sessions = local.copy(id = "sessions", kind = FileLocationKind.SESSION_WORKSPACE)
        val session = sessions.copy(id = "session:test")
        for (firstListingRevoked in listOf(false, true)) {
            val secondListingStarted = CompletableDeferred<Unit>()
            val firstScopePublished = CompletableDeferred<Unit>()
            var sessionListings = 0
            val operations = ListingOperations { id, _ ->
                when (id) {
                    sessions.id -> listOf(directory(session.id, "/", "会话"))
                    device.id -> listOf(file(device.id, "/match.txt"))
                    else -> {
                        val firstListing = ++sessionListings == 1
                        if (firstListing) {
                            secondListingStarted.await()
                        } else {
                            secondListingStarted.complete(Unit)
                            firstScopePublished.await()
                        }
                        if (firstListing == firstListingRevoked) throw FileOpException(FileOpCode.PERMISSION_LOST)
                        listOf(file(session.id, "/match.txt"))
                    }
                }
            }
            val snapshots = DefaultExplorerSearch(operations)
                .search(listOf(sessions, session, device), ExplorerSearchQuery("match"))
                .onEach { snapshot ->
                    if (snapshot.scopes.take(2).count { it.status == ExplorerSearchScopeStatus.SEARCHING } == 1) {
                        firstScopePublished.complete(Unit)
                    }
                }
                .toList()

            assertEquals(!firstListingRevoked, snapshots.any { snapshot ->
                snapshot.allHits.any { it.locationId == session.id }
            })
            assertEquals(ExplorerSearchScopeStatus.REVOKED, snapshots.last().scopes[1].status)
            assertEquals(device.id, snapshots.last().allHits.single().locationId)
        }
    }

    @Test
    fun revokedChildListingClearsWholeSessionCatalogScope() = runTest {
        val sessions = local.copy(id = "sessions", kind = FileLocationKind.SESSION_WORKSPACE)
        val operations = ListingOperations { id, _ ->
            when (id) {
                sessions.id -> listOf(directory("session:ok", "/", "会话一"), directory("session:revoked", "/", "会话二"))
                "session:ok" -> listOf(file(id, "/match.txt"))
                else -> throw FileOpException(FileOpCode.PERMISSION_LOST)
            }
        }
        val scope = DefaultExplorerSearch(operations)
            .search(listOf(sessions), ExplorerSearchQuery("match")).toList().last().scopes.single()

        assertEquals(3, scope.scannedEntries)
        assertEquals(ExplorerSearchScopeStatus.REVOKED, scope.status)
        assertTrue(scope.hits.isEmpty())
    }

    @Test
    fun listingFailuresStayWithinTheirScope() = runTest {
        val operations = ListingOperations { id, _ ->
            when (id) {
                local.id -> throw FileOpException(FileOpCode.NOT_FOUND)
                device.id -> throw IOException("读取失败")
                else -> listOf(file(id, "/match.txt"))
            }
        }
        val snapshot = DefaultExplorerSearch(operations)
            .search(listOf(local, device, linuxRoot), ExplorerSearchQuery("match")).toList().last()

        for (scope in snapshot.scopes.take(2)) {
            assertEquals(ExplorerSearchScopeStatus.FAILED, scope.status)
            assertFalse(scope.message.isNullOrBlank())
        }
        assertEquals(linuxRoot.id, snapshot.allHits.single().locationId)
        assertFalse(snapshot.running)
    }

    @Test
    fun backendCancellationTerminatesSearchWithoutPublishingScopeResult() = runTest {
        val cancelled = CancellationException("目录读取取消")
        val operations = ListingOperations { _, _ -> throw cancelled }
        val result = runCatching {
            DefaultExplorerSearch(operations).search(listOf(local), ExplorerSearchQuery("match")).toList()
        }

        assertTrue(result.exceptionOrNull() is CancellationException)
        assertEquals(cancelled.message, result.exceptionOrNull()?.message)
    }

    @Test
    fun flatMapLatestCancelsOldListingBeforeStartingNewQuery() = runTest {
        val oldListingStarted = CompletableDeferred<Unit>()
        val oldListingCancelled = CompletableDeferred<Unit>()
        val operations = ListingOperations { id, path ->
            if (path == "/wait") {
                oldListingStarted.complete(Unit)
                try {
                    awaitCancellation()
                } finally {
                    oldListingCancelled.complete(Unit)
                }
            } else if (oldListingCancelled.isCompleted) {
                listOf(file(id, "/new.txt"))
            } else {
                listOf(file(id, "/old.txt"), directory(id, "/wait"))
            }
        }
        val search = DefaultExplorerSearch(operations)
        val queries = MutableStateFlow(ExplorerSearchQuery("old"))
        val observed = mutableListOf<String>()
        val result = async {
            queries.flatMapLatest { search.search(listOf(local), it) }
                .onEach { snapshot -> observed.addAll(snapshot.allHits.map { it.item.name }) }
                .first { !it.running }
        }
        oldListingStarted.await()
        queries.value = ExplorerSearchQuery("new")

        assertEquals("new.txt", result.await().allHits.single().item.name)
        assertTrue(oldListingCancelled.isCompleted)
        assertEquals(listOf("new.txt"), observed)
    }

    @Test
    fun expandsSessionCatalogWithSessionUrisAndNormalizedCycleGuard() = runTest {
        val sessions = local.copy(
            id = "sessions",
            kind = FileLocationKind.SESSION_WORKSPACE,
            storageKind = FileLocationStorageKind.BUILTIN,
            rootUri = DefaultResourceUriCodec.parse("infinity://session/catalog/"),
        )
        val operations = ListingOperations { id, path ->
            when (FileRef(id, path)) {
                FileRef("sessions", "/") -> listOf(directory("session:demo", "/", "Match Session"),
                    directory("session:other", "/", "Other Session"))
                FileRef("session:demo", "/") -> listOf(directory(id, "/notes"))
                FileRef("session:other", "/") -> emptyList()
                FileRef("session:demo", "/notes") -> listOf(
                    file(id, "/notes/match #1.md"), directory(id, "//notes/"),
                )
                else -> error("意外目录 $id $path")
            }
        }
        val snapshot = DefaultExplorerSearch(operations).search(listOf(sessions), ExplorerSearchQuery("match"))
            .toList().last()
        val (folder, file) = snapshot.allHits

        assertEquals(ExplorerSearchScopeStatus.COMPLETED, snapshot.scopes.single().status)
        assertEquals("sessions", snapshot.scopes.single().locationId)
        assertEquals("Match Session", folder.item.name)
        assertEquals("infinity://session/demo/", folder.uri?.let(DefaultResourceUriCodec::format))
        assertEquals("session:demo", file.locationId)
        assertEquals("/notes", file.parentPath)
        assertEquals("infinity://session/demo/notes/match%20%231.md", file.uri?.let(DefaultResourceUriCodec::format))
        assertEquals(listOf(FileRef("sessions", "/"), FileRef("session:demo", "/"),
            FileRef("session:other", "/"), FileRef("session:demo", "/notes")), operations.calls)
    }

    @Test
    fun invalidResourceUriDoesNotDiscardMatchingItem() = runTest {
        val location = local.copy(rootUri = DefaultResourceUriCodec.parse("infinity://project/test/"))
        val operations = ListingOperations { id, _ -> listOf(file(id, "/match-\uD800.txt")) }
        val snapshot = DefaultExplorerSearch(operations).search(listOf(location), ExplorerSearchQuery("match"))
            .toList().last()

        assertEquals(ExplorerSearchScopeStatus.COMPLETED, snapshot.scopes.single().status)
        assertNull(snapshot.allHits.single().uri)
    }

    @Test
    fun sessionCatalogDoesNotTraverseKnownRevokedChild() = runTest {
        val sessions = local.copy(id = "sessions", kind = FileLocationKind.SESSION_WORKSPACE)
        val revoked = sessions.copy(id = "session:revoked", accessLost = true)
        val operations = ListingOperations { id, _ ->
            assertEquals(sessions.id, id)
            listOf(directory(revoked.id, "/", "Match Session"))
        }
        val snapshot = DefaultExplorerSearch(operations)
            .search(listOf(sessions, revoked), ExplorerSearchQuery("match")).toList().last()

        assertEquals(listOf(ExplorerSearchScopeStatus.COMPLETED, ExplorerSearchScopeStatus.REVOKED),
            snapshot.scopes.map { it.status })
        assertTrue(snapshot.allHits.isEmpty())
    }

    private class ListingOperations(private val listing: suspend (String, String) -> List<FileItem>) : FileOperations {
        val calls = mutableListOf<FileRef>()

        override suspend fun list(locationId: String, path: String): List<FileItem> {
            calls += FileRef(locationId, path)
            return listing(locationId, path)
        }

        override suspend fun stat(ref: FileRef) = unsupported()
        override suspend fun search(locationId: String, query: FileSearchQuery, limit: Int) = unsupported()
        override suspend fun createFolder(parent: FileRef, name: String) = unsupported()
        override suspend fun createTextFile(parent: FileRef, name: String, content: String) = unsupported()
        override suspend fun rename(ref: FileRef, newName: String) = unsupported()
        override suspend fun copy(sources: List<FileRef>, targetDirectory: FileRef) = unsupported()
        override suspend fun move(sources: List<FileRef>, targetDirectory: FileRef) = unsupported()
        override suspend fun delete(sources: List<FileRef>) = unsupported()
        override suspend fun compress(sources: List<FileRef>, targetDirectory: FileRef, archiveName: String) = unsupported()
        override suspend fun extract(archive: FileRef, targetDirectory: FileRef) = unsupported()
        override suspend fun importUris(uris: List<String>, targetDirectory: FileRef) = unsupported()
        override suspend fun importText(text: String, targetDirectory: FileRef, name: String) = unsupported()
        override suspend fun preview(ref: FileRef, maxTextBytes: Int) = unsupported()
        override suspend fun shareUri(ref: FileRef) = unsupported()

        private fun unsupported(): Nothing = error("搜索仅使用目录列表")
    }

    private companion object {
        val capabilities = FileLocationCapabilities(writable = false, deletable = false, archive = false)
        val local = FileLocation("project:test", FileLocationKind.PROJECT, "项目", capabilities)
        val device = FileLocation("phone:test", FileLocationKind.EXTERNAL_FOLDER, "手机", capabilities,
            storageKind = FileLocationStorageKind.SHARED_STORAGE)
        val remote = FileLocation("sftp:test", FileLocationKind.SFTP_REMOTE, "远程", capabilities)
        val linuxRoot = FileLocation("linux:root", FileLocationKind.LINUX_HOME, "Linux 根目录", capabilities)

        fun file(id: String, path: String, modified: Long = 10) =
            FileItem(FileRef(id, path), path.substringAfterLast('/'), false, 1, modified)

        fun directory(id: String, path: String, name: String = path.substringAfterLast('/')) =
            FileItem(FileRef(id, path), name, true, 0, 10)
    }
}
