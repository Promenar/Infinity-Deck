package com.promenar.infinity.desktop

import com.promenar.infinity.data.security.SecretId
import java.io.IOException
import java.nio.file.Path
import java.util.HexFormat
import org.junit.jupiter.api.Assertions.assertArrayEquals
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.junit.jupiter.api.io.TempDir

class MacKeychainSecretStoreCacheTest {
    @TempDir lateinit var directory: Path
    private val id = SecretId("cache-test")

    @Test
    fun `缓存命中和写入均隔离数组 副本实例的删除失效`() {
        val runner = TestSecurityCli()
        val index = directory.resolve("index.json").toFile()
        val store = MacKeychainSecretStore(index, null, runner)
        val other = MacKeychainSecretStore(index, null, runner)
        assertNull(store.get(id))
        assertNull(other.get(id))
        assertEquals(1, runner.reads)

        val input = byteArrayOf(3, 5)
        store.put(id, input)
        input.fill(0)
        checkNotNull(other.get(id)).fill(0)
        assertArrayEquals(byteArrayOf(3, 5), store.get(id))
        assertEquals(2, runner.reads)

        other.put(id, byteArrayOf(8))
        assertArrayEquals(byteArrayOf(8), store.get(id))
        assertEquals(3, runner.reads)
        other.remove(id)
        assertNull(store.get(id))
        assertNull(other.get(id))
        assertEquals(3, runner.reads)
    }

    @Test
    fun `存在性正缓存不解密且跨实例删除立即失效`() {
        val runner = TestSecurityCli()
        runner.seed(byteArrayOf(3))
        val index = directory.resolve("presence.json").toFile()
        val store = MacKeychainSecretStore(index, null, runner)
        val other = MacKeychainSecretStore(index, null, runner)
        repeat(3) { assertEquals(true, store.contains(id)) }
        assertEquals(1, runner.statusChecks)
        assertEquals(0, runner.reads)
        other.remove(id)
        assertEquals(false, store.contains(id))
        assertEquals(0, runner.reads)
        other.put(id, byteArrayOf(5))
        assertEquals(true, store.contains(id))
        assertEquals(1, runner.reads)
    }

    @Test
    fun `临时读取故障可以重试 写入回执校验绕过缓存`() {
        val runner = TestSecurityCli()
        val store = MacKeychainSecretStore(directory.resolve("index.json").toFile(), null, runner)
        store.put(id, byteArrayOf(1))
        runner.ignoreWrite = true
        assertThrows<IllegalStateException> { store.put(id, byteArrayOf(2)) }
        runner.failRead = true
        assertNull(store.get(id))
        runner.failRead = false
        assertArrayEquals(byteArrayOf(1), store.get(id))
        assertEquals(4, runner.reads)
    }

    @Test
    fun `读取明文后存在性缓存免重复探测且删除立即失效`() {
        val runner = TestSecurityCli()
        runner.seed(byteArrayOf(9, 10))
        val index = directory.resolve("presence-after-get.json").toFile()
        val store = MacKeychainSecretStore(index, null, runner)
        assertArrayEquals(byteArrayOf(9, 10), store.get(id))
        assertEquals(1, runner.reads)
        assertEquals(0, runner.statusChecks)

        // get() 命中后同步写入无明文 presenceCache，后续 contains() 零次调用 security CLI。
        repeat(4) { assertEquals(true, store.contains(id)) }
        assertEquals(0, runner.statusChecks)
        assertEquals(1, runner.reads)

        // 删除后两层缓存均立即失效。
        store.remove(id)
        assertEquals(false, store.contains(id))
        assertNull(store.get(id))
    }

    private class TestSecurityCli : SecurityCliRunner {
        var reads = 0
        var statusChecks = 0
        var ignoreWrite = false
        var failRead = false
        private var password: ByteArray? = null

        fun seed(bytes: ByteArray) {
            password = "InfinityDeck:1:".encodeToByteArray() + java.util.Base64.getEncoder().encode(bytes)
        }

        override fun run(args: List<String>, stdin: ByteArray?): SecurityCliResult = when (args.first()) {
            "-i" -> {
                if (!ignoreWrite) {
                    password?.fill(0)
                    val hex = checkNotNull(stdin).decodeToString().substringAfter(" -X \"").substringBefore('"')
                    password = HexFormat.of().parseHex(hex)
                }
                SecurityCliResult(0)
            }
            "find-generic-password" -> {
                if ("-w" in args) {
                    reads++
                    if (failRead) throw IOException("模拟读取故障")
                } else statusChecks++
                val stored = password
                if (stored == null) SecurityCliResult(44)
                else SecurityCliResult(0, if ("-w" in args) stored.copyOf() else ByteArray(0))
            }
            "delete-generic-password" -> {
                password?.fill(0)
                password = null
                SecurityCliResult(0)
            }
            else -> error("未预期的钥匙串命令")
        }
    }
}
