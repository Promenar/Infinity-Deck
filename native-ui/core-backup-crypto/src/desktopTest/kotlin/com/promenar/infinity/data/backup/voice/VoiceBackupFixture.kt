package com.promenar.infinity.data.backup.voice

import java.io.ByteArrayOutputStream
import java.io.OutputStream
import java.nio.file.Files
import java.nio.file.Path
import java.security.MessageDigest
import java.util.UUID
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlinx.serialization.json.Json
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.assertThrows

/** 录音备份测试的共享夹具：录音目录、手工构造归档与断言工具。 */
internal class VoiceBackupFixture(val root: Path) {
    val recordings: Path = root.resolve("recordings")
    val work: Path = Files.createDirectories(root.resolve("work"))

    fun session(files: Map<String, ByteArray>, active: Boolean = false): String {
        val id = UUID.randomUUID().toString()
        val directory = Files.createDirectories(recordings.resolve(id))
        files.forEach { (name, bytes) -> Files.write(directory.resolve(name), bytes) }
        if (active) Files.write(directory.resolve("capture.json"), "{}".toByteArray())
        return id
    }

    fun target(name: String): RestorePaths {
        val base = Files.createDirectories(root.resolve(name))
        return RestorePaths(
            recordings = base.resolve("recordings"),
            hotwords = base.resolve("recording-hotwords.json"),
            defaults = base.resolve("recording-defaults.json"),
            voiceprints = base.resolve("recording-voiceprints.json"),
        )
    }

    fun assertWorkEmpty() {
        assertEquals(emptyList<String>(), work.toFile().list().orEmpty().toList())
    }

    data class RestorePaths(val recordings: Path, val hotwords: Path, val defaults: Path, val voiceprints: Path) {
        fun toTarget() = VoiceRestoreTarget(recordings.toFile(), hotwords.toFile(), defaults.toFile(), voiceprints.toFile())
    }

    companion object {
        const val VOICE_MARKER = "VOICEPRINT-MARKER-7f3a"
        val TRANSCRIPT = """{"segments":[{"startMs":0,"endMs":1000,"text":"会议开始"}]}""".toByteArray()
        val ENVELOPE = """{"title":"录音整理稿"}""".toByteArray()
        val HOTWORDS = """[{"id":"one","text":"星海项目","spoken":"","enabled":true}]""".toByteArray()
        val DEFAULTS = """{"mode":"Auto","distinguish_speakers":true}""".toByteArray()
        val VOICEPRINTS = """[{"id":"p1","name":"$VOICE_MARKER","samples":[]}]""".toByteArray()

        fun sha256(bytes: ByteArray): String =
            MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it.toInt() and 0xff) }

        /** 按给定顺序写入条目；[extras] 为条目附加的 ZIP 扩展字段。 */
        fun writeZip(output: OutputStream, entries: List<Pair<String, ByteArray>>, extras: Map<String, ByteArray> = emptyMap()) {
            ZipOutputStream(output).use { zip ->
                entries.forEach { (path, bytes) ->
                    zip.putNextEntry(ZipEntry(path).apply { extras[path]?.let { extra = it } })
                    zip.write(bytes)
                    zip.closeEntry()
                }
            }
        }

        fun zipBytes(entries: List<Pair<String, ByteArray>>, extras: Map<String, ByteArray> = emptyMap()): ByteArray =
            ByteArrayOutputStream().also { writeZip(it, entries, extras) }.toByteArray()

        /** 手工构造未加密 `.ivb`：清单默认与内容一致，可按需覆盖字段制造不一致。 */
        fun craftVoiceArchive(
            entries: List<Pair<String, ByteArray>>,
            manifest: VoiceBackupManifest = manifestFor(entries, encrypted = false),
            extras: Map<String, ByteArray> = emptyMap(),
        ): ByteArray {
            val manifestBytes = Json.encodeToString(VoiceBackupManifest.serializer(), manifest).toByteArray()
            return zipBytes(entries + (VoiceBackupFormat.MANIFEST to manifestBytes), extras)
        }

        fun manifestFor(entries: List<Pair<String, ByteArray>>, encrypted: Boolean) = VoiceBackupManifest(
            formatVersion = VoiceBackupFormat.FORMAT_VERSION,
            createdAt = 1,
            recordingCount = entries.map { it.first }
                .filter { it.startsWith(VoiceBackupFormat.RECORDINGS_PREFIX) }
                .map { it.removePrefix(VoiceBackupFormat.RECORDINGS_PREFIX).substringBefore('/') }
                .toSet().size,
            encrypted = encrypted,
            containsVoiceprints = entries.any { it.first == VoiceBackupFormat.VOICEPRINTS },
            entries = entries.map { (path, bytes) -> VoiceBackupEntry(path, bytes.size.toLong(), sha256(bytes)) },
        )

        fun assertVoiceError(expected: VoiceBackupError, block: () -> Unit): VoiceBackupException {
            val error = assertThrows<VoiceBackupException> { block() }
            assertEquals(expected, error.error, error.message)
            return error
        }
    }
}
