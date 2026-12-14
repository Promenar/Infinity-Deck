package com.promenar.infinity.platform

import java.nio.file.Files
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.flow.take
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.File

class DesktopKeyValueStoreTest {
    @TempDir lateinit var directory: File

    @Test fun `所有类型在新工厂中保持精确类型与内容`() {
        val factory = DesktopKeyValueStoreFactory(directory)
        val store = factory.open("settings")
        assertSame(store, factory.open("settings"))
        val strings = mutableSetOf("一", "two")
        store.edit(commit = true) {
            putString("text", "中文")
            putInt("int", Int.MAX_VALUE)
            putLong("long", Long.MAX_VALUE)
            putFloat("float", 0.125f)
            putBoolean("bool", true)
            putStringSet("set", strings)
        }
        strings.add("修改外部集合")
        val restored = DesktopKeyValueStoreFactory(directory).open("settings")
        assertEquals("中文", restored.getString("text"))
        assertEquals(Int.MAX_VALUE, restored.getInt("int"))
        assertEquals(Long.MAX_VALUE, restored.getLong("long"))
        assertEquals(0.125f, restored.getFloat("float"))
        assertTrue(restored.getBoolean("bool"))
        assertEquals(setOf("一", "two"), restored.getStringSet("set"))
        assertInstanceOf(Int::class.javaObjectType, restored.all()["int"])
        assertInstanceOf(Long::class.javaObjectType, restored.all()["long"])
        assertInstanceOf(Float::class.javaObjectType, restored.all()["float"])
        assertThrows(ClassCastException::class.java) { restored.getLong("int") }
        assertNull(restored.getString("missing"))
        assertEquals(7, restored.getInt("missing", 7))
    }

    @Test fun `删除清空与变更广播保持编辑顺序`() = runTest {
        val store = DesktopKeyValueStoreFactory(directory).open("observed")
        val keys = mutableListOf<String?>()
        val collector = launch(start = CoroutineStart.UNDISPATCHED) { store.observeKeys().take(4).collect { keys.add(it) } }
        store.edit { putString("text", "one") }
        store.edit { putString("text", "one") }
        assertTrue(store.edit().remove("text").commit())
        store.edit { putInt("number", 1) }
        store.edit { clear() }
        collector.join()
        assertEquals(listOf("text", "text", "number", null), keys)
        assertFalse(store.contains("text"))
        assertTrue(store.all().isEmpty())
    }

    @Test fun `损坏文件保留原件并可重新写入`() {
        val file = directory.resolve("broken.json").apply { writeText("{损坏") }
        val store = DesktopKeyValueStoreFactory(directory).open("broken")
        assertEquals(9, store.getInt("missing", 9))
        assertTrue(directory.listFiles().orEmpty().any { it.name.endsWith(".corrupt") && it.readText() == "{损坏" })
        store.edit { putInt("recovered", 5) }
        assertTrue(file.isFile)
        assertEquals(5, DesktopKeyValueStoreFactory(directory).open("broken").getInt("recovered"))
        assertFalse(directory.listFiles().orEmpty().any { it.extension == "tmp" })
    }

    @Test fun `并发工厂编辑保持完整原子文件且无丢键`() {
        val executor = Executors.newFixedThreadPool(4)
        try {
            val jobs = (0 until 40).map { index -> executor.submit {
                val store = DesktopKeyValueStoreFactory(directory).open("parallel")
                check(store.edit().putInt("key$index", index).commit())
                // 同时读取磁盘中的完整 JSON，任何半写入都会失败。
                kotlinx.serialization.json.Json.parseToJsonElement(directory.resolve("parallel.json").readText())
            } }
            jobs.forEach { it.get(10, TimeUnit.SECONDS) }
        } finally { executor.shutdownNow() }
        assertEquals(40, DesktopKeyValueStoreFactory(directory).open("parallel").all().size)
        assertFalse(directory.listFiles().orEmpty().any { it.extension == "tmp" })
    }

    @Test fun `名称编码避免目录穿越与名称碰撞`() {
        val factory = DesktopKeyValueStoreFactory(directory)
        factory.open("../prefs").edit { putInt("v", 1) }
        factory.open(".._prefs").edit { putInt("v", 2) }
        assertEquals(2, directory.listFiles().orEmpty().size)
        assertTrue(directory.listFiles().orEmpty().all { it.canonicalFile.parentFile == directory.canonicalFile })
    }

    @Test fun `失败提交保留既有文件且可重试`() {
        val store = DesktopKeyValueStoreFactory(directory).open("retry")
        store.edit { putInt("old", 1) }
        val file = directory.resolve("retry.json")
        val original = file.readBytes()
        // 目录占据目标位置，原子替换必须失败，不得静默报告成功。
        Files.move(file.toPath(), directory.resolve("saved.json").toPath())
        file.mkdir()
        val editor = store.edit().putInt("new", 2)
        assertFalse(editor.commit())
        file.delete()
        directory.resolve("saved.json").renameTo(file)
        assertArrayEquals(original, file.readBytes())
        assertTrue(editor.commit())
        assertEquals(1, store.getInt("old"))
        assertEquals(2, store.getInt("new"))
    }

    @Test fun `大型偏好文件高频读取走内存缓存且外部原子替换立即失效`() {
        val store = DesktopKeyValueStoreFactory(directory).open("large_settings")
        store.edit(commit = true) {
            repeat(1_200) { i ->
                putString("model_info_provider::$i::name", "Model Name $i with descriptive metadata")
                putInt("model_info_provider::$i::context", 128_000 + i)
                putBoolean("model_info_provider::$i::enabled", i % 2 == 0)
            }
        }
        val file = directory.resolve("large_settings.json")
        assertTrue(file.length() > 250_000L, "期望测试偏好文件超过 250 KB，实际=${file.length()}")

        val startNanos = System.nanoTime()
        repeat(10_000) { idx ->
            val i = idx % 1_200
            assertEquals(128_000 + i, store.getInt("model_info_provider::$i::context", -1))
        }
        val elapsedMs = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - startNanos)
        assertTrue(elapsedMs < 3_000L, "10,000 次大型偏好读取耗时过高：${elapsedMs}ms（疑似退化为逐次读盘解析）")

        // 外部跨工厂或备份恢复原子替换文件后，旧句柄必须立即可见新内容。
        val secondHandle = DesktopKeyValueStoreFactory(directory).open("large_settings")
        assertTrue(secondHandle.edit().putString("external_marker", "after_restore").commit())
        assertEquals("after_restore", store.getString("external_marker"))

        // 绕过工厂直接对磁盘文件做原子替换，同样必须通过 fileKey/mtime/size 立即失效缓存。
        com.promenar.infinity.utils.AtomicFileOps.writeTextAtomically(
            file,
            """{"raw_override":{"type":"string","value":"from_disk"}}""",
        )
        assertEquals("from_disk", store.getString("raw_override"))
        assertNull(store.getString("external_marker"))
    }
}
