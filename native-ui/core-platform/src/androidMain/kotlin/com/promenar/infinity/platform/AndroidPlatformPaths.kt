package com.promenar.infinity.platform

import android.content.Context

/**
 * Android 应用私有目录映射。
 *
 * [recordingSubdirectory] 为 `filesDir` 下的录音会话子目录名；默认值与 Infinity Deck 已发布的
 * `recording-sessions` 目录保持一致，保证无参构造行为不变。独立应用可传入自己的子目录名。
 */
class AndroidPlatformPaths(
    context: Context,
    private val recordingSubdirectory: String = DEFAULT_RECORDING_SUBDIRECTORY,
) : PlatformPaths {
    init {
        require(
            recordingSubdirectory.isNotBlank() &&
                '/' !in recordingSubdirectory &&
                '\\' !in recordingSubdirectory &&
                recordingSubdirectory != "." &&
                recordingSubdirectory != "..",
        ) { "录音子目录必须是单级相对目录名" }
    }

    private val context = context.safeApplicationContext()
    override val dataDir get() = context.dataDir
    override val cacheDir get() = context.cacheDir
    override val filesDir get() = context.filesDir
    override val noBackupFilesDir get() = context.noBackupFilesDir
    override val workspacesDir get() = filesDir.resolve("workspaces")
    override val wallpapersDir get() = filesDir.resolve("wallpapers")
    override val recordingsDir get() = filesDir.resolve(recordingSubdirectory)
    override val avatarsDir get() = filesDir.resolve("avatars")
    override val tempDir get() = cacheDir.resolve("temp")
    override val prefsDir get() = dataDir.resolve("shared_prefs")

    companion object {
        /** 与 Deck `RecordingStorageNames.ANDROID_SESSIONS_DIRECTORY` 取值一致。 */
        const val DEFAULT_RECORDING_SUBDIRECTORY = "recording-sessions"
    }
}
