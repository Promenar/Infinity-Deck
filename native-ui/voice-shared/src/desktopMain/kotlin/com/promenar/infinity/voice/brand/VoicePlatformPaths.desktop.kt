package com.promenar.infinity.voice.brand

import com.promenar.infinity.desktop.DesktopAppPaths
import com.promenar.infinity.platform.DesktopPlatformPaths
import java.io.File

/**
 * 构建 Infinity Voice macOS Desktop 专属应用目录布局（默认 `InfinityVoice`，与 `InfinityDeck` 完全物理隔离）。
 */
public fun createVoiceDesktopAppPaths(
    appDirectoryName: String = VoiceStorageConventions.DESKTOP_APP_DIRECTORY_NAME,
    homeDir: File? = null,
): DesktopAppPaths = if (homeDir == null) {
    DesktopAppPaths.forAppDirectory(appDirectoryName)
} else {
    DesktopAppPaths.forAppDirectory(appDirectoryName, homeDir)
}

/**
 * 构建 Infinity Voice macOS Desktop 平台路径实例。
 */
public fun createVoiceDesktopPlatformPaths(
    appDirectoryName: String = VoiceStorageConventions.DESKTOP_APP_DIRECTORY_NAME,
    homeDir: File? = null,
): DesktopPlatformPaths = DesktopPlatformPaths(
    createVoiceDesktopAppPaths(appDirectoryName = appDirectoryName, homeDir = homeDir),
)
