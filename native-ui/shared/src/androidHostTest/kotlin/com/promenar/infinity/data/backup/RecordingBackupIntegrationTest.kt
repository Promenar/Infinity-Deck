package com.promenar.infinity.data.backup

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import com.promenar.infinity.data.local.db.InfinityDatabase
import java.io.ByteArrayOutputStream
import java.nio.file.Files
import java.nio.file.Path
import java.util.UUID
import kotlinx.coroutines.runBlocking
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [33])
class RecordingBackupIntegrationTest {
    @Test
    fun `录音层估算统计已完成文件并排除捕获中的会话`() = withFixture {
        val expected = seedSession()
        seedSession(active = true)

        assertThat(source.estimate()[BackupLayer.RECORDINGS])
            .isEqualTo(BackupLayerStats(expected.size, expected.values.sumOf { it.size.toLong() }))
    }

    @Test
    fun `选中录音层经流式编解码恢复逐字稿整理稿和音频`() = withFixture {
        val expected = seedSession()
        seedSession(active = true)
        val target = root.resolve("restored-recordings")
        val receiver = sourceFor(target)

        export().useDecoded { backup ->
            assertThat(backup.manifest.layers?.get(BackupLayer.RECORDINGS))
                .isEqualTo(BackupLayerStats(expected.size, expected.values.sumOf { it.size.toLong() }))
            assertThat(backup.recordingBlobs().keys).containsExactlyElementsIn(expected.keys)
            receiver.validateStaged(backup)
            receiver.restore(backup)
        }

        assertThat(target.toFile().walkTopDown().filter { it.isFile }
            .map { it.relativeTo(target.toFile()).invariantSeparatorsPath }.toList())
            .containsExactlyElementsIn(expected.keys)
        expected.forEach { (relativePath, bytes) ->
            assertThat(Files.readAllBytes(target.resolve(relativePath))).isEqualTo(bytes)
        }
    }

    @Test
    fun `未选录音层时流式快照与备份清单均不包含录音`() = withFixture {
        seedSession()

        export(setOf(BackupLayer.CORE)).useDecoded { backup ->
            assertThat(backup.manifest.layers).doesNotContainKey(BackupLayer.RECORDINGS)
            assertThat(backup.manifest.entries.any { it.path.startsWith(RecordingBackupFiles.PREFIX) }).isFalse()
            assertThat(backup.recordingBlobs()).isEmpty()
            source.validateStaged(backup)
        }
    }

    @Test
    fun `读取期间消失的录音文件记录为跳过并继续导出其他文件`() = withFixture {
        val expected = seedSession()
        val missing = expected.keys.single { it.endsWith("/transcript.json") }
        val disappearingSource = sourceFor(recordingsRoot) { path ->
            if (path == recordingsRoot.resolve(missing)) Files.delete(path)
        }

        export(dataSource = disappearingSource).useDecoded { backup ->
            assertThat(backup.recordingBlobs().keys).containsExactlyElementsIn(expected.keys - missing)
            assertThat(backup.manifest.skipped).containsExactly(
                BackupSkippedItem(BackupLayer.RECORDINGS, missing, BackupSkippedItem.REASON_FILE_UNAVAILABLE),
            )
            source.validateStaged(backup)
        }
    }

