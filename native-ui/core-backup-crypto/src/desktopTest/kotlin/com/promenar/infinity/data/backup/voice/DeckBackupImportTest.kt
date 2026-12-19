package com.promenar.infinity.data.backup.voice

import com.promenar.infinity.data.backup.BackupCrypto
import com.promenar.infinity.data.backup.BackupKdfMetadata
import com.promenar.infinity.data.backup.voice.VoiceBackupFixture.Companion.TRANSCRIPT
import com.promenar.infinity.data.backup.voice.VoiceBackupFixture.Companion.VOICEPRINTS
import com.promenar.infinity.data.backup.voice.VoiceBackupFixture.Companion.assertVoiceError
import com.promenar.infinity.data.backup.voice.VoiceBackupFixture.Companion.sha256
import com.promenar.infinity.data.backup.voice.VoiceBackupFixture.Companion.writeZip
import java.io.ByteArrayOutputStream
import java.io.OutputStream
import java.nio.file.Files
import java.nio.file.Path
import java.util.UUID
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.addJsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject
import org.junit.jupiter.api.Assertions.assertArrayEquals
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir

/** 按 Infinity Deck v3 分层清单格式手工构造 `.iwb`，验证单向导入只取录音与加密声纹。 */
class DeckBackupImportTest {
    @TempDir
    lateinit var temporary: Path

    private lateinit var fixture: VoiceBackupFixture
    private val codec = VoiceBackupCodec()
    private val sessionId = UUID.randomUUID().toString()
    private val audio = ByteArray(2048) { (it * 13).toByte() }

    @BeforeEach
    fun setUp() {
        fixture = VoiceBackupFixture(temporary.toRealPath())
    }

    private fun baseEntries() = listOf(
        DeckEntry("preferences.json", "CORE", """{"entries":[],"providerIds":[]}""".toByteArray()),
        DeckEntry("files/doc-1", "KNOWLEDGE", "资料正文".toByteArray()),
        DeckEntry("recordings/$sessionId/transcript.json", "RECORDINGS", TRANSCRIPT),
        DeckEntry("recordings/$sessionId/audio.m4a", "RECORDINGS", audio),
    )

    @Test
    fun `未加密分层备份只导入录音并可恢复`() {
        val archive = write("plain.iwb") { deckZip(it, baseEntries(), kdf = null) }
        val paths = fixture.target("restored")
        codec.importDeckBackupFile(archive, null, fixture.work).use { contents ->
            assertEquals(VoiceBackupOrigin.DECK_IWB, contents.origin)
            assertEquals(setOf("$sessionId/transcript.json", "$sessionId/audio.m4a"), contents.recordings.keys)
            assertNull(contents.hotwords)
            assertNull(contents.recordingDefaults)
            assertNull(contents.voiceprints)
            val restored = codec.restore(contents, paths.toTarget())
            assertEquals(2, restored.recordingFiles)
            assertEquals(1, restored.recordingSessions)
        }
        assertArrayEquals(audio, Files.readAllBytes(paths.recordings.resolve("$sessionId/audio.m4a")))
        assertArrayEquals(TRANSCRIPT, Files.readAllBytes(paths.recordings.resolve("$sessionId/transcript.json")))
        assertTrue(fixture.work.toFile().list().orEmpty().isEmpty())
    }

    @Test
    fun `加密分层备份导入声纹且口令错误失败关闭`() {
        val password = "迁移口令".toCharArray()
        val entries = baseEntries() + DeckEntry(VoiceBackupFormat.VOICEPRINTS, "CORE", VOICEPRINTS)
        val archive = write("encrypted.iwb") { output ->
            BackupCrypto().encryptStream(output, password) { sink, kdf -> deckZip(sink, entries, kdf) }
        }
        val paths = fixture.target("restored")
        codec.importDeckBackupFile(archive, password, fixture.work).use { contents ->
            assertTrue(contents.encrypted)
            assertEquals(2, contents.recordings.size)
            val restored = codec.restore(contents, paths.toTarget())
            assertTrue(restored.voiceprintsRestored)
        }
        assertArrayEquals(VOICEPRINTS, Files.readAllBytes(paths.voiceprints))
        assertVoiceError(VoiceBackupError.WRONG_PASSWORD_OR_TAMPERED) {
            codec.importDeckBackupFile(archive, "错误口令".toCharArray(), fixture.work)
        }
        assertVoiceError(VoiceBackupError.PASSWORD_REQUIRED) { codec.importDeckBackupFile(archive, null, fixture.work) }
        assertTrue(fixture.work.toFile().list().orEmpty().isEmpty())
    }

