package com.promenar.infinity.ui.chat

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import com.promenar.infinity.platform.KeyValueStore
import com.promenar.infinity.platform.asKeyValueStore
import java.io.File

internal actual fun defaultInspectorTouchLockAvailable(): Boolean = true

@Composable
internal actual fun DefaultInspectorTouchLockButton(onLock: () -> Unit) {
    TouchLockButton(onLock = onLock)
}

@Composable
internal actual fun DefaultInspectorTerminalTab(
    workspaceDir: File?,
    workspaceLabel: String?,
    modifier: Modifier,
) = Unit

@Composable
internal actual fun rememberInspectorStripLiftStore(sandboxed: Boolean): KeyValueStore? {
    val override = LocalInspectorStripLiftStore.current
    if (sandboxed) return null
    if (override != null) return override
    val context = LocalContext.current
    return remember(context) {
        context.applicationContext
            .getSharedPreferences(ChatInspectorPreferenceStore.PREFS_NAME, Context.MODE_PRIVATE)
            .asKeyValueStore(ChatInspectorPreferenceStore.PREFS_NAME)
    }
}
