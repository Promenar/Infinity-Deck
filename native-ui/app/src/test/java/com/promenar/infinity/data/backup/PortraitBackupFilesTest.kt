package com.promenar.infinity.data.backup

import com.google.common.truth.Truth.assertThat
import java.nio.file.Files
import java.security.MessageDigest
import java.util.UUID
import kotlinx.serialization.json.*
import org.junit.Test

class PortraitBackupFilesTest {
    private fun payload(snapshot: JsonObject) = DatabaseBackupPayload(41, mapOf(
        "session_participants" to listOf(buildJsonObject { put("character_snapshot_json", snapshot.toString()) }),
    ))
    private fun snapshot(payload: DatabaseBackupPayload) = Json.parseToJsonElement(
        payload.tables.getValue("session_participants").single().getValue("character_snapshot_json").jsonPrimitive.content,
    ).jsonObject

    @Test fun `多情绪覆盖与旧槽共享文件匿名备份并重映射恢复`() {
        val root = Files.createTempDirectory("portrait-source")
        val restored = Files.createTempDirectory("portrait-destination")
        try {
            val first = Files.write(root.resolve("${UUID.randomUUID()}.png"), byteArrayOf(1, 2, 3))
            val second = Files.write(root.resolve("${UUID.randomUUID()}.png"), byteArrayOf(4, 5, 6))
            fun asset(path: String) = buildJsonObject { put("path", path) }
            val original = payload(buildJsonObject {
                put("roomPortraitOverride", asset(first.toString()))
                put("roomPortraitOverrideManifest", buildJsonObject {
                    put("default", asset(first.toString()))
                    put("expressions", buildJsonObject { put("happy", asset(second.toString())) })
                })
            })
            val capture = PortraitBackupFiles.snapshot(original, root, 1000, 10) { path, _, _ ->
                Files.readAllBytes(path).let { it to MessageDigest.getInstance("SHA-256").digest(it).joinToString("") { b -> "%02x".format(b) } }
            }
            assertThat(capture.files).hasSize(2)
            assertThat(snapshot(capture.payload).toString()).doesNotContain(root.toString())
            val plan = PortraitBackupFiles.planRestore(capture.payload, capture.files.mapValues { BackupBlob.Bytes(it.value) }, restored, true)
            assertThat(snapshot(plan.payload).getValue("roomPortraitOverrideManifest").toString()).contains(restored.toString())
            assertThat(plan.files).hasSize(2)
        } finally {
            root.toFile().deleteRecursively()
            restored.toFile().deleteRecursively()
        }
    }

    @Test fun `旧备份与缺失文件清理整套覆盖且保留其它快照字段`() {
        val original = payload(Json.parseToJsonElement("""{"description":"保留","roomPortraitOverrideManifest":{"expressions":{"happy":{"path":"missing.png"}}},"roomPortraitOverrideLabel":"旧衣服"}""").jsonObject)
        val legacy = PortraitBackupFiles.planRestore(original, emptyMap(), null, false)
        assertThat(snapshot(legacy.payload)).doesNotContainKey("roomPortraitOverrideManifest")
        assertThat(snapshot(legacy.payload).getValue("description").jsonPrimitive.content).isEqualTo("保留")
    }
}
