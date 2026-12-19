package com.promenar.infinity.data.backup

import java.nio.file.Files
import java.nio.file.Path
import java.util.UUID
import org.junit.jupiter.api.Assertions.assertArrayEquals
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.junit.jupiter.api.io.TempDir

class RecordingBackupFilesTest {
    @TempDir
    lateinit var temporary: Path

    private lateinit var root: Path
    private lateinit var recordings: Path

    @BeforeEach
    fun setUp() {
        root = temporary.toRealPath()
        recordings = root.resolve("recordings")
    }

    private fun session(id: String = UUID.randomUUID().toString()): Path = Files.createDirectories(recordings.resolve(id))

    @Test
    fun `扫描优先导出 M4A 并排除活动录音与非规范目录`() {
        val archived = session()
        Files.write(archived.resolve("transcript.json"), "{}".toByteArray())
        Files.write(archived.resolve("audio.m4a"), "m4a".toByteArray())
        Files.write(archived.resolve("audio.wav"), "stale".toByteArray())
        Files.write(archived.resolve("audio.m4a.part"), "partial".toByteArray())
        val active = session()
        Files.write(active.resolve("transcript.json"), "{}".toByteArray())
        Files.write(active.resolve("capture.json"), "{}".toByteArray())
        Files.write(session("ABCDEFAB-1234-5678-9ABC-DEFABCDEFABC").resolve("transcript.json"), "{}".toByteArray())

        val entries = RecordingBackupFiles.scanForExport(recordings.toFile())
        assertEquals(
            setOf("${archived.fileName}/transcript.json", "${archived.fileName}/audio.m4a"),
            entries.map { it.relativePath }.toSet(),
        )
        assertEquals(BackupLayerStats(2, 5), RecordingBackupFiles.estimate(recordings.toFile()))
    }

    @Test
    fun `恢复原子替换已有文件并拒绝非法相对路径`() {
        val existing = session()
        Files.write(existing.resolve("transcript.json"), "old".toByteArray())
        val fresh = UUID.randomUUID().toString()
        RecordingBackupFiles.restore(recordings.toFile(), mapOf(
            "${existing.fileName}/transcript.json" to BackupBlob.Bytes("{}".toByteArray()),
            "$fresh/audio.wav" to BackupBlob.Bytes(byteArrayOf(1, 2, 3)),
        ))
        assertEquals("{}", String(Files.readAllBytes(existing.resolve("transcript.json"))))
        assertArrayEquals(byteArrayOf(1, 2, 3), Files.readAllBytes(recordings.resolve("$fresh/audio.wav")))
        assertEquals(listOf("transcript.json"), existing.toFile().list().orEmpty().toList())

        val id = UUID.randomUUID().toString()
        for (invalid in listOf("../transcript.json", "$id/../transcript.json", "$id/capture.json", "$id/sub/audio.wav", "/$id/audio.wav")) {
            assertThrows<BackupValidationException>(invalid) {
                RecordingBackupFiles.restore(recordings.toFile(), mapOf(invalid to BackupBlob.Bytes(byteArrayOf(1))))
            }
        }
    }

    @Test
    fun `恢复与路径防线拒绝符号链接`() {
        val outside = Files.createDirectories(root.resolve("outside"))
        val outsideFile = Files.write(outside.resolve("transcript.json"), "outside".toByteArray())
        val linkedId = UUID.randomUUID().toString()
        Files.createDirectories(recordings)
        Files.createSymbolicLink(recordings.resolve(linkedId), outside)
        assertThrows<BackupValidationException> {
            RecordingBackupFiles.restore(recordings.toFile(), mapOf("$linkedId/transcript.json" to BackupBlob.Bytes("x".toByteArray())))
        }
        assertEquals("outside", String(Files.readAllBytes(outsideFile)))

        val linkedRoot = root.resolve("linked-root")
        Files.createSymbolicLink(linkedRoot, recordings)
        assertThrows<BackupValidationException> { BackupPathGuards.rejectSymlinkAncestors(linkedRoot.resolve("a/b")) }
        assertThrows<BackupValidationException> { BackupPathGuards.requireTrustedDirectory(linkedRoot) }
        assertTrue(RecordingBackupFiles.scanForExport(linkedRoot.toFile()).isEmpty())
        assertFalse(Files.exists(outside.resolve("audio.wav")))
    }
}
