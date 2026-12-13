package com.promenar.infinity.recording

import android.content.Context
import com.promenar.infinity.platform.asKeyValueStore
import com.promenar.infinity.util.LocaleHelper
import java.io.File

// 先解析 Android 系统数据目录的符号链接，再由共享存储核验录音子目录与音频的实际路径。
private fun recordingRoot(context: Context) = File(context.filesDir.canonicalFile, "recording-sessions")

internal fun hasRecordingSessions(context: Context, ids: Collection<String>): Boolean =
    hasRecordingSessions(recordingRoot(context), ids)

internal fun RecordingStore(context: Context, beforeWrite: () -> Unit = {}): RecordingStore {
    val name = "recording_defaults"
    val prefs = context.getSharedPreferences(name, Context.MODE_PRIVATE).asKeyValueStore(name)
    return recordingStoreWithPreferences(recordingRoot(context), prefs, beforeWrite) {
        RecordingLanguage.fromLocale(LocaleHelper.getSavedLanguage(context))
    }
}
