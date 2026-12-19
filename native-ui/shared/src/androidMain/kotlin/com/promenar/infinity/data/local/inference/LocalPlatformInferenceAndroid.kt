package com.promenar.infinity.data.local.inference

import android.content.Context
import android.content.SharedPreferences
import com.promenar.infinity.platform.AndroidKeyValueStoreFactory
import com.promenar.infinity.platform.KeyValueEditor
import com.promenar.infinity.platform.KeyValueStore
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow

internal actual object LocalNativeLibraryLoader {
    actual fun load() {
        System.loadLibrary("infinity_llama")
    }
}

internal actual object LocalHardwareProfile {
    private val cached by lazy {
        val bytes = runCatching {
            java.io.File("/proc/meminfo").useLines { lines ->
                lines.first { it.startsWith("MemTotal:") }.split(Regex("""\s+"""))[1].toLong() * 1024L
            }
        }.getOrDefault(0L)
        val supportsVulkan = runCatching { GpuDetector.supportsVulkan() }.getOrDefault(false)
        LocalHardwareSnapshot(
            totalRamBytes = bytes,
            supportsGpuOffload = supportsVulkan,
            gpuLabel = if (supportsVulkan) "Vulkan GPU" else null,
            recommendedThreads = GpuDetector.recommendedThreadCount(),
            defaultContextSize = when {
                bytes >= 12L * 1_073_741_824L -> 16_384
                bytes >= 8L * 1_073_741_824L -> 8_192
                else -> 4_096
            },
            isDesktop = false,
        )
    }

    actual fun current(): LocalHardwareSnapshot = cached
}

internal fun LocalModelSlotStore(context: Context): LocalModelSlotStore {
    val factory = AndroidKeyValueStoreFactory(context)
    return LocalModelSlotStore(
        settingsStore = factory.open("infinity_settings"),
        legacyProviderStore = factory.open("infinity_provider"),
    )
}

internal fun LocalModelSlotStore(
    settingsPrefs: SharedPreferences,
    legacyProviderPrefs: SharedPreferences? = null,
): LocalModelSlotStore = LocalModelSlotStore(
    settingsStore = SharedPreferencesKeyValueAdapter("infinity_settings", settingsPrefs),
    legacyProviderStore = legacyProviderPrefs?.let { SharedPreferencesKeyValueAdapter("infinity_provider", it) },
)

private class SharedPreferencesKeyValueAdapter(
    override val name: String,
    private val prefs: SharedPreferences,
) : KeyValueStore {
    override fun getString(key: String, defaultValue: String?): String? = prefs.getString(key, defaultValue)
    override fun getInt(key: String, defaultValue: Int): Int = prefs.getInt(key, defaultValue)
    override fun getLong(key: String, defaultValue: Long): Long = prefs.getLong(key, defaultValue)
    override fun getFloat(key: String, defaultValue: Float): Float = prefs.getFloat(key, defaultValue)
    override fun getBoolean(key: String, defaultValue: Boolean): Boolean = prefs.getBoolean(key, defaultValue)
    override fun getStringSet(key: String, defaultValue: Set<String>?): Set<String>? = prefs.getStringSet(key, defaultValue)?.toSet()
    override fun contains(key: String): Boolean = prefs.contains(key)
    override fun all(): Map<String, Any?> = prefs.all.mapValues { (_, v) -> if (v is Set<*>) v.toSet() else v }
    override fun edit(): KeyValueEditor = object : KeyValueEditor {
        private val editor = prefs.edit()
        override fun putString(key: String, value: String?) = apply { editor.putString(key, value) }
        override fun putInt(key: String, value: Int) = apply { editor.putInt(key, value) }
        override fun putLong(key: String, value: Long) = apply { editor.putLong(key, value) }
        override fun putFloat(key: String, value: Float) = apply { editor.putFloat(key, value) }
        override fun putBoolean(key: String, value: Boolean) = apply { editor.putBoolean(key, value) }
        override fun putStringSet(key: String, value: Set<String>?) = apply { editor.putStringSet(key, value) }
        override fun remove(key: String) = apply { editor.remove(key) }
        override fun clear() = apply { editor.clear() }
        override fun apply() = editor.apply()
        override fun commit(): Boolean = editor.commit()
    }
    override fun observeKeys(): Flow<String?> = callbackFlow {
        val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, key -> trySend(key) }
        prefs.registerOnSharedPreferenceChangeListener(listener)
        awaitClose { prefs.unregisterOnSharedPreferenceChangeListener(listener) }
    }
}
