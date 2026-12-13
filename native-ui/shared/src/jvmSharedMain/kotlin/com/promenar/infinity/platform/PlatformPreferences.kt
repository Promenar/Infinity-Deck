package com.promenar.infinity.platform

import androidx.compose.runtime.staticCompositionLocalOf
import kotlinx.coroutines.flow.Flow

/** 仅保存普通偏好；凭据继续通过既有 SecretStore 注入。 */
interface KeyValueStore {
    val name: String
    fun getString(key: String, defaultValue: String? = null): String?
    fun getInt(key: String, defaultValue: Int = 0): Int
    fun getLong(key: String, defaultValue: Long = 0L): Long
    fun getFloat(key: String, defaultValue: Float = 0f): Float
    fun getBoolean(key: String, defaultValue: Boolean = false): Boolean
    fun getStringSet(key: String, defaultValue: Set<String>? = null): Set<String>?
    fun contains(key: String): Boolean
    fun all(): Map<String, Any?>
    fun edit(): KeyValueEditor
    fun edit(commit: Boolean = false, block: KeyValueEditor.() -> Unit) {
        val editor = edit().apply(block)
        if (commit) check(editor.commit()) { "偏好写入失败" } else editor.apply()
    }
    /** 收集期间广播变更；clear 发射 null，调用方随后重读所需键。 */
    fun observeKeys(): Flow<String?>
}

interface KeyValueEditor {
    fun putString(key: String, value: String?): KeyValueEditor
    fun putInt(key: String, value: Int): KeyValueEditor
    fun putLong(key: String, value: Long): KeyValueEditor
    fun putFloat(key: String, value: Float): KeyValueEditor
    fun putBoolean(key: String, value: Boolean): KeyValueEditor
    fun putStringSet(key: String, value: Set<String>?): KeyValueEditor
    fun remove(key: String): KeyValueEditor
    fun clear(): KeyValueEditor
    fun apply()
    fun commit(): Boolean
}

interface KeyValueStoreFactory { fun open(name: String): KeyValueStore }
val LocalKeyValueStoreFactory = staticCompositionLocalOf<KeyValueStoreFactory> {
    error("尚未提供平台偏好工厂")
}
