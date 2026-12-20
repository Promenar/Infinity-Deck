package com.promenar.infinity.recording

import android.content.Context
import com.promenar.infinity.platform.AndroidKeyValueStoreFactory
import com.promenar.infinity.util.LocaleHelper
import java.io.File

// 先解析 Android 系统数据目录的符号链接，再由共享存储核验录音子目录与音频的实际路径。
fun Context.recordingSessionsDirectory(): File =
    File(filesDir.canonicalFile, RecordingStorageNames.ANDROID_SESSIONS_DIRECTORY)

private fun recordingRoot(context: Context) = context.recordingSessionsDirectory()

fun hasRecordingSessions(context: Context, ids: Collection<String>): Boolean =
    hasRecordingSessions(recordingRoot(context), ids)

fun RecordingStore(context: Context, beforeWrite: () -> Unit = {}): RecordingStore {
    val name = "recording_defaults"
    val prefs = AndroidKeyValueStoreFactory(context).open(name)
    return recordingStoreWithPreferences(recordingRoot(context), prefs, beforeWrite) {
        RecordingLanguage.fromLocale(LocaleHelper.getSavedLanguage(context))
    }
}
