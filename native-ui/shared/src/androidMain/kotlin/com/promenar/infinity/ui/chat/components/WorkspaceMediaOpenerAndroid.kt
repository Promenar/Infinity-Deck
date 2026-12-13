package com.promenar.infinity.ui.chat.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import com.promenar.infinity.InfinityApplication
import com.promenar.infinity.ui.media.WorkspaceMediaEnvironment

@Composable
internal actual fun rememberFallbackWorkspaceMediaEnvironment(sessionId: String?): WorkspaceMediaEnvironment? {
    val context = LocalContext.current
    return remember(sessionId, context) {
        val application = context.applicationContext as? InfinityApplication
        if (sessionId == null || application == null) null
        else WorkspaceMediaEnvironment(sessionId, application.workspaceMediaResolver)
    }
}
