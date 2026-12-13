package com.promenar.infinity.data.backup

import android.content.Context
import android.content.SharedPreferences
import androidx.test.core.app.ApplicationProvider
import com.promenar.infinity.data.proxy.BuiltInProxyStore
import com.promenar.infinity.data.security.SecretCatalog
import com.promenar.infinity.data.security.SecretId
import com.promenar.infinity.data.security.SecretStore
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class BuiltInProxyBackupBridgeTest {
    private class MemoryStore : SecretStore {
        private val entries = mutableMapOf<SecretId, ByteArray>()
        var interruptRemoval = false
        var interruptAllRemovals = false
        override fun ids() = entries.keys.toSet()
        override fun contains(id: SecretId) = id in entries
        override fun get(id: SecretId) = entries[id]?.copyOf()
        override fun put(id: SecretId, value: ByteArray) { entries[id] = value.copyOf() }
        override fun remove(id: SecretId) {
            if (interruptAllRemovals || interruptRemoval && id == SecretCatalog.builtInProxyStorage(1)) {
                interruptAllRemovals = false
                interruptRemoval = false
                throw AssertionError("模拟提交元数据后中断")
            }
            entries.remove(id)
        }
    }

    @Test
    fun `proxy rolls back across store recreation and supports empty replacement`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val prefs = context.getSharedPreferences("proxy-test", 0)
        val proxySecrets = MemoryStore()
        val staging = MemoryStore()
        val live = MemoryStore()
        val key = SecretCatalog.builtInProxyBackupSnapshot
        fun adapter(store: BuiltInProxyStore) = AndroidTransactionalBackupSecretStore(
            live, staging, context.getSharedPreferences("proxy-tx-test", 0), BuiltInProxyBackupBridge { store },
        )
        val source = BuiltInProxyStore(context.getSharedPreferences("proxy-source-test", 0), MemoryStore())
        assertNull(BuiltInProxyBackupBridge { source }.snapshot())
        val subscription = source.addSubscription("测试订阅", "https://example.org/sub")
        source.setAdvancedYaml("proxies: []", emptyList())
        source.setEnabled(true)
        val after = adapter(source).snapshot(setOf(key), 1024 * 1024)

        val original = BuiltInProxyStore(prefs, proxySecrets)
        original.addSubscription("原订阅", "https://example.org/old")
        val before = adapter(original).snapshotForRestore(setOf(key), 1024 * 1024)
        adapter(original).prepare("proxy-tx", before, after)
        proxySecrets.interruptRemoval = true
        assertThrows(AssertionError::class.java) { runBlocking { adapter(original).commitPrepared("proxy-tx") } }

        val reopened = BuiltInProxyStore(prefs, proxySecrets)
        assertEquals("https://example.org/sub", reopened.readSubscriptionUrl(subscription.id))
        assertEquals("proxies: []", reopened.readAdvancedYaml())
        assertTrue(reopened.settings.value.enabled)
        adapter(reopened).rollbackPrepared("proxy-tx")
        adapter(reopened).finalizePrepared("proxy-tx")
        assertEquals("原订阅", reopened.settings.value.subscriptions.single().name)
        assertFalse(reopened.settings.value.enabled)

        adapter(reopened).prepare("proxy-empty", before, emptyMap())
        adapter(reopened).commitPrepared("proxy-empty")
        assertNull(prefs.getString(BuiltInProxyStore.KEY_METADATA, null))
        assertTrue(proxySecrets.ids().isEmpty())
        assertTrue(live.ids().isEmpty())
        (before.values + after.values).forEach { it.fill(0) }
    }
    @Test
    fun `终结清理中断后仍禁止回滚且能够重试清理`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val live = MemoryStore()
        val staging = MemoryStore()
        val prefs = context.getSharedPreferences("proxy-finalize-test", 0)
        fun adapter() = AndroidTransactionalBackupSecretStore(live, staging, prefs)
        val id = SecretCatalog.tavilyApiKey
        adapter().prepare("finalize", mapOf(id to byteArrayOf(1)), mapOf(id to byteArrayOf(2)))
        adapter().commitPrepared("finalize")
        staging.interruptAllRemovals = true
        assertThrows(AssertionError::class.java) { runBlocking { adapter().finalizePrepared("finalize") } }
        assertThrows(BackupValidationException::class.java) { runBlocking { adapter().rollbackPrepared("finalize") } }
        adapter().finalizePrepared("finalize")
        assertTrue(staging.ids().isEmpty())
        assertArrayEquals(byteArrayOf(2), live.get(id))
    }

    @Test
    fun `磁盘提交失败后仍保留回滚暂存并重新持久化终结状态`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val metadata = context.getSharedPreferences("proxy-finalize-write-failure", 0)
        var failNextFinalize = true
        val prefs = object : SharedPreferences by metadata {
            override fun edit(): SharedPreferences.Editor {
                val real = metadata.edit()
                return object : SharedPreferences.Editor by real {
                    private var finalizing = false
                    override fun putString(key: String?, value: String?): SharedPreferences.Editor {
                        finalizing = value?.contains("FINALIZED_COMMIT") == true
                        real.putString(key, value)
                        return this
                    }
                    override fun commit(): Boolean {
                        if (finalizing && failNextFinalize) {
                            failNextFinalize = false
                            real.apply()
                            return false
                        }
                        return real.commit()
                    }
                }
            }
        }
        val live = MemoryStore()
        val staging = MemoryStore()
        val store = AndroidTransactionalBackupSecretStore(live, staging, prefs)
        val id = SecretCatalog.tavilyApiKey
        store.prepare("finalize-write", mapOf(id to byteArrayOf(1)), mapOf(id to byteArrayOf(2)))
        store.commitPrepared("finalize-write")
        assertThrows(BackupValidationException::class.java) { runBlocking { store.finalizePrepared("finalize-write") } }
        assertEquals(2, staging.ids().size)
        assertTrue(metadata.getString("tx:finalize-write", null)!!.contains("COMMITTED"))
        store.finalizePrepared("finalize-write")
        assertTrue(staging.ids().isEmpty())
        assertArrayEquals(byteArrayOf(2), live.get(id))
    }

}
