package com.promenar.infinity.recording

import com.promenar.infinity.platform.KeyValueStore
import com.promenar.infinity.platform.PlatformPaths
import java.io.File
import java.util.UUID

internal fun hasRecordingSessions(root: File, ids: Collection<String>): Boolean =
    ids.any { id -> runCatching { UUID.fromString(id).toString() == id }.getOrDefault(false) && File(root, id).isDirectory }

internal fun RecordingStore(paths: PlatformPaths, preferences: KeyValueStore): RecordingStore =
    recordingStoreWithPreferences(paths.recordingsDir.canonicalFile, preferences)

internal fun recordingStoreWithPreferences(
    root: File,
    preferences: KeyValueStore,
    beforeWrite: () -> Unit = {},
    savedLanguage: () -> RecordingLanguage = { RecordingLanguage.fromLocale(java.util.Locale.getDefault().toLanguageTag()) },
): RecordingStore = RecordingStore(root, beforeWrite, object : RecordingDefaults {
    override fun getString(key: String): String? = preferences.getString(key)
    override fun putString(key: String, value: String) = preferences.edit { putString(key, value) }
    override fun getBoolean(key: String, fallback: Boolean): Boolean = preferences.getBoolean(key, fallback)
    override fun putBoolean(key: String, value: Boolean) = preferences.edit { putBoolean(key, value) }
    override fun language(): RecordingLanguage = savedLanguage()
})
