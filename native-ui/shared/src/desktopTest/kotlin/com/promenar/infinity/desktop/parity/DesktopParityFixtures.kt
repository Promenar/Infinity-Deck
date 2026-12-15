package com.promenar.infinity.desktop.parity

import com.promenar.infinity.desktop.DesktopAppPaths
import com.promenar.infinity.platform.DesktopKeyValueStoreFactory
import com.promenar.infinity.platform.DesktopPlatformPaths
import java.io.File

/** 保留应用图的冷启动路径，同时让临时夹具不监听局域网。 */
internal fun desktopParityPaths(directory: File): DesktopAppPaths {
    val paths = DesktopAppPaths.fromBaseDir(directory)
    val preferences = DesktopKeyValueStoreFactory(DesktopPlatformPaths(paths).prefsDir)
    check(preferences.open("realtime_sync").edit().putBoolean("enabled", false).commit())
    return paths
}
