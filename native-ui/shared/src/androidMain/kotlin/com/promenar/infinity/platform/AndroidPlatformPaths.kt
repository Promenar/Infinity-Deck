package com.promenar.infinity.platform

import android.content.Context
import com.promenar.infinity.recording.RecordingStorageNames

class AndroidPlatformPaths(context: Context) : PlatformPaths {
    private val context = context.safeApplicationContext()
    override val dataDir get() = context.dataDir
    override val cacheDir get() = context.cacheDir
    override val filesDir get() = context.filesDir
    override val noBackupFilesDir get() = context.noBackupFilesDir
    override val workspacesDir get() = filesDir.resolve("workspaces")
    override val wallpapersDir get() = filesDir.resolve("wallpapers")
    override val recordingsDir get() = filesDir.resolve(RecordingStorageNames.ANDROID_SESSIONS_DIRECTORY)
    override val avatarsDir get() = filesDir.resolve("avatars")
    override val tempDir get() = cacheDir.resolve("temp")
    override val prefsDir get() = dataDir.resolve("shared_prefs")
}
