package com.promenar.infinity.share.core

import android.content.ContentResolver
import android.content.Intent
import android.database.MatrixCursor
import android.net.Uri
import android.provider.OpenableColumns
import com.google.common.truth.Truth.assertThat
import com.promenar.infinity.ShareDelivery
import com.promenar.infinity.ShareEnqueueResult
import io.mockk.*
import kotlinx.coroutines.test.runTest
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

@RunWith(RobolectricTestRunner::class)
class DurableShareInboxTest {
    @get:Rule val temporary = TemporaryFolder()

    @Test
    fun `纯文本与主题通过私有暂存并按交付类型去重`() = runTest {
        val root = temporary.newFolder("text")
        val resolver = mockk<ContentResolver>()
        val inbox = DurableShareInbox(root)
        val intent = Intent(Intent.ACTION_SEND).setType("text/plain")
            .putExtra(Intent.EXTRA_TEXT, "第一行\n第二行")
            .putExtra(Intent.EXTRA_SUBJECT, "分享笔记")
        assertThat(inbox.stageFresh(intent, resolver)).isEqualTo(ShareEnqueueResult.Accepted)
        assertThat(inbox.stageFresh(intent, resolver)).isEqualTo(ShareEnqueueResult.Duplicate)
        val restored = DurableShareInbox(root)
        val lease = restored.claimNext()!!
        val uri = lease.request.uris.single()
        val source = restored.contentSource()
        assertThat(source.metadata(uri).displayName).isEqualTo("分享笔记.txt")
        assertThat(source.open(uri).bufferedReader().use { it.readText() }).isEqualTo("第一行\n第二行")
        assertThat(restored.ack(lease.token)).isTrue()
        assertThat(restored.stage(intent, resolver, ShareDelivery.Redelivered)).isEqualTo(ShareEnqueueResult.Duplicate)
        assertThat(restored.stageFresh(intent, resolver)).isEqualTo(ShareEnqueueResult.Accepted)
    }

