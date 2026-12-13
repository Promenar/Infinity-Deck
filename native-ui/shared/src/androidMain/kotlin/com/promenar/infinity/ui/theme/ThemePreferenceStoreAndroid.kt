package com.promenar.infinity.ui.theme

import android.content.Context
import android.content.SharedPreferences
import com.promenar.infinity.platform.KeyValueEditor
import com.promenar.infinity.platform.KeyValueStore
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow

/** Android 兼容构造重载：直接绑定指定 [Context] 的 `infinity_settings` 偏好并同步响应外部 restore 变更。 */
fun ThemePreferenceStore(context: Context): ThemePreferenceStore =
    ThemePreferenceStore(context.getSharedPreferences(ThemePreferenceStore.PREFERENCES_NAME, Context.MODE_PRIVATE))

/** Android 兼容构造重载：直接绑定指定 [SharedPreferences] 实例并同步响应变更监听。 */
fun ThemePreferenceStore(preferences: SharedPreferences): ThemePreferenceStore {
    val store = ThemePreferenceStore(SharedPreferencesThemeKeyValueStore(preferences))
    val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
        store.onPreferenceKeyChanged(key)
    }
    store.attachPlatformListener(listener)
    preferences.registerOnSharedPreferenceChangeListener(listener)
    return store
}

private class SharedPreferencesThemeKeyValueStore(
    private val prefs: SharedPreferences,
) : KeyValueStore {
    override val name: String = ThemePreferenceStore.PREFERENCES_NAME
    override fun getString(key: String, defaultValue: String?): String? = prefs.getString(key, defaultValue)
    override fun getInt(key: String, defaultValue: Int): Int = prefs.getInt(key, defaultValue)
    override fun getLong(key: String, defaultValue: Long): Long = prefs.getLong(key, defaultValue)
    override fun getFloat(key: String, defaultValue: Float): Float = prefs.getFloat(key, defaultValue)
    override fun getBoolean(key: String, defaultValue: Boolean): Boolean = prefs.getBoolean(key, defaultValue)
    override fun getStringSet(key: String, defaultValue: Set<String>?): Set<String>? = prefs.getStringSet(key, defaultValue)?.toSet()
    override fun contains(key: String): Boolean = prefs.contains(key)
    override fun all(): Map<String, Any?> = prefs.all.mapValues { (_, v) -> if (v is Set<*>) v.toSet() else v }
    override fun edit(): KeyValueEditor = SharedPreferencesThemeKeyValueEditor(prefs.edit())
    override fun observeKeys(): Flow<String?> = callbackFlow {
        val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, key -> trySend(key) }
        prefs.registerOnSharedPreferenceChangeListener(listener)
        awaitClose { prefs.unregisterOnSharedPreferenceChangeListener(listener) }
    }
}

private class SharedPreferencesThemeKeyValueEditor(
    private val editor: SharedPreferences.Editor,
) : KeyValueEditor {
    override fun putString(key: String, value: String?): KeyValueEditor = apply { editor.putString(key, value) }
    override fun putInt(key: String, value: Int): KeyValueEditor = apply { editor.putInt(key, value) }
    override fun putLong(key: String, value: Long): KeyValueEditor = apply { editor.putLong(key, value) }
    override fun putFloat(key: String, value: Float): KeyValueEditor = apply { editor.putFloat(key, value) }
    override fun putBoolean(key: String, value: Boolean): KeyValueEditor = apply { editor.putBoolean(key, value) }
    override fun putStringSet(key: String, value: Set<String>?): KeyValueEditor = apply { editor.putStringSet(key, value?.toSet()) }
    override fun remove(key: String): KeyValueEditor = apply { editor.remove(key) }
    override fun clear(): KeyValueEditor = apply { editor.clear() }
    override fun apply() = editor.apply()
    override fun commit(): Boolean = editor.commit()
}
