package com.promenar.infinity.data.sync.realtime

import com.promenar.infinity.data.generation.localRuntimeHostIdentity
import com.promenar.infinity.data.security.SecretId
import com.promenar.infinity.data.security.SecretStore
import com.promenar.infinity.data.sync.realtime.transport.RealtimeIdentityManager
import com.promenar.infinity.startup.diagnostics.DiagnosticRedactor
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Test

/**
 * 保留在 `:shared` 的内存密钥测试桩与两项 Deck 专属集成断言
 * （原位于已迁入 `:core-lan-sync` 的 `RealtimeTlsAndIdentityTest.kt` 与 `RealtimeWireProtocolTest.kt` 中）。
 */
internal class MemoryRealtimeSecrets : SecretStore {
    private val entries = ConcurrentHashMap<SecretId, ByteArray>()

    override fun put(id: SecretId, value: ByteArray) {
        entries.put(id, value.copyOf())?.fill(0)
    }

    override fun get(id: SecretId): ByteArray? = entries[id]?.copyOf()
    override fun contains(id: SecretId): Boolean = entries.containsKey(id)
    override fun ids(): Set<SecretId> = entries.keys.toSet()
    override fun remove(id: SecretId) {
        entries.remove(id)?.fill(0)
    }
}

class SharedRealtimeDeckIntegrationTest {
    @Test
    fun `同步重建密钥后生成端重新读取公钥指纹`() = runTest {
        val entries = MemoryRealtimeSecrets()
        val storage = object : SecretStore by entries {
            override val changes = MutableStateFlow(0L)
            override fun put(id: SecretId, value: ByteArray) {
                entries.put(id, value)
                changes.update { it + 1 }
            }
        }
        val manager = RealtimeIdentityManager(storage)
        val first = manager.loadOrCreate().deviceId
        val readHost = localRuntimeHostIdentity({ storage }, "android") { "手机" }
        assertEquals(first.value, withContext(Dispatchers.IO) { readHost().deviceId })
        storage.put(SecretId("realtime_sync_identity_key_v1"), byteArrayOf(1, 2, 3))
        val rebuilt = manager.loadOrCreate().deviceId
        assertNotEquals(first, rebuilt)
        assertEquals(rebuilt.value, withContext(Dispatchers.IO) { readHost().deviceId })
    }

    @Test
    fun `实时同步的诊断白名单拒绝业务正文和无效值`() {
        val result = DiagnosticRedactor.projectStructuredFields("realtime_sync.event", mapOf(
            "action" to JsonPrimitive("基准"),
            "peerPrefix" to JsonPrimitive("abcd1234"),
            "lane" to JsonPrimitive("任意正文"),
            "appliedSeq" to JsonPrimitive(11),
            "qrUri" to JsonPrimitive("无效二维码测试字段"),
            "token" to JsonPrimitive("无效令牌测试字段"),
            "errorCode" to JsonPrimitive("任意正文"),
        ))
        assertEquals(JsonPrimitive("基准"), result["action"])
        assertEquals(JsonPrimitive("abcd1234"), result["peerPrefix"])
        assertEquals(JsonPrimitive(11L), result["appliedSeq"])
        assertFalse(result.keys.any { it in setOf("lane", "qrUri", "token", "errorCode") })
    }
}
