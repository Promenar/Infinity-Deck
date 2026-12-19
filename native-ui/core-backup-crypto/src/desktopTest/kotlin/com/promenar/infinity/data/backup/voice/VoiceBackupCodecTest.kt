package com.promenar.infinity.data.backup.voice

import com.promenar.infinity.data.backup.BackupBlob
import com.promenar.infinity.data.backup.BackupCrypto
import com.promenar.infinity.data.backup.voice.VoiceBackupFixture.Companion.DEFAULTS
import com.promenar.infinity.data.backup.voice.VoiceBackupFixture.Companion.ENVELOPE
import com.promenar.infinity.data.backup.voice.VoiceBackupFixture.Companion.HOTWORDS
import com.promenar.infinity.data.backup.voice.VoiceBackupFixture.Companion.TRANSCRIPT
import com.promenar.infinity.data.backup.voice.VoiceBackupFixture.Companion.VOICEPRINTS
import com.promenar.infinity.data.backup.voice.VoiceBackupFixture.Companion.VOICE_MARKER
import com.promenar.infinity.data.backup.voice.VoiceBackupFixture.Companion.assertVoiceError
import com.promenar.infinity.data.backup.voice.VoiceBackupFixture.Companion.craftVoiceArchive
import com.promenar.infinity.data.backup.voice.VoiceBackupFixture.Companion.manifestFor
import com.promenar.infinity.data.backup.voice.VoiceBackupFixture.Companion.sha256
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.nio.file.Files
import java.nio.file.Path
import java.util.UUID
import java.util.zip.ZipFile
import org.junit.jupiter.api.Assertions.assertArrayEquals
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir

class VoiceBackupCodecTest {
    @TempDir
    lateinit var temporary: Path

    private lateinit var fixture: VoiceBackupFixture
    private val codec = VoiceBackupCodec(clock = { 1_700_000_000_000L })

    @BeforeEach
    fun setUp() {
        fixture = VoiceBackupFixture(temporary.toRealPath())
    }

    private fun fullSource() = VoiceBackupSource(
        recordingsDir = fixture.recordings.toFile(),
        hotwords = BackupBlob.Bytes(HOTWORDS),
        recordingDefaults = BackupBlob.Bytes(DEFAULTS),
        voiceprints = BackupBlob.Bytes(VOICEPRINTS),
    )

    @Test
    fun `未加密导出与恢复往返且绝不写出声纹`() {
        val m4a = fixture.session(mapOf("transcript.json" to TRANSCRIPT, "envelope.json" to ENVELOPE, "audio.m4a" to byteArrayOf(1, 2, 3, 4)))
        val wav = fixture.session(mapOf("transcript.json" to TRANSCRIPT, "audio.wav" to ByteArray(64) { it.toByte() }))
        fixture.session(mapOf("transcript.json" to TRANSCRIPT, "audio.wav" to byteArrayOf(9)), active = true)
        val archive = fixture.root.resolve("backup.ivb")

        val result = codec.exportToFile(fullSource(), archive, VoiceBackupExportOptions(appVersion = "1.0.0"))
        assertFalse(result.manifest.encrypted)
        assertFalse(result.manifest.containsVoiceprints)
        assertNull(result.manifest.kdf)
        assertTrue(result.voiceprintsOmitted)
        assertEquals(2, result.manifest.recordingCount)
        assertEquals(1_700_000_000_000L, result.manifest.createdAt)

        ZipFile(archive.toFile()).use { zip ->
            val entries = zip.entries().toList()
            assertEquals(
                setOf(
                    VoiceBackupFormat.MANIFEST, VoiceBackupFormat.HOTWORDS, VoiceBackupFormat.RECORDING_DEFAULTS,
                    "recordings/$m4a/transcript.json", "recordings/$m4a/envelope.json", "recordings/$m4a/audio.m4a",
                    "recordings/$wav/transcript.json", "recordings/$wav/audio.wav",
                ),
                entries.map { it.name }.toSet(),
            )
            entries.forEach { entry ->
                val text = zip.getInputStream(entry).use { it.readBytes() }.toString(Charsets.UTF_8)
                assertFalse(text.contains(VOICE_MARKER), entry.name)
            }
        }

        val paths = fixture.target("restored")
        codec.decodeFile(archive, null, fixture.work).use { contents ->
            assertEquals(VoiceBackupOrigin.VOICE_IVB, contents.origin)
            assertFalse(contents.encrypted)
            assertNull(contents.voiceprints)
            assertEquals("1.0.0", contents.appVersion)
            assertEquals(setOf(m4a, wav), contents.recordingSessionIds)
            val restored = codec.restore(contents, paths.toTarget())
            assertEquals(5, restored.recordingFiles)
            assertEquals(2, restored.recordingSessions)
            assertTrue(restored.hotwordsRestored)
            assertTrue(restored.recordingDefaultsRestored)
            assertFalse(restored.voiceprintsRestored)
        }
        assertArrayEquals(byteArrayOf(1, 2, 3, 4), Files.readAllBytes(paths.recordings.resolve("$m4a/audio.m4a")))
        assertArrayEquals(ENVELOPE, Files.readAllBytes(paths.recordings.resolve("$m4a/envelope.json")))
        assertArrayEquals(ByteArray(64) { it.toByte() }, Files.readAllBytes(paths.recordings.resolve("$wav/audio.wav")))
        assertArrayEquals(HOTWORDS, Files.readAllBytes(paths.hotwords))
        assertArrayEquals(DEFAULTS, Files.readAllBytes(paths.defaults))
        assertFalse(Files.exists(paths.voiceprints))
        fixture.assertWorkEmpty()
    }

