package com.promenar.infinity.data.backup

import io.mockk.every
import io.mockk.mockk
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test
import java.io.ByteArrayOutputStream
import java.io.OutputStream
import java.io.EOFException
import java.nio.channels.FileChannel
import java.nio.file.Files
import java.nio.file.StandardOpenOption.WRITE
import java.security.MessageDigest
import java.util.HexFormat
import kotlinx.serialization.json.Json
import kotlin.random.Random

class StreamingBackupPackageTest {
    @Test fun `明文与加密编码均批量写入 ZIP 载荷且保留调用方输出流`() {
        val root = Files.createTempDirectory("bulk-backup-test")
        val password = "合成测试备份".toCharArray()
        try {
            val bytes = Random(42).nextBytes(2 * 1024 * 1024)
            val snapshot = BackupSnapshot(
                databaseSchemaVersion = DATABASE_BACKUP_SCHEMA_VERSION, appVersion = "test",
                layers = setOf(BackupLayer.CORE),
                streamEntries = listOf(
                    BackupSourceEntry("preferences.json", BackupLayer.CORE, BackupBlob.Bytes("{}".encodeToByteArray())),
                    BackupSourceEntry("skills/demo/random.bin", BackupLayer.CORE, BackupBlob.Bytes(bytes)),
                ),
                skills = SkillBackupPartition(emptyMap(), SkillBackupMetadata(directories = listOf("demo"))),
            )
            val crypto = BackupCrypto()
            val observedCrypto = mockk<BackupCrypto>()
            var encryptedZip: CountingOutput? = null
            every { observedCrypto.encryptStreamWithTiming(any<OutputStream>(), any<CharArray>(), any()) } answers {
                val writer = thirdArg<(OutputStream, BackupKdfMetadata?) -> Unit>()
                crypto.encryptStreamWithTiming(firstArg(), secondArg<CharArray>()) { target, kdf ->
                    val counted = CountingOutput(target)
                    encryptedZip = counted
                    writer(counted, kdf)
                }
            }
            val codec = StreamingBackupCodec(observedCrypto)
            for (encrypted in listOf(false, true)) {
                val wire = ByteArrayOutputStream()
                val target = CountingOutput(wire)
                val summary = codec.encode(snapshot, BackupOptions(emptySet(), password = password, encryptPackage = encrypted), target)
                val timing = checkNotNull(summary.timing)
                assertEquals(2, timing.entries)
                assertEquals(1, timing.skillEntries)
                assertEquals(bytes.size.toLong() + 2, timing.totalBytes)
                assertTrue(timing.encodeMs >= 0)
                if (encrypted) assertTrue(timing.kdfMs > 0) else assertEquals(0L, timing.kdfMs)
                // ZIP 头字段或加密帧标记可以单写，压缩载荷必须批量写入。
                val zipTarget = if (encrypted) checkNotNull(encryptedZip) else target
                assertTrue(zipTarget.bulkBytes >= bytes.size, "ZIP 批量字节数为 ${zipTarget.bulkBytes}")
                assertTrue(zipTarget.singleWrites < 512, "ZIP 单字节写入次数为 ${zipTarget.singleWrites}")
                assertTrue(target.bulkBytes >= bytes.size)
                assertFalse(target.closed)
                assertFalse(zipTarget.closed)
                DefaultBackupPackageCodec().decodeFrom(wire.toByteArray().inputStream(), password.takeIf { encrypted }, root).use {
                    assertEquals(encrypted, it.manifest.encrypted)
                    assertArrayEquals(bytes, it.blobs.getValue("skills/demo/random.bin").open().use { input -> input.readBytes() })
                }
            }
        } finally {
            password.fill('\u0000')
            BackupStreams.deleteTree(root)
        }
    }

    private class CountingOutput(private val target: OutputStream) : OutputStream() {
        var singleWrites = 0
            private set
        var bulkBytes = 0L
            private set
        var closed = false
            private set

        override fun write(value: Int) {
            singleWrites++
            target.write(value)
        }

        override fun write(bytes: ByteArray, offset: Int, length: Int) {
            bulkBytes += length
            target.write(bytes, offset, length)
        }

        override fun flush() = target.flush()

        override fun close() {
            closed = true
            target.close()
        }
    }

