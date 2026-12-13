package com.promenar.infinity.ui.chat

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalInspectionMode
import com.promenar.infinity.desktop.DesktopAppPaths
import com.promenar.infinity.platform.DesktopKeyValueStoreFactory
import com.promenar.infinity.platform.KeyValueStore
import java.io.File

internal actual fun defaultInspectorTouchLockAvailable(): Boolean = false

@Composable
internal actual fun DefaultInspectorTouchLockButton(onLock: () -> Unit) = Unit

@Composable
internal actual fun DefaultInspectorTerminalTab(
    workspaceDir: File?,
    workspaceLabel: String?,
    modifier: Modifier,
) {
    DesktopInspectorTerminalTab(
        workspaceDir = workspaceDir,
        workspaceLabel = workspaceLabel,
        modifier = modifier,
    )
}

@Composable
internal actual fun rememberInspectorStripLiftStore(sandboxed: Boolean): KeyValueStore? {
    val override = LocalInspectorStripLiftStore.current
    if (sandboxed || LocalInspectionMode.current) return null
    if (override != null) return override
    return remember {
        val prefsDir = DesktopAppPaths.default().dataDir.resolve("preferences")
        DesktopKeyValueStoreFactory(prefsDir).open(ChatInspectorPreferenceStore.PREFS_NAME)
    }
}
