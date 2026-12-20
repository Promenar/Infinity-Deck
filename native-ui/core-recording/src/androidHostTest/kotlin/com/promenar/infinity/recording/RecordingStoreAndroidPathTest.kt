package com.promenar.infinity.recording

import android.app.Application
import com.promenar.infinity.platform.AndroidPlatformPaths
import io.mockk.every
import io.mockk.mockk
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.ValueSource
import java.io.File
import java.util.UUID

class RecordingStoreAndroidPathTest {
    @TempDir
    lateinit var temporary: File

    private val root get() = temporary.resolve("recording-sessions")

    @Test
    fun `Android 录音路径统一指向已有会话目录`() {
        val context = contextWithFilesDir(temporary.canonicalFile)
        val expected = temporary.canonicalFile.resolve("recording-sessions")

        assertEquals(expected, AndroidPlatformPaths(context).recordingsDir)
        assertEquals(expected, context.recordingSessionsDirectory())
    }

    @Test
    fun `会话目录解析保留系统数据目录的规范路径`() {
        val context = contextWithFilesDir(temporary.resolve("."))
        val expected = temporary.canonicalFile.resolve("recording-sessions")

        assertEquals(expected, context.recordingSessionsDirectory())
        assertEquals(expected, AndroidPlatformPaths(context).recordingsDir.canonicalFile)
    }

    @ParameterizedTest
    @ValueSource(strings = ["transcript.json", "audio.wav", "capture.json"])
    fun `已有会话包含任意一种录音文件即可被索引`(fileName: String) {
        val id = UUID.randomUUID().toString()
        val session = root.resolve(id).apply { mkdirs() }
        session.resolve(fileName).writeText("会话数据")

        val index: RecordingSessionIndex = FileRecordingSessionIndex(root)
        assertTrue(index.hasAnySession())
        assertTrue(index.hasSessions(listOf(id)))
        assertTrue(hasRecordingSessions(contextWithFilesDir(temporary), listOf(id)))
    }

    @Test
    fun `全局会话索引忽略删除目录空目录非法名称及散落文件`() {
        root.mkdirs()
        root.resolve(".deleted-${UUID.randomUUID()}").apply { mkdirs() }
            .resolve("transcript.json").writeText("已删除")
        root.resolve(UUID.randomUUID().toString()).mkdirs()
        root.resolve("not-a-uuid").apply { mkdirs() }
            .resolve("audio.wav").writeText("无效会话")
        root.resolve("1-1-1-1-1").apply { mkdirs() }
            .resolve("capture.json").writeText("非规范 UUID")
        root.resolve(UUID.randomUUID().toString()).writeText("普通文件")
        root.resolve("transcript.json").writeText("散落文件")
        root.resolve(UUID.randomUUID().toString()).apply { mkdirs() }
            .resolve("unrelated.txt").writeText("无关文件")
        root.resolve(UUID.randomUUID().toString()).resolve("audio.wav").mkdirs()

        assertFalse(FileRecordingSessionIndex(root).hasAnySession())
    }

    @Test
    fun `录音根目录不存在或为普通文件时索引为空`() {
        val index = FileRecordingSessionIndex(root)
        assertFalse(index.hasAnySession())

        root.writeText("普通文件")
        assertFalse(index.hasAnySession())
    }

    @Test
    fun `按 ID 查询精确匹配且兼容既有空会话目录契约`() {
        val existingId = UUID.randomUUID().toString()
        val emptyId = UUID.randomUUID().toString()
        val missingId = UUID.randomUUID().toString()
        val deletedId = UUID.randomUUID().toString()
        val fileId = UUID.randomUUID().toString()
        val invalidId = "not-a-uuid"
        val shortId = "1-1-1-1-1"
        val uppercaseId = "ABCDEFAB-1234-5678-9ABC-DEFABCDEFABC"
        val otherRootId = UUID.randomUUID().toString()
        root.resolve(existingId).apply { mkdirs() }.resolve("transcript.json").writeText("会话数据")
        root.resolve(emptyId).mkdirs()
        root.resolve(".deleted-$deletedId").mkdirs()
        root.resolve(fileId).writeText("普通文件")
        root.resolve(invalidId).mkdirs()
        root.resolve(shortId).mkdirs()
        root.resolve(uppercaseId).mkdirs()
        temporary.resolve("recordings/$otherRootId").apply { mkdirs() }
            .resolve("transcript.json").writeText("其他目录的数据")

        val context = contextWithFilesDir(temporary)
        val index = FileRecordingSessionIndex(root)
        val invalidIds = listOf(missingId, deletedId, ".deleted-$deletedId", fileId, invalidId, shortId, uppercaseId, otherRootId)
        val cases = listOf(
            emptyList<String>() to false,
            listOf(existingId) to true,
            listOf(emptyId) to true,
            invalidIds to false,
            (invalidIds + existingId) to true,
        )
        for ((ids, expected) in cases) {
            assertEquals(expected, index.hasSessions(ids), "索引查询：$ids")
            assertEquals(expected, hasRecordingSessions(root, ids), "目录查询：$ids")
            assertEquals(expected, hasRecordingSessions(context, ids), "Android 查询：$ids")
        }
    }

    private fun contextWithFilesDir(directory: File): Application = mockk<Application> {
        every { filesDir } returns directory
    }
}
