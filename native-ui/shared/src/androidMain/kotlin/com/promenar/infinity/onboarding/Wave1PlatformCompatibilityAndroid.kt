package com.promenar.infinity.platform

import android.app.Application
import android.content.Context
import android.content.SharedPreferences
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.promenar.infinity.InfinityApplication
import com.promenar.infinity.data.security.AndroidKeystoreSecretStore
import com.promenar.infinity.data.security.SecretStore
import com.promenar.infinity.ui.settings.TokenUsageViewModel
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.callbackFlow

actual typealias LegacyContext = Context
actual typealias LegacyApplication = Application
actual typealias LegacyPreferences = SharedPreferences
actual typealias LegacyImageUri = android.net.Uri

internal actual fun legacyPreferences(context: LegacyContext): KeyValueStoreFactory =
    AndroidKeyValueStoreFactory(context)

internal actual fun legacyPreferences(application: LegacyApplication): KeyValueStoreFactory =
    AndroidKeyValueStoreFactory(application)

internal actual fun legacyPaths(application: LegacyApplication): PlatformPaths = AndroidPlatformPaths(application)

internal actual fun legacySecrets(application: LegacyApplication): SecretStore = AndroidKeystoreSecretStore(application)

internal actual fun legacyTokenUsageFactory(application: LegacyApplication): ViewModelProvider.Factory =
    object : ViewModelProvider.Factory {
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            val app = application as InfinityApplication
            return modelClass.cast(TokenUsageViewModel(app.tokenStatsRepository, app.mediaUsageRepository, app.providerManager))
        }
    }

internal actual fun LegacyPreferences.asKeyValueStore(name: String): KeyValueStore =
    LegacyPreferenceAdapter(name, this)

/** 保留由调用方直接传入的偏好实例，包括 Android 宿主测试使用的替身。 */
private class LegacyPreferenceAdapter(
    override val name: String,
    private val prefs: SharedPreferences,
) : KeyValueStore {
    override fun getString(key: String, defaultValue: String?) = prefs.getString(key, defaultValue)
    override fun getInt(key: String, defaultValue: Int) = prefs.getInt(key, defaultValue)
    override fun getLong(key: String, defaultValue: Long) = prefs.getLong(key, defaultValue)
    override fun getFloat(key: String, defaultValue: Float) = prefs.getFloat(key, defaultValue)
    override fun getBoolean(key: String, defaultValue: Boolean) = prefs.getBoolean(key, defaultValue)
    override fun getStringSet(key: String, defaultValue: Set<String>?) = prefs.getStringSet(key, defaultValue)?.toSet()
    override fun contains(key: String) = prefs.contains(key)
    override fun all(): Map<String, Any?> = prefs.all.orEmpty()
    override fun observeKeys() = callbackFlow {
        val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, key -> trySend(key) }
        prefs.registerOnSharedPreferenceChangeListener(listener)
        awaitClose { prefs.unregisterOnSharedPreferenceChangeListener(listener) }
    }

    override fun edit(): KeyValueEditor {
        val editor = prefs.edit()
        return object : KeyValueEditor {
            override fun putString(key: String, value: String?) = apply { editor.putString(key, value) }
            override fun putInt(key: String, value: Int) = apply { editor.putInt(key, value) }
            override fun putLong(key: String, value: Long) = apply { editor.putLong(key, value) }
            override fun putFloat(key: String, value: Float) = apply { editor.putFloat(key, value) }
            override fun putBoolean(key: String, value: Boolean) = apply { editor.putBoolean(key, value) }
            override fun putStringSet(key: String, value: Set<String>?) = apply { editor.putStringSet(key, value) }
            override fun remove(key: String) = apply { editor.remove(key) }
            override fun clear() = apply { editor.clear() }
            override fun apply() = editor.apply()
            override fun commit() = editor.commit()
        }
    }
}
