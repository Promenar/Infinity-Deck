package com.promenar.infinity.recording

import com.promenar.infinity.platform.KeyValueStore
import com.promenar.infinity.platform.PlatformPaths
import java.io.File
import java.util.UUID

internal object RecordingStorageNames {
    const val ANDROID_SESSIONS_DIRECTORY = "recording-sessions"
}

internal interface RecordingSessionIndex {
    fun hasSessions(ids: Collection<String>): Boolean
    fun hasAnySession(): Boolean
}

internal class FileRecordingSessionIndex(private val root: File) : RecordingSessionIndex {
    // 保留按 ID 查询的既有契约，合法 UUID 的目录即视为匹配。
    override fun hasSessions(ids: Collection<String>): Boolean =
        ids.any { id -> isSessionId(id) && File(root, id).isDirectory }

    // 全局查询需要存在实际会话文件，UUID 校验也会排除 .deleted-* 目录。
    override fun hasAnySession(): Boolean = root.listFiles().orEmpty().any { directory ->
        directory.isDirectory && isSessionId(directory.name) &&
            (directory.resolve("transcript.json").isFile ||
                directory.resolve("audio.wav").isFile ||
                directory.resolve("capture.json").isFile)
    }

    private fun isSessionId(id: String): Boolean =
        runCatching { UUID.fromString(id).toString() == id }.getOrDefault(false)
}

internal fun hasRecordingSessions(root: File, ids: Collection<String>): Boolean =
    FileRecordingSessionIndex(root).hasSessions(ids)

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
