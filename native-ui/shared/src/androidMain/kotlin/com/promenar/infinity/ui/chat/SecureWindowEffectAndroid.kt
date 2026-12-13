package com.promenar.infinity.ui.chat

import android.view.Window
import android.view.WindowManager
import androidx.activity.compose.LocalActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect

private val secureWindows = SecureWindowCounter<Window>()

@Composable
internal actual fun PlatformSecureWindowEffect(active: Boolean) {
    val window = LocalActivity.current?.window ?: return
    DisposableEffect(window, active) {
        if (!active) return@DisposableEffect onDispose { }
        val set: (Boolean) -> Unit = { secure ->
            if (secure) window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
            else window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
        }
        secureWindows.acquire(window, { window.attributes.flags and WindowManager.LayoutParams.FLAG_SECURE != 0 }, set)
        onDispose { secureWindows.release(window, set) }
    }
}