    @Test fun `声纹条目只能经认证的加密备份往返`() {
        val root = Files.createTempDirectory("voiceprint-backup-test")
        try {
            val codec = DefaultBackupPackageCodec()
            val password = "合成测试备份".toCharArray()
            val voice = "[{\"id\":\"fixture\"}]".toByteArray()
            val entries = listOf(
                BackupSourceEntry("preferences.json", BackupLayer.CORE, BackupBlob.Bytes("{}".toByteArray())),
                BackupSourceEntry(BackupPreferencePolicy.VOICE_ENTRY, BackupLayer.CORE, BackupBlob.Bytes(voice)),
            )
            val snapshot = BackupSnapshot(
                databaseSchemaVersion = DATABASE_BACKUP_SCHEMA_VERSION, appVersion = "test",
                layers = setOf(BackupLayer.CORE), streamEntries = entries,
            )
            assertThrows(BackupValidationException::class.java) {
                codec.encodeTo(snapshot, BackupOptions(emptySet()), java.io.ByteArrayOutputStream())
            }
            val target = java.io.ByteArrayOutputStream()
            codec.encodeTo(snapshot, BackupOptions(emptySet(), password = password, encryptPackage = true), target)
            val wire = target.toByteArray()
            assertFalse(wire.toString(Charsets.ISO_8859_1).contains(BackupPreferencePolicy.VOICE_ENTRY))
            assertThrows(BackupValidationException::class.java) { codec.decodeFrom(wire.inputStream(), null, root) }
            codec.decodeFrom(wire.inputStream(), password, root).use { restored ->
                assertTrue(restored.manifest.encrypted)
                assertArrayEquals(voice, restored.blobs.getValue(BackupPreferencePolicy.VOICE_ENTRY).open().use { it.readBytes() })
            }
            val zip = java.io.ByteArrayOutputStream()
            BackupCrypto().decryptStream(wire.inputStream(), zip, password)
            assertThrows(BackupValidationException::class.java) {
                codec.decodeFrom(zip.toByteArray().inputStream(), null, root)
            }
        } finally {
            BackupStreams.deleteTree(root)
        }
    }

    @Test fun `三十MiB技能采用小缓冲打包和磁盘恢复`() {
        val root = Files.createTempDirectory("stream-backup-test")
        try {
            val skill = root.resolve("large.bin")
            Files.newOutputStream(skill).use { out -> repeat(480) { out.write(ByteArray(64 * 1024) { 7 }) } }
            val source = BackupSnapshot(databaseSchemaVersion = DATABASE_BACKUP_SCHEMA_VERSION, appVersion = "test",
                layers = setOf(BackupLayer.CORE),
                streamEntries = listOf(BackupSourceEntry("skills/demo/large.bin", BackupLayer.CORE, BackupBlob.File(skill)),
                    BackupSourceEntry("preferences.json", BackupLayer.CORE, BackupBlob.Bytes("{\"entries\":[],\"providerIds\":[]}".toByteArray()))),
                skills = SkillBackupPartition(emptyMap(), SkillBackupMetadata(directories = listOf("demo"))))
            val codec = DefaultBackupPackageCodec()
            val target = root.resolve("backup.iwb")
            Files.newOutputStream(target).use { codec.encodeTo(source, BackupOptions(emptySet()), it) }
            Files.newInputStream(target).use { input -> codec.decodeFrom(input, null, root).use { restored ->
                val blob = restored.blobs.getValue("skills/demo/large.bin")
                assertEquals(30L * 1024 * 1024, blob.size)
                assertEquals(BackupStreams.digest(BackupBlob.File(skill)), BackupStreams.digest(blob))
                assertTrue(blob is BackupBlob.File)
            } }
        } finally { BackupStreams.deleteTree(root) }
    }
    @Test fun `小文件只分配容量所需的复制缓冲`() {
        val source = object : java.io.ByteArrayInputStream(byteArrayOf(7, 8, 9)) {
            override fun read(bytes: ByteArray, offset: Int, length: Int): Int {
                assertEquals(3, bytes.size)
                return super.read(bytes, offset, length)
            }
        }
        val output = ByteArrayOutputStream()
        assertEquals(3L, BackupStreams.copy(source, output, 3))
        assertArrayEquals(byteArrayOf(7, 8, 9), output.toByteArray())
    }