    @Test
    fun `未加密备份携带声纹时拒绝导入`() {
        val entries = baseEntries() + DeckEntry(VoiceBackupFormat.VOICEPRINTS, "CORE", VOICEPRINTS)
        val archive = write("plain-voice.iwb") { deckZip(it, entries, kdf = null) }
        assertVoiceError(VoiceBackupError.UNENCRYPTED_VOICEPRINTS) { codec.importDeckBackupFile(archive, null, fixture.work) }
    }

    @Test
    fun `旧版整包信封与无分层清单的备份明确提示不含录音`() {
        val plain = ByteArrayOutputStream().also { deckZip(it, baseEntries(), kdf = null) }.toByteArray()
        val legacy = fixture.root.resolve("legacy.iwb").also { Files.write(it, BackupCrypto().encrypt(plain, "口令".toCharArray())) }
        assertVoiceError(VoiceBackupError.LEGACY_PACKAGE_UNSUPPORTED) {
            codec.importDeckBackupFile(legacy, "口令".toCharArray(), fixture.work)
        }
        val unlayered = write("unlayered.iwb") { deckZip(it, baseEntries(), kdf = null, layered = false, formatVersion = 2) }
        assertVoiceError(VoiceBackupError.LEGACY_PACKAGE_UNSUPPORTED) { codec.importDeckBackupFile(unlayered, null, fixture.work) }
    }

    @Test
    fun `录音条目层归属 路径与摘要异常时拒绝`() {
        val wrongLayer = baseEntries().map { if (it.path.endsWith("audio.m4a")) it.copy(layer = "CORE") else it }
        val wrongLayerArchive = write("wrong-layer.iwb") { deckZip(it, wrongLayer, kdf = null) }
        assertVoiceError(VoiceBackupError.INVALID_ARCHIVE) { codec.importDeckBackupFile(wrongLayerArchive, null, fixture.work) }

        val unsafe = baseEntries() + DeckEntry("recordings/$sessionId/capture.json", "RECORDINGS", "{}".toByteArray())
        val unsafeArchive = write("unsafe.iwb") { deckZip(it, unsafe, kdf = null) }
        assertVoiceError(VoiceBackupError.UNSAFE_ENTRY) { codec.importDeckBackupFile(unsafeArchive, null, fixture.work) }

        val tampered = write("tampered.iwb") {
            deckZip(it, baseEntries(), kdf = null, digestOverride = mapOf("recordings/$sessionId/audio.m4a" to sha256("x".toByteArray())))
        }
        assertVoiceError(VoiceBackupError.INVALID_ARCHIVE) { codec.importDeckBackupFile(tampered, null, fixture.work) }
        assertTrue(fixture.work.toFile().list().orEmpty().isEmpty())
    }

    private data class DeckEntry(val path: String, val layer: String, val bytes: ByteArray)

    private fun write(name: String, block: (OutputStream) -> Unit): Path {
        val path = fixture.root.resolve(name)
        Files.newOutputStream(path).use(block)
        return path
    }

    private fun deckZip(
        output: OutputStream,
        entries: List<DeckEntry>,
        kdf: BackupKdfMetadata?,
        layered: Boolean = true,
        formatVersion: Int = 3,
        digestOverride: Map<String, String> = emptyMap(),
    ) {
        val manifest = buildJsonObject {
            put("formatVersion", formatVersion)
            put("databaseSchemaVersion", 18)
            put("appVersion", "0.138.2-beta")
            put("createdAt", 1_700_000_000_000L)
            putJsonArray("entries") {
                entries.forEach { entry ->
                    addJsonObject {
                        put("path", entry.path)
                        put("sizeBytes", entry.bytes.size.toLong())
                        put("sha256", digestOverride[entry.path] ?: sha256(entry.bytes))
                        put("layer", entry.layer)
                    }
                }
            }
            put("encrypted", kdf != null)
            put("containsSecrets", false)
            if (kdf != null) put("kdf", Json.encodeToJsonElement(BackupKdfMetadata.serializer(), kdf))
            if (layered) {
                putJsonObject("layers") {
                    entries.groupBy { it.layer }.forEach { (layer, group) ->
                        putJsonObject(layer) {
                            put("entryCount", group.size)
                            put("sizeBytes", group.sumOf { it.bytes.size.toLong() })
                        }
                    }
                }
            }
        }
        val zipEntries = entries.map { it.path to it.bytes } + ("manifest.json" to manifest.toString().toByteArray())
        writeZip(output, zipEntries)
    }
}
