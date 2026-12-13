package com.promenar.infinity.recording

import android.content.Context
import com.promenar.infinity.util.LocaleHelper
import java.io.File
import java.util.UUID

// Android 的 filesDir 位于 /data/user/0 系统符号链接下；先取 filesDir 真实路径，录音子目录与音频文件仍按不跟随链接核验。
private fun recordingRoot(context: Context) = File(context.filesDir.canonicalFile, "recording-sessions")

/** 本机是否存有这些 id 中任一条录音；只读目录，不创建录音控制器。 */
internal fun hasRecordingSessions(context: Context, ids: Collection<String>): Boolean {
    val root = recordingRoot(context)
    return ids.any { id -> runCatching { UUID.fromString(id).toString() == id }.getOrDefault(false) && File(root, id).isDirectory }
}

internal fun RecordingStore(context: Context, beforeWrite: () -> Unit = {}): RecordingStore {
    val prefs = context.getSharedPreferences("recording_defaults", Context.MODE_PRIVATE)
    return RecordingStore(recordingRoot(context), beforeWrite, object : RecordingDefaults {
        override fun getString(key: String): String? = prefs.getString(key, null)
        override fun putString(key: String, value: String) { prefs.edit().putString(key, value).apply() }
        override fun getBoolean(key: String, fallback: Boolean): Boolean = prefs.getBoolean(key, fallback)
        override fun putBoolean(key: String, value: Boolean) { prefs.edit().putBoolean(key, value).apply() }
        override fun language(): RecordingLanguage = RecordingLanguage.fromLocale(LocaleHelper.getSavedLanguage(context))
    })
}