    @Test fun `复用缓冲保留调用方数据且摘要只包含本次复制的字节`() {
        val payload = byteArrayOf(3, 4, 5)
        val buffer = ByteArray(8) { 77 }
        val digest = MessageDigest.getInstance("SHA-256")
        val output = ByteArrayOutputStream()
        assertEquals(3L, BackupStreams.copy(payload.inputStream(), output, 3, digest, buffer))
        assertArrayEquals(payload, output.toByteArray())
        assertArrayEquals(byteArrayOf(3, 4, 5, 77, 77, 77, 77, 77), buffer)
        assertArrayEquals(MessageDigest.getInstance("SHA-256").digest(payload), digest.digest())
        assertThrows(BackupValidationException::class.java) {
            BackupStreams.copy(byteArrayOf(1, 2).inputStream(), output, 1, buffer = buffer)
        }
        assertArrayEquals(byteArrayOf(1, 2, 5, 77, 77, 77, 77, 77), buffer)
    }

    @Test fun `十六进制对所有字节生成小写且保留前导零`() {
        val bytes = ByteArray(256) { it.toByte() }
        assertEquals(HexFormat.of().formatHex(bytes), BackupStreams.hex(bytes))
        assertEquals("", BackupStreams.hex(ByteArray(0)))
    }

    @Test fun `磁盘切片拒绝越界与链接且打开后截断报错`() {
        val root = Files.createTempDirectory("backup-slice-test")
        try {
            val path = Files.write(root.resolve("pool.bin"), byteArrayOf(1, 2, 3, 4))
            assertThrows(IllegalArgumentException::class.java) { BackupBlob.Slice(path, -1, 1) }
            assertThrows(IllegalArgumentException::class.java) { BackupBlob.Slice(path, 0, -1) }
            listOf(3L to 2L, 5L to 0L, Long.MAX_VALUE to 1L, 1L to Long.MAX_VALUE).forEach { (offset, size) ->
                assertThrows(BackupValidationException::class.java) { BackupBlob.Slice(path, offset, size).open().close() }
            }
            BackupBlob.Slice(path, 4, 0).open().use { assertEquals(-1, it.read()) }
            BackupBlob.Slice(path, 1, 2).open().use {
                assertTrue(it.available() in 0..2)
                assertEquals(1L, it.skip(1))
                assertEquals(3, it.read())
                assertEquals(-1, it.read())
            }
            val symlink = Files.createSymbolicLink(root.resolve("link"), path)
            assertThrows(BackupValidationException::class.java) { BackupBlob.Slice(symlink, 0, 1).open().close() }
            val parentLink = Files.createSymbolicLink(root.resolve("linked-dir"), root)
            assertThrows(BackupValidationException::class.java) { BackupBlob.Slice(parentLink.resolve("pool.bin"), 0, 1).open().close() }
            BackupBlob.Slice(path, 1, 3).open().use { input ->
                assertEquals(2, input.read())
                FileChannel.open(path, WRITE).use { it.truncate(2) }
                assertThrows(EOFException::class.java) { input.read(ByteArray(2)) }
            }
        } finally { BackupStreams.deleteTree(root) }
    }