    @Test
    fun `纯文本ClipData可暂存且空白超限及非法URI均拒绝`() = runTest {
        val inbox = DurableShareInbox(temporary.newFolder("clip-text"), maxItemBytes = 6, maxBatchBytes = 5)
        val resolver = mockk<ContentResolver>()
        fun extra(text: String) = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text)
        assertThat(inbox.stageFresh(extra(" \n"), resolver)).isEqualTo(ShareEnqueueResult.RejectedInvalid)
        assertThat(inbox.stageFresh(extra("中文"), resolver)).isEqualTo(ShareEnqueueResult.RejectedInvalid)
        assertThat(inbox.stageFresh(extra("七个字"), resolver)).isEqualTo(ShareEnqueueResult.RejectedInvalid)
        val unsafe = extra("safe").putExtra(Intent.EXTRA_STREAM, Uri.parse("file:///tmp/unsafe"))
        assertThat(inbox.stageFresh(unsafe, resolver)).isEqualTo(ShareEnqueueResult.RejectedInvalid)
        val clip = Intent(Intent.ACTION_SEND).setType("text/plain").apply {
            clipData = android.content.ClipData.newPlainText("label", "好")
            putExtra(Intent.EXTRA_SUBJECT, "../unsafe")
        }
        assertThat(inbox.stageFresh(clip, resolver)).isEqualTo(ShareEnqueueResult.Accepted)
        val uri = inbox.claimNext()!!.request.uris.single()
        assertThat(inbox.contentSource().metadata(uri).displayName).isEqualTo("shared.txt")
    }

    @Test
    fun `ContentResolver每项只打开一次且进程重建恢复同一lease`() = runTest {
        val uri = Uri.parse("content://fixture/data.json")
        var opens = 0
        val resolver = resolver(
            mapOf(uri to Fixture("data.json", "application/json", "{\"ok\":true}".toByteArray())),
            onOpen = { opens++ },
        )
        val root = temporary.newFolder("no-backup")
        val inbox = DurableShareInbox(root)
        val intent = share(uri, "application/json")

        assertThat(inbox.stageFresh(intent, resolver)).isEqualTo(ShareEnqueueResult.Accepted)
        assertThat(opens).isEqualTo(1)
        val first = inbox.claimNext()!!

        val afterProcessRecreation = DurableShareInbox(root)
        val recovered = afterProcessRecreation.claimNext()!!
        assertThat(recovered.token).isEqualTo(first.token)
        assertThat(recovered.request.uris).hasSize(1)
        assertThat(afterProcessRecreation.contentSource().open(recovered.request.uris.single()).readBytes())
            .isEqualTo("{\"ok\":true}".toByteArray())
        assertThat(afterProcessRecreation.ack(recovered.token)).isTrue()
        assertThat(DurableShareInbox(root).stage(intent, resolver, ShareDelivery.Redelivered))
            .isEqualTo(ShareEnqueueResult.Duplicate)
    }

    @Test
    fun `部分拒绝保留在manifest且已创建项重建后不会重复导入`() = runTest {
        val good = Uri.parse("content://fixture/good.txt")
        val fakePdf = Uri.parse("content://fixture/fake.pdf")
        val root = temporary.newFolder("partial")
        val inbox = DurableShareInbox(root)
        val resolver = resolver(
            mapOf(
                good to Fixture("good.txt", "text/plain", "hello".toByteArray()),
                fakePdf to Fixture("fake.pdf", "application/pdf", "not-pdf".toByteArray()),
            )
        )
        val intent = Intent(Intent.ACTION_SEND_MULTIPLE).apply {
            type = "text/plain"
            putParcelableArrayListExtra(Intent.EXTRA_STREAM, arrayListOf(good, fakePdf))
        }
        assertThat(inbox.stageFresh(intent, resolver)).isEqualTo(ShareEnqueueResult.Accepted)
        val lease = inbox.claimNext()!!
        val source = inbox.contentSource()
        val goodStaged = lease.request.uris.first()
        val rejectedStaged = lease.request.uris.last()
        assertThat(source.preflightReason(rejectedStaged)).isEqualTo(ShareRejectReason.MimeMismatch)

        inbox.recordCreated(
            lease.request.requestId,
            listOf(
                ShareImportItem(
                    uri = goodStaged,
                    displayName = "good.txt",
                    mimeType = "text/plain",
                    sizeBytes = 5,
                    status = ShareImportStatus.Created,
                    indexStatus = ShareIndexStatus.Pending,
                    fileUuid = "11111111-1111-1111-1111-111111111111",
                    indexTaskId = "doc-ref-persisted",
                )
            ),
        )
        inbox.nack(lease.token)

        val restored = DurableShareInbox(root).claimNext()!!
        val restoredCreated = DurableShareInbox(root).contentSource().preflightItem(restored.request.uris.first())
        assertThat(restoredCreated?.status).isEqualTo(ShareImportStatus.Created)
        assertThat(restoredCreated?.fileUuid).isEqualTo("11111111-1111-1111-1111-111111111111")
        assertThat(restoredCreated?.indexTaskId).isEqualTo("doc-ref-persisted")
        assertThat(DurableShareInbox(root).contentSource().preflightReason(restored.request.uris.last()))
            .isEqualTo(ShareRejectReason.MimeMismatch)
    }

    @Test
    fun `超时lease原子恢复且旧token不能ack`() = runTest {
        var clock = 1_000L
        val uri = Uri.parse("content://fixture/a.txt")
        val root = temporary.newFolder("lease")
        val inbox = DurableShareInbox(root, now = { clock })
        assertThat(inbox.stageFresh(share(uri, "text/plain"), resolver(
            mapOf(uri to Fixture("a.txt", "text/plain", "a".toByteArray()))
        ))).isEqualTo(ShareEnqueueResult.Accepted)
        val first = inbox.claimNext()!!
        clock += DurableShareInbox.LEASE_TIMEOUT_MS
        val recovered = inbox.claimNext()!!
        assertThat(recovered.token).isNotEqualTo(first.token)
        assertThat(inbox.ack(first.token)).isFalse()
        assertThat(inbox.ack(recovered.token)).isTrue()
    }

    @Test
    fun `非法JSON以逐项拒绝持久化而非伪装文本`() = runTest {
        val uri = Uri.parse("content://fixture/bad.json")
        val inbox = DurableShareInbox(temporary.newFolder("json"))
        assertThat(inbox.stageFresh(share(uri, "application/json"), resolver(
            mapOf(uri to Fixture("bad.json", "application/json", "{bad".toByteArray()))
        ))).isEqualTo(ShareEnqueueResult.Accepted)
        val lease = inbox.claimNext()!!
        assertThat(inbox.contentSource().preflightReason(lease.request.uris.single()))
            .isEqualTo(ShareRejectReason.MimeMismatch)
    }

    @Test
    fun `HTML分享按UTF8原文件持久化且不执行或加载页面资源`() = runTest {
        val uri = Uri.parse("content://fixture/offline.html")
        val html = """
            <!doctype html><html><body>
            <p>离线正文 &amp; 😀</p>
            <script>fetch('https://example.invalid/remote')</script>
            <iframe src="https://example.invalid/frame">隐藏内容</iframe>
            </body></html>
        """.trimIndent().toByteArray(Charsets.UTF_8)
        val inbox = DurableShareInbox(temporary.newFolder("html"))

        assertThat(inbox.stageFresh(share(uri, "text/html"), resolver(
            mapOf(uri to Fixture("offline.html", "text/html", html)),
        ))).isEqualTo(ShareEnqueueResult.Accepted)

        val lease = inbox.claimNext()!!
        val staged = lease.request.uris.single()
        assertThat(inbox.contentSource().preflightReason(staged)).isNull()
        assertThat(inbox.contentSource().open(staged).readBytes()).isEqualTo(html)
    }

    @Test
    fun `未知长度流超限后不遗留部分staging文件`() = runTest {
        val uri = Uri.parse("content://fixture/large.txt")
        val root = temporary.newFolder("oversize")
        val inbox = DurableShareInbox(root, maxItemBytes = 4, maxBatchBytes = 4)
        assertThat(inbox.stageFresh(share(uri, "text/plain"), resolver(
            mapOf(uri to Fixture("large.txt", "text/plain", "12345".toByteArray(), reportedSize = null))
        ))).isEqualTo(ShareEnqueueResult.Accepted)
        val lease = inbox.claimNext()!!
        assertThat(inbox.contentSource().preflightReason(lease.request.uris.single()))
            .isEqualTo(ShareRejectReason.ItemTooLarge)
        assertThat(root.walkTopDown().any { it.isFile && it.name.startsWith("item-") }).isFalse()
    }

    @Test
    fun `未知长度流仅超过批次阈值时返回批次过大`() = runTest {
        val uri = Uri.parse("content://fixture/batch.txt")
        val inbox = DurableShareInbox(
            temporary.newFolder("batch-limit"),
            maxItemBytes = 10,
            maxBatchBytes = 4,
        )
        assertThat(inbox.stageFresh(share(uri, "text/plain"), resolver(
            mapOf(uri to Fixture("batch.txt", "text/plain", "12345".toByteArray(), reportedSize = null))
        ))).isEqualTo(ShareEnqueueResult.Accepted)

        val lease = inbox.claimNext()!!
        assertThat(inbox.contentSource().preflightReason(lease.request.uris.single()))
            .isEqualTo(ShareRejectReason.BatchTooLarge)
    }

    @Test
    fun `DOCX恰好2048条目仍在安全上限内`() = runTest {
        val uri = Uri.parse("content://fixture/limit.docx")
        val bytes = docxWithEntries(2_048)
        val inbox = DurableShareInbox(temporary.newFolder("docx-limit"))
        assertThat(inbox.stageFresh(share(uri, DOCX_MIME), resolver(
            mapOf(uri to Fixture("limit.docx", DOCX_MIME, bytes))
        ))).isEqualTo(ShareEnqueueResult.Accepted)

        val lease = inbox.claimNext()!!
        assertThat(inbox.contentSource().preflightReason(lease.request.uris.single())).isNull()
    }

    @Test
    fun `request目录rename后index写入前崩溃可由新实例恢复`() = runTest {
        val uri = Uri.parse("content://fixture/crash.txt")
        val root = temporary.newFolder("rename-crash")
        val crashing = DurableShareInbox(
            noBackupFilesDir = root,
            faultInjector = { checkpoint ->
                if (checkpoint == DurableShareCheckpoint.AfterRequestRenameBeforeIndexWrite) {
                    throw SimulatedProcessDeath()
                }
            },
        )

        var crashed = false
        try {
            crashing.stageFresh(share(uri, "text/plain"), resolver(
                mapOf(uri to Fixture("crash.txt", "text/plain", "durable".toByteArray()))
            ))
        } catch (_: SimulatedProcessDeath) {
            crashed = true
        }

        assertThat(crashed).isTrue()
        val restored = DurableShareInbox(root)
        assertThat(restored.pendingCount.value).isEqualTo(1)
        val lease = restored.claimNext()!!
        assertThat(restored.contentSource().open(lease.request.uris.single()).readBytes())
            .isEqualTo("durable".toByteArray())
    }

    @Test
    fun `index引用缺失目录时启动修复移除记录`() = runTest {
        val uri = Uri.parse("content://fixture/missing.txt")
        val root = temporary.newFolder("missing-directory")
        val inbox = DurableShareInbox(root)
        assertThat(inbox.stageFresh(share(uri, "text/plain"), resolver(
            mapOf(uri to Fixture("missing.txt", "text/plain", "data".toByteArray()))
        ))).isEqualTo(ShareEnqueueResult.Accepted)
        root.resolve("share-inbox-v1/requests").listFiles()!!.single { !it.name.startsWith(".stage-") }
            .deleteRecursively()

        assertThat(DurableShareInbox(root).pendingCount.value).isEqualTo(0)
    }

    @Test
    fun `启动扫描发现staged内容SHA不匹配会丢弃损坏请求`() = runTest {
        val uri = Uri.parse("content://fixture/tampered.txt")
        val root = temporary.newFolder("tampered-request")
        val inbox = DurableShareInbox(root)
        assertThat(inbox.stageFresh(share(uri, "text/plain"), resolver(
            mapOf(uri to Fixture("tampered.txt", "text/plain", "original".toByteArray()))
        ))).isEqualTo(ShareEnqueueResult.Accepted)
        root.resolve("share-inbox-v1/requests").walkTopDown().single { it.isFile && it.name == "item-000" }
            .writeText("tampered")

        val restored = DurableShareInbox(root)
        assertThat(restored.pendingCount.value).isEqualTo(0)
        assertThat(root.resolve("share-inbox-v1/requests").listFiles().orEmpty()).isEmpty()
    }

    @Test
    fun `已消费后用户再次分享同一URI会重新入队`() = runTest {
        val uri = Uri.parse("content://media/external/file/42")
        val resolver = resolver(mapOf(uri to Fixture("again.txt", "text/plain", "again".toByteArray())))
        val root = temporary.newFolder("fresh-reshare")
        val intent = share(uri, "text/plain")
        val inbox = DurableShareInbox(root)
        assertThat(inbox.stageFresh(intent, resolver)).isEqualTo(ShareEnqueueResult.Accepted)
        assertThat(inbox.ack(inbox.claimNext()!!.token)).isTrue()

        val daysLater = DurableShareInbox(root)
        assertThat(daysLater.stageFresh(intent, resolver)).isEqualTo(ShareEnqueueResult.Accepted)
        assertThat(daysLater.pendingCount.value).isEqualTo(1)
        val lease = daysLater.claimNext()!!
        assertThat(daysLater.contentSource().open(lease.request.uris.single()).readBytes())
            .isEqualTo("again".toByteArray())
    }

    @Test
    fun `新分享与待处理请求重复时仍返回Duplicate`() = runTest {
        val uri = Uri.parse("content://fixture/pending.txt")
        val resolver = resolver(mapOf(uri to Fixture("pending.txt", "text/plain", "p".toByteArray())))
        val inbox = DurableShareInbox(temporary.newFolder("fresh-pending"))
        val intent = share(uri, "text/plain")

        assertThat(inbox.stageFresh(intent, resolver)).isEqualTo(ShareEnqueueResult.Accepted)
        assertThat(inbox.stageFresh(intent, resolver)).isEqualTo(ShareEnqueueResult.Duplicate)
        assertThat(inbox.stage(intent, resolver, ShareDelivery.Redelivered)).isEqualTo(ShareEnqueueResult.Duplicate)
        assertThat(inbox.pendingCount.value).isEqualTo(1)
    }

    @Test
    fun `已消费指纹的再次分享在index写入前崩溃仍可恢复`() = runTest {
        val uri = Uri.parse("content://fixture/reshare-crash.txt")
        val resolver = resolver(mapOf(uri to Fixture("reshare-crash.txt", "text/plain", "second".toByteArray())))
        val root = temporary.newFolder("reshare-crash")
        val intent = share(uri, "text/plain")
        val first = DurableShareInbox(root)
        assertThat(first.stageFresh(intent, resolver)).isEqualTo(ShareEnqueueResult.Accepted)
        assertThat(first.ack(first.claimNext()!!.token)).isTrue()

        val crashing = DurableShareInbox(
            noBackupFilesDir = root,
            faultInjector = { checkpoint ->
                if (checkpoint == DurableShareCheckpoint.AfterRequestRenameBeforeIndexWrite) {
                    throw SimulatedProcessDeath()
                }
            },
        )
        var crashed = false
        try {
            crashing.stageFresh(intent, resolver)
        } catch (_: SimulatedProcessDeath) {
            crashed = true
        }

        assertThat(crashed).isTrue()
        val restored = DurableShareInbox(root)
        assertThat(restored.pendingCount.value).isEqualTo(1)
        val lease = restored.claimNext()!!
        assertThat(restored.contentSource().open(lease.request.uris.single()).readBytes())
            .isEqualTo("second".toByteArray())
    }

    @Test
    fun `ack写入index后目录删除前崩溃不会复活已消费请求`() = runTest {
        val uri = Uri.parse("content://fixture/acked.txt")
        val root = temporary.newFolder("ack-crash")
        val inbox = DurableShareInbox(root)
        assertThat(inbox.stageFresh(share(uri, "text/plain"), resolver(
            mapOf(uri to Fixture("acked.txt", "text/plain", "done".toByteArray()))
        ))).isEqualTo(ShareEnqueueResult.Accepted)
        val lease = inbox.claimNext()!!
        val requests = root.resolve("share-inbox-v1/requests")
        val directory = requests.resolve(lease.request.requestId)
        val backup = temporary.newFolder("ack-crash-backup").resolve(directory.name)
        directory.copyRecursively(backup)
        assertThat(inbox.ack(lease.token)).isTrue()
        backup.copyRecursively(directory)

        val restored = DurableShareInbox(root)
        assertThat(restored.pendingCount.value).isEqualTo(0)
        assertThat(requests.listFiles().orEmpty()).isEmpty()
    }

    @Test
    fun `旧版index缺少已消费requestId时按指纹过滤残留目录`() = runTest {
        val uri = Uri.parse("content://fixture/legacy.txt")
        val root = temporary.newFolder("legacy-index")
        val inbox = DurableShareInbox(root)
        assertThat(inbox.stageFresh(share(uri, "text/plain"), resolver(
            mapOf(uri to Fixture("legacy.txt", "text/plain", "legacy".toByteArray()))
        ))).isEqualTo(ShareEnqueueResult.Accepted)
        val lease = inbox.claimNext()!!
        val requests = root.resolve("share-inbox-v1/requests")
        val directory = requests.resolve(lease.request.requestId)
        val backup = temporary.newFolder("legacy-backup").resolve(directory.name)
        directory.copyRecursively(backup)
        assertThat(inbox.ack(lease.token)).isTrue()
        backup.copyRecursively(directory)
        val indexFile = root.resolve("share-inbox-v1/index.json")
        val payload = org.json.JSONObject(
            org.json.JSONObject(indexFile.readText()).getString("payload")
        ).apply { remove("consumedRequestIds") }.toString()
        val digest = java.security.MessageDigest.getInstance("SHA-256")
            .digest(payload.toByteArray(Charsets.UTF_8)).joinToString("") { "%02x".format(it) }
        indexFile.writeText(org.json.JSONObject().put("payload", payload).put("sha256", digest).toString())

        assertThat(DurableShareInbox(root).pendingCount.value).isEqualTo(0)
        assertThat(requests.listFiles().orEmpty()).isEmpty()
    }

    @Test
    fun `任意类型持久化四种落点与Linux收据往返且不建索引`() = runTest {
        val uri = Uri.parse("content://fixture/data.sqlite")
        val destinations = listOf(
            ShareImportDestination.SessionFolder("current", "current-root", true),
            ShareImportDestination.SessionFolder("other", "other-root", false),
            ShareImportDestination.KnowledgeFolder("knowledge", "books", "/books"),
            ShareImportDestination.LinuxDirectory("/root"),
        )
        for (destination in destinations) {
            val directory = temporary.newFolder()
            val inbox = DurableShareInbox(directory)
            val resolver = resolver(mapOf(uri to Fixture("data.sqlite", "application/octet-stream", byteArrayOf(0, 1, 2))))
            assertThat(inbox.stageFresh(share(uri, "*/*"), resolver)).isEqualTo(ShareEnqueueResult.Accepted)
            val lease = inbox.claimNext()!!
            inbox.recordTarget(lease.request.requestId, destination)
            val recovered = DurableShareInbox(directory).claimNext()!!
            assertThat(recovered.request.targetDestination).isEqualTo(destination)
            assertThat(inbox.contentSource().preflightReason(lease.request.uris.single())).isNull()
            if (destination is ShareImportDestination.LinuxDirectory) {
                inbox.recordCreated(lease.request.requestId, listOf(ShareImportItem(lease.request.uris.single(), "data.sqlite",
                    "application/octet-stream", 3, ShareImportStatus.Created, parseable = false, linuxPath = "/root/data.sqlite")))
                val item = DurableShareInbox(directory).contentSource().preflightItem(lease.request.uris.single())!!
                assertThat(item.linuxPath).isEqualTo("/root/data.sqlite")
                assertThat(item.parseable).isFalse()
                assertThat(item.indexStatus).isNull()
                assertThat(item.fileUuid).isNull()
            }
        }
    }

    @Test
    fun `异常元数据MIME逐项拒绝且不会破坏批次恢复`() = runTest {
        val bad = Uri.parse("content://fixture/bad.bin")
        val good = Uri.parse("content://fixture/good.sqlite")
        for (mime in listOf("a".repeat(513), "application/x-" + 0.toChar())) {
            val directory = temporary.newFolder()
            val inbox = DurableShareInbox(directory)
            val intent = Intent(Intent.ACTION_SEND_MULTIPLE).apply {
                type = "*/*"; putParcelableArrayListExtra(Intent.EXTRA_STREAM, arrayListOf(bad, good))
            }
            val resolver = resolver(mapOf(bad to Fixture("bad.bin", mime, byteArrayOf(0, 1)),
                good to Fixture("good.sqlite", "application/octet-stream", byteArrayOf(0, 1))))
            assertThat(inbox.stageFresh(intent, resolver)).isEqualTo(ShareEnqueueResult.Accepted)
            val restored = DurableShareInbox(directory)
            val lease = restored.claimNext()!!
            assertThat(restored.contentSource().preflightReason(lease.request.uris.first())).isEqualTo(ShareRejectReason.MimeMismatch)
            assertThat(restored.contentSource().preflightReason(lease.request.uris.last())).isNull()
        }
    }

    @Test
    fun `只有旧工作区字段的记录兼容并保留空落点`() = runTest {
        val uri = Uri.parse("content://fixture/book.epub")
        val directory = temporary.newFolder()
        val inbox = DurableShareInbox(directory)
        inbox.stageFresh(share(uri, "application/epub+zip"), resolver(mapOf(uri to Fixture("book.epub", "application/epub+zip", byteArrayOf(0, 1)))))
        val lease = inbox.claimNext()!!
        inbox.recordTarget(lease.request.requestId, "legacy-root")
        val request = DurableShareInbox(directory).claimNext()!!.request
        assertThat(request.targetWorkspaceRootUuid).isEqualTo("legacy-root")
        assertThat(request.targetDestination).isNull()
    }

    @Test
    fun `通配声明仍校验可解析扩展名与完整文本NUL`() = runTest {
        for ((name, bytes) in listOf("报告.pdf" to "not a pdf".toByteArray(),
            "data.docx" to byteArrayOf(1, 2), "long.txt" to ("a".repeat(9000).toByteArray() + byteArrayOf(0)))) {
            val uri = Uri.parse("content://fixture/$name")
            val inbox = DurableShareInbox(temporary.newFolder())
            inbox.stageFresh(share(uri, "*/*"), resolver(mapOf(uri to Fixture(name, "application/octet-stream", bytes))))
            val lease = inbox.claimNext()!!
            assertThat(inbox.contentSource().preflightReason(lease.request.uris.single())).isEqualTo(ShareRejectReason.MimeMismatch)
        }
    }

    private fun resolver(fixtures: Map<Uri, Fixture>, onOpen: () -> Unit = {}): ContentResolver {
        val resolver = mockk<ContentResolver>()
        every { resolver.getType(any()) } answers { fixtures[firstArg()]?.mime }
        every { resolver.query(any(), any(), null, null, null) } answers {
            val fixture = checkNotNull(fixtures[firstArg()])
            MatrixCursor(arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE)).apply {
                addRow(arrayOf<Any?>(fixture.name, fixture.reportedSize))
            }
        }
        every { resolver.openInputStream(any()) } answers {
            onOpen()
            ByteArrayInputStream(checkNotNull(fixtures[firstArg()]).bytes)
        }
        return resolver
    }

    private suspend fun DurableShareInbox.stageFresh(intent: Intent, resolver: ContentResolver) =
        stage(intent, resolver, ShareDelivery.Fresh)

    private fun share(uri: Uri, mime: String) = Intent(Intent.ACTION_SEND).apply {
        type = mime
        putExtra(Intent.EXTRA_STREAM, uri)
    }

    private fun docxWithEntries(count: Int): ByteArray = ByteArrayOutputStream().use { bytes ->
        ZipOutputStream(bytes).use { zip ->
            zip.putNextEntry(ZipEntry("[Content_Types].xml"))
            zip.write("<Types/>".toByteArray())
            zip.closeEntry()
            zip.putNextEntry(ZipEntry("word/document.xml"))
            zip.write("<document/>".toByteArray())
            zip.closeEntry()
            repeat(count - 2) { index ->
                zip.putNextEntry(ZipEntry("padding/$index"))
                zip.closeEntry()
            }
        }
        bytes.toByteArray()
    }

    private data class Fixture(
        val name: String,
        val mime: String,
        val bytes: ByteArray,
        val reportedSize: Long? = bytes.size.toLong(),
    )

    private companion object {
        const val DOCX_MIME = "application/vnd.openxmlformats-officedocument.wordprocessingml.document"
    }

    private class SimulatedProcessDeath : Error()
}
