package com.promenar.infinity.data.local.inference

import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.file.Files
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LocalModelStorageShardTest {
    private fun writeMinimalGguf(file: File, extraBytes: Int = 0) {
        // 最小合法 GGUF v3 文件头：magic("GGUF") + version(3) + tensor_count(0) + kv_count(0)
        val header = ByteBuffer.allocate(24).order(ByteOrder.LITTLE_ENDIAN)
            .put('G'.code.toByte()).put('G'.code.toByte()).put('U'.code.toByte()).put('F'.code.toByte())
            .putInt(3)
            .putLong(0L)
            .putLong(0L)
            .array()
        file.outputStream().use { out ->
            out.write(header)
            if (extraBytes > 0) out.write(ByteArray(extraBytes))
        }
    }

    @Test fun `目录清单缓存识别文件增删和原地长度变化`() = runBlocking {
        val root = Files.createTempDirectory("local-model-inventory").toFile()
        try {
            val storage = LocalModelStorage(root)
            val first = File(root, "first.gguf")
            writeMinimalGguf(first)
            assertEquals(first.length(), storage.listModelsSnapshot().single().sizeBytes)
            writeMinimalGguf(first, extraBytes = 128)
            assertEquals(first.length(), storage.listModelsSnapshot().single().sizeBytes)
            val second = File(root, "second.gguf")
            writeMinimalGguf(second)
            assertEquals(setOf(first.name, second.name), storage.listModelsSnapshot().map { it.fileName }.toSet())
            assertTrue(first.delete())
            assertEquals(second.name, storage.listModelsSnapshot().single().fileName)
        } finally {
            root.deleteRecursively()
        }
    }

    @Test fun `多分片 GGUF 自动归并为一条逻辑模型并统计总大小且连带删除`() = runBlocking {
        val root = Files.createTempDirectory("local-model-shard-test").toFile()
        try {
            val storage = LocalModelStorage(root)
            val shard1 = File(root, "Qwen4-35B-A3B-UD-Q4_K_M-00001-of-00002.gguf")
            val shard2 = File(root, "Qwen4-35B-A3B-UD-Q4_K_M-00002-of-00002.gguf")
            val single = File(root, "Qwen3.5-9B-Q4_K_M.gguf")
            writeMinimalGguf(shard1, extraBytes = 100)
            writeMinimalGguf(shard2, extraBytes = 250)
            writeMinimalGguf(single, extraBytes = 50)

            val listed = storage.listModels()
            assertEquals(2, listed.size)

            val grouped = listed.first { it.fileName == shard1.name }
            assertEquals(2, grouped.shardCount)
            assertEquals(listOf(shard1.absolutePath, shard2.absolutePath), grouped.shardPaths)
            assertEquals(shard1.length() + shard2.length(), grouped.sizeBytes)
            assertEquals("GGUF", grouped.format)

            val standalone = listed.first { it.fileName == single.name }
            assertEquals(1, standalone.shardCount)
            assertEquals(single.length(), standalone.sizeBytes)

            assertTrue(storage.deleteModel(grouped.filePath).isSuccess)
            assertFalse(shard1.exists())
            assertFalse(shard2.exists())
            assertTrue(single.exists())
        } finally {
            root.deleteRecursively()
        }
    }

    @Test fun `多选导入多分片 GGUF 保留完整分片命名供 llama_cpp 自动识别`() = runBlocking {
        val srcDir = Files.createTempDirectory("local-model-src").toFile()
        val dstDir = Files.createTempDirectory("local-model-dst").toFile()
        try {
            val s1 = File(srcDir, "Demo-00001-of-00002.gguf")
            val s2 = File(srcDir, "Demo-00002-of-00002.gguf")
            writeMinimalGguf(s1, extraBytes = 64)
            writeMinimalGguf(s2, extraBytes = 128)

            val storage = LocalModelStorage(dstDir)
            assertEquals(0L, storage.changeVersion.value)
            val imported = storage.importFiles(listOf(s2, s1)).getOrThrow()
            assertEquals(1L, storage.changeVersion.value)
            assertEquals("Demo-00001-of-00002.gguf", imported.fileName)
            assertEquals(2, imported.shardCount)
            assertEquals(s1.length() + s2.length(), imported.sizeBytes)
            assertTrue(File(dstDir, "Demo-00001-of-00002.gguf").isFile)
            assertTrue(File(dstDir, "Demo-00002-of-00002.gguf").isFile)

            assertTrue(storage.deleteModel(imported.filePath).isSuccess)
            assertEquals(2L, storage.changeVersion.value)
            storage.notifyChanged()
            assertEquals(3L, storage.changeVersion.value)
        } finally {
            srcDir.deleteRecursively()
            dstDir.deleteRecursively()
        }
    }
}