    @Test fun `同池切片按独立偏移编码并拒绝等长内容篡改`() {
        val root = Files.createTempDirectory("backup-slice-codec")
        try {
            val first = Random(42).nextBytes(BackupStreams.BUFFER_BYTES + 1)
            val second = byteArrayOf(20, 21, 22)
            val path = Files.write(root.resolve("pool.bin"), first + second)
            val contents = listOf("second" to second, "first" to first, "empty" to ByteArray(0))
            val slices = listOf(
                BackupBlob.Slice(path, first.size.toLong(), second.size.toLong()),
                BackupBlob.Slice(path, 0, first.size.toLong()),
                BackupBlob.Slice(path, Files.size(path), 0),
            )
            val entries = listOf(BackupSourceEntry("preferences.json", BackupLayer.CORE, BackupBlob.Bytes("{}".encodeToByteArray()))) +
                contents.zip(slices) { (name, bytes), slice ->
                    val expected = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes))
                    BackupSourceEntry("skills/demo/$name", BackupLayer.CORE, slice, expected)
                }
            val snapshot = BackupSnapshot(
                databaseSchemaVersion = DATABASE_BACKUP_SCHEMA_VERSION, appVersion = "test",
                layers = setOf(BackupLayer.CORE), streamEntries = entries,
                skills = SkillBackupPartition(emptyMap(), SkillBackupMetadata(directories = listOf("demo"))),
            )
            val codec = DefaultBackupPackageCodec()
            val output = ByteArrayOutputStream()
            codec.encodeTo(snapshot, BackupOptions(emptySet()), output)
            codec.decodeFrom(output.toByteArray().inputStream(), null, root).use { decoded ->
                contents.forEach { (name, bytes) ->
                    assertArrayEquals(bytes, decoded.blobs.getValue("skills/demo/$name").open().use { it.readBytes() })
                }
            }
            second[0] = 0
            Files.write(path, first + second)
            val error = assertThrows(BackupValidationException::class.java) {
                codec.encodeTo(snapshot, BackupOptions(emptySet()), ByteArrayOutputStream())
            }
            assertEquals(BackupFailureReason.WORKSPACE_FILE_MISMATCH, error.reason)
        } finally { BackupStreams.deleteTree(root) }
    }

    @Test fun `导出诊断不会序列化到备份摘要`() {
        val summary = BackupResultSummary(manifestDigest = "fixture", timing = BackupExportTiming(totalMs = 123, entries = 4))
        val encoded = Json.encodeToString(BackupResultSummary.serializer(), summary)
        assertFalse("timing" in encoded)
        assertEquals(summary.copy(timing = null), Json.decodeFromString(BackupResultSummary.serializer(), encoded))
    }

    @Test fun `复制三十MiB时每次读取保持固定小缓冲`() {
        var remaining = 30L * 1024 * 1024
        var maximumRead = 0
        val source = object : java.io.InputStream() {
            override fun read(): Int = error("应使用有界批量读取")
            override fun read(bytes: ByteArray, offset: Int, length: Int): Int {
                maximumRead = maxOf(maximumRead, length)
                assertTrue(length <= 64 * 1024)
                if (remaining == 0L) return -1
                val count = minOf(length.toLong(), remaining).toInt()
                bytes.fill(1, offset, offset + count); remaining -= count
                return count
            }
        }
        assertEquals(30L * 1024 * 1024, BackupStreams.copy(source, BackupStreams.DISCARD, BackupPackageLimits.MAX_TOTAL_BYTES))
        assertEquals(64 * 1024, maximumRead)
    }

    @Test fun `稳定复制拒绝内容变化但大小与修改时间相同的源文件并删除副本`() {
        val root = Files.createTempDirectory("stable-copy-test")
        try {
            val source = Files.write(root.resolve("source"), byteArrayOf(1, 2, 3))
            val target = Files.createTempFile(root, "copy-", ".bin")
            val modified = Files.getLastModifiedTime(source)
            val failure = assertThrows(BackupValidationException::class.java) {
                BackupStreams.stableCopy(source, target, 3) {
                    Files.write(it, byteArrayOf(4, 5, 6))
                    Files.setLastModifiedTime(it, modified)
                }
            }
            assertEquals(BackupFailureReason.WORKSPACE_FILE_MISMATCH, failure.reason)
            assertFalse(Files.exists(target))
        } finally {
            BackupStreams.deleteTree(root)
        }
    }

    @Test fun `空间不足和容量上限有明确分类`() {
        val root = Files.createTempDirectory("backup-capacity")
        try {
            val exception = assertThrows(BackupValidationException::class.java) { BackupStreams.requireSpace(root, 10, available = { 9 }) }
            assertEquals(BackupFailureDetail.INSUFFICIENT_STORAGE, exception.detail)
            val overflow = assertThrows(BackupValidationException::class.java) {
                BackupStreams.copy(java.io.ByteArrayInputStream(ByteArray(12)), java.io.ByteArrayOutputStream(), 11)
            }
            assertEquals(BackupFailureReason.CAPACITY_EXCEEDED, overflow.reason)
        } finally { BackupStreams.deleteTree(root) }
    }
}
