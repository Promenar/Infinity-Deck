package com.promenar.infinity.platform

import com.promenar.infinity.desktop.DesktopAppPaths

/** 复用已发布桌面目录，构造时不触发磁盘副作用。 */
class DesktopPlatformPaths(private val paths: DesktopAppPaths) : PlatformPaths {
    override val dataDir get() = paths.dataDir
    override val cacheDir get() = paths.cachesDir
    override val filesDir get() = paths.dataDir
    override val noBackupFilesDir get() = paths.dataDir.resolve("no-backup")
    override val workspacesDir get() = paths.workspacesDir
    override val wallpapersDir get() = filesDir.resolve("wallpapers")
    override val recordingsDir get() = paths.recordingsDir
    override val avatarsDir get() = paths.portraitsDir
    override val tempDir get() = cacheDir.resolve("temp")
    override val prefsDir get() = filesDir.resolve("preferences")
}
