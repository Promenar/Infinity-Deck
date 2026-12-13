package com.promenar.infinity.ui.ssh

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import com.promenar.infinity.InfinityApplication

@Composable
internal actual fun rememberSshTerminalEnvironment(): SshTerminalEnvironment? {
    val app = LocalContext.current.applicationContext as InfinityApplication
    return remember(app) {
        SshTerminalEnvironment(
            hostStore = app.sshHostStore,
            runtime = app.sshRuntime,
            toolLiveOutputStore = app.toolLiveOutputStore,
        )
    }
}

@Composable
internal actual fun SshPlatformShellPane(
    buffer: PlatformSshTerminalBuffer,
    enabled: Boolean,
    scrollToBottomSignal: Int,
    keyboardToggleSignal: Int,
    keyboardVisible: Boolean,
    onInput: (text: String, control: Boolean, alt: Boolean) -> Unit,
    onRawInput: (String) -> Unit,
    onGridChanged: (TerminalGrid) -> Unit,
    onAtBottomChanged: (Boolean) -> Unit,
    modifier: Modifier,
) {
    var terminalView by remember { mutableStateOf<SshTerminalView?>(null) }

    DisposableEffect(Unit) {
        onDispose {
            terminalView?.detach()
            terminalView = null
        }
    }

    LaunchedEffect(scrollToBottomSignal) {
        if (scrollToBottomSignal > 0) terminalView?.scrollToLatest()
    }

    LaunchedEffect(keyboardToggleSignal) {
        if (keyboardToggleSignal > 0) {
            if (keyboardVisible) terminalView?.hideKeyboard() else terminalView?.showKeyboard()
        }
    }

    AndroidView(
        factory = { context -> SshTerminalView(context).also { terminalView = it } },
        update = { view ->
            view.isEnabled = enabled
            view.onInput = onInput
            view.onGridChanged = onGridChanged
            view.onAtBottomChanged = onAtBottomChanged
            view.attach(buffer)
        },
        modifier = modifier,
    )
}

internal actual fun copySshTerminalBufferText(buffer: PlatformSshTerminalBuffer): String? =
    buffer.emulator.screen.transcriptText
