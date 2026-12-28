package com.promenar.infinity.data.library

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.google.common.truth.Truth.assertThat
import com.promenar.infinity.data.local.db.InfinityDatabase
import com.promenar.infinity.data.local.db.entity.FileEntry
import com.promenar.infinity.data.local.db.entity.VectorEntity
import com.promenar.infinity.data.rag.VectorizationQueue
import com.promenar.infinity.data.rag.documentVectorMetadata
import com.promenar.infinity.data.session.SessionExecutionGate
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.take
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class LibraryAdditionsTest {
    private lateinit var db: InfinityDatabase
    private lateinit var source: DefaultLibraryKnowledgeSource
    private val today = LocalDate.of(2026, 12, 28)
    private fun start(date: LocalDate) = date.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()

    @Before
    fun prepare() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, InfinityDatabase::class.java).allowMainThreadQueries().build()
        source = DefaultLibraryKnowledgeSource(
            database = db,
            ensureRoot = { file("root").copy(isDirectory = true) },
            queueState = MutableStateFlow(VectorizationQueue.QueueState(emptyList(), null, false)),
            readText = { _, _, _ -> error("速览不能访问原文件") },
            extractDocument = { _, _ -> error("速览不能触发文档解析") },
            retryIndex = { _, _ -> false },
            rebuildIndex = { _, _ -> },
            preferences = context.getSharedPreferences("library-additions", Context.MODE_PRIVATE),
            libraryLabel = { "存储空间" },
            failedReason = { "" },
            actionFailedReason = { "" },
            confirmationReason = { "" },
            memoryBusyReason = { "" },
            sessionGate = SessionExecutionGate(),
            now = { start(today) + 60_000L },
        )
    }

    @After
    fun close() = db.close()

    @Test
    fun `完整七天聚合与时间线按加入时间过滤且不受最近修改和样本上限影响`() = runBlocking {
        val first = today.minusDays(6)
        val files = db.fileEntryDao()
        files.insert(file("outside").copy(createdAt = start(first) - 1L, updatedAt = start(today) + 60_000L))
        files.insert(file("start").copy(createdAt = start(first)))
        files.insert(file("end").copy(createdAt = start(today) - 1L))
        files.insert(file("other").copy(workspaceRootUuid = "other"))
        files.insert(file("directory").copy(isDirectory = true))
        files.insert(file("recycled").copy(inRecycleBin = true))
        files.insertAllAbort((1..120).map { file("doc" + it.toString().padStart(3, '0')) })
        assertThat(source.observeRecent(1).first().single().documentId).isEqualTo("outside")
        val latest = source.observeAdditions(2).first()
        assertThat(latest.map { it.documentId }).containsExactly("doc001", "doc002").inOrder()
        assertThat(latest.first().addedAt).isEqualTo(start(today))
        val week = source.observeWeek().first()
        assertThat(week.map { it.date }).isEqualTo((0..6).map { first.plusDays(it.toLong()) })
        assertThat(week.map { it.count }).isEqualTo(listOf(1, 0, 0, 0, 0, 1, 120))
        assertThat(source.observeAdditions(10, today.minusDays(1)).first().single().documentId).isEqualTo("end")
        assertThat(source.observeAdditions(10, first).first().single().documentId).isEqualTo("start")
        assertThat(source.observeAdditions(-1, today).first()).isEmpty()
    }

    @Test
    fun `速览仅显示当前根下内容匹配的有效索引首段`() = runBlocking {
        val file = file("doc")
        val files = db.fileEntryDao()
        files.insert(file)
        val chunks = db.vectorDao()
        val row = VectorEntity(
            id = "row", docId = file.uuid, fileUuid = file.uuid, embedding = byteArrayOf(),
            content = "  深海\n\n  观测  ", createdAt = start(today),
            metadata = documentVectorMetadata(file.uuid, 0, file.name, file.hash),
        )
        val preview = source.observePreview(file.uuid)
        assertThat(preview.first()).isNull()
        chunks.insert(row)
        assertThat(preview.first()).isEqualTo("深海 观测")
        chunks.insert(row.copy(content = "文".repeat(1000)))
        assertThat(preview.first()!!.length).isAtMost(320)
        chunks.insert(row.copy(stale = true))
        assertThat(preview.first()).isNull()
        chunks.insert(row.copy(metadata = documentVectorMetadata(file.uuid, 1, file.name, file.hash)))
        assertThat(preview.first()).isNull()
        chunks.insert(row)
        for (invalid in listOf(
            file.copy(inRecycleBin = true), file.copy(workspaceRootUuid = "other"),
            file.copy(isDirectory = true), file.copy(updatedAt = start(today) + 1),
            file.copy(hash = "new"), file.copy(vectorizedAt = null),
            file.copy(materializedPath = "/.infinity/hidden.md"), file.copy(materializedPath = "/.env"),
            file.copy(name = "photo.jpg", mimeType = "image/jpeg"),
            file.copy(name = "photo.jpg", mimeType = "text/plain"),
            file.copy(name = "notes.md", mimeType = "image/jpeg"),
        )) {
            files.update(invalid)
            assertThat(preview.first()).isNull()
        }
    }

    @Test
    fun `订阅期间跨午夜更新日期并尊重夏令时`() = runTest {
        val zone = ZoneId.of("America/New_York")
        val date = LocalDate.of(2026, 3, 8)
        val at = date.atStartOfDay(zone).toInstant().toEpochMilli()
        val days = libraryCalendar({ at + testScheduler.currentTime }, { zone }).take(2).toList()
        assertThat(days.map { it.first }).containsExactly(date, date.plusDays(1)).inOrder()
        assertThat(testScheduler.currentTime).isEqualTo(23 * 3_600_000L)
    }

    private fun file(id: String) = FileEntry(
        uuid = id, workspaceRootUuid = "root", parentUuid = "root",
        name = "$id.md", hash = "fixture", mimeType = "text/plain",
        physicalRootPath = "/fixture", materializedPath = "/$id.md",
        createdAt = start(today), updatedAt = start(today), vectorizedAt = start(today),
    )
}
