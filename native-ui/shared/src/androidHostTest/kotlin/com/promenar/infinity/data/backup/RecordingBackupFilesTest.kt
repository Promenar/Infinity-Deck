package com.promenar.infinity.data.backup

import io.mockk.every
import io.mockk.mockk
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.nio.file.Files
import java.util.UUID
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class RecordingBackupFilesTest {
    @TempDir
    lateinit var temporary: File

    private val root get() = temporary.canonicalFile.resolve("recordings")

    private fun session(id: String = UUID.randomUUID().toString()) =
        root.resolve(id).apply { mkdirs() }

    @Test
    fun `扫描优先导出 M4A 并排除活动录音和临时文件`() {
        val archived = session()
        archived.resolve("transcript.json").writeText("{}")
        archived.resolve("envelope.json").writeText("[]")
        archived.resolve("audio.m4a").writeText("m4a")
        archived.resolve("audio.wav").writeText("stale wav")
        archived.resolve("audio.m4a.part").writeText("partial")
        archived.resolve("archive.json").writeText("journal")

        val unarchived = session()
        unarchived.resolve("transcript.json").writeText("{}")
        unarchived.resolve("audio.wav").writeText("wav")
        unarchived.resolve("audio.m4a.part").writeText("partial")

        val active = session()
        active.resolve("transcript.json").writeText("{}")
        active.resolve("capture.json").writeText("{}")
        active.resolve("audio.wav").writeText("wav")
        session("1-1-1-1-1").resolve("transcript.json").writeText("{}")
        session(".deleted-${UUID.randomUUID()}").resolve("transcript.json").writeText("{}")
        session("ABCDEFAB-1234-5678-9ABC-DEFABCDEFABC").resolve("transcript.json").writeText("{}")
        root.resolve("transcript.json").writeText("{}")

        val entries = RecordingBackupFiles.scanForExport(root)
        assertEquals(
            setOf(
                "${archived.name}/transcript.json",
                "${archived.name}/envelope.json",
                "${archived.name}/audio.m4a",
                "${unarchived.name}/transcript.json",
                "${unarchived.name}/audio.wav",
            ),
            entries.map { it.relativePath }.toSet(),
        )
        assertEquals(5, entries.size)
        entries.forEach {
            assertEquals(root.resolve(it.relativePath), it.file)
            assertEquals(it.file.length(), it.sizeBytes)
        }
    }

    @Test
    fun `M4A 已存在但为空或不是普通文件时不回退到 WAV`() {
        val emptyArchive = session()
        emptyArchive.resolve("transcript.json").writeText("{}")
        emptyArchive.resolve("audio.m4a").createNewFile()
        emptyArchive.resolve("audio.wav").writeText("wav")

        val directoryArchive = session()
        directoryArchive.resolve("transcript.json").writeText("{}")
        directoryArchive.resolve("audio.m4a").mkdir()
        directoryArchive.resolve("audio.wav").writeText("wav")

        assertEquals(
            setOf("${emptyArchive.name}/transcript.json", "${directoryArchive.name}/transcript.json"),
            RecordingBackupFiles.scanForExport(root).map { it.relativePath }.toSet(),
        )
    }

    @Test
    fun `扫描不跟随录音目录或文件的符号链接`() {
        val outside = temporary.canonicalFile.resolve("outside").apply { mkdir() }
        val transcript = outside.resolve("transcript.json").apply { writeText("{}") }
        val recording = session()
        Files.createSymbolicLink(recording.resolve("transcript.json").toPath(), transcript.toPath())
        Files.createSymbolicLink(recording.resolve("audio.m4a").toPath(), outside.resolve("missing").toPath())
        recording.resolve("audio.wav").writeText("wav")
        Files.createSymbolicLink(root.resolve(UUID.randomUUID().toString()).toPath(), outside.toPath())
        val linkedRoot = temporary.canonicalFile.resolve("linked")
        Files.createSymbolicLink(linkedRoot.toPath(), root.toPath())

        assertTrue(RecordingBackupFiles.scanForExport(root).isEmpty())
        assertTrue(RecordingBackupFiles.scanForExport(linkedRoot).isEmpty())
    }

    @Test
    fun `估算只统计扫描导出的实际条目和字节`() {
        assertEquals(BackupLayerStats(), RecordingBackupFiles.estimate(null))
        assertEquals(BackupLayerStats(), RecordingBackupFiles.estimate(root))
        val recording = session()
        recording.resolve("transcript.json").writeBytes(byteArrayOf(1, 2))
        recording.resolve("envelope.json").writeBytes(byteArrayOf(3))
        recording.resolve("audio.m4a").writeBytes(byteArrayOf(4, 5, 6))
        recording.resolve("audio.wav").writeBytes(ByteArray(50))
        recording.resolve("audio.wav.part").writeBytes(ByteArray(100))

        assertEquals(BackupLayerStats(entryCount = 3, sizeBytes = 6), RecordingBackupFiles.estimate(root))
    }

    @Test
    fun `恢复创建会话目录并完整替换已有文件`() {
        val recording = session()
        val target = recording.resolve("transcript.json").apply { writeText("old content") }
        val newId = UUID.randomUUID().toString()
        val audio = byteArrayOf(1, 2, 3)

        RecordingBackupFiles.restore(root, mapOf(
            "${recording.name}/transcript.json" to BackupBlob.Bytes("{}".toByteArray()),
            "$newId/audio.m4a" to BackupBlob.Bytes(audio),
        ))

        assertEquals("{}", target.readText())
        assertArrayEquals(audio, root.resolve("$newId/audio.m4a").readBytes())
        assertEquals(setOf("transcript.json"), recording.list().orEmpty().toSet())
        assertEquals(setOf("audio.m4a"), root.resolve(newId).list().orEmpty().toSet())
    }

    @Test
    fun `恢复读取中断时保留原文件并清理暂存文件`() {
        val recording = session()
        val target = recording.resolve("audio.m4a").apply { writeText("original") }
        val blob = mockk<BackupBlob.File>()
        every { blob.size } returns 4L
        every { blob.open() } returns object : InputStream() {
            private var firstRead = true
            override fun read(): Int = if (firstRead) {
                firstRead = false
                1
            } else {
                throw IOException("模拟读取中断")
            }
        }
        assertThrows(IOException::class.java) {
            RecordingBackupFiles.restore(root, mapOf("${recording.name}/audio.m4a" to blob))
        }
        assertEquals("original", target.readText())
        assertEquals(setOf("audio.m4a"), recording.list().orEmpty().toSet())
    }

    @Test
    fun `恢复先验证全部相对路径并拒绝非法 UUID 和文件名`() {
        val id = UUID.randomUUID().toString()
        val blob = BackupBlob.Bytes(byteArrayOf(1))
        val invalidPaths = listOf(
            "../transcript.json", "/$id/transcript.json", "$id/../transcript.json",
            "$id//audio.wav", "$id\\audio.wav", "$id/audio.m4a.part", "$id/capture.json",
            "$id/unknown.json", "$id/sub/audio.wav", "1-1-1-1-1/audio.wav",
            "ABCDEFAB-1234-5678-9ABC-DEFABCDEFABC/audio.wav",
        )
        invalidPaths.forEach { invalid ->
            assertThrows(BackupValidationException::class.java, {
                RecordingBackupFiles.restore(root, linkedMapOf("$id/transcript.json" to blob, invalid to blob))
            }, invalid)
            assertFalse(root.exists())
        }
    }

    @Test
    fun `恢复拒绝符号链接目录和目标文件`() {
        val outside = temporary.canonicalFile.resolve("outside").apply { mkdir() }
        val outsideFile = outside.resolve("transcript.json").apply { writeText("outside") }
        val recording = session()
        val linked = root.resolve(UUID.randomUUID().toString())
        Files.createSymbolicLink(linked.toPath(), outside.toPath())
        Files.createSymbolicLink(recording.resolve("transcript.json").toPath(), outsideFile.toPath())
        val linkedRoot = temporary.canonicalFile.resolve("linked-root")
        Files.createSymbolicLink(linkedRoot.toPath(), root.toPath())
        val blob = BackupBlob.Bytes("replace".toByteArray())

        assertThrows(BackupValidationException::class.java) {
            RecordingBackupFiles.restore(root, mapOf("${linked.name}/transcript.json" to blob))
        }
        assertThrows(BackupValidationException::class.java) {
            RecordingBackupFiles.restore(root, mapOf("${recording.name}/transcript.json" to blob))
        }
        assertThrows(BackupValidationException::class.java) {
            RecordingBackupFiles.restore(linkedRoot, mapOf("${recording.name}/audio.wav" to blob))
        }
        assertEquals("outside", outsideFile.readText())
    }

    @Test
    fun `流式备份录音层往返并兼容无录音层的旧包`() {
        val id = UUID.randomUUID().toString()
        val relativePath = "$id/audio.m4a"
        val bytes = byteArrayOf(1, 2, 3)
        val preferences = BackupSourceEntry("preferences.json", BackupLayer.CORE, BackupBlob.Bytes("{}".toByteArray()))
        val recording = BackupSourceEntry(RecordingBackupFiles.PREFIX + relativePath, BackupLayer.RECORDINGS, BackupBlob.Bytes(bytes))
        val codec = DefaultBackupPackageCodec()

        assertTrue(BackupLayer.RECORDINGS in BackupLayer.DEFAULT)
        assertTrue(BackupLayer.RECORDINGS in BackupLayer.OPTIONAL)
        for (includeRecording in listOf(false, true)) {
            val snapshot = BackupSnapshot(
                databaseSchemaVersion = DATABASE_BACKUP_SCHEMA_VERSION,
                appVersion = "test",
                layers = if (includeRecording) setOf(BackupLayer.CORE, BackupLayer.RECORDINGS) else setOf(BackupLayer.CORE),
                streamEntries = if (includeRecording) listOf(preferences, recording) else listOf(preferences),
            )
            val output = ByteArrayOutputStream()
            val summary = codec.encodeTo(snapshot, BackupOptions(emptySet()), output)
            codec.decodeFrom(output.toByteArray().inputStream(), null, temporary.canonicalFile.toPath()).use { restored ->
                assertEquals(summary.layers, restored.manifest.layers)
                if (includeRecording) {
                    assertEquals(BackupLayerStats(1, 3), summary.layers[BackupLayer.RECORDINGS])
                    assertEquals(setOf(relativePath), restored.recordingBlobs().keys)
                    assertArrayEquals(bytes, restored.recordingBlobs().getValue(relativePath).open().use { it.readBytes() })
                    RecordingBackupFiles.restore(root, restored.recordingBlobs())
                    assertArrayEquals(bytes, root.resolve(relativePath).readBytes())
                } else {
                    assertTrue(restored.recordingBlobs().isEmpty())
                    assertFalse(BackupLayer.RECORDINGS in restored.manifest.layers.orEmpty())
                }
            }
        }
    }

    @Test
    fun `流式编码拒绝录音条目错误层归属和非法文件名`() {
        val id = UUID.randomUUID().toString()
        val blob = BackupBlob.Bytes(byteArrayOf(1))
        val invalidEntries = listOf(
            BackupSourceEntry("recordings/$id/audio.m4a", BackupLayer.CORE, blob),
            BackupSourceEntry("recordings/$id/audio.m4a.part", BackupLayer.RECORDINGS, blob),
            BackupSourceEntry("preferences.json", BackupLayer.RECORDINGS, blob),
        )
        invalidEntries.forEach { entry ->
            val snapshot = BackupSnapshot(
                databaseSchemaVersion = DATABASE_BACKUP_SCHEMA_VERSION,
                appVersion = "test",
                layers = setOf(BackupLayer.CORE, BackupLayer.RECORDINGS),
                streamEntries = listOf(entry),
            )
            assertThrows(BackupValidationException::class.java) {
                DefaultBackupPackageCodec().encodeTo(snapshot, BackupOptions(emptySet()), ByteArrayOutputStream())
            }
        }
    }

    @Test
    fun `解包拒绝录音条目错误层归属和非法相对路径`() {
        val id = UUID.randomUUID().toString()
        val preferences = "{}".toByteArray()
        val audio = byteArrayOf(1, 2, 3)
        for ((path, layer) in listOf(
            "recordings/$id/audio.m4a" to BackupLayer.CORE,
            "recordings/$id/capture.json" to BackupLayer.RECORDINGS,
        )) {
            val entries = listOf(
                BackupManifestEntry("preferences.json", preferences.size.toLong(), BackupStreams.digest(BackupBlob.Bytes(preferences)), BackupLayer.CORE),
                BackupManifestEntry(path, audio.size.toLong(), BackupStreams.digest(BackupBlob.Bytes(audio)), layer),
            )
            val manifest = BackupManifest(
                formatVersion = 3,
                databaseSchemaVersion = DATABASE_BACKUP_SCHEMA_VERSION,
                appVersion = "test",
                createdAt = 0,
                entries = entries,
                encrypted = false,
                containsSecrets = false,
                layers = setOf(BackupLayer.CORE, BackupLayer.RECORDINGS).associateWith { current ->
                    val subset = entries.filter { it.layer == current }
                    BackupLayerStats(subset.size, subset.sumOf { it.sizeBytes })
                },
            )
            val output = ByteArrayOutputStream()
            ZipOutputStream(output).use { zip ->
                mapOf(
                    "preferences.json" to preferences,
                    path to audio,
                    "manifest.json" to Json.encodeToString(manifest).toByteArray(),
                ).forEach { (name, bytes) ->
                    zip.putNextEntry(ZipEntry(name))
                    zip.write(bytes)
                    zip.closeEntry()
                }
            }
            val wire = output.toByteArray()
            if (layer == BackupLayer.RECORDINGS) {
                assertThrows(BackupValidationException::class.java) {
                    BackupZipEntryTypes.rejectLinks(wire)
                }
            }
            assertThrows(BackupValidationException::class.java) {
                DefaultBackupPackageCodec().decodeFrom(wire.inputStream(), null, temporary.canonicalFile.toPath())
            }
        }
    }
}
