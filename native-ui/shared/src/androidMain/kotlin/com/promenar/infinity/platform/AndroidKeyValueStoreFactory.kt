package com.promenar.infinity.platform

import android.app.Application
import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow

/**
 * 安全获取应用级 Context：
 * - `Application.attachBaseContext()` 早期阶段 `base.applicationContext` 为 null，此时回退为原 Context；
 * - 若入参本身已是 `Application`（含单测替身），直接复用，避免多余的 `getApplicationContext()` 调用。
 */
internal fun Context.safeApplicationContext(): Context =
    if (this is Application) this else runCatching { applicationContext }.getOrNull() ?: this

class AndroidKeyValueStoreFactory(context: Context) : KeyValueStoreFactory {
    private val context = context.safeApplicationContext()
    private val stores = mutableMapOf<String, KeyValueStore>()
    override fun open(name: String): KeyValueStore = synchronized(stores) {
        require(name.isNotBlank()) { "偏好名称不能为空" }
        stores.getOrPut(name) { AndroidKeyValueStore(name, context.getSharedPreferences(name, Context.MODE_PRIVATE)) }
    }
}

private class AndroidKeyValueStore(override val name: String, private val prefs: SharedPreferences) : KeyValueStore {
    override fun getString(key: String, defaultValue: String?) = prefs.getString(key, defaultValue)
    override fun getInt(key: String, defaultValue: Int) = prefs.getInt(key, defaultValue)
    override fun getLong(key: String, defaultValue: Long) = prefs.getLong(key, defaultValue)
    override fun getFloat(key: String, defaultValue: Float) = prefs.getFloat(key, defaultValue)
    override fun getBoolean(key: String, defaultValue: Boolean) = prefs.getBoolean(key, defaultValue)
    override fun getStringSet(key: String, defaultValue: Set<String>?) = prefs.getStringSet(key, defaultValue)?.toSet()
    override fun contains(key: String) = prefs.contains(key)
    override fun all(): Map<String, Any?> = prefs.all.mapValues { (_, value) -> if (value is Set<*>) value.toSet() else value }
    override fun edit(): KeyValueEditor = AndroidKeyValueEditor(prefs.edit())
    override fun observeKeys(): Flow<String?> = callbackFlow {
        // awaitClose 捕获监听器，保证 SharedPreferences 的弱引用在订阅期间有效。
        val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, key -> trySend(key) }
        prefs.registerOnSharedPreferenceChangeListener(listener)
        awaitClose { prefs.unregisterOnSharedPreferenceChangeListener(listener) }
    }
}

private class AndroidKeyValueEditor(private val editor: SharedPreferences.Editor) : KeyValueEditor {
    override fun putString(key: String, value: String?) = apply { editor.putString(key, value) }
    override fun putInt(key: String, value: Int) = apply { editor.putInt(key, value) }
    override fun putLong(key: String, value: Long) = apply { editor.putLong(key, value) }
    override fun putFloat(key: String, value: Float) = apply { editor.putFloat(key, value) }
    override fun putBoolean(key: String, value: Boolean) = apply { editor.putBoolean(key, value) }
    override fun putStringSet(key: String, value: Set<String>?) = apply { editor.putStringSet(key, value?.toSet()) }
    override fun remove(key: String) = apply { editor.remove(key) }
    override fun clear() = apply { editor.clear() }
    override fun apply() = editor.apply()
    override fun commit() = editor.commit()
}
