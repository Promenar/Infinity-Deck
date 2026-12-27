package com.promenar.infinity.platform

import com.promenar.infinity.ui.theme.InfinityThemeMode
import com.promenar.infinity.ui.theme.ThemePreferenceStore
import com.promenar.infinity.utils.AtomicFileOps
import java.io.File
import java.io.IOException
import java.nio.file.Files
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.TimeoutException
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.flow.take
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir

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
        val factory = DesktopKeyValueStoreFactory(directory)
        val store = factory.open("observed")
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
        factory.awaitPendingWrites()
    }

    @Test fun `损坏文件保留原件并可重新写入`() {
        val file = directory.resolve("broken.json").apply { writeText("{损坏") }
        val factory = DesktopKeyValueStoreFactory(directory)
        val store = factory.open("broken")
        assertEquals(9, store.getInt("missing", 9))
        assertTrue(directory.listFiles().orEmpty().any { it.name.endsWith(".corrupt") && it.readText() == "{损坏" })
        store.edit { putInt("recovered", 5) }
        factory.awaitPendingWrites()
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
                Json.parseToJsonElement(directory.resolve("parallel.json").readText())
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
        factory.awaitPendingWrites()
        assertEquals(2, directory.listFiles().orEmpty().size)
        assertTrue(directory.listFiles().orEmpty().all { it.canonicalFile.parentFile == directory.canonicalFile })
    }

    @Test fun `失败提交保留既有文件且可重试`() {
        val factory = DesktopKeyValueStoreFactory(directory)
        val store = factory.open("retry")
        store.edit { putInt("old", 1) }
        factory.awaitPendingWrites()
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

    @Test fun `磁盘写入暂停时高频 apply 立即跨工厂可见且合并快照`() {
        val writeStarted = CountDownLatch(1)
        val releaseWrite = CountDownLatch(1)
        val attempts = AtomicInteger()
        val factory = DesktopKeyValueStoreFactory(directory) { file, text ->
            if (attempts.incrementAndGet() == 1) {
                writeStarted.countDown()
                check(releaseWrite.await(15, TimeUnit.SECONDS))
            }
            AtomicFileOps.writeTextAtomically(file, text)
        }
        val store = factory.open("coalesced")
        val otherHandle = DesktopKeyValueStoreFactory(directory).open("coalesced")
        val file = directory.resolve("coalesced.json")
        val caller = Executors.newSingleThreadExecutor()
        try {
            caller.submit { store.edit { putInt("index", 0) } }.get(5, TimeUnit.SECONDS)
            assertTrue(writeStarted.await(5, TimeUnit.SECONDS))
            caller.submit {
                repeat(100) { index ->
                    store.edit { putInt("index", index + 1) }
                    assertEquals(index + 1, store.getInt("index"))
                    assertEquals(index + 1, otherHandle.getInt("index"))
                }
            }.get(5, TimeUnit.SECONDS)
            assertFalse(file.exists())
            assertEquals(1, attempts.get())
        } finally {
            releaseWrite.countDown()
            caller.shutdownNow()
            factory.awaitPendingWrites()
        }
        assertEquals(2, attempts.get())
        assertEquals(100, readDiskInt(file, "index"))
    }

    @Test fun `commit 同步合并跨工厂的待落盘偏好并阻止旧队列覆盖`() {
        val writeStarted = CountDownLatch(1)
        val releaseWrite = CountDownLatch(1)
        val factory = DesktopKeyValueStoreFactory(directory) { file, text ->
            if (file.name == "blocking.json") {
                writeStarted.countDown()
                check(releaseWrite.await(15, TimeUnit.SECONDS))
            }
            AtomicFileOps.writeTextAtomically(file, text)
        }
        val store = factory.open("commit")
        val otherHandle = DesktopKeyValueStoreFactory(directory).open("commit")
        val file = directory.resolve("commit.json")
        try {
            factory.open("blocking").edit { putInt("block", 1) }
            assertTrue(writeStarted.await(5, TimeUnit.SECONDS))
            store.edit {
                putInt("pending", 7)
                putInt("index", 1)
            }
            assertFalse(file.exists())
            assertTrue(otherHandle.edit().putInt("index", 2).commit())
            assertEquals(7, readDiskInt(file, "pending"))
            assertEquals(2, readDiskInt(file, "index"))
        } finally {
            releaseWrite.countDown()
            factory.awaitPendingWrites()
        }
        assertEquals(2, readDiskInt(file, "index"))
    }

    @Test fun `后台落盘失败保留内存与原件，失败提交可重试并保全待写键`() {
        val attempts = AtomicInteger()
        val factory = DesktopKeyValueStoreFactory(directory) { file, text ->
            if (attempts.incrementAndGet() <= 2) throw IOException("模拟磁盘写入失败")
            AtomicFileOps.writeTextAtomically(file, text)
        }
        val file = directory.resolve("failed_apply.json")
        val otherHandle = DesktopKeyValueStoreFactory(directory).open("failed_apply")
        assertTrue(otherHandle.edit().putInt("old", 1).commit())
        val original = file.readBytes()
        val store = factory.open("failed_apply")
        store.edit { putInt("pending", 2) }
        factory.awaitPendingWrites()

        assertEquals(2, otherHandle.getInt("pending"))
        assertArrayEquals(original, file.readBytes())
        val editor = store.edit().putInt("committed", 3)
        assertFalse(editor.commit())
        assertFalse(otherHandle.contains("committed"))
        assertEquals(2, otherHandle.getInt("pending"))
        assertArrayEquals(original, file.readBytes())

        assertTrue(editor.commit())
        assertEquals(1, readDiskInt(file, "old"))
        assertEquals(2, readDiskInt(file, "pending"))
        assertEquals(3, readDiskInt(file, "committed"))
    }

    @Test fun `同路径后台写入在途时 commit 等候并同步保存最新状态`() {
        val writeStarted = CountDownLatch(1)
        val releaseWrite = CountDownLatch(1)
        val commitStarted = CountDownLatch(1)
        val factory = DesktopKeyValueStoreFactory(directory) { file, text ->
            writeStarted.countDown()
            check(releaseWrite.await(15, TimeUnit.SECONDS))
            AtomicFileOps.writeTextAtomically(file, text)
        }
        val store = factory.open("in_flight")
        val otherHandle = DesktopKeyValueStoreFactory(directory).open("in_flight")
        val file = directory.resolve("in_flight.json")
        val caller = Executors.newSingleThreadExecutor()
        try {
            store.edit { putInt("index", 1) }
            assertTrue(writeStarted.await(5, TimeUnit.SECONDS))
            val commit = caller.submit<Boolean> {
                commitStarted.countDown()
                otherHandle.edit().putInt("index", 2).commit()
            }
            assertTrue(commitStarted.await(5, TimeUnit.SECONDS))
            assertThrows(TimeoutException::class.java) { commit.get(100, TimeUnit.MILLISECONDS) }
            releaseWrite.countDown()
            assertTrue(commit.get(5, TimeUnit.SECONDS))
            assertEquals(2, readDiskInt(file, "index"))
        } finally {
            releaseWrite.countDown()
            caller.shutdownNow()
            factory.awaitPendingWrites()
        }
        assertEquals(2, readDiskInt(file, "index"))
    }

    @Test fun `主题初始化与刷新各读取一次完整偏好快照`() {
        val store = DesktopKeyValueStoreFactory(directory).open("theme")
        store.edit(commit = true) {
            putString(ThemePreferenceStore.MODE_KEY, "system")
            putLong(ThemePreferenceStore.PRIMARY_COLOR_KEY, ThemePreferenceStore.BUILT_IN_PRIMARY_COLOR)
            putBoolean(ThemePreferenceStore.PURE_BLACK_KEY, false)
            putFloat(ThemePreferenceStore.TEXT_SCALE_KEY, 1.8f)
        }
        var reads = 0
        val snapshotOnly = object : KeyValueStore by store {
            override fun all(): Map<String, Any?> {
                reads++
                return store.all()
            }

            override fun contains(key: String): Boolean = error("主题逐键检查：$key")
            override fun getString(key: String, defaultValue: String?): String? = error("主题逐键读取：$key")
            override fun getLong(key: String, defaultValue: Long): Long = error("主题逐键读取：$key")
            override fun getInt(key: String, defaultValue: Int): Int = error("主题逐键读取：$key")
            override fun getFloat(key: String, defaultValue: Float): Float = error("主题逐键读取：$key")
            override fun getBoolean(key: String, defaultValue: Boolean): Boolean = error("主题逐键读取：$key")
        }
        val theme = ThemePreferenceStore(snapshotOnly)
        assertEquals(1, reads)
        assertEquals(InfinityThemeMode.SYSTEM, theme.state.value.mode)
        assertNull(theme.state.value.primaryColor)
        assertFalse(theme.state.value.pureBlack)
        assertEquals(1.4f, theme.state.value.textScale)

        store.edit(commit = true) { clear() }
        theme.onPreferenceKeyChanged(null)
        assertEquals(2, reads)
        assertEquals(InfinityThemeMode.DARK, theme.state.value.mode)
        assertTrue(theme.state.value.pureBlack)
        assertEquals(1f, theme.state.value.textScale)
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

        // 绕过工厂直接对磁盘文件做原子替换，重检窗口过后必须通过 fileKey/mtime/size 失效缓存并读到最新内容。
        AtomicFileOps.writeTextAtomically(
            file,
            """{"raw_override":{"type":"string","value":"from_disk"}}""",
        )
        Thread.sleep(TimeUnit.NANOSECONDS.toMillis(DesktopKeyValueStoreFactory.DEFAULT_STAT_RECHECK_INTERVAL_NANOS) + 30L)
        assertEquals("from_disk", store.getString("raw_override"))
        assertNull(store.getString("external_marker"))
    }

    @Test fun `高频连续读取在重检窗口内节流 stat，同进程写入即时自刷新且外部替换窗口后可见`() {
        var nowNanos = 1_000_000_000L
        val statCount = AtomicInteger(0)
        val intervalNanos = TimeUnit.MILLISECONDS.toNanos(150L)
        val factory = DesktopKeyValueStoreFactory(
            prefsDir = directory,
            statRecheckIntervalNanos = intervalNanos,
            nanoTime = { nowNanos },
            onFileStat = { statCount.incrementAndGet() },
            writeTextAtomically = { file, text -> AtomicFileOps.writeTextAtomically(file, text) },
        )
        val otherFactory = DesktopKeyValueStoreFactory(
            prefsDir = directory,
            statRecheckIntervalNanos = intervalNanos,
            nanoTime = { nowNanos },
            onFileStat = { statCount.incrementAndGet() },
            writeTextAtomically = { file, text -> AtomicFileOps.writeTextAtomically(file, text) },
        )

        val store = factory.open("throttled")
        assertTrue(store.edit().putInt("count", 1).commit())
        statCount.set(0)

        // 重检窗口内（<150ms）连续读取 1,000 次应完全命中内存缓存，零次额外 stat。
        repeat(1_000) {
            assertEquals(1, store.getInt("count", -1))
            nowNanos += TimeUnit.MICROSECONDS.toNanos(50L)
        }
        assertEquals(0, statCount.get())

        // 跨工厂写入即时自刷新共享内存快照（零等待窗口）。
        val second = otherFactory.open("throttled")
        assertTrue(second.edit().putInt("count", 2).commit())
        assertEquals(2, store.getInt("count", -1))

        // 绕过工厂直接替换磁盘文件：窗口过期后触发 1 次 stat 立即失效旧缓存。
        val file = directory.resolve("throttled.json")
        AtomicFileOps.writeTextAtomically(file, """{"count":{"type":"int","value":99}}""")
        statCount.set(0)
        nowNanos += intervalNanos
        assertEquals(99, store.getInt("count", -1))
        assertEquals(1, statCount.get())
    }

    private fun readDiskInt(file: File, key: String): Int =
        Json.parseToJsonElement(file.readText()).jsonObject.getValue(key)
            .jsonObject.getValue("value").jsonPrimitive.int
}