    @Test
    fun `暂存校验和恢复均拒绝非法录音路径错误层归属及清单分区不一致`() = withFixture {
        seedSession()
        val target = root.resolve("restored-recordings")
        val receiver = sourceFor(target)

        export().useDecoded { backup ->
            val entry = backup.manifest.entries.first { it.layer == BackupLayer.RECORDINGS }
            val blob = backup.blobs.getValue(entry.path)
            val invalidPath = entry.path.substringBeforeLast('/') + "/capture.json"
            val otherEntries = backup.manifest.entries - entry
            val otherBlobs = backup.blobs - entry.path
            val mismatches = listOf(
                (otherEntries + entry.copy(path = invalidPath)) to (otherBlobs + (invalidPath to blob)),
                (otherEntries + entry.copy(layer = BackupLayer.CORE)) to backup.blobs,
                (otherEntries + entry.copy(sizeBytes = entry.sizeBytes + 1)) to backup.blobs,
                otherEntries to backup.blobs,
                backup.manifest.entries to otherBlobs,
                (backup.manifest.entries + entry) to backup.blobs,
            )
            mismatches.forEach { (entries, blobs) ->
                ValidatedBackup(backup.manifest.copy(entries = entries), blobs = blobs).use { invalid ->
                    val stagingError = runCatching { receiver.validateStaged(invalid) }.exceptionOrNull()
                    assertThat(stagingError).isInstanceOf(BackupValidationException::class.java)
                    assertThat(stagingError).hasMessageThat().contains("录音")
                    val restoreError = runCatching { receiver.restore(invalid) }.exceptionOrNull()
                    assertThat(restoreError).isInstanceOf(BackupValidationException::class.java)
                    assertThat(restoreError).hasMessageThat().contains("录音")
                    assertThat(Files.exists(target)).isFalse()
                }
            }
        }
    }

    @Test
    fun `有录音条目时未配置恢复根目录明确失败`() = withFixture {
        seedSession()

        export().useDecoded { backup ->
            val error = runCatching { sourceFor(null).restore(backup) }.exceptionOrNull()
            assertThat(error).isInstanceOf(BackupValidationException::class.java)
            assertThat(error).hasMessageThat().isEqualTo("录音恢复根目录未配置")
        }
    }

    private class Fixture(val db: InfinityDatabase, val root: Path) {
        val recordingsRoot = root.resolve("recordings")
        private val codec = DefaultBackupPackageCodec()
        val source = sourceFor(recordingsRoot)

        fun sourceFor(recordingsRoot: Path?, snapshotReadHook: (Path) -> Unit = {}) = RoomBackupDataSource(
            db, FakePreferenceStore(BackupPreferenceSnapshot(emptyList(), emptySet())), FakeSecretStore(),
            setOf(root), root, "test", journalAuthenticator = TestRestoreJournalAuthenticator,
            restoreFileOperations = TestRestoreFileOperations(), snapshotReadHook = snapshotReadHook,
            recordingsRoot = recordingsRoot,
        )

        fun seedSession(active: Boolean = false): Map<String, ByteArray> {
            val id = UUID.randomUUID().toString()
            val directory = Files.createDirectories(recordingsRoot.resolve(id))
            val files = mapOf(
                "transcript.json" to """{"segments":[]}""".encodeToByteArray(),
                "envelope.json" to """{"title":"录音整理稿"}""".encodeToByteArray(),
                "audio.m4a" to byteArrayOf(1, 2, 3, 4),
            )
            files.forEach { (name, bytes) -> Files.write(directory.resolve(name), bytes) }
            if (active) Files.write(directory.resolve("capture.json"), "{}".encodeToByteArray())
            return files.mapKeys { (name, _) -> "$id/$name" }
        }

        suspend fun export(
            layers: Set<BackupLayer> = setOf(BackupLayer.CORE, BackupLayer.RECORDINGS),
            dataSource: RoomBackupDataSource = source,
        ): ByteArray {
            val snapshot = dataSource.snapshotTo(layers, root)
            return try {
                if (BackupLayer.RECORDINGS !in layers) {
                    assertThat(snapshot.streamEntries.any { it.path.startsWith(RecordingBackupFiles.PREFIX) }).isFalse()
                }
                ByteArrayOutputStream().use { output ->
                    codec.encodeTo(snapshot, BackupOptions(emptySet()), output)
                    output.toByteArray()
                }
            } finally { snapshot.wipe() }
        }

        suspend fun ByteArray.useDecoded(block: suspend (ValidatedBackup) -> Unit) {
            codec.decodeFrom(inputStream(), null, root).use { block(it) }
        }
    }

    private fun withFixture(block: suspend Fixture.() -> Unit) = runBlocking {
        val root = Files.createTempDirectory("recording-backup").toRealPath()
        try {
            val db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), InfinityDatabase::class.java)
                .allowMainThreadQueries().build()
            try { Fixture(db, root).block() } finally { db.close() }
        } finally { BackupStreams.deleteTree(root) }
    }
}
