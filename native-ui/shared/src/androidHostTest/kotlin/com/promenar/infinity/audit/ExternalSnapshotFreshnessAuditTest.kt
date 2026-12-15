package com.promenar.infinity.audit

import android.content.Context
import com.promenar.infinity.data.local.db.dao.ExternalMountDao
import com.promenar.infinity.data.local.db.entity.ExternalMountEntity
import com.promenar.infinity.data.local.db.entity.ExternalSnapshotEntity
import com.promenar.infinity.data.rag.FileIndexEventSink
import com.promenar.infinity.data.storage.ExternalFolderManager
import com.promenar.infinity.domain.repository.IWorkspaceRepository
import com.promenar.infinity.domain.storage.ExternalFolderBackend
import com.promenar.infinity.domain.storage.ExternalFolderEntry
import com.promenar.infinity.infra.util.Sha256Utils
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class ExternalSnapshotFreshnessAuditTest {
    @get:Rule
    val temporaryFolder = TemporaryFolder()

    @Test
    fun detectsEqualSizeContentChangeWithUnchangedTimestampBeyondEntryHashLimit() = runBlocking {
        val sourcePath = "/note.txt"
        val virtualPath = "/mnt/source$sourcePath"
        val original = ByteArray(1024 * 1024 + 1) { 1 }
        var current = original
        val sourceStat = ExternalFolderEntry(sourcePath, "note.txt", false, original.size.toLong(), 123L)
        val backend = mockk<ExternalFolderBackend> {
            coEvery { stat(sourcePath) } returns sourceStat
            coEvery { read(sourcePath, any()) } coAnswers { current }
        }
        val mount = ExternalMountEntity("mount", "source", "saf_tree", "content://test/tree/root", "session", false, 1)
        val snapshot = ExternalSnapshotEntity("mount", sourcePath, "root", "file", sourceStat.lastModified, Sha256Utils.hash(original), 2)
        val dao = mockk<ExternalMountDao> {
            coEvery { visible("session") } returns listOf(mount)
            coEvery { snapshots(mount.id, sourcePath) } returns listOf(snapshot)
        }
        val context = mockk<Context>()
        every { context.noBackupFilesDir } returns temporaryFolder.root
        val manager = ExternalFolderManager(context, dao, mockk<IWorkspaceRepository>(), FileIndexEventSink.None) { backend }

        assertFalse(manager.snapshotChanged("session", virtualPath))

        current = original.copyOf().apply { this[lastIndex] = 2 }
        assertTrue(manager.snapshotChanged("session", virtualPath))
    }
}
