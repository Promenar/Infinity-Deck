package com.promenar.infinity.data.local.inference

import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir

internal fun writeVisionTestGguf(
    file: File,
    architecture: String = "qwen2",
    vision: Boolean = false,
    projectorType: String = "",
): File {
    val buffer = ByteBuffer.allocate(1024).order(ByteOrder.LITTLE_ENDIAN)
    fun string(value: String) {
        val bytes = value.encodeToByteArray()
        buffer.putLong(bytes.size.toLong()).put(bytes)
    }
    buffer.put("GGUF".encodeToByteArray()).putInt(3).putLong(0).putLong(3)
    string("general.architecture")
    buffer.putInt(8)
    string(architecture)
    string("clip.has_vision_encoder")
    buffer.putInt(7).put(if (vision) 1.toByte() else 0.toByte())
    string("clip.projector_type")
    buffer.putInt(8)
    string(projectorType)
    file.writeBytes(buffer.array().copyOf(buffer.position()))
    return file
}

class LocalProjectorStorageTest {
    @TempDir lateinit var directory: File

    @Test
    fun `独立视觉元数据与文件名识别投影器`() {
        val file = directory.resolve("encoder.gguf")
        assertTrue(GgufParser.parse(writeVisionTestGguf(file, "CLIP").path).isProjector)
        val vision = GgufParser.parse(writeVisionTestGguf(file, vision = true).path)
        assertTrue(vision.isProjector)
        assertTrue(vision.hasVisionEncoder)
        val typed = GgufParser.parse(writeVisionTestGguf(file, projectorType = "qwen3vl").path)
        assertTrue(typed.isProjector)
        assertEquals("qwen3vl", typed.projectorType)
        for (arch in listOf("qwen2", "gemma4")) {
            assertFalse(GgufParser.parse(writeVisionTestGguf(file, arch).path).isProjector)
        }
        assertTrue(GgufParser.isProjectorFileName("Qwen-MMPROJ-F16.gguf"))
    }

    @Test
    fun `清单按投影器分类且拒绝损坏的文件名兜底`() {
        val storage = LocalModelStorage(directory)
        val model = writeVisionTestGguf(directory.resolve("Qwen3.5-0.8B-Q4_K_M.gguf"))
        val encoder = writeVisionTestGguf(directory.resolve("encoder.gguf"), "clip")
        val fallback = writeVisionTestGguf(directory.resolve("Qwen3.5-0.8B-mmproj-F16.gguf"))
        directory.resolve("bad-mmproj.gguf").writeText("GGUF")
        assertEquals(listOf(model.name), storage.listModelsSnapshot().map { it.fileName })
        assertEquals(setOf(encoder.name, fallback.name), storage.listProjectorsSnapshot().map { it.fileName }.toSet())
    }

    @Test
    fun `显式推荐和同模型配对按优先级生效且主动解绑禁止自动配对`() {
        val storage = LocalModelStorage(directory)
        val model = writeVisionTestGguf(directory.resolve("Qwen3.5-0.8B-Q4_K_M.gguf"))
        val automatic = writeVisionTestGguf(directory.resolve("Qwen3.5-0.8B-mmproj-F16.gguf"), "clip")
        val explicit = writeVisionTestGguf(directory.resolve("explicit.gguf"), "clip")
        val recommended = writeVisionTestGguf(directory.resolve("recommended.gguf"), "clip")
        writeVisionTestGguf(directory.resolve("Qwen3.5-0.8B2-mmproj-F16.gguf"), "clip")
        val name = model.name
        assertEquals(explicit.name, storage.resolveProjectorForModel(name, explicit.name, recommended.name)?.fileName)
        assertEquals(recommended.name, storage.resolveProjectorForModel(name, "missing.gguf", recommended.name)?.fileName)
        assertEquals(automatic.name, storage.resolveProjectorForModel(name, null)?.fileName)
        assertNull(storage.resolveProjectorForModel(name, LocalModelStorage.MMPROJ_DISABLED, recommended.name))
        assertEquals(automatic.absolutePath, storage.listModelsSnapshot().single().mmprojPath)
        assertTrue(automatic.delete())
        assertNull(storage.resolveProjectorForModel(name, null))
        assertFalse(storage.listModelsSnapshot().single().hasVisionProjector)
    }

    @Test
    fun `导入和删除投影器验证类型目录和变更版本`() = runBlocking {
        val storage = LocalModelStorage(directory.resolve("models"))
        val model = writeVisionTestGguf(directory.resolve("text.gguf"))
        val encoder = writeVisionTestGguf(directory.resolve("encoder.gguf"), "clip")
        assertTrue(storage.importProjectorFile(model).isFailure)
        assertTrue(storage.importFiles(listOf(encoder)).isFailure)
        assertEquals(0L, storage.changeVersion.value)
        val imported = storage.importProjectorFile(encoder).getOrThrow()
        assertEquals(1L, storage.changeVersion.value)
        assertTrue(storage.listModelsSnapshot().isEmpty())
        assertEquals(imported, storage.listProjectors().single())
        assertTrue(storage.deleteProjector(encoder.path).isFailure)
        assertTrue(encoder.exists())
        assertTrue(storage.deleteProjector(imported.filePath).isSuccess)
        assertEquals(2L, storage.changeVersion.value)
        assertTrue(storage.listProjectorsSnapshot().isEmpty())
    }
}
