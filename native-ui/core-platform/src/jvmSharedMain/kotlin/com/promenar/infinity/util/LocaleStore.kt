package com.promenar.infinity.util

import com.promenar.infinity.platform.KeyValueStore
import com.promenar.infinity.platform.KeyValueStoreFactory
import com.promenar.infinity.platform.PlatformLocaleController
import com.promenar.infinity.platform.validatedLanguageTag

/** 桌面与 Android 读写同一偏好键。 */
class LocaleStore(
    private val preferences: KeyValueStore,
    private val fallback: String = "system",
    private val supported: Set<String>? = null,
) {
    constructor(
        stores: KeyValueStoreFactory,
        fallback: String = "system",
        supported: Set<String>? = null,
    ) : this(stores.open(PREFERENCES_NAME), fallback, supported)

    fun read(): String = normalize(preferences.getString(KEY_LANGUAGE, fallback)) ?: fallback

    fun persist(code: String): Boolean {
        val tag = normalize(code) ?: return false
        return preferences.edit().putString(KEY_LANGUAGE, tag).commit()
    }

    fun apply(code: String, controller: PlatformLocaleController): Boolean {
        val tag = normalize(code) ?: return false
        controller.applyLanguage(tag)
        return true
    }

    private fun normalize(code: String?): String? {
        if (code == null || supported?.contains(code) == false) return null
        return runCatching { validatedLanguageTag(code) }.getOrNull()
    }

    companion object {
        const val PREFERENCES_NAME = "infinity_settings"
        const val KEY_LANGUAGE = "language"
    }
}