    @Test
    fun `加密导出包含声纹并可凭正确口令恢复`() {
        val id = fixture.session(mapOf("transcript.json" to TRANSCRIPT, "audio.m4a" to byteArrayOf(5, 6, 7)))
        val archive = fixture.root.resolve("encrypted.ivb")
        val password = "正确的口令".toCharArray()

        val result = codec.exportToFile(fullSource(), archive, VoiceBackupExportOptions(password = password))
        assertEquals("正确的口令", String(password))
        assertTrue(result.manifest.encrypted)
        assertTrue(result.manifest.containsVoiceprints)
        assertNotNull(result.manifest.kdf)
        assertFalse(result.voiceprintsOmitted)

        val wire = Files.readAllBytes(archive)
        assertEquals("NXBS", String(wire.copyOf(4), Charsets.US_ASCII))
        assertFalse(String(wire, Charsets.ISO_8859_1).contains(VOICE_MARKER))
        assertFalse(String(wire, Charsets.ISO_8859_1).contains("recordings/"))

        val paths = fixture.target("restored")
        codec.decodeFile(archive, "正确的口令".toCharArray(), fixture.work).use { contents ->
            assertTrue(contents.encrypted)
            assertNotNull(contents.voiceprints)
            assertEquals(setOf(id), contents.recordingSessionIds)
            val restored = codec.restore(contents, paths.toTarget())
            assertTrue(restored.voiceprintsRestored)
        }
        assertArrayEquals(VOICEPRINTS, Files.readAllBytes(paths.voiceprints))
        assertArrayEquals(byteArrayOf(5, 6, 7), Files.readAllBytes(paths.recordings.resolve("$id/audio.m4a")))
        fixture.assertWorkEmpty()
    }

