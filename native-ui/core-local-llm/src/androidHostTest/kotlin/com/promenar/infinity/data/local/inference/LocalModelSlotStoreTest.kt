package com.promenar.infinity.data.local.inference

import android.content.SharedPreferences
import com.google.common.truth.Truth.assertThat
import java.io.File
import org.junit.Test

class LocalModelSlotStoreTest {
    private fun fakePrefs(initial: Map<String, Any?> = emptyMap()): SharedPreferences {
        val data = initial.toMutableMap()
        return object : SharedPreferences {
            override fun getAll(): MutableMap<String, *> = data.toMutableMap()
            override fun getString(key: String?, defValue: String?): String? = data[key] as? String ?: defValue
            override fun getStringSet(key: String?, defValues: MutableSet<String>?): MutableSet<String>? = defValues
            override fun getInt(key: String?, defValue: Int): Int = data[key] as? Int ?: defValue
            override fun getLong(key: String?, defValue: Long): Long = data[key] as? Long ?: defValue
            override fun getFloat(key: String?, defValue: Float): Float = data[key] as? Float ?: defValue
            override fun getBoolean(key: String?, defValue: Boolean): Boolean = data[key] as? Boolean ?: defValue
            override fun contains(key: String?): Boolean = data.containsKey(key)
            override fun registerOnSharedPreferenceChangeListener(listener: SharedPreferences.OnSharedPreferenceChangeListener?) = Unit
            override fun unregisterOnSharedPreferenceChangeListener(listener: SharedPreferences.OnSharedPreferenceChangeListener?) = Unit
            override fun edit(): SharedPreferences.Editor = object : SharedPreferences.Editor {
                private val pending = mutableMapOf<String, Any?>()
                private val removed = mutableSetOf<String>()
                private var cleared = false

                override fun putString(key: String, value: String?): SharedPreferences.Editor = apply { pending[key] = value }
                override fun putStringSet(key: String, values: MutableSet<String>?): SharedPreferences.Editor = apply { pending[key] = values }
                override fun putInt(key: String, value: Int): SharedPreferences.Editor = apply { pending[key] = value }
                override fun putLong(key: String, value: Long): SharedPreferences.Editor = apply { pending[key] = value }
                override fun putFloat(key: String, value: Float): SharedPreferences.Editor = apply { pending[key] = value }
                override fun putBoolean(key: String, value: Boolean): SharedPreferences.Editor = apply { pending[key] = value }
                override fun remove(key: String): SharedPreferences.Editor = apply { removed += key }
                override fun clear(): SharedPreferences.Editor = apply { cleared = true }
                override fun commit(): Boolean {
                    apply()
                    return true
                }

                override fun apply() {
                    if (cleared) data.clear()
                    removed.forEach { data.remove(it) }
                    pending.forEach { (k, v) -> if (v == null) data.remove(k) else data[k] = v }
                }
            }
        }
    }

    @Test
    fun `未保存空闲卸载时采用对应平台默认值`() {
        val store = LocalModelSlotStore(fakePrefs())

        assertThat(LocalIdleUnloadTimeout.defaultFor(isDesktop = true))
            .isEqualTo(LocalIdleUnloadTimeout.MINUTES_15)
        assertThat(LocalIdleUnloadTimeout.defaultFor(isDesktop = false))
            .isEqualTo(LocalIdleUnloadTimeout.MINUTES_5)
        assertThat(store.readIdleUnloadTimeout(LocalIdleUnloadTimeout.DEFAULT_DESKTOP))
            .isEqualTo(LocalIdleUnloadTimeout.MINUTES_15)
        assertThat(store.readIdleUnloadTimeout(LocalIdleUnloadTimeout.DEFAULT_ANDROID))
            .isEqualTo(LocalIdleUnloadTimeout.MINUTES_5)
    }

    @Test
    fun `空闲卸载预设以整数分钟保存且零表示常驻`() {
        val settings = fakePrefs()
        val store = LocalModelSlotStore(settings)
        val expectedMinutes = mapOf(
            LocalIdleUnloadTimeout.MINUTES_5 to 5,
            LocalIdleUnloadTimeout.MINUTES_15 to 15,
            LocalIdleUnloadTimeout.MINUTES_30 to 30,
            LocalIdleUnloadTimeout.MINUTES_60 to 60,
            LocalIdleUnloadTimeout.NEVER to 0,
        )

        assertThat(LocalIdleUnloadTimeout.entries).containsExactlyElementsIn(expectedMinutes.keys)
        expectedMinutes.forEach { (timeout, minutes) ->
            store.writeIdleUnloadTimeout(timeout)
            assertThat(settings.getInt(LocalModelSlotStore.KEY_LOCAL_IDLE_UNLOAD_MINUTES, -1))
                .isEqualTo(minutes)
            assertThat(store.readIdleUnloadTimeout(LocalIdleUnloadTimeout.DEFAULT_DESKTOP)).isEqualTo(timeout)
            assertThat(store.readIdleUnloadTimeout(LocalIdleUnloadTimeout.DEFAULT_ANDROID)).isEqualTo(timeout)
            assertThat(timeout.timeoutMillis).isEqualTo(if (minutes > 0) minutes * 60_000L else null)
        }
    }

