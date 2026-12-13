package com.promenar.infinity.ui.chat

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import com.promenar.infinity.ui.chat.components.LocalAgentActivity

@Composable
internal actual fun rememberBackgroundJobLabels(): Map<String, String> {
    val access = LocalAgentActivity.current ?: return LocalBackgroundJobLabels.current
    val flow = remember(access.sessionId, access.jobs) { access.jobs?.observe(access.sessionId) }
    return rememberBackgroundJobLabels(flow)
}

@Composable
internal actual fun currentAgentSessionId(): String? =
    LocalChatSessionId.current ?: LocalAgentActivity.current?.sessionId
