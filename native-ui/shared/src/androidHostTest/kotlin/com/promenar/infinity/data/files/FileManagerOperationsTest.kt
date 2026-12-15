package com.promenar.infinity.data.files

import androidx.test.core.app.ApplicationProvider
import android.content.Context
import com.promenar.infinity.data.local.db.dao.VectorizationTaskDao
import com.promenar.infinity.data.local.db.entity.SessionEntity
import com.promenar.infinity.data.local.db.entity.FileEntry
import com.promenar.infinity.data.rag.FileIndexEventSink
import com.promenar.infinity.data.session.SessionExecutionGate
import com.promenar.infinity.data.ssh.SshFailure
import com.promenar.infinity.domain.files.*
import com.promenar.infinity.domain.repository.IWorkspaceRepository
import com.promenar.infinity.domain.storage.ExternalFolderBackend
import com.promenar.infinity.domain.storage.ExternalFolderEntry
import com.promenar.infinity.domain.storage.ExternalFolderException
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class FileManagerOperationsTest {
    @Test fun `外部文件夹保留原映射和可读原因`() {
        val original = ExternalFolderException("UNAVAILABLE", "目录授权已失效")
        val failure = mapped(original)
        assertEquals(FileOpCode.PERMISSION_LOST, failure.code)
        assertEquals("目录授权已失效", failure.message)
        assertSame(original, failure.cause)
    }

    @Test fun `远程目录读取返回细分错误和可读原因`() = runBlocking<Unit> {
        val remote = "external:remote"
        val backend = mockk<ExternalFolderBackend>()
        val ops = operations(mapOf(remote to backend))
        val failures = listOf(
            Triple(ExternalFolderException("TIMEOUT", "远程目录当前不可用，请刷新重试"), FileOpCode.IO, "远程目录当前不可用，请刷新重试"),
            Triple(ExternalFolderException("ACCESS_DENIED", "远程服务器拒绝文件访问"), FileOpCode.PERMISSION_LOST, "远程服务器拒绝文件访问"),
            Triple(SshFailure("HOST_NOT_FOUND"), FileOpCode.NOT_FOUND, "SSH 主机配置缺失"),
            Triple(SshFailure("RUNTIME_CLOSED"), FileOpCode.IO, "远程目录当前不可用，请刷新重试"),
        )
        for ((original, code, message) in failures) {
            coEvery { backend.stat("/") } throws original
            val failure = runCatching { ops.list(remote, "/") }.exceptionOrNull() as FileOpException
            assertEquals(code, failure.code)
            assertEquals(message, failure.message)
            assertSame(original, failure.cause)
        }
    }

    @Test fun 超过八MiB的未缓存远程预览只返回元数据且分享拒绝隐式拉取() = runBlocking<Unit> {
        val root = java.nio.file.Files.createTempDirectory("sftp-preview").toFile()
        val size = com.promenar.infinity.data.storage.REMOTE_AUTO_PREVIEW_MAX_BYTES + 1
        val backend = mockk<ExternalFolderBackend> {
            coEvery { stat("/large.pdf") } returns ExternalFolderEntry("/large.pdf", "large.pdf", false, size, 123)
        }
        try {
            com.promenar.infinity.data.storage.RemotePreviewCache(root).use { cache ->
                val ops = remoteOperations(backend, cache)
                val ref = FileRef("external:remote", "/large.pdf")
                val details = ops.preview(ref) as FilePreview.RemoteDetails
                assertEquals(size, details.sizeBytes)
                assertEquals("/archive/large.pdf", details.remotePath)
                assertEquals("/mnt/drive/large.pdf", details.virtualPath)
                assertEquals(FileOpCode.TOO_LARGE, (runCatching { ops.shareUri(ref) }.exceptionOrNull() as FileOpException).code)
                coVerify(exactly = 0) { backend.read(any(), any()) }
                coVerify(exactly = 0) { backend.readStream<Any>(any(), any(), any()) }
            }
        } finally { root.deleteRecursively() }
    }

    @Test fun 大文件命中缓存时复用本地内容并提供带副档名的共享文件() = runBlocking<Unit> {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val staged = java.io.File.createTempFile("sftp-preview-share", ".tmp", context.cacheDir)
        val size = com.promenar.infinity.data.storage.REMOTE_AUTO_PREVIEW_MAX_BYTES + 1
        staged.outputStream().buffered().use { file ->
            val prefix = "远程内容".toByteArray()
            val spaces = ByteArray(64 * 1024) { ' '.code.toByte() }
            file.write(prefix)
            var remaining = size - prefix.size
            while (remaining > 0) {
                val count = minOf(remaining, spaces.size.toLong()).toInt()
                file.write(spaces, 0, count)
                remaining -= count
            }
        }
        val backend = mockk<ExternalFolderBackend> {
            coEvery { stat("/large.txt") } returns ExternalFolderEntry("/large.txt", "large.txt", false, size, 123)
        }
        val key = com.promenar.infinity.data.storage.RemotePreviewKey("host-digest", "/archive/large.txt", size, 123)
        try {
            com.promenar.infinity.data.storage.RemotePreviewCache(context.cacheDir).use { cache ->
                cache.clear()
                cache.publishVerified(key, staged, com.promenar.infinity.data.storage.sha256File(staged), cache.generationToken())
                val operations = remoteOperations(backend, cache)
                val preview = operations.preview(FileRef("external:remote", "/large.txt"), "远程内容".toByteArray().size) as FilePreview.Text
                assertEquals("远程内容", preview.content)
                assertTrue(preview.truncated)
                val shared = requireNotNull(cache.shareFile(key))
                assertEquals("txt", shared.extension)
                assertEquals(size, shared.length())
                assertTrue(shared.toPath().startsWith(context.cacheDir.toPath().resolve("workspace-media-share")))
                assertTrue(java.nio.file.Files.isSameFile(shared.toPath(), staged.toPath()))
                coVerify(exactly = 0) { backend.readStream<Any>(any(), any(), any()) }
                cache.clear()
                assertFalse(shared.exists())
            }
        } finally { staged.delete() }
    }

    @Test fun 小文本远程预览走共享缓存且重复打开只拉取一次() = runBlocking<Unit> {
        val root = java.nio.file.Files.createTempDirectory("sftp-preview-text").toFile()
        val bytes = "远程文本".toByteArray()
        val path = "/readme.txt"
        val memory = MemoryFileBackend().apply { addFile(path, bytes) }
        val pulls = java.util.concurrent.atomic.AtomicInteger()
        val backend = object : ExternalFolderBackend by memory {
            override suspend fun <T> readStream(path: String, maxBytes: Long, consume: suspend (java.io.InputStream) -> T): T {
                pulls.incrementAndGet()
                return bytes.inputStream().use { consume(it) }
            }
        }
        try {
            com.promenar.infinity.data.storage.RemotePreviewCache(root).use { cache ->
                val ops = remoteOperations(backend, cache)
                repeat(2) { assertEquals("远程文本", (ops.preview(FileRef("external:remote", path)) as FilePreview.Text).content) }
                assertEquals(1, pulls.get())
                assertEquals(bytes.size.toLong(), cache.stats.value.usedBytes)
            }
        } finally { root.deleteRecursively() }
    }

    @Test fun 远程搜索限制两级三十二目录和一千条目() = runBlocking<Unit> {
        val directoryCalls = mutableListOf<String>()
        val backend = object : ExternalFolderBackend by mockk<ExternalFolderBackend>() {
            override suspend fun stat(path: String) = ExternalFolderEntry(path, "", true, 0, 0)

            override suspend fun list(path: String): List<ExternalFolderEntry> {
                directoryCalls += path
                return if (path == "/") (1..40).map { ExternalFolderEntry("/dir$it", "dir$it", true, 0, 0) }
                else listOf(ExternalFolderEntry("$path/nested", "nested", true, 0, 0))
            }
        }
        val ops = remoteOperations(backend)
        val dirs = ops.search("external:remote", FileSearchQuery(""), 2_000)
        assertEquals(32, directoryCalls.size)
        assertTrue(directoryCalls.all { it.count { char -> char == '/' } == 1 })
        assertTrue(dirs.none { it.item.ref.path.count { char -> char == '/' } > 2 })

        val manyFiles = object : ExternalFolderBackend by backend {
            override suspend fun list(path: String) =
                (1..1_100).map { ExternalFolderEntry("/f$it.txt", "f$it.txt", false, 1, 1) }
        }
        assertEquals(1_000, remoteOperations(manyFiles).search("external:remote", FileSearchQuery(""), 2_000).size)
    }

    private fun remoteOperations(
        backend: ExternalFolderBackend,
        cache: com.promenar.infinity.data.storage.RemotePreviewCache? = null,
    ): DefaultFileOperations {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val mount = com.promenar.infinity.domain.storage.ExternalMount("remote", "drive", "sftp_remote",
            """{"v":1,"host_alias":"nas","root_path":"/archive"}""", "session", 1)
        return DefaultFileOperations(context, { id -> FileBackendHandle(id, backend, emptyList(), true, mount = mount) },
            { emptyList() }, mockk(relaxed = true), mockk(relaxed = true), FileIndexEventSink.None,
            FileMutationGuard(SessionExecutionGate()) { false }, remotePreviewCache = cache, remoteHostIdentity = { "host-digest" })
    }

    @Test fun `Linux主目录删除与移动源删除通知实际路径并在失败后失效`() = runBlocking<Unit> {
        val backend = mockk<ExternalFolderBackend>()
        val expected = ExternalFolderEntry("/b.txt", "b.txt", false, 1, 1, "hash", "identity")
        coEvery { backend.delete("/a.txt", null) } returns Unit
        coEvery { backend.delete("/failed.txt", null) } throws IllegalStateException("注入失败")
        coEvery { backend.deleteForTransfer("/b.txt", expected, "hash") } returns Unit
        val invalidated = mutableListOf<String>()
        val guarded = LinuxHomeVersionCleanupBackend(backend) { invalidated += it }
        guarded.delete("/a.txt")
        assertTrue(runCatching { guarded.delete("/failed.txt") }.isFailure)
        guarded.deleteForTransfer("/b.txt", expected, "hash")
        assertEquals(listOf("/root/a.txt", "/root/failed.txt", "/root/b.txt"), invalidated)
    }

    @Test fun `私有文件删除使用选中条目的身份与摘要`() = runBlocking {
        val hash = "a".repeat(64)
        val row = FileEntry(uuid = "item", workspaceRootUuid = "root", parentUuid = "root", name = "a.txt",
            hash = hash, physicalRootPath = "/fixture", materializedPath = "/a.txt", createdAt = 1, updatedAt = 1)
        val backend = mockk<ExternalFolderBackend> {
            coEvery { stat("/a.txt") } returns ExternalFolderEntry("/a.txt", "a.txt", false, 1, 1, hash, "item")
        }
        val repository = mockk<IWorkspaceRepository> {
            coEvery { getByMaterializedPath("root", "/a.txt") } returns row
            coEvery { permanentDeleteIfHash("root", "item", hash) } returns Unit
        }
        val operations = roomOperations(backend, repository)
        val result = operations.delete(listOf(FileRef("private", "/a.txt")))
        assertTrue(result.failed.isEmpty())
        coVerify(exactly = 1) { repository.permanentDeleteIfHash("root", "item", hash) }
        coVerify(exactly = 0) { repository.permanentDelete(any(), any()) }
    }

    @Test fun `私有文件删除拒绝路径对应身份已变化`() = runBlocking {
        val hash = "a".repeat(64)
        val row = FileEntry(uuid = "replacement", workspaceRootUuid = "root", parentUuid = "root", name = "a.txt",
            hash = hash, physicalRootPath = "/fixture", materializedPath = "/a.txt", createdAt = 1, updatedAt = 1)
        val backend = mockk<ExternalFolderBackend> {
            coEvery { stat("/a.txt") } returns ExternalFolderEntry("/a.txt", "a.txt", false, 1, 1, hash, "item")
        }
        val repository = mockk<IWorkspaceRepository> {
            coEvery { getByMaterializedPath("root", "/a.txt") } returns row
        }
        val result = roomOperations(backend, repository).delete(listOf(FileRef("private", "/a.txt")))
        assertEquals(FileOpCode.CONFLICT, result.failed.single().code)
        coVerify(exactly = 0) { repository.permanentDelete(any(), any()) }
        coVerify(exactly = 0) { repository.permanentDeleteIfHash(any(), any(), any()) }
    }

    @Test fun `非存储空间条目不带图谱与合集数据`() = runBlocking {
        val backend = MemoryFileBackend().apply { addFile("/other.txt", "内容".toByteArray()) }
        val item = operations(mapOf("external:test" to backend)).list("external:test", "/").single()
        assertEquals(null, item.knowledge?.graph)
        assertEquals(null, item.knowledge?.collectionTag)
        assertEquals(null, item.knowledge?.folderCollection)
    }

    @Test fun `存储空间删除成功后回报被删文件的身份`() = runBlocking {
        val hash = "a".repeat(64)
        val row = FileEntry(uuid = "item", workspaceRootUuid = "root", parentUuid = "root", name = "a.md",
            hash = hash, physicalRootPath = "/fixture", materializedPath = "/a.md", createdAt = 1, updatedAt = 1)
        val backend = mockk<ExternalFolderBackend> {
            coEvery { stat("/a.md") } returns ExternalFolderEntry("/a.md", "a.md", false, 1, 1, hash, "item")
        }
        val repository = mockk<IWorkspaceRepository> {
            coEvery { getByMaterializedPath("root", "/a.md") } returns row
            coEvery { permanentDeleteIfHash("root", "item", hash) } returns Unit
        }
        val reported = mutableListOf<List<String>>()
        val result = roomOperations(backend, repository) { reported += it }.delete(listOf(FileRef("private", "/a.md")))
        assertTrue(result.failed.isEmpty())
        assertEquals(listOf(listOf("item")), reported)
    }

    @Test fun `存储空间删除目录时回报其下全部文件`() = runBlocking {
        val directory = FileEntry(uuid = "dir", workspaceRootUuid = "root", parentUuid = "root", name = "dir", hash = "",
            isDirectory = true, physicalRootPath = "/fixture", materializedPath = "/dir", createdAt = 1, updatedAt = 1)
        val nested = FileEntry(uuid = "nested", workspaceRootUuid = "root", parentUuid = "dir", name = "sub", hash = "",
            isDirectory = true, physicalRootPath = "/fixture", materializedPath = "/dir/sub", createdAt = 1, updatedAt = 1)
        val file = FileEntry(uuid = "file", workspaceRootUuid = "root", parentUuid = "nested", name = "a.md", hash = "h",
            physicalRootPath = "/fixture", materializedPath = "/dir/sub/a.md", createdAt = 1, updatedAt = 1)
        val backend = mockk<ExternalFolderBackend> {
            coEvery { stat("/dir") } returns ExternalFolderEntry("/dir", "dir", true, 0, 1, null, "dir")
        }
        val repository = mockk<IWorkspaceRepository> {
            coEvery { getByMaterializedPath("root", "/dir") } returns directory
            coEvery { getSubtree("root", "/dir", false) } returns listOf(directory, nested, file)
            coEvery { permanentDelete("root", "dir") } returns Unit
        }
        val reported = mutableListOf<List<String>>()
        val result = roomOperations(backend, repository) { reported += it }.delete(listOf(FileRef("private", "/dir")))
        assertTrue(result.failed.isEmpty())
        assertEquals(listOf(listOf("file")), reported)
    }

    @Test fun `存储空间删除失败时不回报`() = runBlocking {
        val hash = "a".repeat(64)
        val row = FileEntry(uuid = "item", workspaceRootUuid = "root", parentUuid = "root", name = "a.md",
            hash = hash, physicalRootPath = "/fixture", materializedPath = "/a.md", createdAt = 1, updatedAt = 1)
        val backend = mockk<ExternalFolderBackend> {
            coEvery { stat("/a.md") } returns ExternalFolderEntry("/a.md", "a.md", false, 1, 1, hash, "item")
        }
        val repository = mockk<IWorkspaceRepository> {
            coEvery { getByMaterializedPath("root", "/a.md") } returns row
            coEvery { permanentDeleteIfHash("root", "item", hash) } throws IllegalStateException("注入失败")
        }
        val reported = mutableListOf<List<String>>()
        val result = roomOperations(backend, repository) { reported += it }.delete(listOf(FileRef("private", "/a.md")))
        assertEquals(1, result.failed.size)
        assertTrue(reported.isEmpty())
    }

    private fun roomOperations(
        backend: ExternalFolderBackend,
        repository: IWorkspaceRepository,
        onFilesDeleted: (List<String>) -> Unit = {},
    ) = DefaultFileOperations(
        ApplicationProvider.getApplicationContext<Context>(),
        { FileBackendHandle("private", backend, emptyList(), true, roomRoot = "root") },
        { emptyList() }, repository, mockk<VectorizationTaskDao>(relaxed = true), FileIndexEventSink.None,
        FileMutationGuard(SessionExecutionGate()) { false },
        onFilesDeleted = onFilesDeleted,
    )

    @Test fun `删除目录及子文件且不影响同级文件`() = runBlocking {
        val backend = MemoryFileBackend().apply {
            addDirectory("/folder")
            addFile("/folder/remove.txt", "remove".toByteArray())
            addFile("/keep.txt", "keep".toByteArray())
        }
        val ref = FileRef("external:test", "/folder")
        val result = operations(mapOf("external:test" to backend)).delete(listOf(ref))
        assertEquals(listOf(ref), result.succeeded)
        assertTrue(result.failed.isEmpty())
        assertEquals(null, backend.stat("/folder"))
        assertEquals(null, backend.stat("/folder/remove.txt"))
        assertEquals("keep", backend.bytes("/keep.txt").decodeToString())
    }

    @Test fun `文件管理器预览GBK和UTF16中文`() = runBlocking {
        val chinese = "虚构中文资料"
        val backend = MemoryFileBackend().apply {
            addFile("/gbk.txt", chinese.toByteArray(java.nio.charset.Charset.forName("GBK")))
            addFile("/utf16.txt", byteArrayOf(0xff.toByte(), 0xfe.toByte()) + chinese.toByteArray(Charsets.UTF_16LE))
        }
        val operations = operations(mapOf("external:test" to backend))
        for (name in listOf("gbk.txt", "utf16.txt")) {
            val preview = operations.preview(FileRef("external:test", "/$name"), 100) as FilePreview.Text
            assertEquals(chinese, preview.content)
        }
    }

    @Test fun `搜索限制深度数量与筛选`() = runBlocking {
        val backend = MemoryFileBackend()
        backend.addFile("/Report.TXT", "a".toByteArray(), 200)
        backend.addFile("/report.png", byteArrayOf(1), 300)
        var parent = "/"
        repeat(33) { depth ->
            parent = joinFilePath(parent, "d$depth")
            backend.addDirectory(parent)
        }
        backend.addFile(joinFilePath(parent, "report-hidden.txt"), byteArrayOf(1), 400)
        val operations = operations(mapOf("external:test" to backend))
        val all = operations.search("external:test", FileSearchQuery("report"), 1)
        assertEquals(1, all.size)
        val filtered = operations.search("external:test", FileSearchQuery("REPORT", types = setOf(FileTypeFilter.DOCUMENT), modifiedAfter = 100))
        assertEquals(listOf("Report.TXT"), filtered.map { it.item.name })
        assertTrue(operations.search("external:test", FileSearchQuery("report", withinPath = "/d0", modifiedAfter = 100)).isEmpty())
    }

    @Test fun `移动同名时失败并保留来源和目标`() = runBlocking {
        val source = MemoryFileBackend().apply { addFile("/same.txt", "source".toByteArray()) }
        val target = MemoryFileBackend().apply { addFile("/same.txt", "target".toByteArray()) }
        val operations = operations(mapOf("external:source" to source, "external:target" to target))
        val result = operations.move(listOf(FileRef("external:source", "/same.txt")), FileRef("external:target", "/"))
        assertTrue(result.succeeded.isEmpty())
        assertEquals(FileOpCode.NAME_EXISTS, result.failed.single().code)
        assertEquals("source", source.bytes("/same.txt").decodeToString())
        assertEquals("target", target.bytes("/same.txt").decodeToString())
    }


    @Test fun `复制自动避让同名文件并保留内容`() = runBlocking {
        val source = MemoryFileBackend().apply { addFile("/note.txt", "new".toByteArray()) }
        val target = MemoryFileBackend().apply {
            addFile("/note.txt", "first".toByteArray())
            addFile("/note (2).txt", "second".toByteArray())
        }
        val operations = operations(mapOf("external:source" to source, "external:target" to target))
        val result = operations.copy(listOf(FileRef("external:source", "/note.txt")), FileRef("external:target", "/"))
        assertEquals(listOf(FileRef("external:target", "/note (3).txt")), result.succeeded)
        assertTrue(result.failed.isEmpty())
        assertEquals("new", target.bytes("/note (3).txt").decodeToString())
        assertEquals("first", target.bytes("/note.txt").decodeToString())
    }


    @Test fun `同一底层目录的不同位置别名不能把目录复制到自身`() = runBlocking {
        val backend = MemoryFileBackend().apply {
            addDirectory("/folder")
            addDirectory("/folder/sub")
            addFile("/folder/sub/file.txt", "safe".toByteArray())
        }
        val operations = operations(mapOf("external:first" to backend, "external:second" to backend))
        val result = operations.copy(listOf(FileRef("external:first", "/folder")), FileRef("external:second", "/folder/sub"))
        assertTrue(result.succeeded.isEmpty())
        assertEquals(FileOpCode.CONFLICT, result.failed.single().code)
        assertEquals("safe", backend.bytes("/folder/sub/file.txt").decodeToString())
        assertEquals(null, backend.stat("/folder/sub/folder"))
    }

    @Test fun `Linux 系统目录拒绝新建覆盖和跨位置移动`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val rootfs = java.nio.file.Files.createTempDirectory(context.cacheDir.toPath(), "fixture-rootfs").toFile()
        try {
            val backend = LinuxRootfsExternalFolderBackend(
                rootfs.canonicalFile, fileSystem = com.promenar.infinity.data.storage.JvmBoundRealPathFileSystem(),
            )
            rootfs.resolve("etc").mkdir()
            rootfs.resolve("etc/config").writeText("系统")
            val target = MemoryFileBackend()
            val ops = operations(mapOf("linux:root" to backend, "workspace:demo" to target))
            val ref = FileRef("linux:root", "/etc/config")
            val error = runCatching { ops.createTextFile(FileRef("linux:root", "/etc"), "config", "覆盖") }.exceptionOrNull()
            assertEquals(FileOpCode.READ_ONLY, (error as FileOpException).code)
            assertEquals(FileOpCode.READ_ONLY, ops.move(listOf(ref), FileRef("workspace:demo", "/")).failed.single().code)
            assertEquals(null, target.stat("/config"))
            assertEquals("系统", rootfs.resolve("etc/config").readText())
        } finally {
            rootfs.deleteRecursively()
        }
    }

    @Test fun `会话汇总只列私有根且根目录只读`() = runBlocking {
        val rows = listOf(
            session("one", "相同", "root-one"), session("two", "相同", "root-two"),
            session("empty", "空", null), session("system", "系统", "root-system", "__system__"),
        )
        val operations = operations(emptyMap(), rows)
        val folders = operations.list("sessions", "/")
        assertEquals(setOf("相同", "相同 (2)"), folders.map { it.name }.toSet())
        assertEquals(setOf("session:one", "session:two"), folders.map { it.ref.locationId }.toSet())
        val failed = operations.delete(listOf(FileRef("sessions", "/")))
        assertEquals(FileOpCode.READ_ONLY, failed.failed.single().code)
        assertFalse(folders.any { it.name == "系统" })
    }

    @Test fun `会话汇总包含已绑定且有私有文件的会话`() = runBlocking {
        val rows = listOf(
            session("private", "私有", "root-private"),
            session("project", "项目", "root-project").copy(workspaceId = "workspace-example"),
            session("branch", "分支", "root-branch").copy(worktreeDirectory = "/fixture/branch"),
            session("empty-bound", "空项目", "root-empty").copy(workspaceId = "workspace-example"),
        )

        val folders = operations(emptyMap(), rows, hasPrivateFiles = { it.id in setOf("project", "branch") })
            .list("sessions", "/")

        assertEquals(setOf("session:private", "session:project", "session:branch"), folders.map { it.ref.locationId }.toSet())
    }

    @Test fun `私有会话根校验只排除系统与没有根的会话`() {
        assertTrue(hasPrivateSessionRoot(session("a", "甲", "root-a")))
        assertFalse(hasPrivateSessionRoot(session("b", "乙", null)))
        assertTrue(hasPrivateSessionRoot(session("c", "丙", "root-c").copy(workspaceId = "project")))
        assertTrue(hasPrivateSessionRoot(session("d", "丁", "root-d").copy(worktreeDirectory = "branch")))
        assertFalse(hasPrivateSessionRoot(session("e", "戊", "root-e", agent = "__system__")))
    }

    private fun session(id: String, title: String, root: String?, agent: String = "fictional") = SessionEntity(
        id = id, agentId = agent, title = title, workspaceRootUuid = root, createdAt = 1, updatedAt = 1,
    )

    private fun operations(
        backends: Map<String, ExternalFolderBackend>,
        sessions: List<SessionEntity> = emptyList(),
        hasPrivateFiles: suspend (SessionEntity) -> Boolean = { false },
    ): DefaultFileOperations {
        val context = ApplicationProvider.getApplicationContext<Context>()
        return DefaultFileOperations(context, { id ->
            if (id == "sessions") throw FileOpException(FileOpCode.READ_ONLY)
            val backend = backends[id] ?: throw FileOpException(FileOpCode.NOT_FOUND)
            FileBackendHandle(id, backend, emptyList(), true, requireMutablePath = { path ->
                if (backend is LinuxRootfsExternalFolderBackend) backend.requireMutablePath(path)
            })
        }, { sessions }, mockk<IWorkspaceRepository>(relaxed = true), mockk<VectorizationTaskDao>(relaxed = true),
            FileIndexEventSink.None, FileMutationGuard(SessionExecutionGate()) { false },
            hasPrivateFiles = hasPrivateFiles)
    }
}