    @Test
    fun `口令错误 缺失口令 篡改与截断均失败关闭且不留暂存`() {
        fixture.session(mapOf("transcript.json" to TRANSCRIPT, "audio.m4a" to ByteArray(4096) { (it * 7).toByte() }))
        val archive = fixture.root.resolve("locked.ivb")
        codec.exportToFile(fullSource(), archive, VoiceBackupExportOptions(password = "口令甲".toCharArray()))

        assertVoiceError(VoiceBackupError.WRONG_PASSWORD_OR_TAMPERED) { codec.decodeFile(archive, "口令乙".toCharArray(), fixture.work) }
        assertVoiceError(VoiceBackupError.PASSWORD_REQUIRED) { codec.decodeFile(archive, null, fixture.work) }
        assertVoiceError(VoiceBackupError.PASSWORD_REQUIRED) { codec.decodeFile(archive, CharArray(0), fixture.work) }

        val wire = Files.readAllBytes(archive)
        val tampered = fixture.root.resolve("tampered.ivb")
        Files.write(tampered, wire.copyOf().also { it[BackupCrypto.STREAM_HEADER_BYTES + 64] = (it[BackupCrypto.STREAM_HEADER_BYTES + 64].toInt() xor 1).toByte() })
        assertVoiceError(VoiceBackupError.WRONG_PASSWORD_OR_TAMPERED) { codec.decodeFile(tampered, "口令甲".toCharArray(), fixture.work) }

        val truncated = fixture.root.resolve("truncated.ivb")
        Files.write(truncated, wire.copyOf(wire.size - 1))
        assertVoiceError(VoiceBackupError.WRONG_PASSWORD_OR_TAMPERED) { codec.decodeFile(truncated, "口令甲".toCharArray(), fixture.work) }

        assertVoiceError(VoiceBackupError.PASSWORD_REQUIRED) {
            codec.exportTo(fullSource(), ByteArrayOutputStream(), VoiceBackupExportOptions(password = CharArray(0)))
        }
        fixture.assertWorkEmpty()
    }

    @Test
    fun `未加密归档携带声纹时整体拒绝`() {
        val entries = listOf(VoiceBackupFormat.HOTWORDS to HOTWORDS, VoiceBackupFormat.VOICEPRINTS to VOICEPRINTS)
        val honest = fixture.root.resolve("honest.ivb").also { Files.write(it, craftVoiceArchive(entries)) }
        assertVoiceError(VoiceBackupError.UNENCRYPTED_VOICEPRINTS) { codec.decodeFile(honest, null, fixture.work) }

        val hidden = fixture.root.resolve("hidden.ivb").also {
            Files.write(it, craftVoiceArchive(entries, manifestFor(entries, encrypted = false).copy(containsVoiceprints = false)))
        }
        assertVoiceError(VoiceBackupError.UNENCRYPTED_VOICEPRINTS) { codec.decodeFile(hidden, null, fixture.work) }
        fixture.assertWorkEmpty()
    }

    @Test
    fun `路径穿越 非白名单路径与符号链接条目被拒绝`() {
        val id = UUID.randomUUID().toString()
        val unsafePaths = listOf(
            "recordings/../../evil.json",
            "../evil.json",
            "/etc/evil.json",
            "recordings/$id/capture.json",
            "recordings/$id/sub/audio.wav",
            "recordings/${id.uppercase()}/audio.wav",
            "notes/evil.json",
        )
        unsafePaths.forEachIndexed { index, path ->
            val entries = listOf(path to "{}".toByteArray())
            val archive = fixture.root.resolve("unsafe-$index.ivb").also { Files.write(it, craftVoiceArchive(entries)) }
            assertVoiceError(VoiceBackupError.UNSAFE_ENTRY) { codec.decodeFile(archive, null, fixture.work) }
        }
        assertFalse(Files.exists(fixture.root.resolve("evil.json")))
        assertFalse(Files.exists(fixture.root.parent.resolve("evil.json")))

        // ASi Unix 扩展字段声明符号链接类型（0xA1FF）。
        val symlinkExtra = byteArrayOf(0x6e, 0x75, 0x06, 0x00, 0, 0, 0, 0, 0xff.toByte(), 0xa1.toByte())
        val linkPath = "recordings/$id/transcript.json"
        val linked = fixture.root.resolve("symlink.ivb").also {
            Files.write(it, craftVoiceArchive(listOf(linkPath to "/etc/passwd".toByteArray()), extras = mapOf(linkPath to symlinkExtra)))
        }
        assertVoiceError(VoiceBackupError.UNSAFE_ENTRY) { codec.decodeFile(linked, null, fixture.work) }
        fixture.assertWorkEmpty()
    }