    @Test
    fun `无效的空闲卸载分钟数回退到传入的默认值`() {
        listOf(-1, 1, 10, 61, Int.MAX_VALUE).forEach { minutes ->
            val store = LocalModelSlotStore(fakePrefs(mapOf(LocalModelSlotStore.KEY_LOCAL_IDLE_UNLOAD_MINUTES to minutes)))
            assertThat(store.readIdleUnloadTimeout(LocalIdleUnloadTimeout.DEFAULT_DESKTOP))
                .isEqualTo(LocalIdleUnloadTimeout.DEFAULT_DESKTOP)
            assertThat(store.readIdleUnloadTimeout(LocalIdleUnloadTimeout.DEFAULT_ANDROID))
                .isEqualTo(LocalIdleUnloadTimeout.DEFAULT_ANDROID)
        }
    }

    @Test
    fun `保存与读取三个槽位时保持默认关闭自动加载`() {
        val settings = fakePrefs()
        val legacy = fakePrefs()
        val store = LocalModelSlotStore(settings, legacy)

        store.saveSlotPath(SlotType.MAIN, "/models/qwen.gguf")
        store.saveSlotPath(SlotType.EMBEDDING, "/models/bge-m3.gguf")
        store.saveSlotPath(SlotType.RERANK, "/models/bge-reranker.gguf")

        assertThat(settings.contains(LocalModelSlotStore.KEY_LOCAL_AUTO_LOAD)).isFalse()
        assertThat(store.readAutoLoadOnStartup()).isFalse()
        assertThat(store.readAllSlotPaths()).containsExactly(
            SlotType.MAIN, "/models/qwen.gguf",
            SlotType.EMBEDDING, "/models/bge-m3.gguf",
            SlotType.RERANK, "/models/bge-reranker.gguf",
        )
    }

    @Test
    fun `卸载槽位与删除文件时同步清理对应持久化记录`() {
        val settings = fakePrefs(mapOf(LocalModelSlotStore.KEY_LOCAL_AUTO_LOAD to true))
        val legacy = fakePrefs(mapOf(LocalModelSlotStore.KEY_MAIN_MODEL to "/models/legacy.gguf"))
        val store = LocalModelSlotStore(settings, legacy)

        assertThat(store.readSlotPath(SlotType.MAIN)).isEqualTo("/models/legacy.gguf")
        store.writeAutoLoadOnStartup(true)
        store.clearSlot(SlotType.MAIN)
        assertThat(store.readSlotPath(SlotType.MAIN)).isNull()
        assertThat(legacy.contains(LocalModelSlotStore.KEY_MAIN_MODEL)).isFalse()

        store.saveSlotPath(SlotType.EMBEDDING, "/models/shared.gguf")
        store.saveSlotPath(SlotType.RERANK, "/models/rerank.gguf")
        store.clearModelPath("/models/shared.gguf")
        assertThat(store.readSlotPath(SlotType.EMBEDDING)).isNull()
        assertThat(store.readSlotPath(SlotType.RERANK)).isEqualTo("/models/rerank.gguf")
        assertThat(settings.getBoolean(LocalModelSlotStore.KEY_LOCAL_AUTO_LOAD, false)).isTrue()

        store.clearSlot(SlotType.RERANK)
        assertThat(settings.getBoolean(LocalModelSlotStore.KEY_LOCAL_AUTO_LOAD, false)).isTrue()
        assertThat(store.readAutoLoadOnStartup()).isTrue()
    }

    @Test
    fun `重启恢复按总开关与固定版本及文件存在性解析待加载槽位`() {
        val settings = fakePrefs()
        val store = LocalModelSlotStore(settings)
        store.saveSlotPath(SlotType.MAIN, "/models/main.gguf")
        store.saveSlotPath(SlotType.EMBEDDING, "/models/embed.gguf")
        store.saveSlotPath(SlotType.RERANK, "/models/missing.gguf")

        assertThat(store.readRestorableSlotPaths(true, "/models/pinned.gguf")).isEmpty()
        store.writeAutoLoadOnStartup(true)
        assertThat(store.readRestorableSlotPaths(localModelsEnabled = false)).isEmpty()
        assertThat(store.readRestorableSlotPaths(true, autoLoadOnStartup = false)).isEmpty()

        val existing = setOf("/models/pinned.gguf", "/models/embed.gguf")
        assertThat(
            store.readRestorableSlotPaths(
                localModelsEnabled = true,
                pinnedMainPath = "/models/pinned.gguf",
                fileExists = { File(it).path in existing },
            ),
        ).containsExactly(
            SlotType.MAIN, "/models/pinned.gguf",
            SlotType.EMBEDDING, "/models/embed.gguf",
        )
    }
}
