package com.promenar.infinity.ui.renderer

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import com.promenar.infinity.desktop.DesktopAppPaths
import com.promenar.infinity.ui.common.legacyGeneratedImageRoots

@Composable
internal actual fun rememberPlatformLegacyGeneratedRoots(): List<String> = remember {
    legacyGeneratedImageRoots(runCatching { DesktopAppPaths.default().dataDir }.getOrNull())
}