    @Test
    fun `清单摘要 未声明条目 录音数与加密标记不一致时拒绝`() {
        val id = UUID.randomUUID().toString()
        val entries = listOf("recordings/$id/transcript.json" to TRANSCRIPT, VoiceBackupFormat.HOTWORDS to HOTWORDS)
        val base = manifestFor(entries, encrypted = false)
        val cases = mapOf(
            "digest" to craftVoiceArchive(entries, base.copy(entries = base.entries.map { it.copy(sha256 = sha256("x".toByteArray())) })),
            "undeclared" to craftVoiceArchive(entries, base.copy(entries = base.entries.take(1))),
            "count" to craftVoiceArchive(entries, base.copy(recordingCount = 2)),
            "encrypted-flag" to craftVoiceArchive(entries, base.copy(encrypted = true)),
            "size" to craftVoiceArchive(entries, base.copy(entries = base.entries.map { it.copy(sizeBytes = it.sizeBytes + 1) })),
        )
        cases.forEach { (name, bytes) ->
            val archive = fixture.root.resolve("$name.ivb").also { Files.write(it, bytes) }
            assertVoiceError(VoiceBackupError.INVALID_ARCHIVE) { codec.decodeFile(archive, null, fixture.work) }
        }
        val future = fixture.root.resolve("future.ivb").also { Files.write(it, craftVoiceArchive(entries, base.copy(formatVersion = 99))) }
        assertVoiceError(VoiceBackupError.UNSUPPORTED_VERSION) { codec.decodeFile(future, null, fixture.work) }
        fixture.assertWorkEmpty()
    }

    @Test
    fun `恢复目标含符号链接时拒绝且不写入任何文件`() {
        val id = fixture.session(mapOf("transcript.json" to TRANSCRIPT, "audio.m4a" to byteArrayOf(1)))
        val archive = fixture.root.resolve("backup.ivb")
        codec.exportToFile(fullSource(), archive)
        val outside = Files.createDirectories(fixture.root.resolve("outside"))

        val linkedSession = fixture.target("linked-session")
        Files.createDirectories(linkedSession.recordings)
        Files.createSymbolicLink(linkedSession.recordings.resolve(id), outside)
        codec.decodeFile(archive, null, fixture.work).use { contents ->
            assertVoiceError(VoiceBackupError.UNSAFE_TARGET) { codec.restore(contents, linkedSession.toTarget()) }
        }
        assertEquals(emptyList<String>(), outside.toFile().list().orEmpty().toList())
        assertFalse(Files.exists(linkedSession.hotwords))

        val linkedHotwords = fixture.target("linked-hotwords")
        val outsideFile = Files.write(outside.resolve("hotwords.json"), "outside".toByteArray())
        Files.createSymbolicLink(linkedHotwords.hotwords, outsideFile)
        codec.decodeFile(archive, null, fixture.work).use { contents ->
            assertVoiceError(VoiceBackupError.UNSAFE_TARGET) { codec.restore(contents, linkedHotwords.toTarget()) }
        }
        assertEquals("outside", String(Files.readAllBytes(outsideFile)))
        assertFalse(Files.exists(linkedHotwords.recordings))
        fixture.assertWorkEmpty()
    }

    @Test
    fun `部件内容无效或宿主校验失败时在写入前中止`() {
        val id = fixture.session(mapOf("transcript.json" to TRANSCRIPT))
        val archive = fixture.root.resolve("invalid-json.ivb")
        codec.exportToFile(
            VoiceBackupSource(fixture.recordings.toFile(), hotwords = BackupBlob.Bytes("不是 JSON".toByteArray())),
            archive,
        )
        val paths = fixture.target("restored")
        codec.decodeFile(archive, null, fixture.work).use { contents ->
            assertVoiceError(VoiceBackupError.INVALID_CONTENT) { codec.restore(contents, paths.toTarget()) }
        }
        assertFalse(Files.exists(paths.recordings.resolve(id)))

        val valid = fixture.root.resolve("valid.ivb")
        codec.exportToFile(fullSource(), valid)
        codec.decodeFile(valid, null, fixture.work).use { contents ->
            val validators = VoiceBackupValidators(hotwords = { require(false) { "热词校验失败" } })
            assertVoiceError(VoiceBackupError.INVALID_CONTENT) { codec.restore(contents, paths.toTarget(), validators) }
            assertFalse(Files.exists(paths.hotwords))

            val partial = codec.restore(contents, VoiceRestoreTarget(recordingsDir = paths.recordings.toFile()))
            assertEquals(1, partial.recordingFiles)
            assertEquals(listOf(VoiceBackupFormat.HOTWORDS, VoiceBackupFormat.RECORDING_DEFAULTS), partial.skippedParts)
        }
        fixture.assertWorkEmpty()
    }

