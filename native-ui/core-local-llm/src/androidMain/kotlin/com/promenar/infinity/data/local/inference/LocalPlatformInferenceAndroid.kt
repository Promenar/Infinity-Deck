package com.promenar.infinity.data.local.inference

import android.app.ActivityManager
import android.content.Context
import android.content.SharedPreferences
import com.promenar.infinity.platform.AndroidKeyValueStoreFactory
import com.promenar.infinity.platform.KeyValueEditor
import com.promenar.infinity.platform.KeyValueStore
import com.promenar.infinity.platform.safeApplicationContext
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow

actual object LocalNativeLibraryLoader {
    actual fun load() {
        System.loadLibrary("infinity_llama")
    }
}

actual object LocalHardwareProfile {
    actual fun current(): LocalHardwareSnapshot = LocalHardwareSnapshot(
        supportsGpuOffload = GpuDetector.supportsVulkan(),
        gpuLabel = if (GpuDetector.supportsVulkan()) "Vulkan GPU" else null,
        recommendedThreads = GpuDetector.recommendedThreadCount(),
        defaultContextSize = 8192,
        isDesktop = false,
    )
}

private const val RAM_12G_THRESHOLD_BYTES = 10_500_000_000L
private const val RAM_8G_THRESHOLD_BYTES = 7_000_000_000L

/** 读取 Android 设备总内存与当前低内存状态，零录音业务层耦合。 */
fun readAndroidTotalRamBytes(context: Context, fallbackBytes: Long = RAM_8G_THRESHOLD_BYTES): Long =
    runCatching {
        val memoryInfo = ActivityManager.MemoryInfo()
        val am = context.safeApplicationContext().getSystemService(ActivityManager::class.java)
        am?.getMemoryInfo(memoryInfo)
        memoryInfo.totalMem.takeIf { it > 0L } ?: fallbackBytes
    }.getOrDefault(fallbackBytes)

/** 按 Android 设备物理内存与低内存水位推荐主槽默认上下文窗口。 */
fun recommendedAndroidLocalContextSize(context: Context): Int = try {
    val memoryInfo = ActivityManager.MemoryInfo()
    val am = context.safeApplicationContext().getSystemService(ActivityManager::class.java)
    if (am == null) {
        8_192
    } else {
        am.getMemoryInfo(memoryInfo)
        when {
            memoryInfo.lowMemory -> 4_096
            memoryInfo.totalMem >= RAM_12G_THRESHOLD_BYTES -> 16_384
            memoryInfo.totalMem >= RAM_8G_THRESHOLD_BYTES -> 8_192
            memoryInfo.totalMem > 0L -> 4_096
            else -> 8_192
        }
    }
} catch (_: Throwable) {
    8_192
}

fun LocalModelSlotStore(context: Context): LocalModelSlotStore {
    val factory = AndroidKeyValueStoreFactory(context)
    return LocalModelSlotStore(
        settingsStore = factory.open("infinity_settings"),
        legacyProviderStore = factory.open("infinity_provider"),
    )
}

fun LocalModelSlotStore(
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
