package com.promenar.infinity.data.files

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.promenar.infinity.data.rag.FileIndexEventSink
import com.promenar.infinity.data.session.SessionExecutionGate
import com.promenar.infinity.data.storage.MemoryMountTransport
import com.promenar.infinity.data.storage.RemoteTransferEndpoint
import com.promenar.infinity.data.storage.RemoteTransferJournal
import com.promenar.infinity.data.storage.RemoteTransferManager
import com.promenar.infinity.data.storage.externalSha256
import com.promenar.infinity.domain.files.FileOpCode
import com.promenar.infinity.domain.files.FileOpException
import com.promenar.infinity.domain.files.FilePreview
import com.promenar.infinity.domain.files.FileRef
import com.promenar.infinity.domain.storage.RemoteTransferRequest
import com.promenar.infinity.domain.storage.RemoteTransferState
import io.mockk.mockk
import java.nio.file.Files
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class ResourceWriteOperationsTest {
    @get:Rule val files = TemporaryFolder()
    private val guard = FileMutationGuard(SessionExecutionGate()) { false }
    private fun operations(vararg handles: FileBackendHandle) = DefaultFileOperations(
        ApplicationProvider.getApplicationContext<Context>(),
        { id -> handles.single { it.locationId == id } }, { emptyList() }, mockk(relaxed = true),
        mockk(relaxed = true), FileIndexEventSink.None, guard,
    )

    @Test
    fun `文本预览给出版本 保存冲突保留并发写入`() = runBlocking {
        val memory = MemoryFileBackend().apply { addFile("/a.txt", "旧文件".encodeToByteArray()) }
        val ops = operations(FileBackendHandle("workspace:project", memory, emptyList(), true))
        val ref = FileRef("workspace:project", "/a.txt")
        val preview = ops.preview(ref) as FilePreview.Text
        val previous = checkNotNull(preview.sha256)
        assertEquals(externalSha256("旧文件".encodeToByteArray()), previous)
        memory.addFile("/a.txt", "外部更新".encodeToByteArray())
        val error = runCatching { ops.saveTextFile(ref, "保存内容", previous) }.exceptionOrNull() as FileOpException
        assertEquals(FileOpCode.CONFLICT, error.code)
        assertEquals("外部更新", memory.bytes("/a.txt").decodeToString())
        ops.writeText(ref, "保存内容", externalSha256(memory.bytes("/a.txt")))
        assertEquals("保存内容", memory.bytes("/a.txt").decodeToString())
    }

    @Test
    fun `从另一个登记复制到同一物理根的子目录或包含链接环时提前拒绝`() = runBlocking {
        val source = files.newFolder("source")
        val child = source.resolve("child").apply { mkdir() }
        val unrelated = files.newFolder("unrelated")
        val memory = MemoryFileBackend().apply { addDirectory("/child"); addFile("/readme.txt", byteArrayOf(7)) }
        val target = MemoryFileBackend()
        val from = FileBackendHandle("workspace:project", memory, emptyList(), true, physicalRoot = source, rootName = "source")
        val to = FileBackendHandle("external:alias", target, emptyList(), true, physicalRoot = child)
        val ref = FileRef(from.locationId, "/")
        val result = operations(from, to).copy(listOf(ref), FileRef(to.locationId, "/"))
        assertEquals(FileOpCode.CONFLICT, result.failed.single().code)
        assertTrue(target.list("/").isEmpty())
        Files.createSymbolicLink(child.toPath().resolve("loop"), source.toPath())
        val loop = operations(from, to.copy(physicalRoot = unrelated)).copy(listOf(ref), FileRef(to.locationId, "/"))
        assertEquals(FileOpCode.CONFLICT, loop.failed.single().code)
        assertTrue(target.list("/").isEmpty())
    }

    @Test
    fun `知识库显式归档整根保留原路径和目标子目录层级`() = runBlocking {
        val source = MemoryFileBackend().apply { addDirectory("/nested"); addFile("/nested/note.txt", byteArrayOf(7)) }
        val target = MemoryFileBackend().apply { addDirectory("/归档") }
        val ops = operations(FileBackendHandle("session:source", source, emptyList(), true, rootName = "会话文件"),
            FileBackendHandle("kb", target, emptyList(), true))
        val outcome = ops.archiveToKnowledge(listOf(FileRef("session:source", "/")), "/归档")
        assertEquals(listOf(FileRef("kb", "/归档/会话文件")), outcome.succeeded)
        assertTrue(outcome.failed.isEmpty())
        assertEquals(7, target.bytes("/归档/会话文件/nested/note.txt").single().toInt())
        assertEquals(7, source.bytes("/nested/note.txt").single().toInt())
    }

    @Test
    fun `共享 SFTP 队列经已绑定的知识库端口发布并对账同内容重试`() = runBlocking {
        val source = "远端资料".encodeToByteArray()
        val transport = MemoryMountTransport().apply { put("/mount/文档.txt", source) }
        val target = MemoryFileBackend()
        var queuedIndex = false
        val writer = ResourceDownloadWriter({ id -> FileBackendHandle(id, target, emptyList(), true) }, guard) { _, _ ->
            queuedIndex = true
        }
        val binding = writer.target(FileRef("kb", "/"), "文档.txt")
        RemoteTransferManager(RemoteTransferJournal(files.root),
            { RemoteTransferEndpoint(transport, "host", "/mount", true) },
            publishResource = writer::publish).use { manager ->
            val request = RemoteTransferRequest("mount-id", "nas", "/mnt/archive/文档.txt", "/mount/文档.txt", resourceTarget = binding)
            val task = manager.enqueueDownload(request)
            val done = checkNotNull(manager.awaitTask(task.id, 5_000))
            assertEquals(done.errorCode, RemoteTransferState.SUCCEEDED, done.state)
            assertEquals("远端资料", target.bytes("/文档.txt").decodeToString())
            assertFalse(checkNotNull(done.receipt).deduplicated)
            val duplicate = manager.enqueueDownload(request)
            assertTrue(checkNotNull(manager.awaitTask(duplicate.id, 5_000)?.receipt).deduplicated)
            assertTrue(queuedIndex)
        }
    }
}