    @Test
    fun `导出失败时保留原有目标文件且不残留临时文件`() {
        val archive = fixture.root.resolve("existing.ivb")
        Files.write(archive, "旧备份".toByteArray())
        val broken = VoiceBackupSource(hotwords = BackupBlob.File(fixture.root.resolve("missing.json")))
        assertThrowsVoice { codec.exportToFile(broken, archive) }
        assertEquals("旧备份", String(Files.readAllBytes(archive)))
        assertEquals(
            emptyList<String>(),
            fixture.root.toFile().list().orEmpty().filter { it.endsWith(".part") },
        )
    }

    @Test
    fun `容量上限在导出前生效`() {
        fixture.session(mapOf("audio.wav" to ByteArray(64)))
        val small = VoiceBackupCodec(VoiceBackupLimits(maxTotalBytes = 16))
        assertVoiceError(VoiceBackupError.LIMIT_EXCEEDED) {
            small.exportTo(VoiceBackupSource(fixture.recordings.toFile()), ByteArrayOutputStream())
        }
        val tinyParts = VoiceBackupCodec(VoiceBackupLimits(maxSmallPartBytes = 4))
        assertVoiceError(VoiceBackupError.LIMIT_EXCEEDED) {
            tinyParts.exportTo(VoiceBackupSource(hotwords = BackupBlob.Bytes(HOTWORDS)), ByteArrayOutputStream())
        }
    }

    @Test
    fun `流式解码 空备份与非备份文件`() {
        val output = ByteArrayOutputStream()
        val result = codec.exportTo(VoiceBackupSource(), output)
        assertEquals(0, result.manifest.recordingCount)
        codec.decodeStream(ByteArrayInputStream(output.toByteArray()), null, fixture.work).use { contents ->
            assertTrue(contents.recordings.isEmpty())
            val restored = codec.restore(contents, fixture.target("empty").toTarget())
            assertEquals(0, restored.recordingFiles)
            assertFalse(restored.hotwordsRestored)
        }

        assertVoiceError(VoiceBackupError.NOT_A_BACKUP) {
            codec.decodeStream(ByteArrayInputStream("plain text file".toByteArray()), null, fixture.work)
        }
        val legacy = BackupCrypto().encrypt(output.toByteArray(), "口令".toCharArray())
        assertVoiceError(VoiceBackupError.NOT_A_BACKUP) { codec.decodeStream(ByteArrayInputStream(legacy), "口令".toCharArray(), fixture.work) }
        val missing = fixture.root.resolve("missing.ivb")
        assertVoiceError(VoiceBackupError.INVALID_ARCHIVE) { codec.decodeFile(missing, null, fixture.work) }
        fixture.assertWorkEmpty()
    }

    @Test
    fun `关闭后的备份内容不能再恢复`() {
        val output = ByteArrayOutputStream()
        codec.exportTo(VoiceBackupSource(hotwords = BackupBlob.Bytes(HOTWORDS)), output)
        val contents = codec.decodeStream(ByteArrayInputStream(output.toByteArray()), null, fixture.work)
        contents.close()
        assertTrue(contents.isClosed)
        assertVoiceError(VoiceBackupError.INVALID_CONTENT) { codec.restore(contents, fixture.target("closed").toTarget()) }
        fixture.assertWorkEmpty()
    }

    private fun assertThrowsVoice(block: () -> Unit) {
        org.junit.jupiter.api.assertThrows<VoiceBackupException> { block() }
    }
}
